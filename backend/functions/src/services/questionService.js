const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { normalizeTzOffset, dateIdAt, isLaterDay, localDateId } = require('../time');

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
  // Only a real UTC offset (−12:00…+14:00) is honoured. An unbounded offset used to let a
  // client name a fresh calendar date on every request and collect the daily free
  // question each time. Out-of-range or missing offsets fall back to the UTC date.
  // See src/time.js.
  return localDateId(offsetMinutesString);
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

  // Only a *later* day counts. Within the valid offset range a client can still choose
  // among yesterday, today and tomorrow; refusing to move backwards means switching
  // offsets can at most claim tomorrow's question early, never an extra one.
  if (isLaterDay(today, lastDate)) {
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

/** A restore and its receipt commit together. The day key is shared with legacy clients. */
async function restoreStreakOnce(uid, day, streakDays, cost, timezoneOffsetHeader) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const key = `streak_restore_${day}`;
  const ledgerRef = userRef.collection('ledger').doc(key);
  return db.runTransaction(async (transaction) => {
    const existing = await transaction.get(ledgerRef);
    if (existing.exists) return streakRestoreReceipt(existing.data(), day);
    if (day !== resolveTodayDate(timezoneOffsetHeader)) return { status: 'expired' };

    let userData = await initializeUserDocSafe(transaction, userRef);
    const charge = userData.isPremium === true ? 0 : cost;
    if (charge > 0) {
      userData = await checkAndCreditDailyFreeQuestionSafe(transaction, userRef, userData, timezoneOffsetHeader);
      if (Number(userData.questions ?? userData.credits ?? 0) < charge) return { status: 'insufficient' };
      transaction.update(userRef, {
        questions: FieldValue.increment(-charge),
        credits: FieldValue.increment(-charge),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
    transaction.set(ledgerRef, {
      type: charge > 0 ? 'spend' : 'restore',
      amount: -charge,
      reason: 'STREAK_RESTORE',
      createdAt: FieldValue.serverTimestamp(),
      idempotencyKey: key,
      streakDays,
    });
    return { status: 'confirmed', streakDays, restorationDay: day };
  });
}

function streakRestoreReceipt(data, day) {
  if (data.reason !== 'STREAK_RESTORE' || !Number.isInteger(data.streakDays) ||
      data.streakDays < 1 || data.streakDays > 3650) return { status: 'legacy' };
  return { status: 'confirmed', streakDays: data.streakDays, restorationDay: day };
}

async function findStreakRestore(uid, day) {
  const entry = await getFirestore().collection('users').doc(uid)
    .collection('ledger').doc(`streak_restore_${day}`).get();
  if (entry.exists) return streakRestoreReceipt(entry.data(), day);
  // Allow a request already running at midnight to finish. Ten minutes exceeds the
  // HTTP function's timeout, and UTC−12 is the latest timezone to leave a date.
  const oldestOpenDay = localDateId(String(-12 * 60), new Date(Date.now() - 10 * 60_000));
  return { status: day < oldestOpenDay ? 'expired' : 'waiting' };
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
    // False when this key was already granted, so a caller can tell a replay from a payment.
    if (ledgerDoc.exists) {
      return false;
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
    return true;
  });
}

/**
 * Spends questions for one request, distinguishing a first spend from a replay.
 *
 * `spendCredits` answers `true` for a replayed idempotency key, which is right for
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
  const spent = await spendCredits(uid, amount, reason, idempotencyKey, timezoneOffsetHeader);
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

/** Return a wallet question and close the original Ask in one transaction. */
async function releaseAskWallet(uid, requestId, amount) {
  const db = getFirestore();
  const user = db.collection('users').doc(uid);
  const ledger = user.collection('ledger');
  const request = ledger.doc(requestId);
  const refund = ledger.doc(`${requestId}_refund`);
  return db.runTransaction(async (t) => {
    const original = (await t.get(request)).data();
    if (!original || !['ASK', 'ASK_PRO_EXTRA'].includes(original.reason) ||
        original.amount !== -amount || original.claimed !== true || original.response) return false;
    if (original.askState === 'released') return true;
    const existing = (await t.get(refund)).data();
    if (existing && !isAskRefund(existing, amount)) return false;
    if (!existing) {
      t.update(user, {
        questions: FieldValue.increment(amount),
        credits: FieldValue.increment(amount),
        updatedAt: FieldValue.serverTimestamp(),
      });
      t.set(refund, {
        type: 'grant', amount, reason: 'ASK_REFUND',
        createdAt: FieldValue.serverTimestamp(), idempotencyKey: refund.id,
      });
    }
    t.update(request, { askState: 'released' });
    return true;
  });
}

function isAskRefund(entry, amount) {
  return entry?.type === 'grant' && entry.reason === 'ASK_REFUND' && entry.amount === amount;
}

async function askWasReleased(uid, requestId, amount) {
  const ledger = getFirestore().collection('users').doc(uid).collection('ledger');
  const original = (await ledger.doc(requestId).get()).data();
  if (!original || original.response) return false;
  if (original.reason === 'PRO_REQUEST') return original.askState === 'released' && typeof original.askQuotaDay === 'string';
  // Earlier wallet releases recorded the refund separately from the request.
  if (!['ASK', 'ASK_PRO_EXTRA'].includes(original.reason) || original.amount !== -amount) return false;
  if (original.askState === 'released') return true;
  return isAskRefund((await ledger.doc(`${requestId}_refund`).get()).data(), amount);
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
  spendQuestionsOnce,
  restoreStreakOnce,
  findStreakRestore,
  saveLedgerResponse,
  readLedgerResponse,
  releaseAskWallet,
  askWasReleased,
  grantCredits,
  grantQuestions: grantCredits,
  getAccountState,
  initializeUserDocSafe,
  resolveTodayDate
};
