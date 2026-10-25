/**
 * Product analytics (API.md "Analytics", permission analytics.read).
 *
 * Built from the aggregates POST /events maintains (analytics_daily, cohorts) — never from
 * scanning users — so every call costs at most one read per day in range. Dimension
 * filters (country, appVersion, source, platform) use analytics_daily.dims, which hold
 * first-time funnel users per dimension value; one dimension filter applies at a time
 * (the aggregates are not cross-tabulated), and the response says which one was used.
 *
 * Revenue split by dimension joins payment_events to users/{uid} (bounded, see
 * MAX_JOIN_USERS); the response marks `sampled: true` when the bound was hit.
 */

const { getFirestore } = require('firebase-admin/firestore');
const R = require('../../telemetry/readers');
const Rev = require('../../telemetry/revenue');
const { DIMENSIONS } = require('../../telemetry/events');
const { dateId, addDays, dayStartMs, encodeKey, decodeKey, num, round, DAY_MS } = require('../../telemetry/util');

const HINT_ANALYTICS = 'Ship an app build that sends POST /events (session_start, funnel steps).';
const HINT_REVENUE = 'Connect the RevenueCat webhook (REVENUECAT_WEBHOOK_SECRET) so purchases are recorded.';
const MAX_JOIN_USERS = 2000;

const STAGES = [
  { group: 'Acquisition', steps: [['install', 'Install'], ['first_open', 'First open'], ['signup', 'Sign-up']] },
  { group: 'Activation', steps: [['birth_profile', 'Birth profile'], ['chart_viewed', 'Chart viewed'], ['first_insight', 'First insight']] },
  { group: 'Engagement', steps: [['ask', 'Ask'], ['tarot', 'Tarot'], ['compatibility', 'Compatibility'], ['journal', 'Journal'], ['daily_card', 'Daily card']] },
  { group: 'Monetization', steps: [['paywall_viewed', 'Paywall viewed'], ['checkout_started', 'Checkout started'], ['purchase', 'Purchase']] },
];

const BREAKDOWN_METRICS = new Set(['installs', 'activated', 'paywall_viewed', 'purchase', 'revenue']);
const REPORT_PRODUCT = /compat|natal|forecast|2027|report/i;

