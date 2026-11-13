/**
 * Paywall copy overrides and A/B experiments (`remote_config/paywall`), and per-variant
 * experiment counters (`paywall_experiment_stats/{expId}`).
 *
 * Placements start empty: a null field means "the app's built-in copy", so a fresh install
 * of this backend changes nothing on screen. Experiments override placement fields per
 * variant; assignment is deterministic: sha256(`${uid}:${expId}`) mod totalWeight picks the
 * variant, so a user sees the same variant on every device session and instance.
 *
 * Results are app-reported behavior, not store receipts. Server validation checks the
 * running experiment and deterministic assignment; a reported purchaser needs a recorded
 * view. Client-supplied money is never treated as revenue. Version 2 counters remain
 * separate from legacy counters whose assignment and view linkage were not checked.
 */

const crypto = require('node:crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { addCounters } = require('../telemetry/counterBuffer');
const { readConfigDoc } = require('./remoteConfigStore');
const { createAsyncCache } = require('./asyncCache');
const { validator } = require('../admin/controlUtil');

const PLACEMENTS = Object.freeze(['pro', 'compatibility', 'natal', 'ask', 'forecast2027', 'tarot']);
const PLACEMENT_FIELDS = Object.freeze(['headline', 'subtitle', 'benefits', 'cta', 'productOrder', 'priceDisplay', 'trialMessaging', 'enabled']);
const PRICE_DISPLAY = Object.freeze(['total', 'per_week', 'per_month']);
const PRODUCT_ID_RE = /^[A-Za-z0-9._:-]{1,100}$/;
const EXP_ID_RE = /^[A-Za-z0-9_-]{1,40}$/;
const VARIANT_ID_RE = /^[A-Z]$/;
const CACHE_MS = 60 * 1000;

function emptyPlacement() {
  return {
    headline: null,
    subtitle: null,
    benefits: null,
    cta: null,
    productOrder: null,
    priceDisplay: null,
    trialMessaging: null,
    enabled: true,
  };
}

function mergePaywall(stored) {
  const placements = {};
  for (const p of PLACEMENTS) {
    placements[p] = { ...emptyPlacement(), ...(((stored && stored.placements) || {})[p] || {}) };
  }
  const experiments = Object.values((stored && stored.experiments) || {})
    .filter((e) => e && EXP_ID_RE.test(String(e.id)))
    .sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')));
  return {
    placements,
    experiments,
    version: (stored && stored.version) || 0,
    updatedAt: (stored && stored.updatedAt) || null,
    updatedBy: (stored && stored.updatedBy) || null,
  };
}

/**
 * Validates placement fields. `partial` (experiment overrides) only checks what is present;
 * otherwise missing fields are left as they were. Returns only the provided fields.
 * `null` clears a field back to the app's built-in copy.
 */
function validatePlacementFields(body, v, prefix = '') {
  const out = {};
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    v.fail(`${prefix || 'placement'} must be an object`);
    return out;
  }
  for (const key of Object.keys(body)) {
    if (key !== 'reason' && !PLACEMENT_FIELDS.includes(key)) v.fail(`Unknown placement field: ${prefix}${key}`);
  }
  const text = (key, max) => {
    if (body[key] === undefined) return;
    if (body[key] === null || body[key] === '') { out[key] = null; return; }
    const s = v.str(body[key], `${prefix}${key}`, { max });
    if (s !== undefined) out[key] = s;
  };
  text('headline', 80);
  text('subtitle', 160);
  text('cta', 30);
  text('trialMessaging', 120);
  if (body.benefits !== undefined) {
    if (body.benefits === null) out.benefits = null;
    else if (!Array.isArray(body.benefits)) v.fail(`${prefix}benefits must be a list`);
    else if (body.benefits.length > 6) v.fail(`${prefix}benefits can have at most 6 lines`);
    else {
      const list = body.benefits.map((b, i) => v.str(b, `${prefix}benefits[${i}]`, { max: 80, required: true }));
      if (list.every((x) => typeof x === 'string')) out.benefits = list;
    }
  }
  if (body.productOrder !== undefined) {
    if (body.productOrder === null) out.productOrder = null;
    else if (!Array.isArray(body.productOrder)) v.fail(`${prefix}productOrder must be a list of product ids`);
    else if (body.productOrder.length > 8) v.fail(`${prefix}productOrder can have at most 8 products`);
    else if (!body.productOrder.every((p) => typeof p === 'string' && PRODUCT_ID_RE.test(p))) v.fail(`${prefix}productOrder has an invalid product id`);
    else if (new Set(body.productOrder).size !== body.productOrder.length) v.fail(`${prefix}productOrder has duplicates`);
    else out.productOrder = [...body.productOrder];
  }
  if (body.priceDisplay !== undefined) {
    if (body.priceDisplay === null) out.priceDisplay = null;
    else {
      const pd = v.oneOf(body.priceDisplay, `${prefix}priceDisplay`, PRICE_DISPLAY);
      if (pd !== undefined) out.priceDisplay = pd;
    }
  }
  if (body.enabled !== undefined) {
    const e = v.bool(body.enabled, `${prefix}enabled`);
    if (e !== undefined) out.enabled = e;
  }
  return out;
}

