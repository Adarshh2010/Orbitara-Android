const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const {
  PRO_WEEKLY_PRODUCT,
  PRO_MONTHLY_PRODUCT,
  PRO_ANNUAL_PRODUCT,
  COMPATIBILITY_PRODUCT,
  NATAL_CHART_PRODUCT,
  FORECAST_2027_PRODUCT,
  PARTNER_CHANGE_PRODUCT,
  QUESTION_PRODUCTS,
} = require('../constants');
const { grantQuestions, initializeUserDocSafe } = require('./questionService');

function normalizeProductId(productId) {
  if (typeof productId !== 'string') return '';
  // Google Play may append a base-plan suffix (`product:base-plan`). The product is the
  // stable portion before the colon; keeping the suffix made a configured annual product
  // look unknown to the backend.
  return productId.split(':')[0];
}

function subscriptionPlanForProduct(productId) {
  const normalized = normalizeProductId(productId);
  if (normalized === PRO_WEEKLY_PRODUCT) return 'weekly';
  if (normalized === PRO_MONTHLY_PRODUCT) return 'monthly';
  if (normalized === PRO_ANNUAL_PRODUCT) return 'annual';

  // Migration safety for subscribers on older dashboard identifiers. Explicit IDs above
  // remain authoritative; this fallback only keeps their renewal grants working.
  if (normalized.includes('week')) return 'weekly';
  if (normalized.includes('annual') || normalized.includes('year')) return 'annual';
  return 'monthly';
}

/**
 * Subscribers are unmetered, so no plan carries a credit grant. The function is
 * retained because callers and tests assert the invariant explicitly: any Pro
 * product must resolve to zero credits. If this ever returns non-zero again,
 * subscribers are being metered and the v2 monetization model has regressed.
 */
function subscriptionQuestionGrantFor(productId) {
  void subscriptionPlanForProduct(productId);
  return 0;
}

function findEntitlement(entitlements, acceptedIds) {
  if (!entitlements || typeof entitlements !== 'object') return undefined;
  for (const id of acceptedIds) {
    const match = entitlements[id];
    if (match) return match;
  }
  return undefined;
}

async function fetchRevenueCatSubscriber(uid) {
  const secret = require('../envSecret').envSecret('REVENUECAT_SECRET_KEY');
  if (!secret) throw new Error('RevenueCat server verification is not configured');
  const response = await fetch(
    `https://api.revenuecat.com/v1/subscribers/${encodeURIComponent(uid)}`,
    {
      headers: {
        Authorization: `Bearer ${secret}`,
        Accept: 'application/json',
      },
      signal: AbortSignal.timeout(12_000),
    }
  );
  if (!response.ok) throw new Error(`RevenueCat verification failed (${response.status})`);
  const payload = await response.json();
  return payload.subscriber || {};
}

/** One-time products, by kind. Subscriptions are revoked by RevenueCat's own entitlement expiry. */
function oneTimeKind(productId) {
  const pId = normalizeProductId(productId);
  if (QUESTION_PRODUCTS.has(pId)) return { kind: 'questions', amount: QUESTION_PRODUCTS.get(pId), pId };
  if (pId === COMPATIBILITY_PRODUCT) return { kind: 'compatibility', pId };
  if (pId === NATAL_CHART_PRODUCT) return { kind: 'natal', pId };
  if (pId === FORECAST_2027_PRODUCT) return { kind: 'forecast2027', pId };
  if (pId === PARTNER_CHANGE_PRODUCT) return { kind: 'partnerChange', pId };
  return null;
}

/** The store's transaction id, which webhook events and subscriber records both carry. */
function refundKey(pId, transactionId) {
  return `refund_${pId}_${String(transactionId).slice(0, 180).replace(/\//g, '_')}`;
}

