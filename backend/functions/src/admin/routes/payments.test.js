const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account, adminDoc, installFetch, jsonResponse } = require('./a2TestHarness');

const UID = 'user_a';
const EDITOR = 'editor@example.com';
const SUPPORT = 'support@example.com';
const SUPER = 'super@example.com';
const REASON = { reason: 'Goodwill after store outage' };
const SECRET = 'a'.repeat(32);

function seed(extra = {}) {
  return {
    ...account(UID),
    ...adminDoc(EDITOR, 'content_editor'),
    ...adminDoc(SUPPORT, 'support'),
    ...adminDoc(SUPER, 'super_admin'),
    ...extra,
  };
}

function rcEvent(fields) {
  return {
    id: 'evt_1',
    type: 'INITIAL_PURCHASE',
    app_user_id: UID,
    product_id: 'orbitara_pro_annual:yearly-base',
    period_type: 'NORMAL',
    store: 'PLAY_STORE',
    environment: 'PRODUCTION',
    price: 39.99,
    price_in_purchased_currency: 3499,
    currency: 'INR',
    transaction_id: 'GPA.1',
    original_transaction_id: 'GPA.1',
    event_timestamp_ms: Date.parse('2026-10-01T10:00:00Z'),
    purchased_at_ms: Date.parse('2026-10-01T10:00:00Z'),
    expiration_at_ms: Date.parse('2027-10-01T10:00:00Z'),
    ...fields,
  };
}

async function webhook(api, event) {
  return api.call('POST', '/revenuecat-webhook', { token: SECRET, appCheck: null, body: { event } });
}

test('event types map to the documented statuses', () => {
  const { statusForEvent, periodForProduct, productLabel } = require('../../services/paymentEventsService');
  const cases = [
    [{ type: 'INITIAL_PURCHASE', period_type: 'TRIAL' }, 'trial'],
    [{ type: 'INITIAL_PURCHASE' }, 'completed'],
    [{ type: 'RENEWAL' }, 'renewal'],
    [{ type: 'NON_RENEWING_PURCHASE' }, 'completed'],
    [{ type: 'PRODUCT_CHANGE' }, 'pending'],
    [{ type: 'CANCELLATION', cancel_reason: 'UNSUBSCRIBE' }, 'cancelled'],
    [{ type: 'CANCELLATION', cancel_reason: 'CUSTOMER_SUPPORT' }, 'refunded'],
    [{ type: 'CANCELLATION', price: -4.99 }, 'refunded'],
    [{ type: 'UNCANCELLATION' }, 'completed'],
    [{ type: 'BILLING_ISSUE' }, 'failed'],
    [{ type: 'EXPIRATION' }, 'expired'],
    [{ type: 'SUBSCRIPTION_PAUSED' }, 'cancelled'],
    [{ type: 'TRANSFER' }, 'pending'],
    [{ type: 'TEST' }, 'pending'],
  ];
  for (const [event, status] of cases) assert.equal(statusForEvent(event), status, JSON.stringify(event));
  assert.equal(periodForProduct('orbitara_pro_annual:yearly-base'), 'yearly');
  assert.equal(periodForProduct('orbitara_pro_weekly'), 'weekly');
  assert.equal(periodForProduct('orbitara_natal_chart_lifetime'), null);
  assert.equal(productLabel('orbitara_pro_monthly'), 'Pro Monthly');
  assert.equal(productLabel('orbitara_forecast_2027'), 'Your 2027');
  assert.equal(productLabel('orbitara_questions_12'), '12 Questions');
  assert.equal(productLabel('credits_100'), '4 Questions');
});

