const test = require('node:test');
const assert = require('node:assert/strict');

process.env.BACKEND_API_KEY = 'test-key';
const life = require('./lifecycleService');

const DAY = 86400000;
// 9:30 am in India (UTC+5:30) is 04:00 UTC.
const at9 = new Date('2026-12-03T04:00:00Z');
const user = (over = {}) => ({ uid: 'u1', email: 'a@example.com', name: 'Adarsh Rao', tzOffsetMinutes: 330, ...over });

test('birthday is due in the reader\'s 9 am hour on their birthday, once a year', () => {
  assert.equal(life.dueFor(user({ birthDate: '1998-12-03' }), at9), 'birthday');
  assert.equal(life.dueFor(user({ birthDate: '1998-12-03' }), new Date('2026-12-03T06:00:00Z')), null, 'not at 11:30');
  assert.equal(life.dueFor(user({ birthDate: '1998-12-03', lifecycle: { birthdayYear: 2026 } }), at9), null);
  assert.equal(life.dueFor(user({ birthDate: '1998-12-04' }), at9), null);
});

test('three days before the birthday, a birthday-week push is due, once', () => {
  assert.equal(life.dueFor(user({ birthDate: '1998-12-06' }), at9), 'birthdayWeek');
  assert.equal(life.dueFor(user({ birthDate: '1998-12-06', lifecycle: { birthdayWeekYear: 2026 } }), at9), null);
  assert.match(life.birthdayWeekPush('Adarsh', 'Sunday').title, /Adarsh, your birthday is Sunday/);
});

test('come-back steps follow the absence, each once, and reset when the reader returns', () => {
  const last = at9.getTime() - 12 * DAY;
  assert.equal(life.dueFor(user({ lastActiveAt: at9.getTime() - 2 * DAY }), at9), null);
  assert.equal(life.dueFor(user({ lastActiveAt: at9.getTime() - 6 * DAY }), at9), 'comeback5');
  assert.equal(life.dueFor(user({ lastActiveAt: last }), at9), 'comeback10');
  assert.equal(life.dueFor(user({ lastActiveAt: last, lifecycle: { comeback10: last } }), at9), 'comeback5');
  assert.equal(life.dueFor(user({ lastActiveAt: last, lifecycle: { comeback10: last, comeback5: last } }), at9), null);
  assert.equal(life.dueFor(user({ lastActiveAt: at9.getTime() - 40 * DAY }), at9), 'comeback30');
});

test('one lifecycle message a day, nothing for deleted or blocked accounts', () => {
  const away = { lastActiveAt: at9.getTime() - 6 * DAY };
  assert.equal(life.dueFor(user({ ...away, lifecycle: { lastDay: '2026-12-03' } }), at9), null);
  assert.equal(life.dueFor(user({ ...away, status: 'deleted' }), at9), null);
  assert.equal(life.dueFor(user({ ...away, blocked: true }), at9), null);
});

test('marketing emails respect the unsubscribe; the report email does not need it', () => {
  assert.equal(life.marketingAllowed(user()), true);
  assert.equal(life.marketingAllowed(user({ weeklyEmail: { enabled: false } })), false);
  const mail = life.reportEmail(user({ weeklyEmail: { enabled: false } }), { title: 'Your 2027', filename: 'Your 2027', pdfBase64: 'JVBERi0x' });
  assert.equal(mail.attachments[0].filename, 'Your 2027.pdf');
  assert.match(mail.subject, /Your 2027/);
});

test('emails are personal, escaped and never say AI', () => {
  const mails = [
    life.welcomeEmail(user({ name: '<b>Adarsh</b>', birthDate: '1998-12-03' })),
    life.birthdayEmail(user({ birthDate: '1998-12-03' }), at9),
    life.comebackEmail(user(), 'comeback10', at9),
    life.comebackEmail(user(), 'comeback30', at9),
  ];
  assert.match(mails[0].subject, /Welcome to Orbitara/);
  assert.ok(!mails[0].html.includes('<b>Adarsh</b>'));
  assert.match(mails[1].subject, /Happy birthday, Adarsh/);
  assert.match(mails[1].html, /Your year ahead/);
  for (const m of mails) {
    assert.ok(!/\bAI\b/.test(m.html + m.text + m.subject));
    assert.equal(m.headers['List-Unsubscribe-Post'], 'List-Unsubscribe=One-Click');
  }
});

test('the welcome goes only to new accounts, once', async () => {
  const sent = [];
  const send = async (m) => sent.push(m);
  const now = Date.now();
  assert.equal(await life.maybeWelcome(null, user(), now - 1000, { now, send }), true);
  assert.equal(await life.maybeWelcome(user(), user({ name: 'X' }), now - 1000, { now, send }), false, 'email already there');
  assert.equal(await life.maybeWelcome(null, user({ lifecycle: { welcomeSentAt: 1 } }), now - 1000, { now, send }), false);
  assert.equal(await life.maybeWelcome(null, user(), now - 5 * DAY, { now, send }), false, 'old account');
  assert.equal(await life.maybeWelcome(null, { uid: 'u2' }, now, { now, send }), false, 'no email');
  assert.equal(sent.length, 1);
});
