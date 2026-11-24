'use strict';

/**
 * End-to-end cost guarantees for the shared daily horoscope.
 *
 * These drive getSharedHoroscope — claim, transit snapshot, generation, persistence — against
 * an in-memory Firestore and count every model call. The business rule under test:
 * one generation per sign per day, whoever asks and however often.
 */
const test = require('node:test');
const assert = require('node:assert/strict');
const { getSharedHoroscope, warmSharedHoroscopes, noteDemand, ZODIAC_SIGNS, dailyLuckyNumber, dailyLuckyColour, freshPick } = require('../../dailyHoroscope');

function fakeDb() {
  const store = new Map();
  const ref = (path) => ({
    path,
    async get() {
      const d = store.get(path);
      return { exists: d !== undefined, data: () => (d === undefined ? undefined : { ...d }) };
    },
    async set(data, options) {
      store.set(path, options && options.merge ? { ...(store.get(path) || {}), ...data } : { ...data });
    },
  });
  return {
    store,
    collection: (name) => ({
      doc: (id) => ref(`${name}/${id}`),
      async get() {
        const docs = [...store.entries()].filter(([k]) => k.startsWith(`${name}/`)).map(([, v]) => ({ data: () => ({ ...v }) }));
        return { docs };
      },
    }),
    async runTransaction(fn) {
      const writes = [];
      const tx = { get: (r) => r.get(), set: (r, d, o) => writes.push([r, d, o]) };
      const result = await fn(tx);
      for (const [r, d, o] of writes) await r.set(d, o);
      return result;
    },
  };
}

const PLANETS = {
  data: {
    planet_position: [
      { name: 'Moon', longitude: 212, rasi: { name: 'Vrischika' } },
      { name: 'Jupiter', longitude: 95, rasi: { name: 'Karka' } },
      { name: 'Saturn', longitude: 335, rasi: { name: 'Meena' }, is_retrograde: true },
    ],
  },
};

const GOOD = JSON.stringify({
  headline: 'A message worth sending',
  text: 'The Moon sits in your 9th house today. Plans feel bigger than your calendar. A work email may need a clearer answer than you want to give. Someone close could use a call back this evening. Careful with late decisions tonight.',
  sunLead: 'having more plans than time to make them.',
  embrace: ['Ask for advice'],
  release: ['Scrolling in bed'],
  why: 'Moon in your 9th house: learning and advice.',
  todo: 'Text one person you learn from.',
  mood: 'curious',
  luckyColor: 'teal',
  luckyNumber: 9,
  bestTime: '4–6 PM',
  focus: 'learning and plans',
});

function deps({ openRouter, gemini } = {}) {
  const calls = { openRouter: 0, gemini: 0, prokerala: 0 };
  return {
    calls,
    db: fakeDb(),
    fetchProkeralaJson: async (path) => {
      calls.prokerala += 1;
      return path === '/planet-position' ? PLANETS : null;
    },
    generateOracleResponse: async () => {
      calls.openRouter += 1;
      return openRouter ? openRouter() : GOOD;
    },
    generateWithGemini: async () => {
      calls.gemini += 1;
      return gemini ? gemini() : GOOD;
    },
  };
}

const DATE = '2026-09-23';

test('one generation per sign: a thousand Pisces readers cost one model call', async () => {
  const d = deps();
  const first = await getSharedHoroscope('pisces', DATE, d);
  for (let i = 0; i < 25; i += 1) {
    const again = await getSharedHoroscope('pisces', DATE, d);
    assert.equal(again.text, first.text);
    assert.equal(again.luckyNumber, first.luckyNumber);
    assert.equal(again.luckyColor, first.luckyColor);
    assert.equal(again.bestTime, first.bestTime);
    assert.deepEqual(again.scores, first.scores);
  }
  assert.equal(d.calls.openRouter, 1);
  assert.equal(d.calls.gemini, 0);
});

test('the whole zodiac costs exactly 12 generations a day, however often it is read', async () => {
  const d = deps();
  for (let round = 0; round < 3; round += 1) {
    for (const sign of ZODIAC_SIGNS) await getSharedHoroscope(sign, DATE, d);
  }
  assert.equal(d.calls.openRouter, 12);
  // The sky is the only provider call: fetched once, shared by all twelve signs.
  assert.equal(d.calls.prokerala, 1);
});

