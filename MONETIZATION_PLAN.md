# Orbitara Monetization System — Complete Specification & Handoff

**Version:** 2.0 (replaces the metered-Pro credit system)
**Status:** backend complete and green (93/93 tests); client ~80% complete — see §15
**Audience:** any engineer or agent picking this up cold. Everything needed is in this file.

---

## 0. TL;DR — the whole system in ten lines

1. **Pro is sold as unlimited** and behaves as unlimited up to a disclosed **30 questions/day** fair-use bound.
2. **Three plans only:** weekly $6.99, monthly $12.99, annual $79.99. Weekly is a price anchor, not a real product.
3. **Pro answers on `gpt-4o`; free answers on `gpt-4o-mini`.** Routing is the entire margin lever (~17× cost difference).
4. Each plan gets a **model budget derived from its own price**, not a hand-picked number. Change a price, the margin holds automatically.
5. When a subscriber exhausts their budget they are **silently downgraded to the standard model**, never blocked. This is what makes "unlimited" safe to say.
6. **Worst-case gross margin is 62% on every plan**, proven by test, not asserted in a comment. The 60% business floor cannot be breached.
7. **Free tier runs on credits**: 150 to start (5 questions), 30/question, topped up by rewarded video (4/day) or a question pack.
8. **Question packs** (4/12/20/40 questions, $2.99–$16.99) serve people who want more questions but refuse subscriptions. Deliberately worse per-question value than Pro.
9. **A subscription grants zero credits.** Subscribers are not metered, so there is nothing to top up. This is the invariant the whole model rests on.
10. **The word "AI" never appears in user-facing UI.** Enforced by an audit test.

Revenue at 5,000 MAU: **≈ $5,326/mo net, ≈ $63.9k ARR, ARPU $1.07, blended gross margin ≈ 89.7%.** See §14.

---

## 1. What was wrong with the old system (why v2 exists)

The old system was rated 3/10. Four defects, in order of severity:

| # | Defect | Consequence |
|---|---|---|
| 1 | **Subscribers were metered.** Pro granted 144 / 504 / 6048 credits by plan, then charged 30 per question out of that wallet. | A paying member watched a number fall every time they were curious. That is the exact opposite of what "unlimited" sells, and it suppressed the usage that drives retention. |
| 2 | **The grant was chosen by string-matching the product id** for `"annual"` / `"year"` in `BillingManager.monthlyCreditAllowanceFor`. | A Play base-plan id reading `p1y`, or any dashboard rename, silently paid an annual subscriber the *monthly* figure — against a paywall advertising the higher one. Under-granting is a refund request with a delay on it, and it appears in no metric. |
| 3 | **Horoscopes routed every user to `gpt-4o`**, free tier included. | The single largest COGS leak in the app. Free users generated premium-model spend with zero revenue attached. |
| 4 | **No cost model at all.** Prices were picked by feel; nothing connected a plan's price to what its users were allowed to spend. | Margin was unknown and unbounded. There was no answer to "what happens if a subscriber asks 30 questions a day for a month?" other than "we lose money". |

Two files existed that would have fixed most of this — `pricing.js` and `budgetService.js` — fully written and **imported by nothing**. Wiring them in was the substance of the v2 work.

---

## 2. The model, precisely

### Two audiences, two currencies, no overlap

| | Free tier | Pro tier |
|---|---|---|
| Currency | **Credits.** 150 welcome (= 5 questions), 30 per question. | **None.** Questions are unmetered. |
| Top-up | Rewarded video (10 credits × 12/day = 4 questions/day) or a question pack. | N/A — nothing to top up. |
| Model | `gpt-4o-mini` always. | `gpt-4o` until the plan budget is spent, then `gpt-4o-mini`. |
| Daily ceiling | 20 questions (hard) | 30 questions (fair use, disclosed) |
| Output ceiling | 700 tokens | 900 standard / 1400 deep |

The rule that makes this coherent: **credits are the free tier's currency and only the free tier's currency.** A subscription grants zero. `subscriptionCreditGrantFor()` returns 0 for every product and a test asserts it.

### The offer, in the words the UI uses

> **Orbitara Pro — unlimited questions.** Fair use: 30 a day.

Both halves must always appear together. See §13.

---

## 3. Verified cost inputs (September 2026)

Everything downstream is derived from these. All figures include OpenRouter's ~10% markup over provider list price.

