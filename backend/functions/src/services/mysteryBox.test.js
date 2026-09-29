'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { installFirestoreFake, freshRequire } = require('./testFirestore');
const aiService = require('./aiService');

/**
 * Streak mystery boxes. The model is stubbed at aiService.callOpenRouter and Firestore is
 * testFirestore. Every exploit a client could try is a test here.
 */

const UID = 'box_user';
const USER = `users/${UID}`;
const NOW = Date.parse('2026-11-20T10:00:00Z');

const facts = {
  name: 'Aarav',
  birthTimeKnown: true,
  rising: 'Virgo',
  placements: [
    { body: 'Sun', sign: 'Leo', house: 12, degree: 22.4 },
    { body: 'Moon', sign: 'Scorpio', house: 3 },
    { body: 'Venus', sign: 'Cancer', house: 11 },
    { body: 'Mars', sign: 'Aries', house: 8 },
  ],
  elements: { Fire: 2, Earth: 0, Air: 0, Water: 2 },
  aspects: [{ a: 'Venus', b: 'Mars', aspect: 'square', orb: 1.4 }],
};

const secret = (h) => ({
  heading: h,
  text: 'Your Moon in Scorpio, the part of you that feels, keeps its own counsel: you probably notice the shift in a room before anyone says a word, and you file it away quietly, deciding later whether it matters enough to raise.',
});
const GOOD = JSON.stringify({
  opening: 'Aarav, fifteen days of showing up earned this: three things your chart says about you that you rarely say yourself.',
  secrets: [secret('The quiet noticer'), secret('Warm, then guarded'), secret('How you recharge')],
  closing: 'This week, say one of the things you usually keep to yourself.',
});

function harness({ activeDays = 20, box } = {}) {
  const seed = {
    [USER]: { questions: 3, isPremium: false, lastDailyFreeQuestionDate: '2026-11-20' },
    [`${USER}/ledger/initial_grant`]: { type: 'grant', amount: 3, reason: 'WELCOME' },
    [`${USER}/progress/streak`]: { activeDays, lastActiveDate: '2026-11-20' },
  };
  if (box) seed[`${USER}/mysteryBoxes/${box.id}`] = box.data;
  const fake = installFirestoreFake(seed);
  freshRequire('./questionService');
  freshRequire('./purchaseService');
  freshRequire('./budgetService');
  freshRequire('./streakService');
  freshRequire('./reportWritingService');
  const service = freshRequire('./mysteryBoxService');
  return { fake, service };
}

function stubModel(t, reply = GOOD) {
  const real = aiService.callOpenRouter;
  const calls = [];
  aiService.callOpenRouter = async (...args) => {
    calls.push(args);
    if (reply instanceof Error) throw reply;
    return { text: reply, usage: { prompt_tokens: 900, completion_tokens: 500 } };
  };
  t.after(() => { aiService.callOpenRouter = real; });
  return calls;
}

const open = (service, body, nowMs = NOW) => service.open({ uid: UID, tz: '0', body, nowMs });

test('a box opens once, is stored, and a second open returns it without calling the model', async (t) => {
  const { fake, service } = harness();
  const calls = stubModel(t);

  const first = await open(service, { box: 'personality', currentStreak: 15, facts });
  assert.equal(first.replayed, false);
  assert.equal(first.content.secrets.length, 3);
  assert.equal(first.content.title, 'Your personality, unsealed');
  assert.equal(fake.read(`${USER}/mysteryBoxes/personality`).status, 'open');

  const again = await open(service, { box: 'personality', currentStreak: 15, facts: { name: 'X' } });
  assert.equal(again.replayed, true);
  assert.deepEqual(again.content, first.content);
  assert.equal(calls.length, 1, 'an open box is never re-rolled');
});

