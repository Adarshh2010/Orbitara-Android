const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account } = require('./a2TestHarness');

test('report success counts only finished reports, stuck failures count once, and the stuck filter matches health', async (t) => {
  const now = Date.now();
  const seed = account('reader');
  const states = [
    { status: 'delivered' }, { status: 'generated' },
    { status: 'failed', stuck: true }, { status: 'cancelled' },
    { status: 'generating', startedAtMs: now }, { status: 'generating', startedAtMs: now - 11 * 60000 },
  ];
  states.forEach((s, i) => { seed[`report_jobs/${String(i).repeat(28)}`] = { uid: 'reader', type: 'natal', createdAtMs: now - 1000, ...s }; });
  const api = await boot(seed); t.after(api.close);
  const res = await api.owner.get('/reports/health');
  assert.equal(res.status, 200);
  assert.equal(res.body.total, 6);
  assert.equal(res.body.generatedPct, 33.3);
  assert.equal(res.body.byType[0].generated, 2);
  assert.equal(res.body.byType[0].failed, 1);
  assert.equal(res.body.byType[0].stuck, 2);
  const stuck = await api.owner.get('/reports?status=stuck');
  assert.equal(stuck.body.items.length, 2);
  assert.equal((await api.owner.get('/reports?status=typo')).status, 400);
});

test('date filters refuse impossible or reversed ranges instead of returning a different set of real data', async (t) => {
  const api = await boot(account('reader')); t.after(api.close);
  const pairs = ['from=2026-02-30&to=2026-03-02', 'from=nonsense', 'from=2026-10-02&to=2026-10-01', 'from=2099-01-01', 'range=typo'];
  for (const route of ['/reports', '/reports/health', '/payments/purchases', '/security/audit']) {
    for (const query of pairs) {
      const res = await api.owner.get(`${route}?${query}`);
      assert.equal(res.status, 400, `${route}?${query}: ${res.raw}`);
    }
  }
});

test('large report health ranges explicitly identify partial counts', async (t) => {
  const seed = {};
  const now = Date.now();
  for (let i = 0; i < 10001; i++) seed[`report_jobs/${String(i).padStart(28, '0')}`] = { type: 'natal', status: 'delivered', createdAtMs: now - i };
  const api = await boot(seed); t.after(api.close);
  const res = await api.owner.get('/reports/health');
  assert.equal(res.body.truncated, true);
  assert.equal(res.body.total, 10000);
  assert.match(res.body.hint, /Partial results/);
});
