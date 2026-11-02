# Orbitara: final release check, crash-proofing and the work left (2 Nov 2026, night)

Repos: Android `~/Downloads/Astrology 2` (Kotlin, Jetpack Compose, Firebase backend in
`backend/functions`), iPhone `~/Downloads/Orbitara iOS` (SwiftUI, shared Kotlin core).

State: `main` holds everything (latest commits: the nav bar, reading type, header art,
Ask v4, the Sun/Moon/Rising explainer, the free remedy line, an Android 7 haptics fix).
`local.properties` says VERSION_CODE=99, VERSION_NAME=2.3.13. Rollback tag:
`checkpoint/pre-hardening-2026-11-02`. Tests on main: 547 Android unit, 450 backend,
15 Firestore rules. Android lint: no fatal or error issues (NewApi is fatal in this build).

## Rules

- Never print, log or commit a key, `.env`, `local.properties`, keystore or service account.
- Never change the signing config or weaken the release-signing gate.
- Never force-push. Never install on the owner's USB phone: emulators and the Simulator only.
- Ask the owner "deploy?" before every production deploy, upload or anything with real money.
- Report only what you ran and saw. No invented results.

## 1. Release bundle

1. In Play Console, confirm 99 is above the last uploaded version code. If not, raise
   VERSION_CODE in `local.properties` (only that line).
2. With JDK 21: `./gradlew :app:lintDebug` (expect no fatal/error), then
   `./gradlew :app:bundleRelease`. Give the owner the `.aab` path. Do not upload it.

## 2. Never crash on any device (the main job)

Build the release-like variant and install it on emulators only. Device matrix:

| Emulator | Why |
|---|---|
| API 24, 320 dp wide, 1 GB RAM (Android Go image if available) | oldest supported, small and slow |
| API 26 or 28, 360 dp | first versions with variable fonts and VibrationEffect |
| API 33 | notification permission prompt |
| API 35 and API 36, standard phone | current |
| API 36 tablet (840 dp) and a foldable (fold and unfold while the app is open) | large screens |

On every one:

1. **Monkey test**: `adb shell monkey -p com.orbitara.astrology --throttle 120 --pct-syskeys 0 -v 20000`.
   Then on a fresh install, before sign-in, again with 5000 events. Any crash or ANR: fix, re-run.
2. **Process death**: turn on Developer options → "Don't keep activities". Walk Today, Ask
   (send a question, background mid-answer, return), Explore, each feature page, Journal,
   Profile, paywall, report pages. Nothing may crash or lose the typed draft.
3. **Configuration changes**: rotate on every screen and sheet; switch dark mode and system
   font size (1.0, 1.5, 2.0) while the app is open; change the system language to Hindi and
   Arabic (right-to-left) and back.
4. **Network**: airplane mode on cold start, mid-Ask, mid-purchase sheet, mid-chart load; a
   slow network (emulator 2G profile). Every screen shows its quiet offline state, nothing
   spins forever, nothing crashes.
5. **Permissions**: deny notifications (API 33+), deny camera on Palm reading, deny microphone
   on voice Ask; each still works without it or says so plainly.
6. **Low memory**: `adb shell am send-trim-memory com.orbitara.astrology RUNNING_CRITICAL`
   on Today, Sound Sanctuary (tone playing) and Palm reading.
7. **Background work**: force a daily notification beat (`adb shell cmd alarm` or the debug
   hook), reboot the emulator, confirm the beat and widgets still fire and nothing crashes.
8. After all runs: `adb logcat -b crash -d` is empty for the app; Firebase Crashlytics shows
   no new issue from the test devices.
9. Pre-launch report: ask the owner whether to upload the AAB to the **internal testing** track
   only. If yes, Google runs it on real devices; fix every crash and accessibility error it
   reports. Never promote to production yourself.

Fix what you find, keep the Today/Orbitara design discipline (no clutter, nothing bolted on),
re-run `./gradlew :app:testDebugUnitTest`, commit to main, push.

## 3. What changed tonight, to check on screen

- Nav bar: five fixed tabs, each with its name; the gold/espresso pill glides between them;
  it slims to icons while Home, Journal or Explore scroll down and returns on the way up;
  tapping the open tab scrolls that page to the top. Check at font size 2.0 and on 320 dp.
- Today: one "One thing to do" in the expanded reading (never two); no evening card; the
  header constellation dissolves into the page before the reading begins.
- The ⓘ beside "Pisces, today" opens the explainer for the chosen Sun, Moon or Rising, with a
  link to the full guide.
- Type: the reading voice is Newsreader, no slanted fake italics anywhere; Cormorant only
  for big headings.
- Profile: the constellation sits at the top and fades as the page scrolls.

## 4. Deploys (owner's yes each time)

From `backend`:
- `firebase deploy --only firestore:rules --project astrocat-22bb8` (shared_cache server-only)
- `firebase deploy --only functions --project astrocat-22bb8` (Ask v4 answers and the free
  remedy line; the RevenueCat webhook fix). Installed apps get the new answer style from the
  server; the month-level dasha timing arrives with the new app build.

After the functions deploy, with the owner's OK to read the model key from Secret Manager
(never print it): `BUDGET_USD=0.04 ONLY=M1,M3,M4,C1,T1,L6,HI,LG1 node
backend/functions/scripts/ask-answer-test.js "$PWD" /tmp/ask_v4.json v4`. Read every answer:
verdict first, two chart reasons, real life, a near window in months and a bigger one,
different money and career dates, one free remedy for the Hinglish ones, no hedging,
80 to 130 or 140 to 220 words. Show the owner three of them.

## 5. RevenueCat and sandbox purchases

- Dashboard: Restore behaviour "Keep with original App User ID". Note the old value.
- Licence testers and sandbox only, never a real card: buy Pro monthly, reinstall, sign in to
  the same account (Pro returns, no restore button on Android); a second account has no Pro;
  expiry locks Pro at expiry; buy and download each report once; refund one (the webhook
  revokes it); a failed Ask answer refunds the question once.

## 6. Load test (staging only)

No staging project exists. Create `astrocat-staging` with test keys and a stubbed model, or
stop and say so. 50 → 200 → 500 rps on `/account-state`, `/ask`, the compatibility preview and
`/streak/checkin`; record p50/p95/p99, error rate, Firestore reads/writes, instances, cold
starts. Never against production.

## 7. iPhone parity (`~/Downloads/Orbitara iOS`)

First read, build and commit the ~65 uncommitted Codex files as their own commit. Then match
Android: the nav bar (named tabs; on iOS 26 use the native Liquid Glass tab bar tinted gold with
minimize-on-scroll), one "One thing to do", no evening card, header art that dissolves, Newsreader
for the reading voice with no fake italics, the Sun/Moon/Rising explainer behind the ⓘ, Explore
dots and plain lines, the paywall (keep a Restore row in Settings: Apple requires it), report
page bottoms, Sound Sanctuary ⓘ, iPad reading width, and Ask in Android's answer style
(`ui/ask/AskVisuals.kt`). Build once in the Simulator (8 GB Mac), screenshot light and dark.

## 8. Report back

A table: step, what you ran, result, screenshot or log path. Anything skipped and why. Then a
verdict: READY / CONDITIONALLY READY / NOT READY, with the named blockers.
