# Observatory implementation verification · 23 October 2026

## Verified

- Preserved Home / Ask / Journal / Explore / Profile navigation, prices, entitlements and existing Hevelius constellation artwork.
- Calculation credit is concentrated in onboarding, the chart and a quiet Home link. Repeated Explore, Ask and paywall banners were removed after phone renders.
- Ask opens to questions and its composer without an automatic popup. Constellation motion remains; the second decorative sky layer and pulsing status dot were removed.
- 64 original featured questions, eight per existing topic, with stable IDs and complete English, Hinglish, Hindi, Spanish, French, German and Portuguese editions. Library, discovery and typing suggestions use those editions. Existing English question library remains available.
- Noto Devanagari font assets are bundled and licensed. Hindi answer and question renders are checked; an Arabic answer was rendered at enlarged text size in RTL.
- Saved birth charts restore before Firestore/network. Calculation origin persists. Historical birth-place offsets are persisted separately for each birth instant. London/New York DST, offset formatting and conflicting same-city regions have regression checks.
- Explore positions now arrive locally first and refresh on the minute. Ask's Moon line also refreshes on the minute.
- The final combined Android test/build/lint run succeeded: 421 tests with zero skips, failures or errors. 38 shared JVM tests passed, including parity for all seven bundled question editions, calculation, natal and compatibility parity.
- 346 backend tests passed. Product-copy and store-listing checks passed separately. Android lint now reports zero errors (existing warnings remain). The two widget-preview tint findings were valid RemoteViews framework-tint usage and are documented at the layout sites.

## Independent calculation check

The JPL Horizons observer quantity 31 reference values are archived under `horizons-2026-10-23/`, including the exact request URLs. The test CSV contains 35 geocentric apparent tropical longitudes: seven bodies at five UTC epochs (1970, 1996, 2024, 2026, 2049).

The comparison exposed incorrect signs in the old lunar series and missing J2000-to-date precession in the Keplerian planetary output. Both engines now use the corrected lunar series and precession before the separate Lahiri conversion. Local engine metadata advanced to `kepler-meeus-2`; stored older local calculations are recomputed.

Maximum fixture errors in degrees after correction:

| Sun | Moon | Mercury | Venus | Mars | Jupiter | Saturn |
| --- | --- | --- | --- | --- | --- | --- |
| 0.0083 | 0.0164 | 0.0103 | 0.0152 | 0.0092 | 0.0827 | 0.1425 |

These are fixture results, not an accuracy guarantee for all epochs or a statement that astrological interpretations are scientific predictions. Horizons includes apparent-place corrections that the approximate local engine does not fully implement.

## Live backend and billing check

- App's configured production API: `us-central1-astrocat-22bb8.cloudfunctions.net/api`.
- Firebase reports the deployed `api` function ACTIVE, Node.js 22, generation 2.
- `/health`, `/app-config`, `/question-packs` returned HTTP 200; health body was `{"status":"ok"}`.
- Deployed secret bindings include OpenRouter, RevenueCat server key and RevenueCat webhook secret.
- App build uses a production Google Play RevenueCat public key. RevenueCat offerings returned HTTP 200, current offering `default`, with `orbitara_pro_weekly`, `orbitara_pro_monthly`, `orbitara_pro_annual`.
- Design-test paywall images run without a store session and therefore show the unavailable-price state. They do not prove a production outage. Localized Google Play product pricing will be verified manually by the user on a Play-enabled device/account; no purchase was made. The internal APK installed successfully, but no emulator pricing or interaction verification is claimed.
- Unauthenticated `/ask` returned HTTP 401, confirming authentication remains enforced.
- Cloud log retrieval was unavailable through the CLI; no claim is made about recent error rates.

## Delivery and manual verification

- At the user’s request, emulator work is stopped; device behavior and localized Google Play prices will be verified manually by the user.
- Successful populated Profile/chart and Journal screens have now been captured. The saved-chart UI test confirms the report action appears from local storage before a chart-service request. Existing report preview and entitlement paths remain covered by ReportIntegrityTest, StoryReadingUiTest and ProPaywallTest.
- Final combined verification completed successfully with `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug --offline --max-workers=2`. APK signature verification passed (v2, one signer). No Play release was published.
- Internal debug APK: `app/build/outputs/apk/debug/app-debug.apk`, 146,804,824 bytes. SHA-256: `536c9df8ddb71fd6ea2c2988c5f63a9965e4eb10692ac09606913d0411a2acdf`.
- The manual checklist is in `observatory-manual-check.md`. Device-specific behavior and actual Google Play prices remain user checks, as requested.
