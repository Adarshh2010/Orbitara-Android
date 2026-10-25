const test = require('node:test');
const assert = require('node:assert/strict');

const { installFirestoreFake } = require('../services/testFirestore');
const { clearAppModules, installFetch, jsonResponse } = require('./testKit');

/**
 * Unit tests for src/telemetry: request aggregation math and flushing, AI call recording
 * (including the aiService wrappers and fallback detection), prompt versions, event
 * validation, the per-user event plan, MRR math and health thresholds.
 */

function fresh(seed = {}) {
  clearAppModules();
  const fake = installFirestoreFake(seed);
  return fake;
}

// ── request metrics ──────────────────────────────────────────────────────────────

test('request aggregation sums per minute, buckets latency and counts route errors', async () => {
  const fake = fresh();
  const rm = require('./requestMetrics');
  rm._reset();
  const at = Date.parse('2026-10-05T10:15:30Z');
  rm.record({ route: 'POST /ask', status: 200, latencyMs: 50, at });
  rm.record({ route: 'POST /ask', status: 500, latencyMs: 1500, at });
  rm.record({ route: 'GET /health', status: 404, latencyMs: 9000, at });
  rm.record({ route: 'POST /ask', status: 200, latencyMs: 250, at: at + 60_000 });
  await rm.flushNow();

  const a = fake.read('ops_minute/202610051015');
  assert.equal(a.minute, '2026-10-05T10:15');
  assert.equal(a.requests, 3);
  assert.equal(a.errors5xx, 1);
  assert.equal(a.errors4xx, 1);
  assert.equal(a.latencySumMs, 50 + 1500 + 9000);
  assert.equal(a.latencyCount, 3);
  assert.deepEqual(a.latencyBuckets, { lt100: 1, lt300: 0, lt1000: 0, lt3000: 1, lt8000: 0, gte8000: 1 });
  assert.deepEqual(a.routes['POST /ask'], { n: 2, e: 1 });
  assert.deepEqual(a.routes['GET /health'], { n: 1, e: 0 });
  assert.ok(a.expireAt instanceof Date);
  assert.equal(fake.read('ops_minute/202610051016').requests, 1);

  // A second flush adds to the same minute (increments, not overwrites).
  rm.record({ route: 'POST /ask', status: 200, latencyMs: 10, at });
  await rm.flushNow();
  assert.equal(fake.read('ops_minute/202610051015').requests, 4);
  assert.deepEqual(fake.read('ops_minute/202610051015').routes['POST /ask'], { n: 3, e: 1 });
});

test('requests are flushed at most every 20 seconds, never per request', async () => {
  const fake = fresh();
  const rm = require('./requestMetrics');
  rm._reset();
  const now = Date.now();
  for (let i = 0; i < 10; i += 1) {
    rm.record({ route: 'GET /x', status: 200, latencyMs: 5, at: now });
    rm.maybeFlush(now);
  }
  assert.equal(fake.paths().filter((p) => p.startsWith('ops_minute/')).length, 0, 'no flush before the interval');
  rm.maybeFlush(now + rm.FLUSH_INTERVAL_MS + 1);
  await rm.flushNow(); // waits for the in-flight flush
  const docs = fake.paths().filter((p) => p.startsWith('ops_minute/'));
  assert.equal(docs.length, 1);
  assert.equal(fake.read(docs[0]).requests, 10);
});

test('latency percentiles are interpolated from buckets', () => {
  fresh();
  const R = require('./readers');
  assert.equal(R.percentileFromBuckets({ lt100: 0 }, 0.5), null);
  assert.equal(R.percentileFromBuckets({ lt100: 10 }, 0.5), 50);
  // 90 fast, 10 in 3-8 s: p95 sits halfway through the 3-8 s bucket.
  assert.equal(R.percentileFromBuckets({ lt100: 90, lt8000: 10 }, 0.95), 5500);
  assert.equal(R.percentileFromBuckets({ gte8000: 4 }, 0.95), 8000);
});