/** Validates an experiment create/update body. Returns { name, placement, variants }. */
function validateExperiment(body, existing) {
  const v = validator();
  const b = body || {};
  const name = b.name !== undefined || !existing
    ? v.str(b.name, 'name', { required: true, max: 80 })
    : existing.name;
  const placement = b.placement !== undefined || !existing
    ? v.oneOf(b.placement, 'placement', PLACEMENTS, { required: true })
    : existing.placement;
  let variants = existing ? existing.variants : undefined;
  if (b.variants !== undefined || !existing) {
    if (!Array.isArray(b.variants) || b.variants.length < 2 || b.variants.length > 5) {
      v.fail('variants must be a list of 2 to 5 variants');
    } else {
      const ids = new Set();
      variants = b.variants.map((vr, i) => {
        const id = v.str(vr && vr.id, `variants[${i}].id`, { required: true, max: 1, pattern: VARIANT_ID_RE });
        if (id && ids.has(id)) v.fail(`variants[${i}].id "${id}" is used twice`);
        if (id) ids.add(id);
        const weight = v.int(vr && vr.weight, `variants[${i}].weight`, { min: 1, max: 1000, required: true });
        const overrides = vr && vr.overrides !== undefined
          ? validatePlacementFields(vr.overrides, v, `variants[${i}].overrides.`)
          : {};
        return { id, weight, overrides };
      });
    }
  }
  v.done();
  return { name, placement, variants };
}

function hashUnit(seed) {
  return crypto.createHash('sha256').update(seed).digest().readUInt32BE(0);
}

/** Deterministic variant for (uid, experiment). Null without a uid or variants. */
function assignVariant(uid, experiment) {
  if (!uid || !experiment || !Array.isArray(experiment.variants) || !experiment.variants.length) return null;
  const total = experiment.variants.reduce((s, v) => s + (Number(v.weight) || 0), 0);
  if (total <= 0) return null;
  let point = hashUnit(`${uid}:${experiment.id}`) % total;
  for (const variant of experiment.variants) {
    point -= Number(variant.weight) || 0;
    if (point < 0) return variant.id;
  }
  return experiment.variants[experiment.variants.length - 1].id;
}

/** Only the fields an admin actually set (null = built-in copy, so omitted). */
function setFields(placement) {
  const out = {};
  for (const [k, val] of Object.entries(placement || {})) {
    if (val !== null && val !== undefined) out[k] = val;
  }
  return out;
}

/**
 * The paywall block of /app-config for one user: { placement: overrides + variantId? } and
 * { expId: variantId } for running experiments.
 */
function resolvePaywallFor(merged, uid) {
  const paywall = {};
  const experimentAssignments = {};
  for (const p of PLACEMENTS) paywall[p] = setFields(merged.placements[p]);
  for (const exp of merged.experiments) {
    if (exp.status !== 'running') continue;
    const variantId = assignVariant(uid, exp);
    if (!variantId) continue;
    experimentAssignments[exp.id] = variantId;
    const variant = exp.variants.find((x) => x.id === variantId);
    paywall[exp.placement] = {
      ...paywall[exp.placement],
      ...setFields(variant && variant.overrides),
      experimentId: exp.id,
      variantId,
    };
  }
  return { paywall, experimentAssignments };
}

