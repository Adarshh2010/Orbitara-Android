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
