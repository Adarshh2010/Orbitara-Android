const test = require('node:test');
const assert = require('node:assert/strict');
const { createFirestoreFake } = require('./testFirestore');
const burstGuard = require('./burstGuard');

test('a window allows the limit, refuses the next call, and reopens after a minute', async () => {
  const fake = createFirestoreFake();
  const db = fake.module.getFirestore();
  const t0 = 1_800_000_000_000;
  const { limit } = burstGuard.LIMITS.palmistry;
  for (let i = 0; i < limit; i += 1) {
    assert.equal((await burstGuard.take('u1', 'palmistry', t0 + i, db)).allowed, true);
  }
  const refused = await burstGuard.take('u1', 'palmistry', t0 + 1000, db);
  assert.equal(refused.allowed, false);
  assert.ok(refused.retryAfterMs > 0 && refused.retryAfterMs <= 60_000);
  assert.equal((await burstGuard.take('u1', 'palmistry', t0 + 60_000, db)).allowed, true, 'a new minute');
});

test('routes and users are counted separately', async () => {
  const fake = createFirestoreFake();
  const db = fake.module.getFirestore();
  const t0 = 1_800_000_000_000;
  for (let i = 0; i < burstGuard.LIMITS.palmistry.limit; i += 1) await burstGuard.take('u1', 'palmistry', t0, db);
  assert.equal((await burstGuard.take('u1', 'palmistry', t0, db)).allowed, false);
  assert.equal((await burstGuard.take('u1', 'ask', t0, db)).allowed, true, 'another route');
  assert.equal((await burstGuard.take('u2', 'palmistry', t0, db)).allowed, true, 'another user');
});

test('the counter document expires on its own', async () => {
  const fake = createFirestoreFake();
  const db = fake.module.getFirestore();
  await burstGuard.take('u1', 'ask', 1_800_000_000_000, db);
  const doc = fake.read('rate_limits/u1');
  assert.ok(doc.expireAt, 'expireAt set for the TTL policy');
  assert.equal(doc.ask.count, 1);
});
