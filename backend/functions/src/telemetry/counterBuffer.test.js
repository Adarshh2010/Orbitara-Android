const test = require('node:test');
const assert = require('node:assert/strict');

const { installFirestoreFake, freshRequire } = require('../services/testFirestore');

function load(flushMs) {
  const fake = installFirestoreFake();
  process.env.COUNTER_FLUSH_MS = String(flushMs);
  const buffer = freshRequire('../telemetry/counterBuffer');
  const { FieldValue } = require('firebase-admin/firestore');
  return { fake, buffer, inc: (n) => FieldValue.increment(n) };
}

test.afterEach(() => { delete process.env.COUNTER_FLUSH_MS; });

test('outside Cloud Functions every add is written at once', async () => {
  const { fake, buffer, inc } = load(0);
  await buffer.addCounters('ai_daily', '2026-11-13', { date: '2026-11-13', requests: inc(1) });
  assert.equal(fake.read('ai_daily/2026-11-13').requests, 1);
  assert.equal(buffer.pendingCount(), 0);
});

test('a thousand readers on one document become one write with the same totals', async () => {
  const { fake, buffer, inc } = load(60_000);
  let writes = 0;
  const { getFirestore } = require('firebase-admin/firestore');
  const realBatch = getFirestore().batch.bind(getFirestore());
  getFirestore().batch = () => {
    const b = realBatch();
    const set = b.set;
    b.set = (...args) => { writes += 1; return set(...args); };
    return b;
  };
  await Promise.all(Array.from({ length: 1000 }, (_, i) => buffer.addCounters('analytics_daily', 'day_a', {
    day: '2026-11-13',
    dimensions: { platform: 'android' },
    funnel: { opened: inc(1) },
    readings: { daily: { started: inc(1), completed: inc(i % 2) } },
  })));
  assert.equal(fake.read('analytics_daily/day_a'), undefined, 'nothing is written before the interval');
  await buffer.flushCounters();
  const doc = fake.read('analytics_daily/day_a');
  assert.equal(writes, 1);
  assert.equal(doc.funnel.opened, 1000);
  assert.equal(doc.readings.daily.started, 1000);
  assert.equal(doc.readings.daily.completed, 500);
  assert.deepEqual(doc.dimensions, { platform: 'android' });
});

test('buffered counts add to what the document already holds', async () => {
  const { fake, buffer, inc } = load(60_000);
  await buffer.addCounters('notification_campaigns', 'c1', { s_received: inc(3) });
  await buffer.flushCounters();
  await buffer.addCounters('notification_campaigns', 'c1', { s_received: inc(2), s_opened: inc(1) });
  await buffer.flushCounters();
  assert.equal(fake.read('notification_campaigns/c1').s_received, 5);
  assert.equal(fake.read('notification_campaigns/c1').s_opened, 1);
});

test('a due interval flushes on the next add', async () => {
  const { fake, buffer, inc } = load(1);
  await new Promise((r) => setTimeout(r, 5));
  await buffer.addCounters('ask_log_daily', '2026-11-13', { questions: inc(1) });
  assert.equal(fake.read('ask_log_daily/2026-11-13').questions, 1);
});

test('plain fields take the latest value and dates are not merged into maps', () => {
  const { buffer, inc } = load(60_000);
  const at = new Date('2026-11-13T00:00:00Z');
  const merged = buffer.mergePatch({ updatedAtMs: 1, n: inc(1) }, { updatedAtMs: 2, n: inc(4), expireAt: at });
  assert.equal(merged.updatedAtMs, 2);
  assert.equal(merged.expireAt, at);
  assert.equal(merged.n.by ?? merged.n.operand, 5);
});
