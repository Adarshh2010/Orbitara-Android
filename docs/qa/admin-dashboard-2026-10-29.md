# Admin dashboard audit — 29 October 2026

Objective: every dashboard function must use genuine data, behave correctly, and explain
its coverage and outcomes. This audit remains open until the entire scope is verified.

## Verified production incident

Read the campaign's stored counters through the existing authenticated Firebase CLI client.
The campaign named “Something mysterious going on” targeted 78 accounts, skipped 54 with
no FCM token and 24 in local quiet hours, and had no Firebase sends. The stored lifecycle
status was incorrectly `sent`. No campaign was resent or changed to bypass quiet hours.

New completed runs with zero accepts become `not_sent` (or `failed` if Firebase rejected
the attempts). Legacy records are corrected in the API response without resending them.
The page shows individual skip counts, acceptance versus device delivery, eligible-audience
preview, and a safe copy-to-new-draft action. Immediate quiet-hour skips are not deferred;
this is explained before an operator chooses a later schedule.

## New Ask records

Authenticated Owner/Super Admin users can open Ask logs & costs. Questions and returned
answers come from the actual Ask handler. Per-call generation IDs, returned model, token
usage and `usage.cost` come from the actual OpenRouter response. The provider record can
be checked through its generation endpoint. The page separates confirmed charges,
budget estimates and missing usage. It also explains the backend's reference plan/pack
prices and model rates. No historical text is fabricated.

Capture is idempotent, cannot fail the paid answer, expires after 30 days, and participates
in account erasure. Firestore access is server-only and sensitive reads are audited.
Privacy copy describes the operational records separately from device/crash logs.

## Other corrected findings

- Non-JSON, HTML fallback, null and empty successful API responses are errors.
- The newest load for a container wins even when an older filter call finishes later.
- Impossible dates and wholly future ranges return an error.
- Failed monitoring reads remain Unknown; overall health does not become Healthy from a
  working database while other service coverage is unknown.
- Failed-payment alerts open the correct tab; API request success is not labelled uptime.
- Analytics surfaces its backend's single-dimension and retention-filter limitations,
  first-time step ratios, proxy installs, sampling and all-audience breakdown scope.
- Campaign lists expose pagination instead of silently showing only their first page.

## Verification scope

- Existing backend baseline: 395 passing tests before edits.
- Current backend suite includes route, auth/permission, entitlement, billing, report,
  content, campaign, experiment, security, telemetry and account-erasure integration tests.
- Browser suite serves actual dashboard modules against actual Express handlers, using
  isolated Auth/Firestore/provider fixtures. It covers 33 page/tab routes, question-detail
  reading, bad API responses, load races, real flag form submission, notification outcome
  details, and 320/768/1440 px layouts. These are test fixtures, not production counts.
- No Android emulator is used. No live customer purchase, grant, deletion, campaign send,
  or AI request is performed for testing.

## Remaining completion evidence

The broad goal is not yet proven. Continue checking complete action coverage beyond
page-load smoke tests, list-query limits at production scale, combined analytics filtering,
and live authenticated operator flows. Record the deployed revisions, TTL/rules activation,
post-deploy API/hosting checks and monitoring outcome below. Passing fixture tests alone
does not establish that every external provider integration works in production.

## Deployment / rollback

Deployment completed successfully on 29 October 2026:
- API: ACTIVE, revision `api-00080-yiy`.
- Scheduler: ACTIVE, revision `controlcenterscheduler-00020-bad`.
- Maintenance: ACTIVE, revision `adminmaintenance-00019-jeg`.
- Hosting released; fetched API client, UI, router, Ask logs page, notifications page and
  privacy document exactly match the local file hashes.
- The function's `/health` returns 200 with `status:ok`. Admin identity, private Ask logs,
  and campaign endpoints return 401 without sign-in.
- Production request logs reported zero HTTP 5xx responses in the inspected 15-minute
  window beginning 17:56 UTC. That window includes time before deployment; it is not
  a claim of 15 minutes' exposure for the new revision.
- Rules compiled and were released. The Ask-log TTL policy was accepted and was still
  CREATING at the first post-deploy check; a subsequent authoritative Firestore Admin
  read confirmed ACTIVE. API age filtering is independently enforced. No fresh Ask record
  had arrived at that check, and none was fabricated for the live environment.
- Final local verification: 407 backend tests and 8 browser checks passed. Browser smoke
  coverage includes 33 page/tab routes. Actual UI viewing through the owner's Chrome
  session was unavailable when the computer-use service failed; live authenticated UI
  verification remains open. No fresh production Ask question was generated for testing.

Deploy API, Control Center scheduler and admin maintenance together because they share
notification and erasure logic; deploy admin hosting, rules and indexes. No record rewrite
or bulk send is needed. If API errors rise or any existing user route fails, restore the
previous Cloud Run revision and hosting release; Ask capture can be disabled independently
with `ASK_LOGS_DISABLED=true`. Existing aggregate data remains readable.

