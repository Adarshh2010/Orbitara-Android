# Orbitara — Monetization Summary

**Derived from `backend/functions/src/pricing.js` (the single source of truth), not written independently of it.**
Companion to `MONETIZATION_PLAN.md`. Every figure here is computed from the live code constants.
Last recomputed: 2026-09-04.

> This document replaces an earlier draft that quoted $8.99/mo, $49.99/yr and packs of 5/15/35/80.
> Those prices were never in the code and break the 62% margin floor. See §9.

---

## 1. What is free, what is paid, what is one-time

```mermaid
graph TD
    User([App User]) --> Free[Free Tier - credits]
    User --> Pro[Pro Subscription - unmetered]
    User --> OneTime[One-Time Purchases]

    Free --> F1[Daily sun-sign horoscope - cached, $0 marginal]
    Free --> F2[150 welcome credits = 5 questions]
    Free --> F3[Rewarded video: 10 credits x 12/day = 4 questions/day]
    Free --> F4[Streak milestones: 50/100/150/300 credits]
    Free --> F5[Journal, mood tracker, basic transits]
    Free --> F6[gpt-4o-mini, 700 token cap, 20 questions/day hard]

    Pro --> P1[Unlimited questions - fair use 30/day, disclosed]
    Pro --> P2[gpt-4o deep readings, 1400 tokens]
    Pro --> P3[Personalised daily transit horoscope - exact birth time/lat/long]
    Pro --> P4[Full natal chart, synastry, dasha timing]
    Pro --> P5[Free streak restore + ad-free]
    Pro --> P6[2 compatibility reports included]

    OneTime --> O1[Question packs 4/12/20/40]
    OneTime --> O2[Compatibility report]
    OneTime --> O3[Natal chart lifetime unlock - NOT BUILT]
```

### Free tier — credits are the free tier's currency and *only* the free tier's currency

| Mechanic | Value | Source |
|---|---|---|
| Welcome grant | 150 credits = **5 questions** (30 credits each) | `STARTING_CREDITS` |
| Rewarded video | 10 credits/ad, max 12 ads/day = **4 questions/day** | `REWARDED_AD_CREDITS`, `MAX_REWARDED_ADS_PER_DAY` |
| Streak milestones | Day 3 → 50 · Day 7 → 100 · Day 14 → 150 · Day 30 → 300 credits (≈ +1/+3/+5/+10 questions) | `StreakManager.kt` |
| Streak buyback | 120 credits (= 4 questions) to restore a broken streak | `StreakManager.kt` |
| Model | `gpt-4o-mini` **always** — free users never reach the premium model | `aiService.resolveModel` |
| Output ceiling | 700 tokens | `MAX_OUTPUT_TOKENS.free` |
| Hard daily ceiling | 20 questions | `FREE_DAILY_QUESTION_CAP` |
| Daily horoscope | Cached per sign, generated once daily — **$0.00 marginal cost per user** | — |

A free user watching every available ad earns 4 questions/day (~120/month) at a model cost of
about **$0.095/month** against roughly **$3.24/month** of ad revenue at a $9 blended eCPM.
Rewarded video is accretive, not a leak. A test (`rewarded ads cannot out-earn a subscription`)
pins 4/day below the 30/day Pro bound so ads can never substitute for a subscription.

### Pro subscription — three plans, no fourth tier, no per-question charge

| Plan | Price | Effective /mo | Net /mo (15% fee) | Product ID | Role |
|---|---|---|---|---|---|
| Weekly | **$6.99** | $30.29 | $25.75 | `orbitara_pro_weekly` | Price anchor. Highest margin. Expect <15% of subs. |
| Monthly | **$12.99** | $12.99 | $11.04 | `orbitara_pro_monthly` | The default. $1 above CHANI's $11.99 — a scope signal. |
| Annual | **$79.99** | $6.67 | $5.67 | `orbitara_pro_annual` | **The one to sell.** 49% off monthly; undercuts CHANI by 26%. |

What Pro actually buys: unmetered questions (fair use 30/day), `gpt-4o` deep readings at a
1,400-token ceiling, a daily transit horoscope computed for exact birth time and coordinates
rather than sun sign, full natal/synastry/dasha, free streak restore, no ads, and 2 included
compatibility reports.

**Pro grants zero credits.** `subscriptionCreditGrantFor()` returns 0 for every product and a
test asserts it. This is the invariant the whole v2 model rests on — the previous system granted
subscribers 144/504/6048 credits then charged 30 per question, which made paying users ration
their own curiosity.

### One-time purchases

| Item | Price | Questions | $/question | Status |
|---|---|---|---|---|
| Starter (`credits_100`) | $2.99 | 4 | $0.75 | Live |
| Seeker (`credits_300`) | $6.99 | 12 | $0.58 | Live |
| Devoted (`credits_500`) | $9.99 | 20 | $0.50 | Live — marked popular |
| Oracle (`credits_1000`) | $16.99 | 40 | $0.42 | Live |
| Compatibility report | — | — | — | `orbitara_compatibility_report` |
| Natal chart lifetime | — | — | — | **Product ID only. No price, no generator. Do not model revenue against it.** |

