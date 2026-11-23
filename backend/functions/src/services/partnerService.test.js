const test = require('node:test');
const assert = require('node:assert/strict');

const { installFirestoreFake, freshRequire } = require('./testFirestore');
const { STARTING_QUESTIONS, PARTNER_CHANGE_PRODUCT } = require('../constants');

const UID = 'partner_user';
const USER = `users/${UID}`;
const DAY = 24 * 60 * 60 * 1000;
const NOW = Date.UTC(2026, 8, 20, 12, 0, 0);

function harness(extra = {}) {
  const fake = installFirestoreFake({
    [USER]: { questions: STARTING_QUESTIONS, isPremium: false, ...extra },
    [`${USER}/ledger/initial_grant`]: { type: 'grant', amount: STARTING_QUESTIONS, reason: 'WELCOME' },
  });
  freshRequire('./questionService');
  const partners = freshRequire('./partnerService');
  const subscriptions = freshRequire('./subscriptionService');
  return { fake, partners, subscriptions };
}

const ANA = { name: 'Ana', day: 3, month: 4, year: 1995 };
const BEN = { name: 'Ben', day: 12, month: 11, year: 1993 };
const CAL = { name: 'Cal', day: 1, month: 1, year: 2000 };
const DEV = { name: 'Dev', day: 29, month: 2, year: 2000 };

test('validation accepts a real date and a 1-40 character name', () => {
  const { partners } = harness();
  const ok = partners.validatePartnerInput({ name: '  Ana  Maria ', day: '3', month: 4, year: 1995 }, NOW);
  assert.deepEqual(ok, { ok: true, value: { name: 'Ana Maria', day: 3, month: 4, year: 1995, birthTime: '', birthPlace: '' } });
  assert.equal(partners.validatePartnerInput({ ...DEV }, NOW).ok, true, '29 Feb in a leap year');
});

test('validation refuses impossible dates, out-of-range years and bad names', () => {
  const { partners } = harness();
  const bad = [
    { name: 'A', day: 29, month: 2, year: 2001 },
    { name: 'A', day: 31, month: 4, year: 1990 },
    { name: 'A', day: 1, month: 13, year: 1990 },
    { name: 'A', day: 1, month: 1, year: 1899 },
    { name: 'A', day: 1, month: 1, year: 2027 },
    { name: 'A', day: 30, month: 12, year: 2026 },
    { name: '', day: 1, month: 1, year: 1990 },
    { name: '   ', day: 1, month: 1, year: 1990 },
    { name: 'x'.repeat(41), day: 1, month: 1, year: 1990 },
    { name: 42, day: 1, month: 1, year: 1990 },
    { name: 'A', day: 1.5, month: 1, year: 1990 },
    null,
  ];
  for (const b of bad) {
    assert.equal(partners.validatePartnerInput(b, NOW).ok, false, JSON.stringify(b));
  }
  assert.equal(partners.validatePartnerInput({ name: 'x'.repeat(40), day: 1, month: 1, year: 1990 }, NOW).ok, true);
});

test('the first person is always allowed and does not count as a change', async () => {
  const { fake, partners } = harness();
  const r = await partners.setPartner(UID, ANA, NOW);
  assert.equal(r.ok, true);
  assert.equal(r.changed, false);
  assert.equal(r.changesLeft, 2);
  assert.equal(fake.read(USER).partner.name, 'Ana');
  assert.deepEqual(fake.read(USER).partnerChanges, []);
});

test('the first person is allowed even for an account without a document yet', async () => {
  const fake = installFirestoreFake({});
  freshRequire('./questionService');
  const partners = freshRequire('./partnerService');
  const r = await partners.setPartner('brand_new', ANA, NOW);
  assert.equal(r.ok, true);
  assert.equal(fake.read('users/brand_new').partner.name, 'Ana');
});

