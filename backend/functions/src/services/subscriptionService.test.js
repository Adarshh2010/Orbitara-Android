const test = require('node:test');
const assert = require('node:assert/strict');

const {
  normalizeProductId,
  subscriptionPlanForProduct,
  subscriptionQuestionGrantFor,
} = require('./subscriptionService');

test('normalizes Google Play base-plan suffixes without discarding the product id', () => {
  assert.equal(
    normalizeProductId('orbitara_pro_annual:annual-base'),
    'orbitara_pro_annual',
  );
});

test('maps every configured Pro product to its plan', () => {
  assert.equal(subscriptionPlanForProduct('orbitara_pro_weekly'), 'weekly');
  assert.equal(subscriptionPlanForProduct('orbitara_pro_monthly'), 'monthly');
  assert.equal(subscriptionPlanForProduct('orbitara_pro_annual'), 'annual');
});

/**
 * v2 monetization: subscribers are unmetered, so no plan tops up a credit wallet.
 * This previously asserted grants of 144 / 504 / 6048 credits — the metered model,
 * where Pro users were handed an allowance and then charged 30 per question.
 */
test('no Pro product carries a credit grant', () => {
  assert.equal(subscriptionQuestionGrantFor('orbitara_pro_weekly'), 0);
  assert.equal(subscriptionQuestionGrantFor('orbitara_pro_monthly'), 0);
  assert.equal(subscriptionQuestionGrantFor('orbitara_pro_annual'), 0);
  assert.equal(subscriptionQuestionGrantFor('legacy_week_subscription'), 0);
  assert.equal(subscriptionQuestionGrantFor('orbitara_pro_annual:annual-base'), 0);
});

test('keeps legacy plan identifiers working during migration', () => {
  assert.equal(subscriptionPlanForProduct('legacy_week_subscription'), 'weekly');
  assert.equal(subscriptionPlanForProduct('legacy_year_subscription'), 'annual');
  assert.equal(subscriptionPlanForProduct('legacy_pro'), 'monthly');
});

// ── Refunds of one-time purchases ────────────────────────────────────────────

const { installFirestoreFake, freshRequire } = require('./testFirestore');

function refundEvent(productId, tx = 'GPA.1234') {
  return { type: 'CANCELLATION', product_id: productId, transaction_id: tx, cancel_reason: 'CUSTOMER_SUPPORT' };
}

test('a refunded natal chart and Your 2027 are locked again, once', async () => {
  const fake = installFirestoreFake({
    'users/u1': { natalChartUnlocked: true, forecast2027Unlocked: true },
  });
  const svc = freshRequire('./subscriptionService');
  assert.equal((await svc.revokeRefundedPurchase('u1', refundEvent('orbitara_natal_chart_lifetime'))).revoked, true);
  assert.equal((await svc.revokeRefundedPurchase('u1', refundEvent('orbitara_natal_chart_lifetime'))).revoked, false, 'idempotent');
  assert.equal(fake.read('users/u1').natalChartUnlocked, false);
  assert.equal(fake.read('users/u1').forecast2027Unlocked, true, 'only the refunded product');
  await svc.revokeRefundedPurchase('u1', refundEvent('orbitara_forecast_2027', 'GPA.9'));
  assert.equal(fake.read('users/u1').forecast2027Unlocked, false);
});

test('a refunded question pack is deducted, never below zero', async () => {
  const fake = installFirestoreFake({ 'users/u2': { questions: 5, credits: 5 } });
  const svc = freshRequire('./subscriptionService');
  await svc.revokeRefundedPurchase('u2', refundEvent('orbitara_questions_12'));
  assert.equal(fake.read('users/u2').questions, 0);
  assert.equal(fake.read('users/u2').credits, 0);
});

