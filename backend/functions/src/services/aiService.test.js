const test = require('node:test');
const assert = require('node:assert');

const aiService = require('./aiService');
// A Claude call sends the system prompt as cacheable parts; read it as the one text it is.
const flatSystem = (c) => (Array.isArray(c) ? c.map((part) => part.text).join('\n\n') : c);
const pricing = require('../pricing');

test('OpenRouter generation ID, returned model and reported charge reach the real usage collector', async (t) => {
  const recorder = require('../telemetry/aiRecorder');
  const records = [];
  t.mock.method(recorder, 'recordAiCall', (record) => records.push(record));
  const oldKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => { if (oldKey === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = oldKey; });
  t.mock.method(global, 'fetch', async () => ({ ok: true, status: 200, json: async () => ({
    id: 'gen-recorded123', model: 'openai/gpt-4o-mini', choices: [{ message: { content: 'Returned answer.' } }],
    usage: { prompt_tokens: 1000, completion_tokens: 200, cost: .0041 },
  }) }));
  const { usage } = await aiService.withUsage(() => aiService.callOpenRouter(pricing.STANDARD_MODEL, 'Question', 'Private chart context'));
  assert.strictEqual(usage.calls[0].generationId, 'gen-recorded123');
  assert.strictEqual(usage.calls[0].modelId, 'openai/gpt-4o-mini');
  assert.strictEqual(usage.calls[0].reportedCostUsd, .0041);
  assert.strictEqual(records[0].generationId, 'gen-recorded123');
  assert.strictEqual(records[0].reportedCostUsd, .0041);
});

test('generation records survive missing token usage without pretending the tokens were measured', async (t) => {
  const { usage } = await aiService.withUsage(async () => {
    aiService.noteUsage(undefined, undefined, pricing.STANDARD_MODEL, { generationId: 'gen-noTokens', reportedCostUsd: .001 });
    return 'Answer';
  });
  assert.strictEqual(usage.measured, false);
  const log = require('./askLogService').buildLog({ uid: 'reader', question: 'Question', usage });
  assert.strictEqual(log.inputTokens, null);
  assert.strictEqual(log.costUsd, .001);
  assert.strictEqual(log.costSource, 'openrouter');
});

test('a rejected horoscope request does not retry settings or switch models', async (t) => {
  const originalKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => {
    if (originalKey === undefined) delete process.env.OPENROUTER_API_KEY;
    else process.env.OPENROUTER_API_KEY = originalKey;
  });
  const fetch = t.mock.method(global, 'fetch', async () => ({ ok: false, status: 400 }));
  await assert.rejects(aiService.generateOracleResponse({
    taskType: 'horoscope', prompt: 'Sample daily reading', systemOverride: 'Sample horoscope instructions',
  }));
  assert.strictEqual(fetch.mock.callCount(), 1);
});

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
  // Written once per sign per day (only for signs people read), so its ceiling is not a
  // per-reader cost: it leaves room for Sonnet's light thinking and stays bounded.
  assert.ok(pricing.MAX_OUTPUT_TOKENS.horoscope <= 2400, 'horoscope ceiling stays bounded');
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

  await aiService.callOpenRouter(pricing.REPORT_MODEL, 'q', 's', 4000);
  assert.equal(requests[1].model, 'anthropic/claude-sonnet-5.5');
  // Sonnet (the report writer) thinks lightly, so it lands inside its deadlines.
  assert.deepEqual(requests[1].reasoning, { effort: 'low', exclude: true });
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

test('invalid usage cannot credit negative spend or mark absent counts as measured', async () => {
  const {usage} = await aiService.withUsage(async () => {
    aiService.noteUsage(null, null, 'test');
    aiService.noteUsage(100, -30, 'test');
    aiService.noteUsage(NaN, 20, 'test');
  });
  assert.equal(usage.measured, false);
  assert.deepStrictEqual(usage.calls, []);
});

