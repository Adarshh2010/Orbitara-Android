/**
 * Push campaigns for the Control Center: templates, audiences, FCM sending, scheduling and
 * delivery analytics.
 *
 * Collections: notification_templates/{id}, notification_campaigns/{id},
 * notification_deliveries/{campaignId}__{uid}.
 *
 * ## Delivery semantics
 * - Messages are FCM DATA messages ({ type: "campaign", campaignId, title, body, deepLink }
 *   plus the keys the Android app's MyFirebaseMessagingService already reads: deep_link,
 *   category). Data-only on purpose: a `notification` payload is drawn by the system while
 *   the app is in the background, which would bypass the app's own quiet hours, category
 *   switches and open tracking. Android options: high priority, 24 h TTL, collapse key.
 *   Apple gets a platform-specific APNs alert with the same authored title/body; this does
 *   not add a global notification payload or bypass the server's audience/frequency/quiet gate.
 * - At most once: a user's delivery doc and `lastCampaignAtMs` are written (claimed) before
 *   the FCM call, so a crash mid-run can drop a message but never send it twice.
 * - Frequency cap: users whose users/{uid}.lastCampaignAtMs is within the campaign's
 *   frequencyCapHours (default 24) are skipped.
 * - Quiet hours (default 22:00–08:00, NOTIF_QUIET_START / NOTIF_QUIET_END) are evaluated in
 *   the user's local time from users/{uid}.tzOffsetMinutes (minutes east of UTC, the value
 *   the app sends as x-timezone-offset). When a user's offset is unknown, the offset in
 *   NOTIF_DEFAULT_TZ_OFFSET_MINUTES is assumed (default 0 = UTC): set it to 330 for an
 *   India-first audience. Skipped users are counted, not deferred.
 * - Invalid tokens (unregistered / invalid) are removed from the user doc.
 * - Daily campaigns re-use one delivery doc per user, overwritten on each run; cumulative
 *   numbers live in the campaign's counters (s_sent, s_opened, ...).
 */

const crypto = require('node:crypto');
const { getFirestore, FieldValue, FieldPath } = require('firebase-admin/firestore');
const { addCounters } = require('../telemetry/counterBuffer');
const { validator, DEEP_LINK_RE } = require('../admin/controlUtil');

const FCM_CHUNK = 500;
const PAGE_SIZE = 500;
const BATCH_OPS = 400;
const DEFAULT_MAX_SCAN = 50000;
// Longer than one scheduler tick can send for (8 min), so no second sender takes over mid-run.
const LEASE_MS = 9 * 60 * 1000;
const DAILY_CATCH_UP_MS = 60 * 60 * 1000;
const STAT_KEYS = ['targeted', 'sent', 'failed', 'delivered', 'opened', 'clicked', 'converted',
  'skippedQuietHours', 'skippedFrequencyCap', 'noToken'];
const PRESETS = ['all', 'inactive_days', 'viewed_compat_no_purchase', 'profile_no_chart', 'free_users', 'pro_users', 'paywall_no_purchase'];
const CAMPAIGN_STATUSES = ['draft', 'scheduled', 'sending', 'sent', 'not_sent', 'failed', 'paused', 'cancelled'];
const INVALID_TOKEN_CODES = new Set([
  'messaging/registration-token-not-registered',
  'messaging/invalid-registration-token',
]);
const HHMM_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
const TEMPLATE_KEY_RE = /^[a-z][a-z0-9_]{1,39}$/;
const COUNTRY_RE = /^[A-Z]{2}$/;

const CATEGORY_BY_KEY = {
  morning: 'HOROSCOPE',
  evening: 'HOROSCOPE',
  relationship: 'RELATIONSHIP',
  ask: 'ASK',
  tarot: 'TAROT',
  daily_card: 'DAILY_CARD',
  compatibility: 'COMPATIBILITY',
  forecast2027: 'YOUR_2027',
  purchase: 'PRO',
  reengagement: 'REENGAGEMENT',
};

const DEFAULT_TEMPLATES = [
  { key: 'morning', title: 'Good morning', body: 'Your day has a shape to it. Take a minute with today\'s reading before it gets busy.', deepLink: 'orbitara://horoscope' },
  { key: 'evening', title: 'How did today feel?', body: 'Look back on the day with the Moon\'s mood in mind. It might explain a thing or two.', deepLink: 'orbitara://horoscope' },
  { key: 'relationship', title: 'Something about the two of you', body: 'Today\'s sky touches your relationship chart. See what it is asking of you both.', deepLink: 'orbitara://compatibility' },
  { key: 'ask', title: 'Still wondering about it?', body: 'Whatever has been on your mind, ask it. Your chart has a view.', deepLink: 'orbitara://ask' },
  { key: 'tarot', title: 'Your card is waiting', body: 'Pull today\'s tarot card and sit with what it shows you.', deepLink: 'orbitara://tarot' },
  { key: 'daily_card', title: 'Today, in one card', body: 'A short read on what today holds for you. It takes less than a minute.', deepLink: 'orbitara://daily-card' },
  { key: 'compatibility', title: 'How well do you two fit?', body: 'Compare your charts and see where you click and where you will need patience.', deepLink: 'orbitara://compatibility' },
  { key: 'forecast2027', title: 'Your 2027 is taking shape', body: 'See the months that matter most for you next year, laid out from your own chart.', deepLink: 'orbitara://year-2027' },
  { key: 'purchase', title: 'Thank you, it is ready', body: 'Everything you unlocked is waiting for you. Open it whenever you have a quiet moment.', deepLink: 'orbitara://home' },
  { key: 'reengagement', title: 'We kept your chart warm', body: 'A lot has moved in the sky since your last visit. Come see what changed for you.', deepLink: 'orbitara://home' },
];

