const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, adminDoc } = require('./a2TestHarness');
const EMAIL = 'security_reader@example.com';
const UID = 'adm_security_reader';
const reason = { reason: 'Verify isolated account-wide sign-out' };

test('admin and session lists include all records, including legacy observations without last-seen timestamps', async (t) => {
  const seed = {};
  for (let i = 0; i < 625; i++) {
    Object.assign(seed, adminDoc(`admin_${String(i).padStart(4, '0')}@example.com`, 'support'));
    seed[`admin_sessions/s${String(i).padStart(4, '0')}`] = { uid: UID, email: EMAIL, lastSeenAtMs: i + 1000 };
  }
  seed['admin_sessions/legacy'] = { uid: UID, email: EMAIL };
  const app = await boot(seed); t.after(app.close);
  const admins = await app.owner.get('/security/admins');
  assert.equal(admins.status, 200);
  assert.equal(admins.body.items.length, 626, 'all stored administrators plus the fixed owner');
  const sessions = await app.owner.get('/security/sessions');
  assert.equal(sessions.status, 200);
  assert.equal(sessions.body.items.length, 626);
  assert.equal(sessions.body.items[0].lastSeenAt, new Date(1624).toISOString());
  assert.equal(sessions.body.items.at(-1).lastSeenAt, null);
  const revoked = await app.owner.post(`/security/sessions/${UID}/revoke`, reason);
  assert.equal(revoked.status, 200);
  assert.equal(revoked.body.status, 'complete');
  assert.equal(revoked.body.sessionRecordsFound, 626);
  assert.equal(revoked.body.sessionRecordsUpdated, 626);
  assert.deepEqual(app.auth.revoked, [UID], 'one Firebase account call covers all its recorded devices');
  assert.ok(app.fake.read('admin_sessions/legacy').revokedAtMs);
});

test('deactivation signs out a real Auth account even when it never pinged the dashboard', async (t) => {
  const app = await boot(adminDoc(EMAIL, 'support'), { enforceRevocations: true }); t.after(app.close);
  assert.equal((await app.as(EMAIL).get('/users')).status, 200);
  const result = await app.owner.post(`/security/admins/${EMAIL}/deactivate`, reason);
  assert.equal(result.status, 200);
  assert.equal(result.body.active, false);
  assert.equal(result.body.status, 'complete');
  assert.equal(result.body.authAccountsRevoked, 1);
  assert.equal(result.body.sessionRecordsFound, 0);
  assert.deepEqual(app.auth.revoked, [UID]);
  assert.equal((await app.as(EMAIL).get('/users')).status, 401, 'the old fixture token must fail the revocation check');
  assert.equal(app.fake.read(`admin_users/${EMAIL}`).revocation.status, 'complete');
  assert.ok(app.auditActions().includes('security.admin_deactivate.result'));
});

test('failed Firebase revocation is explicit, keeps access disabled and can be retried', async (t) => {
  let fail = true;
  const app = await boot({ ...adminDoc(EMAIL, 'support'), 'admin_sessions/device': { uid: UID, email: EMAIL, lastSeenAtMs: Date.now() } }, {
    revokeRefreshTokens: async () => { if (fail) throw Object.assign(new Error('Fixture Auth unavailable'), { code: 'auth/internal-error' }); },
  }); t.after(app.close);
  const first = await app.owner.post(`/security/admins/${EMAIL}/deactivate`, reason);
  assert.equal(first.status, 200);
  assert.equal(first.body.active, false);
  assert.equal(first.body.status, 'partial');
  assert.equal(first.body.sessionsRevoked, 0);
  assert.equal(first.body.authRevocationFailures, 1);
  assert.equal(app.fake.read('admin_sessions/device').revokedAtMs, undefined, 'a failed Auth action must not mark devices revoked');
  assert.equal((await app.as(EMAIL).get('/users')).status, 403, 'role access is disabled even though Firebase sign-out failed');
  const listed = await app.owner.get('/security/admins');
  assert.equal(listed.body.items.find((a) => a.email === EMAIL).revocation.status, 'partial');
  fail = false;
  const retry = await app.owner.post(`/security/admins/${EMAIL}/deactivate`, reason);
  assert.equal(retry.body.status, 'complete');
  assert.equal(retry.body.authAccountsRevoked, 1);
  assert.ok(app.fake.read('admin_sessions/device').revokedAtMs);
});

test('missing or unreadable session history cannot become a fabricated zero or prevent the known Auth sign-out', async (t) => {
  const app = await boot(adminDoc(EMAIL, 'support')); t.after(app.close);
  const original = app.fake.db.collection.bind(app.fake.db);
  t.mock.method(app.fake.db, 'collection', (name) => { if (name === 'admin_sessions') throw new Error('Fixture history unavailable'); return original(name); });
  const result = await app.owner.post(`/security/admins/${EMAIL}/deactivate`, reason);
  assert.equal(result.status, 200);
  assert.equal(result.body.status, 'partial');
  assert.equal(result.body.sessionRecordsFound, null);
  assert.equal(result.body.sessionLookup, 'unavailable');
  assert.deepEqual(app.auth.revoked, [UID]);
  assert.equal((await app.owner.get('/security/sessions')).status, 503);
});

test('a failed history marker or outcome audit is not reported as a completely successful sign-out', async (t) => {
  const app = await boot({ ...adminDoc(EMAIL, 'support'), 'admin_sessions/device': { uid: UID, email: EMAIL } }); t.after(app.close);
  const original = app.fake.db.collection.bind(app.fake.db);
  const wrap = (query) => new Proxy(query, { get(target, key) {
    if (['where', 'orderBy', 'limit', 'startAfter'].includes(key)) return (...args) => wrap(target[key](...args));
    if (key === 'get') return async () => { const snap = await target.get(); return { ...snap, docs: snap.docs.map((d) => ({ ...d,
      ref: { ...d.ref, update: async () => { throw new Error('Fixture marker failure'); } } })) }; };
    return target[key];
  } });
  t.mock.method(app.fake.db, 'collection', (name) => name === 'admin_sessions' ? wrap(original(name)) : original(name));
  const result = await app.owner.post(`/security/sessions/${UID}/revoke`, reason);
  assert.equal(result.status, 200);
  assert.equal(result.body.revoked, true);
  assert.equal(result.body.status, 'partial');
  assert.equal(result.body.sessionRecordFailures, 1);
  assert.match(result.body.hint, /history/);
  assert.equal(app.fake.read('admin_sessions/device').revokedAtMs, undefined);
  t.mock.restoreAll();
  t.mock.method(app.fake.db, 'collection', (name) => {
    const col = original(name); if (name !== 'admin_audit') return col;
    return { ...col, doc: (id) => { const ref = col.doc(id); return { ...ref, set: async (d) => {
      if (d.action.endsWith('.result')) throw new Error('Fixture outcome audit unavailable');
      return ref.set(d);
    } }; } };
  });
  const auditFailed = await app.owner.post(`/security/sessions/${UID}/revoke`, reason);
  assert.equal(auditFailed.body.revoked, true);
  assert.equal(auditFailed.body.status, 'partial');
  assert.equal(auditFailed.body.auditRecorded, false);
  assert.match(auditFailed.body.hint, /audited/);
});
