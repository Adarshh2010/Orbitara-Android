const test = require('node:test');
const assert = require('node:assert/strict');

const { installFirestoreFake, freshRequire } = require('./testFirestore');
const { STARTING_QUESTIONS, STARTING_CREDITS, COMPATIBILITY_PRODUCT, NATAL_CHART_PRODUCT } = require('../constants');

/**
 * The paths that decide whether a person receives what they paid for.
 *
 * Everything else in this backend's test suite is a pure function: prices, margins,
 * milestone tables. Those are worth asserting, but none of them touches the code that
 * actually grants an entitlement. Before this file, the following could all be true at
 * once with a green suite: a replayed RevenueCat webhook mints a second compatibility
 * report; a cancelled subscriber stays marked Pro; a report is spent without being
 * granted. Each is a refund, a support ticket, or a chargeback.
 *
 * These run against `testFirestore`, which reproduces the two Firestore behaviours this
 * code depends on — `update()` fails on a missing document, and reads must precede
 * writes in a transaction. See that file for why a permissive fake would be worse than
 * no fake at all.
 */

const UID = 'user_under_test';
const USER = `users/${UID}`;
const LEDGER = `${USER}/ledger`;

/**
 * Installs a fresh in-memory database and re-requires the services against it.
 *
 * Bottom-up order is required: `questionService` captures `getFirestore` at import time,
 * and both services below capture `questionService`. Re-requiring in this order hands all
 * three the database this test just created rather than the previous test's.
 */
function harness(seed) {
  const fake = installFirestoreFake(seed);
  freshRequire('./questionService');
  const purchases = freshRequire('./purchaseService');
  const subscriptions = freshRequire('./subscriptionService');
  return { fake, purchases, subscriptions };
}

/** An account that already exists and has already been welcomed. */
function existingAccount(extra = {}) {
  return {
    [USER]: {
      questions: STARTING_QUESTIONS,
      isPremium: false,
      compatibilityReportsRemaining: 0,
      compatibilityUsed: 0,
      ...extra,
    },
    [`${LEDGER}/initial_grant`]: { type: 'grant', amount: STARTING_QUESTIONS, reason: 'WELCOME' },
  };
}
/**
 * Runs `fn` with `global.fetch` answering as RevenueCat.
 *
 * The service reads the secret from the environment and calls the live API. Both are
 * replaced here and restored in `finally`, so a failing assertion cannot leak a stubbed
 * `fetch` into the rest of the file.
 */
async function withRevenueCat(subscriber, fn, { ok = true, status = 200 } = {}) {
  const realFetch = global.fetch;
  const hadSecret = Object.prototype.hasOwnProperty.call(process.env, 'REVENUECAT_SECRET_KEY');
  const realSecret = process.env.REVENUECAT_SECRET_KEY;
  process.env.REVENUECAT_SECRET_KEY = 'test_secret_key';

  let calls = 0;
  global.fetch = async () => {
    calls += 1;
    return { ok, status, json: async () => ({ subscriber }) };
  };

  try {
    return await fn(() => calls);
  } finally {
    global.fetch = realFetch;
    if (hadSecret) process.env.REVENUECAT_SECRET_KEY = realSecret;
    else delete process.env.REVENUECAT_SECRET_KEY;
  }
}

const inDays = (n) => new Date(Date.now() + n * 86_400_000).toISOString();

// ── The fake is load-bearing, so prove it bites ───────────────────────────────

test('the test database rejects update() on a missing document, as Firestore does', async () => {
  // Without this, "granting creates the document first" is an untestable claim: a
  // permissive fake would pass whether or not initializeUserDocSafe was ever called.
  const { fake } = harness({});
  const { getFirestore, FieldValue } = require('firebase-admin/firestore');

  await assert.rejects(
    () => getFirestore().runTransaction(async (t) => {
      t.update(getFirestore().collection('users').doc('ghost'), { credits: FieldValue.increment(1) });
    }),
    /NOT_FOUND/,
  );
  assert.equal(fake.exists('users/ghost'), false);
});
// ── Granting a compatibility report ───────────────────────────────────────────

