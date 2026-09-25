# Antigravity round 3: build, QA the paid reports, new Home and Profile, then release

Project: `~/Downloads/Astrology 2`. New commits on top of `6e19c79`:

```
e9904ad Home, Profile, Explore, Ask: editorial Home, streak flame back, personal answers
caae3d4 Paid reports v2: Western facts, GPT-4o writing, engraved PDFs, 3 free pages
f922be7 Backend: /report-writing — GPT-4o writes the paid reports from computed facts
```

## Hard rules

These are the same as before.

- Never print or commit `local.properties`.
- Don't commit `TodayHeader.kt` (it holds Adarsh's own `CelestialThemeSwitch` change; keep it in the build), `WelcomeScreen.kt`, `review_screens/` or version bumps.
- Don't touch RevenueCat, Play Console or Firebase config.
- **Ask Adarsh before any `firebase deploy`.**
- Fix compile errors with the smallest change that keeps the intent. Never revert a commit.

## 1. Build and test

```
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
cd backend/functions && npm test          # 158/158 before handoff
```

All of this Kotlin was written without a compiler. The spots most likely to fail:

**Reports**
- The whole of `data/reports/`: WesternCharts, Year2027Facts, CompatFacts, ReportWriting, YearReportBuilder, CompatReportBuilder.
  - Year2027Facts relies on smart casts and on `::dateOf` referencing a private function.
  - `Tone.jsonName()` is `internal`.
- `utils/report/ReportArt.kt`: it names all 50 engraving drawables and the fonts directly; LRU map.
- `ReportLayout` `Block.Plate`.
- The two print renderers and the two paywalls. The paywalls have local functions that mutate state, an `LruCache` inside `remember`, `data object` inside sealed interfaces, and `ButtonDefaults.buttonColors(disabled…)`.

**Home**
- `CosmicStreakFlame.kt` uses `Path.quadraticTo`; fall back to `quadraticBezierTo` on an older Compose UI.
- `HoroscopeCard`/`MoonPhase` use `return@Column`.
- `MoonPhase.kt` uses `withTransform`.

**Profile**
- It imports `internal` symbols from `ui.explore` (`computeBigThree`, `BigThreeRow`).

**Ask**
- `CosmicOracleManager.buildWesternBigThreeBlock`.
- The `analyzePalm` JSON block.
- `RecommendedQuestions.categoryForGoal`.

**Tests**
- New: `app/src/test/.../data/reports/Year2027FactsTest.kt` and `YearReportBuilderTest.kt`.
- The 2027 dates are asserted within ±1 day. If one is off by exactly one day, report it; don't loosen the test beyond ±1 without telling Adarsh.

## 2. Sample PDFs for review (important)

After it builds, produce the reports and save them to `review_screens/pdf_round3/`. Use the debug build's admin panel (5 taps on the profile photo) or a small instrumented test.

**Your 2027:** two copies, `Ivory` (light) and `Midnight` (dark), for a test profile:

- born 12 Sep 1995, 06:30, in Prague;
- then again with no birth time.

**Compatibility:** Ivory and Midnight copies for a test couple:

- 4 Nov 1996;
- 15 Jul 1994.

Also export PNGs of pages 1–4 of each, into the same folder.

Check each PDF for:

- The cover engraving shows, and is not blank or blocky.
- The text never overlaps the engraving badly.
- There are no empty pages.
- The dates are sensible:
  - Mercury is retrograde around Feb 10–Mar 3, Jun 11–Jul 5 and Oct 7–28.
  - The solar eclipses fall on Feb 6 and Aug 2.
  - Jupiter enters Virgo around Jul 26.
- The file size is reasonable (under 15 MB). If the grain tiling bloats the file, reduce or skip the grain in PDF output only.

## 3. Install and QA on the phone

Take screenshots in light and dark mode and save them to `review_screens/qa_round3/`.

