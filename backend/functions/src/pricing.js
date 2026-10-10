/**
 * Orbitara Monetization — single source of truth.
 *
 * Design rule: nothing in this file is a magic number that "should" be profitable.
 * Every model budget is DERIVED from the plan price, the store fee, and the target
 * gross margin. Change a price and the margin floor holds automatically.
 *
 *   budgetUsd = netRevenuePerMonth * (1 - TARGET_GROSS_MARGIN) - NON_MODEL_COGS_PER_MONTH
 *
 * A subscriber who exhausts their monthly budget is NOT blocked — they are
 * transparently routed to the standard model for the rest of the cycle. That keeps
 * the daily-question promise honest while making the margin arithmetically
 * impossible to breach.
 *
 * Plan structure is deliberately three tiers — weekly, monthly, annual. Weekly exists
 * as a price anchor: it makes monthly read as sensible and annual as obvious. No
 * hidden fourth tier, no per-question charge for subscribers.
 */

// Google Play / App Store commission. 15% applies to the first $1M/yr of earnings
// and to all subscriptions after a subscriber's first 12 months.
const STORE_FEE_RATE = 0.15;

// Gross-margin floor we refuse to go below. Set slightly above the 60% business
// target so normal variance in prompt size never pushes a plan under 60%.
const TARGET_GROSS_MARGIN = 0.62;

// Non-model infrastructure cost per subscriber per month: Firestore reads/writes,
// Cloud Functions invocations, and the Prokerala ephemeris quota.
const NON_MODEL_COGS_PER_MONTH = 0.20;

// Lifetime purchases are amortized over this horizon when computing a monthly budget.
const LIFETIME_AMORTIZATION_MONTHS = 36;

const WEEKS_PER_MONTH = 4.3333;
const MONTHS_PER_YEAR = 12;

/**
 * Live plan catalog. `priceUsd` is the storefront price; everything downstream is
 * derived from it. Prices researched Sep 2026 against the category leaders:
 * CHANI $11.99/mo & $107.99/yr, The Pattern $14.99/mo & $83.99/yr,
 * Co-Star $8.99/mo, Sanctuary $14.99/mo & $49.99/yr.
 *
 * Orbitara sits just above CHANI monthly (super-app scope: chart, numerology,
 * tarot, palmistry, Vastu) while undercutting every leader on annual.
 */
const PLANS = {
  weekly: {
    productId: 'orbitara_pro_weekly',
    priceUsd: 6.99,
    periodMonths: 1 / WEEKS_PER_MONTH,
    label: 'Weekly',
  },
  monthly: {
    productId: 'orbitara_pro_monthly',
    priceUsd: 12.99,
    periodMonths: 1,
    label: 'Monthly',
  },
  annual: {
    productId: 'orbitara_pro_annual',
    priceUsd: 79.99,
    periodMonths: MONTHS_PER_YEAR,
    label: 'Annual',
  },
};

/** Gross storefront revenue normalised to one month. */
function monthlyGross(plan) {
  const entry = PLANS[plan] || PLANS.monthly;
  return entry.priceUsd / entry.periodMonths;
}

function netRevenue(grossUsd) {
  return grossUsd * (1 - STORE_FEE_RATE);
}

/** Monthly model spend a plan can absorb while still clearing TARGET_GROSS_MARGIN. */
function deriveBudget(netRevenuePerMonth) {
  const budget = netRevenuePerMonth * (1 - TARGET_GROSS_MARGIN)
    - NON_MODEL_COGS_PER_MONTH
    - cheapOverflowReserve();
  // Floor rather than round: rounding a tenth of a cent *up* would allocate more
  // budget than the margin allows and put the plan a hair under the floor. Always
  // err toward under-allocating.
  return Math.max(0, Math.floor(budget * 1000) / 1000);
}

/** The margin-safe monthly model budget for a plan, in USD. */
function monthlyBudgetForPlan(plan) {
  return deriveBudget(netRevenue(monthlyGross(plan)));
}

/**
 * Real per-million-token costs, inclusive of OpenRouter's ~10% markup over list.
 * Verified Sep 2026: gpt-4o list $2.50/$10.00, gpt-4o-mini list $0.15/$0.60.
 * Gemini Flash figures are estimates — it is only used as a failover path.
 *
 * The dated snapshot ids are the last rungs of the OpenRouter ladders in
 * `aiService.js`. They are priced identically to their unversioned siblings — which
 * is exactly what they are — and they must stay listed here: an unpriced id falls
 * through to `worstKnownRate()`, which would silently over-charge the standard tier
 * by ~17x. A test asserts every ladder rung stays within its canonical price family.
 */
