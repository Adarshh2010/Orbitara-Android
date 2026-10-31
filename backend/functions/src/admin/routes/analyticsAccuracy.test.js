const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account } = require('./a2TestHarness');
const { dateId, dayStartMs, addDays } = require('../../telemetry/util');

test('receipt audience is immutable on retry, and missing optional profile evidence does not discard a real receipt', async (t) => {
  const api = await boot(account('buyer', { country: 'IN', appVersion: '1.0', platform: 'android', source: 'play_store' })); t.after(api.close);
  const payments = require('../../services/paymentEventsService');
  const receipt = { id: 'receipt-001', app_user_id: 'buyer', type: 'NON_RENEWING_PURCHASE', product_id: 'orbitara_natal_chart_lifetime', price: 5, currency: 'USD', event_timestamp_ms: Date.now() };
  await payments.recordRevenueCatEvent(receipt);
  assert.equal(api.fake.read('payment_events/receipt-001').audience.country, 'IN');
  await api.fake.db.doc('users/buyer').set({ country: 'US' }, { merge: true });
  await payments.recordRevenueCatEvent(receipt);
  assert.equal(api.fake.read('payment_events/receipt-001').audience.country, 'IN');
  const original = api.fake.db.collection;
  t.mock.method(api.fake.db, 'collection', (name) => {
    if (name === 'users') throw new Error('Optional profile read failed');
    return original(name);
  });
  await payments.recordRevenueCatEvent({ ...receipt, id: 'receipt-002' });
  assert.equal(api.fake.read('payment_events/receipt-002').amountUsd, 5);
  assert.equal(api.fake.read('payment_events/receipt-002').audience.country, null);
  assert.equal(api.fake.read('payment_events/receipt-002').audienceBasis, 'unavailable');
});

test('actual event ingestion preserves joint attributes and retries do not duplicate reading counts or wipe first-use counts', async (t) => {
  const api = await boot({ ...account('reader'), ...account('other') }); t.after(api.close);
  const context = { country: 'IN', platform: 'android', appVersion: '3.0', source: 'play_store' };
  const send = (uid, events, ctx = context) => api.call('POST', '/events', { token: `uid:${uid}`, body: { events, context: ctx } });
  const body = [{ id: 'reading-start-001', name: 'reading_started', props: { reading_kind: 'chart' } }, { id: 'first-open-001', name: 'first_open' }];
  assert.equal((await send('reader', body)).status, 200);
  const retry = await send('reader', body);
  assert.equal(retry.body.accepted, 0);
  assert.equal(retry.body.duplicates, 2);
  await send('reader', [{ id: 'reading-feedback-001', name: 'reading_feedback', props: { reading_kind: 'chart', helpful: true } }]);
  await send('reader', [{ id: 'first-tarot-001', name: 'tarot' }]);
  await send('other', [{ id: 'other-open-001', name: 'first_open' }, { id: 'other-start-001', name: 'reading_started', props: { reading_kind: 'chart' } }], { ...context, platform: 'ios' });
  const f = await api.owner.get('/analytics/funnel?country=IN&platform=android&appVersion=3.0');
  assert.equal(f.status, 200);
  const steps = Object.fromEntries(f.body.stages.flatMap((s) => s.steps).map((s) => [s.key, s.users]));
  assert.equal(steps.first_open, 1);
  assert.equal(steps.tarot, 1);
  const reading = await api.owner.get('/analytics/readings?country=IN&platform=android');
  assert.equal(reading.body.rows.find((r) => r.kind === 'chart').started, 1);
  assert.equal(reading.body.rows.find((r) => r.kind === 'chart').helpful, 1);
  const breakdown = await api.owner.get('/analytics/breakdown?country=IN&platform=android&dimension=appVersion&metric=installs');
  assert.deepEqual(breakdown.body.rows, [{ key: '3.0', value: 1 }]);
  const receipts = api.fake.paths().filter((p) => p.startsWith('users/reader/event_receipts/'));
  assert.equal(receipts.length, 4);
});

