/**
 * Overview, realtime and revenue (API.md "Overview", permission dashboard.read).
 *
 * Sources: analytics_daily / users (telemetry, POST /events), ai_daily (AI recorder),
 * ops_minute / ops_errors (request metrics), revenue_daily / payment_events /
 * subscriptions (A2's RevenueCat webhook), report_jobs (A2), notification_deliveries (B).
 * A source that has never written anything is reported as not_connected, never as 0.
 */

const { getFirestore } = require('firebase-admin/firestore');
const R = require('../../telemetry/readers');
const H = require('../../telemetry/health');
const Rev = require('../../telemetry/revenue');
const { dateId, addDays, dateRange, minuteLabel, num, round, DAY_MS } = require('../../telemetry/util');

const HINTS = {
  analytics: 'Ship an app build that sends POST /events (session_start, funnel steps).',
  revenue: 'Connect the RevenueCat webhook (REVENUECAT_WEBHOOK_SECRET) so purchases are recorded.',
  reports: 'No report jobs have been recorded yet.',
  notifications: 'No notification deliveries have been recorded yet.',
  installs: 'Proxy: users whose first app open was reported (first_open). For store installs, connect a Google Play Console export.',
  installsMissing: 'Connect Google Play Console export or count first_open events.',
};

function sumRange(docs, from, to, field) {
  let total = 0;
  for (const [id, data] of docs) {
    if (id < from || id > to) continue;
    total += num(String(field).split('.').reduce((acc, k) => (acc == null ? undefined : acc[k]), data));
  }
  return total;
}

/** Reads `status` (and `delivered`) of docs in a time window, bounded. */
async function docsInWindow(db, name, field, fromMs, toMs, fields, limit = 50000) {
  const snap = await db.collection(name).where(field, '>=', fromMs).where(field, '<', toMs).select(...fields).limit(limit).get();
  return snap.docs.map((d) => d.data());
}

