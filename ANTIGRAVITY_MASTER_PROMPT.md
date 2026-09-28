# Orbitara: full hand-off to Antigravity (everything, ending with a ready APK)

You are finishing Orbitara, an Android astrology app (Kotlin + Jetpack Compose, Firebase Functions backend) for the US, UK, Canada and Australia. The work runs in this order:

1. Build and fix.
2. Download and process the real visual assets.
3. Wire them in.
4. Check the paid PDFs.
5. QA every screen in light and dark.
6. Deploy the backend (only after Adarsh approves).
7. Produce a signed release APK and AAB.

Work through the steps in order and tick each one off. At the end, report exactly what section 11 asks for.

Project folder: `~/Downloads/Astrology 2`
Test phone: connected over USB (`adb devices`).

---

## 0. Rules (read first, follow always)

1. `local.properties` holds live secrets. Never print it, log it, commit it or paste it anywhere.
2. **Do not commit:**
   - `app/src/main/java/com/orbitara/astrology/ui/home/today/TodayHeader.kt`, which holds Adarsh's own uncommitted change: `CelestialThemeSwitch` instead of `DayNightToggle`. Keep that change in the build.
   - `ui/onboarding/WelcomeScreen.kt`.
   - `review_screens/`.
   - Version bumps in `app/build.gradle.kts`. Pass the version on the command line instead (see §10).
3. **Stop and ask Adarsh** before any of these:
   - `firebase deploy`;
   - changing Firebase, RevenueCat or Play Console settings;
   - uploading to Play;
   - rotating keys;
   - any destructive git command (reset --hard, push --force, rebase of pushed commits).
4. **Fix compile errors with the smallest change that keeps the intent.** Never revert a feature commit. Never add demo data or fake numbers. Every number and date in the app must be real (calculated, or from the backend).
5. **Design rules:**
   - Nothing may look AI-made: no sparkles or glitter, no neon, no glowing gradients, no emoji, no coloured decorative dots, no boxes around everything.
   - Premium and editorial: serif headings, quiet gold, hairlines, generous space.
   - Must look right in both light and dark themes.
   - Motion respects the reduce-motion setting.
6. Commit your fixes in small commits with clear messages. Author: Adarsh Upadhyay <adarshupadhyay2955@gmail.com>.

---

## 1. Starting point

The latest commits you should see (`git log --oneline -8`) include:

```
e9904ad Home, Profile, Explore, Ask: editorial Home, streak flame back, personal answers
caae3d4 Paid reports v2: Western facts, GPT-4o writing, engraved PDFs, 3 free pages
f922be7 Backend: /report-writing — GPT-4o writes the paid reports from computed facts
6e19c79 Explore sub-pages, round two: one honest compatibility score, calmer visuals
2e26ac2 refactor(ui): update copy, wellness and readings views to Orbitara editorial tone
```

What changed recently, so you know what to test:

- **Paid reports.** "Your 2027" and the compatibility report are built from Western-zodiac facts calculated on the phone (`app/src/main/java/com/orbitara/astrology/data/reports/`). After purchase, GPT-4o writes them on the server through `POST /report-writing`.
  - The PDFs carry Hevelius engravings on Ivory (light) and Midnight (dark) paper. The code is in `utils/report/`, with the new `ReportArt.kt`.
  - The paywalls show the first 3 pages free and cover the rest. After purchase they fetch the writing, then offer Download and Share.
  - The compatibility unlock is decided on the server, once per couple.
- **Home.** An editorial layout with no boxes. The streak flame is back at the top. The black corners are fixed.
- **Explore.** Overlays no longer let taps fall through to the page behind them.
- **Profile.** Rebuilt: big three, streak, birth details, library, membership, settings. The hidden admin opens with 5 taps on the avatar.
- **Ask.**
  - The answer rules are placed first in the context.
  - Answers are direct.
  - They are personalised by age, gender, goal, work and life score.
  - Model plan: GPT-4o for the horoscope; Ask uses GPT-4o for a free user's first 10 questions, then gpt-4o-mini; follow-ups are written by Gemini.

---

## 2. Build, fix and test

