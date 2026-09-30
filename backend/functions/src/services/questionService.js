const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { normalizeTzOffset, dateIdAt, isLaterDay, utcDateId } = require('../time');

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
       // Field names below are how the retired `wallets` collection stored them.
       questionsToSet = legacyQuestions(wData);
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
  const currentQuestions = legacyQuestions(existingData);
  // Accounts written by older versions also carry a `credits` field. It is removed the
  // first time the account is touched, so `questions` is the only balance that exists.
  const hasLegacyField = Object.prototype.hasOwnProperty.call(existingData, 'credits');
  delete existingData.credits;

  const initialGrant = await transaction.get(initialGrantRef);
  if (initialGrant.exists) {
    if (!Number.isFinite(existingData.questions) || hasLegacyField) {
      transaction.update(userRef, {
        questions: currentQuestions,
        credits: FieldValue.delete(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      existingData.questions = currentQuestions;
    }
    return existingData;
  }

  // One-time repair for accounts created by versions that did not persist the welcome ledger.
  const repairedQuestions = Math.max(currentQuestions, STARTING_QUESTIONS);
  const repairAmount = repairedQuestions - currentQuestions;

  if (repairAmount > 0 || !Number.isFinite(existingData.questions) || hasLegacyField) {
    transaction.update(userRef, {
      questions: repairedQuestions,
      credits: FieldValue.delete(),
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

  return { ...existingData, questions: repairedQuestions };
}

/**
 * The question balance of a stored account.
 *
 * `questions` is the balance. Accounts from the first release stored only `credits`, in a
 * unit where one question was 30; that is converted once, here, and never written back.
 */
function legacyQuestions(data) {
  if (Number.isFinite(data.questions)) return data.questions;
  if (Number.isFinite(data.credits)) return Math.floor(data.credits / 30);
  return 0;
}

/**
 * Resolves today's date taking into account timezone offset in minutes.
 * @param {string} [offsetMinutesString]
 */
function resolveTodayDate(offsetMinutesString) {
  // Only a real UTC offset (−12:00…+14:00) is honoured. An unbounded offset used to let a
  // client name a fresh calendar date on every request and collect the daily free
  // question each time. See src/time.js.
  const offset = normalizeTzOffset(offsetMinutesString);
  if (offset !== null) return dateIdAt(new Date(), offset);
  // No valid offset: UTC, like every other date bucket in time.js. This used to be IST,
  // which put a missing or invalid header up to a day ahead of a UTC-dated account.
  return utcDateId();
}

/**
 * Free accounts get DAILY_FREE_QUESTIONS each day: on the first request of a new local day
 * the balance is topped up to that number. Bought and earned questions above it are kept;
 * unused free ones do not pile up.
 *
 * @param {FirebaseFirestore.Transaction} transaction
 * @param {FirebaseFirestore.DocumentReference} userRef
 * @param {Object} userData
 * @param {string} [timezoneOffsetHeader]
 */
async function grantDailyFreeQuestionSafe(transaction, userRef, userData, timezoneOffsetHeader) {
  if (userData.isPremium === true) return userData;

  const today = resolveTodayDate(timezoneOffsetHeader);
  const lastDate = userData.lastDailyFreeQuestionDate;

  // First time seeing this user doc with no lastDailyFreeQuestionDate set:
  // record today without granting on day 1 (they already have their welcome questions).
  if (!lastDate) {
    transaction.update(userRef, {
      lastDailyFreeQuestionDate: today,
      updatedAt: FieldValue.serverTimestamp()
    });
    userData.lastDailyFreeQuestionDate = today;
    return userData;
  }

  // Only a *later* day counts. Within the valid offset range a client can still choose
  // among yesterday, today and tomorrow; refusing to move backwards means switching
  // offsets can at most claim tomorrow's question early, never an extra one.
  if (isLaterDay(today, lastDate)) {
    const { DAILY_FREE_QUESTIONS } = require('../constants');
    const currentQuestions = Number(userData.questions ?? 0);
    const dailyGrantRef = userRef.collection('ledger').doc(`daily_free_${today}`);
    const dailyGrantDoc = await transaction.get(dailyGrantRef);

    if (!dailyGrantDoc.exists) {
      if (currentQuestions < DAILY_FREE_QUESTIONS) {
        transaction.set(dailyGrantRef, {
          type: 'grant',
          amount: DAILY_FREE_QUESTIONS - currentQuestions,
          reason: 'DAILY_FREE',
          createdAt: FieldValue.serverTimestamp(),
          idempotencyKey: `daily_free_${today}`
        });
        transaction.update(userRef, {
          questions: DAILY_FREE_QUESTIONS,
          lastDailyFreeQuestionDate: today,
          updatedAt: FieldValue.serverTimestamp()
        });
        userData.questions = DAILY_FREE_QUESTIONS;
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
async function spendQuestions(uid, amount, reason, idempotencyKey, timezoneOffsetHeader) {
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
      userData = await grantDailyFreeQuestionSafe(transaction, userRef, userData, timezoneOffsetHeader);
    }
    const currentQuestions = Number(userData.questions ?? 0);

    if (currentQuestions < amount) {
      return false; // Insufficient questions
    }

    transaction.update(userRef, {
      questions: FieldValue.increment(-amount),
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
async function grantQuestions(uid, amount, reason, idempotencyKey) {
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
 * Spends questions for one request, distinguishing a first spend from a replay.
 *
 * `spendQuestions` answers `true` for a replayed idempotency key, which is right for
 * callers that only need "is this paid for", but wrong for a caller that produces
 * something new on success: `/ask` used to treat a replay as paid and generate a second
 * answer, so one question could be replayed into unlimited readings. Callers that
 * generate must branch on `'replay'` and return what was stored the first time.
 *
 * @returns {Promise<'spent'|'replay'|'insufficient'>}
 */
async function spendQuestionsOnce(uid, amount, reason, idempotencyKey, timezoneOffsetHeader) {
  const db = getFirestore();
  const ledgerRef = db.collection('users').doc(uid).collection('ledger').doc(idempotencyKey);
  const before = await ledgerRef.get();
  if (before.exists) return 'replay';
  const spent = await spendQuestions(uid, amount, reason, idempotencyKey, timezoneOffsetHeader);
  if (!spent) return 'insufficient';
  // A concurrent duplicate can land between the read above and the transaction; the
  // transaction then reports `true` for the other request's spend. Mark ownership so
  // exactly one of the two proceeds to generate.
  return db.runTransaction(async (t) => {
    const doc = await t.get(ledgerRef);
    const data = doc.exists ? doc.data() : null;
    if (!data || data.claimed === true) return 'replay';
    t.update(ledgerRef, { claimed: true });
    return 'spent';
  });
}

/** Stores the response produced for a paid request so a replay can return it verbatim. */
async function saveLedgerResponse(uid, idempotencyKey, response) {
  const db = getFirestore();
  const ledgerRef = db.collection('users').doc(uid).collection('ledger').doc(idempotencyKey);
  await db.runTransaction(async (t) => {
    const doc = await t.get(ledgerRef);
    if (!doc.exists) return;
    t.update(ledgerRef, { response: JSON.stringify(response).slice(0, 20000) });
  });
}

/** The stored response for a paid request, or `null` when none was saved (failed or refunded). */
async function readLedgerResponse(uid, idempotencyKey) {
  const doc = await getFirestore()
    .collection('users').doc(uid).collection('ledger').doc(idempotencyKey).get();
  if (!doc.exists) return null;
  const raw = doc.data().response;
  if (typeof raw !== 'string') return null;
  try {
    return JSON.parse(raw);
  } catch (_) {
    return null;
  }
}

/**
 * Reads the canonical account state, including computed fields the client needs.
 */
async function getAccountState(uid, timezoneOffsetHeader) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  
  const state = await db.runTransaction(async (transaction) => {
    let data = await initializeUserDocSafe(transaction, userRef);
    if (!data.isPremium) {
      data = await grantDailyFreeQuestionSafe(transaction, userRef, data, timezoneOffsetHeader);
    }

    const questions = Number(data.questions ?? 0);
    const { credits: _legacy, ...rest } = data;

    return { ...rest, questions, adsRemainingToday: 0 };
  });
  if (state.isPremium === true) state.proDaily = await readProDaily(uid);
  return state;
}

/**
 * Today's Pro question count, for the "N of 15 left today" line. Read from the same
 * UTC-day counter /ask consumes, so the number shown is the number enforced.
 */
async function readProDaily(uid) {
  const { PRO_DAILY_QUESTION_CAP, PRO_DAILY_DEEP_QUESTIONS } = require('../pricing');
  let used = 0;
  try {
    const doc = await getFirestore().collection('users').doc(uid)
      .collection('daily_limits').doc(utcDateId()).get();
    used = doc.exists ? Math.max(0, Number(doc.data().aiCount) || 0) : 0;
  } catch (_) {
    used = 0;
  }
  const cap = PRO_DAILY_QUESTION_CAP;
  const now = new Date();
  const reset = Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() + 1);
  return {
    cap,
    used: Math.min(used, cap),
    remaining: Math.max(0, cap - used),
    deepRemaining: Math.max(0, PRO_DAILY_DEEP_QUESTIONS - used),
    resetsAtMs: reset,
  };
}

module.exports = {
  spendQuestions,
  spendQuestionsOnce,
  saveLedgerResponse,
  readLedgerResponse,
  grantQuestions,
  getAccountState,
  readProDaily,
  initializeUserDocSafe,
  resolveTodayDate
};
