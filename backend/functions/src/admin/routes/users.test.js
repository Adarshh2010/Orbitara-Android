const test = require('node:test');
const assert = require('node:assert/strict');
const { OWNER, boot, account, adminDoc } = require('./a2TestHarness');

const UID = 'user_a';
const SUPPORT = 'support@example.com';
const EDITOR = 'editor@example.com';
const REASON = { reason: 'Customer support ticket #123' };

function seed(extra = {}) {
  return {
    ...account(UID, {
      zodiacSign: 'Leo', birthDate: '1990-08-01', birthPlace: 'Pune, India', country: 'IN',
      featureCounts: { ask: 3, tarot: 1 }, notifStats: { received: 4, opened: 1 },
    }),
    [`users/${UID}/backups/latest`]: { profile_birthYear: '1990', profile_birthMonth: 8, profile_birthDay: 1, profile_birthTime: '06:45', profile_birthPlace: 'Pune, India' },
    ...adminDoc(SUPPORT, 'support'),
    ...adminDoc(EDITOR, 'content_editor'),
    ...extra,
  };
}

test('a signed-in non-admin gets 403 on every admin route', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const res = await api.as('stranger@example.com').get('/users');
  assert.equal(res.status, 403);
  const appUser = await api.call('GET', '/admin/users', { token: `uid:${UID}` });
  assert.equal(appUser.status, 403, 'an app token without a verified Google email is refused');
});

test('support can look users up but cannot delete them; a content editor cannot read users', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const support = api.as(SUPPORT);
  assert.equal((await support.get('/users?q=user_a')).status, 200);
  const del = await support.post(`/users/${UID}/delete`, { ...REASON, confirm: UID });
  assert.equal(del.status, 403);
  assert.deepEqual(del.body.missing, ['users.delete']);
  assert.equal((await support.post(`/users/${UID}/reveal`, REASON)).status, 403, 'support has no users.pii');
  assert.equal((await api.as(EDITOR).get(`/users/${UID}`)).status, 403);
  assert.equal(api.fake.read(`users/${UID}`).status, undefined, 'nothing changed');
});

test('search finds users by uid, email (any case) and name prefix', async (t) => {
  const api = await boot({ ...seed(), ...account('user_b', { name: 'Maya Rao', email: 'maya@example.com' }) });
  t.after(api.close);
  const byUid = await api.owner.get('/users?q=user_b&field=uid');
  assert.deepEqual(byUid.body.items.map((u) => u.uid), ['user_b']);
  const byEmail = await api.owner.get(`/users?q=${encodeURIComponent('MAYA@example.com')}`);
  assert.deepEqual(byEmail.body.items.map((u) => u.uid), ['user_b']);
  const byName = await api.owner.get('/users?q=may&field=name');
  assert.deepEqual(byName.body.items.map((u) => u.uid), ['user_b']);
  const all = await api.owner.get('/users?country=IN');
  assert.deepEqual(all.body.items.map((u) => u.uid), [UID]);
  assert.equal(all.body.items[0].subscription, 'free');
  assert.equal(all.body.items[0].status, 'active');
});

test('users listing sorts by newest, oldest, and last_active', async (t) => {
  const api = await boot({
    ...seed(),
    ...account('user_early', { signupAt: new Date('2026-01-01T00:00:00Z'), lastActiveAt: new Date('2026-10-01T00:00:00Z') }),
    ...account('user_recent', { signupAt: new Date('2026-10-26T00:00:00Z'), lastActiveAt: new Date('2026-08-02T00:00:00Z') }),
    ...account('user_active_now', { signupAt: new Date('2026-05-01T00:00:00Z'), lastActiveAt: new Date('2026-10-27T00:00:00Z') }),
  });
  t.after(api.close);

  const newest = await api.owner.get('/users?sort=newest');
  const newestIds = newest.body.items.map((u) => u.uid);
  assert.equal(newestIds[0], 'user_recent');

  const oldest = await api.owner.get('/users?sort=oldest');
  const oldestIds = oldest.body.items.map((u) => u.uid);
  assert.equal(oldestIds[0], 'user_early');

  const active = await api.owner.get('/users?sort=last_active');
  const activeIds = active.body.items.map((u) => u.uid);
  assert.equal(activeIds[0], 'user_active_now');
});