```bash
./gradlew clean :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
cd backend/functions && npm ci && npm test      # expect 158/158 passing
```

A lot of this Kotlin was written without a compiler. Fix every error. These are the most likely spots:

- **`data/reports/*.kt`**:
  - `Year2027Facts` relies on smart casts on nullable dates and uses `::dateOf` as a private function reference.
  - `Tone.jsonName()` is `internal`.
  - `CompatFacts` uses `JSONObject.NULL`.
- **`utils/report/`**:
  - `ReportArt.kt` names all the `R.drawable.engraving_*` resources and `R.font.*` directly, and uses an LRU cache.
  - `ReportLayout.kt` has the new `Block.Plate`.
- **`utils/YearForecastPrintRenderer.kt` and `utils/CompatibilityPrintRenderer.kt`**: new overloads that take a `ReportDocument`.
- **`ui/premium/YearForecastPaywall.kt` and `ui/premium/CompatibilityReportPaywall.kt`**:
  - local functions that change state;
  - an `LruCache` inside `remember`;
  - `data object` inside a sealed interface;
  - `ButtonDefaults.buttonColors(disabledContainerColor=…)`.
- **`ui/components/CosmicStreakFlame.kt`**: `Path.quadraticTo`. If your Compose version lacks it, use `quadraticBezierTo`.
- **`ui/home/today/HoroscopeCard.kt` and `MoonPhase.kt`**: `return@Column` and `withTransform`.
- **`ui/profile/ProfileScreen.kt`**: imports `internal` functions from `ui.explore` (`computeBigThree`, `BigThreeRow`).
- **`data/CosmicOracleManager.kt`** (`buildWesternBigThreeBlock`), **`data/RecommendedQuestions.kt`** (`categoryForGoal`) and the `analyzePalm` JSON block in **`data/BackendApiClient.kt`**.
- **Tests** in `app/src/test/.../data/reports/`: `Year2027FactsTest`, `YearReportBuilderTest`.
  - The 2027 dates are asserted to within ±1 day. If a date misses by more than a day, report it and do not loosen the test.
  - Update any other old test that no longer matches the new behaviour, keeping the test's intent.

Stop only when the debug build, the unit tests and the backend tests are all green.

---

## 3. Download the visual assets

Create `design_assets/source/` and download everything below into it. Tools: `curl`, ImageMagick 7 (`magick`), `cwebp` (libwebp), `ffmpeg`, `pdfimages` (poppler), `jq`. On macOS, install any that are missing with `brew install imagemagick webp ffmpeg poppler jq`.

Use `curl -L --fail -A "OrbitaraAssetFetch/1.0 (adarshupadhyay2955@gmail.com)" -o <file> <url>`. Wikimedia asks for a descriptive User-Agent.

### 3.1 Hevelius engravings (public domain, 1690): higher-resolution replacements

**Step 1: list every file in the Commons category**, with its size, licence and direct URL:

```bash
curl -sL -A "OrbitaraAssetFetch/1.0" "https://commons.wikimedia.org/w/api.php?action=query&generator=categorymembers&gcmtitle=Category:Firmamentum_Sobiescianum,_sive_uranographia&gcmtype=file&gcmlimit=500&prop=imageinfo&iiprop=url|size|extmetadata&iiextmetadatafilter=LicenseShortName&format=json" \
 | jq -r '.query.pages[] | [.title, .imageinfo[0].width, .imageinfo[0].height, .imageinfo[0].extmetadata.LicenseShortName.value, .imageinfo[0].url] | @tsv' | sort > design_assets/source/hevelius_commons.tsv
```

Keep only files that are at least 2000 px wide and whose licence is "Public domain" or PDM.

**Step 2: download one plate for each key the app uses.**

A direct download URL has this pattern:

```
https://commons.wikimedia.org/wiki/Special:FilePath/<File name with spaces as %20>
```

Most files share this prefix:

```
Johannes Hevelius - Prodromus Astronomia - Volume III "Firmamentum Sobiescianum, sive uranographia" - 
```

In the table, **(prefix)** stands for that prefix. Confirm every name against `hevelius_commons.tsv`.

