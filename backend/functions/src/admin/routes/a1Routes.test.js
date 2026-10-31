const test = require('node:test');
const assert = require('node:assert/strict');

const { bootApp, installFetch, jsonResponse } = require('../../telemetry/testKit');

/**
 * Control Center routes owned by A1: /overview, /realtime, /revenue, /analytics/*, /ai,
 * /system. Access control, metric honesty (null + status when a source has no data) and
 * the revenue math against seeded webhook data.
 */

const ROUTES = ['/admin/overview', '/admin/realtime', '/admin/revenue', '/admin/analytics/readings', '/admin/analytics/funnel', '/admin/analytics/retention',
  '/admin/analytics/revenue', '/admin/analytics/breakdown?dimension=country&metric=installs', '/admin/analytics/dimensions', '/admin/ai', '/admin/system'];

function dayId(offset = 0) {
  return new Date(Date.now() + offset * 86400000).toISOString().slice(0, 10);
}

async function boot(t, seed = {}) {
  const http = installFetch({ 'https://status.openai.com/': async () => jsonResponse(200, { status: { indicator: 'none', description: 'All Systems Operational' } }) });
  const app = await bootApp(seed);
  t.after(async () => { await app.close(); http.restore(); });
  return app;
}

test('non-admins get 403, missing tokens 401, and roles without the permission 403', async (t) => {
  const app = await boot(t, { 'admin_users/helper@example.com': { email: 'helper@example.com', role: 'support', active: true } });
  for (const route of ROUTES) {
    assert.equal((await app.call('GET', route)).status, 401, route);
    assert.equal((await app.call('GET', route, { token: 'admin:stranger@example.com' })).status, 403, route);
  }
  // Support has dashboard.read and system.read but not analytics.read or ai.read.
  assert.equal((await app.call('GET', '/admin/ai', { token: 'admin:helper@example.com' })).status, 403);
  assert.equal((await app.call('GET', '/admin/analytics/funnel', { token: 'admin:helper@example.com' })).status, 403);
  assert.equal((await app.call('GET', '/admin/overview', { token: 'admin:helper@example.com' })).status, 200);
});

test('the owner gets 200 everywhere; with no data every metric is null with a status, never 0', async (t) => {
  const app = await boot(t);
  for (const route of ROUTES) {
    const res = await app.call('GET', route, { token: 'owner' });
    assert.equal(res.status, 200, `${route}: ${JSON.stringify(res.body)}`);
  }
  const overview = (await app.call('GET', '/admin/overview?range=7d', { token: 'owner' })).body;
  for (const key of ['newUsers', 'activeUsers', 'newPurchases', 'revenueUsd', 'proSubscribers', 'reportsGenerated', 'failedPayments', 'failedReports', 'notificationDelivery']) {
    assert.equal(overview.kpis[key].value, null, key);
    assert.equal(overview.kpis[key].status, 'not_connected', key);
    assert.ok(overview.kpis[key].hint, key);
  }
  assert.equal(overview.kpis.questionsAsked.status, 'no_data');
  assert.equal(overview.funnel[0].step, 'Installs');
  assert.equal(overview.funnel[0].value, null);
  assert.ok(overview.revenueSeries.every((d) => d.amountUsd === null));
  assert.equal(overview.health.payments.state, 'unknown');

  const revenue = (await app.call('GET', '/admin/revenue', { token: 'owner' })).body;
  assert.equal(revenue.mrr.value, null);
  assert.equal(revenue.mrr.status, 'not_connected');
  assert.equal(revenue.source, 'webhook');

  const ai = (await app.call('GET', '/admin/ai', { token: 'owner' })).body;
  assert.equal(ai.status, 'no_data');
  assert.equal(ai.totals.avgLatencyMs, null);

  const realtime = (await app.call('GET', '/admin/realtime', { token: 'owner' })).body;
  assert.equal(realtime.usersOnline, null);
  assert.equal(realtime.statuses.usersOnline.status, 'not_connected');
  assert.equal(realtime.series.length, 60);

  const system = (await app.call('GET', '/admin/system', { token: 'owner' })).body;
  assert.equal(system.sections.ai.providers[2].health.state, 'healthy');
  assert.equal(system.sections.reports.queueLength, null);

  assert.equal((await app.call('GET', '/admin/overview?range=1y', { token: 'owner' })).status, 400);
  assert.equal((await app.call('GET', '/admin/analytics/breakdown?dimension=shoe', { token: 'owner' })).status, 400);
});

