const test = require('node:test');
const assert = require('node:assert/strict');
const { activeProSubscription } = require('./subscriptionService');

test('an active Pro subscription counts even without an entitlement', () => {
  const now = Date.parse('2026-10-01T00:00:00Z');
  const sub = activeProSubscription({
    'orbitara_pro_monthly:monthly': { expires_date: '2026-10-20T00:00:00Z' },
    orbitara_questions_4_: { expires_date: '2027-01-01T00:00:00Z' },
  }, now);
  assert.equal(sub.product_identifier, 'orbitara_pro_monthly:monthly');
});

test('expired, refunded and non-Pro subscriptions do not', () => {
  const now = Date.parse('2026-10-01T00:00:00Z');
  assert.equal(activeProSubscription({
    orbitara_pro_weekly: { expires_date: '2026-09-01T00:00:00Z' },
    orbitara_pro_annual: { expires_date: '2027-09-01T00:00:00Z', refunded_at: '2026-09-02T00:00:00Z' },
    something_else: { expires_date: '2027-09-01T00:00:00Z' },
  }, now), undefined);
  assert.equal(activeProSubscription(null, now), undefined);
});
