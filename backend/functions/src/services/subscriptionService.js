const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const {
  PRO_WEEKLY_PRODUCT,
  PRO_MONTHLY_PRODUCT,
  PRO_ANNUAL_PRODUCT,
  COMPATIBILITY_PRODUCT,
  NATAL_CHART_PRODUCT,
  FORECAST_2027_PRODUCT,
  PARTNER_CHANGE_PRODUCT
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
 * Subscribers are unmetered, so no plan grants questions. Tests assert this stays 0:
 * a non-zero value would mean subscribers are being metered.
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

const PRO_PRODUCTS = new Set([PRO_WEEKLY_PRODUCT, PRO_MONTHLY_PRODUCT, PRO_ANNUAL_PRODUCT]);

/**
 * The live Pro subscription from RevenueCat's `subscriptions` map, shaped like an entitlement
 * (`{ product_identifier, expires_date }`), or undefined. Refunded or expired records are skipped.
 */
function activeProSubscription(subscriptions, nowMs = Date.now()) {
  if (!subscriptions || typeof subscriptions !== 'object') return undefined;
  let best;
  for (const [productId, sub] of Object.entries(subscriptions)) {
    if (!PRO_PRODUCTS.has(normalizeProductId(productId)) || !sub || typeof sub !== 'object') continue;
    if (sub.refunded_at) continue;
    const expires = sub.expires_date ? Date.parse(sub.expires_date) : NaN;
    if (!Number.isFinite(expires) || expires <= nowMs) continue;
    if (!best || expires > Date.parse(best.expires_date)) {
      best = { product_identifier: productId, expires_date: sub.expires_date };
    }
  }
  return best;
}

async function fetchRevenueCatSubscriber(uid) {
  const secret = process.env.REVENUECAT_SECRET_KEY;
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

/**
 * Ensures entitlements match RevenueCat and grants one-time purchases.
 */
async function reconcileRevenueCatUser(uid) {
  const db = getFirestore();
  const subscriber = await fetchRevenueCatSubscriber(uid);
  
  const PREMIUM_ENTITLEMENT_IDS = (process.env.PREMIUM_ENTITLEMENT_ID || 'Astrocat Pro,pro')
    .split(',')
    .map(s => s.trim())
    .filter(Boolean);
    
  const entitlementMatch = findEntitlement(subscriber.entitlements, PREMIUM_ENTITLEMENT_IDS);
  // A Pro subscription bought in Play counts even when the product was never attached to the
  // entitlement in the RevenueCat dashboard: the subscription record itself is verified.
  const premiumEntitlement = entitlementMatch || activeProSubscription(subscriber.subscriptions);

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

  // Pro is unmetered, so a subscription grants no questions per billing period.

  // Check one-time purchases from non-subscriptions
  const nonSubscriptions = subscriber.non_subscriptions || {};
  for (const [productId, entries] of Object.entries(nonSubscriptions)) {
    const arr = Array.isArray(entries) ? entries : [];
    for (const entry of arr) {
      const transactionId = entry.id || entry.store_transaction_id || entry.purchase_date;
      if (!transactionId) continue;
      
      const pId = normalizeProductId(productId);
      const idempotencyKey = `purchase_${pId}_${transactionId}`;
      
      const { QUESTION_PRODUCTS, COMPATIBILITY_PRODUCT, NATAL_CHART_PRODUCT } = require('../constants');
      
      if (QUESTION_PRODUCTS.has(pId)) {
        await grantQuestions(uid, QUESTION_PRODUCTS.get(pId), `Question Purchase: ${pId}`, idempotencyKey);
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
              partnerExtraChanges: FieldValue.increment(1),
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
  const natalChartUnlocked = Boolean(natalEntitlement);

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

  if (findEntitlement(subscriber.entitlements, FORECAST_2027_ENTITLEMENT_IDS)) {
    await db.runTransaction(async (t) => {
      t.update(userRef, {
        forecast2027Unlocked: true,
        updatedAt: FieldValue.serverTimestamp()
      });
    });
  }

  return true;
}

module.exports = {
  fetchRevenueCatSubscriber,
  reconcileRevenueCatUser,
  normalizeProductId,
  subscriptionPlanForProduct,
  subscriptionQuestionGrantFor,
  activeProSubscription,
};
