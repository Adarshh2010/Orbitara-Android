const { getFirestore, FieldValue } = require('firebase-admin/firestore');

/**
 * Ensures user document exists with initial state.
 * @param {FirebaseFirestore.Transaction} transaction 
 * @param {FirebaseFirestore.DocumentReference} userRef 
 */
async function initializeUserDocSafe(transaction, userRef) {
  const doc = await transaction.get(userRef);
  const { STARTING_CREDITS } = require('../constants');
  const initialGrantRef = userRef.collection('ledger').doc('initial_grant');

  if (!doc.exists) {
    // MIGRATION LOGIC: Check old wallets/entitlements collections
    const db = getFirestore();
    const oldWalletDoc = await transaction.get(db.collection('wallets').doc(userRef.id));
    const oldEntitlementDoc = await transaction.get(db.collection('entitlements').doc(userRef.id));
    
    let creditsToSet = STARTING_CREDITS;
    let isPremium = false;
    let natalChartUnlocked = false;
    let compatibilityReportsRemaining = 0;
    let compatibilityUsed = 0;
    let premiumExpiresAtMs = 0;
    let premiumProductId = null;
    let adRewardDate = null;
    let adRewardCount = 0;

    if (oldWalletDoc.exists) {
       const wData = oldWalletDoc.data();
       if (Number.isFinite(wData.credits)) creditsToSet = wData.credits;
       if (Number.isFinite(wData.compatibilityCredits)) compatibilityReportsRemaining = wData.compatibilityCredits;
       if (Number.isFinite(wData.compatibilityUsed)) compatibilityUsed = wData.compatibilityUsed;
       if (wData.adRewardDate) adRewardDate = wData.adRewardDate;
       if (Number.isFinite(wData.adRewardCount)) adRewardCount = wData.adRewardCount;
    }

    if (oldEntitlementDoc.exists) {
       const eData = oldEntitlementDoc.data();
       isPremium = Boolean(eData.isPro);
       natalChartUnlocked = Boolean(eData.natalChartUnlocked);
       if (Number.isFinite(eData.premiumExpiresAtMs)) premiumExpiresAtMs = eData.premiumExpiresAtMs;
       if (eData.premiumProductId) premiumProductId = eData.premiumProductId;
    }

    // Older app versions began new wallets at 100 credits. Migrating that value verbatim
    // meant a person's first authenticated session could permanently miss part of the
    // advertised 150-credit welcome balance. Preserve every higher legacy balance, but never
    // initialize a migrated account below the current welcome amount.
    creditsToSet = Math.max(creditsToSet, STARTING_CREDITS);

    const newUserData = {
      credits: creditsToSet,
      isPremium,
      premiumExpiresAtMs,
      premiumProductId,
      natalChartUnlocked,
      compatibilityReportsRemaining,
      compatibilityUsed,
      adRewardDate,
      adRewardCount,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    };

    transaction.set(userRef, newUserData, { merge: true });
    
    // Every initialized account gets the same idempotency marker, including legacy migrations.
    // Without it, a later repair cannot tell a missing welcome grant from already-spent credit.
    transaction.set(initialGrantRef, {
        type: 'grant',
        amount: STARTING_CREDITS,
        reason: 'WELCOME',
        createdAt: FieldValue.serverTimestamp(),
        idempotencyKey: 'initial_grant'
    });
    
    return newUserData;
  }
  const existingData = doc.data();
  const initialGrant = await transaction.get(initialGrantRef);
  if (initialGrant.exists) return existingData;

  // One-time repair for accounts created by versions that did not persist the welcome ledger.
  // Only the missing amount is applied, so retrying is harmless and balances above 150 remain
  // untouched. The transaction writes the marker and balance together.
  const currentCredits = Number.isFinite(existingData.credits) ? existingData.credits : 0;
  const repairedCredits = Math.max(currentCredits, STARTING_CREDITS);
  const repairAmount = repairedCredits - currentCredits;

  if (repairAmount > 0) {
    transaction.update(userRef, {
      credits: repairedCredits,
      updatedAt: FieldValue.serverTimestamp(),
    });
  }
  transaction.set(initialGrantRef, {
    type: 'grant',
    amount: repairAmount,
    reason: 'WELCOME_REPAIR',
    createdAt: FieldValue.serverTimestamp(),
    idempotencyKey: 'initial_grant',
  });

  return { ...existingData, credits: repairedCredits };
}

