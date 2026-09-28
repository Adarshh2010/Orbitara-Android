const test = require('node:test');
const assert = require('node:assert');

const aiService = require('./aiService');
const pricing = require('../pricing');

// ── Model ladder ───────────────────────────────────────────────────────────────
//
// The ladder exists so that a retired model id degrades into a working reading
// instead of a 404. These tests pin the two properties that make it safe: the
// canonical id is always attempted, and every candidate is priced.

test('every tier ladder starts by attempting the canonical id or an operator override', () => {
  for (const tier of [pricing.DEEP_MODEL, pricing.STANDARD_MODEL]) {
    const candidates = aiService.openRouterCandidates(tier);
    assert.ok(candidates.length > 0, `${tier} has no candidates`);
    assert.ok(
      candidates.includes(tier),
      `${tier} ladder must always contain the canonical id as a known-good rung`
    );
  }
});

test('ladder falls back within the same price family, so accounting cannot drift', () => {
  // recordSpend is called with the canonical id, not the candidate that actually
  // served the call. A candidate that costs materially more than its canonical
  // sibling would therefore under-record spend and erode the margin floor
  // invisibly. Allow at most a 25% divergence from the canonical rate.
  for (const tier of [pricing.DEEP_MODEL, pricing.STANDARD_MODEL]) {
    const canonical = pricing.estimateCallCost(tier, 2000, 900);
    for (const candidate of aiService.openRouterCandidates(tier)) {
      const cost = pricing.estimateCallCost(candidate, 2000, 900);
      assert.ok(
        cost <= canonical * 1.25,
        `candidate '${candidate}' on tier '${tier}' costs $${cost.toFixed(4)} vs canonical $${canonical.toFixed(4)} — ` +
        `add it to pricing.MODEL_COSTS or drop it from the ladder`
      );
    }
  }
});

test('an unknown tier degrades to itself rather than throwing', () => {
  // Callers can pass a model id with no ladder (a one-off override). It must still
  // be attempted rather than producing an empty candidate list.
  assert.deepStrictEqual(aiService.openRouterCandidates('vendor/some-model'), ['vendor/some-model']);
});

test('ladders contain no duplicate rungs', () => {
  for (const tier of [pricing.DEEP_MODEL, pricing.STANDARD_MODEL]) {
    const candidates = aiService.openRouterCandidates(tier);
    assert.strictEqual(
      new Set(candidates).size,
      candidates.length,
      `${tier} ladder retries the same id twice`
    );
  }
});

// ── Routing ────────────────────────────────────────────────────────────────────

test('quality first: conversational answers use the best model for everyone; other free tasks stay standard', () => {
  // Product decision (Sep 2026): every Ask answer is written by DEEP_MODEL. Free usage stays
  // bounded by the question wallet; anything that is not a conversational answer stays cheap.
  for (const taskType of ['chat', 'reading']) {
    assert.strictEqual(aiService.resolveModel(taskType, false), pricing.DEEP_MODEL);
  }
  for (const taskType of ['vision', 'anything']) {
    assert.strictEqual(
      aiService.resolveModel(taskType, false),
      pricing.STANDARD_MODEL,
      `free user was routed to a premium model for taskType '${taskType}'`
    );
  }
});

test('horoscopes do not route premium users to the deep output ceiling', () => {
  // Horoscopes are generated in bulk by a scheduled job, so their output class is
  // the dominant recurring COGS lever. It must never resolve to `deep`.
  assert.strictEqual(
    aiService.resolveResponseClass({ isPremium: true, taskType: 'horoscope', depth: 'deep' }),
    'horoscope'
  );
  assert.ok(
    pricing.MAX_OUTPUT_TOKENS.horoscope < pricing.MAX_OUTPUT_TOKENS.deep,
    'horoscope ceiling must stay below the deep ceiling'
  );
});

test('response class is bounded for free users regardless of requested depth', () => {
  // A free user asking for a "deep" reading must not be able to raise their own
  // output ceiling — that is a client-supplied field.
  assert.strictEqual(
    aiService.resolveResponseClass({ isPremium: false, taskType: 'chat', depth: 'deep' }),
    'free'
  );
  assert.ok(pricing.MAX_OUTPUT_TOKENS.free < pricing.MAX_OUTPUT_TOKENS.deep);
});

test('every response class has a defined token ceiling', () => {
  for (const cls of ['free', 'standard', 'deep', 'horoscope']) {
    const ceiling = pricing.MAX_OUTPUT_TOKENS[cls];
    assert.ok(
      Number.isInteger(ceiling) && ceiling > 0,
      `response class '${cls}' has no usable token ceiling`
    );
  }
});
