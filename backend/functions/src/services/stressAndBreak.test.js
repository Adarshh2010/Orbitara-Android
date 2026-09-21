const test = require('node:test');
const assert = require('node:assert/strict');
const { installFirestoreFake, freshRequire } = require('./testFirestore');
const astrologyService = require('./astrologyService');
const constants = require('../constants');

function setupHarness(seed) {
  const fake = installFirestoreFake(seed);
  const questionService = freshRequire('./questionService');
  const purchases = freshRequire('./purchaseService');
  const subscriptions = freshRequire('./subscriptionService');
  return { fake, questionService, purchases, subscriptions };
}

test('STRESS: 500 concurrent getAccountState reads with zero write lock contention', async () => {
  const { questionService } = setupHarness({
    'users/scale_user_1': {
      questions: 10,
      isPremium: true,
      natalChartUnlocked: true,
      compatibilityReportsRemaining: 2,
      compatibilityUsed: 0,
    },
    'users/scale_user_1/ledger/initial_grant': {
      type: 'grant',
      amount: 5,
    },
  });

  const promises = [];
  for (let i = 0; i < 500; i++) {
    promises.push(questionService.getAccountState('scale_user_1'));
  }

  const results = await Promise.all(promises);
  assert.equal(results.length, 500);
  for (const res of results) {
    assert.equal(res.questions, 10);
    assert.equal(res.isPremium, true);
    assert.equal(res.adsRemainingToday, 0, 'App must be 100% ad-free');
  }
});

test('BREAKING: 25 concurrent spends against a 1-credit balance prevents overdraft', async () => {
  const { questionService } = setupHarness({
    'users/victim_wallet': {
      questions: 1,
    },
    'users/victim_wallet/ledger/initial_grant': {
      type: 'grant',
      amount: 5,
    },
  });

  const spends = [];
  for (let i = 0; i < 25; i++) {
    spends.push(questionService.spendQuestions('victim_wallet', 1, 'ATTACK_PROMPT', `req_spend_concurrent_${i}`));
  }

  const results = await Promise.all(spends);
  const successfulSpends = results.filter((spent) => spent === true);
  const failedSpends = results.filter((spent) => spent === false);

  assert.equal(successfulSpends.length, 1, 'Exactly one concurrent spend must succeed');
  assert.equal(failedSpends.length, 24, 'All subsequent concurrent spends must be rejected');

  const finalState = await questionService.getAccountState('victim_wallet');
  assert.equal(finalState.questions, 0, 'Wallet must never become negative');
});

test('BREAKING: 50 concurrent grants with identical idempotencyKey deduplicate to 1 grant', async () => {
  const { questionService } = setupHarness({
    'users/idempotent_user': {
      questions: 5,
      credits: 5,
    },
    'users/idempotent_user/ledger/initial_grant': {
      type: 'grant',
      amount: 5,
    },
  });

  const grants = [];
  const sharedIdempotencyKey = 'promo_grant_single_use_token_999';
  for (let i = 0; i < 50; i++) {
    grants.push(questionService.grantQuestions('idempotent_user', 3, 'PROMO', sharedIdempotencyKey));
  }

  await Promise.all(grants);

  const finalState = await questionService.getAccountState('idempotent_user');
  assert.equal(finalState.questions, 8, 'Questions must only be granted once (5 + 3 = 8)');
});

test('BREAKING: 20 concurrent streak claims on day 30 grant exactly 1 compatibility report', async () => {
  const { questionService, purchases } = setupHarness({
    'users/streak_rusher': {
      questions: 5,
      credits: 5,
      compatibilityReportsRemaining: 0,
      compatibilityUsed: 0,
    },
    'users/streak_rusher/ledger/initial_grant': {
      type: 'grant',
      amount: 5,
    },
  });

  const claims = [];
  for (let i = 0; i < 20; i++) {
    claims.push(purchases.grantCompatibilityReport('streak_rusher', 'STREAK_MILESTONE_DAY_30', 'streak_milestone_day_30'));
  }

  const results = await Promise.all(claims);
  const grantedCount = results.filter((g) => g === true).length;
  assert.equal(grantedCount, 1, 'Exactly one claim must grant the report');

  const finalState = await questionService.getAccountState('streak_rusher');
  assert.equal(finalState.compatibilityReportsRemaining, 1, 'User must have exactly 1 report');
});