test('every fallback, Gemini included, goes through OpenRouter with one key', async (t) => {
  const requests = [];
  t.mock.method(require('../telemetry/aiRecorder'), 'recordAiCall', () => {});
  const oldKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => { if (oldKey === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = oldKey; });
  t.mock.method(global, 'fetch', async (url, init) => {
    assert.match(String(url), /^https:\/\/openrouter\.ai\//, 'no other provider is called');
    const body = JSON.parse(init.body);
    requests.push(body.model);
    if (body.model !== pricing.FAILOVER_MODEL) return { ok: false, status: 503, json: async () => ({}) };
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content: 'Your reading.' } }], usage: { prompt_tokens: 10, completion_tokens: 5 } }) };
  });
  const text = await aiService.generateOracleResponse({ prompt: 'Will I get the job?', isPremium: true, taskType: 'chat', systemOverride: 'ctx' });
  assert.equal(text, 'Your reading.');
  // A Pro reader's real question goes to Gemini 3.6 first (free and bought: Sonnet).
  assert.deepEqual(requests, [pricing.ASK_TIMING_MODEL, pricing.CROSS_PROVIDER_MODEL, pricing.FAILOVER_MODEL]);
});

test('an answer that says what the chart cannot tell gets one more try on the same model', async (t) => {
  const calls = [];
  t.mock.method(require('../telemetry/aiRecorder'), 'recordAiCall', () => {});
  const oldKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => { if (oldKey === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = oldKey; });
  const answers = [
    'I can\u2019t tell from your chart alone whether he loves you.',
    'It leans yes: Rahu in your 7th house makes this bond intense and real.',
  ];
  t.mock.method(global, 'fetch', async (url, init) => {
    const body = JSON.parse(init.body);
    calls.push({ model: body.model, system: flatSystem(body.messages[0].content) });
    const content = answers[calls.length - 1];
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content } }], usage: { prompt_tokens: 10, completion_tokens: 5 } }) };
  });
  const text = await aiService.generateOracleResponse({ prompt: 'Does he love me?', isPremium: false, taskType: 'chat', systemOverride: 'ctx' });
  assert.equal(text, answers[1]);
  assert.equal(calls.length, 2);
  assert.equal(calls[1].model, calls[0].model, 'the retry stays on the same model');
  assert.match(calls[1].system, /REWRITE NOTE: the previous draft failed the Ask voice: it refused or disclaimed/);
  assert.match(calls[1].system, /The answer within the first sentence or two/);
  assert.match(calls[1].system, /Use only placements, periods and dates present in the context/);
});

test('a clean answer is not retried, and a retry that hedges as much keeps the first answer', async (t) => {
  t.mock.method(require('../telemetry/aiRecorder'), 'recordAiCall', () => {});
  const oldKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => { if (oldKey === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = oldKey; });
  let n = 0;
  let reply = 'It leans yes, from October 2027.';
  t.mock.method(global, 'fetch', async () => {
    n += 1;
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content: reply } }], usage: { prompt_tokens: 10, completion_tokens: 5 } }) };
  });
  assert.equal(await aiService.generateOracleResponse({ prompt: 'q', isPremium: false, taskType: 'chat', systemOverride: 'ctx' }), reply);
  assert.equal(n, 1);

  n = 0;
  reply = 'Your chart cannot tell me what he feels.';
  assert.equal(await aiService.generateOracleResponse({ prompt: 'q', isPremium: false, taskType: 'chat', systemOverride: 'ctx' }), reply);
  assert.equal(n, 2);
});