## Report and action-control pass — 30 October

Implemented and locally verified:
- Retry actually executes the server generator. Validated owned-report facts are retained
  separately in server-only `report_sources` for 30 days, with account erasure, unindexed
  facts, TTL, and read-time expiry. No raw facts are exposed through job summaries. The
  privacy document describes this retention. Legacy/expired inputs explicitly return 409
  and the UI explains why; no historical inputs or queued work are invented.
- Regeneration replaces prose only after success. Failed replacements preserve the old
  report. Each successful report has a new revision; the Android cached-only request never
  generates or consumes an allowance. Online saved-report opens check for replacements
  with a bounded request; offline opens use the local file. This requires the updated
  Android build. Older installed versions and exported PDFs do not update automatically.
- Transactional attempt IDs prevent duplicate concurrent generation and late completion
  overwriting newer attempts. Cancellation polls the job every three seconds, aborts
  provider fetches, and guards cache writes. Tests cancel a real handler's in-flight
  provider-wire fixture and verify no prose is published and no delivered state appears.
  Already incurred provider charges cannot be undone. Support reruns refuse to start
  model work if their tracking record cannot be written.
- The stuck sweep rereads jobs transactionally before changing them. Report health counts
  actual generated/delivered states as success, avoiding double subtraction of stuck
  failures. Its stuck link matches the list filter. Ranges over 10,000 jobs explicitly
  show partial latest-job results, rather than exact-looking full totals.
- Shared report/payment/audit date filters reject impossible, reversed, and entirely future
  dates with 400. Invalid report statuses no longer silently return every report.
- One-off campaigns clearly use browser-local input converted to a single UTC instant.
  Recipient-timezone selection is shown for daily schedules. Test-send includes the chosen
  deep link. Notification title input matches the server's 65-character limit.

Evidence:
- 415 backend tests passed, including real report rerun/revision/retention/erasure,
  cancellation, duplicate-attempt, date-validation, and large-range checks.
- 12 browser checks passed (11 subtests plus parent), covering 33 page/tab routes and
  actual draft scheduling, missing-device test-send errors, regeneration, content
  creation/publish/unpublish, config saves, and block/unblock with denied app access.
  The browser runs only against isolated fixtures and real application handlers.
- Both Android cache-refresh tests passed under Robolectric, and `assembleDebug` passed.
  New APK: `app/build/outputs/apk/debug/app-debug.apk`. No emulator or device was launched.
- Logs: `build/admin-dashboard-audit/{backend-tests,browser-tests,report-control-tests,
  android-report-verification,report-deployment}.log`.

Release verification on 30 October at 06:14 UTC:
- Deploy completed: API `api-00082-fuz`, scheduler `controlcenterscheduler-00021-gic`,
  maintenance `adminmaintenance-00020-sib`, all ACTIVE.
- Direct API health returned 200/ok. Released reports, report-health, notifications,
  Ask logs, and privacy files match local SHA256 hashes. Four private admin endpoints
  reject unauthenticated requests with 401.
- Ask-log TTL is ACTIVE. New report-source TTL was still CREATING at the initial check;
  an authoritative recheck at 06:15:59 UTC confirmed ACTIVE. Source reads independently
  refuse expired inputs.
- No production Ask records had arrived at this check; no synthetic entries or paid
  customer requests were generated. Provider prompt/cost capture remains locally
  tested, with live organic-record verification still outstanding.
- Evidence: `build/admin-dashboard-audit/report-live-verification.json`.
- Cloud Logging returned zero HTTP 5xx records for `api-00082-fuz` in the inspected
  06:11:34–06:15:21 UTC interval, with no truncated page. This is a short post-release
  observation, not proof of all production flows. Evidence: `report-release-monitoring.json`.

## Further concrete findings to resolve

The entire dashboard is still not declared complete:
- `routes/users.js:userDetail` silently changes failed payment/report/ledger/profile reads
  into empty arrays or missing state. It also limits payment/report joins to 200 records
  without a completeness label, so lifetime revenue and generated-report counts can be
  understated. Change these to genuine totals or explicit unavailable/partial states.
- `routes/support.js` uses `safeGet` to replace failed reads with empty lists. Its diagnostic
  functions can then pronounce no failures or delivered notifications from missing evidence.
  Preserve read failures and distinguish Firebase acceptance from device delivery evidence.
- `routes/users.js:exportUser` silently omits read failures, caps many collections at 500,
  and does not yet include new Ask records or retry-source records. Its "everything" claim
  needs a full, permission-aware export, with sensitive-content permissions preserved and
  no successful export silently missing records.
- Combined analytics filters, the remaining bounded queries, external provider operations,
  and live authenticated operator flows still need their full action-level audit.