const MODEL_COSTS = {
  // Verified with the provider catalog on 2026-10-10; includes a 10% cost reserve.
  'openai/gpt-5.4': { inputPerM: 2.75, outputPerM: 16.50 },
  'openai/gpt-4o': { inputPerM: 2.75, outputPerM: 11.00 },
  'openai/gpt-4o-2024-11-20': { inputPerM: 2.75, outputPerM: 11.00 },
  'openai/gpt-4o-mini': { inputPerM: 0.165, outputPerM: 0.66 },
  'openai/gpt-4o-mini-2024-07-18': { inputPerM: 0.165, outputPerM: 0.66 },
  'google/gemini-2.5-flash': { inputPerM: 0.33, outputPerM: 2.75 },
};

const DEEP_MODEL = 'openai/gpt-5.4';
const STANDARD_MODEL = 'openai/gpt-4o-mini';
const FAILOVER_MODEL = 'google/gemini-2.5-flash';

/**
 * The model that writes the paid compatibility report.
 *
 * Declared separately from DEEP_MODEL on purpose. DEEP_MODEL serves subscription
 * chat and is a *budget* decision — it is allowed to be downgraded mid-cycle by
 * `budgetService`. This is a $9.99 one-time purchase with its own margin (see
 * `compatibilityReportMargin`), it is never downgraded, and it is never billed
 * against a subscriber's monthly ledger. Tying the two together would mean a
 * subscriber who had used up their chat budget received a visibly worse document
 * than someone who bought the same report on a free account, for the same money.
 *
 * Pinned to a dated snapshot so the prose voice cannot drift under a report the
 * user already paid for and may re-open a year from now. Swapping models is a
 * one-line change here — but the id MUST be an OpenAI one and MUST also be listed
 * in MODEL_COSTS, or `estimateCallCost` prices it at `worstKnownRate()`.
 */
const REPORT_MODEL = 'openai/gpt-4o-2024-11-20';

/** Output-token ceiling per response class. The dominant COGS lever. */
const MAX_OUTPUT_TOKENS = {
  free: 700,
  standard: 900,
  deep: 1400,
  horoscope: 900,
  // The in-app written reading: six chapters at roughly 340 words each.
  //
  // This budget no longer sizes the PDF. The Compatibility and 2027 PDFs are
  // built on-device from computed placements (CompatibilityDocumentBuilder,
  // YearForecast2027DocumentBuilder) and contain no model-written text at all,
  // which is why their COGS is zero and why a generation retry after a failure
  // costs nothing to honour. This ceiling covers the chapters shown in the app.
  report: 3000,
  // The free sample. Writes the opening chapter only — page 1 of the same document,
  // which is then shown sharp while the remaining pages are rendered blurred. The
  // text generated here is *kept* and reused verbatim when the report is bought, so
  // page 1 of the purchased PDF is identical to the page 1 they were shown.
  reportPreview: 500,
};

/**
 * Daily ceilings. Pro is sold as "Up to 15 personal questions a day" — this
 * number IS the product promise, shown on the paywall and Profile. Never call Pro
 * "unlimited". The app's SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS must match.
 */
const PRO_DAILY_QUESTION_CAP = 15;
// Reference ceiling only (not enforced; free questions are bounded by credits). Kept below Pro.
const FREE_DAILY_QUESTION_CAP = 10;
const FREE_DAILY_EPHEMERIS_CAP = 120;
const PRO_DAILY_EPHEMERIS_CAP = 400;

/**
 * First-impression allowance: a new free user's first few readings are served by
 * DEEP_MODEL instead of STANDARD_MODEL.
 *
 * The reasoning is that these specific readings are worth far more than they cost.
 * A first reading is the only one that decides whether someone believes the product
 * is any good — it is what gets screenshotted, what the Play review is written
 * about, and what the subscribe decision is actually made on. Serving the cheapest
 * model at exactly that moment optimises COGS against the one variable that matters
 * more than COGS. This is the concrete fix for "readings feel generic", which is the
 * category's single most common complaint (see BRAND.md §2).
 *
 * The exposure is bounded three ways, which is what makes it safe rather than
 * merely optimistic:
 *   1. It is a lifetime count per account, not a daily one — it cannot recur.
 *   2. It is capped at the `free` output class (700 tokens), not `deep` (1400).
 *   3. It only upgrades the model on readings the user is *already* spending
 *      credits for, so it opens no new abuse surface — a throwaway account still
 *      has to hold credits to ask anything at all, and the credit wallet is the
 *      thing that bounds free usage. The allowance changes quality, not quantity.
 *
 * `welcomeAllowanceCostUsd()` states the total worst-case exposure per account so
 * the number is arithmetic rather than a hunch, and a test asserts it stays trivial.
 */
