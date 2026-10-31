/**
 * Helpers shared by the users / payments / reports / support / security / data route
 * modules: time formatting, ranges, offset cursors, the user summary shapes, and the
 * support timeline.
 *
 * PII rule: nothing here returns birth date, time or place. Only the sun sign
 * (`zodiacSign`) is surfaced; the reveal route reads birth fields itself, and audits.
 */

const { getFirestore } = require('firebase-admin/firestore');
const { toPurchase } = require('../services/paymentEventsService');
const { allDocuments, requiredRead } = require('./dataReads');

const DAY_MS = 24 * 3600 * 1000;
class AdminInputError extends Error {
  constructor(message) { super(message); this.code = 'admin_input'; }
}
const BIRTH_FIELDS = new Set([
  'birthDate', 'birthPlace', 'birthTime', 'birthDay', 'birthMonth', 'birthYear',
  'profile_birthDay', 'profile_birthMonth', 'profile_birthYear', 'profile_birthTime', 'profile_birthPlace',
  'profile_birthDate', 'birthLocation', 'birthLatitude', 'birthLongitude', 'dateOfBirth',
  'birthFingerprint', 'resolvedBirthTime', 'birthCoordinates', 'birthLat', 'birthLon',
]);

/** ISO string for a Date, Firestore Timestamp, epoch ms or ISO string; else null. */
function toIso(v) {
  if (v == null || v === '') return null;
  if (v instanceof Date) return Number.isFinite(v.getTime()) ? v.toISOString() : null;
  if (typeof v.toDate === 'function') return v.toDate().toISOString();
  if (typeof v.toMillis === 'function') return new Date(v.toMillis()).toISOString();
  if (typeof v === 'number' && Number.isFinite(v) && v > 0) return new Date(v).toISOString();
  if (typeof v === 'string') {
    const ms = Date.parse(v);
    return Number.isFinite(ms) ? new Date(ms).toISOString() : null;
  }
  if (typeof v === 'object' && Number.isFinite(v._seconds)) return new Date(v._seconds * 1000).toISOString();
  return null;
}

function toMs(v) {
  const iso = toIso(v);
  return iso ? Date.parse(iso) : null;
}

/** `limit` (1..100, default 25) and an opaque offset cursor. */
function pageParams(query, defLimit = 25) {
  const limit = Math.max(1, Math.min(100, Number.parseInt(query.limit, 10) || defLimit));
  let offset = 0;
  if (typeof query.cursor === 'string' && query.cursor) {
    try {
      const parsed = JSON.parse(Buffer.from(query.cursor, 'base64url').toString('utf8'));
      if (Number.isInteger(parsed.o) && parsed.o >= 0) offset = parsed.o;
    } catch (_) { /* first page */ }
  }
  return { limit, offset };
}

function encodeCursor(offset) {
  return Buffer.from(JSON.stringify({ o: offset })).toString('base64url');
}

/**
 * `{ fromMs, toMs, label }` from `from`/`to` (YYYY-MM-DD, inclusive) or `range`
 * (today|7d|30d|90d|lifetime). Defaults to `def`.
 */
function rangeFromQuery(query, def = '30d', now = Date.now()) {
  const dateRe = /^\d{4}-\d{2}-\d{2}$/;
  const validDate = (v) => typeof v === 'string' && dateRe.test(v) && Number.isFinite(Date.parse(`${v}T00:00:00Z`))
    && new Date(`${v}T00:00:00Z`).toISOString().slice(0, 10) === v;
  if (query.from || query.to) {
    if ((query.from && !validDate(query.from)) || (query.to && !validDate(query.to))) throw new AdminInputError('Dates must be real calendar dates in YYYY-MM-DD format.');
    const fromMs = query.from ? Date.parse(`${query.from}T00:00:00Z`) : 0;
    const toMs = query.to ? Math.min(now, Date.parse(`${query.to}T00:00:00Z`) + DAY_MS - 1) : now;
    if (fromMs > toMs) throw new AdminInputError('The start date must precede the end date and cannot be entirely in the future.');
    return { fromMs, toMs, label: 'custom' };
  }
  if (query.range && !['today', '7d', '30d', '90d', 'lifetime'].includes(query.range)) throw new AdminInputError('Choose a supported date range.');
  const range = ['today', '7d', '30d', '90d', 'lifetime'].includes(query.range) ? query.range : def;
  const todayStart = Date.parse(`${new Date(now).toISOString().slice(0, 10)}T00:00:00Z`);
  const fromMs = {
    today: todayStart,
    '7d': todayStart - 6 * DAY_MS,
    '30d': todayStart - 29 * DAY_MS,
    '90d': todayStart - 89 * DAY_MS,
    lifetime: 0,
  }[range];
  return { fromMs, toMs: now, label: range };
}

