// Run only against the local Firestore emulator. Never load-test production by accident.
const assert = require('node:assert/strict');
if (!/^(127\.0\.0\.1|localhost):\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || '')) {
  throw new Error('Start the local Firestore emulator before running the capacity check.');
}
const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getFirestore } = require('firebase-admin/firestore');
const { take, LIMITS } = require('../src/services/burstGuard');
const { createSharedCache } = require('../src/services/sharedCacheService');
const app = initializeApp({ projectId: 'demo-orbitara' });
const db = getFirestore(app);
const prefix = `capacity_${Date.now()}`;
async function pool(items, concurrency, run) {
  let next = 0;
  const results = [];
  await Promise.all(Array.from({ length: concurrency }, async () => {
    for (;;) {
      const i = next++;
      if (i >= items.length) break;
      results[i] = await run(items[i], i);
    }
  }));
  return results;
}
async function main() {
  const started = performance.now();
  const now = Date.now();
  const users = Array.from({ length: 1000 }, (_, i) => `${prefix}_${i}`);
  const independent = await pool(users, 80, (uid) => take(uid, 'ask', now, db));
  assert.ok(independent.every((r) => r.allowed));
  const usersMs = Math.round(performance.now() - started);
  // Real transaction retries, unlike the in-memory test double. Database failures
  // count as refused work (middleware returns 503), never as an allowed slot.
  const flood = await pool(Array.from({ length: 40 }), 8, async () => {
    try { return await take(`${prefix}_flood`, 'ask', now, db); }
    catch (_) { return { allowed: false, unavailable: true }; }
  });
  const allowed = flood.filter((r) => r.allowed).length;
  assert.ok(allowed > 0 && allowed <= LIMITS.ask.limit);
  const stored = (await db.collection('rate_limits').doc(`${prefix}_flood`).get()).data();
  assert.equal(stored.ask.count, allowed);
  let providerCalls = 0;
  const instances = Array.from({ length: 20 }, () => createSharedCache({ db }));
  const cacheKey = `${prefix}_chart`;
  const chartStart = performance.now();
  const charts = await Promise.all(Array.from({ length: 1000 }, (_, i) => instances[i % 20](cacheKey, 3600_000, async () => {
    providerCalls++;
    await new Promise((r) => setTimeout(r, 100));
    return { planets: ['sun', 'moon'] };
  })));
  assert.equal(providerCalls, 1);
  assert.ok(charts.every((r) => r?.planets.length === 2));
  process.stdout.write(JSON.stringify({ users: 1000, concurrency: 80, userLimitsMs: usersMs,
    floodAllowed: allowed, floodRefused: flood.length - allowed, chartRequests: charts.length,
    simulatedInstances: instances.length, providerCalls, chartMs: Math.round(performance.now() - chartStart),
    environment: 'local Firestore emulator; provider stubbed; not production throughput' }, null, 2) + '\n');
  await pool([...users, `${prefix}_flood`], 40, (uid) => db.collection('rate_limits').doc(uid).delete());
  await db.collection('shared_cache').doc(cacheKey).delete();
}
main().catch((error) => { console.error(error); process.exitCode = 1; }).finally(() => deleteApp(app));