/**
 * Takes back what a refunded one-time purchase granted.
 *
 * Reconciliation only ever *grants* one-time products, so a refunded natal chart, Your
 * 2027 or question pack stayed unlocked forever. RevenueCat reports a refund of a
 * non-subscription as a CANCELLATION event; this revokes exactly what that transaction
 * granted and records a `refund_` ledger entry, which also stops a later reconcile from
 * granting it again if RevenueCat keeps the transaction listed.
 *
 * Never takes a balance below zero, never claws back a compatibility report already used,
 * and leaves admin grants alone. Idempotent per transaction.
 *
 * @returns {Promise<{revoked: boolean, reason?: string}>}
 */
async function revokeRefundedPurchase(uid, event) {
  if (!event || event.type !== 'CANCELLATION') return { revoked: false, reason: 'not a cancellation' };
  const info = oneTimeKind(event.product_id);
  if (!info) return { revoked: false, reason: 'not a one-time product' };
  const transactionId = event.transaction_id || event.original_transaction_id || event.id;
  if (!transactionId) return { revoked: false, reason: 'no transaction id' };

  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const ledgerRef = userRef.collection('ledger').doc(refundKey(info.pId, transactionId));

  return db.runTransaction(async (t) => {
    const done = await t.get(ledgerRef);
    if (done.exists) return { revoked: false, reason: 'already revoked' };
    const userDoc = await t.get(userRef);
    const u = userDoc.exists ? (userDoc.data() || {}) : {};
    const patch = { updatedAt: FieldValue.serverTimestamp() };

    if (info.kind === 'questions') {
      const amount = Number(info.amount) || 0;
      patch.questions = Math.max(0, (Number(u.questions) || 0) - amount);
      patch.credits = Math.max(0, (Number(u.credits) || 0) - amount);
    } else if (info.kind === 'compatibility') {
      const remaining = Math.max(0, Number(u.compatibilityReportsRemaining) || 0);
      const used = Math.max(0, Number(u.compatibilityUsed) || 0);
      // A report already read cannot be taken back; only an unused one is withdrawn.
      patch.compatibilityReportsRemaining = Math.max(used, remaining - 1);
    } else if (info.kind === 'natal') {
      if (u.manualNatalChart !== true) patch.natalChartUnlocked = false;
    } else if (info.kind === 'forecast2027') {
      if (u.manualForecast2027 !== true) patch.forecast2027Unlocked = false;
    } else if (info.kind === 'partnerChange') {
      patch.partnerChangeCredits = Math.max(0, (Number(u.partnerChangeCredits) || 0) - 1);
    }

    if (userDoc.exists) t.update(userRef, patch);
    t.set(ledgerRef, {
      type: 'refund',
      productId: info.pId,
      transactionId: String(transactionId),
      reason: `REFUND_${info.kind.toUpperCase()}`,
      createdAt: FieldValue.serverTimestamp(),
    });
    return { revoked: true };
  });
}

/** Store transaction ids this user has been refunded for, per product. */
async function refundedTransactions(userRef, requireComplete = false) {
  const out = new Set();
  try {
    const snap = await userRef.collection('ledger').where('type', '==', 'refund').get();
    for (const d of snap.docs || []) {
      const data = d.data() || {};
      if (data.productId && data.transactionId) out.add(`${data.productId}|${data.transactionId}`);
    }
  } catch (error) {
    if (requireComplete) throw error;
    // Ordinary entitlement refresh can continue without refund exclusions.
  }
  return out;
}

/**
 * Ensures entitlements match RevenueCat and grants subscription credits if needed.
 */
