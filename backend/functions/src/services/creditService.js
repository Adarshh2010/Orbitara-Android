const { getFirestore, FieldValue } = require('firebase-admin/firestore');

/**
 * Ensures user document exists with initial state.
 * @param {FirebaseFirestore.Transaction} transaction 
 * @param {FirebaseFirestore.DocumentReference} userRef 
 */
async function initializeUserDocSafe(transaction, userRef) {
  const doc = await transaction.get(userRef);
  const { STARTING_QUESTIONS } = require('../constants');
  const initialGrantRef = userRef.collection('ledger').doc('initial_grant');

  if (!doc.exists) {
    // MIGRATION LOGIC: Check old wallets/entitlements collections
    const db = getFirestore();
    const oldWalletDoc = await transaction.get(db.collection('wallets').doc(userRef.id));
    const oldEntitlementDoc = await transaction.get(db.collection('entitlements').doc(userRef.id));
    
    let questionsToSet = STARTING_QUESTIONS;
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
       if (Number.isFinite(wData.questions)) {
         questionsToSet = wData.questions;
       } else if (Number.isFinite(wData.credits)) {
         questionsToSet = Math.floor(wData.credits / 30);
       }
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

    // Preserve every higher balance, but never initialize a migrated account below the welcome amount.
    questionsToSet = Math.max(questionsToSet, STARTING_QUESTIONS);

    const newUserData = {
      questions: questionsToSet,
      credits: questionsToSet, // Synced alias for wire/legacy backward compatibility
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
    
    transaction.set(initialGrantRef, {
        type: 'grant',
        amount: STARTING_QUESTIONS,
        reason: 'WELCOME',
        createdAt: FieldValue.serverTimestamp(),
        idempotencyKey: 'initial_grant'
    });
    
    return newUserData;
  }
  const existingData = doc.data();
  let currentQuestions;
  if (Number.isFinite(existingData.questions)) {
    currentQuestions = existingData.questions;
  } else if (Number.isFinite(existingData.credits)) {
    currentQuestions = Math.floor(existingData.credits / 30);
  } else {
    currentQuestions = 0;
  }

  const initialGrant = await transaction.get(initialGrantRef);
  if (initialGrant.exists) {
    if (!Number.isFinite(existingData.questions)) {
      transaction.update(userRef, {
        questions: currentQuestions,
        credits: currentQuestions,
        updatedAt: FieldValue.serverTimestamp(),
      });
      existingData.questions = currentQuestions;
      existingData.credits = currentQuestions;
    }
    return existingData;
  }

  // One-time repair for accounts created by versions that did not persist the welcome ledger.
  const repairedQuestions = Math.max(currentQuestions, STARTING_QUESTIONS);
  const repairAmount = repairedQuestions - currentQuestions;

  if (repairAmount > 0 || !Number.isFinite(existingData.questions)) {
    transaction.update(userRef, {
      questions: repairedQuestions,
      credits: repairedQuestions,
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

  return { ...existingData, questions: repairedQuestions, credits: repairedQuestions };
}

/**
 * Spends a specific amount of questions idempotently.
 * 
 * @param {string} uid The user ID
 * @param {number} amount Amount to subtract (in questions)
 * @param {string} reason Reason for spending
 * @param {string} idempotencyKey Unique key to prevent double spending
 * @returns {Promise<boolean>} True if successfully spent, false if insufficient questions
 */
async function spendCredits(uid, amount, reason, idempotencyKey) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const ledgerRef = userRef.collection('ledger').doc(idempotencyKey);

  return db.runTransaction(async (transaction) => {
    const ledgerDoc = await transaction.get(ledgerRef);
    if (ledgerDoc.exists) {
      return true; 
    }

    const userData = await initializeUserDocSafe(transaction, userRef);
    const currentQuestions = Number(userData.questions ?? userData.credits ?? 0);

    if (currentQuestions < amount) {
      return false; // Insufficient questions
    }

    transaction.update(userRef, {
      questions: FieldValue.increment(-amount),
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
 * Grants a specific amount of questions idempotently.
 * 
 * @param {string} uid The user ID
 * @param {number} amount Amount to add (in questions)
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
      return; 
    }

    await initializeUserDocSafe(transaction, userRef);

    transaction.update(userRef, {
      questions: FieldValue.increment(amount),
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

    const today = currentDateId();
    const usedToday = data.adRewardDate === today
      ? Math.max(0, Number(data.adRewardCount || 0))
      : 0;
    const adsRemainingToday = Math.max(0, MAX_REWARDED_ADS_PER_DAY - usedToday);
    const questions = Number(data.questions ?? data.credits ?? 0);

    return { ...data, questions, credits: questions, adsRemainingToday };
  });
}

module.exports = {
  spendCredits,
  spendQuestions: spendCredits,
  grantCredits,
  grantQuestions: grantCredits,
  getAccountState,
  initializeUserDocSafe
};
