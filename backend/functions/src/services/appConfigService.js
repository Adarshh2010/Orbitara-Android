/**
 * App configuration (`remote_config/app`): version gates, maintenance, announcement,
 * support/legal links and defaults the app reads through the public GET /app-config.
 *
 * Defaults mirror what the Android app does today when it has no server config, so an
 * empty document changes nothing: support@orbitara.app (the address in the app), morning
 * notification at 08:00 with evening on (NotificationPreferenceManager), 3 per day
 * (NotificationFrequencyController's normal-priority cap in "all" mode). The app has no
 * hosted privacy/terms URL yet, so those default to null rather than an invented address.
 */

const { readConfigDoc } = require('./remoteConfigStore');
const { createAsyncCache } = require('./asyncCache');
const { validator, EMAIL_RE } = require('../admin/controlUtil');

const CACHE_MS = 60 * 1000;

const DEFAULT_APP_CONFIG = Object.freeze({
  minSupportedVersionCode: 0,
  latestVersionCode: null,
  maintenance: { enabled: false, message: '' },
  announcement: { enabled: false, title: '', body: '', link: '', level: 'info' },
  supportEmail: 'support@orbitara.app',
  privacyUrl: null,
  termsUrl: null,
  featureDefaults: {},
  notificationDefaults: { morningTime: '08:00', eveningEnabled: true, maxPerDay: 3 },
});

const FIELDS = Object.keys(DEFAULT_APP_CONFIG);
const HHMM_RE = /^([01]\d|2[0-3]):[0-5]\d$/;
const FEATURE_KEY_RE = /^[a-z][a-z0-9_]{1,39}$/;

function clone(x) {
  return JSON.parse(JSON.stringify(x));
}

/** Stored doc merged over defaults, metadata included. */
function mergeAppConfig(stored) {
  const base = clone(DEFAULT_APP_CONFIG);
  if (!stored) return { ...base, version: 0, updatedAt: null, updatedBy: null };
  const out = { ...base };
  for (const key of FIELDS) {
    if (stored[key] === undefined) continue;
    const isObj = base[key] && typeof base[key] === 'object' && !Array.isArray(base[key]);
    out[key] = isObj && key !== 'featureDefaults' ? { ...base[key], ...stored[key] } : stored[key];
  }
  out.version = stored.version || 0;
  out.updatedAt = stored.updatedAt || null;
  out.updatedBy = stored.updatedBy || null;
  return out;
}

/**
 * Validates a full or partial update and returns the complete next config (without meta).
 * Throws ValidationError listing every problem.
 */
