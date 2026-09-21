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

    const today = resolveTodayDate();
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
      lastDailyFreeQuestionDate: today,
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
 * Resolves today's date taking into account timezone offset in minutes.
 * @param {string} [offsetMinutesString]
 */
function resolveTodayDate(offsetMinutesString) {
  if (typeof offsetMinutesString === 'string' && offsetMinutesString.trim().length > 0) {
    const offset = parseInt(offsetMinutesString, 10);
    if (!isNaN(offset)) {
      const d = new Date();
      const localMs = d.getTime() + (offset * 60 * 1000);
      return new Date(localMs).toISOString().split('T')[0];
    }
  }
  return currentDateId();
}

/**
 * Ensures free tier users receive 1 free question daily.
 * If a new calendar day has arrived and the user has 0 questions, credit 1 free question.
 *
 * @param {FirebaseFirestore.Transaction} transaction
 * @param {FirebaseFirestore.DocumentReference} userRef
 * @param {Object} userData
 * @param {string} [timezoneOffsetHeader]
 */
async function checkAndCreditDailyFreeQuestionSafe(transaction, userRef, userData, timezoneOffsetHeader) {
  if (userData.isPremium === true) return userData;

  const today = resolveTodayDate(timezoneOffsetHeader);
  const lastDate = userData.lastDailyFreeQuestionDate;

  // First time seeing this user doc with no lastDailyFreeQuestionDate set:
  // record today without granting on Day 1 (they already have their 5 welcome questions).
  if (!lastDate) {
    transaction.update(userRef, {
      lastDailyFreeQuestionDate: today,
      updatedAt: FieldValue.serverTimestamp()
    });
    userData.lastDailyFreeQuestionDate = today;
    return userData;
  }

  // If a new calendar day has arrived:
  if (lastDate !== today) {
    const currentQuestions = Number(userData.questions ?? userData.credits ?? 0);
    const dailyGrantRef = userRef.collection('ledger').doc(`daily_free_${today}`);
    const dailyGrantDoc = await transaction.get(dailyGrantRef);

    if (!dailyGrantDoc.exists) {
      if (currentQuestions < 1) {
        transaction.set(dailyGrantRef, {
          type: 'grant',
          amount: 1,
          reason: 'DAILY_FREE',
          createdAt: FieldValue.serverTimestamp(),
          idempotencyKey: `daily_free_${today}`
        });
        transaction.update(userRef, {
          questions: 1,
          credits: 1,
          lastDailyFreeQuestionDate: today,
          updatedAt: FieldValue.serverTimestamp()
        });
        userData.questions = 1;
        userData.credits = 1;
        userData.lastDailyFreeQuestionDate = today;
      } else {
        transaction.update(userRef, {
          lastDailyFreeQuestionDate: today,
          updatedAt: FieldValue.serverTimestamp()
        });
        userData.lastDailyFreeQuestionDate = today;
      }
    } else {
      userData.lastDailyFreeQuestionDate = today;
    }
  }

  return userData;
}

/**
 * Spends a specific amount of questions idempotently.
 * 
 * @param {string} uid The user ID
 * @param {number} amount Amount to subtract (in questions)
 * @param {string} reason Reason for spending
 * @param {string} idempotencyKey Unique key to prevent double spending
 * @param {string} [timezoneOffsetHeader]
 * @returns {Promise<boolean>} True if successfully spent, false if insufficient questions
 */
async function spendCredits(uid, amount, reason, idempotencyKey, timezoneOffsetHeader) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const ledgerRef = userRef.collection('ledger').doc(idempotencyKey);

  return db.runTransaction(async (transaction) => {
    const ledgerDoc = await transaction.get(ledgerRef);
    if (ledgerDoc.exists) {
      return true; 
    }

    let userData = await initializeUserDocSafe(transaction, userRef);
    if (!userData.isPremium) {
      userData = await checkAndCreditDailyFreeQuestionSafe(transaction, userRef, userData, timezoneOffsetHeader);
    }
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
async function getAccountState(uid, timezoneOffsetHeader) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  
  return db.runTransaction(async (transaction) => {
    let data = await initializeUserDocSafe(transaction, userRef);
    if (!data.isPremium) {
      data = await checkAndCreditDailyFreeQuestionSafe(transaction, userRef, data, timezoneOffsetHeader);
    }

    const questions = Number(data.questions ?? data.credits ?? 0);

    return { ...data, questions, credits: questions, adsRemainingToday: 0 };
  });
}

module.exports = {
  spendCredits,
  spendQuestions: spendCredits,
  grantCredits,
  grantQuestions: grantCredits,
  getAccountState,
  initializeUserDocSafe,
  resolveTodayDate
};
