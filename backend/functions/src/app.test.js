const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const path = require('node:path');

const { installFirestoreFake } = require('./services/testFirestore');
const pricing = require('./pricing');
const { utcDateId } = require('./time');

/**
 * End-to-end tests for the HTTP API.
 *
 * Every route runs for real: Express, the auth and App Check middleware, the handlers,
 * and the services, against the in-memory Firestore from testFirestore.js. Only the
 * edges are stubbed — Firebase Auth / App Check token verification, and outbound HTTP
 * (the model providers, Prokerala, RevenueCat) through `global.fetch`.
 *
 * Each exploit found in the September 2026 audit has a test here that reproduces the
 * attack and asserts it now fails.
 */

const UID = 'user_a';
const TOKEN = `uid:${UID}`;
const REQUEST_1 = '11111111-1111-4111-8111-111111111111';
const REQUEST_2 = '22222222-2222-4222-8222-222222222222';

function stubModule(name, exports) {
  const id = require.resolve(name);
  require.cache[id] = { id, filename: id, loaded: true, children: [], paths: [], exports };
}

/** Clears every module under src/ (and dailyHoroscope.js) so each test gets fresh state. */
function clearAppModules() {
  const root = path.resolve(__dirname, '..');
  for (const key of Object.keys(require.cache)) {
    if (key.includes('node_modules')) continue;
    if (key.startsWith(root) && !key.endsWith('testFirestore.js') && !key.endsWith('app.test.js')) {
      delete require.cache[key];
    }
  }
}

/**
 * Outbound HTTP. `calls` records every request by host so tests can assert that an
 * exploit did not reach a paid provider.
 */
function installFetch(routes = {}) {
  const calls = [];
  const realFetch = global.fetch;
  global.fetch = async (url, init = {}) => {
    const target = String(url);
    calls.push({ url: target, init });
    for (const [prefix, handler] of Object.entries(routes)) {
      if (target.startsWith(prefix)) return handler(target, init);
    }
    throw new Error(`unexpected outbound request in test: ${target}`);
  };
  return { calls, restore: () => { global.fetch = realFetch; } };
}

function jsonResponse(status, body) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => body,
    text: async () => JSON.stringify(body),
  };
}

/**
 * Boots the API against a fresh database.
 *
 * @param {object} seed Firestore documents keyed by path
 * @param {object} [options]
 * @param {Function} [options.generate] replacement for aiService.generateOracleResponse
 */
async function boot(seed = {}, options = {}) {
  clearAppModules();
  const fake = installFirestoreFake(seed);
  const deletedUsers = [];
  stubModule('firebase-admin/auth', {
    getAuth: () => ({
      verifyIdToken: async (token) => {
        if (!String(token).startsWith('uid:')) throw new Error('invalid token');
        return { uid: String(token).slice(4) };
      },
      getUser: async (uid) => {
        if (String(uid).startsWith('gone_')) throw Object.assign(new Error('no user'), { code: 'auth/user-not-found' });
        return { uid };
      },
      deleteUser: async (uid) => { deletedUsers.push(uid); },
      getUserByEmail: async (email) => {
        if (email !== 'reader@example.test') throw Object.assign(new Error('none'), { code: 'auth/user-not-found' });
        return { uid: 'reader', email };
      },
      generatePasswordResetLink: async (email) => {
        if (email !== 'reader@example.test') throw Object.assign(new Error('Unable to create the email action link'), { code: 'auth/internal-error' });
        return 'https://project.firebaseapp.com/__/auth/action?mode=resetPassword&oobCode=one%2Dtime&apiKey=k';
      },
    }),
  });
  stubModule('firebase-admin/app-check', {
    getAppCheck: () => ({
      verifyToken: async (token, opts = {}) => {
        // Single-use tokens for replay protection: 'fresh-limited' is new, 'used-limited'
        // has been consumed before.
        if (opts.consume && token === 'fresh-limited') return { alreadyConsumed: false };
        if (opts.consume && token === 'used-limited') return { alreadyConsumed: true };
        if (token !== 'valid-app-check') throw new Error('invalid app check');
        return {};
      },
    }),
  });

  const aiService = require('./services/aiService');
  const aiCalls = [];
  const followUpCalls = [];
  aiService.generateOracleResponse = async (args) => {
    aiCalls.push(args);
    if (options.generate) return options.generate(args, aiService);
    aiService.noteUsage(1200, 150, 'openai/gpt-4o-mini');
    return `Reading #${aiCalls.length}`;
  };
  aiService.generateFollowUps = async (...args) => {
    followUpCalls.push(args);
    throw new Error('Follow-ups require no second model call');
  };
  if (options.openRouter) aiService.callOpenRouter = options.openRouter;
  if (options.reconcile) {
    require('./services/subscriptionService').reconcileRevenueCatUser = options.reconcile;
  }

  const { createApp } = require('./app');
  const server = http.createServer(createApp());
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  async function call(method, route, { body, token = TOKEN, appCheck = 'valid-app-check', headers = {} } = {}) {
    const payload = body === undefined ? undefined : (typeof body === 'string' ? body : JSON.stringify(body));
    const requestHeaders = { ...headers };
    if (token) requestHeaders.authorization = `Bearer ${token}`;
    if (appCheck) requestHeaders['x-firebase-appcheck'] = appCheck;
    if (payload !== undefined) {
      requestHeaders['content-type'] = 'application/json';
      requestHeaders['content-length'] = Buffer.byteLength(payload);
    }
    return new Promise((resolve, reject) => {
      const req = http.request({ host: '127.0.0.1', port, method, path: route, headers: requestHeaders }, (res) => {
        let raw = '';
        res.on('data', (chunk) => { raw += chunk; });
        res.on('end', () => {
          let json = null;
          try { json = JSON.parse(raw); } catch (_) { /* non-JSON */ }
          resolve({ status: res.statusCode, body: json, headers: res.headers });
        });
      });
      req.on('error', reject);
      req.setTimeout(10_000, () => req.destroy(new Error(`request timed out: ${method} ${route}`)));
      if (payload !== undefined) req.write(payload);
      req.end();
    });
  }

  return {
    fake,
    call,
    aiCalls,
    followUpCalls,
    deletedUsers,
    close: () => new Promise((resolve) => server.close(resolve)),
  };
}

/** A welcomed account with `questions` in the wallet. */
function account(uid, fields = {}) {
  return {
    [`users/${uid}`]: {
      questions: 5,
      credits: 5,
      isPremium: false,
      compatibilityReportsRemaining: 0,
      compatibilityUsed: 0,
      lastDailyFreeQuestionDate: utcDateId(),
      createdAt: new Date('2026-09-20T00:00:00Z'),
      ...fields,
    },
    [`users/${uid}/ledger/initial_grant`]: { type: 'grant', amount: 5, reason: 'WELCOME' },
  };
}

test.beforeEach(() => {
  process.env.STREAK_TRACKING_LAUNCH = '2026-01-01T00:00:00Z';
  process.env.APPCHECK_REQUIRED = 'true';
  delete process.env.FUNCTIONS_EMULATOR;
});

// ── Authentication ──────────────────────────────────────────────────────────

test('user routes reject missing tokens, bad tokens and missing App Check', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);

  assert.equal((await api.call('POST', '/ask', { token: null, body: { prompt: 'x' } })).status, 401);
  assert.equal((await api.call('POST', '/ask', { token: 'forged', body: { prompt: 'x' } })).status, 401);
  assert.equal((await api.call('POST', '/ask', { appCheck: null, body: { prompt: 'x' } })).status, 401);
  assert.equal(api.aiCalls.length, 0);
});

test('App Check is monitor-only until APPCHECK_REQUIRED is set', async (t) => {
  process.env.APPCHECK_REQUIRED = 'false';
  const api = await boot({ ...account(UID, { isPremium: true }) });
  t.after(api.close);
  assert.equal((await api.call('POST', '/ask', { appCheck: null, body: { prompt: 'x' } })).status, 200);
  assert.equal((await api.call('POST', '/ask', { token: null, body: { prompt: 'x' } })).status, 401,
    'the ID token is always required');
});