test('a refunded compatibility report is withdrawn only if unused', async () => {
  const fake = installFirestoreFake({ 'users/u3': { compatibilityReportsRemaining: 2, compatibilityUsed: 2 } });
  const svc = freshRequire('./subscriptionService');
  await svc.revokeRefundedPurchase('u3', refundEvent('orbitara_compatibility_report'));
  assert.equal(fake.read('users/u3').compatibilityReportsRemaining, 2, 'a read report is not taken back');
  const fake2 = installFirestoreFake({ 'users/u4': { compatibilityReportsRemaining: 2, compatibilityUsed: 1 } });
  const svc2 = freshRequire('./subscriptionService');
  await svc2.revokeRefundedPurchase('u4', refundEvent('orbitara_compatibility_report'));
  assert.equal(fake2.read('users/u4').compatibilityReportsRemaining, 1);
});

test('subscriptions and unrelated events are ignored', async () => {
  installFirestoreFake({ 'users/u5': { isPremium: true } });
  const svc = freshRequire('./subscriptionService');
  assert.equal((await svc.revokeRefundedPurchase('u5', refundEvent('orbitara_pro_monthly'))).revoked, false);
  assert.equal((await svc.revokeRefundedPurchase('u5', { type: 'RENEWAL', product_id: 'orbitara_natal_chart_lifetime' })).revoked, false);
});

test('reconcile does not re-grant a refunded natal chart still listed by RevenueCat', async () => {
  const fake = installFirestoreFake({ 'users/u6': { natalChartUnlocked: true } });
  const svc = freshRequire('./subscriptionService');
  await svc.revokeRefundedPurchase('u6', refundEvent('orbitara_natal_chart_lifetime', 'GPA.77'));
  process.env.REVENUECAT_SECRET_KEY = 'sk_test_x';
  const realFetch = global.fetch;
  global.fetch = async () => ({
    ok: true,
    json: async () => ({
      subscriber: {
        entitlements: { natal_chart: { expires_date: null, product_identifier: 'orbitara_natal_chart_lifetime' } },
        non_subscriptions: { orbitara_natal_chart_lifetime: [{ id: 'rc_1', store_transaction_id: 'GPA.77' }] },
      },
    }),
  });
  try {
    await svc.reconcileRevenueCatUser('u6');
  } finally {
    global.fetch = realFetch;
    delete process.env.REVENUECAT_SECRET_KEY;
  }
  assert.equal(fake.read('users/u6').natalChartUnlocked, false);
});

test('keys stored with a trailing newline are trimmed before they are sent', async (t) => {
  const astrology = require('./astrologyService');
  const subscription = require('./subscriptionService');
  const saved = {};
  for (const k of ['ASTROLOGY_CLIENT_ID', 'ASTROLOGY_CLIENT_SECRET', 'REVENUECAT_SECRET_KEY']) saved[k] = process.env[k];
  t.after(() => { for (const [k, v] of Object.entries(saved)) { if (v === undefined) delete process.env[k]; else process.env[k] = v; } });
  process.env.ASTROLOGY_CLIENT_ID = 'client-id\n';
  process.env.ASTROLOGY_CLIENT_SECRET = 'client-secret\r\n';
  process.env.REVENUECAT_SECRET_KEY = 'sk_revenuecat\n';
  const seen = [];
  t.mock.method(global, 'fetch', async (url, init) => {
    seen.push({ url: String(url), body: init.body ? String(init.body) : '', auth: init.headers && init.headers.Authorization });
    if (String(url).includes('prokerala.com/token')) {
      return { ok: true, status: 200, json: async () => ({ access_token: 'tok', expires_in: 3600 }) };
    }
    return { ok: true, status: 200, json: async () => ({ subscriber: {} }) };
  });
  assert.equal(await astrology.getProkeralaToken(), 'tok');
  const token = seen.find((r) => r.url.includes('prokerala.com/token'));
  assert.match(token.body, /client_id=client-id&/);
  assert.match(token.body, /client_secret=client-secret$/);
  await subscription.fetchRevenueCatSubscriber('uid1');
  assert.equal(seen.find((r) => r.url.includes('revenuecat')).auth, 'Bearer sk_revenuecat');
});
