/**
 * Feature flags (`remote_config/flags`) with percentage rollouts.
 *
 * Bucketing: a user is in a flag's rollout when sha256(`${uid}:${key}`) mod 100 < rollout.
 * The hash includes the flag key so one user is not in the first 10% of every rollout, and
 * it is stable, so a user never flips in and out between sessions or instances. Without a
 * uid (signed-out callers) only a 100% rollout counts as on.
 *
 * Server-side checks (isFlagOn) read the doc at most once a minute per instance.
 */

const crypto = require('node:crypto');
const { readConfigDoc } = require('./remoteConfigStore');
const { createAsyncCache } = require('./asyncCache');

const CACHE_MS = 60 * 1000;
const KEY_RE = /^[a-z][a-z0-9_]{1,39}$/;

const DEFAULT_FLAGS = Object.freeze({
  palmistry: { label: 'Palmistry', enabled: true, rollout: 100, description: 'Palm photo readings.' },
  forecast2027: { label: '2027 forecast', enabled: true, rollout: 100, description: 'The paid "Your 2027" report.' },
  sound: { label: 'Sound', enabled: true, rollout: 100, description: 'Ambient sound and notification chimes.' },
  orba: { label: 'Orba', enabled: true, rollout: 100, description: 'The Orba companion experience.' },
  journal: { label: 'Journal', enabled: true, rollout: 100, description: 'The reflection journal.' },
  tarot: { label: 'Tarot', enabled: true, rollout: 100, description: 'Tarot pulls and meanings.' },
  compatibility: { label: 'Compatibility', enabled: true, rollout: 100, description: 'Compatibility previews and reports.' },
  new_ai_model: {
    label: 'New reading model',
    enabled: false,
    rollout: 0,
    description: 'Routes top-tier readings to the model in NEW_AI_MODEL. No effect while NEW_AI_MODEL is unset.',
  },
});

/** 0..99, stable for (uid, key). */
function bucketOf(uid, key) {
  const digest = crypto.createHash('sha256').update(`${uid}:${key}`).digest();
  return digest.readUInt32BE(0) % 100;
}

/** Merges stored flags over defaults into a { key: flag } map. */
function mergeFlags(stored) {
  const out = {};
  for (const [key, def] of Object.entries(DEFAULT_FLAGS)) {
    out[key] = { key, ...def, updatedAt: null, updatedBy: null };
  }
  const flags = (stored && stored.flags) || {};
  for (const [key, flag] of Object.entries(flags)) {
    if (!KEY_RE.test(key) || !flag || typeof flag !== 'object') continue;
    out[key] = { ...(out[key] || { key, label: key, description: '' }), ...flag, key };
  }
  return out;
}

/** Whether a flag is on for this uid (or for anyone, when uid is empty). */
function evaluate(flag, uid) {
  if (!flag || flag.enabled !== true) return false;
  const rollout = Math.max(0, Math.min(100, Number(flag.rollout)));
  if (!Number.isFinite(rollout) || rollout <= 0) return false;
  if (rollout >= 100) return true;
  if (!uid) return false;
  return bucketOf(String(uid), flag.key) < rollout;
}

const readCache = createAsyncCache({ ttlMs: CACHE_MS, maxEntries: 1 });
let lastGood = null;
let cacheGeneration = 0;

async function loadFlags({ fresh = false } = {}) {
  const generation = cacheGeneration;
  const load = async () => {
    const value = mergeFlags(await readConfigDoc('flags'));
    if (generation === cacheGeneration) lastGood = value;
    return value;
  };
  try {
    // Admin edits must read the current stored value, never a cached or pending read.
    return await (fresh ? load() : readCache.get('flags', load));
  } catch (error) {
    if (fresh) throw new (require('../admin/dataReads').AdminDataError)('Current feature flags could not be loaded. Please retry before editing.');
    console.error('flags config load failed:', error.message);
    return lastGood || mergeFlags(null);
  }
}

function clearFlagCache() {
  cacheGeneration += 1;
  lastGood = null;
  readCache.clear();
}

/** Server-side flag check. Never throws: an unreadable config falls back to defaults. */
async function isFlagOn(key, uid) {
  try {
    const flags = await loadFlags();
    return evaluate(flags[key], uid);
  } catch (_) {
    return evaluate(DEFAULT_FLAGS[key] && { key, ...DEFAULT_FLAGS[key] }, uid);
  }
}

/** { key: bool } for every flag, for /app-config. */
async function resolveFlagsFor(uid) {
  const flags = await loadFlags();
  const out = {};
  for (const [key, flag] of Object.entries(flags)) out[key] = evaluate(flag, uid);
  return out;
}

module.exports = {
  DEFAULT_FLAGS,
  KEY_RE,
  bucketOf,
  mergeFlags,
  evaluate,
  loadFlags,
  clearFlagCache,
  isFlagOn,
  resolveFlagsFor,
};
