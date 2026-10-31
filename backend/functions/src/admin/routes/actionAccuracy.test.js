const test = require('node:test');
const assert = require('node:assert/strict');
const { OWNER, boot, account } = require('./a2TestHarness');

const reason = 'Verify isolated admin actions';

test('template and campaign edits persist authored fields and refuse editing a completed campaign', async (t) => {
  const app = await boot(); t.after(app.close);
  const owner = (method, route, body) => app.call(method, `/admin${route}`, { token: `admin:${OWNER}`, body });
  const created = await owner('POST', '/notifications/templates', {
    key: 'custom_fixture', title: 'First title', body: 'First body', deepLink: 'orbitara://ask',
  });
  assert.equal(created.status, 201);
  const tid = created.body.id;
  const edited = await owner('PUT', `/notifications/templates/${tid}`, { title: 'Updated title', active: false });
  assert.equal(edited.status, 200);
  assert.equal(edited.body.title, 'Updated title');
  assert.equal(edited.body.body, 'First body');
  assert.equal(app.fake.read(`notification_templates/${tid}`).active, false);
  const campaign = await owner('POST', '/notifications/campaigns', { name: 'Draft', title: 'Original', body: 'Unchanged' });
  assert.equal(campaign.status, 201);
  const id = campaign.body.id;
  const update = await owner('PUT', `/notifications/campaigns/${id}`, { title: 'Edited' });
  assert.equal(update.status, 200);
  assert.equal(update.body.title, 'Edited');
  assert.equal(app.fake.read(`notification_campaigns/${id}`).body, 'Unchanged');
  await app.fake.db.doc(`notification_campaigns/${id}`).set({ status: 'sent' }, { merge: true });
  assert.equal((await owner('PUT', `/notifications/campaigns/${id}`, { title: 'Too late' })).status, 409);
  assert.equal(app.fake.read(`notification_campaigns/${id}`).title, 'Edited');
  assert.ok(app.auditActions().includes('notifications.template.update'));
  assert.ok(app.auditActions().includes('notifications.campaign.update'));
});

test('experiment edits persist draft settings, stopping restores base config and cannot restart', async (t) => {
  const app = await boot(account('reader')); t.after(app.close);
  const owner = (method, route, body) => app.call(method, `/admin${route}`, { token: `admin:${OWNER}`, body });
  const created = await owner('POST', '/paywall/experiments', { name: 'Draft', placement: 'pro',
    variants: [{ id: 'A', weight: 1 }, { id: 'B', weight: 1 }], reason });
  const id = created.body.id;
  const edited = await owner('PUT', `/paywall/experiments/${id}`, { name: 'Actual draft', placement: 'ask',
    variants: [{ id: 'A', weight: 25 }, { id: 'B', weight: 75 }], reason });
  assert.equal(edited.status, 200);
  assert.equal(edited.body.name, 'Actual draft');
  assert.equal(edited.body.placement, 'ask');
  assert.equal(edited.body.variants[1].weight, 75);
  assert.equal((await owner('POST', `/paywall/experiments/${id}/start`, { reason })).status, 200);
  const before = await app.call('GET', '/app-config', { token: 'uid:reader' });
  assert.ok(before.body.experimentAssignments[id]);
  const stopped = await owner('POST', `/paywall/experiments/${id}/stop`, { reason });
  assert.equal(stopped.status, 200);
  assert.equal(stopped.body.status, 'stopped');
  assert.ok(stopped.body.stoppedAt);
  const after = await app.call('GET', '/app-config', { token: 'uid:reader' });
  assert.equal(after.body.experimentAssignments[id], undefined);
  assert.equal((await owner('POST', `/paywall/experiments/${id}/start`, { reason })).status, 409);
});