const FREE_WELCOME_PREMIUM_READINGS = 10;

/**
 * Pro questions per local day answered on DEEP_MODEL before fair-use routing moves the
 * rest of the day to STANDARD_MODEL. Product decision (Sep 2026): the first ten questions
 * a day are the ones a subscriber judges the product on.
 */
const PRO_DAILY_DEEP_QUESTIONS = 10;

/** Total worst-case USD cost of the entire welcome allowance, per account, ever. */
function welcomeAllowanceCostUsd() {
  const perCall = worstCaseCallCost(DEEP_MODEL, 'free');
  // Ceil to the tenth of a cent so the figure never understates the exposure.
  return Math.ceil(FREE_WELCOME_PREMIUM_READINGS * perCall * 1000) / 1000;
}

/**
 * The most expensive rate we know about, used as the price of an *unrecognised*
 * model id. See `estimateCallCost` for why this exists.
 */
function worstKnownRate() {
  return Object.values(MODEL_COSTS).reduce(
    (worst, rate) => ({
      inputPerM: Math.max(worst.inputPerM, rate.inputPerM),
      outputPerM: Math.max(worst.outputPerM, rate.outputPerM),
    }),
    { inputPerM: 0, outputPerM: 0 }
  );
}

/**
 * Estimated USD cost of one call, used for budget accounting.
 *
 * An unrecognised model id is priced at the worst rate we know, NOT at zero.
 * Zero was a latent hole in the margin floor: any model served outside
 * MODEL_COSTS — an operator override via env, a provider-side alias, a failover
 * to a newer id — would record spend of $0, so the monthly budget would never
 * deplete, `resolveModelForUser` would never downgrade, and a subscriber could
 * run unbounded premium calls at a real cost the ledger could not see. The whole
 * point of deriving budgets from price is that the floor cannot be breached, and
 * a silent zero breaks that guarantee precisely when we are least able to notice.
 *
 * Over-charging an unknown model is the safe direction to be wrong in: the worst
 * outcome is that a user is downgraded to the standard model slightly early,
 * which is a disclosed, non-breaking behaviour. Under-charging has no floor.
 */
function estimateCallCost(modelId, inputTokens, outputTokens) {
  const rate = MODEL_COSTS[modelId] || worstKnownRate();
  return (inputTokens / 1e6) * rate.inputPerM + (outputTokens / 1e6) * rate.outputPerM;
}

/** Worst-case cost of a single call at a given response class. */
function worstCaseCallCost(modelId, responseClass = 'standard') {
  const AVG_INPUT_TOKENS = 2000;
  return estimateCallCost(modelId, AVG_INPUT_TOKENS, MAX_OUTPUT_TOKENS[responseClass] || 900);
}

/**
 * Question packs — the non-subscriber path.
 *
 * For people who want more questions but will not take a subscription. Priced per
 * question so the comparison against Pro is unavoidable: the largest pack buys 40
 * questions for $16.99, while $12.99/month buys as many as fair use allows. That
 * contrast is the point — packs capture revenue from subscription-averse users and
 * simultaneously make Pro read as the obvious choice.
 *
 * `productId` values are the live Play Console product IDs. `legacyProductId` is the
 * old `credits_*` SKU, still honoured so any historical transaction keeps granting. Everything the user sees is expressed in
 * questions, because "360 credits" requires arithmetic and "12 questions" does not.
 *
 * COGS is negligible here (free tier runs on STANDARD_MODEL at well under a cent a
 * call), so these are effectively pure margin.
 */
const QUESTION_COST = 1;

const QUESTION_PACKS = [
  { productId: 'orbitara_questions_4_', legacyProductId: 'credits_100', questions: 4, priceUsd: 2.99, label: 'Starter' },
  { productId: 'orbitara_questions_12', legacyProductId: 'credits_300', questions: 12, priceUsd: 6.99, label: 'Seeker' },
  { productId: 'orbitara_questions_20', legacyProductId: 'credits_500', questions: 20, priceUsd: 9.99, label: 'Devoted', popular: true },
  { productId: 'orbitara_questions_40', legacyProductId: 'credits_1000', questions: 40, priceUsd: 16.99, label: 'Luminary' },
];

