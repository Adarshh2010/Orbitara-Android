# Orbitara Control Center — API contract

Base path: `/api/admin` (through Firebase Hosting) — the same router is also mounted at `/admin` on the function.
All routes: `Authorization: Bearer <Firebase ID token>` (Google sign-in, verified email). JSON in/out.
Errors: `{ "error": "human sentence", "reauth"?: true, "missing"?: [perm] }`. `401 + reauth:true` → the dashboard must re-sign-in (popup) and retry.

## Honesty rules (all routes)
- Never fabricate numbers. If a source is not connected or has no data yet, return `null` for the value and add
  `"status": "not_connected" | "no_data"` and `"hint": "what to configure"` on that metric object.
- Money: `{ "amountUsd": 12.34 }` (numbers, USD). Raw currency amounts keep `amount` + `currency`.
- Times: ISO-8601 strings (UTC). Ranges: query `from`, `to` (YYYY-MM-DD) or `range=today|7d|30d|90d|lifetime`.
- Lists: `{ "items": [...], "nextCursor": "opaque" | null, "total"?: number }`, query `cursor`, `limit` (≤100).
- Birth date/time/place are never returned except by `POST /users/:uid/reveal` (permission `users.pii`, reason required, audited).
- Raw secrets/API keys are never returned. Only `{ configured: bool, lastRotatedAt }`.

Metric object shape used everywhere: `{ "value": number|null, "previous"?: number|null, "deltaPct"?: number|null, "status"?: "ok"|"no_data"|"not_connected", "hint"?: string }`.
Health shape: `{ "state": "healthy"|"warning"|"critical"|"unknown", "detail": string }`.

## Identity
- `GET /me` → `{ email, name, role, roleLabel, permissions[], sessionStartedAt }`

## Overview (dashboard.read) — routes/overview.js
- `GET /overview?range=today|7d|30d` →
```
{ kpis: { newUsers, activeUsers, newPurchases, revenueUsd, proSubscribers, reportsGenerated, questionsAsked,
          failedPayments, failedReports, notificationDelivery /* value = delivered/sent % */ } : Metric,
  funnel: [{ step: "Installs"|"Activated"|"Paywall"|"Purchase"|"Pro", value: number|null }],
  revenueSeries: [{ date, amountUsd }],            // last 30 days
  activeSeries: [{ date, dau }],                   // last 30 days
  health: { api, ai, reports, payments, fcm: Health },
  alerts: [{ id, severity: "info"|"warning"|"critical", title, detail, link /* dashboard hash route */ }],
  generatedAt }
```
- `GET /realtime` → `{ usersOnline, reportsGenerating, aiRequestsLast5m, apiFailuresLast5m, paymentFailuresLast24h,
   backendLatencyMsP50, backendLatencyMsP95, errorAlerts: [{ at, route, message, count }], series: [{ minute, requests, errors, p50 }] /* last 60 min */ }` (each number may be null + status)
- `GET /revenue` → `{ today, d7, d30, lifetime, mrr, arpu, arppu, conversionRate, refunds, churnRate : Metric (USD where money),
   series: [{ date, grossUsd, refundsUsd }], byProduct: [{ productId, label, amountUsd, count }], source: "webhook"|"revenuecat_api" }`

## Analytics (analytics.read) — routes/analytics.js
Filters on every call: `country`, `appVersion`, `source`, `platform`, `from`, `to`.
- `GET /analytics/funnel` → `{ stages: [{ group: "Acquisition"|"Activation"|"Engagement"|"Monetization", steps: [{ key, label, users, conversionFromPrev /*0..1|null*/ }] }] }`
  Steps: install, first_open, signup | birth_profile, chart_viewed, first_insight | ask, tarot, compatibility, journal, daily_card | paywall_viewed, checkout_started, purchase