Packs are *deliberately* worse value than Pro. $16.99 buys 40 questions; $12.99/month buys as
many as fair use allows. That contrast is the mechanism — packs capture subscription-averse
revenue while making Pro read as the obvious choice.

---

## 2. How "unlimited" actually works

Users see **"Orbitara Pro — unlimited questions. Fair use: 30 a day."** Both halves, always, in
the same visual block. There is no countdown, no balance, no monthly credit reset — but there
*is* a bound, and it is disclosed, because an undisclosed bound is a bait-and-switch and a Play
policy violation.

Behind that promise, `pricing.js` derives a monthly model-spend budget from the plan price:

```
budgetUsd = netRevenue × (1 − 0.62) − $0.20 infra − cheapOverflowReserve()
```

`budgetService.js` keeps a per-user monthly ledger. While budget remains, answers come from
`gpt-4o`. Once it's spent, answers come from `gpt-4o-mini` for the rest of the cycle. **The user
is never blocked and never told "no"** — they get a shorter, cheaper answer. That is what makes
the margin arithmetically impossible to breach while keeping the promise honest.

| Plan | Monthly budget | Premium answers funded | After 30 daily horoscopes ⚠ | Worst-case margin |
|---|---|---|---|---|
| Weekly $6.99 | $8.751 | 418 | 396 | 62.0% |
| Monthly $12.99 | $3.163 | 151 | **129** | 62.0% |
| Annual $79.99 | $1.121 | 53 | **31** | 62.0% |

One deep `gpt-4o` call costs **$0.0209**; one standard `gpt-4o-mini` call **$0.00092** — a 22.7×
ratio. Routing is the entire margin lever.

⚠ **Open issue.** Pro's personalised daily horoscope routes to the deep model
(`aiService.resolveModel`) and bills against the same budget. Thirty horoscopes cost $0.462 —
**41% of the annual plan's entire budget.** So `premiumCallsFundedByPlan()` overstates capacity:
annual is really ~31 premium answers/month, not 53. Either exclude horoscopes from the ledger or
subtract them inside `deriveBudget`. Until then, treat the right-hand column as the true figure.

---

## 3. Revenue modes

| Line | Mechanism | Pricing | Target | Share of net | Gross margin |
|---|---|---|---|---|---|
| **Subscriptions** | Auto-renewing Pro | $6.99/wk · $12.99/mo · $79.99/yr | Daily-active seekers | **50–51%** | 62% floor, 88–96% realistic |
| **Rewarded video** | AdMob, server-verified, 12/day cap | ~$9 blended eCPM | Free users | **29%** | ~100% |
| **One-time** | Question packs + compatibility reports | $2.99–$16.99 | Subscription-averse, emotional peaks | **20%** | ~99% |

Ad revenue is a much larger share here than in the earlier draft — at 5% conversion, 95% of MAU
are free users, and rewarded video is the only line that monetises them.

---

## 4. Conversion rates

Category benchmarks for astrology and spiritual wellness run 3–8% install-to-paid. The plan
assumes **5.0%**, deliberately conservative. A funnel that lands there:

| Step | Rate | Cumulative |
|---|---|---|
| Install → paywall view | 85% | 85.0% |
| Paywall view → trial start | 14% | 11.9% |
| Trial → paid (3-day trial on annual) | 45% | **5.36%** |

Plan mix assumption: **15% weekly / 45% monthly / 40% annual.** Shifting mix toward annual is the
single cheapest ARPU lever available.

**The 5% assumption is the whole model.** Instrument `paywall_viewed` → `paywall_cta_tapped` →
`unlock_confirmed`, per surface and per plan, from day one.

---

## 5. LTV and the CAC ceiling

| Plan | Assumed lifetime | LTV (net of 15% fee) |
|---|---|---|
| Weekly | 1.5 months | $38.62 |
| Monthly | 4.5 months | $49.69 |
| Annual | 14.5 months (≈1.2 terms) | $82.16 |
| **Blended (15/45/40)** | — | **$61.01** |

At 5% conversion that's **$3.05 of subscription LTV per install** — the hard ceiling on paid CAC
before ad and one-time revenue are counted. Add roughly $1.10/MAU/month of blended ARPU and paid
acquisition only works at very low CPI. Lifetimes above are assumptions, not measured; they are
the least reliable numbers in this document and should be replaced with cohort data as soon as
there is any.

---

## 6. Revenue projections

Assumptions: 5% conversion · 15/45/40 mix · 25% of free users watch 5 ads/day · $9 blended eCPM ·
2.5% of MAU/month buy one-time at $9 net · Pro model spend $0.713/sub/mo (12 questions + 30
horoscopes) · free model spend 5 questions/mo · infra scaled linearly from $420 at 5K MAU.

