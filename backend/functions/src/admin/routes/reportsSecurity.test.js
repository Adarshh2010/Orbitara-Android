const test = require('node:test');
const assert = require('node:assert/strict');
const { OWNER, boot, account, adminDoc, settle } = require('./a2TestHarness');

const UID = 'user_a';
const SUPPORT = 'support@example.com';
const ANALYST = 'analyst@example.com';
const REASON = { reason: 'User reported a failed report' };

function seed(extra = {}) {
  return { ...account(UID), ...adminDoc(SUPPORT, 'support'), ...adminDoc(ANALYST, 'analyst'), ...extra };
}

function preview(api, partnerName = 'Maya') {
  return api.call('POST', '/compatibility-report', {
    token: `uid:${UID}`,
    body: { mode: 'preview', userName: 'Alex', partnerName, userSign: 'Leo', partnerSign: 'Cancer', userElement: 'Fire', partnerElement: 'Water', aspect: 'semi-sextile', overall: 70, verdict: 'Warm' },
  });
}

const jobs = (api) => api.fake.paths().filter((p) => p.startsWith('report_jobs/')).map((p) => api.fake.read(p));

test('a compatibility preview records a job that ends delivered, with model, prompt and engine versions', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const res = await preview(api);
  assert.equal(res.status, 200);
  assert.equal(res.body.text, 'Reading #1', 'the user receives exactly what was generated');
  assert.ok(await settle(() => jobs(api)[0] && jobs(api)[0].status === 'delivered'));
  const job = jobs(api)[0];
  assert.equal(job.type, 'compatibility');
  assert.equal(job.paid, false);
  assert.equal(job.attempts, 1);
  assert.equal(job.delivery, 'delivered');
  assert.ok(job.model);
  assert.ok(job.promptVersion);
  assert.ok(Number.isFinite(job.generationMs));
  assert.ok(job.costUsd > 0, 'cost from measured usage');
  assert.ok(job.logs.length >= 3 && job.logs.length <= 50);

  // A cached re-open is not a new job.
  await preview(api);
  assert.equal(jobs(api).length, 1);
  assert.equal(jobs(api)[0].attempts, 1);
});

test('a failed generation is a failed job; retry re-runs it server-side and is audited', async (t) => {
  let fail = true;
  const api = await boot(seed(), {
    generate: async () => { if (fail) throw new Error('OpenRouter 500'); return 'Recovered reading'; },
  });
  t.after(api.close);
  const res = await preview(api);
  assert.equal(res.status, 503);
  const [job] = jobs(api);
  assert.equal(job.status, 'failed');
  assert.equal(job.error, 'OpenRouter 500');

  const list = await api.as(SUPPORT).get('/reports?status=failed');
  assert.equal(list.body.items.length, 1);
  const id = list.body.items[0].id;
  assert.equal(list.body.items[0].userEmail, `${UID}@example.com`);
  const detail = await api.as(SUPPORT).get(`/reports/${id}`);
  assert.equal(detail.body.input.userSign, 'Leo');
  assert.ok(!detail.raw.includes('Maya') && !detail.raw.includes('Alex'), 'no names in the input summary');

  const diag = await api.as(SUPPORT).get(`/support/diagnose/${UID}`);
  const reportCheck = diag.body.checks.find((c) => c.question === 'Why did my report fail?');
  assert.equal(reportCheck.verdict, 'problem');

  assert.equal((await api.as(ANALYST).post(`/reports/${id}/retry`, REASON)).status, 403, 'analyst cannot manage reports');
  fail = false;
  const retry = await api.as(SUPPORT).post(`/reports/${id}/retry`, REASON);
  assert.equal(retry.status, 200);
  assert.equal(retry.body.serverSide, true);
  assert.equal(retry.body.job.status, 'generated');
  assert.equal(retry.body.job.attempts, 2);
  const stored = api.fake.paths().find((p) => p.startsWith(`users/${UID}/compatibilityReports/`));
  assert.equal(api.fake.read(stored).previewText, 'Recovered reading', 'ready for the next open');

  const content = await api.as(SUPPORT).get(`/reports/${id}/content`);
  assert.equal(content.body.sections[0].body, 'Recovered reading');

  const cancel = await api.as(SUPPORT).post(`/reports/${id}/cancel`, REASON);
  assert.equal(cancel.status, 409, 'a generated report cannot be cancelled');
  assert.ok(api.auditActions().includes('reports.retry'));

  const health = await api.owner.get('/reports/health?range=lifetime');
  assert.equal(health.body.total, 1);
  assert.equal(health.body.stuckThresholdMin, 10);
});

