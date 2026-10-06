/**
 * Request metrics: latency, status and route template for every API request.
 *
 * Counted in memory per instance and flushed to `ops_minute/{YYYYMMDDHHmm}` with
 * FieldValue.increment, at most once every FLUSH_INTERVAL_MS, on the next request that
 * finds a flush due. Never one write per request: at 80 concurrent requests per instance a
 * per-request write would double the Firestore bill of the whole API.
 *
 * 5xx responses and unhandled errors are also written one by one to `ops_errors` (with a
 * per-instance cap per minute, so an error storm cannot become a write storm).
 *
 * Nothing in here may throw into, or wait inside, the request path: the middleware only
 * attaches a `finish` listener, and every write is fire-and-forget with its error caught.
 */

const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { minuteDocId, minuteLabel, scrubMessage, DAY_MS } = require('./util');

const FLUSH_INTERVAL_MS = 20 * 1000;
const OPS_TTL_MS = 14 * DAY_MS;
/** Distinct route keys kept per minute; the rest are counted under "other". */
const MAX_ROUTES_PER_MINUTE = 120;
/** ops_errors documents written per instance per minute. */
const MAX_ERROR_DOCS_PER_MINUTE = 30;

/** Latency buckets: upper bounds in ms (the last bucket is open-ended). */
const LATENCY_BUCKETS = [
  { key: 'lt100', lo: 0, hi: 100 },
  { key: 'lt300', lo: 100, hi: 300 },
  { key: 'lt1000', lo: 300, hi: 1000 },
  { key: 'lt3000', lo: 1000, hi: 3000 },
  { key: 'lt8000', lo: 3000, hi: 8000 },
  { key: 'gte8000', lo: 8000, hi: null },
];

function bucketFor(ms) {
  for (const b of LATENCY_BUCKETS) if (b.hi === null || ms < b.hi) return b.key;
  return 'gte8000';
}

function emptyMinute(id, label) {
  return {
    id,
    minute: label,
    requests: 0,
    errors5xx: 0,
    errors4xx: 0,
    latencySumMs: 0,
    latencyCount: 0,
    latencyBuckets: Object.fromEntries(LATENCY_BUCKETS.map((b) => [b.key, 0])),
    routes: {},
  };
}

let pending = new Map(); // minuteDocId -> aggregate
let lastFlushAt = Date.now();
let flushing = null;
const errorBudget = { minute: '', used: 0 };

/** Route template, never the concrete URL (no uids or ids in metrics). */
function routeKey(req) {
  let template = 'unmatched';
  if (req.route && req.route.path) {
    const base = String(req.baseUrl || '').replace(/^\/api\/admin/, '/admin');
    template = `${base}${typeof req.route.path === 'string' ? req.route.path : '(regex)'}`;
  }
  // `.` and `/` are fine inside a map key written by set(); only bound the length.
  return `${req.method} ${template}`.slice(0, 120);
}

/** Adds one finished request to the in-memory aggregate. Pure apart from `pending`. */
function record({ route, status, latencyMs, at = Date.now() }) {
  const id = minuteDocId(at);
  let agg = pending.get(id);
  if (!agg) {
    agg = emptyMinute(id, minuteLabel(at));
    pending.set(id, agg);
  }
  const isErr = status >= 500;
  agg.requests += 1;
  if (isErr) agg.errors5xx += 1;
  else if (status >= 400) agg.errors4xx += 1;
  const ms = Math.max(0, Math.round(latencyMs));
  agg.latencySumMs += ms;
  agg.latencyCount += 1;
  agg.latencyBuckets[bucketFor(ms)] += 1;
  let key = route;
  if (!agg.routes[key] && Object.keys(agg.routes).length >= MAX_ROUTES_PER_MINUTE) key = 'other';
  const r = agg.routes[key] || (agg.routes[key] = { n: 0, e: 0 });
  r.n += 1;
  if (isErr) r.e += 1;
}