/** Public shape for the question-pack page: questions, not credits. */
function questionPackCatalog() {
  return QUESTION_PACKS.map((pack) => {
    const questions = pack.questions;
    return {
      productId: pack.productId,
      label: pack.label,
      questions,
      priceUsd: pack.priceUsd,
      pricePerQuestionUsd: Math.round((pack.priceUsd / questions) * 100) / 100,
      popular: Boolean(pack.popular),
    };
  });
}

/**
 * Worst-case cost of the post-budget tail, reserved up front.
 *
 * Once a subscriber exhausts their budget every further answer is served by
 * STANDARD_MODEL — cheap, but not free. Without reserving that tail, a subscriber
 * who hits PRO_DAILY_QUESTION_CAP every day of the month pushes the annual plan to
 * roughly 49% gross margin. Reserving it makes the floor exact: worst-case COGS
 * becomes budget + reserve + infra, which is precisely
 * (1 - TARGET_GROSS_MARGIN) x net revenue.
 */
const DAYS_PER_MONTH = 30;

function cheapOverflowReserve() {
  const perCall = worstCaseCallCost(STANDARD_MODEL, 'standard');
  // Ceil so the reserve is never a fraction of a cent short of the tail it covers.
  return Math.ceil(PRO_DAILY_QUESTION_CAP * DAYS_PER_MONTH * perCall * 1000) / 1000;
}

/**
 * Gross margin for the pathological subscriber: burns the entire premium budget on
 * maximum-length deep readings, then takes every remaining answer in the daily cap
 * on the standard model. Tests assert this stays at or above TARGET_GROSS_MARGIN so
 * the floor is proven rather than asserted in a comment.
 */
function worstCaseMargin(plan) {
  const net = netRevenue(monthlyGross(plan));
  if (net <= 0) return 0;
  const cogs = monthlyBudgetForPlan(plan) + cheapOverflowReserve() + NON_MODEL_COGS_PER_MONTH;
  return (net - cogs) / net;
}

/**
 * How many premium-model answers a plan funds per month before the transparent
 * downgrade to STANDARD_MODEL kicks in. Reported to the client for honest copy.
 */
function premiumCallsFundedByPlan(plan) {
  const perCall = worstCaseCallCost(DEEP_MODEL, 'deep');
  if (perCall <= 0) return 0;
  return Math.floor(monthlyBudgetForPlan(plan) / perCall);
}

/**
 * The paid compatibility report — a one-time purchase, priced here rather than
 * only in the store console.
 *
 * The store is where the price is *charged*; this is where it is *justified*. Every
 * other price in this file has its margin proven by a test, and an item that lived
 * only in RevenueCat would be the one product nobody could check. `priceUsd` must be
 * kept in step with the Play Console SKU `orbitara_compatibility_report`; a test
 * asserts the margin, not the synchronisation, so treat the console as a mirror of
 * this constant and never the reverse.
 *
 * There are exactly two ways to obtain a report: buy it, or complete a 30-day
 * streak. It is deliberately NOT bundled with Pro. Weekly Pro is $6.99 — less than
 * this report — so bundling even one copy would have meant the cheapest
 * subscription strictly dominated the standalone purchase and nobody would ever
 * have bought one. The streak path is the other half of that decision: it gives the
 * report a second, unpaid price denominated in 30 days of returning to the app,
 * which is worth more than $9.99 in retention and costs us `reportCostUsd()`.
 */
const COMPATIBILITY_REPORT_PRICE_USD = 9.99;

/**
 * The paid 2027 Celestial Year-Ahead Forecast Dossier — an 8-page standalone
 * digital keepsake, priced at $14.99.
 *
 * Mapped from the user's exact natal chart and the 2027 ephemeris.
 * Rendered on-device as an archival vector PDF. Like the compatibility report,
 * it is a one-time purchase with its own margin (>95%) and is never billed
 * against a subscriber's monthly chat budget.
 */
const FORECAST_2027_PRICE_USD = 14.99;

/**
 * Prompt size for a report call.
 *
 * Larger than the 2,000-token figure `worstCaseCallCost` assumes for chat, because
 * the report prompt carries both charts, four facet scores with their notes, the
 * house overlay, the elemental and modality dynamics, and the voice instructions.
 * Stated explicitly so the report's margin is not silently understated by borrowing
 * chat's smaller estimate.
 */
const REPORT_INPUT_TOKENS = 3000;

