const test = require('node:test');
const assert = require('node:assert');

const {
  billingMonthId,
  estimateTokens,
  resolveModelForUser,
  claimWelcomeReading,
} = require('./budgetService');
const pricing = require('../pricing');

// ── billingMonthId ─────────────────────────────────────────────────────────────

test('billingMonthId returns YYYY-MM format', () => {
  assert.strictEqual(billingMonthId(new Date('2026-09-04T12:00:00Z')), '2026-09');
});

test('billingMonthId pads single-digit months', () => {
  assert.strictEqual(billingMonthId(new Date('2026-01-15T12:00:00Z')), '2026-01');
  assert.strictEqual(billingMonthId(new Date('2026-03-01T00:00:00Z')), '2026-03');
});

test('billingMonthId rolls correctly at year boundaries', () => {
  assert.strictEqual(billingMonthId(new Date('2026-12-31T23:59:59Z')), '2026-12');
  assert.strictEqual(billingMonthId(new Date('2027-01-01T00:00:00Z')), '2027-01');
});

test('billingMonthId uses UTC, not local time', () => {
  // 2026-01-31T23:30:00Z is still January in UTC, even if it is February
  // in IST (UTC+5:30). The budget ledger must be keyed on UTC to prevent
  // timezone-dependent double-counting.
  assert.strictEqual(billingMonthId(new Date('2026-01-31T23:30:00Z')), '2026-01');
});

// ── estimateTokens ─────────────────────────────────────────────────────────────

test('estimateTokens returns zero for empty or non-string input', () => {
  assert.strictEqual(estimateTokens(''), 0);
  assert.strictEqual(estimateTokens(null), 0);
  assert.strictEqual(estimateTokens(undefined), 0);
  assert.strictEqual(estimateTokens(42), 0);
});

test('estimateTokens approximates at 4 chars per token', () => {
  assert.strictEqual(estimateTokens('a'.repeat(100)), 25);
  assert.strictEqual(estimateTokens('a'.repeat(400)), 100);
});

test('estimateTokens rounds up to never undercount cost', () => {
  // 5 chars → ceil(5/4) = 2
  assert.strictEqual(estimateTokens('hello'), 2);
  // 7 chars → ceil(7/4) = 2
  assert.strictEqual(estimateTokens('1234567'), 2);
  // 1 char → ceil(1/4) = 1
  assert.strictEqual(estimateTokens('x'), 1);
});

// ── Integration with pricing.js ────────────────────────────────────────────────

test('every plan budget can fund at least one worst-case premium call', () => {
  for (const plan of ['weekly', 'monthly', 'annual']) {
    const budget = pricing.monthlyBudgetForPlan(plan);
    const oneDeep = pricing.worstCaseCallCost(pricing.DEEP_MODEL, 'deep');
    assert.ok(
      budget > oneDeep,
      `${plan} budget $${budget.toFixed(3)} cannot fund even one premium call at $${oneDeep.toFixed(3)}`
    );
  }
});

test('standard model cost is cheap enough that budget exhaustion is non-blocking', () => {
  const oneStandard = pricing.worstCaseCallCost(pricing.STANDARD_MODEL, 'standard');
  // A single standard-model call must cost less than 1 cent to make the
  // overflow tail economically irrelevant relative to the plan price.
  assert.ok(
    oneStandard < 0.01,
    `standard-model call costs $${oneStandard.toFixed(4)} — too expensive for the overflow path`
  );
});

test('estimateCallCost prices unknown models at the worst known rate, never zero', () => {
  // This assertion was previously the opposite — unknown models cost $0 — which was
  // a latent hole in the margin floor rather than a feature. A model served outside
  // MODEL_COSTS (env override, provider alias, failover to a newer id) recorded zero
  // spend, so the monthly budget never depleted and the premium downgrade never
  // fired. Over-charging an unknown id is the only safe direction to be wrong in.
  const unknown = pricing.estimateCallCost('unknown/model', 1000, 1000);
  const worst = pricing.worstKnownRate();
  const expected = (1000 / 1e6) * worst.inputPerM + (1000 / 1e6) * worst.outputPerM;

  assert.ok(unknown > 0, 'unknown model must not be free');
  assert.strictEqual(unknown, expected);

  // And it must be at least as expensive as every model we do know about, so no
  // known model can ever be cheaper to mis-label than to name correctly.
  for (const modelId of Object.keys(pricing.MODEL_COSTS)) {
    assert.ok(
      unknown >= pricing.estimateCallCost(modelId, 1000, 1000),
      `unknown-model pricing undercuts ${modelId}`
    );
  }
});