test('5xx errors are written to ops_errors scrubbed of emails, tokens and long numbers', async () => {
  const fake = fresh();
  const rm = require('./requestMetrics');
  rm._reset();
  rm.recordError({ route: 'POST /ask', status: 500, message: 'failed for jane@example.com with Bearer abc.def and id 1234567890' });
  await new Promise((r) => setTimeout(r, 10));
  const [path] = fake.paths().filter((p) => p.startsWith('ops_errors/'));
  const doc = fake.read(path);
  assert.equal(doc.status, 500);
  assert.equal(doc.route, 'POST /ask');
  assert.ok(!doc.message.includes('jane@example.com'));
  assert.ok(!doc.message.includes('abc.def'));
  assert.ok(!doc.message.includes('1234567890'));
  assert.ok(doc.expireAt instanceof Date);
});

// ── AI recording ─────────────────────────────────────────────────────────────────

test('an AI call record carries cost from pricing, prompt version and a uid hash, never the uid', () => {
  fresh();
  const pricing = require('../pricing');
  const ai = require('./aiRecorder');
  const rec = ai.buildRecord(
    { provider: 'openrouter', model: pricing.DEEP_MODEL, ok: true, latencyMs: 1234, inputTokens: 1000, outputTokens: 200 },
    { req: { path: '/ask', user: { uid: 'secret_uid' } }, category: 'love' },
    Date.parse('2026-10-05T08:00:00Z'),
  );
  assert.equal(rec.feature, 'ask');
  assert.equal(rec.category, 'love');
  assert.equal(rec.costUsd, pricing.estimateCallCost(pricing.DEEP_MODEL, 1000, 200));
  assert.match(rec.promptVersion, /^ask@[0-9a-f]{8}$/);
  assert.equal(rec.dateId, '2026-10-05');
  assert.equal(rec.hourId, '2026-10-05T08');
  assert.equal(rec.uidHash.length, 16);
  assert.ok(!JSON.stringify(rec).includes('secret_uid'));
  assert.equal(rec.fallback, false);

  const fb = ai.buildRecord({ provider: 'gemini', model: 'gemini-2.5-flash', ok: false, error: new Error('Gemini 503'), label: 'generateOracleResponse-Fallback' }, {});
  assert.equal(fb.fallback, true);
  assert.equal(fb.costUsd, null);
  assert.equal(fb.error, 'Gemini 503');
  assert.equal(ai.buildRecord({ provider: 'gemini', label: 'followUps', ok: true }, { req: { path: '/ask' } }).feature, 'ask-followups');
  assert.equal(ai.buildRecord({ provider: 'openrouter', ok: true }, { feature: 'daily-horoscope' }).feature, 'daily-horoscope');
  assert.equal(ai.buildRecord({ provider: 'openrouter', ok: true }, {}).feature, 'other');
});

test('prompt versions are stable hashes of the prompt text, one per feature', () => {
  fresh();
  const pv = require('./promptVersions');
  const all = pv.allVersions();
  for (const f of ['ask', 'daily-horoscope', 'compatibility', 'report-writing', 'palmistry', 'ask-followups']) {
    assert.match(all[f], new RegExp(`^${f}@[0-9a-f]{8}$`), f);
  }
  pv._reset();
  assert.deepEqual(pv.allVersions(), all, 'same text, same version');
  assert.equal(new Set(Object.values(all).map((v) => v.split('@')[1])).size, Object.keys(all).length, 'features differ');
  assert.equal(pv.versionFor('no-such-feature'), all.other);
});

