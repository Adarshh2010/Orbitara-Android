# Orbitara final campaign refinement — 9 October 2026

## Update — 10 October 2026

The requested emphasis pass updates frames 3, 5, 7 and 8. Frame 3 now has a large gold “START WITH / 5 FREE QUESTIONS” badge with a static glow and pulse rays. Frame 5 adds “How well do you and your partner match?” Frame 7 highlights NASA JPL as the orbital-elements source and, at the user's explicit request, Swiss Ephemeris as a **comparison reference**. This does not claim Swiss Ephemeris powers Orbitara or that a new comparison test was performed. Frame 8 replaces “One sky. Many ways in.” with a direct feature list and tiles for Horoscope, Palmistry, Compatibility, Meditation, Wellness and Journal.

The PNG exports remain static. All eight exports pass the existing format and source-integrity checks. The authentic screenshot interiors, approved logo and feature graphic are unchanged. The current composition manifest and alt text describe this update; the original direction below records the preceding version.

This pass follows the user's latest direction: a brand-only first frame, real-life hooks, five starting questions, five-minute wellness, and existing genuine Android captures without reconnecting a device. The approved logo and Feature Graphic are unchanged. No app or backend files were edited.

## Final story

1. **Your astrology / super app.** Brand introduction, no interface. Approved logo, existing Cinzel and Cormorant typography, and the app's own projected Pisces constellation catalogue and Hevelius engraving. The engraving uses the application's sepia tint treatment; the logo is only proportionally resized. Spacious cream composition, muted gold emphasis. No stock or generated artwork.
2. **Know your day / before it starts.** The user-supplied real Android “Focus on Close Bonds” Today screen, cropped below status/navigation overlays and aligned as a single readable product moment.
3. **Ask the question / you keep inside.** The exact user-supplied reconnecting-with-an-ex conversation, including the genuine conditional answer. Added line: “Your first 5 questions are free.” Balance, locked Deep Reading control, status and navigation are outside the crop. The emotional hook avoids promising that astrology reveals objective hidden truths.
4. **Meet your / birth chart.** Real chart wheel, legend, and two placement rows. Retained because it communicates product depth clearly.
5. **See your / match.** Authentic Marsh and Olivia compatibility UI. Its contextual pink remains as captured, without recolouring.
6. **Draw a card. / Find a new angle.** The real Ten of Cups card, with “A daily tarot card. A moment to reflect.” No replacement illustration or invented reading.
7. **See the sky / as it changes.** Real planetary module. Precise attribution directly beneath the heading: “Planetary positions from NASA JPL orbital elements.”
8. **There is more / to explore.** An editorial feature index built only from the app’s own Explore engraving plates and current feature names: Tarot, Palm reading, Compatibility, Breathing, Journal and Numerology. It proves breadth without fabricating a screen or inventing controls.

## Claim evidence

- Five starting questions: `app/src/main/java/com/orbitara/astrology/data/SubscriptionManager.kt:101` and `backend/functions/src/constants.js:25`; the backend question service uses that allowance for initial grants. This is a starting allowance, not a daily entitlement. No live signup was performed in this refinement.
- Five-minute sessions: `app/src/main/java/com/orbitara/astrology/ui/explore/SoundSanctuaryScreen.kt:193` defines selectable durations 5, 10, 15, 20, 30 and unlimited. Its ritual text also describes a five-minute breathing practice. Copy does not promise treatment or health outcomes.
- NASA JPL orbital elements: implementation and provenance are in `PlanetaryTransitEngine.kt` and `CalculationProvenance.kt`. [JPL's official approximate planetary-position source](https://ssd.jpl.nasa.gov/planets/approx_pos.html) was rechecked today. No NASA endorsement, live NASA feed, or astrological accuracy guarantee is claimed.
- Swiss Ephemeris is omitted because this implementation does not substantiate it.

## Research and export

The 28 current Play listings and seven visual comparison sheets researched earlier today remain the basis for this refinement. See [the full app-by-app research](../refinement_2026-10-09/research/ART_DIRECTION.md) and its adjacent `sources.json`. The earlier report's per-frame decisions describe the preceding version; the eight decisions above supersede them.

[Official Google Play preview-asset guidance](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en) was rechecked at export. Exports meet the phone file requirements: eight 1080 × 1920, 24-bit RGB PNGs without alpha; embedded sRGB and lossless encoding. The contact sheet is a separate review document, not a ninth listing asset. The user's explicit brand-only opening and factual free allowance depart from Google's recommendations to prioritise UI and avoid promotional-price wording; mandatory file requirements and recommendations are not conflated.

## Supplied capture provenance

The new daily source is `/Users/adarshupadhyay/Downloads/photo_6212735511986639274_w.jpg`, copied byte-for-byte to `captures/day_focus_supplied.jpg` before cropping. The source SHA-256 is recorded in `composition_manifest.json`; no text or UI pixels inside the crop were redrawn.

## Review

Two composition passes; collection reviewed at 180 px, 270 px and 360 px widths and individual output size. Refined the first-frame background to blend with the unchanged logo, corrected tracked punctuation placement, enlarged the breathing-circle excerpt, and moved the source attribution into the sky heading group. Headline line breaks are explicit. No slide numbers, notification overlays, paywalls, faux phone hardware, watermarks, repeated website footers, or UI recolouring.

`working/composition_manifest.json` records source paths, hashes, exact crop rectangles, scale and placement. `working/FINAL_QA.json` verifies export format and byte-level source integrity. Every displayed app-panel interior is compared against an independently resized source crop with a zero-pixel-difference requirement. All source assets are preserved.