async function reconcileRevenueCatUser(uid, questionPurchase = null) {
  const db = getFirestore();
  const subscriber = await fetchRevenueCatSubscriber(uid);
  
  const PREMIUM_ENTITLEMENT_IDS = (process.env.PREMIUM_ENTITLEMENT_ID || 'Astrocat Pro,pro')
    .split(',')
    .map(s => s.trim())
    .filter(Boolean);
    
  const premiumEntitlement = findEntitlement(subscriber.entitlements, PREMIUM_ENTITLEMENT_IDS);

  const premiumExpiresAtMs = premiumEntitlement?.expires_date ? Date.parse(premiumEntitlement.expires_date) : 0;
  const isPro = Boolean(premiumEntitlement) && (premiumExpiresAtMs === 0 || premiumExpiresAtMs > Date.now());
  const premiumProductId = normalizeProductId(premiumEntitlement?.product_identifier);
  
  // Sync entitlement logic
  const userRef = db.collection('users').doc(uid);
  
  // The plan is persisted because the monthly model budget is derived from it
  // (see pricing.monthlyBudgetForPlan). Without it every subscriber would be
  // budgeted as monthly — over-funding weekly and under-funding annual.
  const premiumPlan = isPro ? subscriptionPlanForProduct(premiumProductId) : '';

  // We run this first to ensure doc exists
  await db.runTransaction(async (t) => {
    const existing = await initializeUserDocSafe(t, userRef);
    const manualProActive = existing.manualPro === true || existing.premiumProductId === 'admin_override';
    const effectiveIsPro = isPro || manualProActive;

    t.update(userRef, {
      isPremium: effectiveIsPro,
      premiumExpiresAtMs: manualProActive ? (existing.premiumExpiresAtMs || 0) : (Number.isFinite(premiumExpiresAtMs) ? premiumExpiresAtMs : 0),
      premiumProductId: manualProActive ? (existing.premiumProductId || 'admin_override') : premiumProductId,
      premiumPlan: manualProActive ? (existing.premiumPlan || 'admin_override') : premiumPlan,
      updatedAt: FieldValue.serverTimestamp()
    });
  });

  // No subscription credit grant. Pro is unmetered, so there is nothing to top up
  // per billing period. This retires the whole period-key apparatus that the metered
  // model needed — including the hand-rolled ISO-week key, which drifted at year
  // boundaries — along with a Firestore transaction that ran on every reconciliation
  // to grant exactly zero credits.

  // Check one-time purchases from non-subscriptions. Refunded transactions are skipped, so
  // a refund revoked by revokeRefundedPurchase is never granted back.
  const refunded = await refundedTransactions(userRef, questionPurchase !== null);
  const isRefunded = (pId, entry) =>
    [entry.store_transaction_id, entry.id].some((tx) => tx && refunded.has(`${pId}|${tx}`));
  // Products with at least one live (unrefunded) purchase, for the entitlement checks below.
  const liveOneTime = new Set();
  let questionPurchaseConfirmed = false;
  const refundedOneTime = new Set();
  const nonSubscriptions = subscriber.non_subscriptions || {};
  for (const [productId, entries] of Object.entries(nonSubscriptions)) {
    const arr = Array.isArray(entries) ? entries : [];
    for (const entry of arr) {
      const transactionId = entry.id || entry.store_transaction_id || entry.purchase_date;
      if (!transactionId) continue;
      
      const pId = normalizeProductId(productId);
      if (isRefunded(pId, entry)) {
        refundedOneTime.add(pId);
        continue;
      }
      liveOneTime.add(pId);
      const idempotencyKey = `purchase_${pId}_${transactionId}`;
      
      if (QUESTION_PRODUCTS.has(pId)) {
        await grantQuestions(uid, QUESTION_PRODUCTS.get(pId), `Question Purchase: ${pId}`, idempotencyKey);
        if (questionPurchase?.productId === pId &&
            [entry.id, entry.store_transaction_id].some((id) => id && questionPurchase.transactionIds.has(String(id)))) {
          questionPurchaseConfirmed = true;
        }
      } else if (pId === COMPATIBILITY_PRODUCT) {
        await db.runTransaction(async (t) => {
          const ledgerDoc = await t.get(userRef.collection('ledger').doc(idempotencyKey));
          if (!ledgerDoc.exists) {
            t.update(userRef, {
              compatibilityReportsRemaining: FieldValue.increment(1),
              updatedAt: FieldValue.serverTimestamp()
            });
            t.set(userRef.collection('ledger').doc(idempotencyKey), {
              type: 'purchase',
              amount: 0,
              reason: 'COMPATIBILITY_REPORT_PURCHASE',
              createdAt: FieldValue.serverTimestamp(),
              idempotencyKey
            });
          }
        });
      } else if (pId === PARTNER_CHANGE_PRODUCT) {
        // One extra change of "your person" per purchase, idempotent per transaction.
        await db.runTransaction(async (t) => {
          const ledgerDoc = await t.get(userRef.collection('ledger').doc(idempotencyKey));
          if (!ledgerDoc.exists) {
            t.update(userRef, {
              partnerChangeCredits: FieldValue.increment(1),
              updatedAt: FieldValue.serverTimestamp()
            });
            t.set(userRef.collection('ledger').doc(idempotencyKey), {
              type: 'purchase',
              amount: 0,
              reason: 'PARTNER_CHANGE_PURCHASE',
              createdAt: FieldValue.serverTimestamp(),
              idempotencyKey
            });
          }
        });
      } else if (pId === FORECAST_2027_PRODUCT) {
        // One-time unlock of "Your 2027". Idempotent: setting true twice is a no-op.
        await db.runTransaction(async (t) => {
          t.update(userRef, {
            forecast2027Unlocked: true,
            updatedAt: FieldValue.serverTimestamp()
          });
        });
      } else if (pId === NATAL_CHART_PRODUCT) {
        await db.runTransaction(async (t) => {
           t.update(userRef, {
             natalChartUnlocked: true,
             updatedAt: FieldValue.serverTimestamp()
           });
        });
      }
    }
  }

  const NATAL_CHART_ENTITLEMENT_IDS = (process.env.NATAL_CHART_ENTITLEMENT_ID || 'natal_chart,natal_chart_lifetime')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);
  
  const natalEntitlement = findEntitlement(subscriber.entitlements, NATAL_CHART_ENTITLEMENT_IDS);
  // An entitlement whose every purchase was refunded does not unlock again.
  const natalChartUnlocked = Boolean(natalEntitlement)
    && !(refundedOneTime.has(NATAL_CHART_PRODUCT) && !liveOneTime.has(NATAL_CHART_PRODUCT));

  if (natalChartUnlocked) {
    await db.runTransaction(async (t) => {
      t.update(userRef, {
        natalChartUnlocked: true,
        updatedAt: FieldValue.serverTimestamp()
      });
    });
  }

  const FORECAST_2027_ENTITLEMENT_IDS = (process.env.FORECAST_2027_ENTITLEMENT_ID || 'forecast_2027')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  if (findEntitlement(subscriber.entitlements, FORECAST_2027_ENTITLEMENT_IDS)
    && !(refundedOneTime.has(FORECAST_2027_PRODUCT) && !liveOneTime.has(FORECAST_2027_PRODUCT))) {
    await db.runTransaction(async (t) => {
      t.update(userRef, {
        forecast2027Unlocked: true,
        updatedAt: FieldValue.serverTimestamp()
      });
    });
  }

  return questionPurchase ? { questionPurchaseConfirmed } : true;
}

function parseQuestionPurchase(value) {
  if (!value || !QUESTION_PRODUCTS.has(value.productId) || !Array.isArray(value.transactionIds)
      || value.transactionIds.length < 1 || value.transactionIds.length > 32
      || value.transactionIds.some((id) => typeof id !== 'string' || !id.trim() || Buffer.byteLength(id) > 256)) return null;
  return { productId: value.productId, transactionIds: new Set(value.transactionIds) };
}

module.exports = {
  fetchRevenueCatSubscriber,
  reconcileRevenueCatUser,
  parseQuestionPurchase,
  revokeRefundedPurchase,
  normalizeProductId,
  subscriptionPlanForProduct,
  subscriptionQuestionGrantFor,
};