function db() {
  return getFirestore();
}

function docIdField() {
  return FieldPath && typeof FieldPath.documentId === 'function' ? FieldPath.documentId() : '__name__';
}

function toMillis(v) {
  if (v == null) return null;
  if (typeof v === 'number') return Number.isFinite(v) ? v : null;
  if (v instanceof Date) return v.getTime();
  if (typeof v.toMillis === 'function') return v.toMillis();
  if (typeof v === 'string') { const ms = Date.parse(v); return Number.isFinite(ms) ? ms : null; }
  return null;
}

function hhmmToMinutes(s) {
  const [h, m] = String(s).split(':').map(Number);
  return h * 60 + m;
}

function quietWindow() {
  const start = HHMM_RE.test(process.env.NOTIF_QUIET_START || '') ? process.env.NOTIF_QUIET_START : '22:00';
  const end = HHMM_RE.test(process.env.NOTIF_QUIET_END || '') ? process.env.NOTIF_QUIET_END : '08:00';
  return { start: hhmmToMinutes(start), end: hhmmToMinutes(end) };
}

function defaultTzOffset() {
  const n = Number(process.env.NOTIF_DEFAULT_TZ_OFFSET_MINUTES);
  return Number.isInteger(n) && n >= -720 && n <= 840 ? n : 0;
}

function userOffset(user) {
  const n = Number(user && user.tzOffsetMinutes);
  return user && user.tzOffsetMinutes != null && Number.isInteger(n) && n >= -720 && n <= 840 ? n : null;
}

/** True when `minuteOfDay` falls inside a [start, end) window that may wrap midnight. */
function inWindow(minuteOfDay, start, end) {
  if (start === end) return false;
  return start < end ? minuteOfDay >= start && minuteOfDay < end : minuteOfDay >= start || minuteOfDay < end;
}

/** Whether it is quiet hours for this user at `nowMs`. */
function isQuietHoursFor(user, nowMs) {
  const offset = userOffset(user) ?? defaultTzOffset();
  const local = new Date(nowMs + offset * 60000);
  const minute = local.getUTCHours() * 60 + local.getUTCMinutes();
  const { start, end } = quietWindow();
  return inWindow(minute, start, end);
}

function chunk(list, size) {
  const out = [];
  for (let i = 0; i < list.length; i += size) out.push(list.slice(i, i + size));
  return out;
}

// ---------------------------------------------------------------- validation

function validateTemplate(body, { partial = false } = {}) {
  const v = validator();
  const b = body || {};
  const out = {};
  if (!partial || b.key !== undefined) out.key = v.str(b.key, 'key', { required: true, max: 40, pattern: TEMPLATE_KEY_RE });
  if (!partial || b.title !== undefined) out.title = v.str(b.title, 'title', { required: true, max: 65 });
  if (!partial || b.body !== undefined) out.body = v.str(b.body, 'body', { required: true, max: 240 });
  if (!partial || b.deepLink !== undefined) {
    out.deepLink = v.str(b.deepLink ?? 'orbitara://home', 'deepLink', { max: 300, pattern: DEEP_LINK_RE }) || 'orbitara://home';
  }
  if (!partial || b.active !== undefined) out.active = b.active === undefined ? true : v.bool(b.active, 'active');
  for (const k of Object.keys(b)) if (!['key', 'title', 'body', 'deepLink', 'active', 'reason'].includes(k)) v.fail(`Unknown field: ${k}`);
  v.done();
  return out;
}

