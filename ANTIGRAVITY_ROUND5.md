# Antigravity round 5: Your person, the Ask question library and new paywalls, then the release APK

Project: `~/Downloads/Astrology 2`. There is a new commit on top of your work:

```
ea04ec5 Your person, the Ask question library, and new paywalls
```

Your own uncommitted work is untouched: engravings, moon, video, credits sheet, sound/void, flame. Finish it, then commit it separately.

## Rules

- Never print or commit `local.properties` or `backend/functions/.env`.
- Don't commit `TodayHeader.kt`, `WelcomeScreen.kt`, `review_screens/` or version bumps.
- Fix compile errors with the smallest change that keeps the intent. Never revert a feature. Never add fake data or hardcoded prices.
- Adarsh approves a **functions-only** deploy by sending you this prompt. Do not change any console settings, Firestore data, RevenueCat or Play Console.

## 1. Build and test

```bash
cd backend/functions && npm ci && npm test      # 168/168 expected
cd ../.. && ./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

This code was written without a compiler. The likely compile spots:

**Your person**
- `data/partner/YourPerson.kt`: `withContext(Dispatchers.Main)` and `codePointCount`.
- `ui/partner/YourPersonScreen.kt`: the wheel pickers use `LazyListScope.items(count=…)` and snapping.
- `ui/partner/PartnerChangePaywall.kt`: it calls `TermsAndPrivacySheet(palette = PaywallPalette.Relationship, onDismiss)`.

**Ask**
- `ui/ask/AskQuestionPrompts.kt`: `animateEnterExit` (`@OptIn ExperimentalAnimationApi`), a `HorizontalPager` inside MainScreen's pager, and Dialog insets with `decorFitsSystemWindows = false`.
- `data/AskQuestionBank.kt`.

**Paywalls**
- `ui/premium/PremiumScreen.kt`:
  - RevenueCat fields (`subscriptionOptions?.basePlan`, `defaultOption`, `freePhase`, `billingPeriod`);
  - `pressable(haptic = null, role = Role.RadioButton, …)`;
  - `semantics(mergeDescendants = true) { selected = … }`.
- `NatalChartUnlockScreen.kt`: `produceState<UserProfile?>`, `produceState<Bitmap?>`.
- `ReportPaywallParts.kt`.
- `CompatibilityReportPaywall.kt`: reads `CompatibilityReportSubject.current` via `by`.
- `YearForecastPaywall.kt`.

**Other**
- `data/BillingManager.kt`: `purchasePartnerChange()` and `partnerChangePackage`.
- `CosmicOracleManager.kt`: the your-person block.

## 2. Deploy functions

```bash
cd backend/functions && firebase deploy --only functions
firebase functions:log --only api -n 50
```

This deploy adds `GET/POST /partner`, and makes reconciliation grant partner-change credits for `orbitara_partner_change`.

## 3. QA on the phone

Test in light and dark mode. Save screenshots to `review_screens/qa_round5/`.

### Your person

It is separate from the compatibility report; nothing connects them.

- **Profile.** Tap "Your person". A full-screen page opens with name plus iOS-style wheel pickers (day, month, year) in a bottom sheet, with haptic ticks. Save.
  - The saved page shows their name, date of birth and Western Sun sign, plus Moon only when it is certain.
  - It also shows an element-pairing line. No percentages.
- **Pencil.** Tap it. The dialog "Are you sure you want to change your soulmate?" appears.
  - "Keep {name}" is the main button.
  - "Change" is the quiet option, and it opens the editor.
- **Change limit.** Change the person twice.
  - The third attempt within 15 days opens the **partner change paywall**. Its copy is tender; the price comes only from the store.
  - Saving the same person again never counts as a change.
- **Purchase.** With a licence tester, buy one change. It lands and the editor opens. The credit is spent exactly once.
- **Existing partner.** A user who already had a partner (the old `PartnerManager` store) keeps it after updating.
- **Ask context.** Ask a love question. Check (via logcat breadcrumb, or by reading the answer) that it uses your person's signs.

### Compatibility report

- Enter a partner **inside the Compatibility tool**, then open the report paywall. It shows that person, not "your person".
- Open the report paywall with no partner entered. It asks "Who is this report for?", and "Open Compatibility" opens the tool.

### Ask

- **Composer icon.** A question icon sits in the composer. On the first Ask visit after sign-up, the "Not sure what to ask?" popup appears.
  - ✕ closes it, and so does tapping anywhere outside it.
  - The topic chips swipe.
  - Each topic shows 5 questions, plus "More questions".
  - The popup comes back at most once every 3 hours. To test it, move the phone's clock forward.
- **Library.** "More questions" opens the full-page library: 12–15 questions per topic, shuffled on every open, calm motion.
  - Intimacy shows as Pro. For a free user it opens the Pro paywall.
- **Routing.** Tap a Money question and the Money tab opens with it sent. Check the same for each topic.
- **Love gate.**
  - With no person, tapping the Love tab or a love question opens the Your person page. After saving, Love opens and the question is sent.
  - Love chips use their name: "Does {name} actually love me?" and similar.
- **Home.** Daily questions from Home land on the right tab. Intimacy questions go to Intimacy, not Love.

### Paywalls

- Check each one on a 6-inch phone: **Pro**, **Natal chart PDF**, **Compatibility report**, **Your 2027** and **Partner change**.
  - The buy button and price are visible without scrolling.
  - Prices appear only once the store loads.
  - Restore, Terms and Privacy links are present.
  - Light and dark both look right.
- **Pro plans.**
  - Weekly, monthly and yearly are listed.
  - Yearly is marked "Most popular" and shows a saving computed from the real prices. For example, with the prices Adarsh set it should show about "Save 52%". Report the number you see.
- **Pro context headlines.** Open the Pro paywall from Deep Reading, Intimacy, Ask limit, Palm and Numerology. Each shows its own headline.
- **Free vs Pro comparison.** It lists only real benefits.
  - Pro does **not** include compatibility reports; those are bought separately.
  - If a benefit is wrong, fix the copy, not the gating.

### Regression pass

Re-test these quickly:

- Home: streak flame, black corners fixed.
- Explore overlays don't let taps through.
- Ask on free, Pro, and Pro with Deep Reading (GPT-4o), checking the model in logcat.
- Deep Reading resets to off on every tab visit.
- Palm reading.
- Both paid reports: writing, then Download.

## 4. Release APK

```bash
./gradlew clean :app:assembleRelease :app:bundleRelease -PversionCode=44 -PversionName=1.6.1
```

- Build a universal APK, using splits `universalApk` or `bundletool --mode=universal`.
- Copy the outputs to:
  - `~/Downloads/Orbitara-1.6.1-release.apk`
  - `~/Downloads/Orbitara-1.6.1-release.aab`
- Install the release APK on the phone and repeat the Your person, Ask and Pro paywall checks on it.

## 5. Report back

- Test and deploy results, and every fix you made (file plus one line).
- The QA results with screenshot paths, including the "Save X%" figure you saw.
- The APK and AAB paths, sizes and SHA-256.

## For Adarsh: products to create in Play Console and add to RevenueCat

| Product | Type | ID |
|---|---|---|
| Pro | subscriptions: weekly, monthly, yearly | the existing Pro IDs in `SubscriptionManager`. Set up the offerings with weekly, monthly and annual packages. |
| Natal chart PDF | one-time, non-consumable | `orbitara_natal_chart_lifetime` |
| Compatibility report | **consumable** | `orbitara_compatibility_report` |
| Your 2027 | one-time, non-consumable | `orbitara_forecast_2027` |
| **Change your person** (new) | **consumable**, e.g. $4.99 | `orbitara_partner_change` |