test('the sweep marks jobs generating for over 10 minutes as stuck; cancel is audited', async (t) => {
  const now = Date.now();
  const api = await boot(seed({
    'report_jobs/aaaaaaaa1111': { id: 'aaaaaaaa1111', uid: UID, type: 'natal', status: 'generating', startedAtMs: now - 11 * 60000, createdAtMs: now - 11 * 60000, logs: [], request: { route: '/report-writing', kind: 'natal' } },
    'report_jobs/bbbbbbbb2222': { id: 'bbbbbbbb2222', uid: UID, type: 'natal', status: 'generating', startedAtMs: now - 60000, createdAtMs: now - 60000, logs: [], request: { route: '/report-writing', kind: 'natal' } },
  }));
  t.after(api.close);
  const { runAdminMaintenance } = require('../maintenance');
  const result = await runAdminMaintenance(now);
  assert.equal(result.stuckJobs, 1);
  assert.equal(api.fake.read('report_jobs/aaaaaaaa1111').stuck, true);
  assert.equal(api.fake.read('report_jobs/aaaaaaaa1111').status, 'failed');
  assert.equal(api.fake.read('report_jobs/bbbbbbbb2222').stuck, undefined);

  // A legacy job without the original facts cannot pretend to queue a retry.
  const retry = await api.as(SUPPORT).post('/reports/aaaaaaaa1111/retry', REASON);
  assert.equal(retry.status, 409);
  assert.equal(retry.body.code, 'report_source_unavailable');
  assert.equal(api.fake.read('report_jobs/aaaaaaaa1111').status, 'failed');

  const busy = await api.as(SUPPORT).post('/reports/bbbbbbbb2222/retry', REASON);
  assert.equal(busy.status, 409);
  const cancel = await api.as(SUPPORT).post('/reports/bbbbbbbb2222/cancel', REASON);
  assert.equal(cancel.status, 200);
  assert.equal(api.fake.read('report_jobs/bbbbbbbb2222').status, 'cancelled');
  assert.deepEqual(api.auditActions().sort(), ['reports.cancel']);
});

test('admins: only the owner manages them, owner role cannot be given, emails are normalised', async (t) => {
  const api = await boot(seed({ ...adminDoc('super@example.com', 'super_admin') }));
  t.after(api.close);
  const body = { reason: 'Hiring a new support agent', email: '  New.Agent@Example.com ', role: 'support' };
  assert.equal((await api.as('super@example.com').post('/security/admins', body)).status, 403);
  assert.equal((await api.owner.post('/security/admins', { ...body, role: 'owner' })).status, 400);
  const added = await api.owner.post('/security/admins', body);
  assert.equal(added.status, 200);
  assert.equal(added.body.email, 'new.agent@example.com');
  assert.equal(api.fake.read('admin_users/new.agent@example.com').addedBy, OWNER);

  // The new admin can sign in straight away (role cache cleared) with support permissions.
  assert.equal((await api.as('new.agent@example.com').get('/users')).status, 200);
  const deact = await api.owner.post('/security/admins/new.agent@example.com/deactivate', { reason: 'Contract ended today' });
  assert.equal(deact.status, 200);
  assert.equal((await api.as('new.agent@example.com').get('/users')).status, 403);
  assert.equal((await api.owner.post(`/security/admins/${OWNER}/deactivate`, { reason: 'Trying to lock out' })).status, 400);

  const list = await api.owner.get('/security/admins');
  assert.equal(list.body.items[0].role, 'owner');
  assert.ok(list.body.roles.length >= 5);

  const audit = await api.owner.get('/security/audit?action=security.');
  assert.deepEqual(audit.body.items.map((a) => a.action).sort(), ['security.admin_add', 'security.admin_deactivate', 'security.admin_deactivate.result']);
  assert.equal(audit.body.items.find((a) => a.action.endsWith('.result')).meta.status, 'complete');
  assert.equal(audit.body.items[0].actorEmail, OWNER);
});