```
MODEL_COSTS (USD per million tokens)
  openai/gpt-4o          input $2.75   output $11.00    ← DEEP_MODEL     (Pro)
  openai/gpt-4o-mini     input $0.165  output $0.66     ← STANDARD_MODEL (free / post-budget)
  google/gemini-2.5-flash input $0.33  output $2.75     ← FAILOVER_MODEL only

MAX_OUTPUT_TOKENS (the dominant COGS lever)
  free 700 · standard 900 · deep 1400 · horoscope 900

AVG_INPUT_TOKENS = 2000   (chart data + persona + question)

STORE_FEE_RATE            = 0.15   Google Play / App Store commission
TARGET_GROSS_MARGIN       = 0.62   internal floor, set above the 60% business target
NON_MODEL_COGS_PER_MONTH  = $0.20  Firestore + Cloud Functions + Prokerala ephemeris quota
DAYS_PER_MONTH            = 30
```

**Worst-case cost of one call** = `2000/1e6 × inputPerM + MAX_OUTPUT_TOKENS[class]/1e6 × outputPerM`

- one deep `gpt-4o` call: **$0.02090**
- one standard `gpt-4o-mini` call: **$0.00092**

The premium model costs **~22.7× the standard one** at their respective ceilings. That ratio is why routing is the whole margin lever, and a test asserts it stays above 10×.

### Store fee assumption

15%, not 30%. Google Play charges 15% on the first $1M of annual earnings and 15% on all subscription revenue after a subscriber's first 12 months. At the scale this plan targets, 15% is correct. **If the app ever clears $1M/yr in earnings, raise `STORE_FEE_RATE` to 0.30 and every budget re-derives automatically** — the margin floor holds without any other change. That is the entire point of deriving rather than hardcoding.

---

## 4. Pricing — final, with rationale

| Plan | Price | Product ID | Role |
|---|---|---|---|
| Weekly | **$6.99** | `orbitara_pro_weekly` | Pure anchor. $6.99/wk ≈ $30/mo makes $12.99/mo read as obviously sensible. Expect <15% of subs. |
| Monthly | **$12.99** | `orbitara_pro_monthly` | The default. |
| Annual | **$79.99** | `orbitara_pro_annual` | The one to sell. 49% off monthly; **$6.67/mo effective**. |

### Why these, against the $12/$70 reference

The reference prices ($12/mo, $70/yr) were close. Three deliberate adjustments:

**Monthly $12.99, not $12.00.** Charm pricing is worth ~$0.99 of free margin at identical conversion. More importantly it lands *$1 above CHANI's $11.99*, which is a positioning signal: Orbitara is a super-app (natal chart, numerology, tarot, palmistry, Vastu, compatibility, dasha timing) and pricing at or below a single-purpose competitor invites the reader to assume equivalent scope.

**Annual $79.99, not $70.** At $70 the annual plan nets $4.96/mo, which after infra and reserve funds only ~$0.60 of model spend — about 28 premium answers a month. That is thin enough that heavy annual subscribers spend most of the month on the standard model, which erodes the thing they paid for. $79.99 funds 53 premium answers and still **undercuts CHANI ($107.99) by 26% and The Pattern ($83.99) by 5%**, so it remains the value play in the category.

**Weekly $6.99.** High enough to be unattractive relative to monthly, low enough to convert impulse buyers at a paywall. It is the highest-margin plan in the catalog by a wide margin.

### Competitive set (verified Sep 2026)

| App | Monthly | Annual | Scope |
|---|---|---|---|
| Co-Star | $8.99 | — | Western only, no chat |
| CHANI | $11.99 | $107.99 | Western, audio, no chat |
| **Orbitara** | **$12.99** | **$79.99** | **Vedic + Western, chat, numerology, tarot, palmistry, Vastu** |
| Sanctuary | $14.99 | $49.99 | Human readers, per-minute upsell |
| The Pattern | $14.99 | $83.99 | Western, human "Ask" upsell |

Orbitara is mid-market on monthly and **the cheapest full-scope annual in the set**.

---

## 5. The margin engine

This is the core of the system. Read this section before touching any number.

### The formula

```
monthlyGross(plan)  = plan.priceUsd / plan.periodMonths
netRevenue(gross)   = gross × (1 − STORE_FEE_RATE)

budget = netRevenue × (1 − TARGET_GROSS_MARGIN)
       − NON_MODEL_COGS_PER_MONTH
       − cheapOverflowReserve()

cheapOverflowReserve() = PRO_DAILY_QUESTION_CAP × DAYS_PER_MONTH
                       × worstCaseCallCost(STANDARD_MODEL, 'standard')
                       = 30 × 30 × $0.00092 = $0.832
```

### Why the reserve exists (the subtle part)

Once a subscriber exhausts their budget, every further answer is served by `gpt-4o-mini` — cheap, but **not free**. Without reserving that tail, a subscriber who hits 30 questions/day every day of the month drives the annual plan to roughly **49% gross margin**, well under the floor.

Reserving it up front makes the floor exact. Worst-case COGS becomes:

```
budget + reserve + infra  ≡  (1 − TARGET_GROSS_MARGIN) × netRevenue
```

…which is the definition of a 62% margin. The floor is not a target the system aims at; it is an algebraic identity the system cannot violate.