test('cohort audience stays fixed when the account upgrades its app version', async (t) => {
  const api = await boot({}); t.after(api.close);
  const events = require('../../telemetry/events');
  const signup = Date.now() - 2 * 86400000;
  await events.ingestEvents({ uid: 'new_reader', now: signup, getAuthUser: async () => ({ metadata: { creationTime: new Date(signup).toISOString() } }), body: { context: { country: 'IN', platform: 'android', appVersion: '1.0' }, events: [{ id: 'signup-001', name: 'first_open', at: signup }] } });
  await events.ingestEvents({ uid: 'new_reader', now: signup + 86400000, body: { context: { country: 'IN', platform: 'android', appVersion: '2.0' }, events: [{ id: 'returned-001', name: 'session_start', at: signup + 86400000 }] } });
  const retention = await api.owner.get('/analytics/retention?country=IN&appVersion=1.0');
  assert.equal(retention.body.cohorts[0].size, 1);
  assert.equal(retention.body.cohorts[0].d1, 1);
  const wrongVersion = await api.owner.get('/analytics/retention?country=IN&appVersion=2.0');
  assert.deepEqual(wrongVersion.body.cohorts, []);
});

test('filtered payments use recorded audience snapshots and never today’s profile or catalog prices', async (t) => {
  const today = dateId(); const when = Date.now() - 1000;
  const api = await boot({ ...account('buyer', { country: 'US', platform: 'ios' }),
    'analytics_meta/segments': { enabledAtMs: dayStartMs(addDays(today, -40)) },
    [`analytics_segments/${today}_fixture`]: { day: today, dateMs: dayStartMs(today), dimensions: { country: 'IN', platform: 'android' }, funnel: { first_open: 2, birth_profile: 2 } },
    'payment_events/known': { uid: 'buyer', type: 'INITIAL_PURCHASE', status: 'completed', productId: 'orbitara_pro_weekly', amountUsd: 6, atMs: when, audience: { country: 'IN', platform: 'android' } },
    'payment_events/other': { uid: 'buyer', type: 'RENEWAL', status: 'renewal', productId: 'orbitara_pro_weekly', amountUsd: 100, atMs: when, audience: { country: 'IN', platform: 'ios' } },
  }); t.after(api.close);
  const revenue = await api.owner.get('/analytics/revenue?country=IN&platform=android');
  assert.equal(revenue.status, 200, revenue.raw);
  assert.equal(revenue.body.revenuePerInstall.value, 3);
  assert.equal(revenue.body.revenuePerPayer.value, 6);
  assert.equal(revenue.body.subscriptionConversion.value, .5);
  await api.fake.db.doc('payment_events/legacy').set({ uid: 'buyer', type: 'RENEWAL', status: 'renewal', productId: 'orbitara_pro_weekly', amountUsd: 8, atMs: when });
  const unknown = await api.owner.get('/analytics/revenue?country=IN&platform=android');
  assert.equal(unknown.body.revenuePerPayer.value, null);
  assert.equal(unknown.body.unassignedPayments, 1);
  assert.equal(unknown.body.knownMatchingGrossUsd, 6);
  const all = await api.owner.get('/analytics/breakdown?dimension=country&metric=revenue');
  assert.ok(all.body.rows.some((r) => r.key === '(not recorded)' && r.value === 8));
  await api.fake.db.doc('payment_events/missing_price').set({ uid: 'buyer', type: 'NON_RENEWING_PURCHASE', status: 'completed', productId: 'orbitara_natal_chart_lifetime', amount: 99, currency: 'INR', amountUsd: null, atMs: when, audience: { country: 'IN', platform: 'android' } });
  const prices = await api.owner.get('/analytics/revenue');
  assert.equal(prices.body.revenuePerPayer.value, null);
  assert.equal(prices.body.unknownMoneyRecords, 1);
});

test('marginal history never fabricates a joint intersection, and audience inputs are validated', async (t) => {
  const day = dateId();
  const api = await boot({ [`analytics_daily/${day}`]: { funnel: { first_open: 20 }, dims: { country: { IN: { first_open: 12 } }, platform: { android: { first_open: 13 } } } } }); t.after(api.close);
  const single = await api.owner.get('/analytics/funnel?country=IN');
  assert.equal(single.body.stages[0].steps.find((s) => s.key === 'first_open').users, 12);
  const joint = await api.owner.get('/analytics/funnel?country=IN&platform=android');
  assert.equal(joint.body.stages[0].steps.find((s) => s.key === 'first_open').users, null);
  assert.equal(joint.body.coverage.partial, true);
  for (const route of ['funnel', 'retention', 'readings', 'revenue', 'breakdown?dimension=country&']) {
    const path = route.includes('?') ? `/analytics/${route}country=IND` : `/analytics/${route}?country=IND`;
    assert.equal((await api.owner.get(path)).status, 400);
  }
});
