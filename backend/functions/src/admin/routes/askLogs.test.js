const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { boot, account, adminDoc, installFetch, jsonResponse } = require('./a2TestHarness');

test('Ask logs capture the actual question, returned answer and measured OpenRouter charge once; reads are protected and audited', async (t) => {
  const app = await boot({ ...account('reader'), ...adminDoc('analyst@example.com', 'analyst') }, {
    generate: async (args, ai) => {
      ai.noteUsage(1000, 200, 'openai/gpt-4o-mini', { generationId: 'gen-real123', reportedCostUsd: .0041 });
      return 'Your returned answer.';
    },
  });
  t.after(() => app.close());
  const body = { prompt: 'When will I change jobs?', systemOverride: 'SECRET CHART CONTEXT', history: [{ q: 'PRIVATE HISTORY', a: 'earlier' }],
    metered: true, requestId: crypto.randomUUID(), language: 'English' };
  const sent = await app.call('POST', '/ask', { token: 'uid:reader', body });
  assert.equal(sent.status, 200, sent.raw);
  const stored = app.fake.paths().filter((p) => p.startsWith('ask_logs/'));
  assert.equal(stored.length, 1);
  const data = app.fake.read(stored[0]);
  assert.equal(data.question, body.prompt);
  assert.equal(data.answer, sent.body.responseText);
  assert.equal(data.costUsd, .0041);
  assert.equal(data.costSource, 'openrouter');
  assert.equal(data.calls[0].generationId, 'gen-real123');
  assert.equal(data.chargedQuestions, 1);
  assert.equal(JSON.stringify(data).includes('SECRET CHART CONTEXT'), false);
  assert.equal(JSON.stringify(data).includes('PRIVATE HISTORY'), false);
  assert.equal((await app.call('POST', '/ask', { token: 'uid:reader', body })).status, 200);
  assert.equal(app.fake.paths().filter((p) => p.startsWith('ask_logs/')).length, 1);

  assert.equal((await app.call('GET', '/admin/ai/logs')).status, 401);
  assert.equal((await app.as('analyst@example.com').get('/ai/logs')).status, 403);
  const list = await app.owner.get('/ai/logs');
  assert.equal(list.status, 200, list.raw);
  assert.equal(list.body.items[0].question, body.prompt);
  assert.equal(list.body.items[0].answer, undefined);
  const id = list.body.items[0].id;
  assert.equal((await app.owner.get(`/ai/logs/${id}`)).body.answer, sent.body.responseText);
  const summary = (await app.owner.get('/ai/logs/summary')).body;
  assert.equal(summary.totals.questions, 1);
  assert.equal(summary.totals.reportedCostUsd, .0041);
  assert.equal(summary.totals.estimatedCostUsd, 0);
  assert.ok(app.auditActions().includes('ai.logs.list'));
  assert.ok(app.auditActions().includes('ai.logs.read'));
});

test('failed Ask requests log unknown costs and the confirmed refund; app-initiated readings are excluded', async (t) => {
  const app = await boot(account('reader'), { generate: async () => { throw new Error('provider is down'); } });
  t.after(() => app.close());
  const response = await app.call('POST', '/ask', { token: 'uid:reader', body: {
    prompt: 'Will work improve?', metered: true, requestId: crypto.randomUUID(),
  } });
  assert.equal(response.status, 503);
  const logs = (await app.owner.get('/ai/logs')).body.items;
  assert.equal(logs.length, 1);
  assert.equal(logs[0].costUsd, null);
  assert.equal(logs[0].status, 'failed');
  assert.equal(logs[0].chargedQuestions, 1);
  assert.equal(logs[0].refundedQuestions, 1);
  await app.call('POST', '/ask', { token: 'uid:reader', body: { prompt: 'A short line', category: 'compat_insight' } });
  assert.equal((await app.owner.get('/ai/logs')).body.items.length, 1);
});