test('the webhook records each event once, aggregates revenue, and keeps subscription state', async (t) => {
  process.env.REVENUECAT_WEBHOOK_SECRET = SECRET;
  const api = await boot(seed());
  t.after(async () => { await api.close(); delete process.env.REVENUECAT_WEBHOOK_SECRET; });

  assert.equal((await webhook(api, rcEvent())).status, 200);
  assert.equal((await webhook(api, rcEvent())).status, 200, 'a redelivery is accepted');
  assert.deepEqual(api.reconciled, [UID, UID], 'reconcile still runs on every delivery');

  const evt = api.fake.read('payment_events/evt_1');
  assert.equal(evt.status, 'completed');
  assert.equal(evt.productId, 'orbitara_pro_annual');
  assert.equal(evt.period, 'yearly');
  assert.equal(evt.amountUsd, 39.99);
  assert.equal(evt.amount, 3499);
  assert.equal(evt.currency, 'INR');
  let day = api.fake.read('revenue_daily/2026-10-01');
  assert.equal(day.grossUsd, 39.99, 'counted once');
  assert.equal(day.purchases, 1);
  assert.equal(day.newSubscriptions, 1);
  assert.deepEqual(day.byProduct, { orbitara_pro_annual: { usd: 39.99, n: 1 } });
  let sub = api.fake.read(`subscriptions/${UID}`);
  assert.equal(sub.status, 'active');
  assert.equal(sub.period, 'yearly');
  assert.equal(sub.willRenew, true);

  // Refund through support.
  await webhook(api, rcEvent({ id: 'evt_2', type: 'CANCELLATION', cancel_reason: 'CUSTOMER_SUPPORT', price: -39.99, event_timestamp_ms: Date.parse('2026-10-01T12:00:00Z') }));
  day = api.fake.read('revenue_daily/2026-10-01');
  assert.equal(day.refunds, 1);
  assert.equal(day.refundsUsd, 39.99);
  assert.equal(api.fake.read('payment_events/evt_2').status, 'refunded');
  sub = api.fake.read(`subscriptions/${UID}`);
  assert.equal(sub.status, 'cancelled');
  assert.equal(sub.willRenew, false);

  // An older event arriving late does not overwrite newer state.
  await webhook(api, rcEvent({ id: 'evt_0', type: 'RENEWAL', event_timestamp_ms: Date.parse('2026-09-01T00:00:00Z') }));
  assert.equal(api.fake.read(`subscriptions/${UID}`).status, 'cancelled');

  // Billing issue counts as failed; sandbox events are recorded but not revenue.
  await webhook(api, rcEvent({ id: 'evt_3', type: 'BILLING_ISSUE', event_timestamp_ms: Date.parse('2026-10-02T00:00:00Z') }));
  assert.equal(api.fake.read('revenue_daily/2026-10-02').failed, 1);
  await webhook(api, rcEvent({ id: 'evt_4', environment: 'SANDBOX', event_timestamp_ms: Date.parse('2026-10-03T00:00:00Z') }));
  assert.ok(api.fake.exists('payment_events/evt_4'));
  assert.equal(api.fake.exists('revenue_daily/2026-10-03'), false);

  const refunds = await api.owner.get('/payments/refunds');
  assert.deepEqual(refunds.body.items.map((p) => p.id), ['evt_2']);
  assert.equal(refunds.body.items[0].userEmail, `${UID}@example.com`);
  const failed = await api.owner.get('/payments/failed');
  assert.deepEqual(failed.body.items.map((p) => p.eventType), ['BILLING_ISSUE']);
  const purchases = await api.owner.get('/payments/purchases?environment=PRODUCTION');
  assert.deepEqual(purchases.body.items.map((p) => p.id).sort(), ['evt_0', 'evt_1']);
  const products = await api.owner.get('/payments/products');
  const annual = products.body.items.find((p) => p.productId === 'orbitara_pro_annual');
  assert.equal(annual.label, 'Pro Yearly');
  assert.equal(annual.refunds, 1);
});

test('a recording failure never fails the webhook reconcile', async (t) => {
  process.env.REVENUECAT_WEBHOOK_SECRET = SECRET;
  const api = await boot(seed());
  t.after(async () => { await api.close(); delete process.env.REVENUECAT_WEBHOOK_SECRET; });
  require('../../services/paymentEventsService').recordRevenueCatEvent = async () => { throw new Error('disk full'); };
  // The app module captured the service object, so the replaced function is used.
  const res = await webhook(api, rcEvent());
  assert.equal(res.status, 200);
  assert.deepEqual(api.reconciled, [UID]);
});

test('payments permissions: a content editor cannot touch payments; support cannot grant', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  assert.equal((await api.as(EDITOR).get('/payments/purchases')).status, 403);
  assert.equal((await api.as(EDITOR).post(`/payments/users/${UID}/resync`, REASON)).status, 403);
  const grant = await api.as(SUPPORT).post(`/payments/users/${UID}/grant`, { ...REASON, grant: 'pro' });
  assert.equal(grant.status, 403);
  assert.deepEqual(grant.body.missing, ['payments.grant']);
  assert.equal(api.fake.read(`users/${UID}`).isPremium, false);
  assert.deepEqual(api.auditActions(), []);
});

test('a manual Pro grant with expiry is applied, audited, and revoked by the sweep', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const expiresAt = new Date(Date.now() + 3600 * 1000).toISOString();
  const noReason = await api.as(SUPER).post(`/payments/users/${UID}/grant`, { grant: 'pro', expiresAt });
  assert.equal(noReason.status, 400);
  const past = await api.as(SUPER).post(`/payments/users/${UID}/grant`, { ...REASON, grant: 'pro', expiresAt: '2020-01-01T00:00:00Z' });
  assert.equal(past.status, 400);

  const res = await api.as(SUPER).post(`/payments/users/${UID}/grant`, { ...REASON, grant: 'pro', expiresAt });
  assert.equal(res.status, 200);
  const user = api.fake.read(`users/${UID}`);
  assert.equal(user.isPremium, true);
  assert.equal(user.manualPro, true);
  assert.equal(user.premiumProductId, 'admin_override');
  assert.equal(user.manualGrants.length, 1);
  assert.equal(user.manualGrants[0].by, undefined, "admin identity must not be readable by the user");
  assert.equal(user.manualGrants[0].expiresAt, expiresAt);
  assert.equal(api.fake.read(`manual_grants/${res.body.granted.id}`).active, true);
  assert.deepEqual(api.auditActions(), ['payments.grant']);

  const { runAdminMaintenance } = require('../maintenance');
  const early = await runAdminMaintenance(Date.now());
  assert.equal(early.expiredGrants, 0, 'not yet expired');
  const later = await runAdminMaintenance(Date.now() + 2 * 3600 * 1000);
  assert.equal(later.expiredGrants, 1);
  const after = api.fake.read(`users/${UID}`);
  assert.equal(after.isPremium, false);
  assert.equal(after.manualPro, false);
  assert.ok(after.manualGrants[0].revokedAt);
  assert.equal(api.fake.read(`manual_grants/${res.body.granted.id}`).active, false);
  assert.deepEqual(api.reconciled, [UID], 'RevenueCat reconciled after the revoke');
});

