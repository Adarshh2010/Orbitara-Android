/**
 * Product analytics (API.md "Analytics", permission analytics.read).
 *
 * Legacy marginal totals stay available for unfiltered/single-attribute first-time use.
 * Combined filters use recorded audience tuples, with explicit historical coverage.
 * Receipts retain their audience snapshot; current profiles never fill historical gaps.
 */

const { getFirestore } = require('firebase-admin/firestore');
const R = require('../../telemetry/readers');
const S = require('../segmentedAnalytics');
const { DIMENSIONS } = require('../../telemetry/events');
const { dateId, addDays, dayStartMs, encodeKey, decodeKey, num, round, DAY_MS } = require('../../telemetry/util');

const HINT_ANALYTICS = 'Ship an app build that sends POST /events (session_start, funnel steps).';

const STAGES = [
  { group: 'Acquisition', steps: [['install', 'Install'], ['first_open', 'First open'], ['signup', 'Sign-up']] },
  { group: 'Activation', steps: [['birth_profile', 'Birth profile'], ['chart_viewed', 'Chart viewed'], ['first_insight', 'First insight']] },
  { group: 'Engagement', steps: [['ask', 'Ask'], ['tarot', 'Tarot'], ['compatibility', 'Compatibility'], ['journal', 'Journal'], ['daily_card', 'Daily card']] },
  { group: 'Monetization', steps: [['paywall_viewed', 'Paywall viewed'], ['checkout_started', 'Checkout started'], ['purchase', 'App-reported purchase']] },
];

const BREAKDOWN_METRICS = new Set(['installs', 'activated', 'paywall_viewed', 'purchase', 'revenue']);

/** A single historical marginal filter, or a complete list of AND conditions. */
function dimensionFilter(query) {
  const filters = S.filters(query);
  const filter = filters.length === 1 ? { ...filters[0], key: encodeKey(filters[0].value) } : null;
  return { filters, filter, notes: [] };
}

/** First-time users for a funnel step over the docs, optionally for one dimension value. */
function stepUsers(docs, step, filter) {
  let total = 0;
  for (const d of docs.values()) {
    if (!filter) total += num(d.funnel && d.funnel[step]);
    else {
      const node = d.dims && d.dims[filter.dim] && d.dims[filter.dim][filter.key];
      total += num(node && node[step]);
    }
  }
  return total;
}