const readCache = createAsyncCache({ ttlMs: CACHE_MS, maxEntries: 1 });
let lastGood = null;
let cacheGeneration = 0;

async function loadPaywall({ fresh = false } = {}) {
  const generation = cacheGeneration;
  const load = async () => {
    const value = mergePaywall(await readConfigDoc('paywall'));
    if (generation === cacheGeneration) lastGood = value;
    return value;
  };
  try {
    // Admin edits must read the current stored value, never a cached or pending read.
    return await (fresh ? load() : readCache.get('paywall', load));
  } catch (error) {
    if (fresh) throw new (require('../admin/dataReads').AdminDataError)('Current paywall settings could not be loaded. Please retry before editing.');
    console.error('paywall config load failed:', error.message);
    return lastGood || mergePaywall(null);
  }
}

function clearPaywallCache() {
  cacheGeneration += 1;
  lastGood = null;
  readCache.clear();
}

/** Experiments whose stats document this instance has seen with a start time. */
const measurementStarted = new Set();

/** Stamps when counting began for an experiment, once; checked once per instance. */
async function ensureMeasurementStarted(db, statsRef, expId, now) {
  if (measurementStarted.has(expId)) return;
  await db.runTransaction(async (t) => {
    const stats = await t.get(statsRef);
    if (!stats.data()?.measurementStartedAtMs) {
      t.set(statsRef, { measurementVersion: 2, measurementStartedAtMs: now }, { merge: true });
    }
  });
  measurementStarted.add(expId);
  if (measurementStarted.size > 1000) measurementStarted.clear();
}

/**
 * Counts one experiment event. kind: 'view' | 'paywall_viewed' | 'purchase'.
 * With options.uid, a user counts once per variant for views and once for purchases.
 * Never throws (analytics must not break the caller).
 *
 * @returns {Promise<boolean>} whether a counter moved
 */
async function recordExperimentEvent(expId, variantId, kind, amountUsd = 0, options = {}) {
  try {
    if (!EXP_ID_RE.test(String(expId || '')) || !VARIANT_ID_RE.test(String(variantId || ''))) return false;
    const k = kind === 'paywall_viewed' ? 'view' : kind;
    if (k !== 'view' && k !== 'purchase') return false;
    const field = k === 'view' ? 'reportedViews' : 'reportedPurchasers';
    const uid = options && typeof options.uid === 'string' && options.uid;
    if (!uid || uid.length > 128 || uid.includes('/')) return false;
    const db = getFirestore();
    const statsRef = db.collection('paywall_experiment_stats').doc(expId);
    const markerRef = statsRef.collection('seen').doc(`${uid}__${field}`);
    const counted = await db.runTransaction(async (t) => {
      const config = await t.get(db.collection('remote_config').doc('paywall'));
      const experiment = config.exists && config.data().experiments?.[expId];
      if (!experiment || experiment.status !== 'running' || assignVariant(uid, experiment) !== variantId) return false;
      // Overlapping legacy configs can contain several running experiments in a placement.
      // Only the experiment actually resolved into app-config can accept a view.
      const resolved = resolvePaywallFor(mergePaywall(config.data()), uid);
      if (resolved.paywall[experiment.placement]?.experimentId !== expId) return false;
      const marker = await t.get(markerRef);
      if (marker.exists) return false;
      if (k === 'purchase') {
        const view = await t.get(statsRef.collection('seen').doc(`${uid}__reportedViews`));
        if (!view.exists || view.data().variantId !== variantId) return false;
      }
      t.set(markerRef, { variantId, atMs: Date.now() });
      return true;
    });
    if (!counted) return false;
    // Every reader in a running experiment adds to the same stats document, so the counts
    // go through the counter buffer; the per-reader marker above keeps them once per reader.
    const now = Date.now();
    await ensureMeasurementStarted(db, statsRef, expId, now);
    await addCounters('paywall_experiment_stats', expId, {
      [`v_${variantId}_${field}`]: FieldValue.increment(1),
      measurementVersion: 2,
      updatedAtMs: now,
    });
    return true;
  } catch (error) {
    console.error('recordExperimentEvent failed:', error.message);
    return false;
  }
}