test('granting a report to a brand-new account creates the document first', async () => {
  const { fake, purchases } = harness({});

  const granted = await purchases.grantCompatibilityReport(UID, 'STREAK_30', `streak_report_${UID}_30`);

  assert.equal(granted, true);
  const user = fake.read(USER);
  assert.equal(user.compatibilityReportsRemaining, 1);
  assert.equal(user.questions, STARTING_QUESTIONS, 'the welcome balance is still granted on first write');
  assert.ok(fake.exists(`${LEDGER}/streak_report_${UID}_30`), 'the idempotency row must be written');
  assert.ok(fake.exists(`${LEDGER}/initial_grant`), 'and the welcome marker, or a later repair mints questions again');
});

test('replaying the same grant key is a no-op, so a retried claim cannot mint a second report', async () => {
  // The realistic replays: a request the client retried after a timeout, a reinstall
  // re-syncing, or RevenueCat delivering the same webhook twice. All arrive with the
  // same deterministic key, and all must land on one report.
  const key = `streak_report_${UID}_days_30_2026-09-05`;
  const { fake, purchases } = harness(existingAccount());

  assert.equal(await purchases.grantCompatibilityReport(UID, 'STREAK_30', key), true);
  assert.equal(await purchases.grantCompatibilityReport(UID, 'STREAK_30', key), false);
  assert.equal(await purchases.grantCompatibilityReport(UID, 'STREAK_30', key), false);

  assert.equal(fake.read(USER).compatibilityReportsRemaining, 1);
});

test('distinct grant keys are distinct grants', async () => {
  const { fake, purchases } = harness(existingAccount());

  await purchases.grantCompatibilityReport(UID, 'STREAK_30', 'streak_2026-09-05');
  await purchases.grantCompatibilityReport(UID, 'PURCHASE', 'purchase_txn_9001');

  assert.equal(fake.read(USER).compatibilityReportsRemaining, 2);
});

test('a grant without an idempotency key is refused rather than written', async () => {
  const { fake, purchases } = harness(existingAccount());

  await assert.rejects(() => purchases.grantCompatibilityReport(UID, 'STREAK_30', ''), /idempotencyKey/);
  await assert.rejects(() => purchases.grantCompatibilityReport(UID, 'STREAK_30'), /idempotencyKey/);

  assert.equal(fake.stats.writes, 0, 'an unkeyed grant must not reach the database at all');
});
// ── Spending a compatibility report ───────────────────────────────────────────

test('spending a granted report consumes exactly one', async () => {
  const { fake, purchases } = harness(existingAccount({ compatibilityReportsRemaining: 1 }));

  const result = await purchases.consumeCompatibilityReport(UID);

  assert.equal(result.consumed, true);
  assert.equal(fake.read(USER).compatibilityUsed, 1);
  assert.equal(fake.read(USER).compatibilityReportsRemaining, 1,
    'the granted count is a running total; spending increments `used` rather than decrementing it');
  assert.ok(result.account, 'a successful spend returns fresh account state for the client');
});

test('a report cannot be spent twice, and the refusal writes nothing', async () => {
  const { fake, purchases } = harness(existingAccount({ compatibilityReportsRemaining: 1 }));

  assert.equal((await purchases.consumeCompatibilityReport(UID)).consumed, true);
  const writesAfterSpend = fake.stats.writes;

  const second = await purchases.consumeCompatibilityReport(UID);

  assert.equal(second.consumed, false);
  assert.equal(fake.read(USER).compatibilityUsed, 1);
  assert.equal(fake.stats.writes, writesAfterSpend,
    'a refused spend must be side-effect free — a write here is a silently burned entitlement');
});

test('two entitlements buy two reports and no more', async () => {
  const { purchases } = harness(existingAccount({ compatibilityReportsRemaining: 2 }));

  assert.equal((await purchases.consumeCompatibilityReport(UID)).consumed, true);
  assert.equal((await purchases.consumeCompatibilityReport(UID)).consumed, true);
  assert.equal((await purchases.consumeCompatibilityReport(UID)).consumed, false);
});