test('purchase sync returns exact delivery only for a valid receipt probe on the signed-in account', async (t) => {
  const productId = require('./pricing').QUESTION_PACKS[0].productId;
  const attempts = [];
  const api = await boot(account(UID), { reconcile: async (uid, probe) => {
    attempts.push({ uid, probe });
    return probe ? { questionPurchaseConfirmed: probe.transactionIds.has('verified') } : true;
  } });
  t.after(api.close);

  async function sync(transactionIds) {
    return api.call('POST', '/sync-purchases', {
      body: { questionPurchase: { productId, transactionIds } },
    });
  }
  assert.equal((await sync([])).status, 400);
  assert.equal(attempts.length, 0);
  const legacy = await api.call('POST', '/sync-purchases', { body: {} });
  assert.equal(legacy.status, 200);
  assert.equal(legacy.body.questionPurchaseConfirmed, undefined);
  const confirmed = await sync(['verified']);
  assert.equal(confirmed.status, 200);
  assert.equal(confirmed.body.questionPurchaseConfirmed, true);
  assert.equal(confirmed.body.questions, legacy.body.questions);
  assert.equal((await sync(['unrelated'])).body.questionPurchaseConfirmed, false);
  assert.deepEqual(attempts[1], {
    uid: UID, probe: { productId, transactionIds: new Set(['verified']) },
  });
});

test('unknown routes and oversized or malformed bodies return JSON errors', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);

  assert.equal((await api.call('GET', '/nope')).status, 404);
  const big = await api.call('POST', '/ask', { body: { prompt: 'x'.repeat(400_000) } });
  assert.equal(big.status, 413);
  const malformed = await api.call('POST', '/ask', { body: '{"prompt":' });
  assert.equal(malformed.status, 400);
});

// ── Exploit 1: timezone offset minted daily free questions ──────────────────

test('an out-of-range timezone offset cannot mint extra daily free questions', async (t) => {
  const api = await boot(account(UID, { questions: 0, credits: 0 }));
  t.after(api.close);

  for (const offset of ['1440', '2880', '4320', '100000']) {
    const res = await api.call('POST', '/ask', {
      body: { prompt: 'Will I move?', metered: true, requestId: crypto.randomUUID() },
      headers: { 'x-timezone-offset': offset },
    });
    assert.equal(res.status, 402, `offset ${offset} must not grant a question`);
  }
  assert.equal(api.aiCalls.length, 0);
});

test('switching between valid offsets never moves the free-question day backwards', async (t) => {
  // Seeded as if the user already received tomorrow's (UTC+14) question.
  const tomorrow = new Date(Date.now() + 14 * 3600 * 1000).toISOString().slice(0, 10);
  const api = await boot(account(UID, { questions: 0, credits: 0, lastDailyFreeQuestionDate: tomorrow }));
  t.after(api.close);

  for (const offset of ['-720', '0', '840']) {
    const res = await api.call('POST', '/ask', {
      body: { prompt: 'Love?', metered: true, requestId: crypto.randomUUID() },
      headers: { 'x-timezone-offset': offset },
    });
    assert.equal(res.status, 402, `offset ${offset} must not grant a second question`);
  }
});

test('Pro gets 10 a day; past that, purchased questions carry on, and time zones cannot reopen a day', async (t) => {
  // At today's cap with no purchased questions: refused, whatever the offset.
  const api = await boot({
    ...account(UID, { isPremium: true, premiumPlan: 'monthly', questions: 0, credits: 0 }),
    [`users/${UID}/daily_limits/${utcDateId()}`]: { aiCount: pricing.PRO_DAILY_QUESTION_CAP },
  });
  t.after(api.close);
  for (const offset of ['0', '840', '-720', '2880']) {
    const res = await api.call('POST', '/ask', {
      body: { prompt: 'Career?', requestId: crypto.randomUUID() },
      headers: { 'x-timezone-offset': offset },
    });
    assert.equal(res.status, 429, `offset ${offset}`);
    assert.equal(res.body.code, 'pro_daily_cap');
  }
  assert.equal(api.aiCalls.length, 0);
});

test('a Pro reader past today\'s 10 can keep asking with a question pack', async (t) => {
  const api = await boot({
    ...account(UID, { isPremium: true, premiumPlan: 'monthly', questions: 3, credits: 3 }),
    [`users/${UID}/daily_limits/${utcDateId()}`]: { aiCount: pricing.PRO_DAILY_QUESTION_CAP },
  });
  t.after(api.close);
  const res = await api.call('POST', '/ask', {
    body: { prompt: 'Career?', requestId: crypto.randomUUID() },
    headers: { 'x-timezone-offset': '0' },
  });
  assert.equal(res.status, 200);
  assert.equal(res.body.account.questions, 2);
  assert.equal(api.aiCalls.length, 1);
});

test('one number of questions: Pro sees today\'s remaining plus the wallet; free sees the wallet', async (t) => {
  const pro = await boot({
    ...account(UID, { isPremium: true, premiumPlan: 'monthly', questions: 5, credits: 5 }),
    [`users/${UID}/daily_limits/${utcDateId()}`]: { aiCount: 3 },
    [`users/${UID}/daily_limits/_pro_day`]: {
      latest: utcDateId(), startedAt: Date.now(), nextOpensAt: Date.parse(`${utcDateId()}T00:00:00Z`) + 86400000,
    },
  });
  t.after(pro.close);
  const res = await pro.call('GET', '/account-state', { headers: { 'x-timezone-offset': '0' } });
  assert.equal(res.status, 200);
  assert.equal(res.body.dailyQuestionsCap, pricing.PRO_DAILY_QUESTION_CAP);
  assert.equal(res.body.dailyQuestionsRemaining, pricing.PRO_DAILY_QUESTION_CAP - 3);
  assert.equal(res.body.questionsAvailable, pricing.PRO_DAILY_QUESTION_CAP - 3 + 5);

  // Asking spends today's first: the wallet is untouched and the total drops by one.
  const asked = await pro.call('POST', '/ask', {
    body: { prompt: 'Career?', requestId: crypto.randomUUID() },
    headers: { 'x-timezone-offset': '0' },
  });
  assert.equal(asked.status, 200);
  assert.equal(asked.body.account.questions, 5);
  assert.equal(asked.body.account.questionsAvailable, pricing.PRO_DAILY_QUESTION_CAP - 4 + 5);
});

test('Pro\'s 10 come back at the reader\'s midnight, not 20 hours after the first question', async (t) => {
  const yesterday = utcDateId(new Date(Date.now() - 24 * 3600 * 1000));
  const api = await boot({
    ...account(UID, { isPremium: true, premiumPlan: 'monthly', questions: 0, credits: 0 }),
    [`users/${UID}/daily_limits/${yesterday}`]: { aiCount: pricing.PRO_DAILY_QUESTION_CAP },
    // Yesterday opened late in the evening (11 hours ago); its midnight has already passed.
    [`users/${UID}/daily_limits/_pro_day`]: {
      latest: yesterday, startedAt: Date.now() - 11 * 3600 * 1000, nextOpensAt: Date.now() - 60 * 1000,
    },
  });
  t.after(api.close);
  const res = await api.call('GET', '/account-state', { headers: { 'x-timezone-offset': '0' } });
  assert.equal(res.status, 200);
  assert.equal(res.body.dailyQuestionsRemaining, pricing.PRO_DAILY_QUESTION_CAP);
});

test('showing a Pro account never opens or moves the Pro day', async (t) => {
  const api = await boot(account(UID, { isPremium: true, premiumPlan: 'monthly', questions: 0, credits: 0 }));
  t.after(api.close);
  const res = await api.call('GET', '/account-state', { headers: { 'x-timezone-offset': '840' } });
  assert.equal(res.status, 200);
  assert.equal(res.body.dailyQuestionsRemaining, pricing.PRO_DAILY_QUESTION_CAP);
  assert.equal(api.fake.read(`users/${UID}/daily_limits/_pro_day`), undefined);
});

test('a free reader\'s questionsAvailable is the wallet', async (t) => {
  const api = await boot(account(UID, { questions: 4, credits: 4 }));
  t.after(api.close);
  const res = await api.call('GET', '/account-state', { headers: { 'x-timezone-offset': '0' } });
  assert.equal(res.status, 200);
  assert.equal(res.body.questionsAvailable, res.body.questions);
  assert.equal(res.body.dailyQuestionsRemaining, 0);
});

test('a Pro reader past today\'s 10 must send a real request id before a pack question is spent', async (t) => {
  const api = await boot({
    ...account(UID, { isPremium: true, premiumPlan: 'monthly', questions: 3, credits: 3 }),
    [`users/${UID}/daily_limits/${utcDateId()}`]: { aiCount: pricing.PRO_DAILY_QUESTION_CAP },
  });
  t.after(api.close);
  for (const requestId of [undefined, '', '../x', 'not-a-uuid']) {
    const res = await api.call('POST', '/ask', { body: { prompt: 'Career?', requestId }, headers: { 'x-timezone-offset': '0' } });
    assert.equal(res.status, 400, String(requestId));
  }
  assert.equal(api.fake.read(`users/${UID}`).questions, 3, 'nothing was spent');
  assert.equal(api.aiCalls.length, 0);
});