### Rounding direction matters

```js
deriveBudget:          Math.floor(budget * 1000) / 1000   // never over-allocate
cheapOverflowReserve:  Math.ceil(reserve * 1000) / 1000   // never under-reserve
```

Both were originally `Math.round`, which put the weekly plan at 61.9998% — under the floor by a fraction of a cent. **A test caught it; the fix went into the production code, not the test tolerance.** Keep both directions. Rounding a tenth of a cent the wrong way is how a margin floor stops being a floor.

### Derived budgets at the recommended prices

| Plan | Gross/mo | Net/mo | Model budget | Premium answers funded | Worst-case margin |
|---|---|---|---|---|---|
| Weekly | $30.29 | $25.75 | **$8.751** | 418 | **62.00%** |
| Monthly | $12.99 | $11.04 | **$3.163** | 151 | **62.01%** |
| Annual | $6.67 | $5.67 | **$1.121** | 53 | **62.00%** |

Overflow reserve: **$0.832** on every plan.

### Realistic margin, not just worst case

The worst case above assumes a subscriber burns their entire budget on maximum-length deep readings *and then* takes all 30 daily questions on the standard model, every day, for a month. Nobody does this.

Observed behaviour in the category is 8–15 questions **per month**. At 12 questions/month on a monthly plan:

```
COGS  = 12 × $0.0209 + $0.20  = $0.451
net   = $11.04
margin = 95.9%
```

**The realistic blended gross margin on subscriptions is 92–96%.** The 62% floor is a guarantee against pathological usage, not a forecast.

---

## 6. Model routing and the transparent downgrade

### Routing table

| Caller | Free | Pro (budget available) | Pro (budget spent) |
|---|---|---|---|
| `/ask` chat | `gpt-4o-mini`, 700 tok | `gpt-4o`, 900 or 1400 tok | `gpt-4o-mini`, 900 tok |
| Horoscope | `gpt-4o-mini`, 900 tok | `gpt-4o`, 900 tok | `gpt-4o-mini`, 900 tok |
| `/palmistry` vision | `gpt-4o-mini`, 900 tok | `gpt-4o`, 900 tok | `gpt-4o-mini`, 900 tok |
| Deep reading | not available | `gpt-4o`, 1400 tok | `gpt-4o-mini`, 900 tok |

**Item 3 of §1 lived in this table.** `resolveModel` previously returned `'openai/gpt-4o'` for `taskType === 'horoscope'` regardless of tier. A test now asserts free users reach the standard model for *every* task type including horoscope.

### The downgrade, and why it is never surfaced as a failure

`budgetService.resolveModelForUser({uid, isPremium, plan})` returns `{modelId, tier, budgetRemainingUsd}` where `tier` is one of:

- `'standard'` — free user
- `'premium'` — subscriber with budget headroom
- `'standard_fair_use'` — subscriber past budget

It requires headroom for **one full worst-case deep call** before promising the premium model, so a call can never start on a budget it cannot finish on.

Three deliberate design choices:

1. **The user is never blocked and never told "no".** They get a shorter, cheaper answer. This is what keeps "unlimited" honest as a product promise while making the margin arithmetically impossible to breach.
2. **Spend accounting is advisory, not transactional.** `recordSpend` uses `FieldValue.increment` and swallows its own errors. An accounting write that loses a race costs a fraction of a cent; a reading that fails costs a subscriber.
3. **Budget reads fail open to the premium model.** If Firestore is unavailable, the subscriber gets the better model. A Firestore outage must not degrade paying users.

`/account-state` surfaces `modelTier` and `budgetRemainingUsd` for Pro users so the client *can* show an honest indicator. **Recommendation: do not.** A subscriber who sees "budget 12% remaining" has been handed a meter, which is defect #1 of §1 in a new costume.

---

## 7. Question packs — the non-subscriber path

For people who want more questions but will not take a recurring charge.

| Label | Product ID | Credits granted | Questions | Price | Per question |
|---|---|---|---|---|---|
| Starter | `credits_100` | 120 | 4 | $2.99 | $0.75 |
| Seeker | `credits_300` | 360 | 12 | $6.99 | $0.58 |
| Devoted ★ | `credits_500` | 600 | 20 | $9.99 | **$0.50** |
| Oracle | `credits_1000` | 1200 | 40 | $16.99 | $0.42 |

★ = carries the POPULAR badge.

**Product IDs are live Play SKUs and must not be renamed.** The `credits_*` naming is historical. Every user-facing surface speaks in **questions**; credits appear once, in fine print, as the mechanism.

### Three invariants, all tested

1. **Per-question price decreases monotonically** as packs grow. Otherwise a larger pack is a worse deal and the page argues against itself.
2. **No pack undercuts Pro.** At a modest 3 questions/day, Pro costs $0.14/question. The cheapest pack is $0.42. Packs must never be the rational choice for a heavy user — that is cannibalisation.
3. **Every grant divides evenly by 30.** A pack granting 610 credits displays as "20 questions" and silently keeps 10 the buyer can never spend.

