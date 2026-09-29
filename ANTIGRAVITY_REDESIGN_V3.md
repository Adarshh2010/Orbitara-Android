# Antigravity prompt: build, test, deploy and QA the v3 redesign

Paste everything below into Antigravity with the `Astrology 2` project open.

---

The code for this release is already written and committed on the git branch `redesign/paywall-profile-pdf` (two commits on top of `main`). Your job is ONLY:
1. make it compile,
2. run the tests,
3. deploy the backend,
4. QA it on the phone,
5. report back.

Do not redesign, restyle, rename or rewrite anything. When something fails, make the smallest fix that keeps the intent, and list it in your report.

Hard rules:
- Never bring back these lines anywhere in user-facing text:
  - "Western zodiac", "sidereal", "Lahiri", "Vedic chart · sidereal";
  - "NASA JPL", "Swiss Ephemeris";
  - fake ratings such as "4.9 / 5".
  (The "How your chart is calculated" sheet may keep its technical detail.)
- Never say "AI" to the user. No sparkle, glitter or star-burst icons.
- Never invent prices, ratings, reviews or chart data. Every price comes from RevenueCat.
- Do not change billing, product IDs, the navigation graph or package names.

## 0. Branch

```
git fetch --all
git checkout redesign/paywall-profile-pdf
git log --oneline -3   # expect "Review fixes on 1.8.0 …" and "Natal wheel, profile, paywalls …"
```

## 1. What changed, so you can test it

- **New natal wheel** (`utils/NatalWheelRenderer.kt`, `ui/natal/NatalChartWheel.kt`):
  - Ascendant on the left, signs counter-clockwise, 1°/5°/10° ruler.
  - Whole-sign houses, gold AC–DC axis.
  - Planet glyphs with degree and ℞; crowded planets spread out with leader lines.
  - Aspect lines: blue for flowing, red for tense, dashed for sextile.
  - Draws itself in on open; stays still with Remove animations on.
  - The same renderer draws the in-app wheel, the PDF poster and the share card.
- **Chart access** (`ChartAccess` in `NatalChartWheel.kt`):
  - Free: Sun, Moon, Mercury, Venus and houses 1–4.
  - Everything else opens a locked sheet with "Read it with Pro" and "Or unlock your birth chart once".
  - Pro OR the one-time birth chart unlock opens everything.
  - The North Indian chart is now viewable by everyone. Its house taps follow the same rule.
- **One zodiac for the reader** (`data/WesternChartView.kt`):
  - The wheel, placement list, reading sheets, poster, share card and natal PDF reading all use the seasonal zodiac.
  - So every sign matches the reader's known Sun sign and the big three.
  - The North Indian chart stays in its own frame.
- **Profile**:
  - New hero: turning gold ring on the portrait and a membership chip.
  - Big three, then stat tiles (streak, matches, journal).
  - "Your birth chart" section: wheel or North Indian toggle, placements list with Pro locks, PDF callout.
  - Then birth details, library, membership, settings and account, as before.
- **Paywalls**:
  - Shared kit in `ui/premium/PaywallKit.kt`:
    - live orrery hero (planets at true relative speeds);
    - feature medallions;
    - plan cards: Annual first, "Best value" ribbon, per-week price, Save %;
    - CTA button with a slow light sweep.
  - Pro paywall rebuilt on the kit. The fake rating strip is removed.
  - Birth chart unlock:
    - hero is the reader's own wheel;
    - new "What's inside" list, which mentions the multi-page written reading.
  - 2027 and compatibility paywalls use the new CTA and assurances.
- **Welcome screen**:
  - Gold corner brackets like an atlas plate.
  - The live sky of this minute drawn as a wheel.
  - Live date and Moon phase in the margins.
  - Three-beat story with progress bars (tap to advance).
  - Slide to begin, and "I already have an account".
- **Natal PDF**:
  - The poster is now page 1.
  - Then a multi-page A4 reading: glance table, big three, balance, gifts, one chapter per planet, love/work/money, aspects, houses, and a letter.
  - Written by the backend `/report-writing` with `kind: "natal"` (GPT-4o), cached.
  - Falls back to Orbitara's own library if the network fails.
  - The server refuses with 402 unless `natalChartUnlocked` is true.
- **PDF engine**:
  - Table rows grow with their text (no overlap).
  - Soft page breaks, no grain texture.
  - Long labels are fitted or stacked.

