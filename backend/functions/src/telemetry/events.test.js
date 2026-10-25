const test = require('node:test');
const assert = require('node:assert/strict');

const { bootApp } = require('./testKit');

test('reading feedback keeps only categorical metadata and aggregates real events', async (t) => {
  const app = await bootApp();
  t.after(app.close);
  const response = await app.call('POST', '/events', { token: 'uid:reader', body: { events: [
    { id: 'start-01', name: 'reading_started', props: { reading_kind: 'chart', answer: 'Private prose' } },
    { id: 'start-01', name: 'reading_started', props: { reading_kind: 'chart' } },
    { name: 'reading_completed', props: { reading_kind: 'chart' } },
    { name: 'reading_feedback', props: { reading_kind: 'chart', helpful: true, question: 'Private question', birthDate: '1990-01-01' } },
    { name: 'reading_feedback', props: { reading_kind: 'match', helpful: 'yes' } },
    { name: 'reading_started', props: { reading_kind: 'a private title' } },
  ] } });
  assert.equal(response.status, 200);
  assert.equal(response.body.accepted, 3);
  assert.equal(response.body.dropped, 2);
  assert.equal(response.body.duplicates, 1);
  const today = new Date().toISOString().slice(0, 10);
  const day = app.fake.read(`analytics_daily/${today}`);
  assert.deepEqual(day.readings.chart, { started: 1, completed: 1, helpful: 1 });
  const timeline = app.fake.paths().filter((p) => p.startsWith('users/reader/events/')).map((p) => app.fake.read(p));
  assert.equal(timeline.length, 3);
  assert.ok(timeline.every((e) => !JSON.stringify(e.props).includes('Private')));
});

/** POST /events end to end: auth chain, validation, aggregates, dedupe across requests. */

test('POST /events requires a user token and validates the body', async (t) => {
  const app = await bootApp();
  t.after(app.close);
  assert.equal((await app.call('POST', '/events', { body: { events: [{ name: 'session_start' }] } })).status, 401);
  assert.equal((await app.call('POST', '/events', { token: 'uid:u1', body: { events: [] } })).status, 400);
  const tooMany = Array.from({ length: 51 }, () => ({ name: 'session_start' }));
  assert.equal((await app.call('POST', '/events', { token: 'uid:u1', body: { events: tooMany } })).status, 400);
});

test('POST /events updates the user, daily aggregates, cohorts and timeline, once per user', async (t) => {
  const now = Date.now();
  const app = await bootApp({}, { creationTimes: { u1: new Date(now - 3600_000).toUTCString() } });
  t.after(app.close);
  const today = new Date(now).toISOString().slice(0, 10);
  const body = {
    events: [
      { name: 'first_open', at: new Date(now - 1000).toISOString() },
      { name: 'paywall_viewed', at: new Date(now - 500).toISOString(), props: { placement: 'pro', birthDate: '1990-01-01' } },
      { name: 'notification_opened' },
      { name: 'not_an_event' },
    ],
    context: { country: 'IN', appVersion: '1.4.2', platform: 'android', source: 'organic', device: 'Pixel 8' },
  };
  const first = await app.call('POST', '/events', { token: 'uid:u1', body });
  assert.equal(first.status, 200);
  assert.deepEqual(first.body, { ok: true, accepted: 3, dropped: 1, duplicates: 0 });

  const second = await app.call('POST', '/events', { token: 'uid:u1', body });
  assert.equal(second.status, 200);

  const user = app.fake.read('users/u1');
  assert.ok(user.signupAt instanceof Date);
  assert.equal(user.signupAtSource, 'auth');
  assert.equal(user.country, 'IN');
  assert.equal(user.appVersion, '1.4.2');
  assert.ok(user.funnel.first_open && user.funnel.paywall_viewed && user.funnel.signup);
  assert.equal(user.notifStats.opened, 2);
  assert.equal(user.activeDays[today], true);

  const day = app.fake.read(`analytics_daily/${today}`);
  assert.equal(day.dau, 1, 'second request same day does not add a daily active');
  assert.equal(day.newUsers, 1);
  assert.equal(day.funnel.first_open, 1, 'first-time counted once');
  assert.equal(day.funnel.paywall_viewed, 1);
  assert.equal(day.events.first_open, 2, 'raw event counts keep every event');
  assert.equal(day.dims.appVersion['1%2E4%2E2'].first_open, 1);
  assert.equal(app.fake.read(`cohorts/${today}`).size, 1);

  const timeline = app.fake.paths().filter((p) => p.startsWith('users/u1/events/')).map((p) => app.fake.read(p));
  assert.equal(timeline.length, 6);
  assert.ok(timeline.every((e) => !JSON.stringify(e.props).includes('1990')), 'birth data never stored');
});
