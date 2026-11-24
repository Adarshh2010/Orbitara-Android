const test = require('node:test');
const assert = require('node:assert/strict');

process.env.BACKEND_API_KEY = 'test-key';
const svc = require('./weeklyEmailService');
const sky = require('./weeklySky');

const WEEK = '2027-W02';
const user = (over = {}) => ({ uid: 'u1', email: 'reader@example.com', name: 'Asha Rao', country: 'US', ...over });

test('week ids are Monday-based and stable across a week', () => {
  assert.equal(svc.weekId(new Date('2027-01-10T13:00:00Z')), '2027-W01');
  assert.equal(svc.weekId(new Date('2027-01-17T20:00:00Z')), '2027-W02');
  assert.equal(svc.weekId(new Date('2027-01-11T00:00:00Z')), svc.weekId(new Date('2027-01-17T23:00:00Z')));
});

test('eligibility: reachable readers only, never twice in one week', () => {
  assert.equal(svc.isEligible(user(), WEEK), true);
  assert.equal(svc.isEligible(user({ email: '' }), WEEK), false);
  assert.equal(svc.isEligible(user({ email: 'not-an-email' }), WEEK), false);
  assert.equal(svc.isEligible(user({ status: 'deleted' }), WEEK), false);
  assert.equal(svc.isEligible(user({ deletedAt: 123 }), WEEK), false);
  assert.equal(svc.isEligible(user({ blocked: true }), WEEK), false);
  assert.equal(svc.isEligible(user({ weeklyEmail: { enabled: false } }), WEEK), false);
  assert.equal(svc.isEligible(user({ weeklyEmail: { lastWeek: WEEK } }), WEEK), false);
  assert.equal(svc.isEligible(user({ weeklyEmail: { lastWeek: '2027-W01' } }), WEEK), true);
  assert.equal(svc.isEligible(user({ weeklyEmail: { bounced: true } }), WEEK), false);
});

test('eligibility: EU, UK and Swiss readers need to have turned it on', () => {
  for (const country of ['DE', 'FR', 'GB', 'IE', 'CH', 'NO']) {
    assert.equal(svc.isEligible(user({ country }), WEEK), false, country);
    assert.equal(svc.isEligible(user({ country, weeklyEmail: { enabled: true } }), WEEK), true, country);
  }
  for (const country of ['US', 'CA', 'AU', 'NZ', '']) {
    assert.equal(svc.isEligible(user({ country }), WEEK), true, country || 'unknown');
  }
});

test('unsubscribe tokens verify for their own uid only', () => {
  const t = svc.unsubscribeToken('u1');
  assert.equal(svc.verifyToken('u1', t), true);
  assert.equal(svc.verifyToken('u2', t), false);
  assert.equal(svc.verifyToken('u1', `${t}x`), false);
  assert.equal(svc.verifyToken('', t), false);
  assert.match(svc.unsubscribeUrl('u1'), /^https:\/\/us-central1-astrocat-22bb8\.cloudfunctions\.net\/api\/email\/unsubscribe\?u=u1&t=/);
});

test('the email carries one-click unsubscribe, a greeting and no unescaped names', () => {
  const mail = svc.composeEmail(user({ name: '<b>Asha</b> Rao', weeklyEmail: { risingSign: 4 } }), { from: new Date('2027-01-10T13:00:00Z') });
  assert.deepEqual(mail.to, ['reader@example.com']);
  assert.match(mail.subject, /^Your week: /);
  assert.equal(mail.headers['List-Unsubscribe-Post'], 'List-Unsubscribe=One-Click');
  assert.match(mail.headers['List-Unsubscribe'], /^<https:\/\/us-central1-astrocat-22bb8\.cloudfunctions\.net\/api\/email\/unsubscribe/);
  assert.ok(!mail.html.includes('<b>Asha'));
  assert.match(mail.text, /Unsubscribe: https:/);
  assert.ok(!/\bAI\b/.test(mail.html + mail.text), 'never says AI');
});

test('without a rising sign the email asks for the birth time', () => {
  const mail = svc.composeEmail(user(), { from: new Date('2027-01-10T13:00:00Z') });
  assert.match(mail.text, /birth time/);
});

test('the week finds the New Moon of 7 January 2027 and names the house', () => {
  const w = sky.week({ risingSign: 0, from: new Date('2027-01-03T13:00:00Z') });
  const newMoon = w.items.find((it) => it.kind === 'new_moon');
  assert.ok(newMoon, 'new moon in the week');
  assert.equal(newMoon.on.toISOString().slice(0, 10), '2027-01-07');
  assert.match(newMoon.title, /^New Moon in your \d+(st|nd|rd|th) house$/);
  assert.ok(w.practice.length > 0);
  assert.ok(w.prompt.endsWith('?'));
});

