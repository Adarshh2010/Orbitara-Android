/** Full Express/Firestore workload. Auth and paid providers are local substitutes;
 * bound to localhost and impossible to run against a production database. */
const assert = require('node:assert/strict');
const http = require('node:http');
const { randomUUID } = require('node:crypto');
const { monitorEventLoopDelay, performance } = require('node:perf_hooks');
if (!/^(127\.0\.0\.1|localhost):\d+$/.test(process.env.FIRESTORE_EMULATOR_HOST || '')) {
  throw new Error('A local Firestore emulator is required.');
}
process.env.FUNCTIONS_EMULATOR = 'true';
process.env.K_SERVICE = 'local-capacity-check';
// Deny every external provider request. HTTP traffic below uses localhost sockets.
global.fetch = async () => { throw new Error('External network disabled in capacity check'); };
const { initializeApp, deleteApp } = require('firebase-admin/app');
const { getFirestore } = require('firebase-admin/firestore');
const app = initializeApp({ projectId: 'demo-orbitara' });
const db = getFirestore(app);
const prefix = `http_capacity_${Date.now()}_`;
const users = Array.from({ length: 1000 }, (_, i) => `${prefix}${i}`);
const stub = (name, exports) => {
  const id = require.resolve(name);
  require.cache[id] = { id, filename: id, loaded: true, exports };
};
stub('firebase-admin/auth', { getAuth: () => ({ verifyIdToken: async (token) => {
  if (!token.startsWith(prefix)) throw new Error('Invalid local fixture token');
  return { uid: token };
} }) });
const ai = require('../src/services/aiService');
let modelCalls = 0, chartCalls = 0, maxModels = 0, activeModels = 0;
ai.generateOracleResponse = async () => {
  modelCalls++; activeModels++; maxModels = Math.max(maxModels, activeModels);
  try {
    await new Promise((r) => setTimeout(r, 250));
    ai.noteUsage(1000, 100, 'openai/gpt-4o-mini');
    return 'A steady day for close friends and honest conversation. Take one useful step today.';
  } finally { activeModels--; }
};
const shared = require('../src/services/sharedCacheService').createSharedCache({ db });
require('../src/services/astrologyService').fetchProkeralaJsonWithCache = (path, params, key) =>
  shared(`${prefix}${key}`, 3600_000, async () => {
    chartCalls++;
    await new Promise((r) => setTimeout(r, 150));
    return { status: 'ok', data: { planets: ['sun', 'moon'] } };
  });
