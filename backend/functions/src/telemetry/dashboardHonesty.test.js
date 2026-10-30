const test = require('node:test');
const assert = require('node:assert/strict');
const { installFirestoreFake } = require('../services/testFirestore');

test('dashboard ranges reject impossible dates and entirely future ranges', () => {
  const { parseRange } = require('./readers');
  const now = Date.parse('2026-10-29T12:00:00Z');
  for (const query of [{ from: '2026-02-30', to: '2026-03-02' }, { from: '2026-11-01', to: '2026-11-02' }]) {
    assert.throws(() => parseRange(query, { now }), /must/);
  }
  assert.equal(parseRange({ from: '2024-02-29', to: '2024-03-01' }, { now }).length, 2);
});

test('a failed monitoring read is unknown, never a healthy service with zero failures', async () => {
  const fake = installFirestoreFake({ 'report_jobs/job': { createdAtMs: Date.now(), status: 'failed' } });
  const original = fake.db.collection;
  fake.db.collection = (name) => {
    if (name === 'report_jobs') throw new Error('Monitoring read unavailable');
    return original(name);
  };
  const H = require('./health');
  const facts = await H.gatherFacts(Date.now(), fake.db);
  assert.equal(facts.reports.connected, false);
  assert.ok(facts.readFailures.includes('reports'));
  assert.equal(H.healthFromFacts(facts).reports.state, 'unknown');
  assert.equal(H.worst([H.health('healthy', 'Database works'), H.health('unknown', 'Report health unavailable')]).state, 'unknown');
  const f = { ...facts, payments: { failed24h: 1 }, reports: { failed24h: 0 } };
  const alerts = H.buildAlerts(f, { api: H.health('unknown', ''), ai: H.health('unknown', ''), reports: H.health('unknown', ''), payments: H.health('warning', 'failure'), fcm: H.health('unknown', '') });
  assert.equal(alerts[0].link, '#/payments?tab=failed');
});