test('an offline first save fills an empty account once without using a change', async () => {
  const { fake, partners } = harness();
  const initial = await partners.setPartner(UID, ANA, NOW, { onlyIfEmpty: true });
  const retry = await partners.setPartner(UID, ANA, NOW + DAY, { onlyIfEmpty: true });
  assert.equal(retry.partner.name, 'Ana');
  assert.equal(retry.partner.setAt, initial.partner.setAt);
  assert.deepEqual(fake.read(USER).partnerChanges, []);
});

test('an offline first save keeps a person another device saved after the read', async () => {
  const { fake, partners } = harness({ partnerChangeCredits: 1 });
  assert.equal((await partners.getPartnerState(UID, NOW)).partner, null);
  await partners.setPartner(UID, { ...BEN, birthTime: '06:40' }, NOW);
  const restored = await partners.setPartner(UID, ANA, NOW + 1000, { onlyIfEmpty: true });
  assert.equal(restored.ok, true);
  assert.equal(restored.partner.name, 'Ben');
  assert.equal(restored.partner.birthTime, '06:40');
  assert.equal(restored.credits, 1);
  assert.equal(restored.changesLeft, 2);
  assert.deepEqual(fake.read(USER).partnerChanges, []);
});

test('saving the same person again is never a change', async () => {
  const { fake, partners } = harness();
  await partners.setPartner(UID, ANA, NOW);
  const r = await partners.setPartner(UID, { ...ANA, name: ' ana ' }, NOW + DAY);
  assert.equal(r.ok, true);
  assert.equal(r.changed, false);
  assert.equal(r.changesLeft, 2);
  assert.deepEqual(fake.read(USER).partnerChanges, []);
});

test('two changes are free in 15 days, the third is refused with the next free time', async () => {
  const { fake, partners } = harness();
  await partners.setPartner(UID, ANA, NOW);
  const one = await partners.setPartner(UID, BEN, NOW + 1 * DAY);
  assert.equal(one.ok, true);
  assert.equal(one.changed, true);
  assert.equal(one.changesLeft, 1);
  const two = await partners.setPartner(UID, CAL, NOW + 2 * DAY);
  assert.equal(two.ok, true);
  assert.equal(two.changesLeft, 0);
  assert.equal(two.nextFreeChangeAt, NOW + 1 * DAY + partners.WINDOW_MS);

  const three = await partners.setPartner(UID, DEV, NOW + 3 * DAY);
  assert.equal(three.ok, false);
  assert.equal(three.error, 'change_limit');
  assert.equal(three.nextFreeChangeAt, NOW + 1 * DAY + partners.WINDOW_MS);
  assert.equal(fake.read(USER).partner.name, 'Cal', 'a refused change leaves the person alone');
});

test('re-saving the current person still works when the limit is reached', async () => {
  const { partners } = harness();
  await partners.setPartner(UID, ANA, NOW);
  await partners.setPartner(UID, BEN, NOW + DAY);
  await partners.setPartner(UID, CAL, NOW + 2 * DAY);
  const same = await partners.setPartner(UID, CAL, NOW + 3 * DAY);
  assert.equal(same.ok, true);
  assert.equal(same.changed, false);
});

test('the window is rolling: a change older than 15 days frees a slot', async () => {
  const { partners } = harness({
    partner: { ...CAL, setAt: NOW - 10 * DAY },
    partnerChanges: [NOW - 16 * DAY, NOW - 10 * DAY],
  });
  const r = await partners.setPartner(UID, DEV, NOW);
  assert.equal(r.ok, true);
  assert.equal(r.usedCredit, false);
  assert.equal(r.changesLeft, 0);
  assert.equal(r.nextFreeChangeAt, NOW - 10 * DAY + partners.WINDOW_MS);
});

