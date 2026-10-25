# Widget reliability and Pro clarity — 12 October 2026

This pass is limited to widgets and the Pro paywall. It preserves the current local app changes, logo, billing products and real pricing.

## Widgets

- Replaced fixed layouts with responsive compact and expanded layouts. Existing small placements show a short reading; larger placements reveal more detail. New placements request enough height to fit their content.
- Question rotation uses persistent, per-widget Glance preferences. The live composition reads that state, so “Another” can actually change the question without waiting for a new session. Other placed copies retain their own question.
- App-driven refreshes now invalidate data inside the live widget composition. Saved profile changes, logout and a newly cached daily reading request a refresh.
- The Today widget uses the saved reading or published cache, without waiting for a network call during placement. General fallback guidance is not passed off as today's reading.
- Moon taps open Sky. The add-widget link stays available when the launcher placement dialog is cancelled.
- Widget colors follow the Android home-screen light/dark appearance. The lunar disc deliberately keeps its dark shadow in both appearances.

## Pro paywall

- Plain feature names, inclusion checks and a highlighted lead benefit replace the Roman-number treatment. Existing Asking / Your chart / Every day groupings remain.
- Larger body text, less empty space before benefits, higher-contrast light-theme gold, and a checkmark on the selected plan improve scanning.
- The full billing total remains prominent. The per-day equivalent is removed from plan cards to avoid competing price figures. Savings still come from the existing pricing logic.
- Plans stack on narrow screens or with enlarged text; the purchase section scrolls inline when needed. Restore purchases and Terms & privacy are explicit buttons.

## Verification

Compilation, unit tests and lint results are recorded after the final run. No emulator, device installation, APK/AAB, deployment or push was requested for this pass.

Remaining device checks: place all four widgets; resize them; tap Another repeatedly; confirm other copies do not change; relaunch; cancel and retry placement; load a new daily reading; sign out; switch Android appearance. Review the paywall in both Orbitara themes at normal and enlarged font sizes, including plan selection and restoration.

Implementation references: [Google's Glance state/update guidance](https://developer.android.com/develop/ui/compose/glance/glance-app-widget), [responsive Glance layouts](https://developer.android.com/develop/ui/compose/glance/build-ui), and [Glance testing limitations](https://developer.android.com/develop/ui/compose/glance/testing). Automated checks do not substitute for a launcher/device visual check.
