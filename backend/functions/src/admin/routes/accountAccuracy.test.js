const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account, adminDoc } = require('./a2TestHarness');
const UID = 'accuracy_reader';
const reason = { reason: 'Verify account records for a support request' };

test('lifetime account totals include all pages, exclude trials/tests, and keep unknown money unknown', async (t) => {
  const seed = account(UID);
  for (let i = 0; i < 625; i++) {
    seed[`payment_events/${String(i).padStart(5, '0')}`] = { uid: UID, type: 'RENEWAL', status: 'renewal', amountUsd: 2, atMs: Date.now(), environment: 'PRODUCTION' };
    seed[`report_jobs/${String(i).padStart(28, '0')}`] = { uid: UID, type: 'natal', status: 'delivered', createdAtMs: Date.now() };
  }
  seed['payment_events/refund'] = { uid: UID, type: 'CANCELLATION', status: 'refunded', amountUsd: 5, atMs: Date.now() };
  seed['payment_events/sandbox'] = { uid: UID, type: 'RENEWAL', status: 'renewal', amountUsd: 100, atMs: Date.now(), environment: 'SANDBOX' };
  seed['payment_events/trial'] = { uid: UID, type: 'INITIAL_PURCHASE', status: 'trial', amountUsd: 10, isTrial: true, atMs: Date.now() };
  const api = await boot(seed); t.after(api.close);
  const res = await api.owner.get(`/users/${UID}`);
  assert.equal(res.status, 200, res.raw);
  assert.equal(res.body.behavior.reportsGenerated, 625);
  assert.equal(res.body.monetization.revenueUsd, 1245);
  assert.equal(res.body.monetization.purchaseCount, 625);
  assert.equal(res.body.monetization.paymentEventCount, 628);
  await api.fake.db.doc('payment_events/unknown').set({ uid: UID, type: 'RENEWAL', status: 'renewal', amount: 99, currency: 'INR', amountUsd: null });
  const unknown = await api.owner.get(`/users/${UID}`);
  assert.equal(unknown.body.monetization.revenueUsd, null);
  assert.equal(unknown.body.monetization.knownRevenueUsd, 1245);
  assert.match(unknown.body.monetization.revenueHint, /lack a USD amount/);
});

test('failed account, support, timeline, and reveal reads never become successful empty data', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const original = api.fake.db.collection;
  t.mock.method(api.fake.db, 'collection', (name) => {
    if (name === 'payment_events') throw new Error('Read unavailable');
    return original(name);
  });
  for (const route of [`/users/${UID}`, `/support/diagnose/${UID}`, `/users/${UID}/timeline`]) {
    const res = await api.owner.get(route);
    assert.equal(res.status, 503, `${route}: ${res.raw}`);
    assert.equal(res.body.checks, undefined);
    assert.equal(res.body.monetization, undefined);
  }
  t.mock.restoreAll();
  t.mock.method(api.fake.db, 'collection', (name) => {
    const col = original(name);
    if (name !== 'users') return col;
    return { ...col, doc: (id) => {
      const ref = col.doc(id);
      return { ...ref, collection: (child) => {
        if (child === 'backups') throw new Error('Profile read unavailable');
        return ref.collection(child);
      } };
    } };
  });
  const reveal = await api.owner.post(`/users/${UID}/reveal`, reason);
  assert.equal(reveal.status, 503);
  assert.equal(reveal.body.birthDate, undefined);
});

test('notification diagnosis uses device acknowledgement, not Firebase acceptance or token age as proof', async (t) => {
  const api = await boot(account(UID)); t.after(api.close);
  const { checkNotifications, checkReportFailure, checkPaidReportMissing, checkPro } = require('./support');
  const user = { fcmToken: 'fixture', lastTokenUpdate: new Date(Date.now() - 90 * 86400000) };
  assert.equal(checkNotifications(user, [{ status: 'sent', delivered: false }]).verdict, 'unknown');
  assert.equal(checkNotifications(user, [{ status: 'pending', delivered: false }]).verdict, 'unknown');
  assert.equal(checkNotifications(user, [{ status: 'failed', error: 'messaging/invalid-registration-token' }]).verdict, 'problem');
  assert.equal(checkNotifications(user, [{ status: 'sent', delivered: true }]).verdict, 'ok');
  assert.equal(checkReportFailure([{ type: 'natal', reportId: 'one', status: 'failed', updatedAtMs: 1 }, { type: 'natal', reportId: 'two', status: 'delivered', updatedAtMs: 2 }]).verdict, 'problem');
  const purchase = { productId: 'orbitara_compatibility_report', type: 'NON_RENEWING_PURCHASE', status: 'completed' };
  assert.equal(checkPaidReportMissing({ compatibilityReportsRemaining: 1 }, [purchase], [{ type: 'compatibility', status: 'delivered', paid: false, request: { mode: 'preview' } }]).verdict, 'problem');
  assert.equal(checkPro({ isPremium: false }, [{ productId: 'orbitara_pro_weekly', type: 'INITIAL_PURCHASE', status: 'completed' }], null).verdict, 'unknown', 'a purchase without an expiry is not proof of current paid access');
});