/**
 * Spends a specific amount of credits idempotently.
 * 
 * @param {string} uid The user ID
 * @param {number} amount Amount to subtract
 * @param {string} reason Reason for spending
 * @param {string} idempotencyKey Unique key to prevent double spending
 * @returns {Promise<boolean>} True if successfully spent, false if insufficient credits
 */
async function spendCredits(uid, amount, reason, idempotencyKey) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const ledgerRef = userRef.collection('ledger').doc(idempotencyKey);

  return db.runTransaction(async (transaction) => {
    const ledgerDoc = await transaction.get(ledgerRef);
    if (ledgerDoc.exists) {
      // Already spent exactly this request. Consider it successful to avoid client hanging
      // if it was a network retry, but we don't double-charge.
      return true; 
    }

    const userData = await initializeUserDocSafe(transaction, userRef);
    const currentCredits = Number(userData.credits || 0);

    if (currentCredits < amount) {
      return false; // Insufficient credits
    }

    transaction.update(userRef, {
      credits: FieldValue.increment(-amount),
      updatedAt: FieldValue.serverTimestamp()
    });

    transaction.set(ledgerRef, {
      type: 'spend',
      amount: -amount,
      reason,
      createdAt: FieldValue.serverTimestamp(),
      idempotencyKey
    });

    return true;
  });
}

/**
 * Grants a specific amount of credits idempotently.
 * 
 * @param {string} uid The user ID
 * @param {number} amount Amount to add
 * @param {string} reason Reason for granting
 * @param {string} idempotencyKey Unique key to prevent double granting
 */
async function grantCredits(uid, amount, reason, idempotencyKey) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const ledgerRef = userRef.collection('ledger').doc(idempotencyKey);

  return db.runTransaction(async (transaction) => {
    const ledgerDoc = await transaction.get(ledgerRef);
    if (ledgerDoc.exists) {
      // Already granted
      return; 
    }

    await initializeUserDocSafe(transaction, userRef);

    transaction.update(userRef, {
      credits: FieldValue.increment(amount),
      updatedAt: FieldValue.serverTimestamp()
    });

    transaction.set(ledgerRef, {
      type: 'grant',
      amount: amount,
      reason,
      createdAt: FieldValue.serverTimestamp(),
      idempotencyKey
    });
  });
}

/**
 * Returns today's date in IST for daily limit bucketing.
 * Must match the same function in adRewardService.js.
 */
function currentDateId() {
  const d = new Date();
  const istOffset = 5.5 * 60 * 60 * 1000;
  const istTime = new Date(d.getTime() + istOffset);
  return istTime.toISOString().split('T')[0];
}

/**
 * Reads the canonical account state, including computed fields the client needs.
 */
async function getAccountState(uid) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const { MAX_REWARDED_ADS_PER_DAY } = require('../constants');
  
  return db.runTransaction(async (transaction) => {
    const data = await initializeUserDocSafe(transaction, userRef);

    // Compute adsRemainingToday from the stored reward counter.
    const today = currentDateId();
    const usedToday = data.adRewardDate === today
      ? Math.max(0, Number(data.adRewardCount || 0))
      : 0;
    const adsRemainingToday = Math.max(0, MAX_REWARDED_ADS_PER_DAY - usedToday);

    return { ...data, adsRemainingToday };
  });
}

module.exports = {
  spendCredits,
  grantCredits,
  getAccountState,
  initializeUserDocSafe
};
