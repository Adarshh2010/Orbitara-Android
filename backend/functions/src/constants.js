/**
 * Application-wide Configuration Constants
 *
 * Monetization model (v2 — replaces the metered-Pro credit system):
 *
 *   Free tier   → question packs. 5 to start, 1 per question, topped up by 
 *                 question packs. Standard model, 20 questions/day ceiling.
 *   Pro tier    → questions are unmetered up to a disclosed
 *                 30/day fair-use bound, answered by the premium model until the
 *                 plan's derived budget is spent (see pricing.js), then by the
 *                 standard model. Never blocked, never asked to do arithmetic.
 */

const pricing = require('./pricing');

// 20% bonus applied to all credit purchases
const PURCHASE_BONUS_RATE = 0.20;

function withBonus(amount) {
  return amount + Math.floor(amount * PURCHASE_BONUS_RATE);
}

module.exports = {
  // Questions Configuration (free tier only)
  STARTING_QUESTIONS: 5,
  QUESTION_COST: 1,

  // Bonus Configuration
  PURCHASE_BONUS_RATE,
  withBonus,


  // Fair-use daily ceilings. Enforced in index.js; disclosed in the paywall.
  FREE_DAILY_AI_LIMIT: pricing.FREE_DAILY_QUESTION_CAP,
  PREMIUM_DAILY_AI_LIMIT: pricing.PRO_DAILY_QUESTION_CAP,

  // Ephemeris (Prokerala) Limits
  FREE_DAILY_EPHEMERIS_LIMIT: pricing.FREE_DAILY_EPHEMERIS_CAP,
  PREMIUM_DAILY_EPHEMERIS_LIMIT: pricing.PRO_DAILY_EPHEMERIS_CAP,

  // Premium Product IDs — three plans only. Weekly is the price anchor.
  PRO_WEEKLY_PRODUCT: pricing.PLANS.weekly.productId,
  PRO_MONTHLY_PRODUCT: pricing.PLANS.monthly.productId,
  PRO_ANNUAL_PRODUCT: pricing.PLANS.annual.productId,
  COMPATIBILITY_PRODUCT: 'orbitara_compatibility_report',
  FORECAST_2027_PRODUCT: 'orbitara_forecast_2027',
  NATAL_CHART_PRODUCT: 'orbitara_natal_chart_lifetime',
  // Consumable: one extra change of "your person" beyond the free 2 per rolling 15 days.
  PARTNER_CHANGE_PRODUCT: 'orbitara_partner_change',

  // ───────────────────────────────────────────────────────────────────────────
  //  REMOVED: PREMIUM_COMPATIBILITY_REPORTS: 2, // Included with Pro
  //
  //  Pro no longer includes any compatibility reports. There are exactly two ways
  //  to obtain one: buy it ($9.99, one-time, consumable — see
  //  pricing.COMPATIBILITY_REPORT_PRICE_USD), or complete a 30-day streak.
  //
  //  Why the bundle had to go: weekly Pro is $6.99 and granted two reports the
  //  moment it activated. A rational buyer who wanted one report bought the
  //  cheaper subscription instead, got two, and cancelled — so the $9.99 SKU was
  //  unsellable by construction, and the subscription was being used as a
  //  discounted vending machine for the thing it was supposed to advertise. The
  //  report is now the only product in the app with no subscription substitute,
  //  which is what lets it be priced on its own worth.
  //
  //  Keeping a constant pinned to 0 was the obvious alternative and was rejected:
  //  a live constant invites being edited back, and every reader of it would have
  //  had to keep a branch that can no longer be reached. The grant is gone
  //  structurally rather than numerically. `monetization.test.js` asserts that no
  //  subscription product carries a report grant.
  // ───────────────────────────────────────────────────────────────────────────

  // Question packs — the non-subscriber path. Product IDs are the live Play SKUs
  // (orbitara_questions_*); legacy `credits_*` IDs still grant and the UI always speaks in questions.
  // Derived from pricing.QUESTION_PACKS so there is exactly one source of truth.
  QUESTION_PRODUCTS: new Map(
    pricing.QUESTION_PACKS.flatMap((pack) => [
      [pack.productId, pack.questions],
      ...(pack.legacyProductId ? [[pack.legacyProductId, pack.questions]] : []),
    ])
  ),
};
