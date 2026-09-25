# Antigravity round 2: build and QA the refined Explore sub-pages

Project: `~/Downloads/Astrology 2`. New commit on top of your `2e26ac2`:

```
6e19c79 Explore sub-pages, round two: one honest compatibility score, calmer visuals
```

The same hard rules as round 1 apply:

- Never print or commit `local.properties`.
- Don't commit `TodayHeader.kt`, `WelcomeScreen.kt`, `review_screens/` or version bumps.
- Don't touch RevenueCat, Play Console or Firebase config.
- Ask Adarsh before any `firebase deploy`.
- Fix compile errors with the smallest change that keeps the intent. Don't revert commits.

## 1. Build and test

```
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
cd backend/functions && npm test     # 129/129 passed before handoff
```

These files were edited without a compiler. Check them first if the build fails:

- `data/CompatibilityEngine.kt`, `data/CompatibilitySynastryEngine.kt`
- `data/CompatibilityDocumentBuilder.kt`, `data/CompatibilityReportService.kt`
- `data/AspectEngine.kt`
- `ui/components/CelestialEventVisual.kt`, `ui/components/ConstellationMapVisual.kt`, `ui/components/CelestialNode.kt`
  - `CelestialNode.kt` has `(size * 0.38f).coerceIn(10.dp, 13.dp)`.
- `ui/components/IosControls.kt`, `ui/components/ShareableDailyStoryCard.kt`
- `ui/components/DimensionalAstrolabe.kt`, `ui/components/PlacementsCarousel.kt`
- `ui/premium/CompatibilityReportPaywall.kt`, `ui/void_/VoidViewModel.kt`
- Test: `app/src/test/.../DossierProductsTest.kt`.
  - The first test now expects `dossierPages` to be empty.
  - Update any other unit test whose expected compatibility score or verdict text changed. The score range is now 0–100 and the verdicts are plain. Keep the test's intent.

Round 1 files to watch for `serifDisplayMedium`, `withFrameMillis`, `ModalBottomSheet(shape=…)` or a local `data class` inside a function, if any of them still fails:

- Tarot, Palmistry, Compatibility, Natal
- Sound, Journal, Orba, Numerology
- the two paywalls

## 2. Install and run QA on the phone

Save screenshots in both light and dark theme to `review_screens/qa_round2/`. Walk every page under Explore.

- **Tarot:** landing (engraved sky, two spread rows) → daily draw → flip → reading → share. Three-card spread shows Past, Present and Future sections. The daily card reopens face up.
- **Palm reading:**
  - Camera: corner marks and a visible shutter.
  - "Reading your palm" state.
  - Result: four written lines with no scores, and "Ask about your palm".
  - Back returns from the camera to the form instead of closing the tool.
- **Compatibility:**
  - The form's day and year start empty.
  - The result shows "N out of 100" with the method line.
  - Saved readings, the report paywall, the PDF preview, and the share card showing "N / 100".
- **Year ahead paywall:**
  - Solid primary button with the local price, and a real page count.
  - Locked pages are covered on Android 11 and below.
  - Checkout opens. **It must not unlock without a purchase.**
- **Vedic chart:**
  - Title "Your birth chart" plus the Vedic (Lahiri) note.
  - With no birth time, an "approximate" note appears.
  - Tapping a planet row scrolls to the wheel.
  - Planet and house sheets list dignities as exalted, own sign or debilitated.
- **The twelve signs:** a sign sheet labelled Western, with a constellation line drawing and no twinkle.
- **Sky now / Coming up / event detail / planet sheet:** gold line drawings only, with no glow or pulse.
- **Orba:** 60-second reset with the engraved sky and disc. With the phone's "Remove animations" setting on, the minute must still take 60 seconds. Check pause and resume from background, and the hand-off to Ask.
- **Sound:**
  - Nothing plays until you tap Play.
  - Audio pauses in the background and stops when the page closes.
  - There are no health claims.
- **Journal:**
  - Write, edit (the date stays the same) and delete an entry.
  - Pull to refresh.
  - A draft survives closing the sheet.
- **Numerology:** numbers come from the real name and birth date. With missing details, it says what to add.
- **Any screen using `IosNavigationBar`** (auth and settings pages): ink chevron with no blue or glass.

Report anything that crashes, overflows or looks wrong, with a screenshot.

## 3. Backend (after Adarsh approves)

The `/palmistry` prompt was changed: no scores, plain language, temperature 0.4. It also fixes a crash where `aiLimitCheck` was referenced out of scope. This deploys together with the round-1 Ask changes:

```
firebase deploy --only functions
```

## 4. Release

```
./gradlew :app:bundleRelease
```

- R8 must pass.
- Report the AAB path and size.
- Do not upload to Play.

## 5. Report back

- Build, test and lint results, and every fix you made (file plus one line).
- QA findings with screenshots.
- The release artifact path.