| Metric | 5K MAU | 15K MAU | 50K MAU | 150K MAU |
|---|---|---|---|---|
| Pro subscribers (5%) | 250 | 750 | 2,500 | 7,500 |
| — weekly / monthly / annual | 38 / 113 / 100 | 113 / 338 / 300 | 375 / 1,125 / 1,000 | 1,125 / 3,375 / 3,000 |
| Subscription net/mo | $2,793 | $8,341 | $27,743 | $83,228 |
| Rewarded ad net/mo | $1,603 | $4,809 | $16,031 | $48,094 |
| One-time net/mo | $1,125 | $3,375 | $11,250 | $33,750 |
| **Total net revenue/mo** | **$5,521** | **$16,526** | **$55,024** | **$165,071** |
| Net ARR | $66,249 | $198,306 | $660,285 | $1,980,855 |
| Gross billings/mo | $6,212 | $18,593 | $61,905 | $185,714 |
| — Pro model spend | −$178 | −$535 | −$1,782 | −$5,346 |
| — Free model spend | −$19 | −$56 | −$188 | −$564 |
| — Infra (Firestore/Functions/Prokerala) | −$420 | −$1,260 | −$4,200 | −$12,600 |
| **Total COGS** | −$617 | −$1,851 | −$6,170 | −$18,510 |
| **Contribution/mo** | $4,904 | $14,674 | $48,854 | $146,561 |
| **Gross margin** | 88.8% | 88.8% | 88.8% | 88.8% |
| ARPU / MAU / mo | $1.10 | $1.10 | $1.10 | $1.10 |

**These are gross/contribution margins, not net profit.** They exclude customer acquisition,
salaries, refunds and chargebacks (material in this category), payment disputes, and income tax.
Do not present 88.8% as a net margin.

### The store-fee cliff at 150K MAU

At 150K MAU gross billings reach ~$2.23M/yr, which crosses Google's $1M threshold. Per the
plan's own instruction, `STORE_FEE_RATE` moves to 0.30 and every budget re-derives automatically.

| | 15% fee | 30% fee |
|---|---|---|
| Net revenue/mo | $164,790 | **$144,197** |
| Net ARR | $1,977,483 | **$1,730,362** |

The margin floor still holds at 30% — but the annual plan's budget falls to $0.741, which after
daily horoscopes leaves only **13 premium answers/month**. Fixing the horoscope leak is a
prerequisite for scaling past ~$1M, not a nice-to-have.

### Path to $5M ARR

| Lever | Requirement |
|---|---|
| Volume only, ARPU $1.10 | 379,000 MAU |
| ARPU $2.00 (7% conversion + better annual mix) | 208,000 MAU |
| ARPU $2.50 (add $29.99 lifetime tier + regional pricing) | 167,000 MAU |

ARPU is the cheaper lever. Conversion and mix are paywall-and-onboarding problems; tripling MAU
is a paid-acquisition problem with a CAC attached. Order of work: conversion rate → annual mix →
regional price tiers → volume.

---

## 7. Why nothing is a dead end

A free user out of credits has four clean exits: watch a rewarded video (4/day), build a streak,
buy a question pack, or subscribe. A subscriber past their budget gets a shorter answer, never an
error. No state in the app terminates without an action.

---

## 8. Open risks

1. **Horoscope budget leak** (§2) — overstates annual capacity by 42%. Fix before scale.
2. **Natal chart lifetime unlock is unbuilt** — product ID only. Earlier drafts projected 10–15%
   of revenue against it; this document projects $0.
3. **Lifetimes are assumed, not measured** — every LTV and CAC figure inherits that uncertainty.
4. **iOS is not modelled.** 15% assumes Google's first-$1M rate. Apple requires Small Business
   Program enrolment for 15%, otherwise 30% in year one.
5. **Ad revenue is ~29% of net** and depends on a $9 blended eCPM. A geo mix heavier in
   India/SEA/Brazil could halve that; rewarded eCPM there runs $1–4.
6. **The 5% conversion rate is unvalidated** until the paywall funnel is instrumented.

---

## 9. Corrections against the earlier draft

| Item | Earlier draft | Actual |
|---|---|---|
| Weekly / monthly / annual | $2.99 / $8.99 / $49.99 | **$6.99 / $12.99 / $79.99** |
| Question packs | 5/15/35/80 q, $1.99–$19.99 | **4/12/20/40 q, $2.99–$16.99** |
| Pro daily cap | "never locked out", unstated | **30/day, disclosure mandatory** |
| Blended ARPU | $6.50 per subscriber | **$1.10 per MAU** |
| Margin claim | "77% net profit margin" | **88.8% gross margin**; net unknown without CAC |
| Store fee | 15% applied to ad revenue too | Ads carry **no** store fee |
| Natal PDF | $14.99, 10–15% of revenue | **Not a product** |
| LTV | $38–48 blended | **$61.01 blended** |

At $49.99/yr the annual plan nets $3.54/mo, leaving **$0.313** of model spend after infra and
reserve — **14 premium answers/month**, before the horoscope leak. The plan had already rejected
$70/yr for being too thin at ~28. That is why the draft's prices cannot ship.
