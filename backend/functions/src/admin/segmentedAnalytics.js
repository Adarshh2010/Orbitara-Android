/** Joint audience filters over recorded tuples, not intersections of marginal totals. */
const { getFirestore } = require('firebase-admin/firestore');
const A = require('../telemetry/audience');
const R = require('../telemetry/readers');
const Rev = require('../telemetry/revenue');
const { allDocuments, requiredRead } = require('./dataReads');
const { AdminInputError } = require('./userData');
const { dateId, dayStartMs, addDays, num, round } = require('../telemetry/util');
const { PAID_TYPES, periodForProduct } = require('../services/paymentEventsService');

function filters(query = {}) {
  return A.DIMENSIONS.flatMap((dim) => {
    const raw = query[dim];
    if (raw == null || raw === '') return [];
    if (typeof raw !== 'string') throw new AdminInputError(`Invalid ${dim} filter.`);
    let value = raw.trim();
    if (!value) return [];
    if (dim === 'country') value = value.toUpperCase();
    if (dim === 'platform') value = value.toLowerCase();
    if (A.snapshot({ [dim]: value })[dim] !== value) throw new AdminInputError(`Invalid ${dim} filter.`);
    return [{ dim, value }];
  });
}
async function segments(collection, range, selected = []) {
  const db = getFirestore();
  const [meta, snap] = await Promise.all([
    requiredRead('Audience recording coverage', () => db.collection('analytics_meta').doc('segments').get()),
    requiredRead('Audience analytics', () => allDocuments(db.collection(collection).where('dateMs', '>=', range.fromMs).where('dateMs', '<', range.toMs).orderBy('dateMs'))),
  ]);
  const enabledAtMs = meta.exists ? meta.data().enabledAtMs : null;
  const partial = !Number.isFinite(enabledAtMs) || range.fromMs < enabledAtMs;
  const all = snap.docs.map((d) => d.data());
  return { rows: all.filter((d) => A.matches(d.dimensions, selected) === true), connected: Number.isFinite(enabledAtMs),
    coverage: { enabledAt: Number.isFinite(enabledAtMs) ? new Date(enabledAtMs).toISOString() : null, partial },
    notes: [Number.isFinite(enabledAtMs)
      ? `${partial ? 'Partial history. ' : ''}History for combined audience filters began ${new Date(enabledAtMs).toISOString()}. These are recorded matching counts; older totals with missing combinations cannot be filled in.`
      : 'Older totals did not keep these audience attributes together, so they cannot establish a matching total for this combination.',
    collection === 'cohort_segments' ? 'Cohort attributes are fixed when the cohort is first recorded. Cohort dates use authentication signup dates when available; otherwise they use the first server sighting.' : 'Activity uses attributes supplied by the app, with stored attributes used when absent. Source is first touch. Invalid or missing event dates use server receipt time.'],
  };
}
const tally = (rows, step) => rows.reduce((n, d) => n + num(d.funnel?.[step]), 0);
function stageRows(stages, value) {
  let previous = null; let activation = null;
  return stages.map((stage) => ({ group: stage.group, steps: stage.steps.map(([key, label]) => {
    const users = value(key);
    const base = stage.group === 'Engagement' || key === 'paywall_viewed' ? activation : previous;
    if (stage.group !== 'Engagement') previous = users ?? previous;
    if (key === 'first_insight') activation = users;
    return { key, label, users, conversionFromPrev: users != null && base ? round(users / base, 4) : null };
  }) }));
}
async function funnel(range, selected, stages) {
  const data = await segments('analytics_segments', range, selected);
  return { ...data, rows: undefined, filters: selected, stages: stageRows(stages, (step) => data.connected ? step === 'install' ? tally(data.rows, step) || null : tally(data.rows, step) : null) };
}
async function readings(range, selected) {
  const data = await segments('analytics_segments', range, selected);
  const rows = ['ask', 'chart', 'match'].map((kind) => {
    const counts = Object.fromEntries(['started', 'completed', 'helpful', 'notHelpful'].map((measure) => [measure, data.rows.reduce((n, d) => n + num(d.readings?.[kind]?.[measure]), 0)]));
    const votes = counts.helpful + counts.notHelpful;
    return { kind, ...counts, votes, helpfulRate: votes ? counts.helpful / votes : null };
  });
  return { ...data, rows, filters: selected, status: rows.some((r) => r.started || r.completed || r.votes) ? 'ok' : 'no_data', note: 'Reported event counts, not distinct people. Feedback describes voters only.' };
}
async function retention(range, selected) {
  const data = await segments('cohort_segments', range, selected);
  const grouped = new Map();
  for (const r of data.rows) {
    const row = grouped.get(r.day) || { size: 0, d1: 0, d3: 0, d7: 0, d30: 0 };
    for (const k of Object.keys(row)) row[k] += num(r[k]);
    grouped.set(r.day, row);
  }
  const sums = Object.fromEntries([1, 3, 7, 30].map((n) => [n, { kept: 0, size: 0 }]));
  const cohorts = [...grouped].sort(([a], [b]) => a.localeCompare(b)).map(([cohortDate, d]) => {
    const row = { cohortDate, size: d.size };
    for (const n of [1, 3, 7, 30]) {
      const matured = dayStartMs(dateId()) > dayStartMs(addDays(cohortDate, n));
      row[`d${n}`] = d.size && matured ? round(d[`d${n}`] / d.size, 4) : null;
      if (d.size && matured) { sums[n].kept += d[`d${n}`]; sums[n].size += d.size; }
    }
    return row;
  });
  return { ...data, rows: undefined, filters: selected, cohorts, average: Object.fromEntries(Object.entries(sums).map(([n, s]) => [`d${n}`, s.size ? round(s.kept / s.size, 4) : null])) };
}
async function breakdown(range, selected, dimension, metricName) {
  const data = await segments('analytics_segments', range, selected);
  const step = { activated: 'birth_profile', paywall_viewed: 'paywall_viewed', purchase: 'purchase' }[metricName]
    || (tally(data.rows, 'install') ? 'install' : 'first_open');
  const totals = new Map();
  for (const d of data.rows) {
    const key = d.dimensions?.[dimension] || '(not recorded)';
    totals.set(key, num(totals.get(key)) + num(d.funnel?.[step]));
  }
  return { ...data, filters: selected, rows: [...totals].filter(([, n]) => n > 0).map(([key, value]) => ({ key, value })).sort((a, b) => b.value - a.value),
    ...(metricName === 'installs' && step === 'first_open' ? { hint: 'First-open users are used as the install proxy.' } : {}) };
}

