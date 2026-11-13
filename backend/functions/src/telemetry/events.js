/**
 * `POST /events` — product analytics from the app.
 *
 * Body: `{ events: [{ name, at, props, id? }], context: { appVersion, appVersionCode, platform,
 * country, source, device, locale } }`, at most 50 events. One Firestore transaction per
 * request updates:
 *   - users/{uid}: signupAt (from Firebase Auth's creationTime when missing), lastActiveAt
 *     (at most every 2 minutes), country/appVersion/platform/device/source, funnel
 *     first-times, featureCounts/featureLastAt, notifStats, activeDays (last 40 dates);
 *   - analytics_daily/{date}: dau (once per user per day, via users.activeDays), newUsers,
 *     event counts, funnel first-time users, and the same per dimension value;
 *   - cohorts/{signupDate}: size and d1/d3/d7/d30 retention marks, once per user;
 *   - users/{uid}/events: the support timeline (TTL 90 days).
 *
 * Reading the user document inside the transaction is what makes "first time" and "once
 * per day" exact under concurrent requests from the same device.
 *
 * Privacy: props are whitelisted by shape and anything that looks like birth data, a
 * name, an email, a location or a credential is dropped before it is stored.
 */

const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { addCounters } = require('./counterBuffer');
const crypto = require('node:crypto');
const { dateId, dayStartMs, toMs, safeKey, encodeKey, scrubMessage, DAY_MS } = require('./util');

const MAX_EVENTS = 50;
const EVENT_TTL_MS = 90 * DAY_MS;
const LAST_ACTIVE_WRITE_MS = 2 * 60 * 1000;
/** A first sighting counts as a new user (newUsers, cohort size) only this close to signup. */
const NEW_USER_WINDOW_MS = 2 * DAY_MS;
const MAX_ACTIVE_DAYS = 40;
const MAX_FEATURE_KEYS = 40;
const RETENTION_OFFSETS = [1, 3, 7, 30];
const MAX_PAST_MS = 7 * DAY_MS;
const MAX_FUTURE_MS = 5 * 60 * 1000;

const FUNNEL_STEPS = Object.freeze([
  'install', 'first_open', 'signup', 'birth_profile', 'chart_viewed', 'first_insight',
  'ask', 'tarot', 'compatibility', 'journal', 'daily_card',
  'paywall_viewed', 'checkout_started', 'purchase', 'pro',
]);

const OTHER_EVENTS = Object.freeze([
  'session_start', 'app_open', 'screen_view',
  'notification_received', 'notification_opened',
  'feature_used', 'paywall_dismissed', 'checkout_cancelled', 'purchase_failed', 'restore_purchases',
  'report_viewed', 'report_downloaded', 'share', 'palmistry', 'numerology', 'horoscope_viewed',
  'referral_shared', 'rating_prompt_shown', 'error_shown', 'logout',
  'reading_started', 'reading_completed', 'reading_feedback',
]);

const READING_EVENTS = new Set(['reading_started', 'reading_completed', 'reading_feedback']);
const READING_KINDS = new Set(['ask', 'chart', 'match']);

const ALLOWED = new Set([...FUNNEL_STEPS, ...OTHER_EVENTS]);
const FUNNEL = new Set(FUNNEL_STEPS);
/** Events that are themselves a feature use (counted in users.featureCounts). */
const FEATURE_EVENTS = new Set([
  'ask', 'tarot', 'compatibility', 'journal', 'daily_card', 'chart_viewed',
  'palmistry', 'numerology', 'horoscope_viewed',
]);
const DIMENSIONS = ['country', 'appVersion', 'source', 'platform'];
const PLATFORMS = new Set(['android', 'ios', 'web']);

/** Prop keys that could carry personal data. Dropped whatever the value. */
const BLOCKED_PROP = /birth|dob|time_?of|^(lat|lon|lng|place)$|latitude|longitude|city|email|phone|address|name|token|password|secret|uid/i;

class EventsError extends Error {}

