const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account } = require('./a2TestHarness');

test('user search sees beyond 2000 accounts and every name-prefix page, with stable ties', async (t) => {
  const seed = {};
  for (let i = 0; i < 2105; i++) seed[`users/u${String(i).padStart(5, '0')}`] = { name: i < 75 ? `mAyA ${i}` : `Other ${i}`, email: `PERSON${i}@Example.com`, createdAt: new Date('2026-01-01'), country: i === 2104 ? 'in' : 'US' };
  const api = await boot(seed); t.after(api.close);
  const last = await api.owner.get('/users?country=IN');
  assert.equal(last.body.total, 1);
  assert.equal(last.body.items[0].uid, 'u02104');
  const first = await api.owner.get('/users?q=MAYA&field=name&limit=50');
  assert.equal(first.body.total, 75);
  assert.equal(first.body.items.length, 50);
  assert.ok(first.body.nextCursor);
  const next = await api.owner.get(`/users?q=MAYA&field=name&limit=50&cursor=${encodeURIComponent(first.body.nextCursor)}`);
  assert.equal(next.body.items.length, 25);
  assert.equal(new Set([...first.body.items, ...next.body.items].map((u) => u.uid)).size, 75);
  assert.equal(next.body.nextCursor, null);
  const email = await api.owner.get('/users?q=person2104%40example.com&field=email');
  assert.equal(email.body.items[0].uid, 'u02104');
});

test('trial filters use unexpired trial evidence and actual app access, while invalid filters are rejected', async (t) => {
  const api = await boot({ ...account('trial', { isPremium: true }), ...account('paid', { isPremium: true }), ...account('expired', { isPremium: true }), ...account('not_active'),
    'subscriptions/trial': { status: 'trial', expiresAtMs: Date.now() + 86400000 },
    'subscriptions/expired': { status: 'trial', expiresAtMs: Date.now() - 1000 },
    'subscriptions/not_active': { status: 'trial', expiresAtMs: Date.now() + 86400000 },
  }); t.after(api.close);
  const trial = await api.owner.get('/users?subscription=trial');
  assert.deepEqual(trial.body.items.map((u) => u.uid), ['trial']);
  assert.equal(trial.body.items[0].subscription, 'trial');
  const pro = await api.owner.get('/users?subscription=pro');
  assert.ok(!pro.body.items.some((u) => u.uid === 'trial'));
  for (const query of ['signupFrom=2026-02-30', 'signupFrom=2099-01-01', 'signupFrom=2026-10-02&signupTo=2026-10-01', 'status=typo', 'subscription=typo', 'sort=typo', 'field=typo', 'country=IND']) {
    assert.equal((await api.owner.get(`/users?${query}`)).status, 400, query);
  }
});