| App key | Commons file |
|---|---|
| taurus | (prefix)`Tavola CC - Taurus.jpg` |
| gemini | (prefix)`Tavola DD - Gemini.jpg` |
| cancer | (prefix)`Tavola EE - Cancer.jpg` |
| leo | (prefix)`Tavola FF - Leo.jpg` |
| virgo | (prefix)`Tavola GG - Virgo.jpg` |
| libra | `Libra Hevelius.jpg` (or the matching Tavola in the TSV) |
| scorpio | (prefix)`Tavola II - Scorpius.jpg` |
| sagittarius | `Sagittarius Hevelius2.jpg` (or the Tavola in the TSV) |
| capricorn | (prefix)`Tavola LL - Capricornus.jpg` |
| aquarius | (prefix)`Tavola MM - Aquarius.jpg` |
| pisces | (prefix)`Tavola NN - Pisces.jpg` |
| aries | find "Aries" in `hevelius_commons.tsv` (the Tavola just before CC) |
| orion | (prefix)`Tavola QQ - Orion.jpg` |
| cassiopeia | (prefix)`Tavola N - Cassiopeia.jpg` |
| argo | (prefix)`Tavola EEE - Argo Navis.jpg` |
| lyra | `Johannes Hevelius - Lyra.jpg` |
| pegasus | `Johannes Hevelius - Pegasus.jpg` |
| draco | `Draco Hevelius.jpg` |
| cygnus | find it in the TSV, or use the Tartu fallback below |
| hounds (Canes Venatici), dove (Columba), hercules, unicorn (Monoceros), phoenix, dolphin (Delphinus) | find each in the TSV |

**Fallback if a plate is missing on Commons:** the complete public-domain volume of plates from the University of Tartu Library (879 MB PDF):

```
https://dspace.ut.ee/bitstreams/1dcef0da-054f-4989-9688-5d479dc86679/download
```

Extract the page images losslessly with `pdfimages -j -p Firmamentum_vol3.pdf plates/`.

**Do not use:**
- the coloured Uranographia category on Commons;
- WallHapp, Alamy or Getty copies;
- any `archive.org/details/dr_*` item (David Rumsey collection, non-commercial licence only);
- BnF Gallica.

### 3.2 Moon (NASA Scientific Visualization Studio, public domain)

The current `app/src/main/res/drawable/real_moon_hd.webp` has an **unknown source**. Replace it.

```bash
# Hi-res full moon (5760×3240; the moon is about 2000 px across in the middle)
curl -L --fail -o design_assets/source/moon_full_5760.tif https://svs.gsfc.nasa.gov/vis/a000000/a005500/a005587/frames/5760x3240_16x9_30p/plain/moon.0059.tif
# Phase metadata (optional, for later)
curl -L --fail -o design_assets/source/mooninfo_2026.json https://svs.gsfc.nasa.gov/vis/a000000/a005500/a005587/mooninfo_2026.json
```

Credit line: "NASA's Scientific Visualization Studio".

### 3.3 Paper texture (CC0)

```bash
curl -L --fail -o design_assets/source/Paper001_4K-JPG.zip https://download.cc0-textures.com/cc0t/Paper001_4K-JPG.zip
unzip -o design_assets/source/Paper001_4K-JPG.zip -d design_assets/source/paper001
```

The source is ambientCG Paper 001 (CC0). If that link fails, use `https://ambientcg.com/get?file=Paper001_4K-JPG.zip`.

### 3.4 Night-sky video (ESO, CC BY 4.0: the credit must be visible in the app)

```bash
curl -L --fail -o design_assets/source/eso_paranal_sky_4k.mkv https://cdn.eso.org/videos/ultra_hd_h265/uhd_bt_paranal_04.mkv          # 13 MB
curl -L --fail -o design_assets/source/eso_star_trails.m4v https://cdn.eso.org/videos/hd_and_apple/paranal_timelapse_rw4.m4v         # 21 MB
```

Credits, exactly as ESO requires:
- "Night sky over Paranal: ESO/B. Tafreshi (CC BY 4.0)"
- "Star trails at Paranal: R. Wesson/ESO (CC BY 4.0)"

