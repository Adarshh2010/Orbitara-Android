'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { sanitizeFacts, buildPrompt, validateItems, acceptable, handleNotificationCopy, isPlausibleDate } = require('./notificationCopyService');

const NOW = Date.parse('2026-10-08T09:00:00Z');

const FACTS = sanitizeFacts({
  date: '2026-10-08',
  name: 'Aarav',
  sign: 'Leo',
  moonSign: 'Scorpio',
  person: 'Mira',
  streak: 12,
  language: 'English',
  country: 'IN',
  beats: [{ beat: 'GLANCE', time: '07:40' }, { beat: 'PERSON', time: '19:05' }, { beat: 'STREAK', time: '21:10' }],
});

test('sanitizeFacts drops unknown beats, bad dates and oversized fields', () => {
  const f = sanitizeFacts({ date: 'tomorrow', beats: [{ beat: 'HACK' }, { beat: 'CARD', time: '25:99' }], name: 'x'.repeat(80) });
  assert.equal(f.date, '');
  assert.deepEqual(f.beats, [{ beat: 'CARD', time: '' }]);
  assert.equal(f.name.length, 24);
});

test('prompt carries the facts and one brief per beat, not the beats list twice', () => {
  const { system, user } = buildPrompt(FACTS);
  assert.match(system, /Use ONLY the facts provided/);
  assert.match(user, /"moonSign":"Scorpio"/);
  assert.match(user, /- PERSON at 19:05/);
  assert.doesNotMatch(user.split('Write these')[0], /"beats"/);
});

test('acceptable rejects generated-sounding and pushy copy', () => {
  assert.equal(acceptable('Your cosmic energy shifts', 'The universe has plans for you today.'), false);
  assert.equal(acceptable("Don't miss today", 'Act now before it is gone.'), false);
  assert.equal(acceptable('Moon in Scorpio', 'Feelings run deep and quiet. Don\'t force the talk!'), false);
  assert.equal(acceptable('Moon in Scorpio \u2728', 'Feelings run deep and quiet.'), false);
  assert.equal(acceptable('You and Mira, tonight', 'Moon in Scorpio. One thing to say, one to leave unsaid.'), true);
});

test('validateItems keeps requested beats once and the name at most once', () => {
  const out = validateItems({
    items: [
      { beat: 'GLANCE', title: 'Aarav, today has a headline', body: 'One line for your morning. The why is inside.' },
      { beat: 'GLANCE', title: 'Duplicate glance', body: 'Should be dropped as a repeat.' },
      { beat: 'PERSON', title: 'Aarav and Mira, tonight', body: 'Moon in Scorpio. Say less than you want to.' },
      { beat: 'STREAK', title: '12 days. Keep it going', body: 'Your streak ends at midnight. Ten seconds is enough.' },
      { beat: 'CARD', title: 'Not requested', body: 'This beat was never asked for.' },
    ],
  }, FACTS);
  assert.deepEqual(out.map((i) => i.beat), ['GLANCE', 'STREAK']);
});

test('handler caches per user and day, and never calls the model on a cache hit', async () => {
  const docs = new Map();
  const db = {
    collection: () => ({
      doc: (id) => ({
        get: async () => ({ exists: docs.has(id), data: () => docs.get(id) }),
        set: async (v) => { docs.set(id, v); },
      }),
    }),
  };
  let calls = 0;
  const generate = async () => {
    calls += 1;
    return JSON.stringify({ items: [{ beat: 'GLANCE', title: 'Today, in one line', body: 'Moon in Scorpio. Here is what it means for a Leo.' }] });
  };
  const body = { date: '2026-10-08', beats: [{ beat: 'GLANCE', time: '07:40' }] };
  const first = await handleNotificationCopy({ uid: 'u1', body, db, generate, nowMs: NOW });
  const second = await handleNotificationCopy({ uid: 'u1', body, db, generate, nowMs: NOW });
  assert.equal(first.status, 200);
  assert.equal(second.body.cached, true);
  assert.equal(calls, 1);
});

test('handler returns 503 when the model output fails every rule', async () => {
  const db = { collection: () => ({ doc: () => ({ get: async () => ({ exists: false }), set: async () => {} }) }) };
  const generate = async () => JSON.stringify({ items: [{ beat: 'GLANCE', title: 'Unlock your cosmic destiny!', body: 'The universe awaits \u2728' }] });
  const res = await handleNotificationCopy({ uid: 'u2', body: { date: '2026-10-08', beats: [{ beat: 'GLANCE' }] }, db, generate, nowMs: NOW });
  assert.equal(res.status, 503);
});

test('only today (±1 day) is accepted, so dates cannot be used to bypass the cache', async () => {
  assert.equal(isPlausibleDate('2026-10-08', NOW), true);
  assert.equal(isPlausibleDate('2026-10-07', NOW), true);
  assert.equal(isPlausibleDate('2026-10-11', NOW), false);
  assert.equal(isPlausibleDate('1999-01-01', NOW), false);
  const db = { collection: () => ({ doc: () => ({ get: async () => ({ exists: false }), set: async () => {} }) }) };
  let calls = 0;
  const res = await handleNotificationCopy({ uid: 'u3', body: { date: '2030-01-01', beats: [{ beat: 'GLANCE' }] }, db, generate: async () => { calls += 1; return '{}'; }, nowMs: NOW });
  assert.equal(res.status, 400);
  assert.equal(calls, 0);
});

test('a cache miss over the daily quota is refused without a model call', async () => {
  const db = { collection: () => ({ doc: () => ({ get: async () => ({ exists: false }), set: async () => {} }) }) };
  let calls = 0;
  const res = await handleNotificationCopy({
    uid: 'u4', body: { date: '2026-10-08', beats: [{ beat: 'GLANCE' }] }, db, nowMs: NOW,
    generate: async () => { calls += 1; return '{}'; },
    takeQuota: async () => false,
  });
  assert.equal(res.status, 429);
  assert.equal(calls, 0);
});