test('a finished answer is returned even when saving its receipt fails', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);
  const questionService = require('./services/questionService');
  const original = questionService.saveLedgerResponse;
  questionService.saveLedgerResponse = async () => { throw new Error('firestore hiccup'); };
  t.after(() => { questionService.saveLedgerResponse = original; });
  const res = await api.call('POST', '/ask', { body: { prompt: 'Will I get the job?', metered: true, requestId: REQUEST_1 } });
  assert.equal(res.status, 200);
  assert.ok(res.body.responseText);
  assert.equal(res.body.model, undefined, 'the model name is not sent to the app');
  assert.equal(res.body.account.questions, 4, 'charged once, not refunded for an answer it received');
});

// ── Exploit 2: replayed request id produced unlimited answers ───────────────

test('replaying a paid request returns the stored answer and never generates again', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);

  const body = { prompt: 'Should I take the job?', metered: true, requestId: REQUEST_1 };
  const first = await api.call('POST', '/ask', { body });
  assert.equal(first.status, 200);
  assert.equal(first.body.responseText, 'Reading #1');
  assert.equal(first.body.account.questions, 4);

  for (let i = 0; i < 3; i += 1) {
    const replay = await api.call('POST', '/ask', { body });
    assert.equal(replay.status, 200);
    assert.equal(replay.body.responseText, 'Reading #1');
    assert.equal(replay.body.replayed, true);
    assert.equal(replay.body.account.questions, 4);
  }
  assert.equal(api.aiCalls.length, 1, 'the model is called exactly once');
});

test('Ask generates and replays answer-specific suggestions together in one call', async (t) => {
  const followUps = ['How can I help others without neglecting myself?', 'Where could my creativity feel most useful?',
    'How can I put my empathy into practice?', 'What boundaries would help me at work?'];
  const reading = 'Your life path 9 is associated with empathy and creativity.\n[[ORBITARA_META]]\n' + JSON.stringify({ followUps });
  const api = await boot(account(UID), { generate: async () => reading });
  t.after(api.close);
  const body = { prompt: 'What does my life path 9 mean?', metered: true, requestId: REQUEST_1 };
  const first = await api.call('POST', '/ask', { body });
  const again = await api.call('POST', '/ask', { body });
  assert.equal(first.status, 200);
  assert.equal(again.body.responseText, first.body.responseText);
  // Follow-ups are no longer offered: the stored answer carries an empty list.
  assert.deepEqual(JSON.parse(first.body.responseText.split('[[ORBITARA_META]]')[1]).followUps, []);
  assert.equal(api.aiCalls.length, 1);
  assert.equal(api.aiCalls[0].followUpContract, true);
  assert.equal(api.followUpCalls.length, 0, 'no separate suggestion generation, even if its error is caught');
  assert.equal(again.body.account.questions, 4);
});

test('Ask passes the reader\'s answer language to the model; unknown values are dropped', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);
  await api.call('POST', '/ask', { body: { prompt: 'When will I get married?', metered: true, requestId: REQUEST_1, language: 'Hinglish' } });
  await api.call('POST', '/ask', { body: { prompt: 'When will I get married?', metered: true, requestId: REQUEST_2, language: '<script>' } });
  assert.equal(api.aiCalls[0].answerLanguage, 'Hinglish');
  assert.equal(api.aiCalls[1].answerLanguage, null);
});

test('an older app (no language field) is answered in the language its context names, under current rules', async (t) => {
  const old = require('node:fs').readFileSync(require('node:path').join(__dirname, 'services/testdata/ask-context-e0d7c7c.txt'), 'utf8');
  const api = await boot(account(UID));
  t.after(api.close);
  await api.call('POST', '/ask', { body: { prompt: 'When will I get married?', metered: true, requestId: REQUEST_1, systemOverride: old } });
  assert.equal(api.aiCalls[0].answerLanguage, 'Hinglish');
  assert.doesNotMatch(api.aiCalls[0].systemOverride, /interpret only patterns supported|Reply in the exact language/);
  assert.match(api.aiCalls[0].systemOverride, /Verified Natal Chart/);
});

test('a failed reading is refunded and its request id cannot be replayed into a free answer', async (t) => {
  let fail = true;
  const api = await boot(account(UID), {
    generate: async () => {
      if (fail) throw new Error('provider down');
      return 'late answer';
    },
  });
  t.after(api.close);

  const body = { prompt: 'Health?', metered: true, requestId: REQUEST_1 };
  const failed = await api.call('POST', '/ask', { body });
  assert.equal(failed.status, 503);
  assert.equal(failed.body.code, 'ask_released');
  assert.equal(failed.body.requestId, REQUEST_1);
  assert.equal(api.fake.read(`users/${UID}`).questions, 5, 'refunded');

  fail = false;
  const replay = await api.call('POST', '/ask', { body });
  assert.equal(replay.status, 409);
  assert.equal(replay.body.code, 'ask_released');
  assert.equal(replay.body.requestId, REQUEST_1);
  assert.equal(api.aiCalls.length, 1);
  assert.equal(api.fake.read(`users/${UID}`).questions, 5);

  const retry = await api.call('POST', '/ask', { body: { ...body, requestId: REQUEST_2 } });
  assert.equal(retry.status, 200);
  assert.equal(retry.body.responseText, 'late answer');
  assert.equal(api.fake.read(`users/${UID}`).questions, 4, 'only the successful reading is paid');
});

test('an Ask that is still writing can only be checked with its original ID', async (t) => {
  let started, finish;
  const entered = new Promise((resolve) => { started = resolve; });
  const writing = new Promise((resolve) => { finish = resolve; });
  const api = await boot(account(UID), { generate: async () => { started(); await writing; return 'Original answer'; } });
  t.after(api.close);
  const body = { prompt: 'Career?', metered: true, requestId: REQUEST_1 };
  const first = api.call('POST', '/ask', { body });
  try {
    await entered;
    const waiting = await api.call('POST', '/ask', { body });
    assert.equal(waiting.status, 409);
    assert.equal(waiting.body.code, 'request_replayed');
    assert.equal(api.fake.read(`users/${UID}`).questions, 4);
    assert.equal(api.aiCalls.length, 1);
  } finally {
    finish();
  }
  assert.equal((await first).status, 200);
  const completed = await api.call('POST', '/ask', { body });
  assert.equal(completed.body.responseText, 'Original answer');
  assert.equal(completed.body.replayed, true);
});

test('a failed Pro Ask returns its original daily unit before allowing a new attempt', async (t) => {
  let fail = true;
  const api = await boot(account(UID, { isPremium: true }), {
    generate: async () => { if (fail) throw new Error('provider down'); return 'Pro answer'; },
  });
  t.after(api.close);
  const body = { prompt: 'Career?', metered: true, requestId: REQUEST_1 };
  const failed = await api.call('POST', '/ask', { body });
  assert.equal(failed.status, 503);
  assert.equal(failed.body.code, 'ask_released');
  assert.equal(api.fake.read(`users/${UID}/daily_limits/${utcDateId()}`).aiCount, 0);
  const old = await api.call('POST', '/ask', { body });
  assert.equal(old.status, 409);
  assert.equal(old.body.code, 'ask_released');
  assert.equal(api.aiCalls.length, 1);
  fail = false;
  const retry = await api.call('POST', '/ask', { body: { ...body, requestId: REQUEST_2 } });
  assert.equal(retry.status, 200);
  assert.equal(api.fake.read(`users/${UID}/daily_limits/${utcDateId()}`).aiCount, 1);
  assert.equal(api.fake.read(`users/${UID}`).questions, 5);
});

test('a failed Ask whose wallet return could not be recorded stays unresolved', async (t) => {
  const api = await boot(account(UID), { generate: async () => { throw new Error('provider down'); } });
  t.after(api.close);
  const service = require('./services/questionService');
  service.releaseAskWallet = async () => { throw new Error('write unavailable'); };
  const body = { prompt: 'Career?', metered: true, requestId: REQUEST_1 };
  const failed = await api.call('POST', '/ask', { body });
  assert.equal(failed.status, 503);
  assert.equal(failed.body.code, undefined);
  const retry = await api.call('POST', '/ask', { body });
  assert.equal(retry.status, 409);
  assert.equal(retry.body.code, 'request_replayed');
  assert.equal(api.fake.read(`users/${UID}`).questions, 4);
});

test('an empty Ask reading returns its wallet question, including Pro wallet overage', async (t) => {
  const day = utcDateId();
  const api = await boot({
    ...account(UID, { isPremium: true }),
    [`users/${UID}/daily_limits/${day}`]: { aiCount: pricing.PRO_DAILY_QUESTION_CAP },
  }, { generate: async () => ' [[ORBITARA_META]]\n{}' });
  t.after(api.close);
  const body = { prompt: 'Career?', metered: true, requestId: REQUEST_1 };
  const reply = await api.call('POST', '/ask', { body });
  assert.equal(reply.status, 503);
  assert.equal(reply.body.code, 'ask_released');
  assert.equal(api.fake.read(`users/${UID}`).questions, 5);
  assert.equal(api.fake.read(`users/${UID}/daily_limits/${day}`).aiCount, pricing.PRO_DAILY_QUESTION_CAP);
});

