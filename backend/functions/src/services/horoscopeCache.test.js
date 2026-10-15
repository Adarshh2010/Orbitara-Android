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
