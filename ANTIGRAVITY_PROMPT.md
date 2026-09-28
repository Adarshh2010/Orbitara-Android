# Antigravity: build, verify and install Orbitara

Project: `~/Downloads/Astrology 2` (Android, Kotlin/Compose; backend in `backend/functions`).
Recent commits (newest first), all on the current branch:

```
20d65a0 Your 2027: show only the store's localised price
01d6b90 Compatibility paywall: no USD fallback price before the store price loads
47025b6 Reports: drop page counts that did not match the documents
06965f7 Replace sparkle icons and twinkles with Orbitara's own orbit glyph
206cef9 Onboarding: remove invented testimonials and unsupported claims
b6c55e5 Your 2027: real checkout, no invented astronomy, no wasted model call
a4eac59 Profile: hidden admin (five taps on the avatar, allow-listed accounts only)
627ac6b Explore: four plain groups, with Orbitara Wellness as its own area
4af5bbd Ask: answers use the chart and the conversation; model plan; Gemini follow-ups
aba0693 Explore events: 82 verified sky events, Sep 2026 to 2028
… earlier: EngravedSky backgrounds, Home tweaks, DailyQuestionCard categories
```

## Hard rules

- Never print, commit or send `local.properties`. It holds live secrets.
- Do not commit `TodayHeader.kt`, `WelcomeScreen.kt`, `review_screens/`, or any
  `app/build.gradle.kts` version bump.
- Do not change RevenueCat, Play Console or Firebase production config.
- **Ask Adarsh before running `firebase deploy`.** Tell him what it will deploy
  and wait for a clear yes.
- Do not add demo data, and do not replace any empty state with sample content.
- Fix compile errors with the smallest change that keeps the intent of the
  commit. Do not revert whole commits.

## 1. Build

```
./gradlew clean :app:assembleDebug
```

Fix every compile error. Likely spots, since these files were edited without
a compiler:

- `ui/premium/YearForecastPaywall.kt`. It now uses `billingManager`,
  `forecastPackage`, `purchaseState`, `isProcessing`, `unlockCta`,
  `previewPages` and a `LaunchedEffect` on `purchaseState.result`. Imports
  come from `com.orbitara.astrology.data.*`: `BillingManager`,
  `PurchaseResult`, `PricingFormatter`, `AnalyticsManager`.
- `data/BillingManager.kt`. New additions: `purchaseForecast2027()`,
  `_forecast2027Package` / `forecast2027Package`, and the "Your 2027"
  grant in `handleCustomerInfo`.
- `data/AnalyticsManager.kt`. New `PaywallSurface.YearForecast`. If any
  `when` over `PaywallSurface` is exhaustive, add the branch.
- `data/SubscriptionManager.kt`. New `activateForecast2027()`.
  `unlockForecast2027` is now DEBUG-only.
- `data/YearForecast2027Engine.kt`. This file was rewritten and shrank from
  1,124 to about 130 lines. `generatePersonalized` no longer exists. Its only
  caller was the paywall, and it has been removed there.
- `data/LocalNatalChart.kt`. `castForProfile` now returns an empty
  `NatalChartData()` when birth details are missing. It no longer
  substitutes 1998 or London.
- `ui/natal/NatalWheelScreen.kt`. New message state when there is no chart.
- `ui/community/TestimonialsScreen.kt`. The invented stories were removed and
  replaced with `WHAT_ORBITARA_READS`. Delete imports that are now unused only
  if they cause errors.
- `ui/components/OrbitaraGlyphs.kt`. New `ImageVector`, used in place of
  `Icons.Rounded.AutoAwesome` and `Icons.Rounded.Stars` in 9 files.
- Explore files (`ui/explore/*`). These include ExploreOrbit, ExploreWestern,
  ExploreLive, ExplorePlanetSheet and ExploreSections.

Then run:

```
./gradlew :app:lintDebug :app:testDebugUnitTest
cd backend/functions && npm test        # expect 129/129
```

## 2. Install on the USB phone

```
./gradlew :app:installDebug
```

## 3. Device QA

Take screenshots in both light and dark theme, and save them to
`review_screens/qa_<date>/`.

1. **Home.** Check the engraved sky wash behind the header. Check that the
   Daily Question categories reshuffle on every visit. Check that the
   horoscope shows "Lean into" and "Let go of", and that there is no general
   line.
2. **Explore.**
   - The Tonight card: the orbit ring turns with the local clock, "Up now"
     lists only planets actually above the horizon, the Moon line is shown,
     and Mercury status is shown.
   - The "Western zodiac" Big Three row. It is not tappable.
   - Four groups, including ORBITARA WELLNESS (Orba, Sound Sanctuary, Journal).
   - The events list is chronological, starts from today and contains no
     past events.
   - The planet sheet pager.
3. **Ask.**
   - Ask a question, then a follow-up that refers to "that".
   - The answer should use the first turn, and follow-up chips should appear.
   - Answers are short and direct.
   - *This needs the backend deploy (step 4). Before the deploy, only check
     that nothing crashes.*
4. **Your 2027** (Explore → Your 2027).
   - The preview pager shows the real page count, not 28.
   - The button reads "Unlock Your 2027 · <local price>", or no price while
     the store loads.
   - Tapping opens Google Play checkout. **It must not unlock without a
     purchase.**
   - The first page renders. Later pages are blurred until purchase.
   - If checkout says the product isn't available, report it. The product
     `orbitara_forecast_2027` must exist in Play Console and in a RevenueCat
     offering. That is Adarsh's dashboard task; don't do it.
5. **Onboarding step 7.**
   - It shows "WHY ORBITARA" with three numbered lines.
   - There are no named testimonials and no "4.95 rating".
   - The comparison sheet shows "Calculated / JPL / Yours".
6. **Birth chart**, with a profile that has no birth place. It should show
   the "Add your birth date and place" message, not a chart.
7. **Profile.**
   - Tap the avatar 5 times quickly. The admin panel opens only on a debug
     build or for the allow-listed account.
   - A single tap still opens the photo picker after a short delay.
8. **Icon sweep.** No four-point sparkle icons should appear anywhere. The
   gold orbit glyph is in their place.
9. **Low-end check.** Run on an API 26–28 emulator or a small phone. Explore
   and Home should scroll without jank, and the engravings should load.

## 4. Backend deploy (only after Adarsh says yes)

The Ask changes live in `backend/functions`: `index.js` `/ask`, and
`src/services/aiService.js`, `budgetService.js` and `pricing.js`. They
change the following:

- The client's chart context and the last 4 turns are now read.
- Horoscope uses GPT-4o.
- Ask uses GPT-4o for a free user's first 10 questions, then 4o-mini.
- Follow-up chips come from Gemini Flash, called in parallel.

Deploy command, after approval:

```
cd backend/functions && npm test && firebase deploy --only functions
```

The `/year-forecast-2027` endpoint is no longer called by the app. Leave it
deployed and don't delete it.

## 5. Release build

```
./gradlew :app:bundleRelease :app:assembleRelease
```

- R8 must pass. Add keep rules only where a crash or error proves they are
  needed.
- Report the AAB and APK paths and their sizes.
- **Do not upload to Play.**

## 6. Report back

- Build, lint and test results.
- Every fix you made, with file and one line each.
- QA screenshots (light and dark) and anything that looked wrong.
- Whether checkout for `orbitara_forecast_2027` opened.
- Release artifact paths.