test('aiService records every provider call; a failed model then the Gemini failover (via OpenRouter) is recorded as a fallback', async (t) => {
  const fake = fresh();
  process.env.OPENROUTER_API_KEY = 'test-key';
  const pricing = require('../pricing');
  const http = installFetch({
    'https://openrouter.ai/': async (url, init) => {
      const body = JSON.parse(init.body);
      if (body.model !== pricing.FAILOVER_MODEL) return jsonResponse(503, {});
      return jsonResponse(200, { choices: [{ message: { content: 'A reading' } }], usage: { prompt_tokens: 900, completion_tokens: 100 } });
    },
  });
  t.after(() => { http.restore(); delete process.env.OPENROUTER_API_KEY; });
  const aiService = require('../services/aiService');
  const ai = require('./aiRecorder');
  ai._reset();

  const text = await aiService.generateOracleResponse({ prompt: 'Hi', isPremium: false, taskType: 'horoscope', systemOverride: 'x' });
  assert.equal(text, 'A reading');
  await ai.drain();

  const calls = fake.paths().filter((p) => p.startsWith('ai_calls/')).map((p) => fake.read(p))
    .sort((a, b) => Number(a.ok) - Number(b.ok));
  assert.equal(calls.length, 2);
  assert.ok(calls.every((c) => c.provider === 'openrouter'), 'one provider for every call');
  const [openrouter, gemini] = calls;
  assert.equal(openrouter.ok, false);
  assert.equal(openrouter.error, 'OpenRouter 503');
  assert.equal(openrouter.feature, 'daily-horoscope');
  assert.equal(openrouter.fallback, false);
  assert.equal(gemini.ok, true);
  assert.equal(gemini.fallback, true);
  assert.equal(gemini.feature, 'daily-horoscope');
  assert.equal(gemini.inputTokens, 900);
  assert.ok(gemini.costUsd > 0);

  const day = fake.read(`ai_daily/${gemini.dateId}`);
  assert.equal(day.requests, 2);
  assert.equal(day.failures, 1);
  assert.equal(day.fallbacks, 1);
  assert.equal(day.tokensIn, 900);
  assert.equal(day.features['daily-horoscope'].n, 2);
  assert.equal(Object.values(day.models).find((m) => m.name === 'gemini-3.6-flash' || /gemini/.test(m.name)).n, 1);
  const versions = fake.paths().filter((p) => p.startsWith('prompt_versions/'));
  assert.equal(versions.length, 1);
  assert.match(versions[0], /^prompt_versions\/daily-horoscope__daily-horoscope@[0-9a-f]{8}$/);
});

test('a failing telemetry store never breaks or delays the model call', async (t) => {
  fresh();
  process.env.OPENROUTER_API_KEY = 'test-key';
  const http = installFetch({
    'https://openrouter.ai/': async () => jsonResponse(200, { choices: [{ message: { content: 'ok' } }], usage: { prompt_tokens: 1, completion_tokens: 1 } }),
  });
  t.after(() => { http.restore(); delete process.env.OPENROUTER_API_KEY; });
  const fs = require('firebase-admin/firestore');
  fs.getFirestore = () => { throw new Error('firestore down'); };
  const aiService = require('../services/aiService');
  const ai = require('./aiRecorder');
  assert.equal(await aiService.callOpenRouter('openai/gpt-4o-mini', 'q', 's', 100), 'ok');
  await ai.drain();
});

// ── events ───────────────────────────────────────────────────────────────────────

test('event validation: size limits, unknown names dropped, duplicates removed, PII props dropped', () => {
  fresh();
  const ev = require('./events');
  assert.throws(() => ev.parseBody({}), ev.EventsError);
  assert.throws(() => ev.parseBody({ events: [] }), ev.EventsError);
  assert.throws(() => ev.parseBody({ events: Array.from({ length: 51 }, () => ({ name: 'session_start' })) }), /At most 50/);

  const now = Date.parse('2026-10-05T12:00:00Z');
  const at = '2026-10-05T11:00:00Z';
  const out = ev.parseBody({
    events: [
      { name: 'paywall_viewed', at, props: { placement: 'pro', birthDate: '1990-01-01', userName: 'X', lat: 1 } },
      { name: 'paywall_viewed', at, props: { placement: 'pro', birthDate: '1990-01-01', userName: 'X', lat: 1 } },
      { name: 'rm -rf', at },
      { name: 'session_start', at: '1999-01-01T00:00:00Z' },
    ],
    context: { country: 'in', platform: 'Android', appVersion: '1.4.2', source: 'google-play', device: 'Pixel 8' },
  }, now);
  assert.equal(out.events.length, 2);
  assert.equal(out.dropped, 1);
  assert.equal(out.duplicates, 1);
  assert.deepEqual(out.events.find((e) => e.name === 'paywall_viewed').props, { placement: 'pro' });
  assert.equal(out.events.find((e) => e.name === 'session_start').atMs, now, 'implausible times are clamped to now');
  assert.equal(out.context.country, 'IN');
  assert.equal(out.context.platform, 'android');
});