- `GET /analytics/retention` → `{ cohorts: [{ cohortDate, size, d1, d3, d7, d30 /*0..1|null*/ }], average: { d1, d3, d7, d30 } }`
- `GET /analytics/revenue` → `{ revenuePerInstall, revenuePerActivated, revenuePerPayer, subscriptionConversion, reportPurchaseConversion : Metric }`
- `GET /analytics/breakdown?dimension=country|appVersion|source|platform&metric=installs|activated|paywall_viewed|purchase|revenue` → `{ rows: [{ key, value }] }`
- `GET /analytics/dimensions` → `{ countries[], appVersions[], sources[], platforms[] }` (values seen)

## AI monitoring (ai.read) — routes/ai.js
- `GET /ai?range=` → `{ totals: { requests, success, failures, avgLatencyMs, avgCostUsd, totalCostUsd, tokensIn, tokensOut, fallbackRate },
   byModel: [{ model, requests, failures, avgLatencyMs, costUsd }], byFeature: [{ feature, requests, failures, costUsd }],
   series: [{ hour, requests, failures, avgLatencyMs, costUsd }],
   promptVersions: [{ feature, version, firstSeenAt }],   // deployments timeline
   recentFailures: [{ at, feature, model, error }] }`

## Ask logs and cost reference (ai.logs.read) — routes/askLogs.js
- This permission is assigned to Owner and Super Admin by default, not Analyst or Support. Questions and answers are private; list, detail and provider reads are audited. No chart context, system prompts, earlier conversation history, credentials or hidden reasoning are returned.
- `GET /ai/logs?range=today|7d|30d&cursor=&limit=` → `{ items, nextCursor, retentionDays:30 }`. Newest first; stable `(atMs, documentId)` cursor. List includes question, model calls, measured tokens, cost/source, plan, language, outcome and latency; answer is fetched on opening the row.
- `GET /ai/logs/:id` → one log plus the actual `answer` returned to the app. Records older than 30 days return 404 even before the TTL worker removes them.
- `GET /ai/logs/:id/openrouter` → provider request metadata from `GET https://openrouter.ai/api/v1/generation?id=...`, for generation IDs already attached to that log. The backend key stays server-side. Provider failures/unindexed IDs are explicitly unavailable, never zero-cost successes.
- `GET /ai/logs/summary?range=` → daily capture totals, with `reportedCostUsd`, `estimatedCostUsd`, `unknownCosts`, and `unknownTokenUsage` separated. Coverage begins on deployment; this is not reconstructed historical content.
- `GET /ai/logs/pricing` → backend reference Pro/pack prices and model budget rates. These are not localized storefront quotes or provider invoices; model estimates include the configured 10% reserve.

Successful replays do not produce a second log. Failed paid readings record the charge and whether the refund was actually confirmed. Logging failure never fails an answer. Account erasure removes all logs for that UID.

## System health (system.read) — routes/system.js
- `GET /system` → `{ overall: Health, sections: { backend: { uptimePct, errorRatePct, latencyP50Ms, latencyP95Ms, health },
   database: { readLatencyMs, health }, ai: { errorRatePct, costTodayUsd, providers: [{ name, health }], health },
   payments: { revenuecat: Health, store: Health, failedLast24h, health }, reports: { queueLength, failedLast24h, stuck, health },
   notifications: { fcm: Health, deliveryFailuresLast24h, health } }, checkedAt }`

## Users (users.read) — routes/users.js
- `GET /users?q=&field=uid|email|name|any&signupFrom=&signupTo=&country=&subscription=free|pro|expired&status=active|blocked|deleted&cursor=&limit=`
  → items `{ uid, name, email, signupAt, lastActiveAt, country, platform, appVersion, subscription: "free"|"pro"|"trial"|"expired", status: "active"|"blocked"|"deleted" }`
