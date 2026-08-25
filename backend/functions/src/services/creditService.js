const { getFirestore, FieldValue } = require('firebase-admin/firestore');

/**
 * Ensures user document exists with initial state.
 * @param {FirebaseFirestore.Transaction} transaction 
 * @param {FirebaseFirestore.DocumentReference} userRef 
 */
async function initializeUserDocSafe(transaction, userRef) {
  const doc = await transaction.get(userRef);
  if (!doc.exists) {
    const { STARTING_CREDITS } = require('../constants');
    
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
    
    // Write an initial ledger entry ONLY if we didn't migrate a custom balance
    if (!oldWalletDoc.exists && creditsToSet === STARTING_CREDITS) {
      const ledgerRef = userRef.collection('ledger').doc('initial_grant');
      transaction.set(ledgerRef, {
        type: 'grant',
        amount: STARTING_CREDITS,
        reason: 'WELCOME',
        createdAt: FieldValue.serverTimestamp(),
        idempotencyKey: 'initial_grant'
      });
    }
    
    return newUserData;
  }
  return doc.data();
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
 * Reads the canonical account state.
 */
async function getAccountState(uid) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  
  // We can just run this as a safe read, initializing if missing
  return db.runTransaction(async (transaction) => {
    return await initializeUserDocSafe(transaction, userRef);
  });
}

module.exports = {
  spendCredits,
  grantCredits,
  getAccountState,
  initializeUserDocSafe
};