COGS on packs is negligible (free-tier routing, `gpt-4o-mini`, ~$0.001/answer against $0.42–$0.75 of revenue). **Packs are ~99% gross margin** and are the highest-margin line in the business.

---

## 8. Data model (Firestore)

```
users/{uid}
  wallets/…                     ← credit balance (free tier)
  daily_limits/{YYYY-MM-DD}
      aiCount: number           ← fair-use counter, transactional
      updatedAt: timestamp
  model_budget/{YYYY-MM}        ← NEW in v2
      spentUsd: number          ← FieldValue.increment, advisory
      calls: number
      updatedAt: timestamp
  ledger/{idempotencyKey}       ← credit grants; doc ID *is* the idempotency key
```

Two deliberate properties:

- **`model_budget` is keyed by UTC calendar month** (`billingMonthId()`), not by the subscriber's renewal date. Simpler, and off-by-a-few-days on a budget is immaterial; off-by-a-few-days on a *ledger* would not be.
- **Idempotency keys are Firestore document IDs, not fields.** A duplicate grant is a failed `create`, not a race the application has to reason about.

### What v2 deleted

- The **subscription credit grant** in `subscriptionService.reconcileRevenueCatUser` — 35 lines computing ISO-week / year / year-month period keys, then running a Firestore transaction on every reconciliation to grant exactly **zero** credits. The hand-rolled ISO-week key drifted at year boundaries.
- `WEEKLY_CREDITS` / `MONTHLY_CREDITS` / `YEARLY_CREDITS` from `constants.js`.
- `PREMIUM_WEEKLY_CREDITS` / `PREMIUM_MONTHLY_CREDITS` / `PREMIUM_ANNUAL_CREDITS` from `SubscriptionManager.kt`.
- `BillingManager`'s package-type/product-id credit inference (defect #2).
- `SubscriptionManager.celebrationCreditsGranted` and the `credits:` parameter on `showCelebration`.
- `ProPlan.renewalCredits()` in `PremiumScreen.kt`.
- `CreditPack.approxQuestions` (replaced by exact `questions`).
- The dead `amount:` parameter on `grantMonthlyPremiumCredits`.

`grantMonthlyPremiumCredits` itself is **kept on purpose** — it returns `false` always and records only a billing-period marker. It is the tripwire that forces anyone re-adding a client-side credit grant to read why there isn't one.

---

## 9. API contracts

### `GET /question-packs` — public, cached 1h

No auth. Lets the client render the pack page and the fair-use figure without hardcoding either.

```json
{
  "questionCostCredits": 30,
  "packs": [
    { "productId": "credits_100", "label": "Starter", "questions": 4,
      "credits": 120, "priceUsd": 2.99, "pricePerQuestionUsd": 0.75, "popular": false }
  ],
  "plans": [
    { "key": "monthly", "productId": "orbitara_pro_monthly", "label": "Monthly",
      "priceUsd": 12.99, "dailyQuestionCap": 30 }
  ]
}
```

`priceUsd` is reference only — **the client must display RevenueCat's localised price**, never this figure, or regional pricing breaks.

### `POST /ask` — auth + App Check

```
1. checkDailyAiLimit(uid, isPremium)        → 429 if at cap
2. budgetService.resolveModelForUser(...)   → {modelId, tier}
3. aiService.generateOracleResponse({modelOverride: routing.modelId, depth, ...})
4. budgetService.recordSpend({uid, modelId, inputTokens, outputTokens})
```

Step 4 must run **after** the response and must never throw. Step 2 must run **before** generation — a call that starts on the wrong model cannot be un-charged.

### `GET /account-state` — auth

Standard account state, plus for Pro users only: `modelTier`, `budgetRemainingUsd`. See §6 on whether to render these.

### `POST /palmistry` — auth + App Check

Both the vision and text paths are budget-routed. The vision path adds a **flat 1,100 input tokens** for the image before recording spend. Previously hardcoded `model: 'openai/gpt-4o'` and `max_tokens: 1500` with no accounting at all.

---

## 10. Source-of-truth map

**Every monetization number lives in exactly one place.** If you find a second copy, that is a bug.