test('a wallet refund from an older Ask is still recognized on replay', async (t) => {
  const ledger = `users/${UID}/ledger`;
  const api = await boot({
    ...account(UID),
    [`${ledger}/${REQUEST_1}`]: { type: 'spend', amount: -1, claimed: true, reason: 'ASK' },
    [`${ledger}/${REQUEST_1}_refund`]: { type: 'grant', amount: 1, reason: 'ASK_REFUND' },
  });
  t.after(api.close);
  const reply = await api.call('POST', '/ask', { body: { prompt: 'Career?', metered: true, requestId: REQUEST_1 } });
  assert.equal(reply.status, 409);
  assert.equal(reply.body.code, 'ask_released');
  assert.equal(api.aiCalls.length, 0);
  assert.equal(api.fake.read(`users/${UID}`).questions, 5);
});

test('recorded model spend uses provider-reported tokens', async (t) => {
  let servedModel = null;
  const api = await boot(account(UID, { isPremium: true, premiumPlan: 'monthly' }), {
    generate: async (args, ai) => {
      servedModel = args.modelOverride;
      ai.noteUsage(10_000, 2_000, args.modelOverride);
      return 'short';
    },
  });
  t.after(api.close);

  const res = await api.call('POST', '/ask', { body: { prompt: 'hi' } });
  assert.equal(res.status, 200);
  const monthId = new Date().toISOString().slice(0, 7);
  const budget = api.fake.read(`users/${UID}/model_budget/${monthId}`);
  const expected = pricing.estimateCallCost(servedModel, 10_000, 2_000);
  assert.ok(Math.abs(budget.spentUsd - expected) < 1e-12,
    `spend ${budget.spentUsd} must equal the measured-token cost ${expected}, not the 2-character estimate`);
});

// ── Exploit 3: streak milestones paid on the client's word ──────────────────

test('a new account cannot claim the day-30 report by naming the day', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);

  const res = await api.call('POST', '/streak/claim', { body: { day: 30, currentStreak: 30 } });
  assert.equal(res.status, 403);
  assert.equal(res.body.code, 'milestone_not_reached');
  assert.equal(api.fake.read(`users/${UID}`).compatibilityReportsRemaining, 0);

  const small = await api.call('POST', '/streak/claim', { body: { day: 3 } });
  assert.equal(small.status, 403);
});

test('a milestone is paid once the server has seen that many days, and only once', async (t) => {
  const api = await boot({
    ...account(UID),
    [`users/${UID}/progress/streak`]: { activeDays: 29, lastActiveDate: '2000-01-01' },
  });
  t.after(api.close);

  const claim = await api.call('POST', '/streak/claim', { body: { day: 30 } });
  assert.equal(claim.status, 200, 'today\'s check-in makes it 30 distinct days');
  assert.equal(claim.body.reward, 'compatibility_report');
  assert.equal(api.fake.read(`users/${UID}`).compatibilityReportsRemaining, 1);

  const again = await api.call('POST', '/streak/claim', { body: { day: 30 } });
  assert.equal(again.status, 200);
  assert.equal(api.fake.read(`users/${UID}`).compatibilityReportsRemaining, 1, 'idempotent');
  assert.equal(claim.body.alreadyClaimed, false);
  assert.equal(again.body.alreadyClaimed, true, 'a repeat claim says so instead of announcing a reward');
});

test('a repeat question milestone reports nothing added', async (t) => {
  const api = await boot({
    ...account(UID, { questions: 0, credits: 0 }),
    [`users/${UID}/progress/streak`]: { activeDays: 6, lastActiveDate: '2000-01-01' },
  });
  t.after(api.close);

  const first = await api.call('POST', '/streak/claim', { body: { day: 7 } });
  assert.equal(first.status, 200);
  assert.equal(first.body.questions, 3);
  assert.equal(first.body.alreadyClaimed, false);

  const again = await api.call('POST', '/streak/claim', { body: { day: 7 } });
  assert.equal(again.status, 200);
  assert.equal(again.body.questions, 0);
  assert.equal(again.body.alreadyClaimed, true);
  assert.equal(api.fake.read(`users/${UID}`).questions, 3, 'paid once');
});

test('check-in counts each day once', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);

  const first = await api.call('POST', '/streak/checkin', { body: {} });
  const second = await api.call('POST', '/streak/checkin', { body: {} });
  assert.equal(first.body.activeDays, 1);
  assert.equal(second.body.activeDays, 1);
});

test('accounts older than server tracking are seeded from account age, capped by their streak', async (t) => {
  process.env.STREAK_TRACKING_LAUNCH = '2099-01-01T00:00:00Z';
  const createdAt = new Date(Date.now() - 40 * 86_400_000);
  const api = await boot(account(UID, { createdAt }));
  t.after(api.close);

  const res = await api.call('POST', '/streak/claim', { body: { day: 14, currentStreak: 14 } });
  assert.equal(res.status, 200);
  const tally = api.fake.read(`users/${UID}/progress/streak`);
  assert.equal(tally.activeDays, 14, 'seed is the smaller of account age (41) and the reported streak (14)');
});

test('streak restore charges at most once per day whatever key the client sends', async (t) => {
  const api = await boot(account(UID, { questions: 10, credits: 10 }));
  t.after(api.close);

  await api.call('POST', '/streak/restore', { body: { streakDays: 12, requestId: 'aaaaaaaaaaaa' } });
  await api.call('POST', '/streak/restore', { body: { streakDays: 12, requestId: 'bbbbbbbbbbbb' } });
  assert.equal(api.fake.read(`users/${UID}`).questions, 6);
});

test('a restore confirmed for a different day expires before spending', async (t) => {
  const api = await boot(account(UID, { questions: 10, credits: 10 }));
  t.after(api.close);

  const stale = await api.call('POST', '/streak/restore', { body: { streakDays: 12, expectedDay: '2000-01-01' } });
  assert.equal(stale.status, 409);
  assert.equal(stale.body.code, 'streak_offer_expired');
  assert.equal(api.fake.read(`users/${UID}`).questions, 10);
});

test('a paid streak receipt is owner scoped and a replay does not spend again', async (t) => {
  const api = await boot({ ...account(UID, { questions: 10, credits: 10 }), ...account('user_b') });
  t.after(api.close);
  const headers = { 'x-timezone-offset': '840' };
  const day = new Date(Date.now() + 840 * 60_000).toISOString().slice(0, 10);
  const restore = await api.call('POST', '/streak/restore', { headers, body: { streakDays: 12, expectedDay: day } });
  assert.equal(restore.body.restorationDay, day);
  // 10, less the restore, plus today's free question when +14:00 is already a later date than UTC.
  const expected = 6 + (day > new Date().toISOString().slice(0, 10) ? 1 : 0);
  assert.equal(api.fake.read(`users/${UID}`).questions, expected);
  const replay = await api.call('POST', '/streak/restore', { headers, body: { streakDays: 24, expectedDay: day } });
  assert.equal(replay.body.streakDays, 12, 'the day’s first receipt remains authoritative');
  const lookup = await api.call('POST', '/streak/restore-status', {
    headers: { 'x-timezone-offset': '-720' }, body: { expectedDay: day },
  });
  assert.deepEqual(lookup.body, { status: 'confirmed', streakDays: 12, restorationDay: day });
  assert.equal(api.fake.read(`users/${UID}`).questions, expected);
  const other = await api.call('POST', '/streak/restore-status', { token: 'uid:user_b', body: { expectedDay: day } });
  assert.equal(other.body.status, 'waiting');
});

test('an older receipt is recoverable and a missing old receipt expires without spending', async (t) => {
  const key = `users/${UID}/ledger/streak_restore_2026-01-04`;
  const api = await boot({
    ...account(UID, { questions: 6, credits: 6 }),
    [key]: { type: 'spend', amount: -4, reason: 'STREAK_RESTORE', streakDays: 12 },
    [`users/${UID}/ledger/streak_restore_2026-01-06`]: { type: 'spend', amount: -4, reason: 'STREAK_RESTORE' },
  });
  t.after(api.close);
  const lookup = await api.call('POST', '/streak/restore-status', { body: { expectedDay: '2026-01-04' } });
  assert.deepEqual(lookup.body, { status: 'confirmed', streakDays: 12, restorationDay: '2026-01-04' });
  const expired = await api.call('POST', '/streak/restore-status', { body: { expectedDay: '2026-01-05' } });
  assert.equal(expired.body.status, 'expired');
  const invalid = await api.call('POST', '/streak/restore-status', { body: { expectedDay: '2026-02-29' } });
  assert.equal(invalid.status, 400);
  const legacy = await api.call('POST', '/streak/restore-status', { body: { expectedDay: '2026-01-06' } });
  assert.deepEqual(legacy.body, { status: 'legacy' });
  assert.equal(api.fake.read(`users/${UID}`).questions, 6);
});