test('with no free change left, a bought credit is spent once', async () => {
  const { fake, partners } = harness({
    partner: { ...CAL, setAt: NOW - DAY },
    partnerChanges: [NOW - 2 * DAY, NOW - DAY],
    partnerChangeCredits: 1,
  });
  const r = await partners.setPartner(UID, DEV, NOW);
  assert.equal(r.ok, true);
  assert.equal(r.usedCredit, true);
  assert.equal(r.credits, 0);
  assert.equal(fake.read(USER).partnerChangeCredits, 0);
  assert.equal(fake.read(USER).partner.name, 'Dev');

  const again = await partners.setPartner(UID, ANA, NOW + 60 * 1000);
  assert.equal(again.ok, false);
  assert.equal(again.error, 'change_limit');
});

test('GET state reports the person, changes left, next free time and credits', async () => {
  const { partners } = harness({
    partner: { ...BEN, setAt: NOW - DAY },
    partnerChanges: [NOW - 3 * DAY, NOW - DAY, NOW - 40 * DAY],
    partnerChangeCredits: 2,
  });
  const s = await partners.getPartnerState(UID, NOW);
  assert.equal(s.partner.name, 'Ben');
  assert.equal(s.partner.year, 1993);
  assert.equal(s.changesLeft, 0);
  assert.equal(s.nextFreeChangeAt, NOW - 3 * DAY + partners.WINDOW_MS);
  assert.equal(s.credits, 2);

  const empty = await (async () => {
    const h = harness();
    return h.partners.getPartnerState(UID, NOW);
  })();
  assert.deepEqual(empty, { partner: null, changesLeft: 2, nextFreeChangeAt: null, credits: 0 });
});

test('a partner-change purchase grants one credit, once per transaction', async () => {
  const { fake, subscriptions } = harness({ compatibilityReportsRemaining: 0, compatibilityUsed: 0 });
  const realFetch = global.fetch;
  const hadSecret = Object.prototype.hasOwnProperty.call(process.env, 'REVENUECAT_SECRET_KEY');
  const realSecret = process.env.REVENUECAT_SECRET_KEY;
  process.env.REVENUECAT_SECRET_KEY = 'test_secret_key';
  global.fetch = async () => ({
    ok: true,
    status: 200,
    json: async () => ({
      subscriber: {
        entitlements: {},
        non_subscriptions: {
          [`${PARTNER_CHANGE_PRODUCT}:base`]: [{ id: 'txn_P1' }, { id: 'txn_P2' }],
        },
      },
    }),
  });
  try {
    await subscriptions.reconcileRevenueCatUser(UID);
    await subscriptions.reconcileRevenueCatUser(UID);
  } finally {
    global.fetch = realFetch;
    if (hadSecret) process.env.REVENUECAT_SECRET_KEY = realSecret;
    else delete process.env.REVENUECAT_SECRET_KEY;
  }
  assert.equal(fake.read(USER).partnerChangeCredits, 2);
  assert.equal(fake.read(USER).compatibilityReportsRemaining, 0, 'not a compatibility report');
  assert.ok(fake.exists(`${USER}/ledger/purchase_${PARTNER_CHANGE_PRODUCT}_txn_P1`));
});

test('birth time and place are optional, kept when valid and dropped when not', () => {
  const { partners } = harness();
  const full = partners.validatePartnerInput({ name: 'Sam', day: 3, month: 4, year: 1995, birthTime: '06:40', birthPlace: ' London,  United Kingdom ' }, NOW);
  assert.equal(full.value.birthTime, '06:40');
  assert.equal(full.value.birthPlace, 'London, United Kingdom');
  const odd = partners.validatePartnerInput({ name: 'Sam', day: 3, month: 4, year: 1995, birthTime: '6:40pm', birthPlace: 42 }, NOW);
  assert.equal(odd.ok, true);
  assert.equal(odd.value.birthTime, '');
  assert.equal(odd.value.birthPlace, '');
});

test('adding a birth time and place to the same person is not a change', () => {
  const { partners } = harness();
  assert.equal(partners.samePerson({ name: 'Sam', day: 3, month: 4, year: 1995 }, { name: 'sam', day: 3, month: 4, year: 1995, birthTime: '06:40', birthPlace: 'London' }), true);
});
