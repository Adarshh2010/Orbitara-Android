const test = require('node:test');
const assert = require('node:assert');

const pricing = require('../pricing');
const aiService = require('./aiService');
const constants = require('../constants');

const PLAN_KEYS = ['weekly', 'monthly', 'annual'];

/**
 * The margin floor is the whole point of pricing.js. These tests prove it rather
 * than trusting the comment that used to sit on resolveModel claiming 60%.
 */
test('every plan clears the target gross margin in the pathological worst case', () => {
  for (const plan of PLAN_KEYS) {
    const margin = pricing.worstCaseMargin(plan);
    assert.ok(
      margin >= pricing.TARGET_GROSS_MARGIN - 1e-9,
      `${plan} worst-case margin ${(margin * 100).toFixed(1)}% is below the ${(pricing.TARGET_GROSS_MARGIN * 100).toFixed(0)}% floor`
    );
  }
});

test('worst case stays above the 60% business target, not just the internal floor', () => {
  for (const plan of PLAN_KEYS) {
    assert.ok(pricing.worstCaseMargin(plan) >= 0.60, `${plan} fell below 60%`);
  }
});

test('the overflow reserve covers a subscriber who maxes the daily cap all month', () => {
  const maxCheapSpend =
    pricing.PRO_DAILY_QUESTION_CAP *
    pricing.DAYS_PER_MONTH *
    pricing.worstCaseCallCost(pricing.STANDARD_MODEL, 'standard');
  assert.ok(
    pricing.cheapOverflowReserve() >= maxCheapSpend - 1e-9,
    'reserve is smaller than the worst-case post-budget tail it exists to cover'
  );
});

test('budgets are ordered by plan value and every plan funds real premium usage', () => {
  const weekly = pricing.monthlyBudgetForPlan('weekly');
  const monthly = pricing.monthlyBudgetForPlan('monthly');
  const annual = pricing.monthlyBudgetForPlan('annual');
  assert.ok(weekly > monthly, 'weekly bills at a higher monthly rate, so it must fund more');
  assert.ok(monthly > annual, 'annual is discounted per month, so it funds less');
  assert.ok(annual > 0, 'every plan must fund a non-zero premium budget');
  for (const plan of PLAN_KEYS) {
    assert.ok(
      pricing.premiumCallsFundedByPlan(plan) >= 50,
      `${plan} funds only ${pricing.premiumCallsFundedByPlan(plan)} premium answers — below a credible floor`
    );
  }
});

test('an unknown plan is budgeted conservatively rather than generously', () => {
  assert.ok(
    pricing.monthlyBudgetForPlan('lifetime_mystery_tier') <= pricing.monthlyBudgetForPlan('monthly'),
    'an unrecognised plan must never receive more budget than the monthly plan'
  );
});

/**
 * Routing is the margin lever. The old resolveModel sent horoscopes to the premium
 * model for free users too, which was the largest single cost leak in the app.
 */
test('free users get the best model for answers and the standard model for everything else', () => {
  // Quality first (Sep 2026): chat and readings are written by DEEP_MODEL for everyone.
  for (const taskType of ['chat', 'reading']) {
    assert.strictEqual(aiService.resolveModel(taskType, false), pricing.DEEP_MODEL);
  }
  for (const taskType of ['tarot', undefined]) {
    assert.strictEqual(
      aiService.resolveModel(taskType, false),
      pricing.STANDARD_MODEL,
      `free ${taskType} routed to a non-standard model`
    );
  }
});

test('subscribers reach the premium model on the paths they pay for', () => {
  for (const taskType of ['chat', 'reading', 'horoscope']) {
    assert.strictEqual(aiService.resolveModel(taskType, true), pricing.DEEP_MODEL);
  }
});

test('the premium model really is the expensive one', () => {
  const deep = pricing.worstCaseCallCost(pricing.DEEP_MODEL, 'deep');
  const standard = pricing.worstCaseCallCost(pricing.STANDARD_MODEL, 'standard');
  assert.ok(deep > standard * 10, 'routing would not be a meaningful margin lever');
});

test('output ceilings are ordered free <= standard <= deep', () => {
  const { free, standard, deep } = pricing.MAX_OUTPUT_TOKENS;
  assert.ok(free <= standard, 'free must not out-spend standard');
  assert.ok(standard <= deep, 'deep must be the most generous class');
});