/** The single dimension filter applied, plus a note when more were requested. */
function dimensionFilter(query) {
  const given = DIMENSIONS.filter((d) => typeof query[d] === 'string' && query[d].trim());
  if (!given.length) return { filter: null, notes: [] };
  const dim = given[0];
  const value = String(query[dim]).trim();
  const notes = given.length > 1 ? [`Only one dimension filter is applied at a time; using ${dim}=${value}.`] : [];
  return { filter: { dim, value, key: encodeKey(value) }, notes };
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

/** Installs: the install event when the app sends it, else the first_open proxy. */
function installUsers(docs, filter) {
  const installs = stepUsers(docs, 'install', filter);
  if (installs > 0) return { users: installs, proxy: false };
  const opens = stepUsers(docs, 'first_open', filter);
  return { users: opens > 0 ? opens : null, proxy: opens > 0 };
}

/**
 * Revenue (and paying uids) per dimension value: payment events joined to users/{uid}.
 * @returns {{ byValue: Map<string, {usd: number, payers: Set<string>}>, sampled: boolean }}
 */
async function revenueByDimension(db, events, dim) {
  const paid = events.filter((e) => ['completed', 'renewal'].includes(e.status) && num(e.amountUsd) > 0 && e.uid);
  const uids = [...new Set(paid.map((e) => e.uid))];
  const sampled = uids.length > MAX_JOIN_USERS;
  const chosen = new Set(uids.slice(0, MAX_JOIN_USERS));
  const snaps = await Promise.all([...chosen].map((uid) => db.collection('users').doc(uid).get()));
  const valueOf = new Map(snaps.map((s) => [s.id, s.exists ? s.data()[dim] : null]));
  const byValue = new Map();
  for (const e of paid) {
    if (!chosen.has(e.uid)) continue;
    const v = valueOf.get(e.uid) || 'unknown';
    const cur = byValue.get(String(v)) || { usd: 0, payers: new Set() };
    cur.usd += num(e.amountUsd);
    cur.payers.add(e.uid);
    byValue.set(String(v), cur);
  }
  return { byValue, sampled };
}

function ratio(a, b) {
  return a != null && b ? a / b : null;
}

function register(router, kit) {
  const { requirePermission, safe } = kit;
  const guard = requirePermission('analytics.read');

  router.get('/analytics/readings', guard, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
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
    const { filter, notes } = dimensionFilter(req.query);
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
    return res.json({ range: { label: range.label, from: range.from, to: range.to }, filter, notes, stages });
  }));

  router.get('/analytics/retention', guard, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const db = getFirestore();
    const { filter } = dimensionFilter(req.query);
    const notes = filter ? ['Retention cohorts are not split by dimension; the filter is not applied.'] : [];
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
    const db = getFirestore();
    const { filter, notes } = dimensionFilter(req.query);
    const [analyticsOn, revenueOn, docs, revenueDaily, events] = await Promise.all([
      R.hasAny('analytics_daily', db),
      Rev.revenueConnected(db),
      R.readDaily('analytics_daily', range.from, range.to, db),
      R.readDaily('revenue_daily', range.from, range.to, db),
      Rev.paymentEvents(range.fromMs, range.toMs, db),
    ]);
    const names = ['revenuePerInstall', 'revenuePerActivated', 'revenuePerPayer', 'subscriptionConversion', 'reportPurchaseConversion'];
    if (!analyticsOn || !revenueOn) {
      const hint = !revenueOn ? HINT_REVENUE : HINT_ANALYTICS;
      return res.json({ ...Object.fromEntries(names.map((n) => [n, R.notConnected(hint)])), filter, notes });
    }

    let revenue;
    let payers;
    let reportBuyers;
    let sampled = false;
    const reportEvents = events.filter((e) => REPORT_PRODUCT.test(String(e.productId || '')) && ['completed'].includes(e.status));
    if (filter) {
      const joined = await revenueByDimension(db, events, filter.dim);
      sampled = joined.sampled;
      const slot = joined.byValue.get(filter.value);
      revenue = slot ? slot.usd : 0;
      payers = slot ? slot.payers.size : 0;
      const reportJoined = await revenueByDimension(db, reportEvents, filter.dim);
      const rslot = reportJoined.byValue.get(filter.value);
      reportBuyers = rslot ? rslot.payers.size : 0;
    } else {
      revenue = R.sumField(revenueDaily, 'grossUsd');
      payers = Rev.payingUids(events).size;
      reportBuyers = Rev.payingUids(reportEvents).size;
    }
    const installs = installUsers(docs, filter);
    const activated = stepUsers(docs, 'birth_profile', filter);
    const pro = stepUsers(docs, 'pro', filter);
    const m = (v, hint) => (v == null ? R.noData(hint) : R.metric(v));
    return res.json({
      revenuePerInstall: installs.users
        ? { ...R.metric(revenue / installs.users), ...(installs.proxy ? { hint: 'Installs = first_open users (proxy).' } : {}) }
        : R.notConnected('Connect Google Play Console export or count first_open events.'),
      revenuePerActivated: m(ratio(revenue, activated), 'No activated users in range.'),
      revenuePerPayer: m(ratio(revenue, payers), 'No paying users in range.'),
      subscriptionConversion: m(ratio(pro, activated), 'No activated users in range.'),
      reportPurchaseConversion: m(ratio(reportBuyers, activated), 'No activated users in range.'),
      filter,
      notes,
      sampled,
    });
  }));

  router.get('/analytics/breakdown', guard, safe(async (req, res) => {
    const dimension = String(req.query.dimension || '');
    const metricName = String(req.query.metric || 'installs');
    if (!DIMENSIONS.includes(dimension)) return res.status(400).json({ error: `dimension must be one of ${DIMENSIONS.join(', ')}` });
    if (!BREAKDOWN_METRICS.has(metricName)) return res.status(400).json({ error: `metric must be one of ${[...BREAKDOWN_METRICS].join(', ')}` });
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const db = getFirestore();

    if (metricName === 'revenue') {
      if (!(await Rev.revenueConnected(db))) return res.json({ rows: [], status: 'not_connected', hint: HINT_REVENUE });
      const events = await Rev.paymentEvents(range.fromMs, range.toMs, db);
      const joined = await revenueByDimension(db, events, dimension);
      const rows = [...joined.byValue.entries()]
        .map(([key, v]) => ({ key, value: round(v.usd, 2) }))
        .sort((a, b) => b.value - a.value)
        .slice(0, 50);
      return res.json({ rows, sampled: joined.sampled });
    }

    const [connected, docs] = await Promise.all([
      R.hasAny('analytics_daily', db),
      R.readDaily('analytics_daily', range.from, range.to, db),
    ]);
    if (!connected) return res.json({ rows: [], status: 'not_connected', hint: HINT_ANALYTICS });
    let step = { activated: 'birth_profile', paywall_viewed: 'paywall_viewed', purchase: 'purchase' }[metricName];
    let hint;
    if (metricName === 'installs') {
      const anyInstall = [...docs.values()].some((d) => num(d.funnel && d.funnel.install) > 0);
      step = anyInstall ? 'install' : 'first_open';
      if (!anyInstall) hint = 'Installs = first_open users (proxy).';
    }
    const totals = new Map();
    for (const d of docs.values()) {
      const byValue = (d.dims && d.dims[dimension]) || {};
      for (const [key, steps] of Object.entries(byValue)) {
        const v = num(steps && steps[step]);
        if (v) totals.set(key, num(totals.get(key)) + v);
      }
    }
    const rows = [...totals.entries()]
      .map(([key, value]) => ({ key: decodeKey(key), value }))
      .sort((a, b) => b.value - a.value)
      .slice(0, 50);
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