test('revenue: MRR, ARPPU, conversion and refunds from webhook data', async (t) => {
  const now = Date.now();
  const future = now + 20 * 86400000;
  const today = dayId();
  const app = await boot(t, {
    [`revenue_daily/${today}`]: { grossUsd: 79.99 + 6.99, refundsUsd: 6.99, purchases: 2, refunds: 1, failed: 1, cancellations: 0, byProduct: { orbitara_pro_annual: { usd: 79.99, n: 1 }, orbitara_pro_weekly: { usd: 6.99, n: 1 } } },
    [`analytics_daily/${today}`]: { dau: 4, newUsers: 4, funnel: { first_open: 4, birth_profile: 2, purchase: 2 } },
    'payment_events/e1': { uid: 'a', type: 'INITIAL_PURCHASE', productId: 'orbitara_pro_annual', status: 'completed', amountUsd: 79.99, atMs: now - 1000, audience: { country: 'IN' } },
    'payment_events/e2': { uid: 'b', type: 'INITIAL_PURCHASE', productId: 'orbitara_pro_weekly', status: 'completed', amountUsd: 6.99, atMs: now - 900, audience: { country: 'US' } },
    'subscriptions/a': { uid: 'a', productId: 'orbitara_pro_annual', period: 'yearly', status: 'active', startedAtMs: now - 1000, expiresAtMs: future },
    'subscriptions/b': { uid: 'b', productId: 'orbitara_pro_weekly', period: 'weekly', status: 'active', startedAtMs: now - 900, expiresAtMs: future },
    'users/a': { signupAt: new Date(now - 2000), lastActiveAt: new Date(now - 1000), country: 'IN' },
    'users/b': { signupAt: new Date(now - 2000), lastActiveAt: new Date(now - 1000), country: 'US' },
  });
  const r = (await app.call('GET', '/admin/revenue?range=7d', { token: 'owner' })).body;
  assert.equal(r.source, 'webhook');
  assert.ok(Math.abs(r.mrr.value - (79.99 / 12 + 6.99 * 4.345)) < 0.001, `mrr ${r.mrr.value}`);
  assert.equal(r.today.value, 86.98);
  assert.equal(r.refunds.value, 6.99);
  assert.equal(r.arppu.value, 43.49);
  assert.equal(r.arpu.value, 43.49); // 2 active users
  assert.equal(r.conversionRate.value, 0.5); // 2 payers / 4 new users
  assert.equal(r.byProduct[0].productId, 'orbitara_pro_annual');

  const o = (await app.call('GET', '/admin/overview?range=today', { token: 'owner' })).body;
  assert.equal(o.kpis.proSubscribers.value, 2);
  assert.equal(o.kpis.revenueUsd.value, 86.98);
  assert.equal(o.kpis.newUsers.value, 4);
  assert.equal(o.funnel[0].value, 4);
  assert.match(o.funnel[0].hint, /first_open/);

  const b = (await app.call('GET', '/admin/analytics/breakdown?dimension=country&metric=revenue', { token: 'owner' })).body;
  assert.deepEqual(b.rows.map(({ key, value }) => ({ key, value })), [{ key: 'IN', value: 79.99 }, { key: 'US', value: 6.99 }]);
});

