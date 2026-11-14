# Control Center — Firestore data written by the backend

All collections below are server-only (Admin SDK). Firestore rules must deny client read/write
(add explicit `match` blocks with `allow read, write: if false;`). Docs with `expireAt` (Timestamp)
are cleaned by a Firestore TTL policy on that field (document in the deploy notes).

These are backend readers; public Firestore access remains denied. Private Ask content requires `ai.logs.read` through the authenticated API.

## Private Ask records
- `ask_logs/{sha256(uid:requestId)}`: actual question, actual returned answer, request status, UID, language, plan, question charge/refund, latency, and bounded measured calls with OpenRouter generation IDs, token counts, cost and source. System/chart context, prior conversation, API keys and reasoning are excluded. Records have `expireAt` (+30d), are age-filtered by the API, and are erased with their account.
- `ask_log_daily/{YYYY-MM-DD}`: anonymous capture counters, measured tokens, provider-reported spend, estimated spend, unknown-cost and unknown-token counts. Created atomically with the idempotent log. No questions, answers, UIDs or other reader identifiers.
- `ask_logs` also carries `questionKey` and `chartKey`: short hashes of the normalised question and of the birth-detail lines in the app's context (never the context itself). `/ask` uses them to find the reader's own answer to the same question from the last 21 days (`askLogService.findEarlierReading`, queried by `uid` and `questionKey`) and hands it to the model so the verdict holds. A corrected birth detail changes `chartKey`, so the old reading is not reused. With `ASK_LOGS_DISABLED=true` there is no memory.
- Firestore indexes enable TTL on `ask_logs.expireAt` and disable indexing of question, answer and calls. No client access is allowed. `ASK_LOGS_DISABLED=true` stops new capture without affecting Ask responses.

- `report_sources/{jobId}` retains validated paid-report inputs for actual support reruns, for 30 days after an owned report request/refresh. These can contain birth details; they are never returned in admin job summaries. Expiry is enforced on reads as well as Firestore TTL, facts are unindexed, clients are denied access, and account erasure removes them. Legacy jobs without source inputs return `409 report_source_unavailable`; no queue entry or cache deletion pretends to start work.
- Report attempts use unique IDs, guarded transactions for publication, and provider cancellation checked every three seconds. Cancellation does not refund already billed provider work. Regeneration preserves the prior report until successful replacement. Android versions including the cached-refresh path request stored revisions on an online open (bounded refresh); older installed versions and already exported PDFs keep their previous content.
- Input/output logging at OpenRouter is not enabled by this change. Provider inspection fetches only metadata for already-known generation IDs. Historical prompts cannot be recovered from usage totals.

## Telemetry (A1 — src/telemetry/)
- `ops_minute/{YYYYMMDDHHmm}` (UTC minute): `{ minute: "YYYY-MM-DDTHH:mm", requests, errors5xx, errors4xx, latencySumMs, latencyCount,
  latencyBuckets: { "lt100","lt300","lt1000","lt3000","lt8000","gte8000" }, routes: { "<method path>": { n, e } }, expireAt (+14d) }`
  Written by an in-memory per-instance aggregator flushed with FieldValue.increment at most every 20 s (and never per request).
- `ops_errors/{autoId}`: `{ at (Timestamp), atMs, route, status, message (≤300, no PII), expireAt (+14d) }` for 5xx and unhandled errors.
- `ai_calls/{autoId}`: `{ at, atMs, dateId: "YYYY-MM-DD", hourId: "YYYY-MM-DDTHH", feature, model, provider, ok, error?, latencyMs, inputTokens, outputTokens, costUsd,
  fallback: bool, promptVersion, uidHash (sha256(uid) first 16 hex), category?, label?, tokensMeasured, expireAt (+30d) }`