## 2. Compile and test

```
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
cd backend/functions && npm test
```

This code was written without a compiler. Expect a few small API mismatches, for example:
- a Compose API version difference;
- an import;
- an unused-warning, if warnings are errors.

Fix each one in place. Do not delete tests; if a unit test asserts old copy (such as "First five" houses, or the old paywall strings), update it to the new behaviour. Backend: all tests must pass, including `natalReport.test.js`.

## 3. Deploy the backend

```
cd backend/functions && npm test && firebase deploy --only functions
```

Then check `firebase functions:log` for one `report-writing` call with `kind: natal` from an unlocked test account.

## 4. On-device QA (light AND dark, Remove animations on AND off)

`./gradlew :app:installDebug`, then check each item and fix anything that fails:

1. **Welcome:**
   - The wheel draws in, and the date and Moon phase are correct.
   - Story beats advance every ~4.6 s and on tap.
   - Brackets are in all four corners, with nothing clipped on a small phone (360 dp wide).
   - Slide to begin and "I already have an account" both work.
2. **Profile hero:**
   - Avatar tap opens the picker, and 5 quick taps still open admin (admin accounts only).
   - Name edit works.
   - The Upgrade chip opens the paywall; Pro shows "ORBITARA PRO".
3. **Stat tiles:** they open the streak roadmap, saved matches (or the compatibility tool when empty) and the journal.
4. **Birth chart on Profile and on the chart screen:**
   - Tap Sun, Moon, Mercury and Venus: the full sheet opens.
   - Tap Mars, Jupiter or Saturn: the locked sheet opens, and both buttons open the right paywall.
   - Tap houses 1–4 (open) and 5–12 (locked) on both the wheel and the North Indian chart.
   - A Pro account, and separately a birth-chart-unlock-only account, sees everything open and no "Pro" pills.
   - The planet shown selected on the wheel matches the sheet.
   - No glyph shows as a colour emoji. If one does, the font lacks text presentation; keep `︎` and, if needed, use a symbol font such as Noto Sans Symbols 2 (download link in section 6).
5. **Signs agree everywhere:** the Sun sign on Home = the big three = the wheel = the poster = the PDF reading. With no birth time: no rising sign or houses shown as fact.
6. **PDF (Profile › Download this chart as a PDF), with an unlocked account:**
   - "Writing your reading…" appears, then "Preparing your PDF…".
   - The file has the poster, then 10+ A4 pages.
   - Check both paper stocks: no overlapping text, no grain, no half-empty pages after a chapter.
   - Airplane mode: the PDF still builds from the library text.
7. **Pro paywall:**
   - The orrery moves slowly.
   - Annual is selected by default with "Best value", per-week price and Save %.
   - Prices match Play exactly; while loading, grey placeholders appear, never invented prices.
   - Buy, restore and Terms all work, and no rating strip appears.
8. **Birth chart unlock:**
   - The hero is the reader's own wheel, and the "What's inside" list shows.
   - Buying closes it and unlocks every planet and house immediately.
9. **2027 and compatibility paywalls:** the new button (light sweep), assurances line, purchase and restore all work.
10. **Home energy bars:**
    - Tapping a bar opens "What moves this today" with the same % as the bar.
    - Each area shows its own action.
11. **Accessibility:**
    - TalkBack reads the wheel description, plan cards (selected state) and locked rows.
    - Touch targets are at least 40 dp.
12. **Share chart:** the share card uses the new wheel, and its big three match the profile.

## 5. Release

- Bump the version code and name for the release, the way this project does it.
- Run `./gradlew :app:bundleRelease`.
- Open a PR from `redesign/paywall-profile-pdf` to `main`.

## 6. Only if a download is needed

Only if astro glyphs render as emoji or tofu on a test phone:
- Download Noto Sans Symbols 2 from https://fonts.google.com/noto/specimen/Noto+Sans+Symbols+2
- Put it in `app/src/main/res/font/notosanssymbols2_regular.ttf`.
- Use it as the `typeface` in `NatalChartWheel` (`ResourcesCompat.getFont`) and in `ChartPrintRenderer`/`ShareUtils`.

## Report back with

- every compile fix (file:line);
- tests changed and why;
- pass or fail for each QA item 1–12, with screenshots of items 1, 2, 4, 6 and 7 in both themes;
- the deploy log line for the natal report.