test('OpenRouter lookup uses only recorded generation IDs, keeps the key server-side, and marks unavailable data honestly', async (t) => {
  const id = 'a'.repeat(64);
  const app = await boot({ [`ask_logs/${id}`]: { uid: 'reader', question: 'Question', answer: 'Answer', atMs: Date.now(), calls: [{ generationId: 'gen-real123' }] } });
  const previous = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'server-only-secret';
  const outbound = installFetch({ 'https://openrouter.ai/api/v1/generation?': async (url, init) => {
    assert.equal(url, 'https://openrouter.ai/api/v1/generation?id=gen-real123');
    assert.equal(init.headers.Authorization, 'Bearer server-only-secret');
    return jsonResponse(200, { data: { id: 'gen-real123', model: 'openai/gpt-4o-mini', total_cost: .0041,
      tokens_prompt: 1000, tokens_completion: 200, provider_name: 'OpenAI', api_key_name: 'DO NOT EXPOSE', user_agent: 'PRIVATE' } });
  } });
  t.after(async () => { outbound.restore(); if (previous === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = previous; await app.close(); });
  const response = await app.owner.get(`/ai/logs/${id}/openrouter`);
  assert.equal(response.status, 200);
  assert.equal(response.body.items[0].total_cost, .0041);
  assert.equal(response.raw.includes('server-only-secret'), false);
  assert.equal(response.raw.includes('DO NOT EXPOSE'), false);
  assert.equal(response.raw.includes('PRIVATE'), false);
  assert.equal((await app.owner.get('/ai/logs/not-valid/openrouter')).status, 404);
  assert.equal(outbound.calls.length, 1);
});

test('Ask log pages retain same-time records, expire after 30 days and are erased with the account', async (t) => {
  const now = Date.now();
  const seed = account('reader');
  for (let i = 1; i <= 3; i++) seed[`ask_logs/${String(i).repeat(64)}`] = { uid: 'reader', atMs: now, question: `Question ${i}`, answer: 'Answer' };
  seed[`ask_logs/${'f'.repeat(64)}`] = { uid: 'reader', atMs: now - 31 * 86400000, question: 'Expired' };
  const app = await boot(seed);
  t.after(() => app.close());
  const first = await app.owner.get('/ai/logs?limit=2');
  assert.equal(first.body.items.length, 2);
  const second = await app.owner.get(`/ai/logs?limit=2&cursor=${encodeURIComponent(first.body.nextCursor)}`);
  assert.equal(second.body.items.length, 1);
  assert.equal(new Set([...first.body.items, ...second.body.items].map((r) => r.id)).size, 3);
  assert.equal((await app.owner.get(`/ai/logs/${'f'.repeat(64)}`)).status, 404);
  assert.equal((await app.owner.get('/ai/logs?cursor=bad')).status, 400);
  await require('../../services/accountService').eraseAccountData('reader');
  assert.equal(app.fake.paths().filter((p) => p.startsWith('ask_logs/')).length, 0);
});

test('cost estimates stay separate from confirmed charges and a failed log write cannot fail an answer', async (t) => {
  const app = await boot(account('reader'));
  t.after(() => app.close());
  const { buildLog, recordAsk } = require('../../services/askLogService');
  const estimated = buildLog({ uid: 'reader', question: 'Q', usage: { calls: [{ modelId: 'openai/gpt-4o-mini', inputTokens: 100, outputTokens: 20 }] } });
  assert.equal(estimated.costSource, 'estimate');
  assert.equal(estimated.reportedCostUsd, 0);
  assert.ok(estimated.estimatedCostUsd > 0);
  const original = app.fake.db.runTransaction;
  app.fake.db.runTransaction = async () => { throw new Error('unavailable'); };
  await assert.doesNotReject(() => recordAsk({ uid: 'reader', question: 'Q' }));
  app.fake.db.runTransaction = original;
});

test('reading memory: the same question from the same reader is handed its earlier reading; a new question or new birth details is not', async (t) => {
  const seen = [];
  let n = 0;
  const app = await boot(account('reader'), {
    generate: async (args) => {
      seen.push(args.earlierReading || null);
      n += 1;
      return `Yes, the promotion comes in November 2026. Answer ${n}.\n[[ORBITARA_META]]\n{"followUps":["a?","b?","c?","d?"]}`;
    },
  });
  t.after(() => app.close());
  const chart = 'Verified User Profile:\nDOB: 14/03/1998 | Time: 06:40 | Place: New Delhi, India\nAscendant: Aquarius';
  const ask = (prompt, systemOverride = chart) => app.call('POST', '/ask', {
    token: 'uid:reader', body: { prompt, systemOverride, metered: true, requestId: crypto.randomUUID(), language: 'English' },
  });

  assert.equal((await ask('Will I get a promotion this year?')).status, 200);
  assert.equal(seen[0], null, 'nothing on record the first time');

  // Asked again in other words: same key, so the earlier answer comes back as memory.
  assert.equal((await ask('will i get a PROMOTION this year')).status, 200);
  assert.ok(seen[1] && seen[1].text.startsWith('Yes, the promotion comes in November 2026. Answer 1.'));
  assert.equal(seen[1].text.includes('ORBITARA_META'), false, 'only the visible answer is remembered');

  // A different question has no memory.
  assert.equal((await ask('When will I buy my own house?')).status, 200);
  assert.equal(seen[2], null);

  // Corrected birth time: the old reading no longer applies.
  assert.equal((await ask('Will I get a promotion this year?', chart.replace('06:40', '09:15'))).status, 200);
  assert.equal(seen[3], null);

  // Another reader never sees it.
  const { findEarlierReading, questionKey, chartKey } = require('../../services/askLogService');
  assert.equal(await findEarlierReading({ uid: 'someone-else', question: 'Will I get a promotion this year?', context: chart }), null);
  // Older than three weeks is not reused.
  assert.equal(await findEarlierReading({ uid: 'reader', question: 'Will I get a promotion this year?', context: chart }, Date.now() + 22 * 86400000), null);

  // Keys: filler words, case, order and punctuation do not matter; the subject does.
  assert.equal(questionKey('Will I get a promotion this year?'), questionKey('this year, will I get a promotion'));
  assert.notEqual(questionKey('Will I get a promotion this year?'), questionKey('Will I get a raise this year?'));
  assert.equal(questionKey('hi'), '');
  assert.equal(chartKey('Birth date: 1998-03-14\nBirth time: 06:40\nBirth place: Delhi'), chartKey('x\nBirth date: 1998-03-14\nBirth time: 06:40\nBirth place: Delhi\ny'));
  assert.notEqual(chartKey(chart), chartKey(chart.replace('06:40', '09:15')));
  // The log holds only hashes of the question and birth line, never the context.
  const stored = app.fake.read(app.fake.paths().filter((p) => p.startsWith('ask_logs/'))[0]);
  assert.match(stored.questionKey, /^[0-9a-f]{32}$/);
  assert.equal(JSON.stringify(stored).includes('New Delhi'), false);
});

test('the earlier reading reaches the Ask prompt with the rule to keep its verdict', () => {
  const { buildOracleSystemPrompt } = require('../../services/aiService');
  const earlierReading = { atMs: Date.UTC(2026, 10, 1), text: 'Yes, the promotion comes in November 2026.' };
  const withMemory = buildOracleSystemPrompt({ prompt: 'Will I get a promotion this year?', earlierReading }).system;
  assert.match(withMemory, /Your earlier reading for this same question, given on 2026-11-01/);
  assert.match(withMemory, /Yes, the promotion comes in November 2026\./);
  assert.match(withMemory, /Keep any interpretation and timing that the supplied facts still support/);
  assert.doesNotMatch(buildOracleSystemPrompt({ prompt: 'Will I get a promotion this year?' }).system, /Your earlier reading/);
  assert.doesNotMatch(buildOracleSystemPrompt({ prompt: 'x', taskType: 'horoscope', systemOverride: 'h', earlierReading }).system, /Your earlier reading/);
});