- `ai_daily/{YYYY-MM-DD}`: increments `{ requests, failures, latencySumMs, costUsd, tokensIn, tokensOut, fallbacks, models: { "<model>": { n, f, cost, lat } }, features: { "<feature>": { n, f, cost } }, hours: { "HH": { n, f, lat, cost } } }` (model map keys are sanitised; the real id is in `name`)
- `prompt_versions/{feature}__{version}`: `{ feature, version, firstSeenAt, firstSeenAtMs }` (version = `<feature>@<sha256(prompt text)[0:8]>`, src/telemetry/promptVersions.js) (written once when a version is first used)
- `analytics_daily/{YYYY-MM-DD}`: `{ dau, newUsers, events: { "<name>": n }, funnel: { "<step>": users }, dims: { "<dim>": { "<value>": { "<step>": users } } } }`
- `cohorts/{signupDate}`: `{ size, d1, d3, d7, d30 }` (unique users active on that day offset). Dimension value keys in `dims` are percent-encoded (`1.4.2` → `1%2E4%2E2`). A user counts as new (newUsers, cohort size) only when first seen within 48 h of signup; users/{uid}.cohortCounted marks cohort members
- users/{uid} fields added (server-written): `signupAt (Timestamp), lastActiveAt (Timestamp), country, appVersion, appVersionCode, platform, device, source,
  funnel: { "<step>": firstAtMs }, featureCounts: { "<feature>": n }, featureLastAt: { "<feature>": ms }, notifStats: { received, opened }, activeDays: { "YYYY-MM-DD": true } (bounded: last 40 dates only), signupAtSource: "auth"|"first_seen", cohortCounted`
- `users/{uid}/events/{autoId}`: last events for the support timeline `{ at, atMs, name, props (small), expireAt (+90d) }`
- `analytics_segments/{day}_{sha256(recordedAudience)}`: one anonymous counter document per day and recorded country/appVersion/source/platform tuple, with first-time `funnel` and categorical `readings` counts. Empty counter maps are omitted so merge writes cannot erase another metric. All selected audience attributes must match. Historical marginal totals are retained; missing old intersections are never reconstructed.
- `cohort_segments/{day}_{sha256(cohortAudience)}`: observed cohort size and day-1/3/7/30 returns, with attributes frozen in `users/{uid}.cohortAudience` when the cohort is first recorded. Updating the app version later does not move an older cohort. Signup dates use Auth creation time when available, otherwise the original first-seen fallback.
- `analytics_meta/segments`: `{enabledAtMs,version}` created atomically on the first actual event request using this recording version. APIs expose coverage relative to this timestamp. No production events or aggregate totals are inserted just to populate the UI.
- `users/{uid}/event_receipts/{sha256(clientEventId)}`: `{expireAt}` with 90-day TTL. Stable event IDs deduplicate retried batches in the same transaction as counters and timeline records; receipt IDs contain no original text. IDs are never economic authority. Account erasure removes them. Legacy events without stable IDs remain reported event counts.
- New `payment_events` retain a sanitized immutable `audience` snapshot, `audienceBasis` (`account_at_webhook` or `unavailable`) and `audienceCapturedAtMs`. Optional metadata lookup failure does not discard the financial record. Filtered receipts with missing historical attributes remain unassigned, and missing USD prices remain unknown. Neither current user attributes nor reference product prices fill those gaps. Receipt reads follow every cursor page instead of silently stopping at 20,000.
- Funnel step keys: install, first_open, signup, birth_profile, chart_viewed, first_insight, ask, tarot, compatibility, journal, daily_card, paywall_viewed, checkout_started, purchase, pro

## Payments (A2)
- `payment_events/{revenuecatEventId}` (from the RevenueCat webhook, idempotent): `{ at, atMs, dateId, type (RC event type), uid, productId, period?, store, environment,
  transactionId, originalTransactionId, amount (price_in_purchased_currency), currency, amountUsd (price), status: "completed"|"refunded"|"failed"|"cancelled"|"expired"|"trial"|"renewal"|"pending",
  isTrial, cancelReason?, expirationAtMs? }`
- `revenue_daily/{YYYY-MM-DD}`: `{ grossUsd, refundsUsd, purchases, refunds, failed, newSubscriptions, renewals, trials, cancellations, byProduct: { "<productId>": { usd, n } } }`
- `subscriptions/{uid}`: latest known subscription state `{ uid, productId, period: "weekly"|"monthly"|"yearly", status: "active"|"trial"|"cancelled"|"expired"|"billing_issue", startedAtMs, expiresAtMs, willRenew, updatedAtMs }`
- users/{uid}.manualGrants: `[{ id, grant, by, reason, at, expiresAt|null, revokedAt|null }]`
- `manual_grants/{grantId}`: server-only mirror of each grant `{ id, uid, grant, by, reason, at, atMs, expiresAt, expiresAtMs, active, previous, revokedAt?, revokedBy?, expired? }`
  (looked up by the revoke route; queried by the 15-minute expiry sweep in `controlCenterScheduler`)
- users/{uid} account status (server-only): `status: "blocked"|"deleted"` (absent = active), `blockedReason, blockedBy, blockedAtMs`,
  `deletedAt, deletedAtMs, hardDeleteAfter, hardDeleteAfterMs` (soft delete +30 days; purge via POST /data/purge-deleted-users)