/**
 * Scans a query in batches from `offset`, keeps documents passing `keep`, until `limit`
 * are found or `maxScan` documents were read. Filters that would need composite indexes
 * are applied here instead of in Firestore.
 * @returns {Promise<{docs: object[], nextCursor: string|null}>}
 */
async function scanPage(query, { offset, limit, keep = () => true, maxScan = 1000, batch = 200 }) {
  const docs = [];
  let position = offset;
  let scanned = 0;
  let exhausted = false;
  while (docs.length < limit && scanned < maxScan) {
    const snap = await query.offset(position).limit(batch).get();
    let consumed = 0;
    for (const doc of snap.docs) {
      consumed += 1;
      if (keep(doc.data(), doc)) docs.push(doc);
      if (docs.length >= limit) break;
    }
    position += consumed;
    scanned += consumed;
    if (snap.docs.length < batch && consumed === snap.docs.length) {
      exhausted = true;
      break;
    }
  }
  return { docs, nextCursor: exhausted ? null : encodeCursor(position) };
}

function subscriptionOf(u) {
  if (u.isPremium === true) return 'pro';
  if (Number(u.premiumExpiresAtMs) > 0 || (u.premiumProductId && u.premiumProductId !== 'admin_override')) return 'expired';
  return 'free';
}

function statusOf(u) {
  return u.status === 'blocked' || u.status === 'deleted' ? u.status : 'active';
}

/** List row for a users doc. */
function userSummary(uid, u) {
  return {
    uid,
    name: u.name || null,
    email: u.email || null,
    signupAt: toIso(u.signupAt) || toIso(u.createdAt),
    lastActiveAt: toIso(u.lastActiveAt),
    country: u.country || null,
    platform: u.platform || null,
    appVersion: u.appVersion || null,
    subscription: subscriptionOf(u),
    status: statusOf(u),
  };
}

/** Copy of an object without birth fields (exports, data views). */
function withoutBirthData(obj) {
  if (!obj || typeof obj !== 'object') return obj;
  const out = {};
  for (const [k, v] of Object.entries(obj)) {
    if (!BIRTH_FIELDS.has(k)) out[k] = v;
  }
  return out;
}

/** Plain JSON for Firestore values (Timestamps → ISO). */
function jsonSafe(value, depth = 0) {
  if (depth > 8) return null;
  if (value == null) return value;
  if (value instanceof Date || typeof value.toDate === 'function') return toIso(value);
  if (Array.isArray(value)) return value.map((v) => jsonSafe(v, depth + 1));
  if (typeof value === 'object') {
    const out = {};
    for (const [k, v] of Object.entries(value)) out[k] = jsonSafe(v, depth + 1);
    return out;
  }
  if (typeof value === 'symbol' || typeof value === 'function') return null;
  return value;
}

async function emailsFor(uids) {
  const db = getFirestore();
  const unique = [...new Set(uids.filter((u) => typeof u === 'string' && u && !u.startsWith('erased:')))].slice(0, 100);
  const out = {};
  await Promise.all(unique.map(async (uid) => {
    try {
      const snap = await db.collection('users').doc(uid).get();
      out[uid] = snap.exists ? (snap.data().email || null) : null;
    } catch (_) {
      out[uid] = null;
    }
  }));
  return out;
}

/** The dashboard's report Job shape. */
function toJob(id, d, userEmail = null) {
  return {
    id,
    uid: d.uid || null,
    userEmail,
    type: d.type || null,
    status: d.status || null,
    stuck: d.stuck === true,
    retryRequested: d.retryRequested === true,
    createdAt: toIso(d.createdAtMs || d.createdAt),
    updatedAt: toIso(d.updatedAtMs),
    paid: d.paid === true,
    generationMs: Number.isFinite(d.generationMs) ? d.generationMs : null,
    delivery: d.delivery || 'pending',
    model: d.model || null,
    promptVersion: d.promptVersion || null,
    engineVersion: d.engineVersion || null,
    costUsd: Number.isFinite(d.costUsd) ? d.costUsd : null,
    attempts: Number(d.attempts) || 0,
    error: d.error || null,
  };
}

