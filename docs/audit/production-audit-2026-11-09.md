# Orbitara production audit, 9 November 2026

Scope: Android app (`app/`, `shared/`), Firebase backend (`backend/functions`), Firestore rules, privacy policy, Play policy readiness. iOS was not in scope.

How it was checked:
- Backend tests were run (460/460 pass, including another session's uncommitted work) and `npm audit` was run on production dependencies.
- The Kotlin code was read and scanned. It was syntax-checked but **not compiled**: Google's Android download servers are blocked from both available workspaces.
- Recent design screenshots in `docs/qa` and `app/design_renders` were reviewed by eye.

## Summary

The app is close to production quality. Security, data handling and the backend are already strong. Three items stand between it and a safe launch:

1. An in-app way to report AI answers. **Fixed today; needs build and deploy.**
2. App Check enforcement. **Owner action.**
3. Patched backend dependencies. **Fixed today; needs deploy.**

## Findings

| # | Severity | Area | Finding | Status |
|---|---|---|---|---|
| 1 | Blocker | Play policy | Google Play's AI-generated content policy requires users to be able to report or flag AI output inside the app. Ask had no such option. | **Fixed.** See note 1. |
| 2 | Blocker | Security | App Check runs in monitor mode (`APPCHECK_REQUIRED` and `APPCHECK_REPLAY_REQUIRED` are not `true`). A copied API key or script can call paid AI routes; failures are only logged. | **Owner action.** See note 2. |
| 3 | High | Dependencies | `body-parser` (high: request-parsing DoS), `qs`, `ip-address` (moderate) in production dependencies. | **Fixed** in `package-lock.json` with non-breaking upgrades. 460/460 tests pass. Deploy with `npm ci`. |
| 4 | Medium | Admin | `ADMIN_REQUIRE_MFA` is off. The Control Center accepts a Google sign-in without a second factor. Session age limits and re-login for sensitive actions are in place. | **Owner action.** See note 3. |
| 5 | Medium | Testing | Firestore rules tests could not run here (emulator download blocked). One new test was added. | Run in Antigravity (prompt step 2). |
| 6 | Low | Dependencies | 6 moderate advisories remain in `glob`, `minimatch`, `rimraf` and `gaxios`, inside Google's own client library. These are file-matching helpers that never see user input. | Accept. Re-check when `firebase-admin` updates. |
| 7 | Low | Copy | 60 Jupiter-to-Pluto placement texts read as generated filler ("tangible abundance", "oceanic communion with the divine source"). They are shown in the Big Three reveal, compatibility reports and placement readings. | **Fixed.** Rewritten in the plain voice of the Venus and Mars texts. Uranus, Neptune and Pluto now say honestly that a whole generation shares them. |
| 8 | Low | Accessibility | Two tap targets were under 48 dp: Ask's clear-search × (18 dp) and the announcement dismiss button (40 dp). | **Fixed.** Both are now 48 dp. |
| 9 | Low | Design | On Today, the header constellation's traced lines (about 35% opacity) cross the greeting and "Pisces, today". | **Fixed.** Header lines are about 25% opacity; the engraving is unchanged. |
| 10 | Low | Design | The Library opened on three rows of filter chips before any content. | **Fixed.** "All reads / Saved / Unread" stay; subject and kind fold behind a "Refine" link and stay open while in use. |
| 11 | Low | Privacy | The privacy policy did not mention reading reports. | **Fixed** in `PRIVACY_POLICY.md`, `website/privacy.html` and `backend/website/privacy.html`. Republish the website. |
| 12 | High | Honesty | The "You're getting deeper" notification still promised "up to 15 personal questions a day", but Pro is 10. Two unused copy constants also said 15, and an offer card hard-coded 10. | **Fixed.** All four now read the one constant, so the number can't drift again. |
| 13 | Medium | Play Data Safety | The release checklist's Data Safety answers were out of date. They missed questions and answers, journal entries, reports and purchase history, and listed birth place as "precise location" (which in Play means the device's location). | **Fixed** in `RELEASE_CHECKLIST.md`. The full answers are below; enter them in Play Console. |

### Note 1: reporting AI answers (finding 1)

- **Where:** every Ask answer now has a **Report** chip next to Save, Share, Copy and Listen.
- **What it does:** opens a calm sheet with four reasons (harmful or offensive, wrong or misleading, not about me, something else) and an optional note.
- **Storage:** reports are written to `users/{uid}/answer_reports`. The new Firestore rule lets the owner create a report and nobody read, change or delete it from the app. Sizes and reasons are bounded.
- **Review:** in the Firebase console under the collection group `answer_reports`.
- **Deletion:** reports are erased with the account.
- **Files:** `data/AnswerReports.kt`, `ui/ask/AnswerReportSheet.kt`, `ui/ask/AskVisuals.kt`, `backend/firestore.rules`, `backend/rules-test/rules.test.js`.

### Note 2: turning on App Check (finding 2)

