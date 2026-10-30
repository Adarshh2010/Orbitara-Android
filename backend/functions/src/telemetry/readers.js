/**
 * Read helpers for the Control Center routes (overview, analytics, ai, system).
 *
 * Honesty rule (API.md): a number is only returned when its source exists. Every reader
 * here distinguishes "source not connected" (no documents of that kind have ever been
 * written) from "no data in range" (the source exists, the range is empty → a real 0), and
 * the route turns the first into `{ value: null, status: 'not_connected', hint }`.
 */

const { getFirestore } = require('firebase-admin/firestore');
const { LATENCY_BUCKETS, pendingSnapshot } = require('./requestMetrics');
const { dateId, addDays, dateRange, dayStartMs, minuteLabel, num, round, DAY_MS } = require('./util');

const RANGES = new Set(['today', '7d', '30d', '90d', 'lifetime']);
const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;
const MAX_CUSTOM_DAYS = 400;
/** Daily docs are fetched one by one up to this span; longer spans scan the collection. */
const DIRECT_READ_MAX_DAYS = 120;
/** Lifetime ranges start here (before the first possible telemetry document). */
const EPOCH_DATE = '2024-01-01';

class RangeError400 extends Error {}

/**
 * `range=today|7d|30d|90d|lifetime` or `from`/`to` (YYYY-MM-DD, UTC, inclusive).
 * Returns the range and the previous range of the same length (null for lifetime).
 */
function parseRange(query = {}, { defaultRange = '7d', allowed = RANGES, now = Date.now() } = {}) {
  const today = dateId(now);
  let from;
  let to;
  let label;
  if (query.from || query.to) {
    from = String(query.from || '');
    to = String(query.to || today);
    const validDate = (date) => DATE_RE.test(date) && Number.isFinite(dayStartMs(date)) && dateId(dayStartMs(date)) === date;
    if (!validDate(from) || !validDate(to)) {
      throw new RangeError400('from and to must be dates like 2026-09-30');
    }
    if (from > to) throw new RangeError400('from must not be after to');
    if (to > today) to = today;
    if (from > to) throw new RangeError400('from must not be in the future');
    if ((dayStartMs(to) - dayStartMs(from)) / DAY_MS + 1 > MAX_CUSTOM_DAYS) {
      throw new RangeError400(`A custom range can cover at most ${MAX_CUSTOM_DAYS} days`);
    }
    label = 'custom';
  } else {
    label = String(query.range || defaultRange);
    if (!allowed.has(label)) throw new RangeError400(`range must be one of ${[...allowed].join(', ')}`);
    to = today;
    if (label === 'today') from = today;
    else if (label === 'lifetime') from = EPOCH_DATE;
    else from = addDays(today, -(parseInt(label, 10) - 1));
  }
  const length = Math.round((dayStartMs(to) - dayStartMs(from)) / DAY_MS) + 1;
  const lifetime = label === 'lifetime';
  return {
    label,
    from,
    to,
    length,
    lifetime,
    fromMs: dayStartMs(from),
    toMs: Math.min(dayStartMs(to) + DAY_MS, now + 1), // exclusive
    prev: lifetime ? null : { from: addDays(from, -length), to: addDays(from, -1), fromMs: dayStartMs(addDays(from, -length)), toMs: dayStartMs(from) },
  };
}

/** Express helper: parses the range or answers 400. Returns null when it answered. */
function rangeOr400(req, res, options) {
  try {
    return parseRange(req.query, options);
  } catch (error) {
    if (error instanceof RangeError400) {
      res.status(400).json({ error: error.message });
      return null;
    }
    throw error;
  }
}

/** API.md Metric object. */
function metric(value, { previous, status, hint } = {}) {
  const out = { value: value == null || !Number.isFinite(value) ? null : round(value, 4) };
  if (previous !== undefined) {
    out.previous = previous == null || !Number.isFinite(previous) ? null : round(previous, 4);
    out.deltaPct = out.value != null && out.previous != null && out.previous !== 0
      ? round(((out.value - out.previous) / Math.abs(out.previous)) * 100, 1)
      : null;
  }
  out.status = status || (out.value == null ? 'no_data' : 'ok');
  if (hint) out.hint = hint;
  return out;
}

const notConnected = (hint) => ({ value: null, status: 'not_connected', hint });
const noData = (hint) => ({ value: null, status: 'no_data', hint });

async function hasAny(name, db = getFirestore()) {
  const snap = await db.collection(name).limit(1).get();
  return !snap.empty;
}

/** count() aggregation, falling back to a bounded read where count() is unavailable. */
async function countOf(query) {
  if (typeof query.count === 'function') {
    const snap = await query.count().get();
    return num(snap.data().count);
  }
  const snap = await query.limit(10000).get();
  return snap.size;
}

/**
 * Daily documents (`<collection>/{YYYY-MM-DD}`) between two date ids inclusive, as a Map
 * of id -> data. Short spans read each document directly; long spans scan the collection.
 */