- `GET /users/:uid` →
```
{ account: { uid, name, email, signupAt, lastActiveAt, device, platform, appVersion, country, status, blockedReason? },
  astrology: { hasBirthProfile: bool, chartStatus: "ready"|"missing"|"partial", zodiacSign? /* sun sign only */ },
  behavior: { lastSessionAt, featuresUsed: [{ feature, count, lastAt }], questionsAsked, reportsGenerated, notificationInteractions: { received, opened } },
  monetization: { activeSubscription: { productId, period, expiresAt, willRenew } | null, purchases: [Purchase], refunds: [Purchase], revenueUsd, questionBalance },
  support: { tickets: [], reportFailures: [{ jobId, type, at, error }], accountStatus } }
```
- `POST /users/:uid/reveal` (users.pii, reason, recent login 15m) → `{ birthDate, birthTime, birthPlace }` — audited
- `POST /users/:uid/block` (users.block, reason) → `{ status:"blocked" }`; `POST /users/:uid/unblock` (users.block, reason)
- `POST /users/:uid/delete` (users.delete, reason, recent login, body `{ confirm: "<uid>" }`) → soft delete: `{ status:"deleted", hardDeleteAfter }`
- `POST /users/:uid/restore` (users.delete, reason)
- `POST /users/:uid/export` (users.export, reason, recent login) → `{ data: {...} }` JSON export (GDPR) — audited
- `GET /users/:uid/timeline` (support.read) → `{ events: [{ at, kind: "signup"|"birth_profile"|"chart"|"paywall"|"purchase"|"revenuecat"|"report_started"|"report_generated"|"report_delivered"|"report_failed"|"notification"|"question"|"admin_action"|"error", title, detail }] }`

## Payments (payments.read) — routes/payments.js
Purchase shape: `{ id, transactionId, uid, userEmail, productId, productLabel, amount, currency, amountUsd, at, store, status: "completed"|"refunded"|"failed"|"pending"|"cancelled", eventType, environment }`
- `GET /payments/purchases?status=&productId=&from=&to=&cursor=` → list
- `GET /payments/refunds` / `GET /payments/failed` → list (same shape)
- `GET /payments/subscriptions` → `{ counts: { weekly, monthly, yearly, active, trial, cancelled, expired }, items: [{ uid, userEmail, productId, period, status, startedAt, expiresAt, willRenew }] }`
- `GET /payments/products` → `{ items: [{ productId, label, type: "subscription"|"one_time"|"consumable", purchases, revenueUsd, refunds }] }`
- `POST /payments/users/:uid/verify` (payments.manage) → `{ revenuecat: { entitlements: [...], activeSubscriptions: [...], nonSubscriptions: [...] }, app: { isPro, natalChartUnlocked, forecast2027Unlocked, ... }, consistent: bool, differences: [string] }`
- `POST /payments/users/:uid/resync` (payments.manage, reason) → `{ before, after }`
- `POST /payments/users/:uid/grant` (payments.grant, reason, recent login; body `{ grant: "pro"|"natal"|"forecast2027"|"compatibility", expiresAt?: ISO }`) → `{ granted }` (stored as `manualGrants` with admin identity + expiry; audited)
- `POST /payments/grants/:grantId/revoke` (payments.grant, reason)
- `GET /payments/revenuecat-link/:uid` → `{ url }` (RevenueCat customer page, for refunds via store/RevenueCat)

## Reports (reports.read) — routes/reports.js
Job shape: `{ id, uid, userEmail, type: "compatibility"|"natal"|"forecast2027"|"partner_change"|string, status: "queued"|"generating"|"generated"|"delivered"|"failed"|"cancelled", createdAt, updatedAt, paid: bool, generationMs, delivery: "pending"|"delivered"|"failed", model, promptVersion, engineVersion, costUsd, attempts, error? }`
- `GET /reports?type=&status=&from=&to=&cursor=` → list
- `GET /reports/:id` → job + `{ logs: [{ at, level, message }], input: {summary only, no PII}, capabilities: {serverRetry, sourceExpiresAt, sourceNote} }`
- `GET /reports/health?range=` → `{ total, generatedPct, failedPct, stuckPct, avgGenerationMs, byType: [{ type, total, failed, stuck }], stuckThresholdMin }`
- `POST /reports/:id/retry` | `/regenerate` | `/cancel` (reports.manage, reason) → `{ job }`
  Retry/regenerate execute server work, return its real result, and never erase the previous report before success. Legacy/expired inputs return 409 instead of a fake queued result. Cancellation aborts supported in-flight provider work within a few seconds and guards cache publication against late/replaced attempts. Already incurred provider charges remain. Updated Android builds refresh saved prose on an online open; older installed builds and exported PDFs do not change automatically.