function charges(events) {
  const nonCharges = new Set(['UNCANCELLATION', 'CANCELLATION', 'PRODUCT_CHANGE', 'TRANSFER', 'TEST', 'EXPIRATION', 'BILLING_ISSUE', 'SUBSCRIPTION_PAUSED']);
  return events.filter((e) => e.environment !== 'SANDBOX' && !e.isTrial && !nonCharges.has(e.type) && ['completed', 'renewal'].includes(e.status));
}
function paymentScope(events, selected) {
  const included = []; let unassigned = 0;
  for (const e of charges(events)) {
    const match = A.matches(e.audience, selected);
    if (match === true) included.push(e); else if (match === null) unassigned++;
  }
  return { included, unassigned };
}
const finiteMoney = (v) => typeof v === 'number' && Number.isFinite(v) && v >= 0;
function paymentNotes(unassigned, unknownMoney) {
  return ['Gross recorded production charges, before refunds and store fees. Payment audience attributes are the account snapshot at webhook recording, not today’s profile or a reconstructed purchase-time profile.',
    ...(unassigned ? [`${unassigned} payment record(s) lack selected audience attributes. A complete filtered amount is unknown; historical records are not reassigned using current profiles.`] : []),
    ...(unknownMoney ? [`${unknownMoney} matching record(s) lack a reported USD price or a confirmed charge type. No reference catalog price or currency conversion is substituted.`] : []),
    'Purchaser/activation ratios compare period activity totals, not a signup-cohort conversion probability.'];
}
async function revenue(range, selected, stepCounts) {
  const db = getFirestore();
  const [events, connected] = await Promise.all([
    requiredRead('Recorded revenue', () => Rev.paymentEvents(range.fromMs, range.toMs, db)),
    requiredRead('Revenue recording', () => Rev.revenueConnected(db)),
  ]);
  if (!connected) return { filters: selected, notes: ['No RevenueCat payment records are connected.'],
    ...Object.fromEntries(['revenuePerInstall', 'revenuePerActivated', 'revenuePerPayer', 'subscriptionConversion', 'reportPurchaseConversion']
      .map((name) => [name, R.notConnected('No RevenueCat payment records are connected.')])) };
  const { included, unassigned } = paymentScope(events, selected);
  const classified = included.filter((e) => PAID_TYPES.has(e.type));
  const unknownMoney = included.filter((e) => !finiteMoney(e.amountUsd) || !PAID_TYPES.has(e.type)).length;
  const gross = classified.reduce((n, e) => n + (finiteMoney(e.amountUsd) ? e.amountUsd : 0), 0);
  const uncertainPayers = included.some((e) => !PAID_TYPES.has(e.type) || !e.uid || (!finiteMoney(e.amountUsd) && !finiteMoney(e.amount)));
  const payers = new Set(classified.filter((e) => e.uid && (e.amountUsd > 0 || e.amount > 0)).map((e) => e.uid)).size;
  const pro = new Set(classified.filter((e) => e.uid && periodForProduct(e.productId)).map((e) => e.uid)).size;
  const reports = new Set(classified.filter((e) => e.uid && /compat|natal|forecast|2027|report/i.test(String(e.productId))).map((e) => e.uid)).size;
  const stage = selected.length > 1 ? await segments('analytics_segments', range, selected) : null;
  const count = (step) => stage ? stage.connected ? tally(stage.rows, step) : null : stepCounts(step);
  const installs = count('install') || count('first_open');
  const activated = count('birth_profile');
  const moneyUnknown = unassigned > 0 || unknownMoney > 0;
  const denominatorIncomplete = stage && (!stage.connected || stage.coverage.partial);
  const metric = (n, base, unknown, hint) => unknown ? R.noData(hint) : base ? R.metric(n / base) : R.noData('No recorded denominator in this selection.');
  const hint = 'A complete amount or audience assignment is unavailable. See the coverage note.';
  return {
    revenuePerInstall: metric(gross, installs, moneyUnknown || denominatorIncomplete, hint), revenuePerActivated: metric(gross, activated, moneyUnknown || denominatorIncomplete, hint),
    revenuePerPayer: metric(gross, payers, moneyUnknown || uncertainPayers, hint),
    subscriptionConversion: metric(pro, activated, denominatorIncomplete || unassigned > 0 || included.some((e) => !e.uid || !PAID_TYPES.has(e.type)), hint),
    reportPurchaseConversion: metric(reports, activated, denominatorIncomplete || unassigned > 0 || included.some((e) => !e.uid || !PAID_TYPES.has(e.type)), hint),
    filters: selected, notes: [...paymentNotes(unassigned, unknownMoney), ...(stage?.notes || []), ...(!count('install') && installs ? ['First-open users are used as the install proxy.'] : [])],
    knownMatchingGrossUsd: round(gross, 6), unassignedPayments: unassigned, unknownMoneyRecords: unknownMoney,
    ...(stage ? { coverage: stage.coverage } : {}),
  };
}
async function revenueBreakdown(range, selected, dimension) {
  const events = await requiredRead('Revenue breakdown', () => Rev.paymentEvents(range.fromMs, range.toMs));
  const { included, unassigned } = paymentScope(events, selected);
  const grouped = new Map();
  for (const e of included) {
    const key = e.audience?.[dimension] || '(not recorded)';
    const row = grouped.get(key) || { key, value: 0, knownValue: 0, unknownPrices: 0 };
    if (finiteMoney(e.amountUsd) && PAID_TYPES.has(e.type)) row.knownValue += e.amountUsd; else row.unknownPrices++;
    grouped.set(key, row);
  }
  const rows = [...grouped.values()].map((r) => ({ ...r, value: r.unknownPrices ? null : round(r.knownValue, 2) })).sort((a, b) => (b.value || 0) - (a.value || 0));
  return { rows, filters: selected, notes: paymentNotes(unassigned, rows.reduce((n, r) => n + r.unknownPrices, 0)), partial: unassigned > 0 };
}

module.exports = { filters, segments, tally, funnel, readings, retention, breakdown, revenue, revenueBreakdown };