test('a Pro restore stores the same receipt without charging the wallet', async (t) => {
  const api = await boot(account(UID, { isPremium: true, questions: 10, credits: 10 }));
  t.after(api.close);
  const day = utcDateId();
  const restore = await api.call('POST', '/streak/restore', { body: { streakDays: 7, expectedDay: day } });
  assert.equal(restore.body.restored, true);
  const lookup = await api.call('POST', '/streak/restore-status', { body: { expectedDay: day } });
  assert.deepEqual(lookup.body, { status: 'confirmed', streakDays: 7, restorationDay: day });
  assert.equal(api.fake.read(`users/${UID}`).questions, 10);
});

// ── Exploit 4: unbounded free previews ──────────────────────────────────────

test('free report previews are bounded per day and cached previews do not count', async (t) => {
  const api = await boot({
    ...account(UID),
    [`users/${UID}/daily_limits/${utcDateId()}`]: { reportPreviews: 10 },
  });
  t.after(api.close);

  const res = await api.call('POST', '/compatibility-report', {
    body: { mode: 'preview', userSign: 'Leo', partnerSign: 'Aries', partnerName: 'New' },
  });
  assert.equal(res.status, 429);
  assert.equal(api.aiCalls.length, 0);
});

// ── Exploit 5: 2027 forecast never unlocked / unlimited charts ──────────────

test('reconciliation unlocks the 2027 forecast after purchase', async () => {
  clearAppModules();
  const fake = installFirestoreFake(account(UID));
  process.env.REVENUECAT_SECRET_KEY = 'test_secret';
  const fetchStub = installFetch({
    'https://api.revenuecat.com/': async () => jsonResponse(200, {
      subscriber: {
        entitlements: {},
        subscriptions: {},
        non_subscriptions: { orbitara_forecast_2027: [{ id: 'txn_1', purchase_date: '2026-09-27T00:00:00Z' }] },
      },
    }),
  });
  try {
    await require('./services/subscriptionService').reconcileRevenueCatUser(UID);
    assert.equal(fake.read(`users/${UID}`).forecast2027Unlocked, true);
  } finally {
    fetchStub.restore();
    delete process.env.REVENUECAT_SECRET_KEY;
  }
});

// The /report-writing fixtures: the smallest facts that pass reportWritingService's validation.
function yearFacts() {
  const ev = (date, text, tone = 'good') => ({ date, text, tone });
  const months = [];
  for (let m = 1; m <= 12; m += 1) {
    const mm = String(m).padStart(2, '0');
    months.push({
      month: m,
      sunSigns: ['Capricorn', 'Aquarius'],
      newMoon: { date: `2027-${mm}-07`, sign: 'Capricorn', house: 6 },
      fullMoon: { date: `2027-${mm}-22`, sign: 'Leo', house: 12 },
      events: [ev(`2027-${mm}-10`, 'Mars turns retrograde in Virgo', 'care')],
      retrogradesActive: ['Mars in Virgo'],
      personal: [ev(`2027-${mm}-16`, 'Venus trine your Sun')],
      bestDays: [ev(`2027-${mm}-07`, 'New Moon in Capricorn')],
      careDays: [ev(`2027-${mm}-10`, 'Mars turns retrograde in Virgo', 'care')],
    });
  }
  return {
    name: 'Alex',
    locale: 'en-US',
    houseBasis: 'sun',
    natal: { sun: 'Leo', moon: null, rising: null, mercury: 'Leo', venus: 'Cancer', mars: 'Aries', jupiter: 'Pisces', saturn: 'Aquarius' },
    jupiter: [{ sign: 'Leo', from: '2026-06-30', to: '2027-07-26', house: 12 }],
    saturn: [{ sign: 'Aries', from: null, to: null, house: 8 }],
    retrogrades: [{ planet: 'Mercury', sign: 'Pisces', from: '2027-02-10', to: '2027-03-03' }],
    eclipses: [{ date: '2027-02-06', type: 'annular solar eclipse', sign: 'Aquarius', house: 7 }],
    yearHits: [ev('2027-04-03', 'Jupiter trine your Sun')],
    months,
  };
}

function compatFacts() {
  return {
    locale: 'en-GB',
    user: { name: 'Alex', birthDate: '1996-11-04', sun: 'Scorpio', moon: 'Leo', mercury: 'Scorpio', venus: 'Libra', mars: 'Virgo', jupiter: 'Sagittarius', saturn: 'Aries' },
    partner: { name: 'Maya', birthDate: '1994-07-15', sun: 'Cancer', moon: null, mercury: 'Leo', venus: 'Gemini', mars: 'Taurus', jupiter: 'Scorpio', saturn: 'Pisces' },
    score: 81,
    verdict: 'Very strong match',
    sunAspect: 'trine',
    elements: { Fire: 3, Earth: 4, Air: 2, Water: 5 },
    aspects: [{ user: 'Venus', partner: 'Mars', aspect: 'trine', orb: 1.2, tone: 'good', theme: 'attraction' }],
  };
}

/** Any well-formed JSON the report writer accepts for every part; counts calls. */
function reportModel() {
  const calls = [];
  const para = 'Jupiter, the planet of growth, moves through your 12th house, so rest is part of the work this year.';
  const monthsPart = (from) => ({
    months: [0, 1, 2, 3, 4, 5].map((i) => ({
      month: from + i, title: `Month ${from + i}`, feel: `${para}\n\n${para}`,
      love: 'Say the kind thing first.', work: 'Finish before you start.', money: 'Check one habit.', wellbeing: 'Sleep earlier.',
      bestDaysNote: 'Fresh routines.', careDaysNote: 'Go gently.', doThis: 'Clear one evening a week.', line: 'Small steps count.',
    })),
  });
  const chapter = { title: 'Slow fire', body: para, extras: ['Cook together.', 'Walk after dinner.'] };
  const reply = (system) => {
    if (system.includes('Write the months 1 to 6')) return monthsPart(1);
    if (system.includes('Write the months 7 to 12')) return monthsPart(7);
    if (system.includes('Write the opening, themes')) {
      const area = { body: para, moves: ['Ask for help.', 'Say no once.', 'Rest on Sunday.'] };
      return {
        openingTitle: 'The year you rest', opening: [para, para, para],
        themes: [{ title: 'Rest', body: para }, { title: 'Money', body: para }, { title: 'Partners', body: para }],
        love: area, work: area, money: area, growth: area,
        priorities: [{ title: 'Sleep', why: para }, { title: 'Savings', why: para }, { title: 'Friends', why: para }],
        letter: 'Dear Alex, this is your year to rest.',
      };
    }
    if (system.includes('Write the opening and the chapters')) {
      return { openingTitle: 'Water', opening: [para, para, para], attraction: chapter, feelings: chapter, talking: chapter, love: chapter };
    }
    return {
      friction: { ...chapter, extras: ['Pause.', 'Name it.', 'Repair.'] }, longRun: chapter,
      together: { ...chapter, extras: ['Idea a.', 'Idea b.', 'Idea c.', 'Idea d.', 'Idea e.'] },
      questions: ['What do you need?', 'What scares you?', 'Where shall we go?', 'What did I miss?', 'What is next?'],
      letter: 'Dear Alex and Maya, keep choosing each other.',
    };
  };
  const fn = async (model, user, system) => {
    calls.push(model);
    return { text: JSON.stringify(reply(system)), usage: { prompt_tokens: 1000, completion_tokens: 2000 } };
  };
  return { fn, calls };
}

test('one 2027 purchase writes the buyer\'s report and one correction, not unlimited reports', async (t) => {
  const model = reportModel();
  const api = await boot(account(UID, { forecast2027Unlocked: true }), { openRouter: model.fn });
  t.after(api.close);

  const write = (version) => api.call('POST', '/report-writing', { body: { kind: 'year2027', version, facts: yearFacts() } });
  assert.equal((await write(1)).status, 200);
  assert.equal((await write(2)).status, 200);
  const third = await write(3);
  assert.equal(third.status, 409, 'a third distinct report from one purchase is refused');
  assert.equal(third.body.code, 'report_limit_reached');

  const callsBefore = model.calls.length;
  const reopen = await write(1);
  assert.equal(reopen.status, 200);
  assert.equal(reopen.body.cached, true);
  assert.equal(model.calls.length, callsBefore, 're-opening never calls the model');
});

