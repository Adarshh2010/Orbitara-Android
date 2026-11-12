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

test('1000 simultaneous users have independent limits; a flooded user cannot exceed its cap', async () => {
  const fake = createFirestoreFake();
  const db = fake.module.getFirestore();
  const now = 1_800_000_000_000;
  const verdicts = await Promise.all(Array.from({ length: 1000 }, (_, i) => burstGuard.take(`u${i}`, 'ask', now, db)));
  assert.equal(verdicts.filter((v) => v.allowed).length, 1000);
  const flooded = await Promise.all(Array.from({ length: 100 }, () => burstGuard.take('flood', 'ask', now, db)));
  assert.equal(flooded.filter((v) => v.allowed).length, burstGuard.LIMITS.ask.limit);
});

test('an unavailable database refuses paid work before calling next', async () => {
  const { installFirestoreFake, freshRequire } = require('./testFirestore');
  const fake = installFirestoreFake();
  const db = fake.module.getFirestore();
  db.runTransaction = async () => { throw new Error('database unavailable'); };
  const guard = freshRequire('./burstGuard');
  const headers = {};
  const res = { set(k, v) { headers[k] = v; }, status(n) { this.code = n; return this; }, json(body) { this.body = body; return this; } };
  await guard.middleware('ask')({ user: { uid: 'u1' } }, res, () => assert.fail('must not generate or charge'));
  assert.equal(res.code, 503);
  assert.equal(headers['Retry-After'], '5');
});