test('RevenueCat API metrics are preferred for MRR when configured', async (t) => {
  process.env.REVENUECAT_V2_SECRET = 'sk_test';
  process.env.REVENUECAT_PROJECT_ID = 'proj1';
  const http = installFetch({
    'https://api.revenuecat.com/v2/projects/proj1/metrics/overview': async (url, init) => {
      assert.equal(init.headers.Authorization, 'Bearer sk_test');
      return jsonResponse(200, { metrics: [{ id: 'mrr', value: 123.4 }, { id: 'active_trials', value: 3 }, { id: 'active_subscriptions', value: 9 }, { id: 'revenue', value: 500 }] });
    },
  });
  const app = await bootApp({ 'subscriptions/a': { uid: 'a', status: 'active', expiresAtMs: Date.now() + 1e9, productId: 'orbitara_pro_monthly' } });
  t.after(async () => { await app.close(); http.restore(); delete process.env.REVENUECAT_V2_SECRET; delete process.env.REVENUECAT_PROJECT_ID; });
  const r = (await app.call('GET', '/admin/revenue', { token: 'owner' })).body;
  assert.equal(r.source, 'revenuecat_api');
  assert.equal(r.mrr.value, 123.4);
  assert.equal(r.revenuecat.activeTrials.value, 3);
  assert.ok(!JSON.stringify(r).includes('sk_test'));
});

test('analytics funnel, retention and AI totals from telemetry aggregates', async (t) => {
  const today = dayId();
  const cohortDay = dayId(-10);
  const app = await boot(t, {
    [`analytics_daily/${today}`]: {
      dau: 5,
      funnel: { first_open: 10, signup: 8, birth_profile: 6, chart_viewed: 5, first_insight: 4, ask: 2, paywall_viewed: 4, checkout_started: 2, purchase: 1 },
      dims: { country: { IN: { first_open: 7, birth_profile: 4 } }, appVersion: { '1%2E4%2E2': { first_open: 10 } } },
    },
    [`cohorts/${cohortDay}`]: { size: 10, d1: 5, d3: 4, d7: 2, d30: 0 },
    [`ai_daily/${today}`]: {
      requests: 10, failures: 1, latencySumMs: 10000, costUsd: 0.5, tokensIn: 1000, tokensOut: 500, fallbacks: 1,
      models: { 'openai_gpt-4o': { name: 'openai/gpt-4o', n: 10, f: 1, cost: 0.5, lat: 10000 } },
      features: { ask: { n: 10, f: 1, cost: 0.5 } },
      hours: { '09': { n: 10, f: 1, lat: 10000, cost: 0.5 } },
    },
    'prompt_versions/ask__ask@abcdef12': { feature: 'ask', version: 'ask@abcdef12', firstSeenAtMs: Date.now() - 1000 },
    'ai_calls/c1': { ok: false, atMs: Date.now() - 1000, feature: 'ask', model: 'openai/gpt-4o', provider: 'openrouter', error: 'OpenRouter 503' },
  });
  const f = (await app.call('GET', '/admin/analytics/funnel?range=7d', { token: 'owner' })).body;
  const steps = Object.fromEntries(f.stages.flatMap((s) => s.steps).map((s) => [s.key, s]));
  assert.equal(steps.install.users, null);
  assert.equal(steps.install.status, 'not_connected');
  assert.equal(steps.signup.conversionFromPrev, 0.8);
  assert.equal(steps.ask.conversionFromPrev, 0.5); // engagement converts from first_insight
  assert.equal(steps.paywall_viewed.conversionFromPrev, 1);
  assert.equal(steps.purchase.conversionFromPrev, 0.5);

  const filtered = (await app.call('GET', '/admin/analytics/funnel?country=IN', { token: 'owner' })).body;
  const fs = Object.fromEntries(filtered.stages.flatMap((s) => s.steps).map((s) => [s.key, s]));
  assert.equal(fs.first_open.users, 7);
  assert.equal(filtered.notes.length, 0);
  const joint = (await app.call('GET', '/admin/analytics/funnel?country=IN&platform=android', { token: 'owner' })).body;
  assert.equal(joint.stages[0].steps.find((s) => s.key === 'first_open').users, null, 'separate historical marginals cannot establish an intersection');
  assert.equal(joint.coverage.partial, true);

  const ret = (await app.call('GET', '/admin/analytics/retention?range=30d', { token: 'owner' })).body;
  assert.deepEqual(ret.cohorts[0], { cohortDate: cohortDay, size: 10, d1: 0.5, d3: 0.4, d7: 0.2, d30: null });
  assert.equal(ret.average.d30, null);

  const dims = (await app.call('GET', '/admin/analytics/dimensions', { token: 'owner' })).body;
  assert.deepEqual(dims.appVersions, ['1.4.2']);
  assert.deepEqual(dims.countries, ['IN']);

  const ai = (await app.call('GET', '/admin/ai?range=today', { token: 'owner' })).body;
  assert.equal(ai.totals.requests, 10);
  assert.equal(ai.totals.success, 9);
  assert.equal(ai.totals.avgLatencyMs, 1000);
  assert.equal(ai.totals.fallbackRate, 0.1);
  assert.equal(ai.byModel[0].model, 'openai/gpt-4o');
  assert.equal(ai.series[0].hour, `${today}T09`);
  assert.equal(ai.promptVersions[0].version, 'ask@abcdef12');
  assert.equal(ai.recentFailures[0].error, 'OpenRouter 503');
});