function validateAudience(a, v, prefix = 'audience.') {
  const out = {};
  if (!a || typeof a !== 'object' || Array.isArray(a)) {
    v.fail('audience must be an object');
    return out;
  }
  out.preset = v.oneOf(a.preset ?? 'all', `${prefix}preset`, PRESETS) || 'all';
  if (out.preset === 'inactive_days' || a.inactiveDays !== undefined) {
    out.inactiveDays = v.int(a.inactiveDays, `${prefix}inactiveDays`, { min: 1, max: 365, required: out.preset === 'inactive_days' });
  }
  if (a.country !== undefined && a.country !== null && a.country !== '') {
    out.country = v.str(String(a.country).toUpperCase(), `${prefix}country`, { max: 2, pattern: COUNTRY_RE });
  }
  if (a.appVersionMin !== undefined && a.appVersionMin !== null && a.appVersionMin !== '') {
    out.appVersionMin = v.int(a.appVersionMin, `${prefix}appVersionMin`, { min: 1, max: 2100000000 });
  }
  if (a.limit !== undefined && a.limit !== null && a.limit !== '') {
    out.limit = v.int(a.limit, `${prefix}limit`, { min: 1, max: 1000000 });
  }
  for (const k of Object.keys(a)) if (!['preset', 'inactiveDays', 'country', 'appVersionMin', 'limit'].includes(k)) v.fail(`Unknown audience field: ${k}`);
  for (const k of Object.keys(out)) if (out[k] === undefined) delete out[k];
  return out;
}

function isValidTimeZone(tz) {
  try {
    new Intl.DateTimeFormat('en-US', { timeZone: tz });
    return true;
  } catch (_) {
    return false;
  }
}

function validateSchedule(s, v) {
  const out = {};
  if (!s || typeof s !== 'object' || Array.isArray(s)) {
    v.fail('schedule must be an object');
    return out;
  }
  out.type = v.oneOf(s.type, 'schedule.type', ['now', 'once', 'daily'], { required: true });
  out.timezone = s.timezone === undefined ? 'user' : v.str(s.timezone, 'schedule.timezone', { max: 60 });
  if (out.timezone && out.timezone !== 'user' && out.timezone !== 'UTC' && !isValidTimeZone(out.timezone)) {
    v.fail('schedule.timezone must be "user", "UTC" or an IANA zone like Asia/Kolkata');
  }
  if (out.type === 'once') {
    const ms = typeof s.at === 'string' ? Date.parse(s.at) : NaN;
    if (!Number.isFinite(ms)) v.fail('schedule.at must be an ISO date-time for a one-off campaign');
    else if (ms < Date.now() - 60 * 1000) v.fail('schedule.at is in the past');
    else if (ms > Date.now() + 366 * 24 * 3600 * 1000) v.fail('schedule.at must be within a year');
    else out.at = new Date(ms).toISOString();
    if (out.timezone === 'user') out.timezone = 'UTC'; // an absolute instant has no per-user time
  }
  if (out.type === 'daily') {
    out.time = v.str(s.time, 'schedule.time', { required: true, max: 5, pattern: HHMM_RE });
    if (out.time && out.timezone === 'user') {
      const { start, end } = quietWindow();
      if (inWindow(hhmmToMinutes(out.time), start, end)) {
        v.fail('schedule.time falls inside quiet hours in the user\'s own time, so it would never send');
      }
    }
  }
  return out;
}

function validateCampaign(body, { partial = false } = {}) {
  const v = validator();
  const b = body || {};
  const out = {};
  if (!partial || b.name !== undefined) out.name = v.str(b.name, 'name', { required: true, max: 100 });
  if (!partial || b.templateId !== undefined) {
    out.templateId = b.templateId == null || b.templateId === '' ? null : v.str(b.templateId, 'templateId', { max: 80, pattern: /^[A-Za-z0-9_-]+$/ });
  }
  if (!partial || b.title !== undefined) out.title = v.str(b.title, 'title', { required: !b.templateId, max: 65 });
  if (!partial || b.body !== undefined) out.body = v.str(b.body, 'body', { required: !b.templateId, max: 240 });
  if (!partial || b.deepLink !== undefined) {
    out.deepLink = b.deepLink == null || b.deepLink === '' ? null : v.str(b.deepLink, 'deepLink', { max: 300, pattern: DEEP_LINK_RE });
  }
  if (!partial || b.audience !== undefined) out.audience = validateAudience(b.audience ?? { preset: 'all' }, v);
  if (!partial || b.schedule !== undefined) out.schedule = validateSchedule(b.schedule ?? { type: 'now' }, v);
  if (!partial || b.frequencyCapHours !== undefined) {
    out.frequencyCapHours = b.frequencyCapHours === undefined ? 24 : v.int(b.frequencyCapHours, 'frequencyCapHours', { min: 0, max: 168 });
  }
  if (b.respectQuietHours !== undefined && b.respectQuietHours !== true) v.fail('respectQuietHours is always true for campaigns');
  for (const k of Object.keys(b)) {
    if (!['name', 'templateId', 'title', 'body', 'deepLink', 'audience', 'schedule', 'frequencyCapHours', 'respectQuietHours', 'reason'].includes(k)) {
      v.fail(`Unknown field: ${k}`);
    }
  }
  v.done();
  for (const k of Object.keys(out)) if (out[k] === undefined) delete out[k];
  return out;
}

