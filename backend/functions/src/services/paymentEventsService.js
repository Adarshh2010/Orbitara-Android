/**
 * The RevenueCat webhook's bookkeeping for the Control Center.
 *
 * The webhook's job is still to reconcile entitlements (subscriptionService). This module
 * additionally keeps a record of what RevenueCat told us, so the dashboard can show
 * purchases, refunds and failed payments without calling RevenueCat for every page:
 *
 *  - `payment_events/{event.id}`  one document per RevenueCat event, written once. A
 *                                 redelivered event (RevenueCat retries on any non-2xx)
 *                                 finds its document and changes nothing.
 *  - `revenue_daily/{YYYY-MM-DD}` counters, incremented in the same transaction that
 *                                 creates the event document, so a retry never counts twice.
 *  - `subscriptions/{uid}`        the latest known subscription state, applied only when the
 *                                 event is newer than the last one applied (webhooks can
 *                                 arrive out of order).
 *
 * Sandbox and TEST events are recorded (support needs to see them) but never counted as
 * revenue.
 */

const crypto = require('node:crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { utcDateId } = require('../time');
const pricing = require('../pricing');

const PRODUCT_LABELS = {
  orbitara_pro_weekly: 'Pro Weekly',
  orbitara_pro_monthly: 'Pro Monthly',
  orbitara_pro_annual: 'Pro Yearly',
  orbitara_compatibility_report: 'Compatibility Report',
  orbitara_natal_chart_lifetime: 'Natal Chart',
  orbitara_forecast_2027: 'Your 2027',
  orbitara_partner_change: 'Partner Change',
};
for (const pack of pricing.QUESTION_PACKS) {
  PRODUCT_LABELS[pack.productId] = `${pack.questions} Questions`;
  if (pack.legacyProductId) PRODUCT_LABELS[pack.legacyProductId] = `${pack.questions} Questions`;
}

const PAID_TYPES = new Set(['INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE']);

/** `orbitara_pro_annual:yearly-base` → `orbitara_pro_annual`. */
function normalizeProductId(productId) {
  return typeof productId === 'string' ? productId.split(':')[0].trim() : '';
}

/** weekly | monthly | yearly, or null for one-time products. */
function periodForProduct(productId) {
  const id = normalizeProductId(productId);
  if (id === 'orbitara_pro_weekly') return 'weekly';
  if (id === 'orbitara_pro_monthly') return 'monthly';
  if (id === 'orbitara_pro_annual') return 'yearly';
  if (/^orbitara_pro_/.test(id)) {
    if (/week/.test(id)) return 'weekly';
    if (/annual|year/.test(id)) return 'yearly';
    return 'monthly';
  }
  return null;
}

function productLabel(productId) {
  const id = normalizeProductId(productId);
  if (PRODUCT_LABELS[id]) return PRODUCT_LABELS[id];
  const pack = /^orbitara_questions_(\d+)/.exec(id);
  if (pack) return `${pack[1]} Questions`;
  return id || 'Unknown product';
}

/** subscription | one_time | consumable */
function productType(productId) {
  const id = normalizeProductId(productId);
  if (periodForProduct(id)) return 'subscription';
  if (id === 'orbitara_natal_chart_lifetime' || id === 'orbitara_forecast_2027') return 'one_time';
  return 'consumable';
}

function isRefund(event) {
  return event.type === 'CANCELLATION'
    && (event.cancel_reason === 'CUSTOMER_SUPPORT' || Number(event.price) < 0);
}

/**
 * The payment_events status for a RevenueCat event:
 * completed | refunded | failed | cancelled | expired | trial | renewal | pending
 */
function statusForEvent(event) {
  const isTrial = event.period_type === 'TRIAL';
  switch (event.type) {
    case 'INITIAL_PURCHASE': return isTrial ? 'trial' : 'completed';
    case 'RENEWAL': return 'renewal';
    case 'NON_RENEWING_PURCHASE': return 'completed';
    case 'UNCANCELLATION': return 'completed';
    case 'CANCELLATION': return isRefund(event) ? 'refunded' : 'cancelled';
    case 'BILLING_ISSUE': return 'failed';
    case 'EXPIRATION': return 'expired';
    case 'SUBSCRIPTION_PAUSED': return 'cancelled';
    case 'PRODUCT_CHANGE':
    case 'TRANSFER':
    case 'TEST':
    default:
      return 'pending';
  }
}

/** The subscriptions/{uid} status an event implies, or null when it implies none. */
function subscriptionStatusForEvent(event) {
  switch (event.type) {
    case 'INITIAL_PURCHASE': return event.period_type === 'TRIAL' ? 'trial' : 'active';
    case 'RENEWAL':
    case 'UNCANCELLATION': return 'active';
    case 'PRODUCT_CHANGE': return null;
    case 'CANCELLATION':
    case 'SUBSCRIPTION_PAUSED': return 'cancelled';
    case 'BILLING_ISSUE': return 'billing_issue';
    case 'EXPIRATION': return 'expired';
    default: return null;
  }
}

/** The user an event is about. TRANSFER events name the receiving user instead. */
function uidForEvent(event) {
  if (typeof event.app_user_id === 'string' && event.app_user_id) return event.app_user_id;
  if (Array.isArray(event.transferred_to) && typeof event.transferred_to[0] === 'string') {
    return event.transferred_to[0];
  }
  return '';
}

function num(v) {
  if (v == null || v === '' || typeof v === 'boolean') return null;
  const n = Number(v);
  return Number.isFinite(n) ? n : null;
}

function str(v, max = 200) {
  return typeof v === 'string' ? v.slice(0, max) : null;
}

/** The stored document for one event (no PII: RevenueCat ids, product, money, store). */
function buildEventDoc(event) {
  const atMs = num(event.event_timestamp_ms) || num(event.purchased_at_ms) || Date.now();
  const productId = normalizeProductId(event.product_id);
  const doc = {
    id: String(event.id),
    at: new Date(atMs),
    atMs,
    dateId: utcDateId(new Date(atMs)),
    type: str(event.type, 40) || 'UNKNOWN',
    uid: uidForEvent(event),
    productId,
    productLabel: productLabel(productId),
    period: periodForProduct(productId),
    store: str(event.store, 40),
    environment: str(event.environment, 20) || 'PRODUCTION',
    transactionId: str(event.transaction_id),
    originalTransactionId: str(event.original_transaction_id),
    amount: num(event.price_in_purchased_currency),
    currency: str(event.currency, 8),
    amountUsd: num(event.price),
    status: statusForEvent(event),
    isTrial: event.period_type === 'TRIAL',
    receivedAtMs: Date.now(),
  };
  if (event.cancel_reason) doc.cancelReason = str(event.cancel_reason, 60);
  if (event.expiration_reason) doc.expirationReason = str(event.expiration_reason, 60);
  const exp = num(event.expiration_at_ms);
  if (exp) doc.expirationAtMs = exp;
  const purchased = num(event.purchased_at_ms);
  if (purchased) doc.purchasedAtMs = purchased;
  if (event.type === 'PRODUCT_CHANGE' && event.new_product_id) {
    doc.newProductId = normalizeProductId(event.new_product_id);
  }
  return doc;
}

/** Increments for revenue_daily, or null when the event does not count (sandbox, TEST). */
function revenueDelta(doc) {
  if (doc.type === 'TEST' || doc.environment === 'SANDBOX') return null;
  const inc = (n) => FieldValue.increment(n);
  const delta = {};
  const usd = doc.amountUsd || 0;
  if (PAID_TYPES.has(doc.type) && !doc.isTrial && usd > 0) {
    delta.grossUsd = inc(usd);
    delta.purchases = inc(1);
    if (doc.productId) delta.byProduct = { [doc.productId]: { usd: inc(usd), n: inc(1) } };
  }
  if (doc.type === 'INITIAL_PURCHASE') {
    if (doc.isTrial) delta.trials = inc(1);
    else if (doc.period) delta.newSubscriptions = inc(1);
  }
  if (doc.type === 'RENEWAL') delta.renewals = inc(1);
  if (doc.status === 'refunded') {
    delta.refunds = inc(1);
    delta.refundsUsd = inc(Math.abs(usd));
  } else if (doc.type === 'CANCELLATION') {
    delta.cancellations = inc(1);
  }
  if (doc.type === 'BILLING_ISSUE') delta.failed = inc(1);
  return Object.keys(delta).length ? delta : null;
}

/**
 * Records one RevenueCat event. Idempotent on event.id.
 * @returns {Promise<{recorded: boolean, duplicate?: boolean, reason?: string}>}
 */
async function recordRevenueCatEvent(event) {
  if (!event || typeof event !== 'object' || !event.id) return { recorded: false, reason: 'no event id' };
  const db = getFirestore();
  const doc = buildEventDoc(event);
  const eventRef = db.collection('payment_events').doc(String(event.id).slice(0, 200).replace(/\//g, '_'));
  const dayRef = db.collection('revenue_daily').doc(doc.dateId);
  const subStatus = doc.period ? subscriptionStatusForEvent(event) : null;
  const subRef = doc.uid && doc.period ? db.collection('subscriptions').doc(doc.uid) : null;
  // Audience evidence is optional bookkeeping. Missing metadata must not prevent a real
  // receipt from being recorded, and a later profile must not be substituted for it.
  let audienceAccount = null;
  if (typeof doc.uid === 'string' && doc.uid.length <= 128 && doc.uid && !doc.uid.includes('/')) {
    try {
      const account = await db.collection('users').doc(doc.uid).get();
      if (account.exists) audienceAccount = account.data();
    } catch (error) { console.warn('[payment-audience] capture unavailable', error.code || 'unknown'); }
  }
  doc.audience = require('../telemetry/audience').snapshot({}, audienceAccount || {});
  doc.audienceBasis = audienceAccount ? 'account_at_webhook' : 'unavailable';
  doc.audienceCapturedAtMs = Date.now();

  return db.runTransaction(async (t) => {
    const existing = await t.get(eventRef);
    if (existing.exists) return { recorded: false, duplicate: true };
    const sub = subRef ? await t.get(subRef) : null;

    t.set(eventRef, doc);
    const delta = revenueDelta(doc);
    if (delta) t.set(dayRef, { dateId: doc.dateId, ...delta }, { merge: true });

    if (subRef && doc.environment !== 'SANDBOX' && doc.type !== 'TEST') {
      const prev = sub && sub.exists ? sub.data() : {};
      if (!(prev.lastEventAtMs > doc.atMs)) {
        const productId = doc.newProductId || doc.productId;
        const patch = {
          uid: doc.uid,
          productId,
          period: periodForProduct(productId) || doc.period,
          lastEventType: doc.type,
          lastEventAtMs: doc.atMs,
          updatedAtMs: Date.now(),
        };
        if (subStatus) patch.status = subStatus;
        if (doc.expirationAtMs) patch.expiresAtMs = doc.expirationAtMs;
        if (event.type === 'INITIAL_PURCHASE' || !prev.startedAtMs) {
          patch.startedAtMs = doc.purchasedAtMs || doc.atMs;
        }
        if (['INITIAL_PURCHASE', 'RENEWAL', 'UNCANCELLATION'].includes(event.type)) patch.willRenew = true;
        if (['CANCELLATION', 'EXPIRATION', 'SUBSCRIPTION_PAUSED'].includes(event.type)) patch.willRenew = false;
        if (doc.store) patch.store = doc.store;
        t.set(subRef, patch, { merge: true });
      }
    }
    return { recorded: true };
  });
}

/** sha256(uid) prefix, used when a user's payment history is kept after erasure. */
function uidHash(uid) {
  return crypto.createHash('sha256').update(String(uid)).digest('hex').slice(0, 16);
}

/** The dashboard's Purchase shape for a payment_events document. */
function toPurchase(id, d, userEmail = null) {
  const apiStatus = {
    completed: 'completed', trial: 'completed', renewal: 'completed',
    refunded: 'refunded', failed: 'failed', pending: 'pending',
    cancelled: 'cancelled', expired: 'cancelled',
  }[d.status] || 'pending';
  return {
    id,
    transactionId: d.transactionId || null,
    uid: d.uid || null,
    userEmail,
    productId: d.productId || null,
    productLabel: d.productLabel || productLabel(d.productId),
    amount: d.amount ?? null,
    currency: d.currency || null,
    amountUsd: d.amountUsd ?? null,
    at: new Date(d.atMs || 0).toISOString(),
    store: d.store || null,
    status: apiStatus,
    eventType: d.type || null,
    environment: d.environment || null,
    isTrial: d.isTrial === true,
  };
}

module.exports = {
  PRODUCT_LABELS,
  PAID_TYPES,
  normalizeProductId,
  periodForProduct,
  productLabel,
  productType,
  statusForEvent,
  subscriptionStatusForEvent,
  uidForEvent,
  buildEventDoc,
  revenueDelta,
  recordRevenueCatEvent,
  toPurchase,
  uidHash,
};