/**
 * Worst-case model cost of one report, in USD, including its free sample.
 *
 * Counts the preview call even though most previews never convert: the preview is
 * generated from the buyer's own chart before any money changes hands, so its cost
 * belongs to the report's unit economics rather than to marketing. Pricing the pair
 * together is what makes `compatibilityReportMargin()` honest — a margin computed on
 * the purchase call alone would ignore every sample we gave away.
 */
function reportCostUsd() {
  const preview = estimateCallCost(
    REPORT_MODEL, REPORT_INPUT_TOKENS, MAX_OUTPUT_TOKENS.reportPreview
  );
  const full = estimateCallCost(
    REPORT_MODEL, REPORT_INPUT_TOKENS, MAX_OUTPUT_TOKENS.report
  );
  // Ceil to the tenth of a cent so the figure never understates the exposure.
  return Math.ceil((preview + full) * 1000) / 1000;
}

/**
 * Cost of a sample that never converts. Reported separately because this is the
 * number that decides whether the free preview can be given away without a gate.
 */
function reportPreviewCostUsd() {
  const preview = estimateCallCost(
    REPORT_MODEL, REPORT_INPUT_TOKENS, MAX_OUTPUT_TOKENS.reportPreview
  );
  return Math.ceil(preview * 1000) / 1000;
}

/**
 * Gross margin on one purchased report, net of store fee and model cost.
 *
 * The PDF itself is rendered on-device from vectors, so there is no server render,
 * no storage of a rasterised artefact, and no per-download cost — the only COGS is
 * the text. A test asserts this clears TARGET_GROSS_MARGIN by a wide enough margin
 * that the report can absorb many unconverted previews and still be the highest-
 * margin line in the app.
 */
function compatibilityReportMargin() {
  const net = netRevenue(COMPATIBILITY_REPORT_PRICE_USD);
  if (net <= 0) return 0;
  return (net - reportCostUsd()) / net;
}

/**
 * How many free samples one purchased report pays for.
 *
 * The conversion-rate ceiling stated as arithmetic: if fewer than one in this many
 * preview viewers buys, the line stops being profitable. It is a large number, which
 * is the entire argument for showing the sample to everyone with no gate.
 */
function previewsFundedPerSale() {
  const perPreview = reportPreviewCostUsd();
  if (perPreview <= 0) return 0;
  return Math.floor((netRevenue(COMPATIBILITY_REPORT_PRICE_USD) - reportCostUsd()) / perPreview);
}

/**
 * Gross margin on one purchased 2027 Forecast Dossier.
 *
 * Priced with the same `reportCostUsd()` as the compatibility line, which is
 * conservative to the point of being wrong in our favour: the 2027 PDF is
 * generated entirely on-device from `Transit2027Engine`, so it makes no model
 * call at all. Charging it a full report's token cost keeps the margin floor
 * honest if a written section is ever added, and understates the margin until
 * then.
 */
function forecast2027Margin() {
  const net = netRevenue(FORECAST_2027_PRICE_USD);
  if (net <= 0) return 0;
  return (net - reportCostUsd()) / net;
}

module.exports = {
  STORE_FEE_RATE,
  TARGET_GROSS_MARGIN,
  NON_MODEL_COGS_PER_MONTH,
  LIFETIME_AMORTIZATION_MONTHS,
  WEEKS_PER_MONTH,
  MONTHS_PER_YEAR,
  DAYS_PER_MONTH,
  PLANS,
  MODEL_COSTS,
  DEEP_MODEL,
  STANDARD_MODEL,
  FAILOVER_MODEL,
  REPORT_MODEL,
  MAX_OUTPUT_TOKENS,
  PRO_DAILY_QUESTION_CAP,
  FREE_DAILY_QUESTION_CAP,
  FREE_DAILY_EPHEMERIS_CAP,
  PRO_DAILY_EPHEMERIS_CAP,
  FREE_WELCOME_PREMIUM_READINGS,
  PRO_DAILY_DEEP_QUESTIONS,
  welcomeAllowanceCostUsd,
  worstKnownRate,
  monthlyGross,
  netRevenue,
  deriveBudget,
  monthlyBudgetForPlan,
  estimateCallCost,
  worstCaseCallCost,
  cheapOverflowReserve,
  worstCaseMargin,
  premiumCallsFundedByPlan,
  QUESTION_COST,
  QUESTION_PACKS,
  questionPackCatalog,
  COMPATIBILITY_REPORT_PRICE_USD,
  FORECAST_2027_PRICE_USD,
  REPORT_INPUT_TOKENS,
  reportCostUsd,
  reportPreviewCostUsd,
  compatibilityReportMargin,
  forecast2027Margin,
  previewsFundedPerSale,
};