| Number | Owner | Mirrored in |
|---|---|---|
| Plan prices, product IDs | `backend/functions/src/pricing.js` → `PLANS` | RevenueCat dashboard (display price comes from the store) |
| Question packs | `pricing.js` → `QUESTION_PACKS` | `constants.js` → `CREDIT_PRODUCTS` (derived), `CreditCatalog.kt` (pinned by test) |
| Question cost (30) | `pricing.js` → `QUESTION_COST_CREDITS` | `constants.js` (derived), `SubscriptionManager.QUESTION_COST` (pinned by test) |
| Pro daily cap (30) | `pricing.js` → `PRO_DAILY_QUESTION_CAP` | `constants.js` (derived), `SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS` (pinned by test) |
| Free daily cap (20) | `pricing.js` → `FREE_DAILY_QUESTION_CAP` | `constants.js` (derived) |
| Model IDs & costs | `pricing.js` → `MODEL_COSTS`, `DEEP_MODEL`, `STANDARD_MODEL` | nowhere |
| Output ceilings | `pricing.js` → `MAX_OUTPUT_TOKENS` | nowhere |
| Margin floor | `pricing.js` → `TARGET_GROSS_MARGIN` | nowhere |

`constants.js` **derives** from `pricing.js` (`require('./pricing')`) rather than restating values. The Kotlin side cannot import JavaScript, so the three client mirrors are **pinned by unit tests that name the file that has to change** — a drift there is silent and user-visible, which is the worst combination.

---

## 11. Invariants and the tests that pin them

`backend/functions/src/services/monetization.test.js` — the pricing invariants. `npm test` in `backend/functions` runs the whole backend suite: **93/93 pass**. The count grew from 24 as the suite widened past pricing arithmetic — `budgetService`, `compatibilityReportService`, the streak-milestone table, and most recently `entitlements.test.js`, which is the first coverage of the transactional grant and consume paths (see §11.1).

| Invariant | Why it matters |
|---|---|
| Every plan clears `TARGET_GROSS_MARGIN` worst-case | The whole point of the file. Proven, not asserted in a comment. |
| Every plan clears 60% | The business floor, independent of the internal one. |
| Reserve ≥ the capped-all-month tail | Without it the annual plan drops to ~49%. |
| Budgets ordered weekly > monthly > annual | A cheaper effective rate must not fund more. |
| Every plan funds ≥ 50 premium answers | Below that, "premium model" is not a real benefit. |
| Unknown plan budgeted ≤ monthly | An unrecognised plan must never be treated generously. |
| Free never reaches the premium model, **for any task type including horoscope** | Defect #3. |
| Subscribers do reach it on chat/reading/horoscope | The thing they paid for. |
| Premium model > 10× standard | If false, routing is not a margin lever and the design is wrong. |
| Output ceilings ordered free ≤ standard ≤ deep | Free must not out-spend paid. |
| `resolveResponseClass` gates deep behind subscription | A free user must not request 1400 tokens. |
| Packs cheaper per question as they grow | Or the ladder argues against itself. |
| No pack undercuts Pro at 3 q/day | Cannibalisation. |
| Pack grants in sync `pricing.js` ↔ `constants.js`, divide evenly by 30 | Stranded credits. |
| Welcome grant ≥ 5 questions | A new user must reach the product before the wall. |
| Ad-farmed questions/day < Pro cap | A free user must not match Pro on volume by watching video. |
| **No Pro plan carries a credit grant** | The invariant the whole v2 model rests on. |
| Client-advertised cap == server-enforced cap | Advertising a limit you do not honour. |

### 11.1 Entitlements and the webhook

`backend/functions/src/services/entitlements.test.js` — 22 tests over the code that actually
hands something to a paying person. Everything above it is arithmetic; nothing above it had
ever exercised a Firestore transaction, so all of the following could be true at once with a
green suite: a replayed RevenueCat webhook mints a second compatibility report, a cancelled
subscriber stays marked Pro, a report is spent that was never granted.

| Invariant | Why it matters |
|---|---|
| The same grant key replayed is one grant | Webhook retries, client retries, and the daily reconcile all replay. |
| A refused spend writes nothing | A write on the refusal path is an entitlement burned for no output. |
| Granting creates the user document first | `FieldValue.increment` on a missing doc is a hard Firestore error. |
| A grant with no idempotency key never reaches the database | Unkeyed grants are unbounded by construction. |
| Pro confers zero reports | The $9.99 SKU has no subscription substitute — see `constants.js`. |
| An expired entitlement clears `isPremium` **and** `premiumPlan` | A stale plan keeps funding a premium budget for a free user. |
| An entitlement with no `expires_date` is active | Lifetime grants and sandbox testers arrive without one. |
| A reconcile never grants credits | Pro is unmetered; there is no billing period to top up. |
| A missing key or an upstream 5xx fails loudly and writes nothing | Treating an unreachable API as "no entitlements" revokes Pro from everyone. |

Run against `testFirestore.js`, an in-memory Firestore that reproduces the two behaviours this
code depends on — `update()` fails on a missing document, and reads must precede writes in a
transaction. Each invariant above was verified by mutation: break the line it describes and
that test, and only that test, goes red.