function register(router, kit) {
  const { requirePermission, safe } = kit;

  router.get('/overview', requirePermission('dashboard.read'), safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '7d', allowed: new Set(['today', '7d', '30d']) });
    if (!range) return undefined;
    const db = getFirestore();
    const now = Date.now();
    const today = dateId(now);
    const seriesFrom = addDays(today, -29);
    const readFrom = range.prev.from < seriesFrom ? range.prev.from : seriesFrom;
    const { prev } = range;

    const [analyticsOn, revenueOn, reportsOn, notifOn, analytics, revenue, aiDaily, subs, jobsNow, jobsPrev, deliv, delivPrev, facts] = await Promise.all([
      R.hasAny('analytics_daily', db),
      Rev.revenueConnected(db),
      R.hasAny('report_jobs', db),
      R.hasAny('notification_deliveries', db),
      R.readDaily('analytics_daily', readFrom, today, db),
      R.readDaily('revenue_daily', readFrom, today, db),
      R.readDaily('ai_daily', prev.from, today, db),
      Rev.subscriptionsSince(now, db),
      docsInWindow(db, 'report_jobs', 'createdAtMs', range.fromMs, range.toMs, ['status']),
      docsInWindow(db, 'report_jobs', 'createdAtMs', prev.fromMs, prev.toMs, ['status']),
      docsInWindow(db, 'notification_deliveries', 'sentAtMs', range.fromMs, range.toMs, ['delivered']),
      docsInWindow(db, 'notification_deliveries', 'sentAtMs', prev.fromMs, prev.toMs, ['delivered']),
      H.gatherFacts(now, db),
    ]);

    const cur = (docs, field) => sumRange(docs, range.from, range.to, field);
    const before = (docs, field) => sumRange(docs, prev.from, prev.to, field);
    const fromAnalytics = (field) => (analyticsOn
      ? R.metric(cur(analytics, field), { previous: before(analytics, field) })
      : R.notConnected(HINTS.analytics));
    const fromRevenue = (field) => (revenueOn
      ? R.metric(cur(revenue, field), { previous: before(revenue, field) })
      : R.notConnected(HINTS.revenue));

    let activeUsers;
    if (!analyticsOn) activeUsers = R.notConnected(HINTS.analytics);
    else if (range.label === 'today') {
      activeUsers = R.metric(num(analytics.get(today) && analytics.get(today).dau), { previous: num(analytics.get(addDays(today, -1)) && analytics.get(addDays(today, -1)).dau) });
    } else {
      // Distinct users over the range (summing daily actives would count a user once per day).
      activeUsers = R.metric(await R.activeUsersSince(range.fromMs, db), { previous: null });
    }

    const generated = (jobs) => jobs.filter((j) => j.status === 'generated' || j.status === 'delivered').length;
    const failed = (jobs) => jobs.filter((j) => j.status === 'failed').length;
    const deliveryPct = (list) => (list.length ? (list.filter((d) => d.delivered === true).length / list.length) * 100 : null);
    const askQuestions = (from, to) => {
      let n = 0;
      for (const [id, d] of aiDaily) {
        if (id < from || id > to) continue;
        const ask = d.features && d.features.ask;
        if (ask) n += num(ask.n) - num(ask.f);
      }
      return n;
    };

    const kpis = {
      newUsers: fromAnalytics('newUsers'),
      activeUsers,
      newPurchases: fromRevenue('purchases'),
      revenueUsd: fromRevenue('grossUsd'),
      proSubscribers: revenueOn ? R.metric(Rev.proSubscriberCount(subs, now)) : R.notConnected(HINTS.revenue),
      reportsGenerated: reportsOn ? R.metric(generated(jobsNow), { previous: generated(jobsPrev) }) : R.notConnected(HINTS.reports),
      questionsAsked: aiDaily.size
        ? R.metric(askQuestions(range.from, range.to), { previous: askQuestions(prev.from, prev.to) })
        : R.noData('No AI calls recorded yet (questions are counted from successful Ask calls).'),
      failedPayments: fromRevenue('failed'),
      failedReports: reportsOn ? R.metric(failed(jobsNow), { previous: failed(jobsPrev) }) : R.notConnected(HINTS.reports),
      notificationDelivery: !notifOn
        ? R.notConnected(HINTS.notifications)
        : (deliv.length
          ? R.metric(deliveryPct(deliv), { previous: deliveryPct(delivPrev) })
          : R.noData('No notifications sent in this range.')),
    };

    let funnel;
    if (!analyticsOn) {
      funnel = ['Installs', 'Activated', 'Paywall', 'Purchase', 'Pro'].map((step) => ({ step, value: null, status: 'not_connected', hint: HINTS.analytics }));
    } else {
      const installs = cur(analytics, 'funnel.install');
      const firstOpen = cur(analytics, 'funnel.first_open');
      const installStep = installs > 0
        ? { step: 'Installs', value: installs, status: 'ok', hint: 'Reported by the app (install event).' }
        : firstOpen > 0
          ? { step: 'Installs', value: firstOpen, status: 'ok', hint: HINTS.installs }
          : { step: 'Installs', value: null, status: 'not_connected', hint: HINTS.installsMissing };
      funnel = [
        installStep,
        { step: 'Activated', value: cur(analytics, 'funnel.birth_profile'), hint: 'Users who completed their birth profile.' },
        { step: 'Paywall', value: cur(analytics, 'funnel.paywall_viewed') },
        { step: 'Purchase', value: cur(analytics, 'funnel.purchase') },
        { step: 'Pro', value: cur(analytics, 'funnel.pro') },
      ];
    }

    const seriesDays = dateRange(seriesFrom, today);
    const revenueSeries = seriesDays.map((date) => ({
      date,
      amountUsd: revenueOn ? round(num(revenue.get(date) && revenue.get(date).grossUsd), 2) : null,
    }));
    const activeSeries = seriesDays.map((date) => ({
      date,
      dau: analyticsOn ? num(analytics.get(date) && analytics.get(date).dau) : null,
    }));

    const health = H.healthFromFacts(facts);
    return res.json({
      range: { label: range.label, from: range.from, to: range.to },
      kpis,
      funnel,
      revenueSeries,
      activeSeries,
      health,
      alerts: H.buildAlerts(facts, health),
      generatedAt: new Date(now).toISOString(),
    });
  }));

  router.get('/realtime', requirePermission('dashboard.read'), safe(async (req, res) => {
    const db = getFirestore();
    const now = Date.now();
    const [minutes, analyticsOn, reportsOn, paymentsOn, errors] = await Promise.all([
      R.readOpsMinutes(now - 60 * 60 * 1000, db),
      R.hasAny('analytics_daily', db),
      R.hasAny('report_jobs', db),
      R.hasAny('payment_events', db),
      R.readSince('ops_errors', 'atMs', now - 60 * 60 * 1000, { db, limit: 500 }),
    ]);
    const [usersOnline, reportsGenerating, aiRequestsLast5m, paymentFailures] = await Promise.all([
      analyticsOn ? R.activeUsersSince(now - 5 * 60 * 1000, db) : null,
      reportsOn ? R.countOf(db.collection('report_jobs').where('status', '==', 'generating')) : null,
      R.countOf(db.collection('ai_calls').where('atMs', '>=', now - 5 * 60 * 1000)),
      paymentsOn
        ? R.readSince('payment_events', 'atMs', now - DAY_MS, { db }).then((list) => list.filter((e) => e.status === 'failed' || e.type === 'BILLING_ISSUE').length)
        : null,
    ]);

    const byLabel = new Map(minutes.map((m) => [m.minute, m]));
    const last5 = minuteLabel(now - 5 * 60 * 1000);
    const last15 = minuteLabel(now - 15 * 60 * 1000);
    const recent = R.summarizeMinutes(minutes.filter((m) => m.minute >= last15));
    const series = [];
    for (let i = 59; i >= 0; i -= 1) {
      const label = minuteLabel(now - i * 60 * 1000);
      const m = byLabel.get(label);
      series.push({
        minute: label,
        requests: m ? m.requests : 0,
        errors: m ? m.errors5xx : 0,
        p50: m ? R.percentileFromBuckets(m.latencyBuckets, 0.5) : null,
      });
    }

    const grouped = new Map();
    for (const e of errors) {
      const key = `${e.route}|${e.message}`;
      const g = grouped.get(key) || { at: 0, route: e.route, message: e.message, count: 0 };
      g.count += 1;
      g.at = Math.max(g.at, num(e.atMs));
      grouped.set(key, g);
    }
    const errorAlerts = [...grouped.values()]
      .sort((a, b) => b.count - a.count || b.at - a.at)
      .slice(0, 20)
      .map((g) => ({ ...g, at: new Date(g.at).toISOString() }));

    const statuses = {};
    if (usersOnline == null) statuses.usersOnline = { status: 'not_connected', hint: HINTS.analytics };
    if (reportsGenerating == null) statuses.reportsGenerating = { status: 'not_connected', hint: HINTS.reports };
    if (paymentFailures == null) statuses.paymentFailuresLast24h = { status: 'not_connected', hint: HINTS.revenue };
    if (recent.p50 == null) {
      statuses.backendLatencyMsP50 = { status: 'no_data', hint: 'No API traffic in the last 15 minutes.' };
      statuses.backendLatencyMsP95 = statuses.backendLatencyMsP50;
    }

    return res.json({
      usersOnline,
      usersOnlineWindowMin: 5,
      reportsGenerating,
      aiRequestsLast5m,
      apiFailuresLast5m: minutes.filter((m) => m.minute >= last5).reduce((s, m) => s + m.errors5xx, 0),
      paymentFailuresLast24h: paymentFailures,
      backendLatencyMsP50: recent.p50,
      backendLatencyMsP95: recent.p95,
      errorAlerts,
      series,
      statuses,
      generatedAt: new Date(now).toISOString(),
    });
  }));

  router.get('/revenue', requirePermission('dashboard.read'), safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '30d' });
    if (!range) return undefined;
    const db = getFirestore();
    const now = Date.now();
    const today = dateId(now);
    const connected = await Rev.revenueConnected(db);
    const rc = await Rev.revenueCatOverview({ now });

    const fields = ['today', 'd7', 'd30', 'lifetime', 'mrr', 'arpu', 'arppu', 'conversionRate', 'refunds', 'renewals', 'churnRate'];
    if (!connected && !rc) {
      const out = Object.fromEntries(fields.map((f) => [f, R.notConnected(HINTS.revenue)]));
      return res.json({ ...out, series: [], byProduct: [], source: 'webhook', range: { label: range.label, from: range.from, to: range.to } });
    }

    const [daily, analytics, events, mrr, active] = await Promise.all([
      R.readDaily('revenue_daily', R.EPOCH_DATE, today, db),
      R.readDaily('analytics_daily', range.from, range.to, db),
      Rev.paymentEvents(range.fromMs, range.toMs, db),
      Rev.mrrNow(now, db),
      R.activeUsersSince(range.fromMs, db),
    ]);

    const gross = (from, to) => sumRange(daily, from, to, 'grossUsd');
    const window = (days) => R.metric(gross(addDays(today, -(days - 1)), today), {
      previous: gross(addDays(today, -(2 * days - 1)), addDays(today, -days)),
    });
    const revenueInRange = gross(range.from, range.to);
    const payers = Rev.payingUids(events).size;
    const newUsers = sumRange(analytics, range.from, range.to, 'newUsers');
    const cohortPayers = await Rev.newPayingUsers(events, range.fromMs, range.toMs, db);
    const renewals = events.filter((e) => e.environment !== 'SANDBOX' && e.status === 'renewal').length;
    const conversionKnown = !cohortPayers.sampled && !cohortPayers.unknownSignup && newUsers > 0 && cohortPayers.count <= newUsers;

    let mrrMetric = mrr.active && !mrr.counted
      ? R.noData('Active subscriptions have no observed payer prices yet. Reference prices are not substituted.')
      : mrr.active || connected
      ? R.metric(mrr.mrrUsd, mrr.priceUnknown ? { hint: `${mrr.priceUnknown} active subscription(s) without a known price are excluded.` } : {})
      : R.noData('No active subscriptions.');
    let source = 'webhook';
    if (rc && rc.mrr != null) {
      mrrMetric = R.metric(rc.mrr, { hint: 'From RevenueCat metrics overview.' });
      source = 'revenuecat_api';
    }

    const byProductMap = new Map();
    for (const [id, d] of daily) {
      if (id < range.from || id > range.to) continue;
      for (const [productId, v] of Object.entries(d.byProduct || {})) {
        const cur = byProductMap.get(productId) || { productId, label: Rev.productLabel(productId), amountUsd: 0, count: 0 };
        cur.amountUsd += num(v.usd);
        cur.count += num(v.n);
        byProductMap.set(productId, cur);
      }
    }

    const seriesDays = range.lifetime ? [...daily.keys()].sort() : dateRange(range.from, range.to);
    const body = {
      range: { label: range.label, from: range.from, to: range.to },
      today: window(1),
      d7: window(7),
      d30: window(30),
      lifetime: R.metric(gross(R.EPOCH_DATE, today)),
      mrr: mrrMetric,
      arpu: active ? R.metric(revenueInRange / active, { hint: `Revenue / ${active} active users in range.` }) : R.noData('No active users in range.'),
      arppu: payers ? R.metric(revenueInRange / payers, { hint: `Revenue / ${payers} paying users in range.` }) : R.noData('No paying users in range.'),
      conversionRate: conversionKnown ? R.metric(cohortPayers.count / newUsers, { hint: 'Users who signed up and paid in these dates / new users in these dates. Not a day-35 conversion cohort.' }) : R.noData('Complete signup dates and matching new-user counts are required. Existing payers are excluded.'),
      refunds: R.metric(sumRange(daily, range.from, range.to, 'refundsUsd')),
      renewals: R.metric(renewals, { hint: 'Observed production subscription renewal events in the selected dates.' }),
      churnRate: R.noData('Historical paid cohorts are required. A cancellation is not expired access.'),
      series: seriesDays.map((date) => ({
        date,
        grossUsd: round(num(daily.get(date) && daily.get(date).grossUsd), 2),
        refundsUsd: round(num(daily.get(date) && daily.get(date).refundsUsd), 2),
      })),
      byProduct: [...byProductMap.values()].map((p) => ({ ...p, amountUsd: round(p.amountUsd, 2) })).sort((a, b) => b.amountUsd - a.amountUsd),
      ...(rc ? {
        revenuecat: {
          mrr: R.metric(rc.mrr),
          revenueLast28d: R.metric(rc.revenue),
          activeSubscriptions: R.metric(rc.activeSubscriptions),
          activeTrials: R.metric(rc.activeTrials),
        },
      } : {}),
      source,
    };
    if (!connected) {
      // Only RevenueCat's API is available: webhook-derived figures would read as zeros.
      for (const f of fields) if (f !== 'mrr') body[f] = R.notConnected(HINTS.revenue);
      body.series = [];
      body.byProduct = [];
    }
    return res.json(body);
  }));
}

module.exports = { register };
