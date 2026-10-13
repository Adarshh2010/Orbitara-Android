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

test('conversational answers and every other task default to the standard model', () => {
  // Deep Reading is chosen per question by budgetService.resolveModelForUser, not here.
  for (const taskType of ['chat', 'reading', 'vision', 'anything']) {
    assert.strictEqual(aiService.resolveModel(taskType, false), pricing.STANDARD_MODEL);
    assert.strictEqual(aiService.resolveModel(taskType, true), pricing.STANDARD_MODEL);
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

function mockOpenRouter(t, statuses = []) {
  const recorder = require('../telemetry/aiRecorder');
  t.mock.method(recorder, 'recordAiCall', () => {});
  const oldKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => {
    if (oldKey === undefined) delete process.env.OPENROUTER_API_KEY;
    else process.env.OPENROUTER_API_KEY = oldKey;
  });
  const requests = [];
  t.mock.method(global, 'fetch', async (_url, init) => {
    requests.push(JSON.parse(init.body));
    const status = statuses.shift() || 200;
    if (status !== 200) return { ok: false, status, json: async () => ({}) };
    return { ok: true, status: 200, json: async () => ({
      choices: [{ message: { content: 'A complete answer.' } }],
      usage: { prompt_tokens: 1800, completion_tokens: 200 },
    }) };
  });
  return requests;
}

test('Ask requests carry no sampling settings; normal answers are written without thinking', async (t) => {
  const requests = mockOpenRouter(t);
  const { result, usage } = await aiService.withUsage(() =>
    aiService.callOpenRouter(pricing.STANDARD_MODEL, 'A synthetic question', 'Be specific.', 700));
  assert.equal(result, 'A complete answer.');
  assert.equal(requests.length, 1);
  assert.equal(requests[0].model, 'openai/gpt-6-luna');
  assert.deepEqual(requests[0].reasoning, { enabled: false });
  assert.equal(requests[0].temperature, undefined);
  assert.equal(requests[0].max_tokens, 700);
  assert.equal(usage.calls[0].modelId, 'openai/gpt-6-luna');
  assert.ok(pricing.estimateCallCost(usage.modelId, usage.inputTokens, usage.outputTokens) > 0);

  await aiService.callOpenRouter(pricing.DEEP_MODEL, 'q', 's', 4000);
  assert.equal(requests[1].model, 'openai/gpt-6.1-sol');
  assert.deepEqual(requests[1].reasoning, { exclude: true });
  assert.equal(requests[1].temperature, undefined);
});

test('a model that rejects its request settings is retried once with defaults', async (t) => {
  const requests = mockOpenRouter(t, [400]);
  const result = await aiService.callOpenRouter(pricing.STANDARD_MODEL, 'q', 's', 700);
  assert.equal(result, 'A complete answer.');
  assert.equal(requests.length, 2);
  assert.equal(requests[1].model, 'openai/gpt-6-luna');
  assert.equal(requests[1].reasoning, undefined);
  assert.equal(requests[1].temperature, undefined);
});

test('chat answers lose em and en dashes; metadata is untouched', () => {
  const raw = 'Wait a little \u2014 money settles May\u2013October.\n[[ORBITARA_META]]\n{"followUps":["A \u2014 B?"]}';
  assert.equal(aiService.tidyAnswerDashes(raw),
    'Wait a little, money settles May-October.\n[[ORBITARA_META]]\n{"followUps":["A \u2014 B?"]}');
  assert.equal(aiService.tidyAnswerDashes('No dashes here.'), 'No dashes here.');
});

test('structured jobs keep GPT-5.4 with its supported parameters', async (t) => {
  const requests = mockOpenRouter(t);
  await aiService.callOpenRouter(pricing.STRUCTURED_MODEL, 'q', 's', 700, { jsonMode: true });
  assert.equal(requests[0].model, 'openai/gpt-5.4');
  assert.deepEqual(requests[0].reasoning, { effort: 'none' });
  assert.equal(requests[0].temperature, undefined);
});

test('Gemini usage includes billed thinking and never invents missing token counts', () => {
  assert.deepStrictEqual(aiService.geminiUsage({promptTokenCount: 100, candidatesTokenCount: 20, thoughtsTokenCount: 300}),
    {inputTokens: 100, outputTokens: 320});
  assert.deepStrictEqual(aiService.geminiUsage({promptTokenCount: 100, candidatesTokenCount: 0}),
    {inputTokens: 100, outputTokens: 0});
  assert.equal(aiService.geminiUsage({promptTokenCount: 100}).outputTokens, undefined);
  assert.equal(aiService.geminiUsage({candidatesTokenCount: 20, thoughtsTokenCount: -1}).outputTokens, undefined);
});

test('invalid usage cannot credit negative spend or mark absent counts as measured', async () => {
  const {usage} = await aiService.withUsage(async () => {
    aiService.noteUsage(null, null, 'test');
    aiService.noteUsage(100, -30, 'test');
    aiService.noteUsage(NaN, 20, 'test');
  });
  assert.equal(usage.measured, false);
  assert.deepStrictEqual(usage.calls, []);
});

test('Gemini returns the answer after thought parts and records the actual model and all output', async (t) => {
  t.mock.method(require('../telemetry/aiRecorder'), 'recordAiCall', () => {});
  const oldKey = process.env.GEMINI_API_KEY;
  process.env.GEMINI_API_KEY = 'synthetic-test-key';
  t.after(() => { if (oldKey === undefined) delete process.env.GEMINI_API_KEY; else process.env.GEMINI_API_KEY = oldKey; });
  let model;
  t.mock.method(global, 'fetch', async (url) => {
    model = String(url).match(/models\/([^:]+):/)[1];
    return {ok: true, status: 200, json: async () => ({
      candidates: [{content: {parts: [{thought:true,text:'Private reasoning summary'}, {text:'Your reading.'}, {text:' A useful detail.'}]}}],
      usageMetadata: {promptTokenCount:100, candidatesTokenCount:20, thoughtsTokenCount:300},
    })};
  });
  const {result,usage} = await aiService.withUsage(() => aiService.callGemini({contents:[]}, 'synthetic-test'));
  assert.equal(result, 'Your reading. A useful detail.');
  assert.equal(usage.calls[0].modelId, `google/${model}`);
  assert.equal(usage.outputTokens, 320);
});