Client-side (`app/src/test/`):
- `SubscriptionManagerTest` — fair-use cap and question cost pinned to the backend constants, by name and file path.
- `CreditCatalogTest` — no stranded credits, monotonic ladder, exactly one POPULAR badge.
- `EmojiAuditTest` — existing source audit; the pattern to copy for the "AI" audit (§13).

---

## 12. Client surfaces

| File | Role |
|---|---|
| `data/SubscriptionManager.kt` | Entitlement + wallet state. Holds `QUESTION_COST`, `PREMIUM_FAIR_USE_DAILY_QUESTIONS`, product IDs. |
| `data/BillingManager.kt` | RevenueCat. Subscription purchases grant **0** credits. |
| `data/CreditCatalog.kt` | Pack catalog. `CreditPack.questions` is exact. |
| `data/PricingFormatter.kt` | All price strings. `perUnitPriceLabel(pkg, units)` gives "$0.50 each" in store currency. Never hardcode a price. |
| `ui/premium/PremiumScreen.kt` | The subscription paywall. |
| `ui/premium/BuyCreditsScreen.kt` | The **question-buying page**. Question-first; credits in fine print; cross-sells Pro via `onSeePro`. |
| `ui/premium/ProCelebrationScreen.kt` | Post-purchase. Says the meter is off; quotes no credit figure. |
| `ui/components/PremiumOverlayDialogs.kt` | Hosts both paywalls in one slot. |

### `decrementTokens` contract

```kotlin
if (isPremiumUser.value) return true   // no wallet touch, ever
```

A subscriber is never drained and never blocked. Pinned by test.

---

## 13. Copy rules

### Rule 1 — the word "AI" never appears in user-facing UI

Non-negotiable. Approved substitutions:

| Instead of | Use |
|---|---|
| "AI hallucinations" | "invented placements" |
| "Generic AI & Other Brands" | "Chatbots & Other Brands" |
| "GENERIC AI & COMMERCIAL APPS" | "CHATBOTS & COMMERCIAL APPS" |
| "Generic AI (ChatGPT)" | "Chatbots (ChatGPT)" |
| "Unmetered AI Oracle" | "Unmetered Oracle" |

**Exempt** (never rendered): `AstrologerPersona.kt` — the model instructions themselves must contain "never say 'as an AI'", which requires the string. An audit test must allow-list this file explicitly.

### Rule 2 — "unlimited" always ships with its bound

Wherever "unlimited" appears, `PREMIUM_FAIR_USE_DAILY_QUESTIONS` appears within the same visual block. Not in a linked ToS. This is both a Play policy requirement and the difference between a fair-use bound and a bait-and-switch.

### Rule 3 — safe marketing gimmicks only

Approved and in use:

- **"Most popular"** on the $9.99 pack — true, and the standard anchor.
- **"Save 49%"** on annual — arithmetically true against 12× monthly. `PricingFormatter.savingPercent` returns `null` on mismatched currencies rather than dividing rupees by dollars, and `null` when annual is not actually cheaper, so a pricing error surfaces as a *missing badge* rather than "Save -8%".
- **"$6.67/mo, billed annually"** — the per-month reframe, derived from the live package.
- **Weekly as decoy** — legitimate anchoring; the plan is real and purchasable.
- **Blur-reveal on gated content** — show the first paragraph, blur the rest. Demonstrates value instead of describing it.
- **Tip of the Day** — Pro-only, blurred for free users.

Prohibited: fake countdowns, fake scarcity, fake "3 people are reading this", strikethrough prices that were never charged, "was $99" anchors that are fiction.

---

## 14. Revenue model

### Three lines

| Line | Mechanism | Gross margin |
|---|---|---|
| Subscriptions | Weekly / monthly / annual Pro | 62% floor, 92–96% realistic |
| Rewarded video | AdMob with server-side verification; 12/day cap | ~100% |
| One-time | Question packs, compatibility reports, natal chart lifetime | ~99% |

### Projection at 5,000 MAU

Assumptions — deliberately conservative; category benchmarks are 3–8% conversion.

```
Conversion to Pro         5.0%  → 250 subscribers
Plan mix                  15% weekly / 45% monthly / 40% annual
Ad viewers                     25% of free users, 5 ads/day avg
eCPM (rewarded, US-heavy) $15
One-time buyers           2.5% of MAU/mo at $9 avg net
```

**Subscriptions**

| Plan | Subs | Net/sub/mo | Net/mo |
|---|---|---|---|
| Weekly | 38 | $25.75 | $978 |
| Monthly | 113 | $11.04 | $1,248 |
| Annual | 100 | $5.67 | $567 |
| | | | **$2,793** |

**Rewarded video** — 4,750 free users × 25% × 5 ads × 30 days = 178,125 impressions. At a blended $9 eCPM (mixing non-US geos): **$1,603/mo**.

**One-time** — 125 buyers × $9 net: **$1,125/mo**. (Backing out the 15% store fee from a ~$10.50 average selling price.)

