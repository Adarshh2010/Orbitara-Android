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

function register(router, kit) {
  const { requirePermission, safe } = kit;

  router.get('/ai', requirePermission('ai.read'), safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '7d' });
    if (!range) return undefined;
    const db = getFirestore();
    const daysPromise = R.readDaily('ai_daily', range.from, range.to, db).catch((err) => {
      console.warn('readDaily ai_daily failed:', err.message);
      return new Map();
    });
    const versionsPromise = db.collection('prompt_versions').orderBy('firstSeenAtMs', 'desc').limit(100).get().catch((err) => {
      console.warn('prompt_versions query failed:', err.message);
      return { docs: [] };
    });
    const failuresPromise = db.collection('ai_calls').where('ok', '==', false).orderBy('atMs', 'desc').limit(25).get()
      .catch(async (err) => {
        console.warn('Composite index on ai_calls (ok, atMs) not ready or missing, using fallback:', err.message);
        try {
          const snap = await db.collection('ai_calls').orderBy('atMs', 'desc').limit(100).get();
          return { docs: snap.docs.filter((d) => d.data().ok === false).slice(0, 25) };
        } catch (e2) {
          try {
            const snap = await db.collection('ai_calls').where('ok', '==', false).limit(25).get();
            return { docs: snap.docs.sort((a, b) => (b.data().atMs || 0) - (a.data().atMs || 0)) };
          } catch (e3) {
            return { docs: [] };
          }
        }
      });

    const [days, versionsSnap, failuresSnap] = await Promise.all([
      daysPromise,
      versionsPromise,
      failuresPromise,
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

module.exports = { register };