Do not use the ESO logo. Do not use footage that shows people.

### 3.5 Flame reference (public domain, optional)

Kircher, *Mundus subterraneus* (1665), Science History Institute (PDM):
https://digital.sciencehistory.org/works/48i3cct

Download the "Corpus Solare" Sun plate. Use it only as a visual reference: compare it with the new `CosmicStreakFlame` and, if it helps, refine the flame's path shapes to feel more engraved. Do not ship the image.

---

## 4. Process the assets and put them in the app

### 4.1 Engravings: same file names as now, at double the resolution

For every key in §3.1, produce two alpha masks. The code tints them at runtime.

- `engraving_<key>.webp`: the figure mask, used on the dark theme (light areas of the figure are opaque).
- `engraving_<key>_ink.webp`: the ink-line mask, used on the light theme (the engraved lines are opaque).

Both are **1440 px wide**, WebP with alpha, each file ideally ≤ 250 KB (≤ 350 KB at most). Look at the current 720 px files in `app/src/main/res/drawable-nodpi/` first and **match their look**: same framing (figure centred, the whole constellation, plate border text cropped out) and same polarity.

Recipe (tune the levels per plate):

```bash
# crop the figure, grayscale, flatten the paper, levels
magick in.jpg -crop WxH+X+Y +repage -colorspace Gray -depth 16 g.tif
magick g.tif \( +clone -blur 0x40 \) -compose Divide_Src -composite flat.tif
magick flat.tif -level 55%,88% -gamma 0.9 lv.tif
# INK mask (light theme): ink = opaque
magick lv.tif -negate -blur 0x0.4 -morphology Open Disk:1 -resize 1440x ink_mask.png
magick -size $(magick identify -format %wx%h ink_mask.png) xc:black ink_mask.png -alpha off -compose CopyOpacity -composite png:- | cwebp -q 85 -alpha_q 90 -m 4 -o engraving_<key>_ink.webp -- -
# FIGURE mask (dark theme): follow the method used for the existing night masks.
# Invert, close small holes (a scaled -morphology Close), blur-threshold (~110/255),
# fill small holes, then make it the alpha channel.
```

Keep the existing masks' conventions. `ReportArt.kt` and `ui/components/sky/EngravedSky.kt` load these files by name, and they must keep working unchanged.

**Size check:** report the release APK size before and after. If it grows by more than about 8 MB, reduce to 1200 px or quality 80.

**Star positions:** `res/raw/sky_charts.json` projects real star positions onto each plate using 3 anchor stars. If a new plate is cropped differently from the old one, the stars will no longer sit on the figure.
- Either crop each new plate to exactly the old framing: compare them overlaid at 50 % opacity.
- Or regenerate the anchors using the tools in `design_assets/tools/`, if present.

Verify on the device that the star dots still sit on the engraving: Home, Explore, Ask, Journal and Profile all use `EngravedSky`.

### 4.2 Moon

Crop the full moon from `moon_full_5760.tif`: a square about 2000 px on a side, centred on the moon. Mask it into a transparent circle with a 1 px feather, then resize to 1024 px:

```bash
magick moon_full_5760.tif -gravity center -crop 2100x2100+0+0 +repage -resize 1024x1024 \
  \( -size 1024x1024 xc:none -fill white -draw "circle 512,512 512,4" -blur 0x0.8 \) \
  -alpha off -compose CopyOpacity -composite png:- | cwebp -q 85 -alpha_q 90 -o real_moon_hd.webp -- -
```

Replace `app/src/main/res/drawable/real_moon_hd.webp`, keeping the same name. Check the Home moon (dark theme uses the photo) and every other screen that uses it (`grep -rn real_moon_hd app/src/main`).

### 4.3 Paper grain

This file is our own work and needs no credit.

```bash
magick -size 256x256 xc:gray50 -seed 7 +noise Gaussian -attenuate 0.6 -colorspace Gray -blur 0x0.35 -level 35%,65% grain.png
cwebp -lossless grain.png -o paper_grain.webp
```

Replace `app/src/main/res/drawable-nodpi/paper_grain.webp`, keeping the same name.

Optional: build a 1024 px ivory paper tile from `paper001/*Color*.jpg` with this recipe:

