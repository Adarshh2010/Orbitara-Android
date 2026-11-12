const test = require('node:test');
const assert = require('node:assert/strict');
const { createFirestoreFake } = require('./testFirestore');
const { createSharedCache } = require('./sharedCacheService');

test('1000 chart requests across 20 simulated instances make one provider call', async () => {
  const fake = createFirestoreFake();
  const db = fake.module.getFirestore();
  const instances = Array.from({ length: 20 }, () => createSharedCache({ db, sleep: () => new Promise(setImmediate) }));
  let calls = 0;
  const load = async () => { calls++; await new Promise(setImmediate); return { planets: [1, 2] }; };
  const results = await Promise.all(Array.from({ length: 1000 }, (_, i) => instances[i % 20]('chart', 3600_000, load)));
  assert.equal(calls, 1);
  assert.ok(results.every((r) => r.planets.length === 2));
  assert.equal(fake.read('shared_cache/chart').leaseUntilMs, 0);
});

test('provider failure releases lease, cools down retries, then recovers', async () => {
  const fake = createFirestoreFake();
  let clock = 100_000;
  const cache = createSharedCache({ db: fake.module.getFirestore(), now: () => clock, waitMs: 0 });
  await assert.rejects(cache('chart', 1000, () => { throw new Error('provider offline'); }), /offline/);
  assert.equal(fake.read('shared_cache/chart').leaseUntilMs, 0);
  assert.equal(await cache('chart', 1000, () => assert.fail('cooldown')), null);
  clock += 5001;
  assert.equal(await cache('chart', 1000, async () => 'recovered'), 'recovered');
  clock += 1000;
  assert.equal(await cache('chart', 1000, async () => 'refreshed'), 'refreshed', 'memory respects stored expiry');
});

test('expired owner cannot overwrite new work; abandoned leases can be reclaimed', async () => {
  const fake = createFirestoreFake();
  const db = fake.module.getFirestore();
  let clock = 100_000, release;
  const a = createSharedCache({ db, now: () => clock });
  const b = createSharedCache({ db, now: () => clock });
  const old = a('chart', 1000, () => new Promise((r) => { release = r; }));
  while (!release) await new Promise(setImmediate);
  clock += 45_001;
  assert.equal(await b('chart', 1000, async () => 'new'), 'new');
  release('old');
  await old;
  assert.equal(fake.read('shared_cache/chart').payload, 'new');
});

test('a nearly expired database result is not prolonged by memory caching', async () => {
  const fake = createFirestoreFake({ 'shared_cache/chart': { payload: 'cached', fetchedAtMs: 1000 } });
  let clock = 1999;
  const cache = createSharedCache({ db: fake.module.getFirestore(), now: () => clock });
  assert.equal(await cache('chart', 1000, () => assert.fail()), 'cached');
  clock++;
  assert.equal(await cache('chart', 1000, async () => 'new'), 'new');
});

test('refresh replaces the full payload rather than retaining old nested fields', async () => {
  const fake = createFirestoreFake({ 'shared_cache/chart': { payload: { old: true, data: { removed: 1 } }, fetchedAtMs: 1 } });
  const cache = createSharedCache({ db: fake.module.getFirestore() });
  assert.deepEqual(await cache('chart', 1000, async () => ({ data: { new: 2 } })), { data: { new: 2 } });
  assert.deepEqual(fake.read('shared_cache/chart').payload, { data: { new: 2 } });
});
