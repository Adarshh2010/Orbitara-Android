# Observatory implementation

Accepted direction: preserve the existing Hevelius constellation plates, actual star patterns,
trace/drift/parallax motion, parchment/ink themes and Home/Ask/Journal/Explore/Profile tabs.
Use NASA/JPL attribution for the actual published orbital elements, mathematical calculations,
and real-time sky; avoid unsupported precision or endorsement claims. Match myorbitara.app.

## Required work and evidence

- [x] Calculation provenance, persistent historical birth location/timezone, immediate saved-chart restoration, local-first live sky.
- [x] Animated calculation story using the existing constellation identity; reduced-motion and low-power alternatives.
- [x] Onboarding, Home, Ask discovery and answers refined and rendered in both themes.
- [x] Charts and a calculation-method sheet with actual source/time/frame information.
- [x] Reports and paywall previews, Explore grouping, Journal/Profile and supporting tools share the editorial system; existing report and entitlement paths preserved.
- [x] Featured original real-life questions with stable IDs and localized labels; shared Kotlin parity preserved.
- [x] Bundled Hindi font assets with source/license; existing assets credited and reused.
- [x] Phone-size, enlarged text and RTL render checks; touch/semantic and reduced-motion source checks. Device-specific checks remain on the user's manual checklist; this is not a formal accessibility certification.
- [x] Android/backend/shared tests, purchase/navigation regressions and signed internal APK verification. Actual Google Play price retrieval remains a manual Play-account/device check, as requested.

Existing uncommitted journal, language, startup and release work predates this implementation
and must be preserved. Backend Ask tone work already deployed is also preserved.

## Implementation notes

Started 23 October 2026. No new top-level navigation, pricing changes or website deployment.
Progress below is updated from actual source, test and render evidence, not intent.

Verification evidence: `docs/qa/observatory-2026-10-23.md`. Final verification passed: 421 Android tests, 38 shared JVM tests, 346 backend tests, zero lint errors, and a signed internal debug APK. Populated saved-chart Profile and Journal screens were captured. The independent Horizons comparison also corrected the lunar series and J2000-to-date planetary precession. The user requested no further emulator work and will verify the app and Google Play prices manually using `docs/qa/observatory-manual-check.md`.