test('user detail never contains birth data; reveal requires a reason and is audited', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const detail = await api.owner.get(`/users/${UID}`);
  assert.equal(detail.status, 200);
  assert.equal(detail.body.astrology.zodiacSign, 'Leo');
  assert.equal(detail.body.astrology.hasBirthProfile, true);
  assert.ok(!detail.raw.includes('1990'), 'no birth year anywhere in the detail');
  assert.ok(!detail.raw.includes('Pune'), 'no birth place anywhere in the detail');
  assert.ok(!detail.raw.includes('06:45'), 'no birth time anywhere in the detail');

  const noReason = await api.owner.post(`/users/${UID}/reveal`, {});
  assert.equal(noReason.status, 400);
  assert.deepEqual(api.auditActions(), []);

  const revealed = await api.owner.post(`/users/${UID}/reveal`, REASON);
  assert.equal(revealed.status, 200);
  assert.deepEqual(revealed.body, { birthDate: '1990-08-01', birthTime: '06:45', birthPlace: 'Pune, India' });
  const entries = api.fake.paths().filter((p) => p.startsWith('admin_audit/')).map((p) => api.fake.read(p));
  assert.equal(entries.length, 1);
  assert.equal(entries[0].action, 'users.reveal_pii');
  assert.equal(entries[0].target, `user:${UID}`);
  assert.equal(entries[0].actorEmail, OWNER);
  assert.ok(!JSON.stringify(entries[0]).includes('Pune'), 'the audit entry never stores the values');
});

test('reveal needs a recent sign-in', async (t) => {
  const api = await boot(seed(), { authAgeSec: 3600 });
  t.after(api.close);
  const res = await api.owner.post(`/users/${UID}/reveal`, REASON);
  assert.equal(res.status, 401);
  assert.equal(res.body.reauth, true);
});

test('a blocked user gets 403 on /ask; unblocking restores access; both are audited', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const ask = () => api.call('POST', '/ask', {
    token: `uid:${UID}`, body: { prompt: 'hi', metered: true, requestId: '11111111-1111-4111-8111-111111111111' },
  });

  const blocked = await api.as(SUPPORT).post(`/users/${UID}/block`, REASON);
  assert.equal(blocked.status, 200);
  const refused = await ask();
  assert.equal(refused.status, 403);
  assert.deepEqual(refused.body, { error: 'This account is suspended. Contact support.', blocked: true });
  assert.equal(api.aiCalls.length, 0);
  assert.equal((await api.call('GET', '/account-state', { token: `uid:${UID}` })).status, 403);

  assert.equal((await api.as(SUPPORT).post(`/users/${UID}/unblock`, REASON)).status, 200);
  assert.equal((await ask()).status, 200);
  assert.deepEqual(api.auditActions().sort(), ['users.block', 'users.unblock']);
});

