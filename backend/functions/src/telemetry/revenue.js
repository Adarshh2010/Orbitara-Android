/**
 * Revenue math for the Control Center, over the payment data A2's RevenueCat webhook
 * writes (DATA.md "Payments": revenue_daily, payment_events, subscriptions).
 *
 * Definitions (documented here because the dashboard shows them as plain numbers):
 *   - Revenue: gross store revenue in USD (revenue_daily.grossUsd); refunds are separate.
 *   - MRR: every subscription still paid for today (status active, or cancelled = will not
 *     renew but paid through expiresAtMs; trials and billing issues excluded), at its last
 *     known USD price from payment_events, normalised to a month:
 *     weekly × 4.345, monthly × 1, yearly ÷ 12.
 *   - ARPU = revenue in range / users active in range.
 *   - ARPPU = revenue in range / distinct paying users in range.
 *   - Conversion joins paying users to their signup dates; existing payers are excluded.
 *   - Renewals are observed payment events. Cancellation intent is not expired access.
 *     A paid-retention rate requires historical cohort states and is not inferred here.
 *
 * Optional: with REVENUECAT_V2_SECRET and REVENUECAT_PROJECT_ID set, RevenueCat's own
 * overview metrics (API v2) are fetched (cached 5 min) and preferred for MRR.
 */

const { getFirestore } = require('firebase-admin/firestore');
const pricing = require('../pricing');
const { num, toMs: timestampMs, DAY_MS } = require('./util');

const WEEKS_PER_MONTH = 4.345;
const PAID_STATUSES = new Set(['completed', 'renewal']);
const MRR_STATUSES = new Set(['active', 'cancelled']);
const PRO_STATUSES = new Set(['active', 'trial', 'cancelled', 'billing_issue']);
const RC_CACHE_MS = 5 * 60 * 1000;
const isProduction = (e) => String(e.environment || '').toUpperCase() !== 'SANDBOX' && !e.isSandbox && !e.is_sandbox;

/** weekly | monthly | yearly | null, from the stored period or the product id. */
function periodOf(sub) {
  const p = String((sub && sub.period) || '').toLowerCase();
  if (['weekly', 'week', 'p1w'].includes(p)) return 'weekly';
  if (['monthly', 'month', 'p1m'].includes(p)) return 'monthly';
  if (['yearly', 'annual', 'year', 'p1y'].includes(p)) return 'yearly';
  const id = String((sub && sub.productId) || '').toLowerCase();
  if (/week/.test(id)) return 'weekly';
  if (/month/.test(id)) return 'monthly';
  if (/year|annual/.test(id)) return 'yearly';
  return null;
}

function toMonthly(amountUsd, period) {
  const a = num(amountUsd);
  if (period === 'weekly') return a * WEEKS_PER_MONTH;
  if (period === 'monthly') return a;
  if (period === 'yearly') return a / 12;
  return null;
}

function productLabel(productId) {
  const plan = Object.values(pricing.PLANS).find((p) => p.productId === productId);
  if (plan) return `Pro ${plan.label}`;
  let packs = [];
  try { packs = typeof pricing.questionPackCatalog === 'function' ? pricing.questionPackCatalog() : []; } catch (_) { packs = []; }
  const pack = packs.find((p) => p.productId === productId);
  if (pack) return `${pack.label} questions pack`;
  if (/compat/i.test(productId)) return 'Compatibility report';
  if (/natal/i.test(productId)) return 'Natal chart report';
  if (/2027|forecast/i.test(productId)) return '2027 forecast';
  return productId;
}

/**
 * Last known USD price per uid and per product, from paid payment events. Pure.
 * @param {object[]} events payment_events docs
 */
function lastPrices(events) {
  const byUid = new Map();
  const byProduct = new Map();
  const sorted = [...events].sort((a, b) => num(a.atMs) - num(b.atMs));
  for (const e of sorted) {
    if (!isProduction(e) || !PAID_STATUSES.has(e.status) || !(num(e.amountUsd) > 0)) continue;
    if (e.uid) byUid.set(`${e.uid}|${e.productId || ''}`, num(e.amountUsd));
    if (e.productId) byProduct.set(e.productId, num(e.amountUsd));
  }
  return { byUid, byProduct };
}

/**
 * MRR from subscription states. Pure.
 * @returns {{ mrrUsd: number, counted: number, priceUnknown: number, active: number }}
 */
function computeMrr(subscriptions, prices, now = Date.now()) {
  let mrrUsd = 0;
  let counted = 0;
  let priceUnknown = 0;
  let active = 0;
  for (const s of subscriptions) {
    if (!isProduction(s) || !MRR_STATUSES.has(s.status) || !(num(s.expiresAtMs) > now)) continue;
    active += 1;
    const period = periodOf(s);
    // Regional and introductory prices belong to the payer. Another buyer's
    // price or the USD reference catalog is not evidence of this subscription's price.
    const amount = prices.byUid.get(`${s.uid}|${s.productId || ''}`);
    const monthly = amount == null ? null : toMonthly(amount, period);
    if (monthly == null) {
      priceUnknown += 1;
      continue;
    }
    mrrUsd += monthly;
    counted += 1;
  }
  return { mrrUsd, counted, priceUnknown, active };
}

