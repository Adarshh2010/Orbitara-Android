/**
 * Application-wide Configuration Constants
 */
module.exports = {
  // Credits Configuration
  STARTING_CREDITS: 150,
  QUESTION_COST: 30,
  
  // Ad Configuration
  REWARDED_AD_CREDITS: 10,
  MAX_REWARDED_ADS_PER_DAY: 12, // 12 max as requested by user
  
  // AI Limits (Free vs Pro)
  FREE_DAILY_AI_LIMIT: 20,
  PREMIUM_DAILY_AI_LIMIT: 100,

  // Ephemeris (Prokerala) Limits
  FREE_DAILY_EPHEMERIS_LIMIT: 120,
  PREMIUM_DAILY_EPHEMERIS_LIMIT: 400,

  // Subscription Credit Grants
  WEEKLY_CREDITS: 120,
  MONTHLY_CREDITS: 420,
  YEARLY_CREDITS: 504,

  // Premium Product IDs
  PRO_WEEKLY_PRODUCT: 'orbitara_pro_weekly',
  PRO_MONTHLY_PRODUCT: 'orbitara_pro_monthly',
  PRO_ANNUAL_PRODUCT: 'orbitara_pro_annual',
  COMPATIBILITY_PRODUCT: 'orbitara_compatibility_report',
  NATAL_CHART_PRODUCT: 'orbitara_natal_chart_lifetime',
  
  // Premium Config
  PREMIUM_COMPATIBILITY_REPORTS: 2, // Included with Pro

  CREDIT_PRODUCTS: new Map([
    ['credits_100', 100],
    ['credits_300', 320],
    ['credits_500', 550],
    ['credits_1000', 1150],
  ]),
};