Do this only after confirming in Firebase console → App Check → APIs that almost all requests from the current Play build show as verified. Turning it on earlier locks out older installs.

1. Set `APPCHECK_REQUIRED=true` in `backend/functions/.env` and deploy.
2. Watch errors for a day.
3. Then set `APPCHECK_REPLAY_REQUIRED=true` and deploy again.

### Note 3: admin two-step sign-in (finding 4)

The check reads Firebase Identity Platform's multi-factor flag. Your Google account's own 2-Step Verification does not set it. So:

1. Enable Identity Platform multi-factor (TOTP).
2. Enrol each admin.
3. Only then set `ADMIN_REQUIRE_MFA=true`. Setting it first locks every admin out.

Until then, keep 2-Step Verification on the owner Google account.

## Play Data Safety answers (enter in Play Console)

| Data type (Play's name) | Collected | Shared | Why | Notes |
|---|---|---|---|---|
| Personal info: Name, Email address | Yes | No | Account management | Firebase Authentication |
| Personal info: Other info (birth date, time and place) | Yes | No | App functionality, personalisation | User-entered. Not a device location, so do **not** declare "Location" for this. |
| Financial info: Purchase history | Yes | No | App functionality | Through Google Play and RevenueCat. Orbitara never sees card details. |
| Photos | Yes, processed ephemerally | No | App functionality | Palm photo, only when the user starts a palm reading. Analysed and not stored. |
| Messages: Other in-app messages | Yes | No | App functionality | Questions asked in Ask and the answers returned. Ask logs expire through Firestore TTL. |
| App activity: Other user-generated content | Yes | No | App functionality | Journal entries (synced) and reading reports. |
| App activity: App interactions | Yes | No | Analytics | Firebase Analytics feature-use events. |
| App info and performance: Crash logs, Diagnostics | Yes | No | Analytics | Firebase Crashlytics and Performance. |
| Device or other IDs | Yes | No | App functionality, analytics | FCM token, App Check, client ID for rate limits. |
| Audio | **No** | No | — | Voice Ask uses Android's own speech recognizer; the app receives only the transcript, which becomes the question text. |
| Location (approximate or precise) | **No** | No | — | The app never reads the device's location. |

Also declare:
- data is encrypted in transit;
- users can request deletion, both in the app (Profile → Delete account) and on the web (account deletion page);
- no ads, and no advertising ID.

## Verified and fine (no action)

**Secrets**
- `.env`, `local.properties` and the keystores are git-ignored and were never committed.
- `google-services.json` is tracked, which is normal for Firebase.

**API**
- helmet and CORS are locked; request bodies are size-limited.
- There are per-user rate limits plus Firestore spend caps.
- Every user route checks the Firebase ID token and account status.
- The service key cannot impersonate a user.

**Payments**
- The RevenueCat webhook uses a constant-time secret check and is idempotent.
- Refunds are revoked before reconcile, and deleted users are skipped cleanly.

**Data**
- Account erasure covers every per-user collection, including Ask logs, reports, payments and notification records.
- Ask logs and telemetry expire through Firestore TTL.
- AI-call telemetry stores only a hashed user ID.
- Firestore rules lock every server-owned collection and limit users to their own documents.

**Manifest**
- Backups are off, plain-HTTP traffic is blocked and a network security config is in place.
- Every receiver and service is private except the widgets, which Android requires to be public.
- There is no exact-alarm permission, and storage permission only applies to Android 9 and older.

**Play**
- Target SDK is 36.
- In-app account deletion and Terms & Privacy are reachable from Profile and the paywall.
- There is a 13+ age gate.

**Stability**
- Nothing blocks the main thread except one legacy admin-only PDF path.
- All 6 forced unwraps in the UI are guarded.
- No personal data appears in logs.

**Copy**
- Banned-word guards cover prompts, notifications and headlines, and no user-facing text mentions "AI".

**Design**
- Today, Library, Sound and the paywall read as consistent and premium: a serif editorial voice, mono for numbers, real imagery, and calm motion in light and dark.

## Not verified here (needs a real build and devices)

- Compile, Android unit tests (547 on 2 Nov) and lint.
- Firestore rules tests (now 16).
- The crash matrix in `docs/ANTIGRAVITY_FINAL.md`: monkey runs, process death, rotation, font scale 2.0, RTL, offline, permissions denied, API 24 to 36, tablet and foldable.
- Real purchases in Play test mode for every product, and the Play pre-launch report.

These are in `docs/ANTIGRAVITY_NOV09.md`.

## Work in progress by another session (left untouched)

Uncommitted changes exist in:
- `AskScreen`, `AskViewModel`, `BackendApiClient`, `CosmicOracleManager`, `StreakManager` and `SoulMetricsScreen`;
- backend `app.js` and `questionService.js`;
- several `shared/` files and a new `shared/.../numerology` package.

The backend tests pass with them in place. They are not part of this audit's commit.