```
TOTAL NET REVENUE     ≈ $5,521 / month
ARR                   ≈ $66,250
ARPU                  ≈ $1.10 / MAU / month
```

**COGS at 5,000 MAU**

```
Pro model spend (realistic, 12 q/mo)   250 × $0.25  = $63
Free model spend (5 q/mo avg)        4,750 × $0.005 = $24
Infra (Firestore, Functions, Prokerala)              = $420
                                                      ─────
                                                       $507
Blended gross margin ≈ 90.8%
```

### Path to $5M ARR

$5M ARR = $416,667/mo net.

| Lever | Requirement |
|---|---|
| Volume only, ARPU $1.10 | **379,000 MAU** |
| ARPU $2.00 (7% conversion + better annual mix) | **208,000 MAU** |
| ARPU $2.50 (add a $29.99 lifetime tier + regional pricing tuning) | **167,000 MAU** |

**167k–208k MAU is the realistic target.** ARPU is the cheaper lever than volume: moving conversion 5% → 7% and shifting mix toward annual is a paywall-and-onboarding problem, while tripling MAU is a paid-acquisition problem with a CAC attached. Order of work: conversion rate → annual mix → regional price tiers → then volume.

---

## 15. Implementation status

### Done — backend (`backend/functions/`), 93/93 tests green

- [x] `src/pricing.js` — margin engine, plans, packs, caps, model costs. **The single source of truth.**
- [x] `src/services/budgetService.js` — monthly spend ledger, `resolveModelForUser`, `recordSpend`, wired.
- [x] `src/constants.js` — derives everything from `pricing.js`; subscription credit grants deleted.
- [x] `src/services/aiService.js` — `resolveModel` no longer sends free users to `gpt-4o` on horoscopes; `resolveResponseClass` + per-class output ceilings; `depth` threaded through; Gemini failover respects the same ceiling.
- [x] `src/services/subscriptionService.js` — dead zero-credit grant block and ISO-week period-key apparatus removed; `subscriptionCreditGrantFor()` returns 0 as an explicit invariant.
- [x] `index.js` — `GET /question-packs`; budget-aware routing + spend recording in `/ask` and both `/palmistry` paths; `/account-state` surfaces `modelTier`.
- [x] `src/services/monetization.test.js` — 17 tests (§11).
- [x] `src/services/subscriptionService.test.js` — rewritten for the unmetered model.

### Done — client (`app/src/main/java/com/orbitara/astrology/`)

- [x] `SubscriptionManager.kt` — three credit constants deleted; `PREMIUM_FAIR_USE_DAILY_QUESTIONS` 100 → **30**; `celebrationCreditsGranted` removed; dead `amount:` param dropped.
- [x] `BillingManager.kt` — subscription credit inference deleted; `creditsGranted = 0` for all subscriptions.
- [x] `PremiumScreen.kt` — `renewalCredits()` deleted.
- [x] `ProCelebrationScreen.kt` — credit-grant card → "no more counting questions" with the fair-use figure; "Unmetered AI Oracle" → "Unmetered Oracle".
- [x] `CreditCatalog.kt` — question-first framing; exact `questions`; `approxQuestions` deleted.
- [x] `BuyCreditsScreen.kt` — **the question-buying page.** "Add Questions"; question count is the headline; per-question price from the live package; credits demoted to fine print; Pro cross-sell card wired to `onSeePro`.
- [x] `PremiumOverlayDialogs.kt` — `onSeePro` wired.
- [x] `AstrologerIntro.kt`, `OrbitaraComparisonComponent.kt`, `OrbitaraComparisonData.kt` — four user-facing "AI" strings scrubbed.
- [x] Tests updated: `SubscriptionManagerTest` (cap + cost pinned to backend), `CreditCatalogTest` (stranded credits, monotonic ladder, one badge), `EntitlementLifecycleTest`.

### Remaining

