const test = require('node:test');
const assert = require('node:assert/strict');
const { createAsyncCache } = require('./asyncCache');

test('1000 concurrent misses share one load; TTL expiration refreshes once', async () => {
  let now = 0, calls = 0;
  const cache = createAsyncCache({ ttlMs: 100, now: () => now });
  const load = async () => { calls++; return calls; };
  assert.deepEqual(new Set(await Promise.all(Array.from({ length: 1000 }, () => cache.get('a', load)))), new Set([1]));
  now = 100;
  assert.equal(await cache.get('a', load), 2);
  assert.equal(calls, 2);
});

test('clear fences an older read without deleting the newer pending read', async () => {
  const cache = createAsyncCache({ ttlMs: 1000 });
  let finishOld, finishNew;
  const old = cache.get('a', () => new Promise((r) => { finishOld = r; }));
  await Promise.resolve();
  cache.clear();
  const newer = cache.get('a', () => new Promise((r) => { finishNew = r; }));
  await Promise.resolve();
  finishOld('old');
  await old;
  const joined = cache.get('a', () => assert.fail('must join new work'));
  finishNew('new');
  assert.equal(await joined, 'new');
  await newer;
  assert.equal(await cache.get('a', () => assert.fail()), 'new');
});

test('failures and null are retryable; distinct pending keys are bounded', async () => {
  const cache = createAsyncCache({ ttlMs: 1000, maxEntries: 1 });
  await assert.rejects(cache.get('a', () => { throw new Error('offline'); }));
  assert.equal(await cache.get('a', () => null), null);
  let release;
  const work = cache.get('a', () => new Promise((r) => { release = r; }));
  await Promise.resolve();
  await assert.rejects(cache.get('b', () => 1), /capacity/);
  release(2);
  await work;
  assert.equal(await cache.get('b', () => 3), 3);
});