async function readDaily(name, from, to, db = getFirestore()) {
  const out = new Map();
  const ids = dateRange(from, to, DIRECT_READ_MAX_DAYS + 1);
  if (ids.length <= DIRECT_READ_MAX_DAYS && ids[ids.length - 1] === to) {
    const snaps = await Promise.all(ids.map((id) => db.collection(name).doc(id).get()));
    for (const s of snaps) if (s.exists) out.set(s.id, s.data());
    return out;
  }
  const snap = await db.collection(name).get();
  for (const d of snap.docs) if (d.id >= from && d.id <= to && DATE_RE.test(d.id)) out.set(d.id, d.data());
  return out;
}

/** Sum of a (dotted) numeric field over daily docs. */
function sumField(docs, field) {
  let total = 0;
  for (const data of docs.values()) {
    total += num(String(field).split('.').reduce((acc, k) => (acc == null ? undefined : acc[k]), data));
  }
  return total;
}

/** Latency percentile (ms) from bucket counts, linear inside the bucket. */
function percentileFromBuckets(buckets, p) {
  if (!buckets) return null;
  const total = LATENCY_BUCKETS.reduce((s, b) => s + num(buckets[b.key]), 0);
  if (!total) return null;
  const target = p * total;
  let cum = 0;
  for (const b of LATENCY_BUCKETS) {
    const c = num(buckets[b.key]);
    if (c > 0 && cum + c >= target) {
      if (b.hi === null) return b.lo;
      return Math.round(b.lo + ((target - cum) / c) * (b.hi - b.lo));
    }
    cum += c;
  }
  return LATENCY_BUCKETS[LATENCY_BUCKETS.length - 1].lo;
}

/**
 * ops_minute documents from `sinceMs`, plus this instance's unflushed minutes, as a sorted
 * list of plain aggregates.
 */
async function readOpsMinutes(sinceMs, db = getFirestore()) {
  const since = minuteLabel(sinceMs);
  const snap = await db.collection('ops_minute').where('minute', '>=', since).limit(2000).get();
  const byMinute = new Map();
  const add = (m) => {
    const cur = byMinute.get(m.minute) || {
      minute: m.minute, requests: 0, errors5xx: 0, errors4xx: 0, latencySumMs: 0, latencyCount: 0, latencyBuckets: {}, routes: {},
    };
    cur.requests += num(m.requests);
    cur.errors5xx += num(m.errors5xx);
    cur.errors4xx += num(m.errors4xx);
    cur.latencySumMs += num(m.latencySumMs);
    cur.latencyCount += num(m.latencyCount);
    for (const b of LATENCY_BUCKETS) cur.latencyBuckets[b.key] = num(cur.latencyBuckets[b.key]) + num(m.latencyBuckets && m.latencyBuckets[b.key]);
    for (const [k, v] of Object.entries(m.routes || {})) {
      const r = cur.routes[k] || (cur.routes[k] = { n: 0, e: 0 });
      r.n += num(v.n);
      r.e += num(v.e);
    }
    byMinute.set(m.minute, cur);
  };
  for (const d of snap.docs) add(d.data());
  for (const m of pendingSnapshot()) if (m.minute >= since) add(m);
  return [...byMinute.values()].sort((a, b) => (a.minute < b.minute ? -1 : 1));
}

/** Totals over a list of minute aggregates. */
function summarizeMinutes(minutes) {
  const buckets = {};
  let requests = 0;
  let errors = 0;
  let latencySum = 0;
  let latencyCount = 0;
  for (const m of minutes) {
    requests += m.requests;
    errors += m.errors5xx;
    latencySum += m.latencySumMs;
    latencyCount += m.latencyCount;
    for (const b of LATENCY_BUCKETS) buckets[b.key] = num(buckets[b.key]) + num(m.latencyBuckets[b.key]);
  }
  return {
    requests,
    errors,
    errorRate: requests ? errors / requests : null,
    avgMs: latencyCount ? latencySum / latencyCount : null,
    p50: percentileFromBuckets(buckets, 0.5),
    p95: percentileFromBuckets(buckets, 0.95),
  };
}

/** Docs of a collection with numeric field `field` >= sinceMs (bounded). */
async function readSince(name, field, sinceMs, { limit = 5000, db = getFirestore() } = {}) {
  const snap = await db.collection(name).where(field, '>=', sinceMs).limit(limit).get();
  return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
}

/** Count of users whose lastActiveAt is at or after `sinceMs`. */
async function activeUsersSince(sinceMs, db = getFirestore()) {
  return countOf(db.collection('users').where('lastActiveAt', '>=', new Date(sinceMs)));
}

module.exports = {
  parseRange,
  rangeOr400,
  RangeError400,
  metric,
  notConnected,
  noData,
  hasAny,
  countOf,
  readDaily,
  sumField,
  percentileFromBuckets,
  readOpsMinutes,
  summarizeMinutes,
  readSince,
  activeUsersSince,
  EPOCH_DATE,
};
