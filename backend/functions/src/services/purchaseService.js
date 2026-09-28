const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { getAccountState, initializeUserDocSafe } = require('./questionService');

/**
 * Spends one compatibility-report entitlement.
 *
 * Entitlements are one-time and consumable: one $9.99 purchase, or one completed
 * 30-day streak, grants exactly one report. Subscription status is deliberately not
 * consulted — Pro grants none (see the removal note in `constants.js`), so a
 * subscriber and a free user spend from the same single balance.
 *
 * "Consumable" applies to the *entitlement to generate*, not to the document. Once a
 * report exists it is permanent: re-opening or re-downloading it never comes back
 * through this function, never re-charges, and never regenerates the text. Nothing
 * here expires, because nothing here renews.
 */
/*
 * `options.coupleId` (used by /report-writing): the spend and the couple's unlock are
 * one transaction. If `users/{uid}/compatibilityUnlocks/{coupleId}` already exists nothing
 * is consumed and `{ consumed: false, alreadyUnlocked: true }` is returned; otherwise a
 * successful spend also writes that unlock document, so a retry after a failed generation
 * finds the couple unlocked and never spends a second allowance on the same couple.
 * Without `coupleId` the behaviour is exactly as before.
 */
async function consumeCompatibilityReport(uid, options = {}) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const coupleId = options && typeof options.coupleId === 'string' && options.coupleId ? options.coupleId : null;
  const unlockRef = coupleId ? userRef.collection('compatibilityUnlocks').doc(coupleId) : null;

  return db.runTransaction(async (transaction) => {
    // Read the unlock first: every read must precede initializeUserDocSafe's writes.
    if (unlockRef) {
      const unlock = await transaction.get(unlockRef);
      if (unlock.exists) return { consumed: false, alreadyUnlocked: true, account: null };
    }
    const userData = await initializeUserDocSafe(transaction, userRef);

    // Granted by purchase or by the 30-day streak milestone. `isPremium` is not a
    // term in this sum: a Pro subscription confers no reports.
    const granted = Math.max(0, Number(userData.compatibilityReportsRemaining || 0));
    const used = Math.max(0, Number(userData.compatibilityUsed || 0));

    const remaining = granted - used;

    if (remaining > 0) {
      transaction.update(userRef, {
        compatibilityUsed: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp()
      });
      if (unlockRef) {
        transaction.set(unlockRef, { unlockedAt: FieldValue.serverTimestamp() });
      }
      return { consumed: true, account: null };
    }

    return { consumed: false, account: userData };
  }).then(async (result) => {
    if (result.consumed || result.alreadyUnlocked) {
       // Return fresh state
       result.account = await getAccountState(uid);
    }
    return result;
  });
}

/**
 * Grants one compatibility-report entitlement outside the store.
 *
 * The only non-purchase source is the 30-day streak milestone. Idempotent on
 * `idempotencyKey` via the same per-user `ledger` subcollection the question and
 * purchase grants use, which is what stops a replayed claim — a retried request, a
 * reinstall, a user who clears storage and re-syncs — from minting free reports.
 *
 * Writes `amount: 0` to the ledger because the unit here is a report, not questions.
 * The ledger row exists for the idempotency key, not for accounting a balance.
 */
async function grantCompatibilityReport(uid, reason, idempotencyKey) {
  if (!idempotencyKey) {
    throw new Error('grantCompatibilityReport requires an idempotencyKey');
  }

  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const ledgerRef = userRef.collection('ledger').doc(idempotencyKey);

  const granted = await db.runTransaction(async (t) => {
    const existing = await t.get(ledgerRef);
    if (existing.exists) return false;

    // initializeUserDocSafe both creates the doc if this is the user's first write
    // and returns its data, so the increment below cannot target a missing document.
    await initializeUserDocSafe(t, userRef);

    t.update(userRef, {
      compatibilityReportsRemaining: FieldValue.increment(1),
      updatedAt: FieldValue.serverTimestamp()
    });
    t.set(ledgerRef, {
      type: 'grant',
      amount: 0,
      reason,
      createdAt: FieldValue.serverTimestamp(),
      idempotencyKey
    });
    return true;
  });

  return granted;
}

module.exports = {
  consumeCompatibilityReport,
  grantCompatibilityReport
};