test('every field a reader sees is stored once and served identically', async () => {
  const d = deps();
  const r = await getSharedHoroscope('leo', DATE, d);
  assert.equal(r.headline, 'A message worth sending');
  assert.equal(r.bestTime, '', 'best time is not shown until it can be computed');
  const stored = (await d.db.collection('dailyHoroscopes').doc(`${DATE}_leo`).get()).data();
  assert.equal(r.luckyNumber, dailyLuckyNumber('leo', DATE, stored.moonHouse));
  assert.equal(r.sunLead, stored.sunLead);
  assert.equal(r.sunLead, 'having more plans than time to make them.');
  assert.deepEqual(r.embrace, ['Ask for advice']);
  assert.ok(r.scores && typeof r.scores.relationship === 'number', 'percentages come from the shared sky');
});

test('invalid output or provider failure never sends a second request for the date', async () => {
  for (const openRouter of [() => '{"text": "cut off mid', () => { throw new Error('429 rate limited'); }]) {
    const d = deps({ openRouter });
    for (let i = 0; i < 3; i += 1) {
      assert.equal(await getSharedHoroscope('aries', DATE, d), null);
    }
    assert.equal(d.calls.openRouter, 1);
    assert.equal(d.calls.gemini, 0);
    assert.equal(await getSharedHoroscope('aries', '2026-09-24', d), null);
    assert.equal(d.calls.openRouter, 2, 'the next date has its own generation');
  }
});

test('the day\'s number and colour follow the Vedic day lord, never a hash or a constant', () => {
  // 2026-09-27 is a Sunday: Sun, 1, orange. Through to Saturday: Saturn, 8, navy.
  const expected = [1, 2, 9, 5, 3, 6, 8];
  ['2026-09-27', '2026-09-28', '2026-09-29', '2026-09-30', '2026-10-01', '2026-10-02', '2026-10-03']
    .forEach((date, i) => {
      for (const sign of ZODIAC_SIGNS) assert.equal(dailyLuckyNumber(sign, date), expected[i], date);
    });
});

test('a mood, colour or time repeated from the last three days is replaced', () => {
  assert.equal(freshPick('Teal', ['Red'], ['Red', 'Teal'], 0), 'Teal');
  assert.equal(freshPick('Teal', ['teal', 'Red'], ['Red', 'Teal', 'Gold'], 0), 'Gold');
  assert.equal(freshPick('', [], ['Red', 'Teal'], 1), 'Teal');
});

test('two Tuesdays differ: the Moon\'s house moves the number and the shade of the day lord\'s colour', () => {
  // 2026-09-29 and 2026-10-06 are both Tuesdays (Mars: 9, a red).
  assert.equal(dailyLuckyNumber('leo', '2026-09-29', 3), 3);
  assert.equal(dailyLuckyNumber('leo', '2026-10-06', 7), 7);
  assert.equal(dailyLuckyNumber('leo', '2026-10-06', 9), 9, 'a multiple of nine folds to 9, never 0');
  assert.equal(dailyLuckyColour('2026-09-29', 1), 'Red');
  assert.equal(dailyLuckyColour('2026-10-06', 2), 'Crimson');
  assert.equal(dailyLuckyColour('2026-10-06', 8), 'Maroon');
  for (let h = 1; h <= 12; h += 1) {
    assert.ok(['Red', 'Crimson', 'Coral', 'Maroon'].includes(dailyLuckyColour('2026-10-06', h)), 'always a Mars red');
    const n = dailyLuckyNumber('leo', '2026-10-06', h);
    assert.ok(n >= 1 && n <= 9);
  }
});

test('the warm job only writes ahead for signs someone has opened; an unread sign costs nothing', async () => {
  const d = deps();
  const first = await warmSharedHoroscopes(d);
  assert.equal(d.calls.openRouter, 0, 'no readers yet, so no model calls');
  assert.equal(first.unread, 12);
  noteDemand('libra', new Date().toISOString().slice(0, 10), d);
  await new Promise((r) => setImmediate(r));
  const second = await warmSharedHoroscopes(d);
  assert.equal(second.unread, 11);
  assert.equal(d.calls.openRouter, 2, 'Libra only, for today and tomorrow');
});
