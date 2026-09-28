# Antigravity: deploy the hardened backend and ship 1.8.x

Project: `~/Downloads/Astrology 2`. Pull first: `git pull origin main` (head `749829d` or later).

`main` now has the security and payments hardening: server-verified streaks, replay-safe
questions, bounded report writing, allowlist Firestore rules, and a testable API in
`backend/functions/src/app.js`. None of it protects anyone until the backend and the rules are
deployed. Deploy them together: the rules currently live in production still let any signed-in
user write `manualPro: true` to their own document, and reconciliation treats that as a paid
Pro subscription.

## Rules

- Never print, paste or commit `local.properties`, `backend/functions/.env`, keystores or service
  account keys.
- Do not deploy if any test below fails. Report the failure instead.
- Do not set `APPCHECK_REQUIRED=true` in this task (step 7 says when).
- Keep your own uncommitted work out of these commits.

## 1. Tests (must all pass)

```bash
cd backend/functions && npm ci && npm test          # 198/198
cd ../rules-test && npm ci && npm test              # 9/9, needs Java 17+ (Firestore emulator)
cd ../.. && ./gradlew :app:testDebugUnitTest :app:lintDebug   # 264 tests, 0 lint errors
```

## 2. Check server configuration before deploying

The functions read their keys from `process.env`. `exports.api` declares no `secrets:` list, so
values stored only in Secret Manager (`firebase functions:secrets:set`) are **not** visible to it.
Find out which mechanism production uses:

```bash
ls backend/functions/.env && cut -d= -f1 backend/functions/.env    # names only, never values
firebase functions:secrets:access OPENROUTER_API_KEY >/dev/null 2>&1 && echo "in Secret Manager"
```

These names must be present in `backend/functions/.env` (or be declared as `secrets:` in
`exports.api` in `backend/functions/index.js` if you keep them in Secret Manager):

| Name | Needed for |
|---|---|
| `OPENROUTER_API_KEY` | every reading and report |
| `GEMINI_API_KEY` | fallback model, follow-ups, horoscopes |
| `REVENUECAT_SECRET_KEY` | purchase verification (`/sync-purchases`, reconciliation) |
| `REVENUECAT_WEBHOOK_SECRET` | `/revenuecat-webhook`; must be at least 24 characters |
| `ASTROLOGY_CLIENT_ID`, `ASTROLOGY_CLIENT_SECRET` | Prokerala ephemeris |
| `BACKEND_API_KEY` | service calls such as `/horoscope/warm`; now must be at least 24 characters, or service calls are refused |

Add to `backend/functions/.env` (non-secret settings):

```properties
# Accounts created before this instant get a one-time streak seed from their account age.
# Set it to the moment you deploy.
STREAK_TRACKING_LAUNCH=2026-10-01T00:00:00Z
APPCHECK_REQUIRED=false
```

If `BACKEND_API_KEY` is shorter than 24 characters, generate a new one
(`openssl rand -hex 24`) and update it in the same places it is used (cron callers, ops scripts).
Release builds of the app do not use it.

## 3. Deploy

```bash
cd backend
firebase use astrocat-22bb8
firebase deploy --only functions,firestore:rules
```

Expected functions: `api`, `warmDailyHoroscopes`, `pruneOldHoroscopes`, `dailyCreditRenewal`.
`api` now runs with 512 MiB and a 180 s timeout.

## 4. Smoke test production

```bash
API=https://us-central1-astrocat-22bb8.cloudfunctions.net/api
curl -s $API/health                       # {"status":"ok"}
curl -s $API/question-packs | head -c 300 # price list JSON
curl -s -o /dev/null -w "%{http_code}\n" -X POST $API/ask          # 401 (no token)
curl -s -o /dev/null -w "%{http_code}\n" -X POST $API/horoscope/warm  # 401
firebase functions:log --only api | tail -50   # no crash loops, no "not defined" errors
```

Then, on a phone with a debug build signed in:
- Ask one question as a free user: the answer arrives and the wallet drops by 1.
- Open Profile: no "Admin & QA" row. Tapping the avatar five times opens the panel only on a
  debug build or for an email in `ADMIN_EMAILS`.
- Open the app on two different days: `users/{uid}/progress/streak.activeDays` increases once
  per day in the Firestore console.

## 5. App release build

In `local.properties` set `ADMIN_EMAILS=<your email>` (comma-separated for several), plus the
existing RevenueCat key, `BACKEND_URL` and release signing values. Then:

```bash
./gradlew :app:bundleRelease     # R8 shrinking is on; the release guard checks keys and signing
```

Upload to the Play **internal testing** track first.

## 6. Sandbox purchases (internal testing track, licence-tester account)

Buy each once and confirm it unlocks without reinstalling:
1. Pro monthly: `isPremium` true in `users/{uid}`; questions are unmetered.
2. A question pack: the wallet rises by the pack amount.
3. Compatibility report: the report writes; opening it again does not spend another.
4. Your 2027: the report writes; opening it again is instant and free.

If any purchase does not unlock, run `POST /sync-purchases` from the app (pull to refresh on
Profile) and check `firebase functions:log --only api` for the RevenueCat error.

## 7. App Check (later, not in this task)

After the internal-track build shows valid App Check tokens in the function logs for a day
(no "App Check verification failed (monitor)" lines from real devices), set
`APPCHECK_REQUIRED=true` in `backend/functions/.env` and run
`firebase deploy --only functions`.

## Report back

- Test counts from step 1.
- Which secrets mechanism production uses, and anything missing.
- Deploy output (function list) and the smoke-test results.
- Which sandbox purchases unlocked, and any that did not with the log line.
