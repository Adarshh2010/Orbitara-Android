const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const crypto = require('crypto');
const { 
  WEEKLY_CREDITS, 
  MONTHLY_CREDITS, 
  YEARLY_CREDITS,
  PRO_WEEKLY_PRODUCT,
  PRO_MONTHLY_PRODUCT,
  PRO_ANNUAL_PRODUCT,
  COMPATIBILITY_PRODUCT, 
  NATAL_CHART_PRODUCT 
} = require('../constants');
const { grantCredits, initializeUserDocSafe } = require('./creditService');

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

function subscriptionCreditGrantFor(productId) {
  switch (subscriptionPlanForProduct(productId)) {
    case 'weekly': return WEEKLY_CREDITS;
    case 'annual': return YEARLY_CREDITS;
    default: return MONTHLY_CREDITS;
  }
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
 * Ensures entitlements match RevenueCat and grants subscription credits if needed.
 */
async function reconcileRevenueCatUser(uid) {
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
  
  // We run this first to ensure doc exists
  await db.runTransaction(async (t) => {
    await initializeUserDocSafe(t, userRef);
    t.update(userRef, {
      isPremium: isPro,
      premiumExpiresAtMs: Number.isFinite(premiumExpiresAtMs) ? premiumExpiresAtMs : 0,
      premiumProductId,
      updatedAt: FieldValue.serverTimestamp()
    });
  });

  // Now, deal with Credits grant for ACTIVE PRO subscriptions
  if (isPro) {
    // Generate a deterministic period ID based on subscription purchase date
    // Or based on the current month relative to the original purchase date.
    // For weekly, we grant based on each renewal.
    
    // Simplest reliable way for RevenueCat: use the `purchase_date` of the entitlement to identify the current period
    const purchaseDate = premiumEntitlement.purchase_date; 
    const idempotencyKey = `sub_grant_${premiumProductId}_${purchaseDate}`;
    
    const grantAmount = subscriptionCreditGrantFor(premiumProductId);

    // We can safely try granting, if it's already granted for this period, it will be skipped by idempotency
    await grantCredits(uid, grantAmount, `Subscription Grant: ${premiumProductId}`, idempotencyKey);
  }

  // Check one-time purchases from non-subscriptions
  const nonSubscriptions = subscriber.non_subscriptions || {};
  for (const [productId, entries] of Object.entries(nonSubscriptions)) {
    const arr = Array.isArray(entries) ? entries : [];
    for (const entry of arr) {
      const transactionId = entry.id || entry.store_transaction_id || entry.purchase_date;
      if (!transactionId) continue;
      
      const pId = normalizeProductId(productId);
      const idempotencyKey = `purchase_${pId}_${transactionId}`;
      
      const { CREDIT_PRODUCTS, COMPATIBILITY_PRODUCT, NATAL_CHART_PRODUCT } = require('../constants');
      
      if (CREDIT_PRODUCTS.has(pId)) {
        await grantCredits(uid, CREDIT_PRODUCTS.get(pId), `Credit Purchase: ${pId}`, idempotencyKey);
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

  const NATAL_CHART_ENTITLEMENT_IDS = (process.env.NATAL_CHART_ENTITLEMENT_ID || 'natal_chart_lifetime')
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

  return true;
}

module.exports = {
  fetchRevenueCatSubscriber,
  reconcileRevenueCatUser,
  normalizeProductId,
  subscriptionPlanForProduct,
  subscriptionCreditGrantFor,
};