**Home**
- There are no boxes: an open editorial flow on the engraved sky.
- The streak flame and count sit at the top; tapping them opens the streak roadmap.
- The corners of the screen are not black, in either theme or with the display's rounded corners.
- The moon appears as a drawn disc in light mode and a photo in dark mode.
- The daily question sits in the open, not in a box.

**Explore**
- Open Palm reading or Compatibility, tap empty space, and nothing behind reacts. Do the same for every premium overlay (paywalls, the question pack screen).

**Profile**
- Hero, big three, streak, birth details with edit, library, membership and restore purchases all show.
- Settings rows use hairlines.
- 5 taps on the avatar opens admin on a debug build only.

**Your 2027 paywall**
- Pages 1–3 are readable and the rest are covered, on Android 11 and below as well.
- The price shows only once the store has loaded it.
- Checkout opens (the product must exist). After purchase, "Writing your year…" shows while writing, and the pages then change to the written version once the backend is deployed.
- The Download and Share buttons work.
- The Light/Dark paper toggle works.

**Compatibility report paywall**
- It has the same shape as the 2027 paywall.
- With an included report, the button reads "Open report (included)". The allowance drops by exactly one, and reopening later does not spend again.
- Buying one opens that couple's report.

**Ask**
- Ask "Will I get a new job this year?". The answer should:
  - start with a direct verdict;
  - give 2–4 short reasons that each name a placement or transit;
  - end with one practical step;
  - contain no preamble.

## 4. Backend deploy (only after Adarsh says yes)

```
cd backend/functions && npm test && firebase deploy --only functions
```

What this deploys:

- the new `POST /report-writing`;
- the removal of `/year-forecast-2027` and `/compatibility-dossier`;
- the api timeout raised to 180 s;
- the RevenueCat reconciliation that sets `forecast2027Unlocked`;
- the new Ask prompt rules, with a 20,000-character context limit;
- the `/palmistry` prompt.

After the deploy succeeds, change `MAX_SYSTEM_OVERRIDE_CHARS` in `app/src/main/java/com/orbitara/astrology/data/BackendApiClient.kt` to `20_000`. Do not do it before: an older backend refuses a longer context. Then rebuild.

Then run one real test purchase per product on the internal testing track, with a licence tester, and confirm the written PDF arrives.

## 5. Visual assets (Adarsh downloads them; you process them)

`ORBITARA_VISUAL_ASSETS.md` in the project root lists every source, with its licence and direct link. Once Adarsh has put the downloads in `design_assets/source/`:

1. **Hevelius plates.** Use the Wikimedia Commons "Tavola" files, or the Tartu PDF for Aries and Cygnus.
   - Process them with section 7.1 of that file: grayscale, flatten the paper, levels, then ink as alpha.
   - Produce `engraving_<key>.webp` (figure mask for dark mode) and `engraving_<key>_ink.webp` (ink mask for light mode) at 1440 px wide, replacing the current 720 px files with the same names.
   - Keep each file under 350 KB. Check that the APK size increase is acceptable (report the before and after sizes).
2. **Paper grain.** Generate `paper_grain.webp` with section 7.4 of the same file (it is owned by us and needs no credit).
3. **Moon.** Leave it unless Adarsh asks. The optional NASA SVS frames are described in section 7.7.
4. **Credits.** Add the credits text from section 9 of `ORBITARA_VISUAL_ASSETS.md` to Settings → About → Image credits. It must include "Hevelius images courtesy of U.S. Naval Observatory and the Space Telescope Science Institute." until every plate has been replaced with the public-domain Commons or Tartu scans.

## 6. Release build

```
./gradlew :app:bundleRelease
```

- R8 must pass. Add keep rules only where a crash proves they are needed.
- Report the AAB path and size.
- **Do not upload to Play.**

## 7. Report back

- Build, test and lint results.
- Every fix you made (file plus one line).
- The PDFs and screenshots, with any issues you saw.
- The deploy result.
- The release artifact path.