test('paged exports include records beyond 500, missing journal parents, all versions, legacy data and permitted private records', async (t) => {
  const seed = { ...account(UID),
    [`users/${UID}/backups/latest`]: { nested: { profile_birthDate: '1990-08-01', birthPlace: 'Pune' }, birthFingerprint: '1990-08-01|06:45|pune', encoded: JSON.stringify({ birthDate: '1990-08-01', safe: 'kept' }) },
    [`users/${UID}/journal/missing/versions/old/chunks/0`]: { text: 'Older journal text' },
    [`users/${UID}/journal/missing/versions/new/chunks/0`]: { text: 'Newer journal text' },
    [`users/${UID}/futureCollection/new/subtree/value`]: { survivesDiscovery: true },
    [`users/${UID}/ledger/ask_response`]: { reason: 'ASK', response: 'Private returned answer' },
    'ask_logs/private': { uid: UID, atMs: Date.now(), question: 'Private question', answer: 'Private returned answer' },
    'report_sources/inputs': { uid: UID, expireAt: new Date(Date.now() + 86400000), facts: { birthDate: '1990-08-01' } },
    [`wallets/${UID}`]: { credits: 7 },
    [`notification_copy/${UID}_2026-10-30`]: { body: 'Legacy daily copy' },
    'payment_events/other': { uid: 'someone_else', amountUsd: 999 },
  };
  for (let i = 0; i < 605; i++) seed[`users/${UID}/ledger/${String(i).padStart(5, '0')}`] = { amount: 1, reason: 'TEST' };
  for (let i = 0; i < 50; i++) {
    seed[`users/${UID}/unicode/\ue000${String(i).padStart(3, '0')}`] = { group: 'bmp' };
    seed[`users/${UID}/unicode/𐀀${String(i).padStart(3, '0')}`] = { group: 'supplementary' };
  }
  const api = await boot(seed); t.after(api.close);
  let cursor; const records = []; let pages = 0;
  do {
    const res = await api.owner.post(`/users/${UID}/export`, { ...reason, paged: true, includeBirthData: true, includeAskData: true, ...(cursor ? { cursor } : {}) });
    assert.equal(res.status, 200, res.raw);
    assert.ok(res.body.records.length <= 50);
    records.push(...res.body.records); cursor = res.body.nextCursor; pages++;
    assert.equal(res.body.complete, !cursor);
    assert.ok(pages < 30);
  } while (cursor);
  assert.ok(pages > 10);
  assert.equal(records.filter((r) => r.path.startsWith(`users/${UID}/ledger/`)).length, 607);
  assert.ok(records.some((r) => r.path.endsWith('/versions/old/chunks/0')));
  assert.ok(records.some((r) => r.path.endsWith('/versions/new/chunks/0')));
  assert.ok(records.some((r) => r.data.survivesDiscovery));
  assert.equal(records.filter((r) => r.path.startsWith(`users/${UID}/unicode/`)).length, 100);
  assert.ok(records.some((r) => r.path === 'ask_logs/private'));
  assert.ok(records.some((r) => r.path === `wallets/${UID}`));
  assert.ok(records.some((r) => r.data.body === 'Legacy daily copy'));
  assert.ok(!records.some((r) => r.path === 'payment_events/other'));
  const scoped = await api.owner.post(`/users/${UID}/export`, reason);
  assert.equal(scoped.status, 200);
  assert.ok(!scoped.raw.includes('1990-08-01') && !scoped.raw.includes('Pune'));
  assert.ok(!scoped.raw.includes('Private returned answer') && !scoped.raw.includes('Private question'));
  assert.equal(scoped.body.data.complete, true);
});

test('export permissions, cursor account ownership, and read failures cannot be bypassed', async (t) => {
  const api = await boot({ ...account(UID), ...account('other'),
    ...adminDoc('narrow@example.com', 'super_admin', { permissions: ['users.read', 'users.export'] }),
    'payment_events/other': { uid: 'other', amountUsd: 999 },
    'payment_events/other/children/secret': { secret: 'not permitted' },
  }); t.after(api.close);
  assert.equal((await api.as('narrow@example.com').post(`/users/${UID}/export`, { ...reason, includeBirthData: true })).status, 403);
  assert.equal((await api.as('narrow@example.com').post(`/users/${UID}/export`, { ...reason, includeAskData: true })).status, 403);
  const scope = { includeBirthData: false, includeAskData: false, includeAiTelemetry: true };
  for (const frame of [{ t: 'doc', p: 'users/other' }, { t: 'doc', p: 'payment_events/other' }, { t: 'col', p: 'payment_events/other/children' }, { t: 'query', key: 'ask_logs' }]) {
    const payload = Buffer.from(JSON.stringify({ uid: UID, scope, startedAtMs: Date.now(), frames: [frame] })).toString('base64url');
    const signature = require('node:crypto').createHmac('sha256', process.env.BACKEND_API_KEY).update(`account-export-v2|${payload}`).digest('base64url');
    const cursor = `${payload}.${signature}`;
    const denied = await api.owner.post(`/users/${UID}/export`, { ...reason, paged: true, cursor });
    assert.equal(denied.status, 400, denied.raw);
    assert.ok(!denied.raw.includes('not permitted'));
  }
  const unsigned = Buffer.from(JSON.stringify({ uid: UID, scope, startedAtMs: Date.now(), frames: [] })).toString('base64url');
  assert.equal((await api.owner.post(`/users/${UID}/export`, { ...reason, paged: true, cursor: unsigned })).status, 400);
  const original = api.fake.db.collection;
  t.mock.method(api.fake.db, 'collection', (name) => { if (name === 'payment_events') throw new Error('Unavailable'); return original(name); });
  const failed = await api.owner.post(`/users/${UID}/export`, reason);
  assert.equal(failed.status, 503);
  assert.equal(failed.body.data, undefined, 'no partial export is labelled complete');
});