```bash
magick <Color.jpg> -colorspace Gray -resize 2048x2048^ -gravity center -extent 2048x2048 -level 30%,100% +level-colors '#E9DFC8','#F6F1E4' -resize 1024x1024 paper.png
```

Only use it if it clearly improves the light theme; you would add it as `paper_ivory.webp` and wire it where `HomeBackdrop` draws the grain. Otherwise skip it.

### 4.4 Night-sky video: only in the Wellness pages, dark theme

Make a 10-second seamless loop, 720×1280, with no audio, about 1.5 MB:

```bash
ffmpeg -ss 2 -t 10 -i eso_paranal_sky_4k.mkv -vf "crop=ih*9/16:ih:(iw-ih*9/16)/2:0,scale=720:1280,eq=brightness=-0.15:saturation=0.6,format=yuv420p" -an -c:v libx264 -profile:v high -crf 28 -preset slow -movflags +faststart sky.mp4
ffmpeg -i sky.mp4 -filter_complex "[0]split[a][b];[b]trim=0:1,setpts=PTS-STARTPTS[s];[a][s]xfade=transition=fade:duration=1:offset=9" -an -c:v libx264 -crf 28 app/src/main/res/raw/wellness_sky_loop.mp4
```

Use it as a very dim background: 15–20 % opacity under the dark canvas colour. Put it **only** on the Orba screen (`ui/void_/VoidScreen.kt`) and the Sound page (`ui/explore/SoundSanctuaryScreen.kt`), and **only in the dark theme**.

- Use the existing video player approach if the app has one (`grep -rn "ExoPlayer\|VideoView\|media3" app/src/main`); otherwise use a muted, looping `VideoView` in an `AndroidView`.
- Pause and release it when the screen is not visible, when battery saver is on, or when reduce motion is on (show nothing instead).
- Show a tiny caption at the bottom of those pages in the muted text colour: "Sky: ESO/B. Tafreshi (CC BY 4.0)".

If this adds jank on a low-end device, drop the video and keep the engraved sky. The engraved sky is enough.

### 4.5 Credits

1. Update `design_assets/CREDITS.md` with every file you added or replaced: source URL, author, licence, whether attribution is required.
2. Add a Settings → About → **Image credits** screen, or a section in the existing about or legal area of Profile, with this text:

```
Star-atlas engravings: Johannes Hevelius, Firmamentum Sobiescianum sive Uranographia (Gdańsk, 1690), public domain, via Wikimedia Commons / University of Tartu Library.
Hevelius images courtesy of U.S. Naval Observatory and the Space Telescope Science Institute.   ← keep this line only if any plate still comes from the old set
Moon imagery: NASA's Scientific Visualization Studio (public domain).
Night-sky video: ESO/B. Tafreshi, licensed under CC BY 4.0 (creativecommons.org/licenses/by/4.0).
Paper texture: ambientCG (CC0).
Star positions: d3-celestial (BSD-3-Clause), Yale Bright Star / Hipparcos catalogues.
```

### 4.6 Licence audit of every bundled asset

Run the listing command below. Every image, video, audio and font file must appear in `CREDITS.md` with a known licence. That includes:
- `paywall_*.jpg`, `orbitara_pro_webb.webp` and `celestial_toggle_*.png`;
- any audio in `res/raw`;
- the three fonts: Cormorant Garamond, DM Sans and Cinzel are all under the SIL Open Font License (OFL). Add the OFL notice to `THIRD_PARTY_NOTICES.md` if it is missing.

```bash
ls app/src/main/res/drawable* app/src/main/res/raw app/src/main/res/font app/src/main/assets 2>/dev/null
```

If an asset's source is unknown, **replace it with one from §3 or remove it** (and its usages), and tell Adarsh what you did.

---

## 5. Sample PDFs: check them like a paying customer

Generate both reports on the debug build. Use the admin panel (5 quick taps on the profile photo) or a small instrumented test. Save them to `review_screens/pdf_final/`.

- **Your 2027:**
  - a profile born 12 Sep 1995, 06:30, Prague: once on Ivory paper, once on Midnight;
  - the same profile with no birth time: Ivory.