function validateAppConfig(body, currentMerged) {
  const v = validator();
  const next = {};
  for (const key of FIELDS) next[key] = clone(currentMerged[key]);
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    v.fail('Body must be a JSON object');
    v.done();
  }
  for (const key of Object.keys(body)) {
    if (key !== 'reason' && !FIELDS.includes(key)) v.fail(`Unknown field: ${key}`);
  }

  if (body.minSupportedVersionCode !== undefined) {
    next.minSupportedVersionCode = v.int(body.minSupportedVersionCode, 'minSupportedVersionCode', { min: 0, max: 2100000000, required: true });
  }
  if (body.latestVersionCode !== undefined) {
    next.latestVersionCode = body.latestVersionCode === null
      ? null
      : v.int(body.latestVersionCode, 'latestVersionCode', { min: 1, max: 2100000000 });
  }
  if (Number.isInteger(next.latestVersionCode) && next.minSupportedVersionCode > next.latestVersionCode) {
    v.fail('minSupportedVersionCode cannot be above latestVersionCode');
  }

  if (body.maintenance !== undefined) {
    const m = body.maintenance || {};
    if (typeof m !== 'object' || Array.isArray(m)) v.fail('maintenance must be an object');
    else {
      const enabled = v.bool(m.enabled, 'maintenance.enabled');
      const message = v.str(m.message, 'maintenance.message', { max: 300 });
      if (enabled !== undefined) next.maintenance.enabled = enabled;
      if (message !== undefined) next.maintenance.message = message;
    }
  }
  if (next.maintenance.enabled && !next.maintenance.message) {
    v.fail('maintenance.message is required while maintenance is on (people need to know why)');
  }

  if (body.announcement !== undefined) {
    const a = body.announcement || {};
    if (typeof a !== 'object' || Array.isArray(a)) v.fail('announcement must be an object');
    else {
      const enabled = v.bool(a.enabled, 'announcement.enabled');
      const title = v.str(a.title, 'announcement.title', { max: 80 });
      const text = v.str(a.body, 'announcement.body', { max: 500 });
      let link;
      if (a.link !== undefined && a.link !== null && a.link !== '') {
        link = v.str(a.link, 'announcement.link', { max: 500 });
        if (link && !/^(orbitara:\/\/|https:\/\/)/.test(link)) v.fail('announcement.link must be an https:// or orbitara:// link');
      } else if (a.link !== undefined) link = '';
      const level = v.oneOf(a.level, 'announcement.level', ['info', 'warning', 'critical']);
      if (enabled !== undefined) next.announcement.enabled = enabled;
      if (title !== undefined) next.announcement.title = title;
      if (text !== undefined) next.announcement.body = text;
      if (link !== undefined) next.announcement.link = link;
      if (level !== undefined) next.announcement.level = level;
    }
  }
  if (next.announcement.enabled && (!next.announcement.title || !next.announcement.body)) {
    v.fail('announcement.title and announcement.body are required while the announcement is on');
  }

  if (body.supportEmail !== undefined) {
    const email = v.str(body.supportEmail, 'supportEmail', { max: 200, required: true });
    if (email && !EMAIL_RE.test(email)) v.fail('supportEmail must be an email address');
    else if (email) next.supportEmail = email.toLowerCase();
  }
  for (const key of ['privacyUrl', 'termsUrl']) {
    if (body[key] === undefined) continue;
    if (body[key] === null || body[key] === '') { next[key] = null; continue; }
    const u = v.url(body[key], key);
    if (u) next[key] = u;
  }

  if (body.featureDefaults !== undefined) {
    const f = body.featureDefaults;
    if (!f || typeof f !== 'object' || Array.isArray(f)) v.fail('featureDefaults must be an object of { feature: true|false }');
    else {
      const entries = Object.entries(f);
      if (entries.length > 50) v.fail('featureDefaults can hold at most 50 entries');
      const out = {};
      for (const [k, val] of entries.slice(0, 50)) {
        if (!FEATURE_KEY_RE.test(k)) v.fail(`featureDefaults key "${k.slice(0, 40)}" is invalid`);
        else if (typeof val !== 'boolean') v.fail(`featureDefaults.${k} must be true or false`);
        else out[k] = val;
      }
      next.featureDefaults = out;
    }
  }

  if (body.notificationDefaults !== undefined) {
    const n = body.notificationDefaults || {};
    if (typeof n !== 'object' || Array.isArray(n)) v.fail('notificationDefaults must be an object');
    else {
      const morningTime = v.str(n.morningTime, 'notificationDefaults.morningTime', { max: 5, pattern: HHMM_RE });
      const eveningEnabled = v.bool(n.eveningEnabled, 'notificationDefaults.eveningEnabled');
      const maxPerDay = v.int(n.maxPerDay, 'notificationDefaults.maxPerDay', { min: 0, max: 10 });
      if (morningTime !== undefined) next.notificationDefaults.morningTime = morningTime;
      if (eveningEnabled !== undefined) next.notificationDefaults.eveningEnabled = eveningEnabled;
      if (maxPerDay !== undefined) next.notificationDefaults.maxPerDay = maxPerDay;
    }
  }

  v.done();
  return next;
}

const readCache = createAsyncCache({ ttlMs: CACHE_MS, maxEntries: 1 });
let lastGood = null;
let cacheGeneration = 0;

async function loadAppConfig({ fresh = false } = {}) {
  const generation = cacheGeneration;
  const load = async () => {
    const value = mergeAppConfig(await readConfigDoc('app'));
    if (generation === cacheGeneration) lastGood = value;
    return value;
  };
  try {
    // Admin edits must read the current stored value, never a cached or pending read.
    return await (fresh ? load() : readCache.get('app', load));
  } catch (error) {
    if (fresh) throw new (require('../admin/dataReads').AdminDataError)('Current app settings could not be loaded. Please retry before editing.');
    console.error('app config load failed:', error.message);
    return lastGood || mergeAppConfig(null);
  }
}

function clearAppConfigCache() {
  cacheGeneration += 1;
  lastGood = null;
  readCache.clear();
}

module.exports = {
  DEFAULT_APP_CONFIG,
  FIELDS,
  mergeAppConfig,
  validateAppConfig,
  loadAppConfig,
  clearAppConfigCache,
};