test('a slow model is joined by the cross-provider model and the first good answer wins', async (t) => {
  t.mock.method(require('../telemetry/aiRecorder'), 'recordAiCall', () => {});
  const saved = { key: process.env.OPENROUTER_API_KEY, hedge: process.env.ASK_HEDGE_AFTER_MS };
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  process.env.ASK_HEDGE_AFTER_MS = '60';
  t.after(() => {
    for (const [k, v] of [['OPENROUTER_API_KEY', saved.key], ['ASK_HEDGE_AFTER_MS', saved.hedge]]) {
      if (v === undefined) delete process.env[k]; else process.env[k] = v;
    }
  });
  const calls = [];
  let holdPrimary = true;
  let releasePrimary;
  t.mock.method(global, 'fetch', async (url, init) => {
    const { model } = JSON.parse(init.body);
    calls.push(model);
    if (model === pricing.ASK_TIMING_MODEL && holdPrimary) await new Promise((r) => { releasePrimary = r; });
    const content = model === pricing.ASK_TIMING_MODEL ? 'It leans yes, from the model.' : 'It leans yes, from the backup.';
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content } }], usage: { prompt_tokens: 10, completion_tokens: 5 } }) };
  });
  const slow = await aiService.generateOracleResponse({ prompt: 'Will I get the job at the bank this year?', isPremium: true, taskType: 'chat', systemOverride: 'ctx' });
  assert.equal(slow, 'It leans yes, from the backup.');
  assert.deepEqual(calls, [pricing.ASK_TIMING_MODEL, pricing.CROSS_PROVIDER_MODEL]);
  releasePrimary();
  await new Promise((r) => setImmediate(r));

  calls.length = 0;
  holdPrimary = false;
  const fast = await aiService.generateOracleResponse({ prompt: 'Will I get the job at the bank this year?', isPremium: true, taskType: 'chat', systemOverride: 'ctx' });
  assert.equal(fast, 'It leans yes, from the model.');
  await new Promise((r) => setTimeout(r, 120));
  assert.deepEqual(calls, [pricing.ASK_TIMING_MODEL], 'a quick answer never wakes the backup');
});

test('the fixed Ask rules go first and only Claude gets a cache breakpoint', async (t) => {
  t.mock.method(require('../telemetry/aiRecorder'), 'recordAiCall', () => {});
  const oldKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => { if (oldKey === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = oldKey; });
  const a = aiService.buildOracleSystemPrompt({ prompt: 'Will I marry Ravi?', systemOverride: 'CHART_A', answerLanguage: 'English' });
  const b = aiService.buildOracleSystemPrompt({ prompt: 'Is MBBS right for me?', systemOverride: 'CHART_B', answerLanguage: 'Hinglish', history: [{ q: 'hi', a: 'Hello. How are you?' }] });
  assert.equal(a.parts.stable, b.parts.stable, 'two readers share the same fixed rules');
  assert.doesNotMatch(a.parts.stable, /CHART_A|Ravi/);
  assert.match(a.parts.rest, /CHART_A/);
  assert.equal(a.system, `${a.parts.stable}\n\n${a.parts.rest}`);
  const sent = [];
  t.mock.method(global, 'fetch', async (url, init) => {
    const body = JSON.parse(init.body);
    sent.push(body);
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content: 'Yes, it leans yes: Venus favours it in June 2027. Who is Ravi to you?' } }],
      usage: { prompt_tokens: 3000, completion_tokens: 80, prompt_tokens_details: { cached_tokens: 2500, cache_write_tokens: 0 } } }) };
  });
  await aiService.callOpenRouter('anthropic/claude-sonnet-5.5', 'q', a.parts, 200, { singleAttempt: true });
  await aiService.callOpenRouter('google/gemini-3.6-flash', 'q', a.parts, 200, { singleAttempt: true });
  const claude = sent[0].messages[0].content;
  assert.ok(Array.isArray(claude));
  assert.deepEqual(claude[0].cache_control, { type: 'ephemeral' });
  assert.equal(claude[0].text, a.parts.stable);
  assert.equal(claude[1].cache_control, undefined);
  assert.equal(sent[1].messages[0].content, a.system, 'Gemini gets one plain string and caches the prefix itself');
});

test('real questions: Sonnet for free and bought readers, Gemini 3.6 for Pro, Lite only for greetings', () => {
  for (const q of ['Will I get the job?', 'Is Karl thinking about me?', 'Should I do MBBS?']) {
    assert.equal(aiService.routeAskModel(q, 'standard', false), pricing.ASK_HEART_MODEL, q);
    assert.equal(aiService.routeAskModel(q, 'standard', true), pricing.ASK_TIMING_MODEL, q);
  }
  assert.equal(aiService.routeAskModel('hi', 'standard', false), pricing.ASK_QUICK_MODEL);
  assert.equal(aiService.routeAskModel('ok', 'deep', false), pricing.ASK_HEART_MODEL);
});
