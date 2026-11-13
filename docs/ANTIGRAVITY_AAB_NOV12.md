# Antigravity: release AAB 2.3.14 (100), checks and deploy (12 Nov 2026)

Repo: `~/Downloads/Astrology 2` (Android, Kotlin/Compose; backend in `backend/functions`; shared
Kotlin core in `shared/`). Everything is on `main`, nothing is left uncommitted except
`marketing/` (Instagram images, not app code; leave it alone).

`local.properties` now says `VERSION_CODE=100`, `VERSION_NAME=2.3.14`.

## Rules

- Never print, log or commit `.env`, `local.properties`, keystores or service accounts. Edit only
  the two VERSION lines of `local.properties`, and only if step 1 says so.
- Never change signing config. Never force-push. Never install on the owner's phone.
- **Do not start any emulator (Android or Firebase) unless the owner says yes in chat.**
- Ask the owner **"deploy?"** before every deploy, and **"upload?"** before anything goes to Play.
- Report only what you ran and saw.

## 1. Version

In Play Console, check the highest version code already uploaded. If it is 100 or higher, set
`VERSION_CODE` to one above it (and bump `VERSION_NAME`'s last number). Otherwise leave 100.

## 2. Tests and build (JDK 21)

```
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
git pull --ff-only origin main
./gradlew :app:testDebugUnitTest            # ~35 min; expect all passing
./gradlew -p shared jvmTest                 # the shared Kotlin core
./gradlew :app:lintDebug                    # expect no fatal or error issues
./gradlew :app:bundleRelease                # app/build/outputs/bundle/release/app-release.aab
cd backend/functions && npm ci && npm test  # expect 480/480
```

Fix only real failures (compile errors, a test pointing at UI that was intentionally removed).
List every fix with file and line. If a test fails because of a deliberate product change,
update the test, not the product, and say so.

Firestore rules tests (`cd backend/rules-test && npm test`) start the Firestore emulator, so run
them only if the owner says yes.

## 3. What changed since 2.3.13, to check on a device

Only with the owner's yes for emulators (or on a device the owner provides):

- **Notifications:** at most 3 a day, never two before noon. Morning reading about 7am, one
  personal note about 7pm, a third only with a reason. Settings: "Up to 3 / 2 a day / 1 a day / Off".
- **Today:** Wear, Carry, Try, Not today, One thing to do, Mood and Number stay the same when
  switching Sun, Moon and Rising; only the reading text changes. The Moon and Rising ⓘ say so.
- **Today widget:** names the sign the reading is read by (Sun, Moon or Rising).
- **Born on a sign-change day** (e.g. 20 Apr, 21 Mar): Today, Profile and Explore name the same
  Sun sign once the chart is cast.
- **Ask:** answers predict like an astrologer (verdict early, chart reason, what will happen, when);
  a **Report** button on answers opens a 4-reason sheet; the empty page shows three questions,
  the ideas button opens the library; no 15-second Send countdown; next free question "in 6 hours".
- **Daily horoscopes:** short, plain, specific to the day.
- **Question packs:** serif rows, "Best value", no fine print; price button at the bottom.
- **Paywall:** weekly plan and per-day price are back; ends on "Cancel anytime."
- **Streaks:** reward repeat claims honest; freezes restart each run; day 30 only on confirmation.
- **App-wide:** no overscroll bounce; tab bar hides on full pages (Sound, Palm, Numerology,
  Compatibility, Journal entries, Profile pages) so the last line is never covered; sheets sit on
  the bottom edge; real italics for highlighted lines.
- **Removed:** the old Home screen and its made-up Moon calendar (it was unreachable), and the "How to read this" link under the reading (the ⓘ beside the sign explains it).
- **Notifications:** no buttons any more (no "Open Today", "Read it", "Snooze 1h"). Tapping the notification opens the right page, the same as before.

Crash matrix: `docs/ANTIGRAVITY_FINAL.md` section 2, only on the owner's yes for emulators.

## 4. Deploy (only after the owner says "deploy")

```
cd backend
firebase deploy --only firestore:rules,firestore:indexes --project astrocat-22bb8
cd functions && npm ci && firebase deploy --only functions --project astrocat-22bb8
```

Includes: Ask answer style, daily horoscope prompt, answer reports rule, backend caching and
burst limits (`docs/audit/backend-capacity-2026-11-12.md`).

Lower running cost (13 Nov): the backend now has three scheduled jobs, not five (the Scheduler
free tier). `adminMaintenance` moved into `controlCenterScheduler` (now every 15 min) and
`pruneOldHoroscopes` moved into `warmDailyHoroscopes` (00:00 UTC run). The functions deploy will
ask to delete **exactly those two**: answer Yes for them only, No for anything else. Then keep
only the latest function images so Artifact Registry storage stays in the free tier:

```
firebase functions:artifacts:setpolicy --days 1 --project astrocat-22bb8
```

Scale (13 Nov): `api` may now grow to 200 instances. In Google Cloud → IAM & Admin → Quotas, check
the Cloud Run max-instances quota for us-central1 and report it; do not request a change without
the owner. Details: `docs/audit/backend-cost-and-scale-2026-11-13.md`.

## 5. Play Console

- Upload the `.aab` to **internal testing** only, and only after the owner says "upload".
- Compare the Data Safety form with `docs/audit/production-audit-2026-11-09.md`
  ("Play Data Safety answers"): answer reports are new data. Report differences; the owner submits.

## 6. Report back

A table: step, command, result. Every fix with file and line. The `.aab` path and version code.
Anything skipped and why. Verdict: READY / NOT READY with named blockers.