test('soft delete disables the account, restore re-enables it, purge erases it after the grace period', async (t) => {
  const api = await boot(seed({
    ...account('old_deleted', { status: 'deleted', hardDeleteAfterMs: Date.now() - 1000 }),
    'users/old_deleted/progress/streak': { activeDays: 3 },
    'subscriptions/old_deleted': { uid: 'old_deleted', status: 'expired' },
    'report_jobs/j_old': { uid: 'old_deleted', status: 'delivered', createdAtMs: 1 },
    'payment_events/evt_old': { uid: 'old_deleted', type: 'INITIAL_PURCHASE', atMs: 1 },
  }));
  t.after(api.close);

  const unconfirmed = await api.owner.post(`/users/${UID}/delete`, REASON);
  assert.equal(unconfirmed.status, 400, 'the uid must be typed to confirm');

  const del = await api.owner.post(`/users/${UID}/delete`, { ...REASON, confirm: UID });
  assert.equal(del.status, 200);
  assert.equal(del.body.status, 'deleted');
  const days = (Date.parse(del.body.hardDeleteAfter) - Date.now()) / 86400000;
  assert.ok(days > 29.9 && days <= 30, 'thirty-day grace period');
  assert.equal(api.fake.read(`users/${UID}`).status, 'deleted');
  assert.deepEqual(api.auth.updated, [{ uid: UID, disabled: true }]);
  const refused = await api.call('POST', '/ask', { token: `uid:${UID}`, body: { prompt: 'hi', metered: true, requestId: '11111111-1111-4111-8111-111111111111' } });
  assert.equal(refused.status, 403);

  // Not yet past its grace period: the purge leaves it alone.
  const purge = await api.owner.post('/data/purge-deleted-users', REASON);
  assert.equal(purge.status, 200);
  assert.deepEqual(purge.body.purgedUids, ['old_deleted']);
  assert.ok(api.fake.exists(`users/${UID}`));
  assert.deepEqual(api.fake.paths().filter((p) => p.includes('old_deleted')), []);
  assert.ok(api.fake.read('payment_events/evt_old').uid.startsWith('erased:'), 'payment record kept, uid hashed');
  assert.deepEqual(api.auth.deleted, ['old_deleted']);

  const restored = await api.owner.post(`/users/${UID}/restore`, REASON);
  assert.equal(restored.status, 200);
  assert.equal(api.fake.read(`users/${UID}`).status, 'active');
  assert.deepEqual(api.auditActions().sort(), ['data.purge_deleted_users', 'users.restore', 'users.soft_delete']);
});

test('the app\'s own account deletion still erases everything (shared erasure)', async (t) => {
  const api = await boot(seed({ [`referrals/${UID}`]: { referrerUid: 'x' }, 'referralCodes/MINE1234': { uid: UID } }));
  t.after(api.close);
  const res = await api.call('DELETE', '/account-data', { token: `uid:${UID}` });
  assert.equal(res.status, 200);
  assert.deepEqual(api.fake.paths().filter((p) => p.includes(UID) || p.includes('MINE1234')), []);
  assert.deepEqual(api.auth.deleted, [UID]);
});

test('export is audited and leaves birth data out unless asked for with users.pii', async (t) => {
  const api = await boot(seed());
  t.after(api.close);
  const res = await api.owner.post(`/users/${UID}/export`, REASON);
  assert.equal(res.status, 200);
  assert.equal(res.body.data.uid, UID);
  assert.ok(!JSON.stringify(res.body).includes('Pune'));
  assert.ok(res.body.data.collections.ledger.length >= 1);
  const full = await api.owner.post(`/users/${UID}/export`, { ...REASON, includeBirthData: true });
  assert.ok(JSON.stringify(full.body).includes('Pune'));
  assert.deepEqual(api.auditActions(), ['users.export', 'users.export']);
});

test('the timeline lists signup, purchases, reports and admin actions without PII', async (t) => {
  const api = await boot(seed({
    'payment_events/e1': { uid: UID, type: 'INITIAL_PURCHASE', productId: 'orbitara_pro_weekly', status: 'completed', amountUsd: 6.99, atMs: Date.parse('2026-09-25T00:00:00Z'), environment: 'PRODUCTION' },
    'report_jobs/j1': { uid: UID, type: 'compatibility', status: 'failed', error: 'OpenRouter 500', startedAtMs: Date.parse('2026-09-26T00:00:00Z'), finishedAtMs: Date.parse('2026-09-26T00:01:00Z'), createdAtMs: Date.parse('2026-09-26T00:00:00Z') },
  }));
  t.after(api.close);
  await api.owner.post(`/users/${UID}/block`, REASON);
  const res = await api.as(SUPPORT).get(`/users/${UID}/timeline`);
  assert.equal(res.status, 200);
  const kinds = res.body.events.map((e) => e.kind);
  for (const k of ['signup', 'purchase', 'report_started', 'report_failed', 'admin_action']) assert.ok(kinds.includes(k), k);
  assert.ok(!res.raw.includes('Pune'));
});