test('a Pro subscriber with no entitlement is refused like anyone else', async () => {
  // Pro confers zero reports by construction (see the removal note in constants.js).
  // If this ever passes, the $9.99 SKU has been made unsellable again by a cheaper
  // subscription that includes what it sells.
  const { purchases } = harness(existingAccount({
    isPremium: true,
    premiumPlan: 'annual',
    premiumExpiresAtMs: Date.now() + 86_400_000,
    compatibilityReportsRemaining: 0,
  }));

  assert.equal((await purchases.consumeCompatibilityReport(UID)).consumed, false);
});
// ── The RevenueCat webhook: subscription state ─────────────────────────────────

test('an active subscription is recorded with the plan its budget is derived from', async () => {
  const { fake, subscriptions } = harness(existingAccount());
  const expires = inDays(300);

  await withRevenueCat(
    { entitlements: { pro: { expires_date: expires, product_identifier: 'orbitara_pro_annual:annual-base' } } },
    () => subscriptions.reconcileRevenueCatUser(UID),
  );

  const user = fake.read(USER);
  assert.equal(user.isPremium, true);
  assert.equal(user.premiumProductId, 'orbitara_pro_annual', 'the base-plan suffix must be stripped');
  assert.equal(user.premiumPlan, 'annual',
    'pricing.monthlyBudgetForPlan reads this; an empty plan budgets an annual subscriber as monthly');
  assert.equal(user.premiumExpiresAtMs, Date.parse(expires));
});

test('an expired entitlement revokes Pro and clears the plan', async () => {
  const { fake, subscriptions } = harness(existingAccount({ isPremium: true, premiumPlan: 'weekly' }));

  await withRevenueCat(
    { entitlements: { pro: { expires_date: inDays(-1), product_identifier: 'orbitara_pro_weekly' } } },
    () => subscriptions.reconcileRevenueCatUser(UID),
  );

  const user = fake.read(USER);
  assert.equal(user.isPremium, false, 'a lapsed subscriber must lose access on the next reconcile');
  assert.equal(user.premiumPlan, '', 'a stale plan would keep funding a premium budget for a free user');
  assert.equal(user.premiumProductId, 'orbitara_pro_weekly', 'what they had is still worth recording');
});

test('an entitlement with no expiry is treated as active, not as expired at epoch', async () => {
  // Lifetime grants and sandbox testers arrive without `expires_date`. Reading a missing
  // date as 0 and comparing against now would revoke both.
  const { fake, subscriptions } = harness(existingAccount());

  await withRevenueCat(
    { entitlements: { pro: { product_identifier: 'orbitara_pro_monthly' } } },
    () => subscriptions.reconcileRevenueCatUser(UID),
  );

  assert.equal(fake.read(USER).isPremium, true);
  assert.equal(fake.read(USER).premiumExpiresAtMs, 0);
  assert.equal(fake.read(USER).premiumPlan, 'monthly');
});
test('a subscriber is never topped up with questions, on any reconcile', async () => {
  // The v2 invariant at the integration level: Pro is unmetered, so there is no billing
  // period to grant against. `subscriptionQuestionGrantFor` asserts the same thing as a
  // pure function, but only this reaches the write path that used to hand out 6048.
  const { fake, subscriptions } = harness(existingAccount());
  const subscriber = { entitlements: { pro: { expires_date: inDays(30), product_identifier: 'orbitara_pro_annual' } } };

  await withRevenueCat(subscriber, async () => {
    await subscriptions.reconcileRevenueCatUser(UID);
    await subscriptions.reconcileRevenueCatUser(UID);
  });

  assert.equal(fake.read(USER).questions, STARTING_QUESTIONS);
  assert.equal(fake.paths().filter((p) => p.startsWith(LEDGER)).length, 1,
    'only the welcome row should exist — any second ledger row is a period grant that should not exist');
});

test('a subscriber with no premium entitlement is left as a free user', async () => {
  const { fake, subscriptions } = harness(existingAccount());

  await withRevenueCat({ entitlements: {} }, () => subscriptions.reconcileRevenueCatUser(UID));

  assert.equal(fake.read(USER).isPremium, false);
  assert.equal(fake.read(USER).premiumProductId, '');
  assert.equal(fake.read(USER).questions, STARTING_QUESTIONS);
});