test('event plan: first-times once, dau once per day, retention marks, bounded activeDays', () => {
  fresh();
  const ev = require('./events');
  const { FieldValue } = require('firebase-admin/firestore');
  const now = Date.parse('2026-10-05T12:00:00Z');
  const signup = Date.parse('2026-10-04T09:00:00Z');

  // New user, first request.
  const first = ev.planWrites({
    user: {},
    events: [{ name: 'first_open', atMs: now, props: {} }, { name: 'ask', atMs: now, props: {} }],
    context: { country: 'IN', platform: 'android' },
    now,
    authCreatedMs: signup,
  });
  assert.equal(first.userPatch.signupAt.getTime(), signup);
  assert.equal(first.userPatch.cohortCounted, true);
  assert.deepEqual(first.firsts.map((f) => f.step).sort(), ['ask', 'first_open', 'signup']);
  const days = Object.fromEntries(first.daily);
  assert.ok(days['2026-10-04'].newUsers, 'new user counted on the signup day');
  assert.ok(days['2026-10-05'].dau);
  assert.ok(days['2026-10-05'].dims.country.IN.first_open);
  const cohorts = Object.fromEntries(first.cohorts);
  assert.ok(cohorts['2026-10-04'].size);
  assert.ok(cohorts['2026-10-04'].d1, 'active on day 1 after signup');

  // Same day again: no dau, no first-times, no retention mark.
  const again = ev.planWrites({
    user: { signupAt: new Date(signup), cohortCounted: true, funnel: { first_open: now, ask: now, signup }, activeDays: { '2026-10-05': true }, lastActiveAt: new Date(now - 30_000) },
    events: [{ name: 'ask', atMs: now, props: {} }],
    context: {},
    now,
  });
  assert.equal(again.firsts.length, 0);
  const againDay = Object.fromEntries(again.daily)['2026-10-05'];
  assert.equal(againDay.dau, undefined);
  assert.equal(againDay.funnel, undefined);
  assert.equal(again.cohorts.length, 0);
  assert.equal(again.userPatch.lastActiveAt, undefined, 'lastActiveAt written at most every 2 minutes');
  assert.ok(again.userPatch.featureCounts.ask instanceof FieldValue.increment(1).constructor);

  // A legacy user (signed up long ago) is not a new user and gets no cohort marks.
  const legacy = ev.planWrites({ user: {}, events: [{ name: 'session_start', atMs: now, props: {} }], context: {}, now, authCreatedMs: now - 400 * 86400000 });
  assert.equal(Object.fromEntries(legacy.daily)['2026-10-05'].newUsers, undefined);
  assert.equal(legacy.cohorts.length, 0);

  // activeDays stays bounded to 40 dates.
  const activeDays = {};
  for (let i = 1; i <= 40; i += 1) activeDays[new Date(now - i * 86400000).toISOString().slice(0, 10)] = true;
  const bounded = ev.planWrites({ user: { signupAt: new Date(signup), activeDays }, events: [{ name: 'session_start', atMs: now, props: {} }], context: {}, now });
  const deletes = Object.values(bounded.userPatch.activeDays).filter((v) => v !== true);
  assert.equal(deletes.length, 1);
});

// ── revenue + health ─────────────────────────────────────────────────────────────