test('a week always has lines, a practice and a prompt', () => {
  for (let d = 0; d < 60; d += 7) {
    const w = sky.week({ risingSign: 3, from: new Date(Date.UTC(2027, 1, 1 + d)) });
    assert.ok(w.lines.length > 0);
    assert.ok(w.practice);
    assert.ok(w.prompt.endsWith('?'));
  }
});

test('prefs keep only valid signs and booleans', async () => {
  const writes = [];
  const db = {
    collection: () => ({ doc: () => ({ get: async () => ({ exists: true }), update: async (p) => writes.push(p) }) }),
  };
  await svc.savePrefs('u1', { enabled: true, sunSign: 3, risingSign: 14, tzOffsetMinutes: 330, country: 'us' }, { db });
  assert.equal(writes.length, 1);
  assert.equal(writes[0]['weeklyEmail.enabled'], true);
  assert.equal(writes[0]['weeklyEmail.sunSign'], 3);
  assert.ok(!('weeklyEmail.risingSign' in writes[0]));
  assert.equal(writes[0].tzOffsetMinutes, 330);
  assert.equal(writes[0].country, 'US');
  const none = await svc.savePrefs('u1', { enabled: 'yes' }, { db });
  assert.equal(none.saved, false);
});

test('a run sends each eligible reader once and marks the week', async () => {
  const users = {
    a: { email: 'a@example.com', country: 'US' },
    b: { email: 'b@example.com', country: 'DE' },
    c: { email: 'c@example.com', country: 'CA', weeklyEmail: { enabled: false } },
    d: { email: 'd@example.com', country: 'AU', weeklyEmail: { lastWeek: svc.weekId(new Date('2027-01-10T13:00:00Z')) } },
  };
  const state = {};
  const updates = {};
  const db = {
    collection(name) {
      if (name === 'system_state') return { doc: () => ({ get: async () => ({ exists: !!state.c, data: () => state.c }), set: async (v) => { state.c = { ...(state.c || {}), ...v }; } }) };
      const q = {
        _after: '',
        orderBy() { return q; },
        limit() { return q; },
        startAfter(id) { q._after = id; return q; },
        async get() {
          const ids = Object.keys(users).sort().filter((id) => id > q._after);
          const docs = ids.map((id) => ({ id, data: () => users[id] }));
          return { empty: docs.length === 0, docs, size: docs.length };
        },
        doc: (id) => ({ id }),
      };
      return q;
    },
    batch() {
      const ops = [];
      return { update: (ref, p) => ops.push([ref.id, p]), commit: async () => ops.forEach(([id, p]) => { updates[id] = p; }) };
    },
  };
  const sent = [];
  const res = await svc.runWeeklyEmail({ now: new Date('2027-01-10T13:00:00Z'), db, send: async (m) => { sent.push(...m); } });
  assert.deepEqual(sent.map((m) => m.to[0]), ['a@example.com']);
  assert.equal(res.sent, 1);
  assert.equal(res.done, true);
  assert.equal(updates.a['weeklyEmail.lastWeek'], res.week);
  const again = await svc.runWeeklyEmail({ now: new Date('2027-01-10T14:00:00Z'), db, send: async () => { throw new Error('should not send'); } });
  assert.equal(again.sent, 0);
});

test('the email covers Monday to Saturday, one card per day', () => {
  const plan = sky.days({ risingSign: 4, from: new Date('2026-11-29T13:00:00Z'), tzOffsetMinutes: 330 });
  assert.deepEqual(plan.days.map((d) => d.weekday), ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday']);
  assert.equal(plan.days[0].date.getUTCDate(), 30);
  const mail = svc.composeEmail(user({ weeklyEmail: { risingSign: 4 }, tzOffsetMinutes: 330 }), { from: new Date('2026-11-29T13:00:00Z') });
  for (const d of ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday']) assert.match(mail.html, new RegExp(d));
  assert.match(mail.html, /Good for/);
  assert.ok(!mail.html.includes('✨'));
});

test('a birth date alone gives the Sun sign, houses from it and a birthday line', () => {
  const mail = svc.composeEmail(user({ birthDate: '1996-12-02' }), { from: new Date('2026-11-29T13:00:00Z') });
  assert.match(mail.html, /your Sun sign/);
  assert.match(mail.html, /house/);
  assert.match(mail.text, /birthday/);
  assert.match(mail.text, /birth time/);
});