test('the premium entitlement id list is configurable, and the default still matches', async () => {
  // Renaming the entitlement in the RevenueCat dashboard without setting this variable
  // silently unsubscribes every paying user on the next reconcile, so both halves matter.
  const original = process.env.PREMIUM_ENTITLEMENT_ID;
  process.env.PREMIUM_ENTITLEMENT_ID = 'orbitara_pro_entitlement';
  try {
    const { fake, subscriptions } = harness(existingAccount());
    await withRevenueCat(
      { entitlements: { orbitara_pro_entitlement: { expires_date: inDays(7), product_identifier: 'orbitara_pro_weekly' } } },
      () => subscriptions.reconcileRevenueCatUser(UID),
    );
    assert.equal(fake.read(USER).isPremium, true);
    assert.equal(fake.read(USER).premiumPlan, 'weekly');
  } finally {
    if (original === undefined) delete process.env.PREMIUM_ENTITLEMENT_ID;
    else process.env.PREMIUM_ENTITLEMENT_ID = original;
  }

  const { fake, subscriptions } = harness(existingAccount());
  await withRevenueCat(
    { entitlements: { 'Astrocat Pro': { expires_date: inDays(7), product_identifier: 'orbitara_pro_weekly' } } },
    () => subscriptions.reconcileRevenueCatUser(UID),
  );
  assert.equal(fake.read(USER).isPremium, true, 'the shipped default entitlement id must keep working');
});
// ── The RevenueCat webhook: one-time purchases ─────────────────────────────────

test('a purchased report is granted once, however many times the webhook is delivered', async () => {
  // RevenueCat retries a webhook until it gets a 2xx, and the daily reconciliation job
  // replays the same subscriber payload again. Both must be worth one report.
  const { fake, subscriptions } = harness(existingAccount());
  const subscriber = {
    entitlements: {},
    non_subscriptions: {
      [COMPATIBILITY_PRODUCT]: [{ id: 'txn_A1', purchase_date: '2026-09-01T10:00:00Z' }],
    },
  };

  await withRevenueCat(subscriber, async () => {
    await subscriptions.reconcileRevenueCatUser(UID);
    await subscriptions.reconcileRevenueCatUser(UID);
    await subscriptions.reconcileRevenueCatUser(UID);
  });

  assert.equal(fake.read(USER).compatibilityReportsRemaining, 1);
  assert.ok(fake.exists(`${LEDGER}/purchase_${COMPATIBILITY_PRODUCT}_txn_A1`));
});

test('two separate report purchases are two reports', async () => {
  const { fake, subscriptions } = harness(existingAccount());

  await withRevenueCat(
    {
      entitlements: {},
      non_subscriptions: {
        [COMPATIBILITY_PRODUCT]: [{ id: 'txn_A1' }, { id: 'txn_B2' }],
      },
    },
    () => subscriptions.reconcileRevenueCatUser(UID),
  );

  assert.equal(fake.read(USER).compatibilityReportsRemaining, 2);
});

test('a credit pack pays out with its questions, once per transaction', async () => {
  const { fake, subscriptions } = harness(existingAccount());

  await withRevenueCat(
    { entitlements: {}, non_subscriptions: { credits_100: [{ id: 'txn_C3' }] } },
    async () => {
      await subscriptions.reconcileRevenueCatUser(UID);
      await subscriptions.reconcileRevenueCatUser(UID);
    },
  );

  assert.equal(fake.read(USER).questions, STARTING_QUESTIONS + 4,
    'the 100-question pack pays 4 questions, granted exactly once');
});

