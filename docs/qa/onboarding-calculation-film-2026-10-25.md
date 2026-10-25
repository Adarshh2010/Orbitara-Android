# Onboarding calculation film — 25 October 2026

This supersedes the static calculation folio in `calculation-story-2026-10-25.md`. The user explicitly requested an illustrative 4–10 second animated workflow rather than a reading page. The other reading, Profile and Android paywall changes are retained.

## Design and research

The design plugin’s design-critique and design-system skills informed the revision: one visual focal point, a connected sequence, consistent Orbitara tokens and separate reduced-motion/failure states. No competitor design or asset was copied.

Primary references checked:

- [Material: understanding motion](https://m2.material.io/design/motion/understanding-motion/) — connected transformations, orientation and brand expression
- [Android: animation quick guide](https://developer.android.com/develop/ui/compose/animation/quick-guide) — sequential Animatable operations and drawing-phase animation reads
- [NASA Eyes](https://science.nasa.gov/eyes/) — data-driven orbital visualization as a reference for explaining real positions, not an endorsement or the data source for this screen
- [JPL: approximate planetary positions](https://ssd.jpl.nasa.gov/planets/approx_pos.html) — the existing local model’s published orbital elements and Keplerian equation

## The sequence

The normal presentation lasts approximately **7.8 seconds**, followed by the short handoff into the expandable Big Three. This is cinematic presentation time, not a claimed measurement of CPU/network progress.

| Scene | Visual workflow | Personal information |
| --- | --- | --- |
| The moment you arrived | A rotating spherical graticule aligns the birth-place pin; a fine scan arc settles | Actual birth date, supplied time and place, resolved latitude/longitude |
| Time becomes a number | Time divisions rotate and contract as the Julian date reveals character by character | The resolved UTC offset and actual UTC Julian date |
| Your sky is taking shape | Schematic orbital paths trace and Sun/Moon textures travel towards their supplied longitudes | Computed tropical Sun/Moon angles, the actual sidereal-to-tropical addition and wrap, and sign names; actual Ascendant only with known birth time |
| Three lights, your beginning | The orbital diagram opens into the three-light arrangement, then hands off automatically | The reader’s computed Sun, Moon and available Rising |

The page is full screen, with drawing, camera scaling, transitions and evolving equations. It has no long paragraphs or scrolling report in the normal text-size layout. Orbitara’s existing Orion engraving and Sun/Moon textures are reused with restrained gold, parchment and obsidian tokens. Larger text can scroll for access.

## Integrity and access

- The original shared calculation pipeline and cache fingerprint remain in use. The animation visualizes results; it does not generate chart facts.
- Character reveals display pieces of the actual final value, never random or invented intermediate numbers. Displayed sums use an approximation sign because their angles are rounded to two decimals.
- Older saved charts can gain resolved historical birth-input arithmetic for presentation without changing their planetary positions, original calculation source or timestamp.
- The local Keplerian equation is displayed only for the local model. NASA JPL attribution is limited to that source. Service charts retain ephemeris wording.
- Birth time unknown means a labelled noon reference and no asserted Rising. The Moon limitation is displayed in the final scene.
- If the real calculation takes longer than the presentation’s initial assembly, the orbital trace stays alive and waits. It never reveals a fake result to satisfy a timer.
- Ready results expose Skip animation. Reduced Motion presents a still result with a Continue action instead of forced camera movement. Failure has retry and continue-for-now.

## Safe device preview

A debug-only `CalculationPreviewActivity` can open the exact onboarding sequence using the saved profile, without clearing app data, resetting onboarding, signing out or entering checkout. Completing/skipping the Big Three closes the preview. It is absent from release source sets and adds no production navigation item.

## Verification

29 focused Android tests pass, with zero failures, errors or skips. They include timed automatic handoff, waiting for a slow result beyond ten seconds, all four key scenes in both palettes, large text, unknown birth time, failure/retry, expanded Big Three, real J2000 UTC arithmetic, old-chart enrichment, Profile dismissal and the cleaned Android paywall. Eight native keyframes were saved under `design_renders/calculation_film_*.png` without opening preview popups.

The earlier full Android suite passed 454 tests. The backend remains at its successfully deployed 361-test pass; this film revision changes Android only. User-facing copy and whitespace checks pass. No emulator was used.

## Saved delivery verification

The final Android candidate was rebuilt from saved local commit `89c2eb1a845887598e2bc63fced592ff7659698b`, retaining the original Orbitara design and notification branding. All film and reading changes listed above are present in that commit. The temporary isolated reconstruction was reconciled to this saved version before verification.

- `:app:testDebugUnitTest :app:assembleDebug --offline --max-workers=2`: **BUILD SUCCESSFUL**, 460 tests across 81 suites, zero failures, errors or skipped tests
- Backend: 361 tests passed, zero failures or skips; backend source is unchanged from that tested candidate
- User-facing copy check: passed; whitespace check: passed
- Live API `/health`: HTTP 200, `{"status":"ok"}`
- Debug APK: `build/calculation-delivery/orbitara-calculation-film.apk` in the original local checkout; 146,886,792 bytes
- SHA-256: `9f5665d151df82cefa57af2307c7e2a15658550f57ece6f08237fbaa4442ce7d`
- APK signature: verified with Android `apksigner`

The physical phone was absent from ADB at the delivery check. Installation and the physical-device motion review remain pending reconnection; the package and passing headless UI tests do not establish that physical review. No emulator was started or used for this verification, and no app data was cleared.