const metrics = require('../src/telemetry/requestMetrics');
const agent = new http.Agent({ keepAlive: true, maxSockets: 80 });
let server;
async function pool(items, concurrency, run) {
  let next = 0;
  await Promise.all(Array.from({ length: concurrency }, async () => {
    for (;;) { const i = next++; if (i >= items.length) return; await run(items[i], i); }
  }));
}
function request(port, route, uid, body) {
  const encoded = body === undefined ? undefined : JSON.stringify(body);
  return new Promise((resolve, reject) => {
    const req = http.request({ host: '127.0.0.1', port, path: route, method: encoded ? 'POST' : 'GET', agent,
      headers: { authorization: `Bearer ${uid}`, ...(encoded ? { 'content-type': 'application/json', 'content-length': Buffer.byteLength(encoded) } : {}) } }, (res) => {
      let raw = '';
      res.on('data', (chunk) => { raw += chunk; });
      res.on('end', () => { try { resolve({ status: res.statusCode, body: JSON.parse(raw) }); } catch (_) { reject(new Error(`Non-JSON response ${res.statusCode}`)); } });
    });
    req.setTimeout(30_000, () => req.destroy(new Error('Local HTTP timeout')));
    req.on('error', reject);
    req.end(encoded);
  });
}
async function main() {
  await pool(users, 40, async (uid) => {
    const ref = db.collection('users').doc(uid);
    const batch = db.batch();
    batch.set(ref, { questions: 5, credits: 5, isPremium: false, lastDailyFreeQuestionDate: new Date().toISOString().slice(0, 10) });
    batch.set(ref.collection('ledger').doc('initial_grant'), { type: 'grant', amount: 5, reason: 'WELCOME' });
    await batch.commit();
  });
  server = http.createServer(require('../src/app').createApp());
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  const port = server.address().port;
  const latencies = {}, statuses = {};
  let requests = 0, peakRss = process.memoryUsage().rss;
  const delay = monitorEventLoopDelay({ resolution: 20 }); delay.enable();
  const started = performance.now();
  const sample = setInterval(() => { peakRss = Math.max(peakRss, process.memoryUsage().rss); }, 100);
  try {
    // 6,000 requests: 1,000 people, two app-config reads, two account reads,
    // one unique paid question with a large chart context, one shared chart read.
    const jobs = Array.from({ length: 6000 }, (_, i) => i);
    await pool(jobs, 80, async (i) => {
      const uid = users[i % users.length];
      const kind = Math.floor(i / users.length);
      const route = ['/app-config', '/account-state', '/ask', '/astrology/planet-position', '/account-state', '/app-config'][kind];
      const body = kind === 2 ? { prompt: 'What should I focus on today?', metered: true, requestId: randomUUID(),
        systemOverride: 'Chart context '.repeat(1500), history: [] }
        : kind === 3 ? { coordinates: `${i % 12},77`, datetime: '1990-01-01T12:00:00Z' } : undefined;
      const before = performance.now();
      const result = await request(port, route, uid, body);
      (latencies[route] ||= []).push(performance.now() - before);
      statuses[result.status] = (statuses[result.status] || 0) + 1;
      assert.equal(result.status, 200, `${route}: ${JSON.stringify(result.body)}`);
      if (kind === 2) { assert.ok(result.body.responseText); assert.equal(result.body.account.questions, 4); }
      if (kind === 4) assert.equal(result.body.questions, 4);
      requests++;
      // Give the workload a sustained arrival pattern rather than a single burst.
      await new Promise((r) => setTimeout(r, 50));
    });
  } finally { clearInterval(sample); delay.disable(); }
  const elapsedMs = Math.round(performance.now() - started);
  const percentiles = {};
  for (const [route, values] of Object.entries(latencies)) {
    values.sort((a, b) => a - b);
    const at = (q) => Math.round(values[Math.min(values.length - 1, Math.floor(values.length * q))]);
    percentiles[route] = { requests: values.length, p50Ms: at(.5), p95Ms: at(.95), p99Ms: at(.99) };
  }
  assert.equal(modelCalls, 1000);
  assert.equal(chartCalls, 12);
  await metrics.flushNow();
  console.log(JSON.stringify({ environment: 'localhost HTTP + real local Firestore emulator; auth/provider stubs',
    users: users.length, concurrency: 80, requests, elapsedMs, requestsPerSecond: Math.round(requests / elapsedMs * 1000), statuses,
    modelCalls, chartCalls, maxModels, peakRssMiB: Math.round(peakRss / 1024 / 1024),
    eventLoopP99Ms: Math.round(delay.percentile(99) / 1e6), percentiles }, null, 2));
}
main().catch((e) => { console.error(e); process.exitCode = 1; }).finally(async () => {
  agent.destroy();
  if (server) await new Promise((r) => server.close(r));
  await pool(users, 40, (uid) => db.recursiveDelete(db.collection('users').doc(uid)));
  for (const name of ['rate_limits', 'shared_cache']) {
    const docs = await db.collection(name).where(require('firebase-admin/firestore').FieldPath.documentId(), '>=', prefix)
      .where(require('firebase-admin/firestore').FieldPath.documentId(), '<', prefix + '\uf8ff').get();
    await pool(docs.docs, 40, (d) => d.ref.delete());
  }
  await deleteApp(app);
});