test('exact question purchase confirmation accepts both verified identifiers after the wallet is spent', async () => {
  const { fake, subscriptions } = harness(existingAccount());
  const { spendQuestionsOnce } = require('./questionService');
  const productId = 'credits_100';
  const confirm = (id, product = productId) => subscriptions.reconcileRevenueCatUser(UID,
    subscriptions.parseQuestionPurchase({ productId: product, transactionIds: [id] }));

  await withRevenueCat({ non_subscriptions: { [productId]: [{ id: 'receipt', store_transaction_id: 'store-receipt' }] } }, async () => {
    assert.deepEqual(await confirm('receipt'), { questionPurchaseConfirmed: true });
    assert.equal(await spendQuestionsOnce(UID, STARTING_QUESTIONS + 4, 'Ask', 'test_spend'), 'spent');
    assert.deepEqual(await confirm('store-receipt'), { questionPurchaseConfirmed: true });
    assert.deepEqual(await confirm('unrelated'), { questionPurchaseConfirmed: false });
    assert.deepEqual(await confirm('receipt', 'credits_300'), { questionPurchaseConfirmed: false });
    assert.equal(fake.read(USER).questions, 0);
    await subscriptions.revokeRefundedPurchase(UID, { type: 'CANCELLATION', product_id: productId, transaction_id: 'store-receipt' });
    assert.deepEqual(await confirm('receipt'), { questionPurchaseConfirmed: false });
  });
});

test('exact question purchase probes accept only known products and bounded receipt IDs', () => {
  const { subscriptions } = harness(existingAccount());
  const parse = (transactionIds, productId = 'credits_100') => subscriptions.parseQuestionPurchase({ productId, transactionIds });
  assert.equal(parse(['receipt'], 'unknown'), null);
  assert.equal(parse([]), null);
  assert.equal(parse(Array(33).fill('receipt')), null);
  assert.equal(parse(['é'.repeat(129)]), null);
  assert.equal(parse([123]), null);
  assert.equal(parse(['   ']), null);
  assert.deepEqual(parse(['receipt', 'receipt']).transactionIds, new Set(['receipt']));
});
test('a purchase entry with no usable transaction id is skipped, not granted blind', async () => {
  // Without an id there is nothing to build an idempotency key from, so granting would
  // hand out one report per reconcile, for ever.
  const { fake, subscriptions } = harness(existingAccount());

  await withRevenueCat(
    { entitlements: {}, non_subscriptions: { [COMPATIBILITY_PRODUCT]: [{}] } },
    () => subscriptions.reconcileRevenueCatUser(UID),
  );

  assert.equal(fake.read(USER).compatibilityReportsRemaining, 0);
});

test('a lifetime natal-chart entitlement unlocks the chart', async () => {
  const { fake, subscriptions } = harness(existingAccount());

  await withRevenueCat(
    { entitlements: { natal_chart_lifetime: { product_identifier: NATAL_CHART_PRODUCT } } },
    () => subscriptions.reconcileRevenueCatUser(UID),
  );

  assert.equal(fake.read(USER).natalChartUnlocked, true);
  assert.equal(fake.read(USER).isPremium, false, 'a one-time chart unlock is not a subscription');
});

// ── Misconfiguration and upstream failure ──────────────────────────────────────

test('a missing RevenueCat key fails the reconcile instead of downgrading the user', async () => {
  // The webhook turns this into a 500 and RevenueCat retries. The alternative — treating
  // an unreachable API as "no entitlements" — would revoke Pro from every paying user the
  // moment a key rotated.
  const { fake, subscriptions } = harness(existingAccount({ isPremium: true, premiumPlan: 'annual' }));
  const original = process.env.REVENUECAT_SECRET_KEY;
  delete process.env.REVENUECAT_SECRET_KEY;
  try {
    await assert.rejects(() => subscriptions.reconcileRevenueCatUser(UID), /not configured/);
  } finally {
    if (original !== undefined) process.env.REVENUECAT_SECRET_KEY = original;
  }

  assert.equal(fake.read(USER).isPremium, true, 'entitlements must survive a configuration failure');
  assert.equal(fake.stats.writes, 0);
});

test('an upstream error fails loudly and writes nothing', async () => {
  const { fake, subscriptions } = harness(existingAccount({ isPremium: true }));

  await withRevenueCat({}, async () => {
    await assert.rejects(() => subscriptions.reconcileRevenueCatUser(UID), /verification failed \(503\)/);
  }, { ok: false, status: 503 });

  assert.equal(fake.read(USER).isPremium, true);
  assert.equal(fake.stats.writes, 0);
});
