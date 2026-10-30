const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account, installFetch } = require('./a2TestHarness');

const UID = 'report_control_reader';
const body = { mode: 'preview', userName: 'Alex', partnerName: 'Maya', userSign: 'Leo', partnerSign: 'Cancer', overall: 70 };
const reason = { reason: 'Reader requested cancellation' };

test('support reruns refuse to start a paid model call when job tracking cannot be written', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const jobs = require('../../services/reportJobService');
  t.mock.method(api.fake.db, 'runTransaction', async () => { throw new Error('Database unavailable'); });
  let generated = false;
  await assert.rejects(jobs.runTracked({ requireTracking: true, type: 'natal', uid: UID, reportId: 'fixture' }, async () => { generated = true; }), { code: 'report_tracking_unavailable' });
  assert.equal(generated, false);
});

test('cancel aborts an in-flight provider request, never publishes prose, and never becomes delivered', async (t) => {
  const previousKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'test-only-provider-key';
  let notifyStarted;
  const started = new Promise((resolve) => { notifyStarted = resolve; });
  let calls = 0;
  let aborted = false;
  const outbound = installFetch({ 'https://openrouter.ai/': async (_url, init) => {
    calls++;
    notifyStarted();
    return new Promise((_resolve, reject) => {
      init.signal.addEventListener('abort', () => { aborted = true; reject(init.signal.reason); }, { once: true });
    });
  } });
  const api = await boot(account(UID), { generate: async (_args, ai) => ai.callOpenRouter('openai/gpt-4o-mini', 'fixture prompt', 'fixture system') });
  t.after(async () => { await api.close(); outbound.restore(); if (previousKey === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = previousKey; });
  const pending = api.call('POST', '/compatibility-report', { token: `uid:${UID}`, body });
  await started;
  const jobPath = api.fake.paths().find((p) => p.startsWith('report_jobs/'));
  const id = jobPath.split('/')[1];
  const duplicate = await api.call('POST', '/compatibility-report', { token: `uid:${UID}`, body });
  assert.equal(duplicate.status, 409, duplicate.raw);
  assert.equal(calls, 1, 'duplicate generation never starts a second paid request');
  const cancelled = await api.owner.post(`/reports/${id}/cancel`, reason);
  assert.equal(cancelled.status, 200);
  const result = await pending;
  assert.equal(result.status, 409, result.raw);
  assert.equal(result.body.code, 'report_cancelled');
  assert.equal(aborted, true);
  assert.equal(calls, 1);
  assert.equal(api.fake.read(jobPath).status, 'cancelled');
  const stored = api.fake.paths().filter((p) => p.startsWith(`users/${UID}/compatibilityReports/`));
  assert.ok(stored.every((p) => !api.fake.read(p).previewText));
});

test('late completion cannot publish or change the status of a replacement attempt', async (t) => {
  const api = await boot(account(UID));
  t.after(api.close);
  const jobs = require('../../services/reportJobService');
  const args = { type: 'natal', uid: UID, reportId: 'writing:fixture', request: { route: '/report-writing' } };
  const old = await jobs.startJob(args);
  await api.owner.post(`/reports/${old.id}/cancel`, reason);
  const replacement = await jobs.startJob(args);
  assert.notEqual(replacement.attemptId, old.attemptId);
  await jobs.markGenerated(old.id, { attemptId: old.attemptId });
  await jobs.markFailed(old.id, new Error('Old response'), { attemptId: old.attemptId });
  await jobs.markDelivered(old.id, old.attemptId);
  await jobs.abandonJob(old);
  assert.equal(api.fake.read(`report_jobs/${old.id}`).status, 'generating');
  const ref = require('firebase-admin/firestore').getFirestore().collection('users').doc(UID).collection('reportWriting').doc('fixture');
  await assert.rejects(jobs.runWithControl(old, () => jobs.writeUnderControl(ref, { prose: 'stale' })), { code: 'report_cancelled' });
  assert.equal(api.fake.read(ref.path), undefined);
  await jobs.runWithControl(replacement, () => jobs.writeUnderControl(ref, { prose: 'current' }));
  assert.equal(api.fake.read(ref.path).prose, 'current');
});