function register(router, kit) {
  const { requirePermission, safe } = kit;
  const guard = requirePermission('analytics.read');

  router.get('/analytics/readings', guard, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const selected = S.filters(req.query);
    if (selected.length) return res.json(await S.readings(range, selected));
    const db = getFirestore();
    const docs = await R.readDaily('analytics_daily', range.from, range.to, db);
    const rows = ['ask', 'chart', 'match'].map((kind) => {
      const counts = { started: 0, completed: 0, helpful: 0, notHelpful: 0 };
      for (const day of docs.values()) for (const key of Object.keys(counts)) {
        counts[key] += num(day.readings && day.readings[kind] && day.readings[kind][key]);
      }
      const votes = counts.helpful + counts.notHelpful;
      return { kind, ...counts, votes, helpfulRate: votes ? counts.helpful / votes : null };
    });
    return res.json({ range: { from: range.from, to: range.to }, rows,
      status: rows.some((r) => r.started || r.completed || r.votes) ? 'ok' : 'no_data',
      note: 'Event counts across all countries for the selected dates. Openings and endings can fall in different periods. Feedback describes voters only, not all readers.' });
  }));

  router.get('/analytics/funnel', guard, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const db = getFirestore();
    const { filter, filters, notes } = dimensionFilter(req.query);
    if (filters.length > 1) return res.json(await S.funnel(range, filters, STAGES));
    const [connected, docs] = await Promise.all([
      R.hasAny('analytics_daily', db),
      R.readDaily('analytics_daily', range.from, range.to, db),
    ]);
    let prevUsers = null;
    let lastActivation = null;
    const stages = STAGES.map((stage) => ({
      group: stage.group,
      steps: stage.steps.map(([key, label]) => {
        if (!connected) return { key, label, users: null, conversionFromPrev: null, status: 'not_connected', hint: HINT_ANALYTICS };
        let users;
        let extra = {};
        if (key === 'install') {
          const installs = stepUsers(docs, 'install', filter);
          users = installs > 0 ? installs : null;
          if (users == null) extra = { status: 'not_connected', hint: 'Connect Google Play Console export or count first_open events (see First open).' };
        } else {
          users = stepUsers(docs, key, filter);
        }
        // Engagement features are parallel, not sequential: each converts from activation.
        const base = stage.group === 'Engagement' || key === 'paywall_viewed' ? lastActivation : prevUsers;
        const step = { key, label, users, conversionFromPrev: users != null && base ? round(users / base, 4) : null, ...extra };
        if (stage.group !== 'Engagement') prevUsers = users ?? prevUsers;
        if (key === 'first_insight') lastActivation = users;
        return step;
      }),
    }));
    return res.json({ range: { label: range.label, from: range.from, to: range.to }, filter, filters, notes, stages });
  }));

  router.get('/analytics/retention', guard, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const db = getFirestore();
    const selected = S.filters(req.query);
    if (selected.length) return res.json(await S.retention(range, selected));
    const notes = ['Cohort dates use authentication signup dates when available; otherwise they use the first server sighting. These are recorded return events, not proof of all device activity.'];
    const [connected, docs] = await Promise.all([
      R.hasAny('cohorts', db),
      R.readDaily('cohorts', range.from, range.to, db),
    ]);
    const today = dateId();
    const offsets = [1, 3, 7, 30];
    const sums = Object.fromEntries(offsets.map((n) => [n, { kept: 0, size: 0 }]));
    const cohorts = [...docs.entries()].sort(([a], [b]) => (a < b ? -1 : 1)).map(([cohortDate, d]) => {
      const size = num(d.size);
      const row = { cohortDate, size };
      for (const n of offsets) {
        // Only once day N has fully passed; before that the share is still growing.
        const matured = dayStartMs(today) > dayStartMs(addDays(cohortDate, n));
        if (!size || !matured) {
          row[`d${n}`] = null;
          continue;
        }
        row[`d${n}`] = round(num(d[`d${n}`]) / size, 4);
        sums[n].kept += num(d[`d${n}`]);
        sums[n].size += size;
      }
      return row;
    });
    const average = Object.fromEntries(offsets.map((n) => [`d${n}`, sums[n].size ? round(sums[n].kept / sums[n].size, 4) : null]));
    return res.json({
      range: { label: range.label, from: range.from, to: range.to },
      cohorts,
      average,
      notes,
      ...(connected ? {} : { status: 'not_connected', hint: HINT_ANALYTICS }),
    });
  }));

  router.get('/analytics/revenue', guard, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const { filter, filters } = dimensionFilter(req.query);
    const db = getFirestore();
    const [connected, docs] = await Promise.all([R.hasAny('analytics_daily', db), R.readDaily('analytics_daily', range.from, range.to, db)]);
    return res.json(await S.revenue(range, filters, (step) => connected ? stepUsers(docs, step, filter) : null));
  }));

  router.get('/analytics/breakdown', guard, safe(async (req, res) => {
    const dimension = String(req.query.dimension || '');
    const metricName = String(req.query.metric || 'installs');
    if (!DIMENSIONS.includes(dimension)) return res.status(400).json({ error: `dimension must be one of ${DIMENSIONS.join(', ')}` });
    if (!BREAKDOWN_METRICS.has(metricName)) return res.status(400).json({ error: `metric must be one of ${[...BREAKDOWN_METRICS].join(', ')}` });
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const db = getFirestore();

    const { filter, filters } = dimensionFilter(req.query);
    if (metricName === 'revenue') return res.json(await S.revenueBreakdown(range, filters, dimension));
    if (filters.length && (filters.length > 1 || filter.dim !== dimension)) return res.json(await S.breakdown(range, filters, dimension, metricName));

    const [connected, docs] = await Promise.all([
      R.hasAny('analytics_daily', db),
      R.readDaily('analytics_daily', range.from, range.to, db),
    ]);
    if (!connected) return res.json({ rows: [], status: 'not_connected', hint: HINT_ANALYTICS });
    let step = { activated: 'birth_profile', paywall_viewed: 'paywall_viewed', purchase: 'purchase' }[metricName];
    let hint;
    if (metricName === 'installs') {
      const anyInstall = stepUsers(docs, 'install', filter) > 0;
      step = anyInstall ? 'install' : 'first_open';
      if (!anyInstall) hint = 'Installs = first_open users (proxy).';
    }
    const totals = new Map();
    for (const d of docs.values()) {
      const byValue = (d.dims && d.dims[dimension]) || {};
      for (const [key, steps] of Object.entries(byValue)) {
        if (filter && key !== filter.key) continue;
        const v = num(steps && steps[step]);
        if (v) totals.set(key, num(totals.get(key)) + v);
      }
    }
    const rows = [...totals.entries()]
      .map(([key, value]) => ({ key: decodeKey(key), value }))
      .sort((a, b) => b.value - a.value);
    return res.json({ rows, ...(hint ? { hint } : {}) });
  }));

  router.get('/analytics/dimensions', guard, safe(async (req, res) => {
    const db = getFirestore();
    const to = dateId();
    const docs = await R.readDaily('analytics_daily', addDays(to, -89), to, db);
    const seen = Object.fromEntries(DIMENSIONS.map((d) => [d, new Set()]));
    for (const d of docs.values()) {
      for (const dim of DIMENSIONS) {
        for (const key of Object.keys((d.dims && d.dims[dim]) || {})) seen[dim].add(decodeKey(key));
      }
    }
    const joint = await S.segments('analytics_segments', { fromMs: dayStartMs(addDays(to, -89)), toMs: dayStartMs(addDays(to, 1)) });
    for (const row of joint.rows) for (const dim of DIMENSIONS) if (row.dimensions?.[dim]) seen[dim].add(row.dimensions[dim]);
    const list = (dim) => [...seen[dim]].sort();
    return res.json({
      countries: list('country'),
      appVersions: list('appVersion').sort((a, b) => b.localeCompare(a, undefined, { numeric: true })),
      sources: list('source'),
      platforms: list('platform'),
      windowDays: 90,
    });
  }));
}

module.exports = { register, dimensionFilter, stepUsers, STAGES, DAY_MS };
