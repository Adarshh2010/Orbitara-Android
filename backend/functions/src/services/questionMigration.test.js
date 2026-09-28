const test = require('node:test');
const assert = require('node:assert/strict');
const { installFirestoreFake, freshRequire } = require('./testFirestore');

/**
 * `questions` is the only balance. Accounts written by older versions also carry a
 * `credits` field; it is removed the first time the account is read, and never returned.
 */

function harness(seed) {
  const fake = installFirestoreFake(seed);
  return { fake, questionService: freshRequire('./questionService') };
}

test('an account carrying the old mirrored field keeps its questions and loses the field', async () => {
  const { fake, questionService } = harness({
    'users/u_alias': { questions: 7, credits: 7, isPremium: true },
    'users/u_alias/ledger/initial_grant': { type: 'grant', amount: 5 },
  });

  const state = await questionService.getAccountState('u_alias');
  assert.equal(state.questions, 7);
  assert.equal('credits' in state, false, 'the account state never carries the old field');
  assert.equal('credits' in fake.read('users/u_alias'), false, 'the stored document drops it');
  assert.equal(fake.read('users/u_alias').questions, 7);
});

test('an account from the first release is converted once, 30 to a question', async () => {
  const { fake, questionService } = harness({
    'users/u_old': { credits: 90, isPremium: true },
    'users/u_old/ledger/initial_grant': { type: 'grant', amount: 5 },
  });

  const state = await questionService.getAccountState('u_old');
  assert.equal(state.questions, 3);
  assert.equal(fake.read('users/u_old').questions, 3);
  assert.equal('credits' in fake.read('users/u_old'), false);
});

test('spending and granting touch only the question balance', async () => {
  const { fake, questionService } = harness({
    'users/u_new': { questions: 2, isPremium: true },
    'users/u_new/ledger/initial_grant': { type: 'grant', amount: 5 },
  });

  assert.equal(await questionService.spendQuestions('u_new', 1, 'ASK', 'k1'), true);
  await questionService.grantQuestions('u_new', 4, 'PACK', 'k2');
  const doc = fake.read('users/u_new');
  assert.equal(doc.questions, 5);
  assert.equal('credits' in doc, false);
});