// ---------------------------------------------------------------- templates

async function ensureDefaultTemplates() {
  const col = db().collection('notification_templates');
  const existing = await col.limit(1).get();
  if (!existing.empty) return false;
  const now = Date.now();
  const batch = db().batch();
  for (const t of DEFAULT_TEMPLATES) {
    batch.set(col.doc(`tpl_${t.key}`), { ...t, active: true, seeded: true, createdAtMs: now, updatedAtMs: now, updatedBy: 'seed' });
  }
  await batch.commit();
  return true;
}

function toTemplate(id, d) {
  return {
    id, key: d.key, title: d.title, body: d.body, deepLink: d.deepLink || 'orbitara://home', active: d.active !== false,
    updatedAt: d.updatedAtMs ? new Date(d.updatedAtMs).toISOString() : null, updatedBy: d.updatedBy || null,
  };
}

// ---------------------------------------------------------------- audiences

function isPro(user) {
  return user.isPremium === true;
}

function hasPurchased(user) {
  return isPro(user) || Boolean(user.funnel && user.funnel.purchase);
}

/** Pure audience predicate (no token / status / cap checks). */
function matchesAudience(user, audience, nowMs = Date.now()) {
  const a = audience || {};
  const f = user.funnel || {};
  switch (a.preset || 'all') {
    case 'all': break;
    case 'inactive_days': {
      const last = toMillis(user.lastActiveAt);
      // Unknown activity is not proof of inactivity: those users are left out.
      if (last == null || nowMs - last < (Number(a.inactiveDays) || 0) * 24 * 3600 * 1000) return false;
      break;
    }
    case 'viewed_compat_no_purchase':
      if (!f.compatibility || hasPurchased(user)) return false;
      break;
    case 'profile_no_chart':
      if (!f.birth_profile || f.chart_viewed) return false;
      break;
    case 'free_users':
      if (isPro(user)) return false;
      break;
    case 'pro_users':
      if (!isPro(user)) return false;
      break;
    case 'paywall_no_purchase':
      if (!f.paywall_viewed || hasPurchased(user)) return false;
      break;
    default:
      return false;
  }
  if (a.country && String(user.country || '').toUpperCase() !== a.country) return false;
  if (a.appVersionMin && !(Number(user.appVersionCode) >= a.appVersionMin)) return false;
  return true;
}

function isReachableAccount(user) {
  if (!user) return false;
  if (user.status === 'blocked' || user.status === 'deleted' || user.blocked === true || user.deletedAt) return false;
  if (user.notificationsEnabled === false || user.pushOptOut === true) return false;
  return true;
}

/**
 * Pages through users in document-id order, calling onPage(docs) for each page.
 * `where` narrows the query ([field, op, value]); `startAfterId` resumes.
 * Stops when onPage returns false or maxScan documents were read.
 */
async function scanUsers({ where = null, startAfterId = null, maxScan = DEFAULT_MAX_SCAN, deadlineMs = Infinity }, onPage) {
  let cursor = startAfterId;
  let scanned = 0;
  let complete = true;
  for (;;) {
    let q = db().collection('users');
    if (where) q = q.where(where[0], where[1], where[2]);
    q = q.orderBy(docIdField());
    if (cursor) q = q.startAfter(cursor);
    const snap = await q.limit(PAGE_SIZE).get();
    if (snap.empty) break;
    scanned += snap.size;
    const lastId = snap.docs[snap.docs.length - 1].id;
    const goOn = await onPage(snap.docs, lastId);
    cursor = lastId;
    if (goOn === false) { complete = false; break; }
    if (snap.size < PAGE_SIZE) break;
    if (scanned >= maxScan || Date.now() > deadlineMs) { complete = false; break; }
  }
  return { scanned, complete, cursor };
}

async function previewAudience(audience, { maxScan = DEFAULT_MAX_SCAN, sampleSize = 10, frequencyCapHours = 24 } = {}) {
  const now = Date.now();
  let count = 0;
  let reachable = 0;
  let eligibleNow = 0;
  let withoutToken = 0;
  let quietHours = 0;
  let frequencyCapped = 0;
  const sample = [];
  const res = await scanUsers({ where: audienceWhere(audience), maxScan }, (docs) => {
    for (const d of docs) {
      const u = d.data();
      if (!isReachableAccount(u) || !matchesAudience(u, audience, now)) continue;
      count += 1;
      if (audience.limit && count > audience.limit) continue;
      if (typeof u.fcmToken === 'string' && u.fcmToken.trim()) reachable += 1;
      else { withoutToken += 1; continue; }
      if (Number(u.lastCampaignAtMs) > now - frequencyCapHours * 3600000) frequencyCapped += 1;
      else if (isQuietHoursFor(u, now)) quietHours += 1;
      else eligibleNow += 1;
      if (sample.length < sampleSize) {
        const last = toMillis(u.lastActiveAt);
        sample.push({ uid: d.id, country: u.country || null, lastActiveAt: last ? new Date(last).toISOString() : null });
      }
    }
    return true;
  });
  const limited = audience.limit ? Math.min(count, audience.limit) : count;
  return { count: limited, matched: count, withPushToken: reachable, eligibleNow, withoutToken, quietHours, frequencyCapped,
    frequencyCapHours, sample, scanned: res.scanned, truncated: !res.complete };
}