function cleanStr(v, max, re = null) {
  if (typeof v !== 'string' && typeof v !== 'number') return null;
  const s = String(v).replace(/[\u0000-\u001f\u007f<>{}`]/g, '').trim().slice(0, max);
  if (!s) return null;
  if (re && !re.test(s)) return null;
  return s;
}

function cleanContext(raw) {
  const c = raw && typeof raw === 'object' ? raw : {};
  const platform = cleanStr(c.platform, 20);
  const country = cleanStr(c.country, 2);
  const code = Number(c.appVersionCode);
  return {
    appVersion: cleanStr(c.appVersion, 24, /^[\w.+-]+$/),
    appVersionCode: Number.isInteger(code) && code > 0 && code < 1e9 ? code : null,
    platform: platform ? (PLATFORMS.has(platform.toLowerCase()) ? platform.toLowerCase() : 'other') : null,
    country: country && /^[a-z]{2}$/i.test(country) ? country.toUpperCase() : null,
    source: cleanStr(c.source, 40, /^[\w.:-]+$/),
    device: cleanStr(c.device, 60),
    locale: cleanStr(c.locale, 20, /^[\w-]+$/),
  };
}

function cleanProps(raw) {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return {};
  const out = {};
  for (const [k, v] of Object.entries(raw)) {
    if (Object.keys(out).length >= 12) break;
    if (!/^[a-zA-Z][a-zA-Z0-9_]{0,39}$/.test(k) || BLOCKED_PROP.test(k)) continue;
    if (typeof v === 'boolean') out[k] = v;
    else if (typeof v === 'number' && Number.isFinite(v)) out[k] = v;
    else if (typeof v === 'string') out[k] = scrubMessage(v, 120);
  }
  return out;
}

function eventTime(raw, now) {
  const ms = typeof raw === 'number' ? raw : toMs(raw);
  if (!Number.isFinite(ms) || ms < now - MAX_PAST_MS || ms > now + MAX_FUTURE_MS) return now;
  return Math.min(ms, now);
}

/**
 * Validates and normalises a request body. Unknown event names are dropped (counted);
 * exact duplicates inside one request (same id, or same name+time+props) are removed.
 * Pure (exported for tests).
 */
function parseBody(body, now = Date.now()) {
  const raw = body && body.events;
  if (!Array.isArray(raw) || raw.length === 0) throw new EventsError('events must be a non-empty array');
  if (raw.length > MAX_EVENTS) throw new EventsError(`At most ${MAX_EVENTS} events per request`);
  const seen = new Set();
  const events = [];
  let dropped = 0;
  let duplicates = 0;
  for (const e of raw) {
    const name = e && typeof e.name === 'string' ? e.name.trim() : '';
    if (!ALLOWED.has(name)) {
      dropped += 1;
      continue;
    }
    const atMs = eventTime(e.at, now);
    let props = cleanProps(e.props);
    if (READING_EVENTS.has(name)) {
      if (!READING_KINDS.has(props.reading_kind) || (name === 'reading_feedback' && typeof props.helpful !== 'boolean')) {
        dropped += 1;
        continue;
      }
      // Content feedback is categorical: never retain a question, answer or profile here.
      props = { reading_kind: props.reading_kind,
        ...(name === 'reading_feedback' ? { helpful: props.helpful } : {}) };
    }
    const id = typeof e.id === 'string' && /^[\w-]{6,64}$/.test(e.id) ? e.id : null;
    const key = id || `${name}|${atMs}|${JSON.stringify(props)}`;
    if (seen.has(key)) {
      duplicates += 1;
      continue;
    }
    seen.add(key);
    events.push({ name, atMs, props, ...(id ? { receiptId: crypto.createHash('sha256').update(id).digest('hex') } : {}) });
  }
  events.sort((a, b) => a.atMs - b.atMs);
  return { events, context: cleanContext(body.context), dropped, duplicates };
}

/** Accumulates increment patches for analytics_daily / cohorts documents. */
class PatchSet {
  constructor() { this.docs = new Map(); }

  add(id, pathKeys, n = 1) {
    if (!this.docs.has(id)) this.docs.set(id, {});
    let node = this.docs.get(id);
    for (let i = 0; i < pathKeys.length - 1; i += 1) {
      node = node[pathKeys[i]] || (node[pathKeys[i]] = {});
    }
    const leaf = pathKeys[pathKeys.length - 1];
    node[leaf] = (node[leaf] || 0) + n;
  }

  /** Converts the accumulated numbers into FieldValue.increment sentinels. */
  static toIncrements(obj) {
    const out = {};
    for (const [k, v] of Object.entries(obj)) {
      out[k] = typeof v === 'number' ? FieldValue.increment(v) : PatchSet.toIncrements(v);
    }
    return out;
  }
}

/**
 * Computes every write for one request from the current user document. Pure apart from
 * FieldValue sentinels (exported for tests).
 */
function planWrites({ user, events, context, now, authCreatedMs }) {
  const daily = new PatchSet();
  const cohorts = new PatchSet();
  const userPatch = {};
  const today = dateId(now);

  // Signup and cohort membership.
  let signupMs = toMs(user.signupAt);
  let cohortCounted = user.cohortCounted === true;
  if (!signupMs) {
    signupMs = Number.isFinite(authCreatedMs) && authCreatedMs <= now ? authCreatedMs : now;
    userPatch.signupAt = new Date(signupMs);
    userPatch.signupAtSource = Number.isFinite(authCreatedMs) ? 'auth' : 'first_seen';
    if (now - signupMs <= NEW_USER_WINDOW_MS) {
      const signupDay = dateId(signupMs);
      daily.add(signupDay, ['newUsers']);
      cohorts.add(signupDay, ['size']);
      cohortCounted = true;
      userPatch.cohortCounted = true;
    }
  }
  const signupDay = dateId(signupMs);

  // Funnel first-times. A recent signup implies the signup step.
  const funnel = { ...(user.funnel || {}) };
  const firsts = [];
  const markFirst = (step, atMs) => {
    if (funnel[step]) return;
    funnel[step] = atMs;
    firsts.push({ step, atMs });
  };
  if (userPatch.cohortCounted) markFirst('signup', signupMs);

  const featureCounts = user.featureCounts || {};
  const featureKeys = new Set(Object.keys(featureCounts));
  const featureInc = {};
  const featureLast = {};
  const notif = { received: 0, opened: 0 };

  for (const e of events) {
    const day = dateId(e.atMs);
    daily.add(day, ['events', e.name]);
    if (READING_EVENTS.has(e.name)) {
      const measure = e.name === 'reading_started' ? 'started'
        : e.name === 'reading_completed' ? 'completed' : (e.props.helpful ? 'helpful' : 'notHelpful');
      daily.add(day, ['readings', e.props.reading_kind, measure]);
    }
    if (FUNNEL.has(e.name)) markFirst(e.name, e.atMs);
    let feature = null;
    if (FEATURE_EVENTS.has(e.name)) feature = e.name;
    else if (e.name === 'feature_used' && typeof e.props.feature === 'string') feature = safeKey(e.props.feature.toLowerCase(), 30);
    if (feature && (featureKeys.has(feature) || featureKeys.size < MAX_FEATURE_KEYS)) {
      featureKeys.add(feature);
      featureInc[feature] = (featureInc[feature] || 0) + 1;
      featureLast[feature] = Math.max(featureLast[feature] || 0, e.atMs);
    }
    if (e.name === 'notification_received') notif.received += 1;
    if (e.name === 'notification_opened') notif.opened += 1;
  }

  // Dimension values come from the current context, falling back to what is stored.
  const dims = {};
  const recordedAudience = require('./audience').snapshot(context, user);
  for (const d of DIMENSIONS) {
    const v = encodeKey(recordedAudience[d]);
    if (v) dims[d] = v;
  }
  for (const f of firsts) {
    const day = dateId(f.atMs);
    daily.add(day, ['funnel', f.step]);
    for (const [d, v] of Object.entries(dims)) daily.add(day, ['dims', d, v, f.step]);
  }
  if (firsts.length) userPatch.funnel = Object.fromEntries(firsts.map((f) => [f.step, f.atMs]));

  // Daily active + retention, once per user per day.
  const activeDays = user.activeDays || {};
  if (!activeDays[today]) {
    daily.add(today, ['dau']);
    const offset = Math.round((dayStartMs(today) - dayStartMs(signupDay)) / DAY_MS);
    if (cohortCounted && RETENTION_OFFSETS.includes(offset)) cohorts.add(signupDay, [`d${offset}`]);
    const days = Object.keys(activeDays).sort();
    const patch = { [today]: true };
    const excess = days.length + 1 - MAX_ACTIVE_DAYS;
    for (let i = 0; i < excess; i += 1) patch[days[i]] = FieldValue.delete();
    userPatch.activeDays = patch;
  }

  const lastActiveMs = toMs(user.lastActiveAt);
  if (!lastActiveMs || now - lastActiveMs >= LAST_ACTIVE_WRITE_MS) userPatch.lastActiveAt = new Date(now);

  for (const field of ['country', 'appVersion', 'appVersionCode', 'platform', 'device']) {
    if (context[field] != null && context[field] !== user[field]) userPatch[field] = context[field];
  }
  // Attribution is first touch: the install source never changes afterwards.
  if (context.source && !user.source) userPatch.source = context.source;

  if (Object.keys(featureInc).length) {
    userPatch.featureCounts = Object.fromEntries(Object.entries(featureInc).map(([k, n]) => [k, FieldValue.increment(n)]));
    userPatch.featureLastAt = featureLast;
  }
  if (notif.received || notif.opened) {
    userPatch.notifStats = {};
    if (notif.received) userPatch.notifStats.received = FieldValue.increment(notif.received);
    if (notif.opened) userPatch.notifStats.opened = FieldValue.increment(notif.opened);
  }

  const timeline = events.map((e) => ({
    at: new Date(e.atMs),
    atMs: e.atMs,
    name: e.name,
    props: e.props,
    expireAt: new Date(e.atMs + EVENT_TTL_MS),
  }));

  const segments = require('./segmentPlan').plan({ user, events, context, firsts, signupMs, newCohort: userPatch.cohortCounted === true, now });
  if (segments.cohortAudience) userPatch.cohortAudience = segments.cohortAudience;
  return {
    userPatch,
    segments,
    daily: [...daily.docs.entries()].map(([id, p]) => [id, PatchSet.toIncrements(p)]),
    cohorts: [...cohorts.docs.entries()].map(([id, p]) => [id, PatchSet.toIncrements(p)]),
    timeline,
    firsts,
  };
}

/** Uids whose users/{uid}.signupAt is known to exist (skips the Auth lookup). */
const signupKnown = new Set();

/** Set once this instance has confirmed analytics_meta/segments exists. */
let segmentsMetaReady = false;

/** Marks when segment analytics began. Once per instance, outside the per-request transaction. */
async function ensureSegmentsMeta(db, now) {
  if (segmentsMetaReady) return;
  const metaRef = db.collection('analytics_meta').doc('segments');
  await db.runTransaction(async (t) => {
    if (!(await t.get(metaRef)).exists) t.set(metaRef, { enabledAtMs: now, version: 1 });
  });
  segmentsMetaReady = true;
}

async function authCreationMs(uid, getAuthUser) {
  try {
    const record = await getAuthUser(uid);
    const ms = Date.parse(record && record.metadata && record.metadata.creationTime);
    return Number.isFinite(ms) ? ms : null;
  } catch (_) {
    return null;
  }
}

/** Applies one request's events. Throws EventsError for an invalid body. */
async function ingestEvents({ uid, body, getAuthUser, now = Date.now() }) {
  const parsed = parseBody(body, now);
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);

  let authCreatedMs = null;
  if (!signupKnown.has(uid)) {
    const pre = await userRef.get();
    if (!pre.exists || !toMs(pre.data().signupAt)) authCreatedMs = await authCreationMs(uid, getAuthUser);
  }

  await ensureSegmentsMeta(db, now);
  // The transaction covers only this reader's documents. The shared daily and cohort totals
  // are added after it commits, through the counter buffer: every reader writes them, and
  // inside a transaction they would make all readers contend on the same few documents.
  const result = await db.runTransaction(async (t) => {
    const doc = await t.get(userRef);
    const receipts = await Promise.all(parsed.events.filter((e) => e.receiptId).map(async (e) => [e.receiptId, await t.get(userRef.collection('event_receipts').doc(e.receiptId))]));
    const seen = new Set(receipts.filter(([, snap]) => snap.exists).map(([id]) => id));
    const events = parsed.events.filter((e) => !e.receiptId || !seen.has(e.receiptId));
    const user = doc.exists ? doc.data() : {};
    const plan = planWrites({ user, events, context: parsed.context, now, authCreatedMs });
    for (const e of events) if (e.receiptId) t.set(userRef.collection('event_receipts').doc(e.receiptId), { expireAt: new Date(now + EVENT_TTL_MS) });
    if (Object.keys(plan.userPatch).length) t.set(userRef, plan.userPatch, { merge: true });
    for (const entry of plan.timeline) t.set(userRef.collection('events').doc(), entry);
    return { ...plan, acceptedEvents: events, retried: parsed.events.length - events.length };
  });
  await Promise.all([
    ...result.daily.map(([id, patch]) => addCounters('analytics_daily', id, patch)),
    ...result.cohorts.map(([id, patch]) => addCounters('cohorts', id, patch)),
    ...result.segments.daily.map(([id, patch]) => addCounters('analytics_segments', id, patch)),
    ...result.segments.cohorts.map(([id, patch]) => addCounters('cohort_segments', id, patch)),
  ]);
  // Paywall experiment and push campaign analytics (src/admin/eventHooks.js; never throws).
  // eslint-disable-next-line global-require
  await require('../admin/eventHooks').onAppEvents(uid, result.acceptedEvents);
  signupKnown.add(uid);
  if (signupKnown.size > 100_000) signupKnown.clear();
  return {
    accepted: result.acceptedEvents.length,
    dropped: parsed.dropped,
    duplicates: parsed.duplicates + result.retried,
    firsts: result.firsts.map((f) => f.step),
  };
}

/**
 * Registers `POST /events` behind the app's user middleware chain (`userRoute`: ID token,
 * user-only, App Check, rate limit).
 */
function registerEventRoutes(app, userRoute, { getAuthUser } = {}) {
  const lookup = getAuthUser || ((uid) => {
    // eslint-disable-next-line global-require
    const { getAuth } = require('firebase-admin/auth');
    return getAuth().getUser(uid);
  });
  app.post('/events', ...userRoute, async (req, res) => {
    try {
      const out = await ingestEvents({ uid: req.user.uid, body: req.body, getAuthUser: lookup });
      return res.json({ ok: true, accepted: out.accepted, dropped: out.dropped, duplicates: out.duplicates });
    } catch (error) {
      if (error instanceof EventsError) return res.status(400).json({ error: error.message });
      console.error('[events] ingest failed:', error && error.message);
      res.locals.telemetryError = `events ingest: ${error && error.message}`;
      return res.status(503).json({ error: 'Events unavailable, retry later' });
    }
  });
}

function _reset() {
  signupKnown.clear();
}

module.exports = {
  registerEventRoutes,
  ingestEvents,
  parseBody,
  planWrites,
  EventsError,
  FUNNEL_STEPS,
  OTHER_EVENTS,
  DIMENSIONS,
  MAX_EVENTS,
  _reset,
};
