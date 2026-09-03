const test = require('node:test');
const assert = require('node:assert/strict');

const {
  normalizeProductId,
  subscriptionPlanForProduct,
  subscriptionCreditGrantFor,
} = require('./subscriptionService');

test('normalizes Google Play base-plan suffixes without discarding the product id', () => {
  assert.equal(
    normalizeProductId('orbitara_pro_annual:annual-base'),
    'orbitara_pro_annual',
  );
});

test('maps every configured Pro product to its plan and grant', () => {
  assert.equal(subscriptionPlanForProduct('orbitara_pro_weekly'), 'weekly');
  assert.equal(subscriptionPlanForProduct('orbitara_pro_monthly'), 'monthly');
  assert.equal(subscriptionPlanForProduct('orbitara_pro_annual'), 'annual');

  assert.equal(subscriptionCreditGrantFor('orbitara_pro_weekly'), 144);
  assert.equal(subscriptionCreditGrantFor('orbitara_pro_monthly'), 504);
  assert.equal(subscriptionCreditGrantFor('orbitara_pro_annual'), 6048);
});

test('keeps legacy plan identifiers working during migration', () => {
  assert.equal(subscriptionPlanForProduct('legacy_week_subscription'), 'weekly');
  assert.equal(subscriptionPlanForProduct('legacy_year_subscription'), 'annual');
  assert.equal(subscriptionPlanForProduct('legacy_pro'), 'monthly');
});
