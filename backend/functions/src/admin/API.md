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
Audience filters are AND conditions, validated before use. A single first-time audience attribute retains its historical marginal counts; combinations use recorded tuples, never intersections inferred from separate totals. Responses include `filters`, `notes`, and (where relevant) `coverage: {enabledAt,partial}`. Older unrecorded combinations remain unavailable or explicitly partial. Reading, retention and breakdown panels now apply the selected audience instead of ignoring it. Activity uses recorded app attributes; retention freezes its cohort attributes; receipts use an immutable account snapshot captured when the webhook arrives. These sources are identified in panel notes.
- `GET /analytics/funnel` → `{ stages: [{ group: "Acquisition"|"Activation"|"Engagement"|"Monetization", steps: [{ key, label, users, conversionFromPrev /*period activity ratio, can exceed 1; not a cohort conversion probability*/ }] }] }`
  Steps: install, first_open, signup | birth_profile, chart_viewed, first_insight | ask, tarot, compatibility, journal, daily_card | paywall_viewed, checkout_started, purchase
- `GET /analytics/retention` → `{ cohorts: [{ cohortDate, size, d1, d3, d7, d30 /*0..1|null*/ }], average: { d1, d3, d7, d30 } }`
- `GET /analytics/revenue` → `{ revenuePerInstall, revenuePerActivated, revenuePerPayer, subscriptionConversion, reportPurchaseConversion : Metric }`
  Revenue and purchasers come from production receipts, not client purchase amounts or today's profile. Missing USD prices, charge types, selected audience attributes, or incomplete denominators yield unknown metrics rather than a substituted price or a partial amount presented as complete. `knownMatchingGrossUsd`, `unassignedPayments` and `unknownMoneyRecords` expose coverage. Subscription/report ratios compare recorded period purchasers with first-time activations; they are not signup-cohort conversions. New receipts keep `audience`, `audienceBasis`, and `audienceCapturedAtMs`; old receipts are not backfilled from current users.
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
  `subscription=trial` is supported. It requires app Pro access and an unexpired trial subscription record. Search matches an exact UID/email or a name prefix (letter case ignored), follows all candidate pages without the old 2,000-account/50-name cutoffs, and returns a next cursor for matching search pages. Historical mixed-case emails/names and lowercase country codes are included. Signup dates and enum filters are validated; invalid filters return 400 instead of silently changing the selection. Global sorting uses signup/created dates with a stable UID tie-breaker.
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
  The dashboard uses `{paged:true, cursor?, includeBirthData, includeAskData}` and follows signed `nextCursor` values until `complete:true`. Each page returns at most 50 raw records with `{path,data}`, plus scope, observation times and notes. Birth fields and retained report facts require explicit `includeBirthData:true` and `users.pii`; private Ask content requires explicit `includeAskData:true` and `ai.logs.read`. AI-call metadata requires `ai.read`. Nested collections, all journal versions/chunks, legacy wallet/entitlement documents and account-linked operational records are discovered, not silently capped at 500. A failed page returns 503; the UI downloads no file until every page completes. Cursors last at most 24 hours, are HMAC-signed using the existing backend secret with a separate purpose label, and are independently constrained to this account and current permissions. Secret rotation invalidates in-progress cursors. Exports are records observed over an interval, not a single atomic snapshot. Credentials and other accounts are excluded. Ordinary JSON mode remains available for existing callers, with the same scope manifest and no silent read omissions.
- `GET /users/:uid/timeline` (support.read) → `{ events: [{ at, kind: "signup"|"birth_profile"|"chart"|"paywall"|"purchase"|"revenuecat"|"report_started"|"report_generated"|"report_delivered"|"report_failed"|"notification"|"question"|"admin_action"|"error", title, detail }] }`