/** One equality filter Firestore can serve from its automatic index, when the preset has one. */
function audienceWhere(audience) {
  if (audience && audience.preset === 'pro_users') return ['isPremium', '==', true];
  if (audience && audience.country) return ['country', '==', audience.country];
  return null;
}

// ---------------------------------------------------------------- FCM

function messaging() {
  // eslint-disable-next-line global-require
  return require('firebase-admin/messaging').getMessaging();
}

function buildMessage(campaign) {
  const deepLink = campaign.deepLink || 'orbitara://home';
  return {
    data: {
      type: 'campaign',
      campaignId: String(campaign.id),
      title: String(campaign.title || ''),
      body: String(campaign.body || ''),
      deepLink,
      deep_link: deepLink,
      category: CATEGORY_BY_KEY[campaign.templateKey] || 'DISCOVERY',
    },
    android: {
      priority: 'high',
      ttl: 24 * 3600 * 1000,
      collapseKey: `campaign_${campaign.id}`.slice(0, 60),
    },
    apns: {
      headers: { 'apns-push-type': 'alert', 'apns-priority': '10', 'apns-expiration': String(Math.floor(Date.now() / 1000) + 24 * 3600) },
      payload: {
        aps: { alert: { title: String(campaign.title || ''), body: String(campaign.body || '') }, sound: 'default' },
      },
    },
  };
}

/**
 * Sends one message to many tokens in chunks of 500 (the FCM multicast limit).
 * @returns {Promise<Array<{token, ok, code}>>}
 */
async function sendToTokens(tokens, message) {
  const results = [];
  for (const part of chunk(tokens, FCM_CHUNK)) {
    try {
      const response = await messaging().sendEachForMulticast({ ...message, tokens: part });
      response.responses.forEach((r, i) => {
        results.push({ token: part[i], ok: r.success === true, code: r.error ? (r.error.code || 'unknown') : null });
      });
    } catch (error) {
      console.error('FCM multicast failed:', error.message);
      for (const token of part) results.push({ token, ok: false, code: 'send-failed' });
    }
  }
  return results;
}

async function commitOps(ops) {
  for (const part of chunk(ops, BATCH_OPS)) {
    const batch = db().batch();
    for (const op of part) {
      if (op.kind === 'set') batch.set(op.ref, op.data, op.options || {});
      else batch.update(op.ref, op.data);
    }
    await batch.commit();
  }
}

// ---------------------------------------------------------------- campaign runs

function campaignsCol() {
  return db().collection('notification_campaigns');
}

function statsOf(d) {
  const stats = {};
  for (const k of STAT_KEYS) stats[k] = Number(d[`s_${k}`]) || 0;
  return stats;
}

function toCampaign(id, d) {
  const stats = statsOf(d);
  const status = d.status === 'sent' && stats.sent === 0 ? stats.failed > 0 ? 'failed' : 'not_sent' : d.status;
  return {
    id,
    name: d.name,
    templateId: d.templateId || null,
    title: d.title,
    body: d.body,
    deepLink: d.deepLink || null,
    audience: d.audience || { preset: 'all' },
    schedule: d.schedule || { type: 'now', timezone: 'user' },
    frequencyCapHours: d.frequencyCapHours ?? 24,
    respectQuietHours: true,
    status,
    stats,
    deliveryNote: stats.sent === 0 && ['not_sent', 'failed'].includes(status)
      ? 'No push was accepted by Firebase. Review missing tokens, quiet hours, frequency limits and failures below.'
      : 'Sent counts Firebase acceptance. Delivered and Opened require confirmation from the app.',
    pendingRuns: Array.isArray(d.queue) ? d.queue.length : 0,
    lastRunAt: d.lastRunAtMs ? new Date(d.lastRunAtMs).toISOString() : null,
    createdAt: d.createdAtMs ? new Date(d.createdAtMs).toISOString() : null,
    updatedAt: d.updatedAtMs ? new Date(d.updatedAtMs).toISOString() : null,
    updatedBy: d.updatedBy || null,
  };
}

/** Takes a short exclusive lease on a campaign so two runners never send the same run. */
async function acquireLease(campaignId, holder) {
  const ref = campaignsCol().doc(campaignId);
  return db().runTransaction(async (t) => {
    const snap = await t.get(ref);
    if (!snap.exists) return null;
    const d = snap.data();
    if (d.leaseUntilMs && d.leaseUntilMs > Date.now() && d.leaseHolder !== holder) return null;
    t.set(ref, { leaseUntilMs: Date.now() + LEASE_MS, leaseHolder: holder }, { merge: true });
    return d;
  });
}

