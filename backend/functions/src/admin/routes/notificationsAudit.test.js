const test = require('node:test');
const assert = require('node:assert/strict');
const { boot } = require('./a2TestHarness');

function offsetForHour(hour) {
  const now = new Date();
  let offset = hour * 60 - now.getUTCHours() * 60 - now.getUTCMinutes();
  while (offset < -720) offset += 1440;
  while (offset > 840) offset -= 1440;
  return offset;
}

test('the observed 78-target campaign with 54 missing tokens and 24 quiet-hour skips is Not sent, never Sent', async (t) => {
  const seed = {};
  for (let i = 0; i < 54; i++) seed[`users/no_token_${i}`] = { status: 'active' };
  for (let i = 0; i < 24; i++) seed[`users/quiet_${i}`] = { status: 'active', fcmToken: `test-token-${i}`, tzOffsetMinutes: offsetForHour(1) };
  const app = await boot(seed);
  t.after(() => app.close());
  const create = await app.owner.post('/notifications/campaigns', {
    name: 'Isolated zero-send regression', title: 'Test', body: 'Test', audience: { preset: 'all' }, schedule: { type: 'now' },
  });
  assert.equal(create.status, 201);
  const send = await app.owner.post(`/notifications/campaigns/${create.body.id}/send`, { reason: 'Verify all-skipped campaign reporting' });
  assert.equal(send.status, 200, send.raw);
  assert.equal(send.body.status, 'not_sent');
  assert.equal(send.body.stats.targeted, 78);
  assert.equal(send.body.stats.sent, 0);
  assert.equal(send.body.stats.noToken, 54);
  assert.equal(send.body.stats.skippedQuietHours, 24);
  assert.equal(app.fake.paths().filter((p) => p.startsWith('notification_deliveries/')).length, 0);
  const campaign = (await app.owner.get('/notifications/campaigns')).body.items[0];
  assert.equal(campaign.status, 'not_sent');
  assert.match(campaign.deliveryNote, /No push was accepted/);
});

test('legacy zero-send campaigns are corrected on read without a resend or data rewrite', async (t) => {
  const app = await boot({ 'notification_campaigns/old': { name: 'Earlier campaign', status: 'sent', s_targeted: 78, s_noToken: 54, s_skippedQuietHours: 24 } });
  t.after(() => app.close());
  const rows = (await app.owner.get('/notifications/campaigns')).body.items;
  assert.equal(rows[0].status, 'not_sent');
  assert.equal(app.fake.read('notification_campaigns/old').status, 'sent');
  assert.equal(app.fake.paths().some((p) => p.startsWith('notification_deliveries/')), false);
});

test('audience preview separates matched accounts, registered devices and eligibility under the selected frequency cap', async (t) => {
  const seed = {
    'users/empty': { status: 'active' },
    'users/quiet': { fcmToken: 'test-quiet', tzOffsetMinutes: offsetForHour(1) },
    'users/ready': { fcmToken: 'test-ready', tzOffsetMinutes: offsetForHour(12) },
    'users/capped': { fcmToken: 'test-cap', tzOffsetMinutes: offsetForHour(12), lastCampaignAtMs: Date.now() - 2 * 3600000 },
  };
  const app = await boot(seed);
  t.after(() => app.close());
  const preview = (await app.owner.post('/notifications/audience/preview', { audience: { preset: 'all' }, frequencyCapHours: 24 })).body;
  assert.equal(preview.count, 4);
  assert.equal(preview.withPushToken, 3);
  assert.equal(preview.withoutToken, 1);
  assert.equal(preview.quietHours, 1);
  assert.equal(preview.frequencyCapped, 1);
  assert.equal(preview.eligibleNow, 1);
  const shorter = (await app.owner.post('/notifications/audience/preview', { audience: { preset: 'all' }, frequencyCapHours: 1 })).body;
  assert.equal(shorter.eligibleNow, 2);
  assert.equal((await app.owner.post('/notifications/audience/preview', { frequencyCapHours: -1 })).status, 400);
});