test('session ping records sessions and alerts on a new device; revoke is audited', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const first = await api.as(SUPPORT).post('/security/session-ping', {}, { headers: { 'user-agent': 'Chrome A' } });
  assert.equal(first.body.newDevice, false, 'first ever session is not an alert');
  const again = await api.as(SUPPORT).post('/security/session-ping', {}, { headers: { 'user-agent': 'Chrome A' } });
  assert.equal(again.body.newDevice, false);
  const other = await api.as(SUPPORT).post('/security/session-ping', {}, { headers: { 'user-agent': 'Firefox B' } });
  assert.equal(other.body.newDevice, true);
  assert.deepEqual(api.auditActions(), ['security.new_admin_device']);

  const sessions = await api.owner.get('/security/sessions');
  assert.equal(sessions.body.items.length, 2);
  assert.equal((await api.as(SUPPORT).post('/security/sessions/adm_support/revoke', { reason: 'Lost laptop reported' })).status, 403);
  const revoked = await api.owner.post('/security/sessions/adm_support/revoke', { reason: 'Lost laptop reported' });
  assert.equal(revoked.status, 200);
  assert.deepEqual(api.auth.revoked, ['adm_support']);
  assert.ok(api.auditActions().includes('security.session_revoke'));
});

test('keys show configured flags only, never values; rotation records are audited', async (t) => {
  process.env.OPENROUTER_API_KEY = 'sk-or-super-secret-value';
  const api = await boot(seed());
  t.after(async () => { await api.close(); delete process.env.OPENROUTER_API_KEY; });
  const keys = await api.owner.get('/security/keys');
  assert.equal(keys.status, 200);
  assert.ok(!keys.raw.includes('sk-or-super-secret-value'));
  const or = keys.body.items.find((k) => k.name === 'OPENROUTER_API_KEY');
  assert.equal(or.configured, true);
  assert.equal(keys.body.items.find((k) => k.name === 'REVENUECAT_SECRET_KEY').configured, false);
  const rotated = await api.owner.post('/security/keys/OPENROUTER_API_KEY/rotated', { reason: 'Quarterly key rotation' });
  assert.equal(rotated.status, 200);
  assert.ok(rotated.body.rotationDueAt);
  assert.equal((await api.owner.post('/security/keys/NOPE/rotated', { reason: 'Quarterly key rotation' })).status, 404);
  assert.deepEqual(api.auditActions(), ['security.key_rotated']);
});

test('data views count collections and return safe summaries only', async (t) => {
  const api = await boot(seed({
    [`users/${UID}/backups/latest`]: { profile_birthYear: '1990', profile_birthPlace: 'Pune' },
  }));
  t.after(api.close);
  assert.equal((await api.as(SUPPORT).get('/data/collections')).status, 403);
  const cols = await api.owner.get('/data/collections');
  assert.equal(cols.body.items.find((c) => c.key === 'users').count, 1);
  assert.equal(cols.body.items.find((c) => c.key === 'profiles').count, 1);
  const users = await api.owner.get('/data/users');
  assert.equal(users.body.items[0].uid, UID);
  assert.equal(users.body.items[0].email, undefined);
  const profiles = await api.owner.get('/data/profiles');
  assert.deepEqual(profiles.body.items[0].uid, UID);
  assert.ok(!profiles.raw.includes('Pune') && !profiles.raw.includes('1990'));
});

test('support diagnose explains a Pro purchase that did not activate', async (t) => {
  const api = await boot(seed({
    'payment_events/e1': { uid: UID, type: 'INITIAL_PURCHASE', productId: 'orbitara_pro_monthly', status: 'completed', environment: 'PRODUCTION', atMs: Date.now() - 1000, expirationAtMs: Date.now() + 30 * 86400000 },
    'payment_events/e2': { uid: UID, type: 'NON_RENEWING_PURCHASE', productId: 'orbitara_forecast_2027', status: 'completed', environment: 'PRODUCTION', atMs: Date.now() - 500 },
  }));
  t.after(api.close);
  const res = await api.as(SUPPORT).get(`/support/diagnose/${UID}`);
  assert.equal(res.status, 200);
  const by = Object.fromEntries(res.body.checks.map((c) => [c.question, c]));
  assert.equal(by["Why didn't Pro activate?"].verdict, 'problem');
  assert.match(by["Why didn't Pro activate?"].explanation, /Resync/);
  assert.equal(by['Payment succeeded but report missing?'].verdict, 'problem');
  assert.equal(by["Why didn't notification arrive?"].verdict, 'problem', 'no push token');
  assert.ok(Array.isArray(res.body.timeline));
});