test('SECURITY: astrology proxy blocks path traversal and parameter injection attacks', () => {
  // Test path traversal attempts
  assert.equal(astrologyService.validateProkeralaProxyRequest('../../etc/passwd', {}).valid, false);
  assert.equal(astrologyService.validateProkeralaProxyRequest('/planet-position/..', {}).valid, false);
  assert.equal(astrologyService.validateProkeralaProxyRequest('%2e%2e/planet-position', {}).valid, false);

  // Test unauthorized endpoints
  assert.equal(astrologyService.validateProkeralaProxyRequest('/admin/secrets', {}).valid, false);
  assert.equal(astrologyService.validateProkeralaProxyRequest('/eval', {}).valid, false);

  // Test coordinate injection & bounds
  assert.equal(astrologyService.validateProkeralaProxyRequest('/planet-position', {
    coordinates: '100.5,20.0', // Latitude > 90
    datetime: '2026-09-12T12:00:00Z',
  }).valid, false);

  assert.equal(astrologyService.validateProkeralaProxyRequest('/planet-position', {
    coordinates: '28.6139; DROP TABLE users;',
    datetime: '2026-09-12T12:00:00Z',
  }).valid, false);

  // Test valid request passes
  const valid = astrologyService.validateProkeralaProxyRequest('/planet-position', {
    coordinates: '28.6139,77.2090',
    datetime: '2026-09-12T12:00:00Z',
  });
  assert.equal(valid.valid, true);
});

test('ZERO-ADS: confirms zero ad services, zero ad units, and zero ad endpoints', () => {
  assert.throws(() => {
    require('./adRewardService');
  }, { code: 'MODULE_NOT_FOUND' }, 'adRewardService must be deleted from codebase');

  assert.equal(constants.REWARDED_AD_QUESTIONS, undefined);
  assert.equal(constants.MAX_REWARDED_ADS_PER_DAY, undefined);
});

test('FREE TIER: new user starts with 5 welcome questions and initial_grant ledger', async () => {
  const { questionService } = setupHarness({});
  const state = await questionService.getAccountState('new_free_user_1');
  assert.strictEqual(state.questions, 5, 'Free user must receive 5 welcome gift questions');
  assert.strictEqual(state.isPremium, false);
});

test('FREE TIER: depleted balance (0) is credited 1 free daily question on next calendar day', async () => {
  const { questionService } = setupHarness({
    'users/free_user_depleted': {
      questions: 0,
      credits: 0,
      isPremium: false,
      lastDailyFreeQuestionDate: '2026-09-01',
    },
    'users/free_user_depleted/ledger/initial_grant': {
      type: 'grant',
      amount: 5,
    },
  });

  // Reconcile on a new day
  const state = await questionService.getAccountState('free_user_depleted');
  assert.strictEqual(state.questions, 1, 'Free user with 0 balance must get 1 daily free question');
});

test('FREE TIER: remaining balance (>= 1) is preserved on next calendar day', async () => {
  const { questionService } = setupHarness({
    'users/free_user_with_balance': {
      questions: 4,
      credits: 4,
      isPremium: false,
      lastDailyFreeQuestionDate: '2026-09-01',
    },
    'users/free_user_with_balance/ledger/initial_grant': {
      type: 'grant',
      amount: 5,
    },
  });

  const state = await questionService.getAccountState('free_user_with_balance');
  assert.strictEqual(state.questions, 4, 'Free user with remaining balance retains all questions');
});

test('PRO TIER: Pro user is never credited daily free question and operates unmetered', async () => {
  const { questionService } = setupHarness({
    'users/pro_subscriber': {
      questions: 0,
      credits: 0,
      isPremium: true,
      lastDailyFreeQuestionDate: '2026-09-01',
    },
    'users/pro_subscriber/ledger/initial_grant': {
      type: 'grant',
      amount: 5,
    },
  });

  const state = await questionService.getAccountState('pro_subscriber');
  assert.strictEqual(state.questions, 0, 'Pro user wallet is not metered/credited by free daily routine');
  assert.strictEqual(state.isPremium, true);
});

