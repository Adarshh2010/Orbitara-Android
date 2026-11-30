/**
 * AI monitoring (API.md "AI monitoring", permission ai.read).
 *
 * Totals, per-model, per-feature and hourly figures come from `ai_daily` (one document per
 * day, so a 90-day view is 90 reads); prompt versions from `prompt_versions`; recent
 * failures from `ai_calls` (kept 30 days). All written by src/telemetry/aiRecorder.js.
 */

const { getFirestore } = require('firebase-admin/firestore');
const R = require('../../telemetry/readers');
const promptVersions = require('../../telemetry/promptVersions');
const { num, round } = require('../../telemetry/util');
const { allDocuments, requiredRead } = require('../dataReads');

/**
 * Ask prompt caching, from the provider's own numbers on each call (Dec 2026). Calls stored
 * before cache metering have no cachedTokens field and form the "before" rows; calls after it
 * report cache reads and writes. Cost is OpenRouter's charge, which already includes any cache
 * discount or write premium. Pure (exported for tests).
 */
function askCaching(calls) {
  const groups = new Map();
  for (const c of calls) {
    if (!c || c.feature !== 'ask' || c.ok !== true) continue;
    const metered = c.cachedTokens != null;
    const key = `${c.model}|${metered ? 'after' : 'before'}`;
    const g = groups.get(key) || { model: c.model, period: metered ? 'after' : 'before', calls: 0, hits: 0, inputTokens: 0, cachedTokens: 0, cacheWriteTokens: 0, outputTokens: 0, costUsd: 0, priced: 0 };
    g.calls += 1;
    g.inputTokens += num(c.inputTokens);
    g.outputTokens += num(c.outputTokens);
    g.cachedTokens += num(c.cachedTokens);
    g.cacheWriteTokens += num(c.cacheWriteTokens);
    if (num(c.cachedTokens) > 0) g.hits += 1;
    if (typeof c.costUsd === 'number') { g.costUsd += c.costUsd; g.priced += 1; }
    groups.set(key, g);
  }
  return [...groups.values()].map((g) => ({
    model: g.model,
    period: g.period,
    calls: g.calls,
    hitRate: g.period === 'after' ? round(g.hits / g.calls, 4) : null,
    avgInputTokens: Math.round(g.inputTokens / g.calls),
    avgCachedTokens: g.period === 'after' ? Math.round(g.cachedTokens / g.calls) : null,
    avgCacheWriteTokens: g.period === 'after' ? Math.round(g.cacheWriteTokens / g.calls) : null,
    avgOutputTokens: Math.round(g.outputTokens / g.calls),
    avgCostUsd: g.priced ? round(g.costUsd / g.priced, 6) : null,
  })).sort((a, b) => String(a.model).localeCompare(String(b.model)) || (a.period < b.period ? 1 : -1));
}

function register(router, kit) {
  const { requirePermission, safe } = kit;

  router.get('/ai', requirePermission('ai.read'), safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '7d' });
    if (!range) return undefined;
    const db = getFirestore();
    const daysPromise = R.readDaily('ai_daily', range.from, range.to, db);
    const versionsPromise = requiredRead('Prompt versions', () => allDocuments(db.collection('prompt_versions').orderBy('firstSeenAtMs', 'desc'), { idDirection: 'desc' }));
    // This is explicitly a newest-25 list, within the selected range. A failed query
    // must not become "No recent failures" or an arbitrary fallback sample.
    const failuresPromise = requiredRead('Recent AI failures', () => db.collection('ai_calls')
      .where('ok', '==', false).where('atMs', '>=', range.fromMs).where('atMs', '<', range.toMs)
      .orderBy('atMs', 'desc').limit(25).get());

    // The newest 1000 calls in range, for the Ask caching table (calls are kept 30 days).
    const callsPromise = requiredRead('Recent AI calls', () => db.collection('ai_calls')
      .where('atMs', '>=', range.fromMs).where('atMs', '<', range.toMs)
      .orderBy('atMs', 'desc').limit(1000).get());

    const [days, versionsSnap, failuresSnap, callsSnap] = await Promise.all([
      daysPromise,
      versionsPromise,
      failuresPromise,
      callsPromise,
    ]);

    const t = { requests: 0, failures: 0, latencySumMs: 0, costUsd: 0, tokensIn: 0, tokensOut: 0, fallbacks: 0 };
    const models = new Map();
    const features = new Map();
    const series = [];
    for (const [date, d] of [...days.entries()].sort(([a], [b]) => (a < b ? -1 : 1))) {
      for (const k of Object.keys(t)) t[k] += num(d[k]);
      for (const [key, m] of Object.entries(d.models || {})) {
        const name = m.name || key;
        const cur = models.get(name) || { model: name, requests: 0, failures: 0, latencySumMs: 0, costUsd: 0 };
        cur.requests += num(m.n);
        cur.failures += num(m.f);
        cur.latencySumMs += num(m.lat);
        cur.costUsd += num(m.cost);
        models.set(name, cur);
      }
      for (const [feature, f] of Object.entries(d.features || {})) {
        const cur = features.get(feature) || { feature, requests: 0, failures: 0, costUsd: 0 };
        cur.requests += num(f.n);
        cur.failures += num(f.f);
        cur.costUsd += num(f.cost);
        features.set(feature, cur);
      }
      for (const [hh, h] of Object.entries(d.hours || {}).sort(([a], [b]) => (a < b ? -1 : 1))) {
        const n = num(h.n);
        series.push({
          hour: `${date}T${hh}`,
          requests: n,
          failures: num(h.f),
          avgLatencyMs: n ? Math.round(num(h.lat) / n) : null,
          costUsd: round(num(h.cost), 4),
        });
      }
    }

    const has = t.requests > 0;
    const per = (v) => (has ? v / t.requests : null);
    const totals = {
      requests: t.requests,
      success: t.requests - t.failures,
      failures: t.failures,
      avgLatencyMs: has ? Math.round(t.latencySumMs / t.requests) : null,
      avgCostUsd: has ? round(per(t.costUsd), 6) : null,
      totalCostUsd: round(t.costUsd, 4),
      tokensIn: t.tokensIn,
      tokensOut: t.tokensOut,
      fallbackRate: has ? round(per(t.fallbacks), 4) : null,
    };

    return res.json({
      range: { label: range.label, from: range.from, to: range.to },
      ...(has ? {} : { status: 'no_data', hint: 'No model calls recorded in this range yet.' }),
      totals,
      byModel: [...models.values()]
        .map((m) => ({ model: m.model, requests: m.requests, failures: m.failures, avgLatencyMs: m.requests ? Math.round(m.latencySumMs / m.requests) : null, costUsd: round(m.costUsd, 4) }))
        .sort((a, b) => b.requests - a.requests),
      byFeature: [...features.values()]
        .map((f) => ({ ...f, costUsd: round(f.costUsd, 4) }))
        .sort((a, b) => b.requests - a.requests),
      series,
      askCaching: askCaching(callsSnap.docs.map((d) => d.data())),
      askCostBaselineUsd: 0.04,
      promptVersions: versionsSnap.docs.map((d) => {
        const v = d.data();
        return { feature: v.feature, version: v.version, firstSeenAt: new Date(num(v.firstSeenAtMs)).toISOString() };
      }),
      currentPromptVersions: promptVersions.allVersions(),
      recentFailures: failuresSnap.docs.map((d) => {
        const c = d.data();
        return { at: new Date(num(c.atMs)).toISOString(), feature: c.feature, model: c.model, provider: c.provider, error: c.error || 'error', fallback: c.fallback === true };
      }),
    });
  }));
}

module.exports = { register, askCaching };