test('an unlocked couple cannot be rewritten without limit by changing the version', async (t) => {
  const model = reportModel();
  const api = await boot(account(UID, { compatibilityReportsRemaining: 1 }), { openRouter: model.fn });
  t.after(api.close);

  const write = (version) => api.call('POST', '/report-writing', { body: { kind: 'compatibility', version, facts: compatFacts() } });
  assert.equal((await write(1)).status, 200);
  assert.equal((await write(2)).status, 200);
  assert.equal((await write(3)).status, 409);
  assert.equal(api.fake.read(`users/${UID}`).compatibilityUsed, 1, 'one allowance spent in total');
});

test('the 2027 report is refused before purchase and never calls the model', async (t) => {
  const model = reportModel();
  const api = await boot(account(UID), { openRouter: model.fn });
  t.after(api.close);
  const res = await api.call('POST', '/report-writing', { body: { kind: 'year2027', facts: yearFacts() } });
  assert.equal(res.status, 402);
  assert.equal(model.calls.length, 0);
});

test('free app-initiated readings are capped per UTC day whatever the timezone header says', async (t) => {
  const api = await boot({
    ...account(UID),
    [`users/${UID}/daily_limits/${utcDateId()}`]: { systemCount: 8 },
  });
  t.after(api.close);

  for (const offset of ['0', '840', '-720', '2880']) {
    const res = await api.call('POST', '/ask', {
      body: { prompt: 'One line on us', category: 'compat_insight' },
      headers: { 'x-timezone-offset': offset },
    });
    assert.equal(res.status, 403);
  }
  assert.equal(api.aiCalls.length, 0);
});

test('a free account cannot use an unlisted category to get unmetered readings', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);
  const res = await api.call('POST', '/ask', { body: { prompt: 'Anything', category: 'general' } });
  assert.equal(res.status, 403);
  assert.equal(api.aiCalls.length, 0);
});

// ── Exploit 6: palmistry crashed on every photo ─────────────────────────────

const PALM = 'A'.repeat(400);

test('a palm photo reading charges one question, qualifies one invite and replays for free', async (t) => {
  process.env.OPENROUTER_API_KEY = 'test_key';
  const fetchStub = installFetch({
    'https://openrouter.ai/': async () => jsonResponse(200, {
      choices: [{ message: { content: '{"isValidPalm":true,"healthScore":80,"loveScore":70,"wealthScore":60,"wisdomScore":90,"lifeLine":"Long.","heartLine":"Curved.","headLine":"Clear.","mounts":"Visible."}' } }],
      usage: { prompt_tokens: 1500, completion_tokens: 200 },
    }),
  });
  const referrer = 'palm_referrer';
  const api = await boot({
    ...account(UID, { referralPayoutPending: referrer }), ...account(referrer),
    [`referrals/${UID}`]: { refereeUid: UID, referrerUid: referrer, referrerPaid: false },
  });
  t.after(async () => { await api.close(); fetchStub.restore(); delete process.env.OPENROUTER_API_KEY; });

  const body = { base64Image: PALM, requestId: REQUEST_2, userName: 'Alex' };
  const res = await api.call('POST', '/palmistry', { body });
  assert.equal(res.status, 200);
  assert.equal(res.body.isValidPalm, true);
  assert.equal(res.body.lifeLine, 'Long.');
  const sent = JSON.parse(fetchStub.calls.find(c => c.url.startsWith('https://openrouter.ai/')).init.body);
  assert.equal(sent.max_tokens, 3800);
  assert.match(sent.messages[0].content, /70 to 110 words/);
  assert.match(sent.messages[0].content, /Never invent visible features/);
  assert.match(sent.messages[0].content, /Never make health, medical, lifespan or death claims/);

  assert.equal(res.body.healthScore, undefined, 'no health, love or wealth scores');
  assert.equal(api.fake.read(`users/${UID}`).questions, 4);

  assert.equal(api.fake.read(`users/${referrer}`).questions, 10);
  assert.equal(api.fake.read(`users/${referrer}`).referralBonusesPaid, 1);
  const replay = await api.call('POST', '/palmistry', { body });
  assert.equal(replay.status, 200);
  assert.equal(replay.body.replayed, true);
  assert.equal(api.fake.read(`users/${referrer}`).questions, 10, 'replay cannot reward the same friend twice');
  assert.equal(fetchStub.calls.filter((c) => c.url.startsWith('https://openrouter.ai/')).length, 1);
});

test('a failed palm reading responds promptly and refunds the question', async (t) => {
  process.env.OPENROUTER_API_KEY = 'test_key';
  const fetchStub = installFetch({ 'https://openrouter.ai/': async () => jsonResponse(500, {}) });
  const api = await boot(account(UID));
  t.after(async () => { await api.close(); fetchStub.restore(); delete process.env.OPENROUTER_API_KEY; });

  const res = await api.call('POST', '/palmistry', { body: { base64Image: PALM, requestId: REQUEST_2 } });
  assert.equal(res.status, 503);
  assert.equal(api.fake.read(`users/${UID}`).questions, 5);
});

test('palmistry requires a photo before charging or calling the model', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);
  const res = await api.call('POST', '/palmistry', {
    body: { requestId: REQUEST_2, userName: 'Alex' },
  });
  assert.equal(res.status, 400);
  assert.equal(api.aiCalls.length, 0);
  assert.equal(api.fake.read(`users/${UID}`).questions, 5);
});

// ── Exploit 7: unmetered astrology proxy ────────────────────────────────────

test('the astrology proxy requires App Check, enforces the daily cap, and caches', async (t) => {
  process.env.ASTROLOGY_CLIENT_ID = 'id';
  process.env.ASTROLOGY_CLIENT_SECRET = 'secret';
  const fetchStub = installFetch({
    'https://api.prokerala.com/token': async () => jsonResponse(200, { access_token: 'tok', expires_in: 3600 }),
    'https://api.prokerala.com/v2/astrology/planet-position': async (url) => {
      // The provider requires ayanamsa. The real Android proxy payload omits it.
      if (new URL(url).searchParams.get('ayanamsa') !== '1') return jsonResponse(400, { status: 'error' });
      return jsonResponse(200, { data: { planets: [] } });
    },
  });
  const api = await boot(account(UID));
  t.after(async () => {
    await api.close();
    fetchStub.restore();
    delete process.env.ASTROLOGY_CLIENT_ID;
    delete process.env.ASTROLOGY_CLIENT_SECRET;
  });

  const route = '/astrology/planet-position?coordinates=51.5,-0.12&datetime=1994-08-01T10:00:00Z';
  assert.equal((await api.call('GET', route, { appCheck: null })).status, 401);

  const first = await api.call('GET', route);
  const second = await api.call('GET', route);
  assert.equal(first.status, 200);
  assert.equal(second.status, 200);
  const upstream = fetchStub.calls.filter((c) => c.url.includes('/planet-position')).length;
  assert.equal(upstream, 1, 'second identical request is served from cache');

  await api.fake.module.getFirestore().collection('users').doc(UID).collection('daily_limits').doc(utcDateId())
    .set({ ephemerisCount: pricing.FREE_DAILY_EPHEMERIS_CAP }, { merge: true });
  assert.equal((await api.call('GET', route)).status, 429);
});

// ── Other hardening ─────────────────────────────────────────────────────────

test('a signed-in user cannot trigger the horoscope warm-up', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);
  const res = await api.call('POST', '/horoscope/warm', { body: {} });
  assert.equal(res.status, 403);
  assert.equal(api.aiCalls.length, 0);
});

test('the RevenueCat webhook rejects a wrong secret', async (t) => {
  process.env.REVENUECAT_WEBHOOK_SECRET = 'a'.repeat(32);
  const api = await boot(account(UID));
  t.after(async () => { await api.close(); delete process.env.REVENUECAT_WEBHOOK_SECRET; });

  const res = await api.call('POST', '/revenuecat-webhook', {
    token: 'b'.repeat(32),
    body: { event: { app_user_id: UID } },
  });
  assert.equal(res.status, 401);
});

test('the RevenueCat webhook acknowledges an event for a deleted account instead of failing', async (t) => {
  process.env.REVENUECAT_WEBHOOK_SECRET = 'a'.repeat(32);
  const api = await boot(account(UID));
  t.after(async () => { await api.close(); delete process.env.REVENUECAT_WEBHOOK_SECRET; });

  const res = await api.call('POST', '/revenuecat-webhook', {
    token: 'a'.repeat(32),
    body: { event: { id: 'evt_gone', type: 'RENEWAL', app_user_id: 'gone_user' } },
  });
  assert.equal(res.status, 200, 'RevenueCat stops retrying');
  assert.equal(res.body.skipped, 'no such user');
});

