# The mathematics of your sky — 25 October 2026

**Superseded:** the calculation folio below was replaced, at the user’s request, by the full animated workflow in [onboarding-calculation-film-2026-10-25.md](onboarding-calculation-film-2026-10-25.md). Other reading and paywall changes remain in place.

The onboarding calculation wheel has been replaced by an astronomical folio using Orbitara’s existing Orion engraving, constellation line work, serif typography and parchment/obsidian palettes. No new illustration pack or competitor asset was added.

The screen tells the calculation story in three parts: birth-place time conversion, a continuous Julian date and the angular positions that locate the Sun, Moon and Ascendant in the zodiac. The constellation trace is an illustration, not a depiction of the birth sky or a progress percentage. The completed calculation remains available to read until **Meet my Big Three** is tapped; it does not disappear on a timer.

## Calculation integrity

- Onboarding now calls the shared `getNatalChart` pipeline. It uses the same saved-chart fingerprint, birth-time parser, historical birth-place offset, ephemeris request and mathematical fallback as the main app.
- Removed this screen’s duplicated calculation, fabricated default birth date, device-time-zone/zero-coordinate substitution and deliberately timed Sun/Moon/Rising stages.
- Fresh casts retain their resolved Julian date (UTC), offset, coordinates and noon-reference flag with the existing calculation provenance. Existing saved charts remain compatible; missing historical metadata is omitted from the presentation.
- Shown positions are the actual Western tropical view of the chart. The division into 30-degree signs is display arithmetic over those longitudes. Original sidereal data remains unchanged.
- Unknown birth time is labelled as a noon reference. The Moon’s limitation is stated and the Ascendant is withheld. Failure has retry and continue-for-now paths; it never produces invented placements.
- NASA JPL is named only for the local approximation that uses its published orbital elements. An ephemeris-service result is labelled as such. This is source attribution, not NASA endorsement, full Horizons accuracy or proof of astrological interpretations.

Reference checked: [JPL’s approximate planetary positions and Keplerian elements](https://ssd.jpl.nasa.gov/planets/approx_pos.html). The implementation continues to use Orbitara’s existing approximation; this change does not replace the astronomy engine.

## Readings and navigation

The Big Three now use larger artwork and 40sp titles, with 18sp/29sp body text and expandable details for each available placement. The Sun/Moon extensions use existing sign-specific interpretation content. Each page scrolls independently and keeps its next action reachable. The final action is labelled Continue because the following onboarding step is account setup.

Twenty-two original practical essays extend every planet and house article. They preserve the original article, add a separate reflection and paragraph spacing, and end with **See how this affects you**. Planet/house placement sheets use the same action wording. Nested long-read actions pass through their host’s existing Ask route so the host can close its sheet.

The fixed Profile reading area now has a 48dp close target. Its dismissal survives tab changes and restarts, clears on sign-out and can be reversed with Show shortcut in Your birth chart. The free reading remains accessible there while the fixed shortcut is hidden. Purchase entitlements and natal-report sharing gates are unchanged.

Navigation retains the five tabs. Press motion is subtler, reduced-motion preferences suppress those animations, adjacent tab changes use a short transition and distant destinations switch directly. A revision guard prevents a cancelled tab animation from clearing the next transition’s state.

## Fuller generated writing

Standard interpretive answers now have room for roughly 140–280 words, with multi-part questions up to about 350. Deep Reading targets 320–480 words. Everyday factual answers and small talk remain sized to the question. Daily readings target 120–160 words in short paragraphs. The client brief, server brief and older-client prompt upgrades agree on these ranges.

Output ceilings were adjusted to allow the extra length and evidence metadata in scripts such as Devanagari and Arabic. Paid reports retain their own larger output class. Length is not a reason to invent placements, dates, private experiences or promises. Existing saved and published readings are not silently rewritten.

## Verification

- Full Android suite: **454 tests passed**, zero failures, errors or skips
- Backend suite: **361 tests passed**
- APK assembly and lint: successful; lint has zero errors, 495 warnings and 36 hints
- User-facing copy check and `git diff --check`: passed
- Signature: APK Signature Scheme v2 verified
- Checks include J2000’s UTC Julian-date reference, normalized sign arithmetic, provenance, metadata compatibility, 22 distinct essays, Profile dismissal/restoration, large-text calculation and Big Three flows, unknown birth time, retry and long-read Ask routing
- No emulator was started

API and warmDailyHoroscopes were deployed successfully to `astrocat-22bb8`. The deployed health endpoint returned HTTP 200 with status ok. This does not constitute a real purchase, renewal or authenticated Ask test.

APK: `app/build/outputs/apk/debug/app-debug.apk` — version 2.3.8 (94), 147,266,869 bytes.

SHA-256: `e432658531af45400488fc3fa07570ee30ec7a3cfea99b267a5fe6a1a1c9c381`.

Physical-device installation: Android CLI completed installation and MainActivity activation on the physical realme RMX3870 (`5DTKC6LBPFWC85K7`). ADB confirmed the app process, the resumed MainActivity, version 2.3.8 (94) and an installed base-APK SHA-256 matching the final local APK. No app data was cleared and no app was uninstalled. This confirms installation/foreground launch; it is not a full physical-device walkthrough of onboarding, checkout or every reading.

## Live provider sample

Five final synthetic samples completed with HTTP 200 and a normal stop: standard English (153 visible words), Hinglish (211), Arabic (166), deep English (340) and arithmetic (5). The arithmetic remained 408 for 17 × 24. The reading samples cited the supplied Mercury-in-Virgo/house-3 placement and introduced no additional chart placement or dated prediction. Initial Arabic and Hinglish samples prompted stronger global guidance on preserving depth and avoiding guessed gender or slash alternatives. The final Arabic sample uses the generic masculine imperative; natural neutral address in every language is not established by these samples and needs native-speaker/user review.

These are provider-level samples, not end-to-end app, billing or real-user evaluations. Results are in `ask-longer-readings-2026-10-25.json`. No credentials, user accounts or real birth details are included.

## Android paywall follow-up

At the user’s explicit request, the Android Pro paywall no longer exposes Restore purchases. Its unused presentation callback/state was removed from this Android screen; the billing manager’s existing entitlement reconciliation remains intact. iOS was not changed.

The separate-report disclosure now appears once near the introduction. The duplicate closing report sentence and repeated closing headline were removed. The footer puts the full renewal disclosure on its own wrapping line and Terms and privacy on a separate 48dp target, instead of squeezing legal text and a Terms fragment into one row. Live prices, trial disclosures, retry and purchase gating remain intact.

After this paywall-only change, 24 focused Android tests pass, including the large-text paywall, pricing, calculation/Big Three and Profile dismissal flows. APK assembly succeeds. That paywall build and lint completed successfully (14m 31s); zero lint errors. The preceding full Android suite passed 454 tests.
