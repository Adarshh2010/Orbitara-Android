# Backend hardening — 15 October 2026

What was already in place: Helmet headers, `x-powered-by` off, CORS closed (no browser
client), body limits (256 KB, 4 MB for palm photos), Firebase ID-token auth, App Check verified
in monitor mode, three in-memory rate limiters, daily spend allowances in Firestore (question
ledger, model budgets), chart-provider responses cached in Firestore, the release APK shipping
no service key, Android backups off, cleartext blocked, R8 on.

## Changed

| Area | Change | Why |
|---|---|---|
| Rate limiting | `src/services/burstGuard.js`: per-user, per-route one-minute windows in Firestore (`rate_limits/{uid}`), on `/ask` (8/min), `/palmistry` (3), `/report-writing` (6), `/compatibility-report` (6), `/notification-copy` (10). 429 with `Retry-After`. Fails open. | express-rate-limit counts per instance; `api` runs many instances, so a client spreading calls never met the limit. Daily allowances bound spend per day; this bounds how fast. |
| Replay protection | Paid routes verify a single-use App Check token (`X-Firebase-AppCheck-Limited`, `verifyToken(token, { consume: true })`). Monitor until `APPCHECK_REPLAY_REQUIRED=true`. The app sends the token on Ask, palm and paid writing. | A captured paid request could be resent. One extra App Check round trip, so only on these routes ([Firebase docs](https://firebase.google.com/docs/app-check/custom-resource-backend)). |
| Secrets | `OPENROUTER_API_KEY`, `REVENUECAT_SECRET_KEY`, `REVENUECAT_WEBHOOK_SECRET`, `ASTROLOGY_CLIENT_SECRET`, `BACKEND_API_KEY` are `defineSecret` parameters bound to the functions that use them. | `.env` is deployed with the code, unencrypted; Secret Manager encrypts and audits access. |
| Scale cap | `api` `maxInstances` 200 → 80 (80 × 80 concurrent is far above 10k daily users). | Bounds what a flood can scale the bill to. |
| Caching | Ready daily readings: instance memory (5 min), then a plain read; the generation transaction only when a reading is not ready. | Every Today open ran a transaction on one of twelve hot documents. |
| Caching | The chart-provider token refresh is shared by concurrent callers. | At expiry under load each request fetched its own token. |
| Privacy | Account erasure also deletes `rate_limits/{uid}`; Firestore rules deny clients on `rate_limits`. | |

Tests: `burstGuard.test.js`, `horoscopeCache.test.js`, and three API tests in `app.test.js`
(replay monitor and enforce, the ninth question in a minute). 326 passing.

## Owner / deploy steps

1. Move the five secrets into Secret Manager and delete them from `backend/functions/.env`
   (see the release hand-off; values are never printed).
2. Firestore TTL policy so counters delete themselves:
   `gcloud firestore fields ttls update expireAt --collection-group=rate_limits --enable-ttl --project=astrocat-22bb8`
3. After a week, check the App Check metrics (Firebase console → App Check → APIs). When
   almost all traffic is verified, set `APPCHECK_REQUIRED=true`; when the "reused token" count
   is near zero from current app versions, set `APPCHECK_REPLAY_REQUIRED=true`.