- **Compatibility:** user born 4 Nov 1996, partner born 15 Jul 1994: Ivory and Midnight.
- **Page images:** also export PNG images of pages 1–5 of each.

Check every page. Fix the layout (in `utils/report/`) until all of these hold:

- The cover engraving is sharp, with no blocky edges, and sits well behind the title. The two compatibility plates face each other.
- No text is cut off, overlaps another element, or leaves an orphan heading at the bottom of a page. There are no empty pages. Folio numbers are right.
- Month pages each have their constellation plate faint in the corner and are readable in both stocks.
- **Dates are correct** for 2027 (Western):
  - Mercury retrograde: about Feb 10–Mar 3, Jun 11–Jul 5 and Oct 7–28;
  - Mars retrograde: about Jan 10–Apr 1;
  - annular solar eclipse: Feb 6 (Aquarius);
  - total solar eclipse: Aug 2 (Leo);
  - Jupiter enters Virgo: about Jul 26;
  - Saturn: in Aries all year.
- File size is under 15 MB. If the paper grain bloats the PDF, lower its alpha or skip the grain in PDF output only.
- Without the backend writing (before the deploy), the template text is complete and warm, and has no "null", "TODO" or blank sections.

---

## 6. Install and QA on the phone

```bash
./gradlew :app:installDebug
```

Test in both light and dark themes. Save screenshots to `review_screens/qa_final/` and name each file `<screen>_<light|dark>.png`.

1. **Onboarding:**
   - Every step works.
   - The "Why Orbitara" step has no named testimonials and no ratings.
   - The self-rating (life score) is saved.
2. **Home:**
   - No boxes: one open editorial flow over the engraved sky.
   - The streak flame and count sit at the top; tapping opens the streak roadmap.
   - The screen corners are not black in either theme.
   - The moon is a drawn disc in light mode and the new NASA photo in dark mode.
   - The horoscope shows "Lean into / Let go of".
   - Daily question categories reshuffle and ask correctly.
   - The day/night switch works.
3. **Explore:**
   - The Tonight card moves with the clock.
   - The big three is labelled Western.
   - The four groups are there, including Orbitara Wellness.
   - Events start from today.
   - Planet and sign sheets open.
   - **For every tool page and overlay, tap empty space: nothing behind it may react.** This covers Palm, Compatibility, Numerology, Sound, the sheets, both report paywalls, the question pack screen and the main paywall.
4. **Sub-pages:**
   - Tarot: daily card, three-card spread, share.
   - Palm: the camera shutter is visible; the result has no scores.
   - Compatibility: "N out of 100", saved readings.
   - Vedic chart: labelled Vedic; shows a missing-details message when data is missing.
   - Orba: the 60-second reset takes a real 60 s even with animations off; the video shows in dark mode only.
   - Sound: nothing plays until Play is tapped; audio stops when you leave; no health claims.
   - Journal: create, edit (the date is kept), delete, pull to refresh.
   - Numerology.
5. **Your 2027 paywall:**
   - Pages 1–3 are readable and the rest are covered, also on Android 11 and below.
   - The price shows only after the store loads it.
   - Checkout opens and **never unlocks without a purchase**.
   - After purchase:
     - "Writing your year…" appears;
     - the pages change to the written version once the backend is deployed;
     - Download and Share work;
     - the Light/Dark paper toggle works.
6. **Compatibility report paywall:** same checks as 5, plus:
   - With an included report, "Open report (included)" spends exactly one allowance.
   - Reopening the same couple never spends again.
   - Buying one opens that couple's report.
7. **Ask:** send "Will I get a new job this year?" and check that the answer:
   - starts with a direct verdict;
   - gives 2–4 short reasons that each name a placement or transit;
   - ends with one practical step;
   - has no preamble;
   - runs no longer than it needs to.

   Then send a follow-up that refers back to it ("what about next month?") and check that it uses context. Follow-up chips should appear.
8. **Profile:**
   - The hero, big three, streak, birth details with edit, library, membership and restore purchases all work.
   - Settings rows are separated by hairlines.
   - The Journal link switches tab.
   - Image credits are present.
   - 5 taps on the avatar opens admin on the debug build only.