test('remaining read actions return actual configuration and ordered immutable journal revisions', async (t) => {
  const app = await boot(account('reader')); t.after(app.close);
  const settings = await app.owner.get('/security/settings');
  assert.equal(settings.status, 200);
  assert.equal(settings.body.appCheckEnforced, true);
  assert.equal(settings.body.mfaRequired, process.env.ADMIN_REQUIRE_MFA === 'true');
  assert.equal((await app.owner.get('/me')).status, 200);
  const pricing = await app.owner.get('/ai/logs/pricing');
  assert.equal(pricing.status, 200);
  assert.ok(pricing.body);
  const savedProject = process.env.REVENUECAT_PROJECT_ID;
  t.after(() => { if (savedProject === undefined) delete process.env.REVENUECAT_PROJECT_ID; else process.env.REVENUECAT_PROJECT_ID = savedProject; });
  delete process.env.REVENUECAT_PROJECT_ID;
  const missing = await app.owner.get('/payments/revenuecat-link/reader');
  assert.equal(missing.status, 200);
  assert.equal(missing.body.url, null);
  assert.equal(missing.body.status, 'not_connected');
  process.env.REVENUECAT_PROJECT_ID = 'fixture project';
  const linked = await app.owner.get('/payments/revenuecat-link/reader');
  assert.equal(linked.status, 200);
  assert.equal(linked.body.url, 'https://app.revenuecat.com/projects/fixture%20project/customers/reader');
  const journal = require('../../services/journalService');
  const entry = { id: 'private-entry', dateIso: '2026-10-20T12:00:00', content: 'First revision' };
  await journal.ingestLegacy('reader', null, JSON.stringify([entry]), { sourceAtMs: 100 });
  await journal.ingestLegacy('reader', null, JSON.stringify([{ ...entry, content: 'Next revision' }]), { sourceAtMs: 200 });
  const versions = await app.owner.get(`/users/reader/journal/${journal.hash(entry.id)}/versions`);
  assert.equal(versions.status, 200);
  assert.equal(versions.body.items.length, 2);
  assert.ok(versions.body.items.every((v) => v.revisionId && v.updatedAt));
  assert.equal(versions.headers['cache-control'], 'no-store');
  assert.ok(app.auditActions().includes('users.journal.versions'));
});

test('experiment telemetry rejects invented assignments, no-view purchases, duplicates and client money', async (t) => {
  const exp = { id: 'exp_fixture', status: 'running', placement: 'pro',
    variants: [{ id: 'A', weight: 1 }, { id: 'B', weight: 1 }] };
  const app = await boot({ 'remote_config/paywall': { experiments: { exp_fixture: exp } } }); t.after(app.close);
  const service = require('../../services/paywallService');
  const uid = 'reader'; const variant = service.assignVariant(uid, exp);
  assert.equal(await service.recordExperimentEvent('exp_missing', variant, 'view', 0, { uid }), false);
  assert.equal(await service.recordExperimentEvent(exp.id, variant === 'A' ? 'B' : 'A', 'view', 0, { uid }), false);
  assert.equal(await service.recordExperimentEvent(exp.id, variant, 'purchase', 999, { uid }), false);
  assert.equal(await service.recordExperimentEvent(exp.id, variant, 'view', 0, {}), false);
  assert.equal(await service.recordExperimentEvent(exp.id, variant, 'view', 0, { uid }), true);
  assert.equal(await service.recordExperimentEvent(exp.id, variant, 'purchase', 999, { uid }), true);
  assert.equal(await service.recordExperimentEvent(exp.id, variant, 'purchase', 999, { uid }), false);
  const stats = app.fake.read(`paywall_experiment_stats/${exp.id}`);
  assert.equal(stats[`v_${variant}_reportedViews`], 1);
  assert.equal(stats[`v_${variant}_reportedPurchasers`], 1);
  assert.equal(stats[`v_${variant}_revenueUsd`], undefined);
  const result = service.computeResults(exp, { ...stats, v_A_revenueUsd: 999, v_A_purchases: 20, v_A_views: 30 });
  assert.equal(result.variants[0].legacy.appReportedAmountUsd, 999);
  assert.equal(result.variants[0].revenueUsd, null);
  assert.equal(result.winner, null);
  assert.equal(service.twoProportionZTest(11, 10, 1, 20), null);
  assert.equal(service.twoProportionZTest(0, 10, 1, 20), null);
  await app.fake.db.doc('remote_config/paywall').set({ experiments: { exp_fixture: { ...exp, status: 'stopped' } } });
  assert.equal(await service.recordExperimentEvent(exp.id, variant, 'view', 0, { uid: 'another' }), false);
});