test('a natal grant can be revoked by id; a flag the user bought is left alone', async (t) => {
  const api = await boot(seed({ ...account('buyer', { natalChartUnlocked: true }) }));
  t.after(api.close);
  const g1 = await api.owner.post(`/payments/users/${UID}/grant`, { ...REASON, grant: 'natal' });
  const g2 = await api.owner.post('/payments/users/buyer/grant', { ...REASON, grant: 'natal' });
  assert.equal(api.fake.read(`users/${UID}`).natalChartUnlocked, true);

  assert.equal((await api.owner.post(`/payments/grants/${g1.body.granted.id}/revoke`, {})).status, 400, 'reason required');
  assert.equal((await api.owner.post(`/payments/grants/${g1.body.granted.id}/revoke`, REASON)).status, 200);
  assert.equal(api.fake.read(`users/${UID}`).natalChartUnlocked, false);
  assert.equal((await api.owner.post(`/payments/grants/${g1.body.granted.id}/revoke`, REASON)).status, 409);

  await api.owner.post(`/payments/grants/${g2.body.granted.id}/revoke`, REASON);
  assert.equal(api.fake.read('users/buyer').natalChartUnlocked, true, 'purchased before the grant');
  assert.deepEqual(api.auditActions().sort(), ['payments.grant', 'payments.grant', 'payments.revoke_grant', 'payments.revoke_grant']);
});

test('verify compares RevenueCat with the app account; resync reconciles and is audited', async (t) => {
  process.env.REVENUECAT_SECRET_KEY = 'rc_test';
  const fetchStub = installFetch({
    'https://api.revenuecat.com/v1/subscribers/': async () => jsonResponse(200, {
      subscriber: {
        entitlements: { pro: { product_identifier: 'orbitara_pro_monthly', expires_date: '2099-01-01T00:00:00Z' } },
        subscriptions: { orbitara_pro_monthly: { expires_date: '2099-01-01T00:00:00Z', store: 'play_store' } },
        non_subscriptions: { orbitara_forecast_2027: [{ id: 'tx1', purchase_date: '2026-09-01T00:00:00Z' }] },
      },
    }),
  });
  const api = await boot(seed());
  t.after(async () => { await api.close(); fetchStub.restore(); delete process.env.REVENUECAT_SECRET_KEY; });

  const res = await api.as(SUPPORT).post(`/payments/users/${UID}/verify`);
  assert.equal(res.status, 200);
  assert.equal(res.body.consistent, false);
  assert.equal(res.body.differences.length, 2);
  assert.equal(res.body.revenuecat.activeSubscriptions[0].productId, 'orbitara_pro_monthly');
  assert.equal(res.body.app.isPro, false);
  assert.ok(fetchStub.calls[0].url.endsWith(`/subscribers/${UID}`));
  assert.ok(!res.raw.includes('rc_test'), 'never returns the secret');

  const resync = await api.as(SUPPORT).post(`/payments/users/${UID}/resync`, REASON);
  assert.equal(resync.status, 200);
  assert.deepEqual(api.reconciled, [UID]);
  assert.ok(api.auditActions().includes('payments.resync'));
});

test('subscriptions list counts by period and status', async (t) => {
  const api = await boot(seed({
    'subscriptions/a': { uid: 'a', productId: 'orbitara_pro_weekly', period: 'weekly', status: 'active', updatedAtMs: 3, expiresAtMs: Date.now() + 1e6 },
    'subscriptions/b': { uid: 'b', productId: 'orbitara_pro_annual', period: 'yearly', status: 'trial', updatedAtMs: 2 },
    'subscriptions/c': { uid: 'c', productId: 'orbitara_pro_monthly', period: 'monthly', status: 'expired', updatedAtMs: 1 },
  }));
  t.after(api.close);
  const res = await api.owner.get('/payments/subscriptions');
  assert.deepEqual(res.body.counts, { weekly: 1, monthly: 0, yearly: 1, active: 1, trial: 1, cancelled: 0, expired: 1 });
  assert.deepEqual(res.body.items.map((s) => s.uid), ['a', 'b', 'c']);
});