test('response class routing gates deep answers behind a subscription', () => {
  assert.strictEqual(aiService.resolveResponseClass({ isPremium: false, depth: 'deep' }), 'free');
  assert.strictEqual(aiService.resolveResponseClass({ isPremium: true, depth: 'deep' }), 'deep');
  assert.strictEqual(aiService.resolveResponseClass({ isPremium: true, depth: 'standard' }), 'standard');
  assert.strictEqual(
    aiService.resolveResponseClass({ isPremium: true, taskType: 'horoscope' }),
    'horoscope'
  );
});

/**
 * Question packs are the non-subscriber path. They must stay strictly worse value
 * per question than Pro, or they cannibalise the subscription.
 */
test('question packs get cheaper per question as they get larger', () => {
  const packs = pricing.questionPackCatalog();
  assert.ok(packs.length >= 3, 'need enough packs to form a ladder');
  for (let i = 1; i < packs.length; i++) {
    assert.ok(
      packs[i].pricePerQuestionUsd <= packs[i - 1].pricePerQuestionUsd,
      `${packs[i].productId} is worse value per question than the smaller pack above it`
    );
    assert.ok(packs[i].questions > packs[i - 1].questions, 'question counts must increase');
  }
});

test('no question pack undercuts Pro on price per question', () => {
  const proMonthly = pricing.PLANS.monthly.priceUsd;
  // A subscriber asking a modest 3 questions a day for a month.
  const modestProUsage = 3 * pricing.DAYS_PER_MONTH;
  const proPerQuestion = proMonthly / modestProUsage;
  for (const pack of pricing.questionPackCatalog()) {
    assert.ok(
      pack.pricePerQuestionUsd > proPerQuestion,
      `${pack.productId} at $${pack.pricePerQuestionUsd}/question beats Pro at $${proPerQuestion.toFixed(2)} — it would cannibalise subscriptions`
    );
  }
});

test('every question pack maps to a wallet grant and divides evenly into questions', () => {
  for (const pack of pricing.questionPackCatalog()) {
    assert.strictEqual(
      constants.QUESTION_PRODUCTS.get(pack.productId),
      pack.questions,
      `${pack.productId} grant is out of sync between pricing.js and constants.js`
    );
    assert.strictEqual(
      pack.questions % pricing.QUESTION_COST,
      0,
      `${pack.productId} leaves stranded questions the user cannot spend`
    );
  }
});

test('free accounts start with 3 questions and are topped up to 2 each day', () => {
  // Product decision (Sep 2026). Changing either number is a pricing change, not a refactor.
  assert.equal(constants.STARTING_QUESTIONS, 3);
  assert.equal(constants.DAILY_FREE_QUESTIONS, 2);
});

test('the app is completely ad-free with zero ad units', () => {
  assert.equal(constants.MAX_REWARDED_ADS_PER_DAY, undefined);
});

/** Pro must not be metered. This is the invariant the whole v2 model rests on. */
test('no Pro plan carries a question grant', () => {
  const { subscriptionQuestionGrantFor } = require('./subscriptionService');
  for (const plan of PLAN_KEYS) {
    assert.strictEqual(
      subscriptionQuestionGrantFor(pricing.PLANS[plan].productId),
      0,
      `${plan} grants questions — subscribers are being metered again`
    );
  }
});

test('the fair-use cap the client is told matches the one the server enforces', () => {
  assert.strictEqual(constants.PREMIUM_DAILY_AI_LIMIT, pricing.PRO_DAILY_QUESTION_CAP);
  assert.strictEqual(constants.FREE_DAILY_AI_LIMIT, pricing.FREE_DAILY_QUESTION_CAP);
  // Product decision (Sep 2026): Pro is 15 questions a day, shown live in the app.
  assert.strictEqual(pricing.PRO_DAILY_QUESTION_CAP, 15);
  assert.ok(pricing.PRO_DAILY_DEEP_QUESTIONS < pricing.PRO_DAILY_QUESTION_CAP);
});

test('2027 forecast dossier clears the gross margin floor with headroom', () => {
  assert.strictEqual(pricing.FORECAST_2027_PRICE_USD, 14.99);
  assert.strictEqual(constants.FORECAST_2027_PRODUCT, 'orbitara_forecast_2027');
  const margin = pricing.forecast2027Margin();
  assert.ok(
    margin >= pricing.TARGET_GROSS_MARGIN,
    `2027 forecast margin ${(margin * 100).toFixed(1)}% is below the ${(pricing.TARGET_GROSS_MARGIN * 100).toFixed(0)}% floor`
  );
  assert.ok(margin > 0.90, 'forecast dossier is high-margin vector PDF product');
});