test('estimateCallCost produces expected magnitude for known models', () => {
  // 1000 input + 500 output on gpt-4o-mini should be well under 1 cent.
  const cost = pricing.estimateCallCost(pricing.STANDARD_MODEL, 1000, 500);
  assert.ok(cost > 0 && cost < 0.01, `unexpected cost: $${cost}`);

  // Same tokens on gpt-4o should be meaningfully more expensive.
  const deepCost = pricing.estimateCallCost(pricing.DEEP_MODEL, 1000, 500);
  assert.ok(deepCost > cost * 5, 'deep model must cost meaningfully more than standard');
});

// ── First-impression allowance ─────────────────────────────────────────────────

test('welcome allowance is a small, fixed, non-recurring number of readings', () => {
  assert.ok(
    Number.isInteger(pricing.FREE_WELCOME_PREMIUM_READINGS)
      && pricing.FREE_WELCOME_PREMIUM_READINGS > 0
      && pricing.FREE_WELCOME_PREMIUM_READINGS <= 10,
    'allowance must stay bounded (product decision Sep 2026: the first 10 questions) — it is a first impression, not a free tier'
  );
});

test('welcome allowance costs less per account than the cheapest thing we sell', () => {
  const exposure = pricing.welcomeAllowanceCostUsd();
  const cheapestPack = Math.min(...pricing.QUESTION_PACKS.map((p) => p.priceUsd));

  assert.ok(exposure > 0, 'allowance should have a real, stated cost');
  // The entire lifetime exposure per account must be a rounding error against a
  // single conversion. If this ever fails, the allowance has become a business
  // model rather than a first impression.
  assert.ok(
    exposure < cheapestPack * 0.15,
    `welcome allowance costs $${exposure.toFixed(3)} per account — too high vs $${cheapestPack} pack`
  );
  // Raised from 10 cents when the allowance became the first ten questions (Sep 2026
  // product decision). Worst case at the free output ceiling; real calls run shorter.
  assert.ok(
    exposure < 0.15,
    `welcome allowance costs $${exposure.toFixed(3)} per account — must stay under 15 cents`
  );
});

test('welcome allowance is capped at the free output class, not the deep one', () => {
  // The allowance upgrades the model, not the length. Pricing it at the `deep`
  // ceiling would double the exposure for no gain in first-impression quality.
  const atFree = pricing.FREE_WELCOME_PREMIUM_READINGS
    * pricing.worstCaseCallCost(pricing.DEEP_MODEL, 'free');
  const atDeep = pricing.FREE_WELCOME_PREMIUM_READINGS
    * pricing.worstCaseCallCost(pricing.DEEP_MODEL, 'deep');

  assert.ok(atDeep > atFree, 'sanity: deep class must be more expensive than free class');
  assert.ok(
    pricing.welcomeAllowanceCostUsd() <= Math.ceil(atFree * 1000) / 1000,
    'stated exposure must be computed at the free output ceiling'
  );
});

test('welcome allowance does not consume the subscriber margin budget', () => {
  // The allowance is spent on free accounts and is accounted separately from the
  // per-plan derived budget. Confirm the margin floor is untouched by it.
  for (const plan of ['weekly', 'monthly', 'annual']) {
    assert.ok(
      pricing.worstCaseMargin(plan) >= pricing.TARGET_GROSS_MARGIN,
      `${plan} margin fell below the floor`
    );
  }
});

// ── Free users are never routed to the premium model by accident ────────────────

test('resolveModelForUser gives free users the standard model unless welcome-eligible', async () => {
  // No Firestore in this environment, so claimWelcomeReading's read throws and the
  // allowance must fail CLOSED to the standard model. That is the assertion: an
  // unavailable ledger can never hand out premium calls to unpaid accounts.
  const withoutOptIn = await resolveModelForUser({ uid: 'u1', isPremium: false });
  assert.strictEqual(withoutOptIn.modelId, pricing.STANDARD_MODEL);
  assert.strictEqual(withoutOptIn.tier, 'standard');

  const optedInButLedgerDown = await resolveModelForUser({
    uid: 'u1',
    isPremium: false,
    welcomeEligible: true,
  });
  assert.strictEqual(
    optedInButLedgerDown.modelId,
    pricing.STANDARD_MODEL,
    'welcome allowance must fail closed when the ledger is unreachable'
  );
});

test('claimWelcomeReading fails closed on a missing uid', async () => {
  assert.strictEqual(await claimWelcomeReading(''), false);
  assert.strictEqual(await claimWelcomeReading(undefined), false);
});