async function releaseLease(campaignId, holder) {
  const ref = campaignsCol().doc(campaignId);
  await db().runTransaction(async (t) => {
    const snap = await t.get(ref);
    if (snap.exists && snap.data().leaseHolder === holder) t.set(ref, { leaseUntilMs: 0, leaseHolder: null }, { merge: true });
  }).catch(() => {});
}

/**
 * Processes one queued run spec ({ runId, where?, missingTzOnly?, cursor?, targeted? })
 * until done, the deadline, or the audience limit. Returns { done, spec, stats }.
 */
async function processRun(campaign, spec, deadlineMs) {
  const now = Date.now();
  const capMs = (Number(campaign.frequencyCapHours ?? 24)) * 3600 * 1000;
  const limit = campaign.audience && campaign.audience.limit ? campaign.audience.limit : Infinity;
  const message = buildMessage(campaign);
  const counts = Object.fromEntries(STAT_KEYS.map((k) => [k, 0]));
  let targeted = Number(spec.targeted) || 0;
  let reachedLimit = false;
  const ref = campaignsCol().doc(campaign.id);

  const res = await scanUsers({
    where: spec.where || audienceWhere(campaign.audience),
    startAfterId: spec.cursor || null,
    maxScan: Infinity,
    deadlineMs,
  }, async (docs, lastId) => {
    const eligible = [];
    for (const d of docs) {
      const u = d.data();
      if (spec.missingTzOnly && userOffset(u) !== null) continue;
      if (!isReachableAccount(u) || !matchesAudience(u, campaign.audience, now)) continue;
      if (targeted >= limit) { reachedLimit = true; break; }
      targeted += 1;
      counts.targeted += 1;
      if (!u.fcmToken || typeof u.fcmToken !== 'string') { counts.noToken += 1; continue; }
      if (capMs > 0 && Number(u.lastCampaignAtMs) > now - capMs) { counts.skippedFrequencyCap += 1; continue; }
      if (isQuietHoursFor(u, Date.now())) { counts.skippedQuietHours += 1; continue; }
      eligible.push({ uid: d.id, token: u.fcmToken });
    }
    const users = db().collection('users');
    const deliveries = db().collection('notification_deliveries');
    const sentAtMs = Date.now();
    // 1. Claim (at most once), and move the cursor past this page.
    const claim = [];
    for (const e of eligible) {
      claim.push({
        kind: 'set',
        ref: deliveries.doc(`${campaign.id}__${e.uid}`),
        data: {
          campaignId: campaign.id, templateId: campaign.templateId || null, uid: e.uid, runId: spec.runId,
          sentAtMs, status: 'pending', delivered: false, opened: false, clicked: false, converted: false,
          sendCount: FieldValue.increment(1),
        },
        options: { merge: true },
      });
      claim.push({ kind: 'set', ref: users.doc(e.uid), data: { lastCampaignAtMs: sentAtMs }, options: { merge: true } });
    }
    await commitOps(claim);
    spec.cursor = lastId;
    spec.targeted = targeted;
    // 2. Send.
    const results = eligible.length ? await sendToTokens(eligible.map((e) => e.token), message) : [];
    // 3. Record outcomes.
    const after = [];
    results.forEach((r, i) => {
      const e = eligible[i];
      if (r.ok) counts.sent += 1; else counts.failed += 1;
      after.push({
        kind: 'set',
        ref: deliveries.doc(`${campaign.id}__${e.uid}`),
        data: { status: r.ok ? 'sent' : 'failed', error: r.ok ? null : r.code },
        options: { merge: true },
      });
      if (!r.ok && INVALID_TOKEN_CODES.has(r.code)) {
        after.push({ kind: 'set', ref: users.doc(e.uid), data: { fcmToken: FieldValue.delete() }, options: { merge: true } });
      }
    });
    const statPatch = {};
    for (const k of STAT_KEYS) if (counts[k]) statPatch[`s_${k}`] = FieldValue.increment(counts[k]);
    after.push({ kind: 'set', ref, data: { ...statPatch, progressCursor: lastId, updatedAtMs: Date.now() }, options: { merge: true } });
    await commitOps(after);
    for (const k of STAT_KEYS) counts[k] = 0; // already persisted
    return !reachedLimit;
  });
  const done = reachedLimit || res.complete;
  return { done, spec };
}

function utcDate(ms) {
  return new Date(ms).toISOString().slice(0, 10);
}

/** Local date and minute-of-day in an IANA zone. */
function zonedNow(nowMs, timeZone) {
  const parts = new Intl.DateTimeFormat('en-CA', {
    timeZone, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23',
  }).formatToParts(new Date(nowMs));
  const get = (t) => parts.find((p) => p.type === t).value;
  return { date: `${get('year')}-${get('month')}-${get('day')}`, minute: Number(get('hour')) * 60 + Number(get('minute')) };
}