/** The increment patch for one aggregate (what a flush writes). */
function toPatch(agg) {
  const inc = (n) => FieldValue.increment(n);
  const routes = {};
  for (const [k, v] of Object.entries(agg.routes)) routes[k] = { n: inc(v.n), e: inc(v.e) };
  const minuteMs = Date.parse(`${agg.minute}:00.000Z`);
  return {
    minute: agg.minute,
    requests: inc(agg.requests),
    errors5xx: inc(agg.errors5xx),
    errors4xx: inc(agg.errors4xx),
    latencySumMs: inc(agg.latencySumMs),
    latencyCount: inc(agg.latencyCount),
    latencyBuckets: Object.fromEntries(Object.entries(agg.latencyBuckets).map(([k, v]) => [k, inc(v)])),
    routes,
    expireAt: new Date((Number.isFinite(minuteMs) ? minuteMs : Date.now()) + OPS_TTL_MS),
  };
}

/** Writes every pending minute and clears them. Resolves even when Firestore fails. */
async function flushNow() {
  if (flushing) return flushing;
  const batchData = pending;
  pending = new Map();
  lastFlushAt = Date.now();
  if (!batchData.size) return undefined;
  flushing = (async () => {
    try {
      const db = getFirestore();
      const batch = db.batch();
      for (const agg of batchData.values()) {
        batch.set(db.collection('ops_minute').doc(agg.id), toPatch(agg), { merge: true });
      }
      await batch.commit();
    } catch (error) {
      // Dropped, not retried: metrics must stay bounded in memory whatever Firestore does.
      console.warn('[telemetry] ops flush failed:', error && error.message);
    } finally {
      flushing = null;
    }
  })();
  return flushing;
}

function maybeFlush(now = Date.now()) {
  if (now - lastFlushAt >= FLUSH_INTERVAL_MS) flushNow().catch(() => {});
}

/** One ops_errors document, rate-capped per instance. Fire-and-forget. */
function recordError({ route, status, message, at = Date.now() }) {
  if (process.env.TELEMETRY_DISABLED === 'true') return;
  try {
    const minute = minuteDocId(at);
    if (errorBudget.minute !== minute) {
      errorBudget.minute = minute;
      errorBudget.used = 0;
    }
    if (errorBudget.used >= MAX_ERROR_DOCS_PER_MINUTE) return;
    errorBudget.used += 1;
    getFirestore().collection('ops_errors').doc().set({
      at: new Date(at),
      atMs: at,
      route: String(route || 'unknown').slice(0, 120),
      status: Number(status) || 500,
      message: scrubMessage(message || `HTTP ${status}`),
      expireAt: new Date(at + OPS_TTL_MS),
    }).catch((error) => console.warn('[telemetry] ops error write failed:', error && error.message));
  } catch (error) {
    console.warn('[telemetry] ops error record failed:', error && error.message);
  }
}

/**
 * Express middleware. Install first in createApp so it times the whole request.
 * Handlers (or the app's error handler) may set `res.locals.telemetryError` to a message
 * describing a 5xx; it is scrubbed of emails, tokens, dates and long numbers.
 */
function requestMetrics(req, res, next) {
  if (process.env.TELEMETRY_DISABLED === 'true') return next();
  const started = process.hrtime.bigint();
  res.on('finish', () => {
    try {
      const latencyMs = Number(process.hrtime.bigint() - started) / 1e6;
      const route = routeKey(req);
      const status = res.statusCode;
      record({ route, status, latencyMs });
      if (status >= 500) {
        recordError({ route, status, message: (res.locals && res.locals.telemetryError) || `HTTP ${status}` });
      }
      maybeFlush();
    } catch (error) {
      console.warn('[telemetry] request metrics failed:', error && error.message);
    }
  });
  next();
}

/** Unflushed aggregates of this instance (merged into /realtime so it is never 20 s stale). */
function pendingSnapshot() {
  return [...pending.values()].map((agg) => JSON.parse(JSON.stringify(agg)));
}

/** Tests only. */
function _reset() {
  pending = new Map();
  lastFlushAt = Date.now();
  flushing = null;
  errorBudget.minute = '';
  errorBudget.used = 0;
}

module.exports = {
  requestMetrics,
  record,
  recordError,
  flushNow,
  maybeFlush,
  pendingSnapshot,
  routeKey,
  bucketFor,
  toPatch,
  LATENCY_BUCKETS,
  FLUSH_INTERVAL_MS,
  _reset,
};