9. **Low-end check:** run on an API 26–28 emulator or an old phone. Scrolling must stay smooth and memory must stay stable while paging through report previews.

Fix everything you find. Anything you cannot fix, list in the final report with a screenshot.

---

## 7. Backend deploy (ask Adarsh first and wait for a clear yes)

```bash
cd backend/functions && npm test && firebase deploy --only functions
```

What this deploys:

- `POST /report-writing` (GPT-4o writing for both reports, cached, access checked on the server);
- the removal of `/year-forecast-2027` and `/compatibility-dossier`;
- the API timeout raised to 180 s;
- RevenueCat reconciliation setting `forecast2027Unlocked`;
- the new Ask rules, with the context limit raised to 20,000 characters;
- the `/palmistry` prompt.

After a successful deploy:

1. Change `MAX_SYSTEM_OVERRIDE_CHARS` to `20_000` in `app/src/main/java/com/orbitara/astrology/data/BackendApiClient.kt`. Before the deploy an older server would refuse the longer context, which is why this waits. Rebuild.
2. On the phone, buy "Your 2027" and one compatibility report with a Play **licence tester** account on the internal track. Confirm that:
   - the written PDF arrives within about 1–2 minutes;
   - re-opening costs nothing;
   - the compatibility allowance drops by exactly one.

---

## 8. Things only Adarsh can do (list them in your report; do not do them)

- Play Console:
  - create the one-time product `orbitara_forecast_2027` (non-consumable);
  - confirm `orbitara_compatibility_report` is consumable;
  - add both to a RevenueCat offering.
- After the first AAB upload: add the Play App Signing SHA-1 and SHA-256 to Firebase, then download the new `google-services.json` (RELEASE_CHECKLIST.md item 1a).
- App Check: register the Play Integrity provider, then set `APPCHECK_REQUIRED=true` (checklist item 3).
- Back up `app/keystore.jks` and its passwords in two safe places.
- Store listing:
  - screenshots from `review_screens/qa_final/`;
  - the Data safety form;
  - the content rating;
  - the privacy policy URL.
- Run a closed test with at least 12 testers for 14 days, if the Play account requires it.

---

## 9. Final code checks

```bash
./gradlew :app:lintRelease :app:testReleaseUnitTest
grep -rn "TODO\|lorem\|FIXME" app/src/main --include=*.kt | head      # review anything user-visible
grep -rn "Log\.d(" app/src/main --include=*.kt | wc -l                  # debug logs must be guarded by BuildConfig.DEBUG
```

---

## 10. Build the ready release APK and AAB

Use the release signing that is already configured. It reads the keystore passwords from `local.properties`; never print them. Pass the version on the command line; do not commit a bump.

```bash
./gradlew clean :app:assembleRelease :app:bundleRelease -PversionCode=43 -PversionName=1.6.0
```

- R8 must pass. Add keep rules only where a real crash proves they are needed, and test the release build on the phone:

  ```bash
  adb install -r app/build/outputs/apk/release/<the universal or arm64 apk>
  ```

- The build uses ABI splits. If there is no universal APK, also build one: enable `universalApk true` in the splits block temporarily for this build, or run `bundletool build-apks --mode=universal` on the AAB. Adarsh needs a single APK he can install anywhere.
- Copy the final files, then report their sizes and SHA-256:
  - the release APK to `~/Downloads/Orbitara-1.6.0-release.apk`;
  - the AAB to `~/Downloads/Orbitara-1.6.0-release.aab`.

---

## 11. Report back to Adarsh

1. Build, lint and test results: app unit tests, backend `npm test`.
2. Every fix you made: file plus one line each.
3. The assets you downloaded and replaced, with licences, plus the APK size before and after.
4. The PDF review, with paths to the sample PDFs and page PNGs, and anything you fixed in them.
5. The QA results per screen, with screenshot paths, and anything still wrong.
6. The deploy result, if Adarsh approved it, and the result of the test purchases.
7. The final APK and AAB paths, sizes and SHA-256.
8. The §8 list of tasks only Adarsh can do.
