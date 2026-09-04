const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const pricing = require('../pricing');

/**
 * Monthly model-spend ledger.
 *
 * This is the mechanism that makes "unlimited Pro" safe to advertise. Every model
 * call records its estimated cost against the subscriber's billing month. Once the
 * plan's derived budget is exhausted the caller is routed to the standard model for
 * the remainder of the cycle — the subscriber keeps asking questions, the margin
 * floor from `pricing.js` cannot be breached, and no one is ever told "no".
 *
 * Spend is advisory, not transactional: an accounting write that loses a race is
 * worth far less than a reading that fails. Reads fail open to the premium model
 * for the same reason.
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
 * Decides which model this call should use.
 *
 * Free users get the standard model, except for their first few readings when
 * `welcomeEligible` is set — see `claimWelcomeReading`. Subscribers get the premium
 * model until their plan's derived budget is spent, then the standard model. Returns
 * the model id plus the reason, so the route can surface an honest `modelTier` to the
 * client.
 *
 * `welcomeEligible` defaults to false so that only routes which explicitly opt in
 * (the interactive reading paths) can spend the allowance. Background work such as
 * the scheduled horoscope generator must never burn a user's first impression on a
 * reading they did not ask for and may never open.
 */
async function resolveModelForUser({ uid, isPremium, plan = 'monthly', welcomeEligible = false }) {
  if (!isPremium) {
    if (welcomeEligible && await claimWelcomeReading(uid)) {
      return { modelId: pricing.DEEP_MODEL, tier: 'welcome', budgetRemainingUsd: 0 };
    }
    return { modelId: pricing.STANDARD_MODEL, tier: 'standard', budgetRemainingUsd: 0 };
  }

  const budgetUsd = pricing.monthlyBudgetForPlan(plan);
  const monthId = billingMonthId();

  try {
    const snap = await budgetDocRef(uid, monthId).get();
    const spentUsd = snap.exists ? Number(snap.data().spentUsd) || 0 : 0;
    const remaining = budgetUsd - spentUsd;

    // Require headroom for one worst-case deep call before promising the premium model.
    if (remaining >= pricing.worstCaseCallCost(pricing.DEEP_MODEL, 'deep')) {
      return {
        modelId: pricing.DEEP_MODEL,
        tier: 'premium',
        budgetRemainingUsd: Math.round(remaining * 1000) / 1000,
      };
    }
    return {
      modelId: pricing.STANDARD_MODEL,
      tier: 'standard_fair_use',
      budgetRemainingUsd: 0,
    };
  } catch (err) {
    console.error('[budget] read failed, defaulting to premium model:', err.message);
    return { modelId: pricing.DEEP_MODEL, tier: 'premium', budgetRemainingUsd: budgetUsd };
  }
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
