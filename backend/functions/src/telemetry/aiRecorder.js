/**
 * Records every model call: `ai_calls` (one document per call), `ai_daily` (increments)
 * and `prompt_versions` (first time a feature's prompt version is seen).
 *
 * The provider wrappers in services/aiService.js call `recordAiCall` after each call with
 * what they know (provider, model, ok/error, latency, tokens, fallback). The *feature* is
 * resolved here, because the lowest-level call does not know which product feature it
 * serves:
 *   1. an explicit `feature` from the caller,
 *   2. a known call label (the follow-up chips, the horoscope JSON retry),
 *   3. the feature set by `runWithAiContext` higher up (generateOracleResponse sets it
 *      from taskType), or
 *   4. the route of the HTTP request in flight (captured by `aiContextMiddleware`),
 *   5. otherwise "other".
 *
 * Recording is fire-and-forget: it runs after the caller's promise settles, every write
 * is caught, and nothing here can throw into or slow the user's request.
 */

const { AsyncLocalStorage } = require('node:async_hooks');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { addCounters } = require('./counterBuffer');
const pricing = require('../pricing');
const promptVersions = require('./promptVersions');
const { dateId, hourId, uidHash, safeKey, scrubMessage, DAY_MS } = require('./util');

const AI_CALL_TTL_MS = 30 * DAY_MS;

const contextStore = new AsyncLocalStorage();

/** Route path -> feature, for calls made while serving an HTTP request. */
const ROUTE_FEATURES = [
  [/^\/ask\b/, 'ask'],
  [/^\/palmistry\b/, 'palmistry'],
  [/^\/report-writing\b/, 'report-writing'],
  [/^\/compatibility-report\b/, 'compatibility'],
  [/horoscope/i, 'daily-horoscope'],
];

/** Call labels (callOpenRouter's `options.label`) that name their feature. */
const LABEL_FEATURES = {
  followUps: 'ask-followups',
  'daily-horoscope-json': 'daily-horoscope',
};

/** Labels that are, by construction, a second attempt after a failed primary. */
const FALLBACK_LABELS = new Set(['generateOracleResponse-Fallback', 'daily-horoscope-json']);

/** Runs `fn` with extra AI context (feature, category, fallback) for the calls inside it. */
function runWithAiContext(patch, fn) {
  const parent = contextStore.getStore() || {};
  return contextStore.run({ ...parent, ...patch }, fn);
}

/**
 * Express middleware that makes the current request visible to AI calls made while
 * serving it (route -> feature, req.user.uid -> uidHash). Install after body parsing.
 */
function aiContextMiddleware(req, res, next) {
  contextStore.run({ req }, () => next());
}

function featureFromRoute(req) {
  const p = String((req && (req.path || req.url)) || '');
  for (const [re, feature] of ROUTE_FEATURES) if (re.test(p)) return feature;
  return null;
}

function resolveFeature(explicit, label, ctx) {
  if (explicit) return explicit;
  if (label && LABEL_FEATURES[label]) return LABEL_FEATURES[label];
  if (ctx.feature) return ctx.feature;
  return featureFromRoute(ctx.req) || 'other';
}

/** Model id used for pricing: the canonical id pricing.js knows. */
function costModelId(provider, model) {
  if (provider === 'gemini') {
    const id = `google/${String(model || '').replace(/^google\//, '')}`;
    return pricing.MODEL_COSTS[id] ? id : pricing.FAILOVER_MODEL;
  }
  return model;
}

/**
 * The record that will be stored, from what the provider wrapper knows. Pure (exported
 * for tests).
 */