/**
 * Offsets (minutes east of UTC, 15-minute grid) whose local HH:MM fell in (fromMs, toMs].
 * Returns [{ offset, localDate }].
 */
function dueOffsets(timeHHMM, fromMs, toMs) {
  const target = hhmmToMinutes(timeHHMM);
  const out = [];
  for (let offset = -720; offset <= 840; offset += 15) {
    for (const dayShift of [-1, 0]) {
      const localDate = utcDate(toMs + offset * 60000 + dayShift * 86400000);
      const at = Date.parse(`${localDate}T00:00:00Z`) + target * 60000 - offset * 60000;
      if (at > fromMs && at <= toMs) out.push({ offset, localDate });
    }
  }
  return out;
}

/** Adds due run specs to each scheduled campaign. Pure on the campaign doc; returns a patch. */
function planRuns(d, nowMs) {
  const schedule = d.schedule || {};
  const queue = Array.isArray(d.queue) ? [...d.queue] : [];
  const patch = {};
  if (d.status !== 'scheduled') return null;
  if (schedule.type === 'once') {
    const at = Date.parse(schedule.at);
    if (Number.isFinite(at) && at <= nowMs && !d.lastRunId) {
      queue.push({ runId: 'once' });
      patch.lastRunId = 'once';
      patch.status = 'sending';
    }
  } else if (schedule.type === 'daily') {
    if (schedule.timezone === 'user') {
      const from = Math.max(Number(d.dailyCursorMs) || (nowMs - 15 * 60000), nowMs - DAILY_CATCH_UP_MS);
      for (const { offset, localDate } of dueOffsets(schedule.time, from, nowMs)) {
        const runId = `${localDate}@${offset}`;
        queue.push({ runId, where: ['tzOffsetMinutes', '==', offset] });
        if (offset === defaultTzOffset()) queue.push({ runId: `${localDate}@default`, missingTzOnly: true });
      }
      patch.dailyCursorMs = nowMs;
    } else {
      const tz = schedule.timezone || 'UTC';
      const { date, minute } = zonedNow(nowMs, tz);
      const target = hhmmToMinutes(schedule.time);
      if (minute >= target && d.lastRunDate !== date) {
        patch.lastRunDate = date;
        if ((minute - target) * 60000 <= DAILY_CATCH_UP_MS) queue.push({ runId: date });
      }
    }
  }
  if (queue.length === (Array.isArray(d.queue) ? d.queue.length : 0) && !Object.keys(patch).length) return null;
  patch.queue = queue;
  return patch;
}

/**
 * Runs queued work for one campaign under a lease, until the deadline.
 * @returns {Promise<{ processed: boolean, status?: string }>}
 */
async function drainCampaign(campaignId, deadlineMs) {
  const holder = crypto.randomUUID();
  const d = await acquireLease(campaignId, holder);
  if (!d) return { processed: false };
  const ref = campaignsCol().doc(campaignId);
  try {
    let queue = Array.isArray(d.queue) ? [...d.queue] : [];
    let template = null;
    if (d.templateId) {
      const t = await db().collection('notification_templates').doc(d.templateId).get();
      template = t.exists ? t.data() : null;
    }
    const campaign = {
      ...d,
      id: campaignId,
      title: d.title || (template && template.title),
      body: d.body || (template && template.body),
      deepLink: d.deepLink || (template && template.deepLink) || 'orbitara://home',
      templateKey: template ? template.key : null,
    };
    while (queue.length && Date.now() < deadlineMs) {
      const fresh = (await ref.get()).data();
      if (!fresh || fresh.status === 'paused' || fresh.status === 'cancelled') break;
      const spec = queue[0];
      const { done } = await processRun(campaign, spec, deadlineMs);
      if (done) queue = queue.slice(1);
      else queue[0] = spec;
      await ref.set({ queue, lastRunAtMs: Date.now(), leaseUntilMs: Date.now() + LEASE_MS }, { merge: true });
      if (!done) break;
    }
    const latest = (await ref.get()).data() || {};
    let status = latest.status;
    if (!queue.length && status === 'sending') {
      const stats = statsOf(latest);
      status = (d.schedule && d.schedule.type === 'daily') ? 'scheduled' : stats.sent > 0 ? 'sent' : stats.failed > 0 ? 'failed' : 'not_sent';
      await ref.set({ status, updatedAtMs: Date.now() }, { merge: true });
    }
    return { processed: true, status };
  } finally {
    await releaseLease(campaignId, holder);
  }
}

