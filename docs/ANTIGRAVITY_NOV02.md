# Orbitara: release verification and the work Claude Code could not do (2 Nov 2026)

You are working in the Orbitara Android repo (Kotlin, Jetpack Compose, Firebase backend in
`backend/functions`) and the iPhone repo at `~/Downloads/Orbitara iOS` (SwiftUI, shared Kotlin
core as `Frameworks/OrbitaraCore.xcframework`).

Branch: `production-hardening` (pushed). `main` is untouched; the checkpoint before this work is
tag `checkpoint/pre-hardening-2026-11-02`. Do not force-push. Never print, log or commit any key,
`.env`, `local.properties`, keystore or `google-services` secret. Do not change signing config.

What Claude Code already did and verified with tests (do not redo): see the commits on
`production-hardening` after the tag. 543 Android unit tests, 449 backend tests and 15 Firestore
rules tests pass.

Work through the sections in order. For each, report exactly what you ran and what you saw. Do not
claim anything you did not observe.

---

## 1. Build the release bundle (Android)

1. Merge `production-hardening` into `main` with a normal merge (no force), push.
2. In the main folder, `local.properties` already says `VERSION_CODE=98`, `VERSION_NAME=2.3.12`.
   Confirm Play Console's last uploaded code is 97; if it is higher, use the next number.
3. `./gradlew :app:bundleRelease` with JDK 21. The build refuses to run without release signing;
   that is intended. Do not weaken that gate.
4. Run `./gradlew :app:lintVitalRelease` and fix anything fatal.

## 2. Real-device / emulator QA (Android)

Install the release (or a release-like debug) build on an emulator: one small phone (320 dp wide,
API 24 if available), one standard phone (API 35/36) and one tablet or foldable (840 dp). Never
install to the owner's USB phone.

Walk these journeys in light and dark, and once at the largest system font size. Take a
screenshot of each screen and check clipping, alignment, overlap with system bars, and that
nothing is unreachable:

- Fresh install → onboarding → birth details → chart reveal → Today.
- Today: Sun/Moon/Rising switch; the personal moment card ("This evening …") shows **One thing to
  do** with **Mark done** (writes to Journal) and a closing line; on a tablet the page keeps a
  centred reading width.
- Explore: feature lines are plain ("Love and desire", "One card or three" …), group headings have
  no line under them. **Gold dots**: Tarot shows a dot every day until tapped; Palm reading and
  Compatibility show one until first opened; the Explore tab shows a dot while any is pending and
  it clears when all are opened. Confirm the dot returns on Tarot the next day (change the device
  date).
- Sound Sanctuary: the playing tone has a tick; every other tone has an ⓘ that opens **that**
  tone's listening guide without switching the tone; PRO sits beside the name on locked tones.
- Ask: five opening questions, "See all questions" opens the full sheet; a range question
  ("Jan to Oct 2027 month by month") answers every month as bullets.
- Paywall: top-right says **Stay on free**; no "reports are separate" line; no Restore; the three
  plans are the same height on one baseline; the renewal sentence and **Terms & Privacy** sit as
  one centred block, link not split across lines. List shows exactly: 10 questions every day, full
  birth chart, Deep Readings, full palm reading, three-card tarot, numerology, Today's full reading,
  intimacy questions, every planet story, all seven sound tones, free streak repair.
- Report pages (birth chart PDF, 2027, compatibility), locked: the bottom shows only the page
  count line and the button; the preview has the room. Use a profile with a partner saved so the
  compatibility and 2027 previews actually render (in unit tests they showed their
  missing-details states, so they have not been seen with real data).
- Profile → sign out → sign in as a second test account on the same device: the first account must
  not receive pushes any more (the token is removed and rotated on sign-out).
- Background the app for an hour, airplane mode on: the daily notification beat must still arrive
  (it now caps its network warm-up at 5 s and falls back to the hand-written headline).
- Back gesture from every sheet and dialog; rotate where supported.

Fix what you find, re-run `./gradlew :app:testDebugUnitTest`, commit.

## 3. Purchases, sandbox only

Use Google Play licence testers and RevenueCat sandbox. Never a real card.

- Buy Pro monthly → entitlement arrives (server `/sync-purchases` reconciles) → uninstall →
  reinstall → sign in with the same account: Pro must come back with no restore button.
