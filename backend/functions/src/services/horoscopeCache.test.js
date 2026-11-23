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
      risingLead: 'finding the right words for someone close.',
    },
  });
  const db = fake.module.getFirestore();
  const { getSharedHoroscope } = require('../../dailyHoroscope');

  const first = await getSharedHoroscope('pisces', dateId, { db });
  assert.equal(first.text, 'A steady day for close friends and honest talk.');
  assert.equal(first.sunLead, 'finding the right words for someone close.');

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

test('a failed or expired claim does not reopen generation', async () => {
  const { getSharedHoroscope } = require('../../dailyHoroscope');
  const dateId = '2026-10-17';
  const fake = createFirestoreFake({
    [`dailyHoroscopes/${dateId}_libra`]: { sign: 'libra', dateId, status: 'failed', attempts: 1 },
    [`dailyHoroscopes/${dateId}_pisces`]: {
      sign: 'pisces', dateId, status: 'generating', attempts: 1, leaseAtMs: Date.now() - 60_000,
    },
  });
  const deps = {
    db: fake.module.getFirestore(),
    generateOracleResponse: async () => assert.fail('an existing claim must not send a new request'),
  };
  for (const sign of ['libra', 'pisces']) {
    assert.equal(await getSharedHoroscope(sign, dateId, deps), null);
  }
});
