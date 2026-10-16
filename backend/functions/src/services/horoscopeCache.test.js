const test = require('node:test');
const assert = require('node:assert/strict');
const { createFirestoreFake } = require('./testFirestore');

/**
 * Today's reading is one of twelve shared documents. A ready reading is served from a plain
 * read and then from instance memory: no transaction per request.
 */
test('a ready reading is read once, then served from memory, with no transaction', async () => {
  const dateId = '2026-10-15';
  const fake = createFirestoreFake({
    [`dailyHoroscopes/${dateId}_pisces`]: {
      sign: 'pisces', dateId, status: 'ready',
      headline: 'Say the kind thing first', text: 'A steady day for close friends and honest talk.',
    },
  });
  const db = fake.module.getFirestore();
  const { getSharedHoroscope } = require('../../dailyHoroscope');

  const first = await getSharedHoroscope('pisces', dateId, { db });
  assert.equal(first.text, 'A steady day for close friends and honest talk.');

  // Changed underneath: the second request is still served from memory.
  await db.collection('dailyHoroscopes').doc(`${dateId}_pisces`).set({ text: 'changed' }, { merge: true });
  const second = await getSharedHoroscope('pisces', dateId, { db });
  assert.equal(second.text, first.text);
  assert.equal(fake.stats.transactions, 0, 'the common path never opens a transaction');
});

test('a reading that is not ready still goes through the generation claim', async () => {
  const dateId = '2026-10-15';
  const fake = createFirestoreFake({
    [`dailyHoroscopes/${dateId}_aries`]: { sign: 'aries', dateId, status: 'generating', leaseAtMs: Date.now() },
  });
  const db = fake.module.getFirestore();
  const { getSharedHoroscope } = require('../../dailyHoroscope');
  const result = await getSharedHoroscope('aries', dateId, { db }, { wait: false });
  assert.equal(result, null, 'busy elsewhere, and this caller does not wait');
  assert.equal(fake.stats.transactions, 1);
});

test('a sign that spent its attempts in an outage gets them back after two quiet hours', async () => {
  const dateId = '2026-10-17';
  const now = Date.now();
  const fake = createFirestoreFake({
    [`dailyHoroscopes/${dateId}_libra`]: { sign: 'libra', dateId, status: 'failed', attempts: 4, failedAtMs: now - 3 * 3600_000 },
    [`dailyHoroscopes/${dateId}_pisces`]: { sign: 'pisces', dateId, status: 'failed', attempts: 4, failedAtMs: now - 30 * 60_000 },
  });
  const db = fake.module.getFirestore();
  const { getSharedHoroscope } = require('../../dailyHoroscope');
  let calls = 0;
  const deps = {
    db,
    fetchProkeralaJson: async () => { throw new Error('offline'); },
    generateOracleResponse: async () => {
      calls += 1;
      return JSON.stringify({ headline: 'Call one friend this evening', text: 'A warm day for an honest talk with someone close.', embrace: [], release: [] });
    },
  };
  const libra = await getSharedHoroscope('libra', dateId, deps, { wait: false });
  assert.equal(libra.text, 'A warm day for an honest talk with someone close.', 'three quiet hours: tried again');
  const pisces = await getSharedHoroscope('pisces', dateId, deps, { wait: false });
  assert.equal(pisces, null, 'thirty minutes after the fourth failure: still resting');
  assert.equal(calls, 1);
});
