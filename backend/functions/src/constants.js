/**
 * Application-wide Configuration Constants
 */

// 20% bonus applied to all credit purchases and subscription grants
const PURCHASE_BONUS_RATE = 0.20;

function withBonus(amount) {
  return amount + Math.floor(amount * PURCHASE_BONUS_RATE);
}

module.exports = {
  // Credits Configuration
  STARTING_CREDITS: 150,
  QUESTION_COST: 30,
  
  // Bonus Configuration
  PURCHASE_BONUS_RATE,
  withBonus,

  // Ad Configuration
  REWARDED_AD_CREDITS: 10,
  MAX_REWARDED_ADS_PER_DAY: 12, // 12 max as requested by user
  
  // AI Limits (Free vs Pro)
  FREE_DAILY_AI_LIMIT: 20,
  PREMIUM_DAILY_AI_LIMIT: 100,

  // Ephemeris (Prokerala) Limits
  FREE_DAILY_EPHEMERIS_LIMIT: 120,
  PREMIUM_DAILY_EPHEMERIS_LIMIT: 400,

  // Subscription Credit Grants (with 20% bonus)
  WEEKLY_CREDITS: withBonus(120),     // 120 + 24 = 144
  MONTHLY_CREDITS: withBonus(420),    // 420 + 84 = 504
  YEARLY_CREDITS: withBonus(5040),    // 5040 + 1008 = 6048 (Full year with 20% bonus)

  // Premium Product IDs
  PRO_WEEKLY_PRODUCT: 'orbitara_pro_weekly',
  PRO_MONTHLY_PRODUCT: 'orbitara_pro_monthly',
  PRO_ANNUAL_PRODUCT: 'orbitara_pro_annual',
  COMPATIBILITY_PRODUCT: 'orbitara_compatibility_report',
  NATAL_CHART_PRODUCT: 'orbitara_natal_chart_lifetime',
  
  // Premium Config
  PREMIUM_COMPATIBILITY_REPORTS: 2, // Included with Pro

  // Credit packs with 20% bonus (totals match what the wallet receives)
  CREDIT_PRODUCTS: new Map([
    ['credits_100', withBonus(100)],   // 100 + 20 = 120
    ['credits_300', withBonus(300)],   // 300 + 60 = 360
    ['credits_500', withBonus(500)],   // 500 + 100 = 600
    ['credits_1000', withBonus(1000)], // 1000 + 200 = 1200
  ]),
};