## Account detail and exports
- Lifetime payment and report joins read every page by document ID; lookup failures return an explicit 503 rather than a successful zero/empty history. Unknown USD prices leave lifetime net revenue unknown, with known amounts shown separately; sandbox and trial records do not inflate production totals. Payment tables are labelled events, since cancellation and renewal webhooks are not all new purchases.
- Support/timeline reads propagate source failures. Support distinguishes accepted pushes from actual acknowledgements and does not infer delivery from token age or missing acknowledgements. A free compatibility preview is not proof that a paid report exists. A later report of a different ID is not proof that a failed report recovered.
- `accountExport.js` discovers the user's nested Firestore tree (including missing parents with live subcollections) and account-linked server records. Export pages contain paths and data plus an explicit permission scope. Raw journal versions/chunks remain available even when a readable current version cannot be decoded. Existing JSON export consumers keep the current-entry view, with decoding errors identified rather than converted to an empty journal.
- Private Ask records and ledger response bodies require `ai.logs.read` and explicit inclusion. Retained report input facts and structured birth fields require `users.pii` and explicit inclusion; nested/JSON-encoded fields and the chart's raw birth fingerprint are redacted otherwise. Ordinary free text can still contain personal details, as the manifest states. Expired Ask/retry-source content is not exposed past its retention window. Auth exports contain public account metadata and claims, never password hashes or credentials.
- Continuation cursors are signed, contain no record content, expire in 24 hours and are checked against account ownership and current scope on every call. Per-page reads are audited. No partial export is called complete after a read failure. These are interval reads, not a transactionally frozen snapshot.

## Report records (A2)
- `report_jobs/{jobId}`: `{ id, uid, type, status, createdAt, createdAtMs, updatedAtMs, startedAtMs, finishedAtMs, paid, generationMs, delivery, model, promptVersion, engineVersion,
  costUsd, attempts, error?, request (sanitized summary to allow retry, no birth PII beyond what the route already stored), logs: [{ atMs, level, message }] (≤50) }`
  plus unique `attemptId`, `reportId` (`full:|preview:|writing:` + report id), `stuck`, `queuedAtMs`, `deliveredAtMs`. Job id = sha256(type|uid|reportId) so repeat attempts share one job. `retryRequested` is a legacy field, not an active queue. Stuck sweep: `controlCenterScheduler` every 15 min.

## Security (A2)
- `admin_users/{email}`: `{ email, role, permissions?, active, addedBy, addedAt, lastLoginAt }`
- `admin_sessions/{uid}__{hash(ip+ua)}`: `{ uid, email, ip, userAgent, startedAtMs, lastSeenAtMs }`
- `admin_audit/{id}` (src/admin/audit.js)
- `admin_keys/{name}`: `{ name, lastRotatedAt, rotatedBy }`

## Config, content, notifications (B)
- `remote_config/app`, `remote_config/flags`, `remote_config/paywall` (+ `history` subcollection of prior versions)
- `content/{id}` (+ `content/{id}/versions/{n}`)
- `notification_templates/{id}`, `notification_campaigns/{id}`, `notification_deliveries/{campaignId}__{uid}` `{ campaignId, uid, sentAtMs, delivered, opened, clicked, converted }`
- `engine_tests/{id}`
- `paywall_experiment_stats/{expId}`: current flat counters `v_{variant}_reportedViews|reportedPurchasers`, `measurementVersion: 2`, `measurementStartedAtMs` (+ `seen/{uid}__reportedViews|reportedPurchasers` unique-user markers). Assignment/running state and prior view are checked transactionally. Client money is ignored. Older `v_{variant}_views|purchases|revenueUsd` fields remain unvalidated legacy app events and amounts, never verified receipt revenue.
- Deliveries also carry `runId, status: "pending"|"sent"|"failed", error, sendCount, templateId, {flag}AtMs`; campaign counters are flat `s_targeted|sent|failed|delivered|opened|clicked|converted|skippedQuietHours|skippedFrequencyCap|noToken`
- users/{uid} fields: `lastCampaignAtMs` (frequency cap), `lastOpenedCampaign: { id, atMs }` (conversion attribution); read: `fcmToken` (cleared when invalid), `tzOffsetMinutes` (quiet hours; minutes east of UTC; nobody writes it yet — the app's x-timezone-offset header is the natural source)
- Scheduler: `controlCenterScheduler` (index.js, every 15 min) publishes due content, dispatches campaigns and runs the stuck-job and grant-expiry sweep