- `GET /reports/:id/content` (reports.read) → `{ sections: [...] }` or `{ status: "not_stored" }`

## Support (support.read) — routes/support.js
- `GET /support/diagnose/:uid` → `{ checks: [{ question: "Why didn't Pro activate?"|..., verdict: "ok"|"problem"|"unknown", explanation, evidence: [string] }], timeline: [...] }`

## Security (security.read) — routes/security.js
- `GET /security/admins` → `{ items: [{ email, role, roleLabel, active, addedBy, addedAt, lastLoginAt }], roles: [{ key, label, permissions[] }], permissions[] }`
- `POST /security/admins` (security.manage, reason, recent login) body `{ email, role, permissions? }` → upsert; `POST /security/admins/:email/deactivate` (security.manage, reason)
- `GET /security/audit?actor=&action=&target=&from=&to=&cursor=` (audit.read) → list `{ id, at, actorEmail, actorRole, action, target, reason, ip, userAgent, meta }`
- `GET /security/sessions` → `{ items: [{ email, uid, ip, userAgent, startedAt, lastSeenAt, current: bool }] }`; `POST /security/sessions/:uid/revoke` (security.manage, reason)
- `POST /security/session-ping` (any admin) → records/updates the caller's session (dashboard calls on load); alerts on new IP/device
- `GET /security/keys` → `{ items: [{ name, purpose, configured, lastRotatedAt, rotationDueAt }] }` (never values)
- `POST /security/keys/:name/rotated` (security.manage, reason) → records a rotation done via `firebase functions:secrets:set`
- `GET /security/settings` → `{ mfaRequired, sessionHours, rateLimits }`

## Data management (data.manage) — routes/data.js
- `GET /data/collections` → `{ items: [{ key: "users"|"profiles"|"reports"|"purchases"|"subscriptions"|"notifications"|"ai_jobs"|"content", label, count|null }] }`
- `GET /data/:key?cursor=` → list of safe summaries (no PII, no secrets)
- `POST /data/purge-deleted-users` (data.manage, reason, recent login) → hard-deletes soft-deleted users past their grace period

## Content (content.read) — routes/content.js
Item: `{ id, type, title, body, data: {}, status: "draft"|"scheduled"|"published"|"archived", publishAt?, locale, tags[], updatedAt, updatedBy, version }`
Types: daily_card, daily_horoscope, cosmic_climate, celestial_event, article, guidance, tarot_meaning, numerology, zodiac, home_section, explore_section, banner, paywall_copy
- `GET /content?type=&status=&q=` → list; `GET /content/:id` → item + `versions: [{ version, at, by }]`
- `POST /content` (content.write) / `PUT /content/:id` (content.write) → item
- `POST /content/:id/publish` | `/schedule` (body `{ publishAt }`) | `/archive` | `/unpublish` (content.publish) → item
- `GET /content/:id/preview` → `{ rendered: { title, body, data } }`