/** Standard normal CDF (Abramowitz-Stegun 7.1.26 via erf), |error| < 1.5e-7. */
function normalCdf(z) {
  const sign = z < 0 ? -1 : 1;
  const x = Math.abs(z) / Math.SQRT2;
  const t = 1 / (1 + 0.3275911 * x);
  const y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-x * x);
  return 0.5 * (1 + sign * y);
}

/**
 * Two-proportion z-test (pooled). Returns { z, pValue, confidence } where confidence =
 * 1 - two-sided p. Null when either arm has no views or the pooled rate is 0 or 1.
 */
function twoProportionZTest(x1, n1, x2, n2) {
  if (![x1, n1, x2, n2].every(Number.isInteger)
    || !(n1 > 0) || !(n2 > 0) || x1 < 0 || x2 < 0 || x1 > n1 || x2 > n2) return null;
  const p1 = x1 / n1;
  const p2 = x2 / n2;
  const pooled = (x1 + x2) / (n1 + n2);
  if ([n1 * pooled, n2 * pooled, n1 * (1 - pooled), n2 * (1 - pooled)].some((n) => n < 5)) return null;
  const se = Math.sqrt(pooled * (1 - pooled) * (1 / n1 + 1 / n2));
  if (!(se > 0)) return null;
  const z = (p2 - p1) / se;
  const pValue = 2 * (1 - normalCdf(Math.abs(z)));
  return { z, pValue, confidence: 1 - pValue };
}

/**
 * Exploratory comparisons of app-reported behavior. No billing revenue or guaranteed
 * winner can be inferred from these counters. Old counters stay explicitly unvalidated.
 */
function computeResults(experiment, stats) {
  const s = stats || {};
  const variants = (experiment.variants || []).map((variant) => {
    const views = Number(s[`v_${variant.id}_reportedViews`]) || 0;
    const purchases = Number(s[`v_${variant.id}_reportedPurchasers`]) || 0;
    return { id: variant.id, views, purchases,
      conversion: views > 0 && purchases <= views ? purchases / views : null, revenueUsd: null,
      legacy: { views: Number(s[`v_${variant.id}_views`]) || 0,
        appReportedPurchases: Number(s[`v_${variant.id}_purchases`]) || 0,
        appReportedAmountUsd: s[`v_${variant.id}_revenueUsd`] ?? null } };
  });
  const out = { variants, winner: null, confidence: null, leadingVariant: null,
    source: 'app_reported_behavior', measurementStartedAtMs: s.measurementStartedAtMs || null,
    notes: ['Views and purchase completions are reported by the app. Purchasers are unique users with a recorded view and a server-checked assignment.',
      'These events are not verified store charges. Experiment revenue is unavailable; use Payments or Revenue for recorded receipts.',
      'Legacy counters were not checked against assignment or a prior view and are shown separately.',
      'Comparisons are exploratory two-sided tests against the control, with a Bonferroni adjustment. Repeatedly checking results does not establish a guaranteed winner.'] };
  if (variants.length < 2 || variants.every((v) => v.views === 0)) {
    out.status = 'no_data';
    out.hint = 'No validated app-reported views yet.';
    return out;
  }
  const control = variants[0];
  const threshold = 0.05 / (variants.length - 1);
  for (const v of variants.slice(1)) {
    const test = twoProportionZTest(control.purchases, control.views, v.purchases, v.views);
    v.vsControl = test ? { z: round(test.z, 3), pValue: round(test.pValue, 6),
      adjustedPValue: round(Math.min(1, test.pValue * (variants.length - 1)), 6),
      significant: test.pValue < threshold } : null;
  }
  const ranked = variants.filter((v) => v.conversion !== null).sort((a, b) => b.conversion - a.conversion);
  if (ranked.length > 1 && ranked[0].conversion > ranked[1].conversion) out.leadingVariant = ranked[0].id;
  out.status = 'ok';
  return out;
}

function round(n, d) {
  const f = 10 ** d;
  return Math.round(n * f) / f;
}

module.exports = {
  PLACEMENTS,
  PLACEMENT_FIELDS,
  EXP_ID_RE,
  emptyPlacement,
  mergePaywall,
  validatePlacementFields,
  validateExperiment,
  assignVariant,
  resolvePaywallFor,
  loadPaywall,
  clearPaywallCache,
  recordExperimentEvent,
  normalCdf,
  twoProportionZTest,
  computeResults,
};