## Payments (payments.read) — routes/payments.js
Purchase shape: `{ id, transactionId, uid, userEmail, productId, productLabel, amount, currency, amountUsd, at, store, status: "completed"|"refunded"|"failed"|"pending"|"cancelled", eventType, environment }`
- `GET /payments/purchases?status=&productId=&from=&to=&cursor=` → list
- `GET /payments/refunds` / `GET /payments/failed` → list (same shape)
- `GET /payments/subscriptions` → `{ counts: { weekly, monthly, yearly, active, trial, cancelled, expired }, items: [{ uid, userEmail, productId, period, status, startedAt, expiresAt, willRenew }] }`
- `GET /payments/products?from=&to=` → `{ items: [{ productId, label, type, purchases, knownPurchases, revenueUsd, knownGrossUsd, refunds, refundsUsd, knownRefundsUsd, netUsd, unknownGrossPrices, unknownRefundPrices, unclassifiedEvents }], notes }`. Uses complete production receipt pages with exact timestamp bounds. Gross excludes trial/test events; refunds remain separate. Unknown USD prices or charge types leave affected totals unknown, without a catalog-price substitution. Net means gross less recorded refunds, before store fees/taxes.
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
- `GET /content?type=&status=&q=&cursor=&limit=` → complete filtered list with page controls; `GET /content/:id` → item + complete stored `versions: [{ version, at, by }]`. Equal timestamps use a stable ID tie-break. Published app content is filtered after complete document pagination, so matching locales beyond the former 300-item limit remain reachable.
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
  Templates, campaign lists and analytics follow all document pages; a failed analytics page returns an error rather than a partial total. Sent means Firebase acceptance; delivered/opened require device events. Converted is an app-reported purchaser within seven days of opening, not a verified store charge.

## Paywalls & experiments (paywall.read) — routes/paywall.js
- `GET /paywall` → `{ placements: { pro|compatibility|natal|ask|forecast2027|tarot: { headline, subtitle, benefits: [string], cta, productOrder: [productId], priceDisplay: "total"|"per_week"|"per_month", trialMessaging, enabled } }, experiments: [Experiment], defaults }`
- `PUT /paywall/placements/:placement` (paywall.write, reason) → placement
- Experiment: `{ id, name, placement, status: "draft"|"running"|"stopped", variants: [{ id: "A"|"B"|..., weight, overrides: {placement fields} }], startedAt, stoppedAt }`
- `POST /paywall/experiments` / `PUT /paywall/experiments/:id` / `POST /paywall/experiments/:id/start|stop` (paywall.write, reason)
- `GET /paywall/experiments/:id/results` → `{ source: "app_reported_behavior", variants: [{ id, views, purchases, conversion, revenueUsd: null, legacy, vsControl? }], winner: null, confidence: null, leadingVariant, measurementStartedAtMs, notes }`. Views/purchasers are unique app-reported behavior with server-checked running assignment and a prior view for purchasers. Client amounts are never revenue. Legacy counters remain separate and unvalidated. Exploratory comparisons use sample checks and Bonferroni-adjusted p-values; a leading rate is not a guaranteed winner.

## Feature flags (flags.read) — routes/flags.js
Flag: `{ key, label, enabled, rollout: 0..100, description, updatedAt, updatedBy }` — keys include palmistry, forecast2027, sound, orba, journal, tarot, compatibility, new_ai_model
- `GET /flags`, `PUT /flags/:key` (flags.write, reason) body `{ enabled, rollout }`, `POST /flags` (flags.write) to add

## App configuration (config.read) — routes/config.js
- `GET /config` → `{ minSupportedVersionCode, latestVersionCode, maintenance: { enabled, message }, announcement: { enabled, title, body, link, level }, supportEmail, privacyUrl, termsUrl, featureDefaults: {}, notificationDefaults: { morningTime, eveningEnabled, maxPerDay } }`
  Admin config, flag and paywall reads require the current stored data. A read failure returns 503 even with a warm app cache; cached defaults are not an editable admin result. Config writes revalidate and merge against the transaction's latest state. App-facing reads retain their last-good/default availability behavior.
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