/** True once any payment data has been written (the webhook is connected). */
async function revenueConnected(db = getFirestore()) {
  for (const name of ['revenue_daily', 'payment_events', 'subscriptions']) {
    const snap = await db.collection(name).limit(1).get();
    if (!snap.empty) return true;
  }
  return false;
}

/** Subscriptions not yet expired at `sinceMs` (bounded). */
async function subscriptionsSince(sinceMs, db = getFirestore()) {
  const snap = await db.collection('subscriptions').where('expiresAtMs', '>', sinceMs).limit(20000).get();
  return snap.docs.map((d) => d.data());
}

/** Every recorded payment event in [fromMs, toMs), with stable cursor pagination. */
async function paymentEvents(fromMs, toMs, db = getFirestore()) {
  const { allDocuments } = require('../admin/dataReads');
  const snap = await allDocuments(db.collection('payment_events').where('atMs', '>=', fromMs).where('atMs', '<', toMs).orderBy('atMs'));
  return snap.docs.map((d) => d.data()).filter(isProduction);
}

/** Distinct uids that paid in a list of payment events. */
function payingUids(events) {
  const out = new Set();
  for (const e of events) if (isProduction(e) && PAID_STATUSES.has(e.status) && num(e.amountUsd) > 0 && e.uid) out.add(e.uid);
  return out;
}

/** Bounded join for users who signed up and paid within the same selected dates. */
async function newPayingUsers(events, fromMs, toMs, db = getFirestore()) {
  const uids = [...payingUids(events)];
  if (uids.length > 2000) return { count: null, unknownSignup: 0, sampled: true };
  const users = await Promise.all(uids.map((uid) => db.collection('users').doc(uid).get()));
  let count = 0;
  let unknownSignup = 0;
  for (const user of users) {
    const signup = user.exists ? timestampMs(user.data().signupAt) : null;
    if (!signup) unknownSignup += 1;
    else if (signup >= fromMs && signup < toMs) count += 1;
  }
  return { count, unknownSignup, sampled: false };
}

async function mrrNow(now = Date.now(), db = getFirestore()) {
  const [subs, events] = await Promise.all([
    subscriptionsSince(now, db),
    paymentEvents(now - 400 * DAY_MS, now + 1, db),
  ]);
  return computeMrr(subs, lastPrices(events), now);
}

function proSubscriberCount(subs, now = Date.now()) {
  return subs.filter((s) => isProduction(s) && PRO_STATUSES.has(s.status) && num(s.expiresAtMs) > now).length;
}

// ── RevenueCat API v2 (optional) ────────────────────────────────────────────────

let rcCache = { at: 0, value: null };

/**
 * RevenueCat overview metrics, or null when not configured or unavailable.
 * The secret is only sent to api.revenuecat.com and never logged or returned.
 */
async function revenueCatOverview({ now = Date.now(), fetchImpl = global.fetch } = {}) {
  const secret = require('../envSecret').envSecret('REVENUECAT_V2_SECRET');
  const project = process.env.REVENUECAT_PROJECT_ID;
  if (!secret || !project) return null;
  if (rcCache.value && now - rcCache.at < RC_CACHE_MS) return rcCache.value;
  try {
    const res = await fetchImpl(`https://api.revenuecat.com/v2/projects/${encodeURIComponent(project)}/metrics/overview`, {
      headers: { Authorization: `Bearer ${secret}`, Accept: 'application/json' },
      signal: AbortSignal.timeout(5000),
    });
    if (!res.ok) throw new Error(`RevenueCat ${res.status}`);
    const data = await res.json();
    const metrics = Array.isArray(data && data.metrics) ? data.metrics : [];
    const pick = (id) => {
      const m = metrics.find((x) => x && x.id === id);
      return m && Number.isFinite(Number(m.value)) ? Number(m.value) : null;
    };
    const value = {
      mrr: pick('mrr'),
      revenue: pick('revenue'),
      activeSubscriptions: pick('active_subscriptions'),
      activeTrials: pick('active_trials'),
    };
    rcCache = { at: now, value };
    return value;
  } catch (error) {
    console.warn('[revenue] RevenueCat overview unavailable:', error && error.message);
    return null;
  }
}

function _resetRcCache() {
  rcCache = { at: 0, value: null };
}

module.exports = {
  WEEKS_PER_MONTH,
  periodOf,
  toMonthly,
  lastPrices,
  computeMrr,
  newPayingUsers,
  revenueConnected,
  subscriptionsSince,
  paymentEvents,
  payingUids,
  mrrNow,
  proSubscriberCount,
  productLabel,
  revenueCatOverview,
  _resetRcCache,
};