## Notifications (notifications.read) — routes/notifications.js
Template: `{ id, key: "morning"|"evening"|"relationship"|"ask"|"tarot"|"daily_card"|"compatibility"|"forecast2027"|"purchase"|"reengagement"|string, title, body, deepLink, active, updatedAt }`
Campaign: `{ id, name, templateId, title, body, deepLink, audience: Audience, schedule: { type: "now"|"once"|"daily", at?: ISO, time?: "HH:MM", timezone: "user"|"UTC"|IANA }, frequencyCapHours, respectQuietHours: true, status: "draft"|"scheduled"|"sending"|"sent"|"paused"|"cancelled", stats: { targeted, sent, delivered, opened, clicked, converted } }`
Audience: `{ preset?: "all"|"inactive_days"|"viewed_compat_no_purchase"|"profile_no_chart"|"free_users"|"pro_users"|"paywall_no_purchase", inactiveDays?: number, country?, appVersionMin?, limit? }`
- `GET/POST /notifications/templates`, `PUT /notifications/templates/:id` (notifications.write)
- `GET /notifications/campaigns`, `POST /notifications/campaigns` (notifications.write), `PUT /notifications/campaigns/:id`
- `POST /notifications/audience/preview` body `{ audience }` → `{ count, sample: [{ uid, country, lastActiveAt }] }`
- `POST /notifications/campaigns/:id/send` (notifications.send, reason) → `{ status, targeted }`; `/pause`, `/cancel`
- `POST /notifications/test` (notifications.send) body `{ title, body, email }` → sends to that admin's own device only
- `GET /notifications/analytics?range=` → `{ totals: { sent, delivered, opened, clicked, converted }, byTemplate: [...], byCampaign: [...] }`

## Paywalls & experiments (paywall.read) — routes/paywall.js
- `GET /paywall` → `{ placements: { pro|compatibility|natal|ask|forecast2027|tarot: { headline, subtitle, benefits: [string], cta, productOrder: [productId], priceDisplay: "total"|"per_week"|"per_month", trialMessaging, enabled } }, experiments: [Experiment], defaults }`
- `PUT /paywall/placements/:placement` (paywall.write, reason) → placement
- Experiment: `{ id, name, placement, status: "draft"|"running"|"stopped", variants: [{ id: "A"|"B"|..., weight, overrides: {placement fields} }], startedAt, stoppedAt }`
- `POST /paywall/experiments` / `PUT /paywall/experiments/:id` / `POST /paywall/experiments/:id/start|stop` (paywall.write, reason)
- `GET /paywall/experiments/:id/results` → `{ variants: [{ id, views, purchases, conversion, revenueUsd }], winner?: id, confidence?: number }`

## Feature flags (flags.read) — routes/flags.js
Flag: `{ key, label, enabled, rollout: 0..100, description, updatedAt, updatedBy }` — keys include palmistry, forecast2027, sound, orba, journal, tarot, compatibility, new_ai_model
- `GET /flags`, `PUT /flags/:key` (flags.write, reason) body `{ enabled, rollout }`, `POST /flags` (flags.write) to add

## App configuration (config.read) — routes/config.js
- `GET /config` → `{ minSupportedVersionCode, latestVersionCode, maintenance: { enabled, message }, announcement: { enabled, title, body, link, level }, supportEmail, privacyUrl, termsUrl, featureDefaults: {}, notificationDefaults: { morningTime, eveningEnabled, maxPerDay } }`
- `PUT /config` (config.write, reason) → config

## Astrology engine (engine.read) — routes/engine.js
- `GET /engine` → `{ zodiac: "sidereal"|"tropical", ayanamsa, houseSystem, ephemeris, calculationVersion, timezoneDb, provider, notes }`
- `GET /engine/tests` → `{ items: [{ id, name, birth: {date,time,lat,lon,tzOffset}, expected: { Sun: "Leo", ... }, lastRun?: { at, passed, results } }] }`
- `POST /engine/tests` (engine.test) save; `POST /engine/run` (engine.test) body `{ birth, expected? }` →
  `{ placements: [{ body, sign, degree, house?, nakshatra? , source: "independent"|"provider" }], ascendant, houses: [...], aspects: [...], transits: [...],
     comparison: [{ body, expected, independent, provider, match: bool }], passed: bool }`

## Public app endpoints (no admin auth)
- `GET /app-config` (optional user auth for rollout bucketing) → `{ flags: { key: bool }, maintenance, announcement, minSupportedVersionCode, supportEmail, privacyUrl, termsUrl, paywall: { placement: overrides+variantId }, experimentAssignments: { expId: variantId } }`
- `GET /content/published?type=` → published content items
- `POST /events` (user auth; App Check like other user routes) body `{ events: [{ name, at, props }], context: { appVersion, appVersionCode, platform, country, source, device, locale } }` → `{ ok: true }` (max 50 events)
