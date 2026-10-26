# Calculation reveal — 26 October 2026

## Delivered behavior

The existing astrolabe now follows a 30-second sequence through birthplace, birth
moment, Sun, Moon, Rising and the final invitation. Each personal chapter separates
the equation, numerical substitution, result and a sign-specific reflective question.
The globe, clock, angle traces, planetary textures and final engraving reuse the
existing Orbitara art direction. No additional asset download was necessary.

The sequence does not navigate automatically. “See what’s inside” remains until
tapped, then opens the existing expandable Big Three. No pause, replay, seek or
skip-animation controls appear. A second tap cannot complete the handoff twice.

Calculation and presentation remain independent. A slow result holds the sequence
before planetary readings; failed calculations offer recovery; unknown birth time
does not expose a noon Ascendant as the reader’s Rising. Reduced motion provides a
still invitation without the 30-second wait. The mathematical display uses actual
chart values; questions are reflective copy, not computed personality facts.

Full timeline and primary research sources: [design specification](../design/calculation-film.md).

## Verification

- Android unit/UI suite: **468 discovered, 467 passed, 0 failures, 0 errors, 1 skipped**.
  The skipped test is the opt-in motion recording test, subsequently run successfully.
- A separate recording run passed both selected tests, producing six keyframes in
  each theme and 241 frames from the real Compose animation clock.
- Native rendered scenes were visually inspected for typography, spacing, equation
  legibility and final CTA hierarchy. A swapped Sun axis annotation was corrected to
  match the dial’s zero-at-the-top convention before the final render.
- Tested manual completion after 31 seconds, continued waiting for another 60 seconds,
  double taps, slow results, unavailable results, unknown time, numerical substitution
  order, 2× font scaling, and a 320×568 dp screen at 1.5× font scale.
- `:app:testDebugUnitTest :app:assembleDebug --offline --max-workers=2` passed.
- User-facing copy check and `git diff --check` passed.
- APK signature verification passed using APK Signature Scheme v2.

No emulator was started. This revision was not installed on a physical device;
manual installation was the user’s selected delivery method. Native JVM rendering
does not establish physical-device frame rate or replace a full onboarding walkthrough.
No backend change or deployment is part of this UI revision.

## Local delivery

- APK: `/Users/adarshupadhyay/Downloads/Astrology 2/build/calculation-reveal/orbitara-calculation-reveal.apk`
- Size: **150,037,126 bytes**
- SHA-256: `def27026a5d4d18448f76ee9869991b4e48123a25677fc3898812f17fd734651`
- Optional motion review: `build/calculation-reveal/calculation-motion.mp4`, rendered
  at 7.8125 frames/second from 128 ms clock samples. This is a review artifact, not
  the app’s runtime rendering rate.
- Full-suite logs and the test summary are saved beside the APK. Detailed JUnit XML
  evidence remains in this worktree’s `build/calculation-reveal/test-results/`.

This revision starts from `cc7423a`, retaining the coastline astrolabe, removed footer
and segmented track, and the existing navigation refinements. Other uncommitted work
in the original checkout was not included or changed.