/** Scheduler entry: plans due runs and drains queues. Safe to run every few minutes. */
async function dispatchDueCampaigns({ nowMs = Date.now(), budgetMs = 240 * 1000 } = {}) {
  const deadline = Date.now() + budgetMs;
  const snap = await campaignsCol().where('status', 'in', ['scheduled', 'sending']).get();
  const summary = { planned: 0, drained: 0 };
  for (const doc of snap.docs) {
    const d = doc.data();
    const patch = planRuns(d, nowMs);
    if (patch) {
      if (patch.queue.length && d.schedule && d.schedule.type === 'daily') patch.status = 'sending';
      await doc.ref.set({ ...patch, updatedAtMs: Date.now() }, { merge: true });
      summary.planned += 1;
    }
    const queueLen = patch ? patch.queue.length : (Array.isArray(d.queue) ? d.queue.length : 0);
    if (queueLen && Date.now() < deadline) {
      const r = await drainCampaign(doc.id, deadline);
      if (r.processed) summary.drained += 1;
    }
  }
  return summary;
}

// ---------------------------------------------------------------- events

const EVENT_KIND = {
  delivered: 'delivered', received: 'delivered', notification_received: 'delivered',
  opened: 'opened', notification_opened: 'opened',
  clicked: 'clicked', notification_clicked: 'clicked',
  converted: 'converted', purchase: 'converted',
};
const IMPLIES = { delivered: [], opened: ['delivered'], clicked: ['delivered', 'opened'], converted: [] };
const CONVERSION_WINDOW_MS = 7 * 24 * 3600 * 1000;

/**
 * Marks a delivery delivered/opened/clicked/converted once and moves the campaign counters.
 * A conversion only counts after the notification was opened, within 7 days of the send.
 * Never throws. Returns whether anything changed.
 */
async function recordNotificationEvent(uid, campaignId, kind) {
  try {
    const k = EVENT_KIND[kind];
    if (!k || typeof uid !== 'string' || !uid || uid.length > 128) return false;
    if (typeof campaignId !== 'string' || !/^[A-Za-z0-9_-]{1,80}$/.test(campaignId)) return false;
    const deliveryRef = db().collection('notification_deliveries').doc(`${campaignId}__${uid}`);
    const result = await db().runTransaction(async (t) => {
      const snap = await t.get(deliveryRef);
      if (!snap.exists) return false;
      const d = snap.data();
      if (k === 'converted' && (!d.opened || Date.now() - Number(d.sentAtMs) > CONVERSION_WINDOW_MS)) return false;
      const newly = [...IMPLIES[k], k].filter((f) => d[f] !== true);
      if (!newly.length) return false;
      const patch = {};
      const inc = {};
      for (const f of newly) {
        patch[f] = true;
        patch[`${f}AtMs`] = Date.now();
        inc[`s_${f}`] = FieldValue.increment(1);
      }
      t.set(deliveryRef, patch, { merge: true });
      return d.test ? 'test' : inc;
    });
    if (!result) return false;
    // A campaign reaches every reader at once, so its totals go through the counter buffer
    // instead of the per-reader transaction.
    if (result !== 'test') await addCounters('notification_campaigns', campaignId, result);
    return true;
  } catch (error) {
    console.error('recordNotificationEvent failed:', error.message);
    return false;
  }
}

/** Sends a test message to the devices of the app account with this email. */
async function sendTestToEmail(email, { title, body, deepLink }) {
  const snap = await db().collection('users').where('email', '==', email).limit(5).get();
  const tokens = [...new Set(snap.docs.map((d) => d.data().fcmToken).filter((t) => typeof t === 'string' && t))];
  if (!tokens.length) return { sent: 0, devices: 0, accounts: snap.size };
  const message = buildMessage({ id: 'test', title, body, deepLink: deepLink || 'orbitara://home', templateKey: null });
  message.data.type = 'campaign_test';
  const results = await sendToTokens(tokens, message);
  const invalid = new Set(results.filter((r) => !r.ok && INVALID_TOKEN_CODES.has(r.code)).map((r) => r.token));
  for (const d of snap.docs) {
    if (invalid.has(d.data().fcmToken)) await d.ref.set({ fcmToken: FieldValue.delete() }, { merge: true });
  }
  return { sent: results.filter((r) => r.ok).length, devices: tokens.length, accounts: snap.size, errors: results.filter((r) => !r.ok).map((r) => r.code) };
}

module.exports = {
  DEFAULT_TEMPLATES,
  PRESETS,
  CAMPAIGN_STATUSES,
  STAT_KEYS,
  CATEGORY_BY_KEY,
  validateTemplate,
  validateCampaign,
  validateAudience,
  ensureDefaultTemplates,
  toTemplate,
  toCampaign,
  matchesAudience,
  isReachableAccount,
  previewAudience,
  isQuietHoursFor,
  inWindow,
  chunk,
  buildMessage,
  sendToTokens,
  planRuns,
  dueOffsets,
  drainCampaign,
  dispatchDueCampaigns,
  recordNotificationEvent,
  sendTestToEmail,
  toMillis,
};