test('API requests are measured by the request middleware and appear in /realtime', async (t) => {
  const app = await boot(t);
  await app.call('GET', '/health');
  await app.call('GET', '/no-such-route');
  const rt = (await app.call('GET', '/admin/realtime', { token: 'owner' })).body;
  const total = rt.series.reduce((s, m) => s + m.requests, 0);
  assert.ok(total >= 2, `requests seen: ${total}`);
  assert.equal(typeof rt.backendLatencyMsP50, 'number');
  const rm = require('../../telemetry/requestMetrics');
  await rm.flushNow();
  const minute = app.fake.paths().find((p) => p.startsWith('ops_minute/'));
  assert.ok(app.fake.read(minute).routes['GET /health'].n >= 1);
  assert.ok(app.fake.read(minute).routes['GET unmatched'].n >= 1);
});

test('reading experience reports only observed counts and leaves absent votes unknown', async (t) => {
  const app = await boot(t, {
    [`analytics_daily/${dayId()}`]: { readings: { chart: { started: 12, completed: 5, helpful: 3, notHelpful: 1 } } },
  });
  const result = await app.call('GET', '/admin/analytics/readings?range=7d', { token: 'owner' });
  assert.equal(result.status, 200);
  assert.equal(result.body.status, 'ok');
  const chart = result.body.rows.find((r) => r.kind === 'chart');
  assert.equal(chart.started, 12);
  assert.equal(chart.completed, 5);
  assert.equal(chart.votes, 4);
  assert.equal(chart.helpfulRate, .75);
  assert.equal(result.body.rows.find((r) => r.kind === 'ask').helpfulRate, null);
  assert.ok(result.body.note.includes('voters only'));
});

test('revenue joins the new-user cohort, excludes test buyers, and reports actual renewals', async (t) => {
  const now = Date.now();
  const app = await boot(t, {
    [`analytics_daily/${dayId()}`]: { newUsers: 2 },
    [`revenue_daily/${dayId()}`]: { grossUsd: 30 },
    'users/new': { signupAt: new Date(now - 1000) },
    'users/old': { signupAt: new Date(now - 45 * 86400000) },
    'payment_events/new': { uid: 'new', productId: 'orbitara_pro_monthly', status: 'completed', amountUsd: 10, atMs: now - 500 },
    'payment_events/old': { uid: 'old', productId: 'orbitara_pro_monthly', status: 'completed', amountUsd: 10, atMs: now - 400 },
    'payment_events/renew': { uid: 'old', productId: 'orbitara_pro_monthly', status: 'renewal', amountUsd: 10, atMs: now - 300 },
    'payment_events/test': { uid: 'tester', productId: 'orbitara_pro_monthly', status: 'completed', amountUsd: 999, atMs: now - 200, environment: 'SANDBOX' },
  });
  const r = (await app.call('GET', '/admin/revenue?range=7d', { token: 'owner' })).body;
  assert.equal(r.conversionRate.value, .5, 'one new payer among two new users');
  assert.equal(r.arppu.value, 15, 'only two production payers');
  assert.equal(r.renewals.value, 1);
  assert.equal(r.churnRate.value, null, 'cancellations are not counted as churn');
});