test('MRR normalises weekly x4.345 and yearly /12 at each subscription\'s last known price', () => {
  fresh();
  const Rev = require('./revenue');
  const now = Date.parse('2026-10-05T00:00:00Z');
  const future = now + 10 * 86400000;
  const events = [
    { uid: 'a', productId: 'orbitara_pro_weekly', status: 'completed', amountUsd: 5.99, atMs: now - 30 * 86400000 },
    { uid: 'a', productId: 'orbitara_pro_weekly', status: 'renewal', amountUsd: 6.99, atMs: now - 2 * 86400000 },
    { uid: 'b', productId: 'orbitara_pro_annual', status: 'completed', amountUsd: 60, atMs: now - 100 * 86400000 },
    { uid: 'c', productId: 'orbitara_pro_monthly', status: 'completed', amountUsd: 12.99, atMs: now - 5 * 86400000 },
    { uid: 'c', productId: 'orbitara_pro_monthly', status: 'refunded', amountUsd: 12.99, atMs: now - 4 * 86400000 },
  ];
  const subs = [
    { uid: 'a', productId: 'orbitara_pro_weekly', period: 'weekly', status: 'active', expiresAtMs: future },
    { uid: 'b', productId: 'orbitara_pro_annual', period: 'yearly', status: 'cancelled', expiresAtMs: future },
    { uid: 'c', productId: 'orbitara_pro_monthly', period: 'monthly', status: 'active', expiresAtMs: future },
    { uid: 'd', productId: 'orbitara_pro_monthly', period: 'monthly', status: 'trial', expiresAtMs: future },
    { uid: 'e', productId: 'orbitara_pro_monthly', period: 'monthly', status: 'active', expiresAtMs: now - 1 },
  ];
  const mrr = Rev.computeMrr(subs, Rev.lastPrices(events), now);
  assert.equal(mrr.active, 3);
  assert.equal(mrr.counted, 3);
  assert.ok(Math.abs(mrr.mrrUsd - (6.99 * 4.345 + 60 / 12 + 12.99)) < 1e-9);


});

test('health thresholds: API error rate and p95, AI failure rate, minimum samples', () => {
  fresh();
  const H = require('./health');
  assert.equal(H.apiHealth({ requests: 0 }).state, 'unknown');
  assert.equal(H.apiHealth({ requests: 1000, errors: 10, p95: 500 }).state, 'healthy');
  assert.equal(H.apiHealth({ requests: 1000, errors: 30, p95: 500 }).state, 'warning');
  assert.equal(H.apiHealth({ requests: 1000, errors: 60, p95: 500 }).state, 'critical');
  assert.equal(H.apiHealth({ requests: 1000, errors: 0, p95: 4000 }).state, 'warning');
  assert.equal(H.apiHealth({ requests: 1000, errors: 0, p95: 9000 }).state, 'critical');
  assert.equal(H.apiHealth({ requests: 3, errors: 1, p95: 100 }).state, 'warning', 'small sample never critical');
  const calls = (n, f) => Array.from({ length: n }, (_, i) => ({ ok: i >= f }));
  assert.equal(H.aiHealth([]).state, 'unknown');
  assert.equal(H.aiHealth(calls(100, 4)).state, 'healthy');
  assert.equal(H.aiHealth(calls(100, 10)).state, 'warning');
  assert.equal(H.aiHealth(calls(100, 20)).state, 'critical');
  assert.equal(H.worst([H.health('healthy', ''), H.health('unknown', ''), H.health('warning', 'w')]).state, 'warning');
});

test('MRR never substitutes another region or catalog price, and test receipts are excluded', () => {
  fresh();
  const Rev = require('./revenue');
  const now = Date.now();
  const prices = Rev.lastPrices([
    { uid: 'payer', productId: 'orbitara_pro_monthly', status: 'completed', amountUsd: 3, atMs: now },
    { uid: 'tester', productId: 'orbitara_pro_monthly', status: 'completed', amountUsd: 999, atMs: now + 1, environment: 'SANDBOX' },
  ]);
  const mrr = Rev.computeMrr([
    { uid: 'payer', productId: 'orbitara_pro_monthly', status: 'active', expiresAtMs: now + 1000 },
    { uid: 'missing', productId: 'orbitara_pro_monthly', status: 'active', expiresAtMs: now + 1000 },
    { uid: 'tester', productId: 'orbitara_pro_monthly', status: 'active', expiresAtMs: now + 1000, environment: 'SANDBOX' },
  ], prices, now);
  assert.equal(mrr.mrrUsd, 3);
  assert.equal(mrr.counted, 1);
  assert.equal(mrr.priceUnknown, 1);
  assert.equal(mrr.active, 2);
});