test('a forged streak cannot open a box: the server counts the days', async (t) => {
  const { service } = harness({ activeDays: 4 });
  const calls = stubModel(t);
  await assert.rejects(
    open(service, { box: 'personality', currentStreak: 400, facts }),
    (e) => e.status === 403 && e.code === 'box_locked' && e.extra.needed === 15,
  );
  assert.equal(calls.length, 0);
});

test('the relationships box needs 30 days, and a 15-day account cannot reach it', async (t) => {
  const { service } = harness({ activeDays: 16 });
  stubModel(t);
  await assert.rejects(
    open(service, { box: 'relationships', currentStreak: 30, facts }),
    (e) => e.status === 403 && e.extra.needed === 30,
  );
});

test('the device streak must also reach the day', async (t) => {
  const { service } = harness({ activeDays: 40 });
  stubModel(t);
  await assert.rejects(open(service, { box: 'relationships', currentStreak: 12, facts }), (e) => e.status === 403);
});

test('unknown boxes and bad facts are refused, and bad facts do not burn the lock', async (t) => {
  const { fake, service } = harness();
  const calls = stubModel(t);
  await assert.rejects(open(service, { box: '__proto__', currentStreak: 99, facts }), (e) => e.status === 400);
  await assert.rejects(
    open(service, { box: 'personality', currentStreak: 15, facts: { placements: [{ body: 'Chiron', sign: 'Leo' }] } }),
    (e) => e.status === 400 && e.code === 'invalid_facts',
  );
  assert.equal(fake.read(`${USER}/mysteryBoxes/personality`).status, 'sealed');
  assert.equal(calls.length, 0);
});

test('a second request while one is writing is refused, so taps cannot start parallel writes', async (t) => {
  const { service } = harness({
    box: { id: 'personality', data: { status: 'writing', lockUntil: NOW + 60_000, attemptDay: '2026-11-20', attempts: 1 } },
  });
  const calls = stubModel(t);
  await assert.rejects(open(service, { box: 'personality', currentStreak: 15, facts }), (e) => e.status === 409);
  assert.equal(calls.length, 0);
});

test('failed attempts are capped per day, then the box waits for tomorrow', async (t) => {
  const { service } = harness();
  const calls = stubModel(t, new Error('provider down'));
  for (let i = 0; i < 3; i += 1) {
    await assert.rejects(open(service, { box: 'personality', currentStreak: 15, facts }), (e) => e.status === 503);
  }
  await assert.rejects(open(service, { box: 'personality', currentStreak: 15, facts }), (e) => e.status === 429);
  assert.equal(calls.length, 3);
});

test('an incomplete or unsafe reply is not stored as the box', async (t) => {
  const { fake, service } = harness();
  stubModel(t, JSON.stringify({ opening: 'Hi', secrets: [secret('Only one')] }));
  await assert.rejects(open(service, { box: 'personality', currentStreak: 15, facts }), (e) => e.status === 503);
  assert.notEqual(fake.read(`${USER}/mysteryBoxes/personality`).status, 'open');
});

test('status shows each box sealed or ready, and content only once opened', async (t) => {
  const { service } = harness({
    activeDays: 16,
    box: { id: 'personality', data: { status: 'open', content: { title: 'T', opening: 'O', secrets: [], closing: null } } },
  });
  stubModel(t);
  const s = await service.status({ uid: UID, tz: '0', clientStreak: 16 });
  const byId = Object.fromEntries(s.boxes.map((b) => [b.id, b]));
  assert.equal(byId.personality.opened, true);
  assert.ok(byId.personality.content);
  assert.equal(byId.relationships.eligible, false);
  assert.equal(byId.relationships.content, null);
});

test('the relationships prompt keeps to the reader and never predicts a person', () => {
  const { service } = harness();
  const r = require('./reportWritingService');
  const { system } = service.promptFor('relationships', r.validateFacts('natal', facts));
  assert.match(system, /no predictions about a specific person/);
  assert.match(system, /Venus, Mars, the Moon/);
});