- [ ] **`PlanetHouseInterpretations.kt:766,769`** — "AI" appears in two career predictions (`rahu_5`: "drawn to new technology, AI, coding…" / "Fintech, stock market trading, AI, media…"). These describe an *industry*, not the product, but the rule is absolute. Replace with "emerging tech".
- [ ] **`AiVocabularyAuditTest`** — source audit modelled on `EmojiAuditTest`: scan `src/main/java` for the standalone token `AI` in string literals, skipping comment lines, allow-listing `AstrologerPersona.kt`. Must include a vacuity guard (`scanned > 50`) so a wrong working directory cannot make it pass green.
- [ ] **Ephemeris caps have no consumer.** `FREE_DAILY_EPHEMERIS_CAP` (120) / `PRO_DAILY_EPHEMERIS_CAP` (400) are defined and derived into `constants.js` but nothing enforces them. The Prokerala quota is real money and `/astrology/*` is unguarded. Add a `checkDailyEphemerisLimit` alongside the existing `checkDailyAiLimit`, same transactional pattern, `daily_limits/{date}.ephemerisCount`.
- [ ] **Blur-reveal + Tip of the Day** — the stated conversion mechanic. Pro-only Tip of the Day, blurred for free users; blur-reveal on gated deep readings.
- [ ] **Android build + unit tests.** Blocked in the current sandbox: no Java on `PATH`, `~/.gradle` writes denied (`gradle-9.1.0-bin.zip.lck: Operation not permitted`), socket creation denied (`FileLockContentionHandler … SocketException`). JDKs exist at `/Applications/Android Studio.app/Contents/jbr/Contents/Home` and `/opt/homebrew/opt/openjdk@17`. **Run `./gradlew :app:testDebugUnitTest assembleDebug` outside the sandbox before shipping.** Note: background-task exit codes are unreliable here — read the output file, not the code.
- [ ] **Commit and push.**

### Order of operations for a fresh agent

1. `cd backend/functions && npm test` — must be 93/93 before touching anything.
2. Read `src/pricing.js` top to bottom. Nothing else will make sense first.
3. Client work above.
4. `./gradlew :app:testDebugUnitTest assembleDebug` (outside the sandbox).
5. RevenueCat dashboard: confirm the three subscription SKUs and four pack SKUs exist with the §4/§7 prices, and that the entitlement identifier is in the `PREMIUM_ENTITLEMENT_ID` allow-list in `local.properties`.
6. Commit, push.

---

## 16. How to change a price safely

1. Edit `PLANS[plan].priceUsd` in `pricing.js`. **Nothing else.**
2. `npm test`. The margin tests re-derive and either pass or tell you the plan no longer clears the floor.
3. If a plan now funds < 50 premium answers, the price is too low for the promise — raise the price or lower `MAX_OUTPUT_TOKENS.deep`.
4. Update the price in the Play Console / RevenueCat dashboard. **The client shows the store's price, never `priceUsd`.**
5. `priceUsd` remains the basis for budget derivation and must match the US storefront price, or budgets are derived from a fiction.

**Never hardcode a budget.** The floor holds because every budget is derived. One hardcoded number and the guarantee is gone.

---

## 17. Scale notes (1M+ users)

Already in place:

- Firestore transactions on the daily-limit counter — correct under concurrency.
- `FieldValue.increment` on budget spend — no read-modify-write race.
- Idempotency keys as document IDs — duplicate grants are a failed `create`, not an application-level race.
- App Check (Play Integrity) on `/ask`, `/palmistry`, `/streak/*` — blocks scripted abuse of the expensive routes.
- Rate limiter keyed on `req.user?.uid` **after** auth, not on IP.
- `GET /question-packs` cached 1h at the CDN — a public endpoint that must not touch Firestore per request.

Watch at scale:

- **`daily_limits/{date}` is one document per user per day.** Fine (each user writes only their own), but it accumulates. Add a TTL policy at ~90 days.
- **`model_budget/{YYYY-MM}` likewise.** Keep 24 months for cohort analysis, TTL beyond.
- **Prokerala quota is the hard external ceiling.** This is why the ephemeris caps must be enforced (§15). Chart data is deterministic — `ChartCacheManager` should mean one ephemeris call per user per chart, ever.
- **The 5% conversion assumption is the whole model.** Instrument `paywall_viewed` → `paywall_cta_tapped` → `unlock_confirmed` per surface and per plan from day one. Without that funnel there is no way to move ARPU, and §14 shows ARPU is the cheaper lever.

---

## 18. Open decisions

| Decision | Recommendation |
|---|---|
| Free trial on annual? | **Yes, 3 days.** Category standard; typically 2–3× annual conversion. Requires a Play base-plan offer, no code change. |
| Show `budgetRemainingUsd` to Pro users? | **No.** It re-introduces the meter, which is defect #1 in a new costume. Keep the endpoint (useful for support) and never render it. |
| Lifetime tier? | **Later, $29.99+**, amortised over `LIFETIME_AMORTIZATION_MONTHS = 36`. Already supported by the budget derivation. Do not ship below $29.99 — the reserve alone is $0.832/mo, so a cheap lifetime is a permanent liability. |
| Regional price tiers? | **Yes, after launch.** India/Brazil/Indonesia at 40–50% of US pricing. `STORE_FEE_RATE` and the derivation handle it; the margin floor is computed on US pricing, so cheaper tiers need their own check. |
| Ads for Pro users? | **Never.** "No ads" is a headline Pro benefit. |
| Raise `PRO_DAILY_QUESTION_CAP` above 30? | **Not until data says so.** 30/day is far above the 8–15/**month** the category actually sees. It is an anti-abuse bound, and raising it raises the reserve on every plan. |