- Sign in with a different Orbitara account on the same Google account: decide the policy. The
  owner wants Pro to stay with the account that bought it. In the RevenueCat dashboard set
  **Project settings → Restore behavior → "Keep with original App User ID"** (or the current
  equivalent). Report what it was before.
- Let a test subscription expire / cancel: Pro features lock after expiry, not before.
- Refund a test one-time purchase (compatibility report): the webhook revokes it.
- Buy the compatibility report, 2027 report and natal chart PDF once each; download each PDF.

## 4. Deploys (need the owner's explicit yes each time)

These changes are committed but **not deployed**:

- `backend/firestore.rules`: `shared_cache` is now server-only (no client reads it). Deploy with
  `firebase deploy --only firestore:rules --project astrocat-22bb8`.
- `backend/functions/src/app.js`: RevenueCat webhook acknowledges events for deleted accounts.
  Deploy functions as the repo's DEPLOY_FIREBASE.md describes.

Ask the owner before each deploy. Do not deploy anything else.

## 5. Load test (staging only, never production)

There is no staging Firebase project today. Either create one (`astrocat-staging`), deploy the
functions there with test keys and a stub model, or stop and report that load testing was not
possible. With staging: k6 or autocannon against `/account-state`, `/ask` (stubbed model),
`/compatibility-report` preview, `/streak/checkin` at 50 → 200 → 500 rps; record p50/p95/p99,
error rate, Firestore reads/writes, function instances and cold starts. Do not invent numbers.

For capacity planning, 500,000 registered users is roughly 50–100k daily actives and a few
hundred requests per second at the 9 am local peak. The expensive paths are `/ask` (one model call
each, capped at 10/day for Pro and by questions for free) and the daily horoscope generation,
which is shared per sign per day.

## 6. iPhone parity (`~/Downloads/Orbitara iOS`)

The iOS repo has about 65 uncommitted files from Codex (1 Nov). Read them first; build once; commit
what builds as its own commit before adding anything.

Then port, matching Android exactly:

1. Rebuild the core: `scripts/build-core.sh` (it now includes `data/moments/*`, including
   `MomentLines`).
2. Personal moment card on Today (Android: `ui/components/PersonalMomentSection.kt`): eyebrow by
   part of day, title, body, plain-words sky line (`MomentLines.sky`), "Read more", **One thing to
   do** with Mark done (writes to Journal), closing line (`MomentLines.pick`).
3. Explore: plain feature lines, no group subtitles, gold "new" dots (Android:
   `data/ExploreNews.kt`, `NewDot` in `ui/explore/ExploreOrbit.kt`) on Tarot (daily), Palm,
   Compatibility, and on the Explore tab.
4. Paywall: "Stay on free", no "reports are separate" line, no Restore button on the paywall,
   exact Pro list as above, aligned plans, one centred terms paragraph. Apple requires a way to
   restore purchases: keep a **Restore purchases** row in Settings/Profile on iOS only.
5. Report pages: bottom shows only page count and button.
6. Sound Sanctuary: ⓘ per tone opening that tone's guide; tick on the playing one; PRO beside the
   name; Solfeggio facts as in Android `SoundSanctuaryScreen.kt`.
7. Today on iPad: centred reading width (Android uses 640 dp + gutters).
8. Ask: Android's answer style is the reference (compared on 2 Nov, Android kept as is). On iOS
   (`Orbitara/Ask/AskView.swift`, `messageView`): drop the rounded cards and the "You" /
   "Orbitara" eyebrows; the user's question is a right-aligned line, the answer is open serif text
   on the page like Android's `AskAnswerBeat`. Render bullets like Android's `AnswerText` /
   `answerBlocks` (`ui/ask/AskVisuals.kt`): "• " lines get a gold dot, a hanging indent and a
   semibold lead before the colon; `-`, `*` and `1.` markers become "• ". Keep iOS's
   "What this reading draws on" disclosure. Actions under each answer as on Android: listen, copy,
   save to Journal, share.

Build once in the Simulator (8 GB Mac: close other apps), screenshot each changed screen in light
and dark, commit, push.

## 7. Report back

A table: item, what you ran, result, screenshot path. Then a verdict: READY / CONDITIONALLY READY
/ NOT READY with the named blockers.