test('a referrer is paid when the referee first uses the product, not at sign-up', async (t) => {
  const REFERRER = 'referrer_b';
  const api = await boot({
    ...account(UID, { createdAt: new Date() }),
    ...account(REFERRER),
    'referralCodes/ABCD1234': { uid: REFERRER },
  });
  t.after(api.close);

  const claim = await api.call('POST', '/referral/claim', { body: { code: 'abcd1234' } });
  assert.equal(claim.status, 200);
  assert.equal(claim.body.rewardQuestions, 5);
  assert.equal(api.fake.read(`users/${UID}`).questions, 10, 'referee rewarded now: 5 + 5');
  assert.equal(api.fake.read(`users/${REFERRER}`).questions, 5, 'referrer not yet');

  const again = await api.call('POST', '/referral/claim', { body: { code: 'ABCD1234' } });
  assert.equal(again.status, 409);
  assert.equal(api.fake.read(`users/${UID}`).questions, 10, 'retry cannot grant the referee twice');

  await api.call('POST', '/ask', { body: { prompt: 'hello', metered: true, requestId: REQUEST_1 } });
  assert.equal(api.fake.read(`users/${REFERRER}`).questions, 10, 'referrer paid after first reading');
  assert.equal(api.fake.read(`users/${REFERRER}`).referralBonusesPaid, 1, 'the inviter app can tell a friend joined');

  await api.call('POST', '/ask', { body: { prompt: 'again', metered: true, requestId: REQUEST_2 } });
  assert.equal(api.fake.read(`users/${REFERRER}`).questions, 10, 'paid once');
});

test('an accepted referral retries an interrupted referee grant exactly once', async (t) => {
  const referrer = 'referrer_recovery';
  const api = await boot({
    ...account(UID, { createdAt: new Date(), referralPayoutPending: referrer }),
    ...account(referrer),
    'referralCodes/ABCD1234': { uid: referrer },
    [`referrals/${UID}`]: { code: 'ABCD1234', refereeUid: UID, referrerUid: referrer, referrerPaid: false },
    [`users/${referrer}/progress/referrals`]: { accepted: 1 },
  });
  t.after(api.close);
  for (let i = 0; i < 2; i += 1) {
    const res = await api.call('POST', '/referral/claim', { body: { code: 'ABCD1234' } });
    assert.equal(res.status, 409);
    assert.equal(api.fake.read(`users/${UID}`).questions, 10);
    assert.equal(api.fake.read(`users/${referrer}/progress/referrals`).accepted, 1);
  }
  assert.ok(api.fake.exists(`users/${UID}/ledger/referral_referee_${UID}`));
});

test('an interrupted referrer finalization recovers without a duplicate bonus', async (t) => {
  const referrer = 'referrer_after_grant';
  const api = await boot({
    ...account(UID, { referralPayoutPending: referrer }),
    ...account(referrer, { questions: 10, credits: 10 }),
    [`referrals/${UID}`]: { refereeUid: UID, referrerUid: referrer, referrerPaid: false },
    [`users/${referrer}/ledger/referral_referrer_${UID}`]: { type: 'grant', amount: 5 },
  });
  t.after(api.close);
  await api.call('POST', '/ask', { body: { prompt: 'hello', metered: true, requestId: REQUEST_1 } });
  assert.equal(api.fake.read(`users/${referrer}`).questions, 10);
  assert.equal(api.fake.read(`users/${referrer}`).referralBonusesPaid, 1);
  assert.equal(api.fake.read(`users/${UID}`).referralPayoutPending, null);
  assert.equal(api.fake.read(`referrals/${UID}`).referrerPaid, true);
  await api.call('POST', '/ask', { body: { prompt: 'again', metered: true, requestId: REQUEST_2 } });
  assert.equal(api.fake.read(`users/${referrer}`).questions, 10);
  assert.equal(api.fake.read(`users/${referrer}`).referralBonusesPaid, 1);
});

test('a failed referrer grant stays pending and retries on a free answer replay', async (t) => {
  const referrer = 'referrer_before_grant';
  const api = await boot({
    ...account(UID, { referralPayoutPending: referrer }),
    ...account(referrer),
    [`referrals/${UID}`]: { refereeUid: UID, referrerUid: referrer, referrerPaid: false },
  });
  t.after(api.close);
  const service = require('./services/questionService');
  const actual = service.grantQuestions;
  let fail = true;
  service.grantQuestions = async (...args) => {
    if (fail && args[2] === 'REFERRAL_REFERRER_BONUS') { fail = false; throw new Error('fixture grant outage'); }
    return actual(...args);
  };
  t.after(() => { service.grantQuestions = actual; });
  assert.equal((await api.call('POST', '/ask', { body: { prompt: 'hello', metered: true, requestId: REQUEST_1 } })).status, 200);
  assert.equal(api.fake.read(`users/${UID}`).referralPayoutPending, referrer);
  assert.equal(api.fake.read(`users/${referrer}`).questions, 5);
  assert.equal(api.fake.read(`referrals/${UID}`).referrerPaid, false);
  assert.equal((await api.call('POST', '/ask', { body: { prompt: 'hello', metered: true, requestId: REQUEST_1 } })).status, 200);
  assert.equal(api.fake.read(`users/${UID}`).referralPayoutPending, null);
  assert.equal(api.fake.read(`users/${referrer}`).questions, 10);
  assert.equal(api.fake.read(`users/${referrer}`).referralBonusesPaid, 1);
  assert.equal(api.aiCalls.length, 1, 'the payout retry must not generate a second answer');
});

test('an invite cannot be claimed by an account older than 30 days', async (t) => {
  const REFERRER = 'referrer_b';
  const api = await boot({
    ...account(UID, { createdAt: new Date(Date.now() - 60 * 86_400_000) }),
    ...account(REFERRER),
    'referralCodes/ABCD1234': { uid: REFERRER },
  });
  t.after(api.close);
  const claim = await api.call('POST', '/referral/claim', { body: { code: 'ABCD1234' } });
  assert.equal(claim.status, 409);
  assert.equal(claim.body.code, 'not_new_account');
  assert.equal(api.fake.read(`users/${UID}`).questions, 5, 'no reward');
  assert.equal(api.fake.read(`referrals/${UID}`), undefined, 'nothing recorded, nothing owed');
});

test('an app-initiated free reading does not pay the inviter; the first real question does, with a push', async (t) => {
  const REFERRER = 'referrer_b';
  const sent = [];
  const messaging = require('firebase-admin/messaging');
  const original = messaging.getMessaging;
  messaging.getMessaging = () => ({ send: async (m) => { sent.push(m); return 'id'; } });
  t.after(() => { messaging.getMessaging = original; });
  const api = await boot({
    ...account(UID, { createdAt: new Date() }),
    ...account(REFERRER, { fcmToken: 'token-b' }),
    'referralCodes/ABCD1234': { uid: REFERRER },
  });
  t.after(api.close);
  assert.equal((await api.call('POST', '/referral/claim', { body: { code: 'ABCD1234' } })).status, 200);

  await api.call('POST', '/ask', { body: { prompt: 'Word this transit', category: 'transit_notification' } });
  assert.equal(api.fake.read(`users/${REFERRER}`).questions, 5, 'a free system reading pays nobody');
  assert.equal(sent.length, 0);

  const earliestExpiry = Math.floor(Date.now() / 1000) + 24 * 3600;
  await api.call('POST', '/ask', { body: { prompt: 'hello', metered: true, requestId: REQUEST_1 } });
  assert.equal(api.fake.read(`users/${REFERRER}`).questions, 10);
  assert.equal(sent.length, 1);
  assert.equal(sent[0].token, 'token-b');
  assert.equal(sent[0].data.title, 'A friend joined with your invite');
  assert.equal(sent[0].data.deep_link, 'orbitara://ask');
  assert.equal(sent[0].notification, undefined);
  assert.deepEqual(sent[0].apns.payload.aps.alert, { title: sent[0].data.title, body: sent[0].data.body });
  assert.equal(sent[0].apns.payload.aps.sound, 'default');
  assert.equal(sent[0].apns.headers['apns-push-type'], 'alert');
  const expiry = Number(sent[0].apns.headers['apns-expiration']);
  assert.ok(expiry >= earliestExpiry && expiry <= Math.floor(Date.now() / 1000) + 24 * 3600);
});