const EVENT_KINDS = {
  signup: 'signup',
  birth_profile: 'birth_profile',
  chart_viewed: 'chart',
  paywall_viewed: 'paywall',
  checkout_started: 'paywall',
  purchase: 'purchase',
  ask: 'question',
  notification_received: 'notification',
  notification_opened: 'notification',
  error: 'error',
};

/** Support timeline: newest first, at most `max` events, no PII. */
async function buildTimeline(uid, user, { max = 200 } = {}) {
  const db = getFirestore();
  const events = [];
  const add = (atMs, kind, title, detail = '') => {
    if (Number.isFinite(atMs) && atMs > 0) events.push({ atMs, kind, title, detail: String(detail || '').slice(0, 300) });
  };
  const safely = (fn) => requiredRead('Timeline evidence', fn);

  if (user) add(toMs(user.signupAt) || toMs(user.createdAt), 'signup', 'Account created');

  await Promise.all([
    safely(async () => {
      const snap = await db.collection('users').doc(uid).collection('events').orderBy('atMs', 'desc').limit(max).get();
      for (const doc of snap.docs) {
        const e = doc.data();
        const name = String(e.name || 'event');
        let kind = EVENT_KINDS[name];
        if (!kind) kind = name.startsWith('notification') ? 'notification' : name.includes('error') ? 'error' : 'chart';
        add(e.atMs || toMs(e.at), kind, name.replace(/_/g, ' '), '');
      }
    }),
    safely(async () => {
      const snap = await allDocuments(db.collection('payment_events').where('uid', '==', uid));
      for (const doc of snap.docs) {
        const p = toPurchase(doc.id, doc.data());
        const money = p.amountUsd != null ? ` · $${p.amountUsd}` : '';
        add(Date.parse(p.at), ['completed', 'refunded'].includes(p.status) && p.eventType !== 'UNCANCELLATION' ? 'purchase' : 'revenuecat',
          `${p.eventType} ${p.productLabel}`, `${p.status}${money}${p.environment === 'SANDBOX' ? ' · sandbox' : ''}`);
      }
    }),
    safely(async () => {
      const snap = await allDocuments(db.collection('report_jobs').where('uid', '==', uid));
      for (const doc of snap.docs) {
        const j = doc.data();
        add(j.startedAtMs, 'report_started', `${j.type} report started`, `attempt ${j.attempts || 1}`);
        if (['generated', 'delivered'].includes(j.status) && j.finishedAtMs) add(j.finishedAtMs, 'report_generated', `${j.type} report generated`, j.generationMs ? `${Math.round(j.generationMs / 1000)} s` : '');
        if (j.status === 'delivered' && j.deliveredAtMs) add(j.deliveredAtMs, 'report_delivered', `${j.type} report delivered`);
        if (j.status === 'failed') add(j.finishedAtMs || j.updatedAtMs, 'report_failed', `${j.type} report failed`, j.error || '');
      }
    }),
    safely(async () => {
      const snap = await allDocuments(db.collection('admin_audit').where('target', '==', `user:${uid}`));
      for (const doc of snap.docs) {
        const a = doc.data();
        add(a.atMs, 'admin_action', a.action, `by ${a.actorEmail}${a.reason ? ` · ${a.reason}` : ''}`);
      }
    }),
    safely(async () => {
      const snap = await db.collection('users').doc(uid).collection('ledger').orderBy('createdAt', 'desc').limit(max).get();
      for (const doc of snap.docs) {
        const l = doc.data();
        if (l.type === 'spend' && /ASK|PALMISTRY/.test(String(l.reason))) add(toMs(l.createdAt), 'question', 'Question asked', String(l.reason).toLowerCase());
      }
    }),
  ]);

  events.sort((a, b) => b.atMs - a.atMs);
  return events.slice(0, max).map((e) => ({ at: new Date(e.atMs).toISOString(), kind: e.kind, title: e.title, detail: e.detail }));
}

async function loadUser(uid) {
  if (typeof uid !== 'string' || !uid || uid.length > 128 || uid.includes('/')) return null;
  const snap = await getFirestore().collection('users').doc(uid).get();
  return snap.exists ? snap.data() : null;
}

module.exports = {
  AdminInputError,
  DAY_MS,
  BIRTH_FIELDS,
  toIso,
  toMs,
  pageParams,
  encodeCursor,
  rangeFromQuery,
  scanPage,
  subscriptionOf,
  statusOf,
  userSummary,
  withoutBirthData,
  jsonSafe,
  emailsFor,
  toJob,
  buildTimeline,
  loadUser,
};