function buildRecord(input, ctx = {}, now = Date.now()) {
  const provider = String(input.provider || 'unknown').slice(0, 30);
  const model = String(input.model || 'unknown').slice(0, 80);
  const feature = safeKey(resolveFeature(input.feature, input.label, ctx), 40);
  const inputTokens = Number(input.inputTokens);
  const outputTokens = Number(input.outputTokens);
  const tokensMeasured = Number.isFinite(inputTokens) && Number.isFinite(outputTokens);
  const reported = typeof input.reportedCostUsd === 'number' && Number.isFinite(input.reportedCostUsd) && input.reportedCostUsd >= 0;
  const costUsd = reported ? input.reportedCostUsd : tokensMeasured
    ? pricing.estimateCallCost(costModelId(provider, model), inputTokens, outputTokens)
    : null;
  const user = ctx.req && ctx.req.user;
  const uid = user && !user.isService ? user.uid : input.uid;
  const category = input.category || ctx.category || null;
  return {
    at: new Date(now),
    atMs: now,
    dateId: dateId(now),
    hourId: hourId(now),
    feature,
    category: category ? String(category).slice(0, 40) : null,
    model,
    provider,
    label: input.label ? String(input.label).slice(0, 60) : null,
    ok: input.ok === true,
    ...(input.ok === true ? {} : { error: scrubMessage(input.error && (input.error.message || input.error), 200) || 'error' }),
    latencyMs: Math.max(0, Math.round(Number(input.latencyMs) || 0)),
    inputTokens: tokensMeasured ? inputTokens : 0,
    outputTokens: tokensMeasured ? outputTokens : 0,
    tokensMeasured,
    // Prompt caching, as the provider reported it (null when it reported nothing).
    cachedTokens: Number.isFinite(Number(input.cachedTokens)) ? Number(input.cachedTokens) : null,
    cacheWriteTokens: Number.isFinite(Number(input.cacheWriteTokens)) ? Number(input.cacheWriteTokens) : null,
    costUsd,
    costSource: reported ? 'openrouter' : tokensMeasured ? 'estimate' : 'unknown',
    generationId: typeof input.generationId === 'string' ? input.generationId.slice(0, 128) : null,
    fallback: Boolean(input.fallback || ctx.fallback || (input.label && FALLBACK_LABELS.has(input.label))),
    promptVersion: promptVersions.versionFor(feature),
    uidHash: uidHash(uid),
    expireAt: new Date(now + AI_CALL_TTL_MS),
  };
}

/** The ai_daily increment patch for one record. Pure (exported for tests). */
function dailyPatch(rec) {
  const inc = (n) => FieldValue.increment(n);
  const fail = rec.ok ? 0 : 1;
  const cost = rec.costUsd || 0;
  return {
    date: rec.dateId,
    requests: inc(1),
    failures: inc(fail),
    latencySumMs: inc(rec.latencyMs),
    costUsd: inc(cost),
    tokensIn: inc(rec.inputTokens),
    tokensOut: inc(rec.outputTokens),
    fallbacks: inc(rec.fallback ? 1 : 0),
    models: { [safeKey(rec.model)]: { name: rec.model, n: inc(1), f: inc(fail), cost: inc(cost), lat: inc(rec.latencyMs) } },
    features: { [rec.feature]: { n: inc(1), f: inc(fail), cost: inc(cost) } },
    hours: { [rec.hourId.slice(11, 13)]: { n: inc(1), f: inc(fail), lat: inc(rec.latencyMs), cost: inc(cost) } },
  };
}

const seenVersions = new Set();

async function notePromptVersion(db, feature, version, now) {
  const id = `${feature}__${version}`;
  if (seenVersions.has(id)) return;
  seenVersions.add(id);
  if (seenVersions.size > 500) seenVersions.clear();
  const ref = db.collection('prompt_versions').doc(id);
  const snap = await ref.get();
  if (snap.exists) return;
  await ref.set({ feature, version, firstSeenAt: new Date(now), firstSeenAtMs: now });
}

async function write(rec) {
  const db = getFirestore();
  await Promise.all([
    db.collection('ai_calls').doc().set(rec),
    // Every model call adds to the same day's document, so it goes through the counter buffer.
    addCounters('ai_daily', rec.dateId, dailyPatch(rec)),
    notePromptVersion(db, rec.feature, rec.promptVersion, rec.atMs),
  ]);
}

const inflight = new Set();
let lastWarnAt = 0;

/** One warning per minute at most: a missing Firestore (unit tests, local scripts) is not news. */
function warn(message, error) {
  if (Date.now() - lastWarnAt < 60_000) return;
  lastWarnAt = Date.now();
  console.warn(message, error && error.message);
}

/**
 * Records one model call. Never throws, never awaits Firestore on the caller's path.
 * @returns {Promise<void>} settles when the writes finish (tests await it; callers do not)
 */
function recordAiCall(input) {
  if (process.env.TELEMETRY_DISABLED === 'true') return Promise.resolve();
  let rec;
  try {
    rec = buildRecord(input || {}, contextStore.getStore() || {});
  } catch (error) {
    warn('[telemetry] ai record build failed:', error);
    return Promise.resolve();
  }
  const p = new Promise((resolve) => setImmediate(resolve))
    .then(() => write(rec))
    .catch((error) => warn('[telemetry] ai call write failed:', error))
    .finally(() => inflight.delete(p));
  inflight.add(p);
  return p;
}

/** Tests: wait for every pending AI record write. */
async function drain() {
  while (inflight.size) await Promise.all([...inflight]);
}

function _reset() {
  seenVersions.clear();
}

module.exports = {
  recordAiCall,
  runWithAiContext,
  aiContextMiddleware,
  buildRecord,
  dailyPatch,
  resolveFeature,
  drain,
  _reset,
};