test('partner PUT restores an offline entry only for the signed-in account while empty', async (t) => {
  const app = await boot();
  t.after(app.close);
  const otherToken = 'uid:user_b';
  const first = { name: 'Sam', day: 4, month: 5, year: 1990 };
  const queued = { name: 'Ravi', day: 8, month: 3, year: 1993 };

  assert.equal((await app.call('GET', '/partner')).body.partner, null);
  assert.equal((await app.call('POST', '/partner', { body: first })).status, 200);
  const retained = await app.call('PUT', '/partner', { body: queued });
  assert.equal(retained.status, 200);
  assert.equal(retained.body.partner.name, 'Sam');
  assert.equal(retained.body.changesLeft, 2);

  const restored = await app.call('PUT', '/partner', { token: otherToken, body: queued });
  assert.equal(restored.status, 200);
  assert.equal(restored.body.partner.name, 'Ravi');
  assert.equal(restored.body.changesLeft, 2);
  assert.equal((await app.call('GET', '/partner')).body.partner.name, 'Sam');
  assert.equal((await app.call('PUT', '/partner', { token: null, body: queued })).status, 401);
});

test('account deletion erases the profile, subcollections, referral, owned codes and notification records', async (t) => {
  const api = await boot({
    ...account(UID),
    [`users/${UID}/progress/streak`]: { activeDays: 3 },
    [`referrals/${UID}`]: { referrerUid: 'x' },
    'referralCodes/MINE1234': { uid: UID },
    // Notification records that carry the reader's name and questions.
    [`notification_deliveries/camp1__${UID}`]: { uid: UID, campaignId: 'camp1' },
    [`notification_copy/${UID}_${utcDateId()}`]: { items: [{ title: 'Priya, one for today' }] },
    [`notification_copy/${UID}_2025-01-01`]: { uid: UID, items: [] },
  });
  t.after(api.close);

  const res = await api.call('DELETE', '/account-data');
  assert.equal(res.status, 200);
  assert.deepEqual(res.body, { success: true, authDeleted: true });
  assert.deepEqual(api.fake.paths().filter((p) => p.includes(UID) || p.includes('MINE1234')), []);
  assert.deepEqual(api.deletedUsers, [UID]);
});

test('an incomplete paid palm result is rejected and the question is refunded', async (t) => {
  process.env.OPENROUTER_API_KEY = 'test_key';
  const fetchStub = installFetch({
    'https://openrouter.ai/': async () => jsonResponse(200, {
      choices: [{ message: { content: '{"isValidPalm":true,"lifeLine":"A curve."}' } }],
    }),
  });
  const api = await boot(account(UID));
  t.after(async () => { await api.close(); fetchStub.restore(); delete process.env.OPENROUTER_API_KEY; });
  const res = await api.call('POST', '/palmistry', { body: { base64Image: PALM, requestId: REQUEST_2 } });
  assert.equal(res.status, 503);
  assert.equal(api.fake.read(`users/${UID}`).questions, 5);
});

test('Pro Ask replays the same answer and follow-ups without another quota unit or model call', async (t) => {
  const api = await boot(account(UID, { isPremium: true, premiumPlan: 'monthly' }));
  t.after(api.close);
  const body = { prompt: 'What should I reflect on?', metered: true, requestId: REQUEST_1 };
  const first = await api.call('POST', '/ask', { body });
  const replay = await api.call('POST', '/ask', { body });
  assert.equal(first.status, 200);
  assert.equal(replay.status, 200);
  assert.equal(replay.body.replayed, true);
  assert.equal(replay.body.responseText, first.body.responseText);
  assert.equal(api.aiCalls.length, 1);
  assert.equal(api.fake.read(`users/${UID}/daily_limits/${utcDateId()}`).aiCount, 1);
});

test('a paid reading reopens after Pro expires without spending a wallet question', async (t) => {
  const api = await boot(account(UID, { isPremium: true, premiumPlan: 'monthly' }));
  t.after(api.close);
  const body = { prompt: 'What should I reflect on?', depth: 'deep', metered: true, requestId: REQUEST_1 };
  const first = await api.call('POST', '/ask', { body });
  assert.equal(first.status, 200);
  await api.fake.module.getFirestore().collection('users').doc(UID)
    .set({ isPremium: false, premiumPlan: null }, { merge: true });

  const reopened = await api.call('POST', '/ask', { body });
  assert.equal(reopened.status, 200);
  assert.equal(reopened.body.replayed, true);
  assert.equal(reopened.body.responseText, first.body.responseText);
  assert.equal(reopened.body.account.isPremium, false);
  assert.equal(reopened.body.account.questions, 5);
  assert.equal(api.aiCalls.length, 1);
});

// ── Replay protection and per-minute bursts (October 2026) ─────────────────

test('replay protection is monitor-only until APPCHECK_REPLAY_REQUIRED is set', async (t) => {
  delete process.env.APPCHECK_REPLAY_REQUIRED;
  const api = await boot({ ...account(UID, { isPremium: true }) });
  t.after(api.close);
  const reused = await api.call('POST', '/ask', { body: { prompt: 'x' }, headers: { 'X-Firebase-AppCheck-Limited': 'used-limited' } });
  assert.equal(reused.status, 200, 'a reused token is only logged while monitoring');
  const none = await api.call('POST', '/ask', { body: { prompt: 'x' } });
  assert.equal(none.status, 200, 'older app versions without the header keep working');
});

test('with replay protection on, a paid route refuses a reused or missing single-use token', async (t) => {
  process.env.APPCHECK_REPLAY_REQUIRED = 'true';
  t.after(() => { delete process.env.APPCHECK_REPLAY_REQUIRED; });
  const api = await boot({ ...account(UID, { isPremium: true }) });
  t.after(api.close);
  const fresh = await api.call('POST', '/ask', { body: { prompt: 'x' }, headers: { 'X-Firebase-AppCheck-Limited': 'fresh-limited' } });
  assert.equal(fresh.status, 200);
  const reused = await api.call('POST', '/ask', { body: { prompt: 'x' }, headers: { 'X-Firebase-AppCheck-Limited': 'used-limited' } });
  assert.equal(reused.status, 401);
  const none = await api.call('POST', '/ask', { body: { prompt: 'x' } });
  assert.equal(none.status, 401);
  assert.equal(api.aiCalls.length, 1, 'refused requests never reach the model');
});

test('one account cannot burst past 8 questions a minute, whichever instance serves it', async (t) => {
  const api = await boot({ ...account(UID, { isPremium: true }) });
  t.after(api.close);
  for (let i = 0; i < 8; i += 1) {
    assert.equal((await api.call('POST', '/ask', { body: { prompt: `q${i}` } })).status, 200);
  }
  const ninth = await api.call('POST', '/ask', { body: { prompt: 'q8' } });
  assert.equal(ninth.status, 429);
  assert.ok(Number(ninth.headers['retry-after']) >= 1, 'tells the app when to try again');
  assert.equal(api.aiCalls.length, 8);
  assert.equal(api.fake.read(`rate_limits/${UID}`).ask.count, 8, 'the count lives in Firestore, shared by every instance');
});

// ── Forgot password ─────────────────────────────────────────────────────────

test('a password reset goes out from our own domain, and unknown addresses look the same', async (t) => {
  process.env.RESEND_API_KEY = 'test-key';
  const http2 = installFetch({ 'https://api.resend.com/emails': async () => jsonResponse(200, { id: 'm' }) });
  const api = await boot();
  t.after(() => { http2.restore(); delete process.env.RESEND_API_KEY; return api.close(); });
  const ask = (email, extra = {}) => api.call('POST', '/password-reset', { token: null, body: { email }, ...extra });

  const known = await ask(' Reader@example.test ');
  const unknown = await ask('nobody@example.test');
  assert.deepEqual([known.status, known.body], [unknown.status, unknown.body]);
  assert.equal(known.status, 200);
  assert.equal(http2.calls.length, 1);
  const mail = JSON.parse(http2.calls[0].init.body);
  assert.match(mail.from, /@myorbitara\.app>$/);
  assert.deepEqual(mail.to, ['reader@example.test']);
  assert.ok(mail.html.includes('https://myorbitara.app/account/action?mode=resetPassword&oobCode=one-time'));
  assert.doesNotMatch(mail.html + mail.text, /firebaseapp|astrocat|cloudfunctions/);

  assert.equal((await ask('not an email')).status, 400);
  assert.equal((await ask('reader@example.test', { appCheck: null })).status, 401);
  await ask('reader@example.test');
  await ask('reader@example.test');
  assert.equal((await ask('reader@example.test')).status, 429);
  assert.equal(http2.calls.length, 3);
});

test('a reset that could not be sent is said, so the app can try another way', async (t) => {
  process.env.RESEND_API_KEY = 'test-key';
  const http2 = installFetch({ 'https://api.resend.com/emails': async () => jsonResponse(500, {}) });
  const api = await boot();
  t.after(() => { http2.restore(); delete process.env.RESEND_API_KEY; return api.close(); });
  assert.equal((await api.call('POST', '/password-reset', { token: null, body: { email: 'reader@example.test' } })).status, 503);
});
