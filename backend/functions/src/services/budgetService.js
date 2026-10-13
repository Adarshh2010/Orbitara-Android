const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const pricing = require('../pricing');

/**
 * Estimated monthly model-spend ledger. Provider token counts are preferred by callers.
 * Ask uses STANDARD_MODEL, and DEEP_MODEL for a Pro Deep Reading; wallet/daily limits bound usage.
 * The derived budgets in pricing.js are planning thresholds, not enforced margin floors.
 * Accounting failures must not turn a delivered reading into an error.
 */

function billingMonthId(now = new Date()) {
  return `${now.getUTCFullYear()}-${String(now.getUTCMonth() + 1).padStart(2, '0')}`;
}

function budgetDocRef(uid, monthId) {
  return getFirestore()
    .collection('users').doc(uid)
    .collection('model_budget').doc(monthId);
}

/**
 * Lifetime counter for the first-impression allowance. Lives beside the monthly
 * ledger but is deliberately NOT month-scoped — `welcome` is a reserved doc id and
 * can never collide with a `YYYY-MM` key.
 */
function welcomeDocRef(uid) {
  return getFirestore()
    .collection('users').doc(uid)
    .collection('model_budget').doc('welcome');
}

/**
 * Consumes one unit of the first-impression allowance, returning whether this call
 * earned the premium model. See `pricing.FREE_WELCOME_PREMIUM_READINGS` for why the
 * allowance exists and why its exposure is bounded.
 *
 * The allowance is claimed at resolve time rather than credited after a successful
 * call, which trades a rare wasted unit (if the model call then fails) for the
 * guarantee that the counter can never be skipped. Unlike the subscriber budget
 * this fails CLOSED: if the read or write fails we serve the standard model, since
 * a free user receiving the cheaper model is a non-event whereas an allowance that
 * silently stops decrementing is unbounded premium spend on unpaid accounts.
 */
async function claimWelcomeReading(uid) {
  const allowance = pricing.FREE_WELCOME_PREMIUM_READINGS;
  if (!uid || !(allowance > 0)) return false;

  try {
    const ref = welcomeDocRef(uid);
    const snap = await ref.get();
    const used = snap.exists ? Number(snap.data().used) || 0 : 0;
    if (!(used < allowance)) return false;

    await ref.set({
      used: FieldValue.increment(1),
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
    return true;
  } catch (err) {
    console.error('[budget] welcome allowance unavailable, serving standard model:', err.message);
    return false;
  }
}

/**
 * The Ask model (Oct 2026). Every normal answer, free and Pro, is written by STANDARD_MODEL.
 * A Pro reader who turns on Deep Reading gets DEEP_MODEL for that one question (the app
 * switches it off again after each answer). Free usage is bounded by the question wallet and
 * Pro by the daily cap enforced in /ask. `uid`, `plan` and `dailyCount` stay in the signature
 * for callers and logging.
 */
async function resolveModelForUser({ uid, isPremium, plan = 'monthly', deep = false, dailyCount = 0 }) {
  if (isPremium) {
    return deep
      ? { modelId: pricing.DEEP_MODEL, tier: 'deep', budgetRemainingUsd: null }
      : { modelId: pricing.STANDARD_MODEL, tier: 'premium_standard', budgetRemainingUsd: null };
  }
  return { modelId: pricing.STANDARD_MODEL, tier: 'standard', budgetRemainingUsd: null };
}

/** Records the estimated cost of a completed call. Never throws. */
async function recordSpend({ uid, modelId, inputTokens, outputTokens }) {
  const costUsd = pricing.estimateCallCost(modelId, inputTokens, outputTokens);
  if (!(costUsd > 0)) return 0;

  const monthId = billingMonthId();
  try {
    await budgetDocRef(uid, monthId).set({
      spentUsd: FieldValue.increment(costUsd),
      calls: FieldValue.increment(1),
      updatedAt: FieldValue.serverTimestamp(),
    }, { merge: true });
  } catch (err) {
    console.error('[budget] spend write failed:', err.message);
  }
  return costUsd;
}

/**
 * Rough token estimate. A precise count would require the provider's tokenizer;
 * 4 characters per token is the standard approximation for English and errs high
 * on prompts containing chart data, which is the safe direction for a cost ceiling.
 */
function estimateTokens(text) {
  if (typeof text !== 'string' || !text) return 0;
  return Math.ceil(text.length / 4);
}

module.exports = {
  billingMonthId,
  claimWelcomeReading,
  resolveModelForUser,
  recordSpend,
  estimateTokens,
};
