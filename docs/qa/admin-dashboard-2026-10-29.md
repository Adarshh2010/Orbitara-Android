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

## Account totals, support and export pass — 30 October, 13:12 UTC

Implemented and locally verified:
- Account payment/report joins follow all document-ID pages, including over 200 records.
  Required account, reveal, diagnostic and timeline read failures return an understandable
  503. They no longer become successful empty histories or a clean diagnosis.
- Recorded lifetime net revenue excludes sandbox/trial records and subtracts production
  refunds. Missing USD amounts or unclassified completed payment events leave the total
  unknown; known amounts and the limitation are explicit. The UI labels payment events,
  production purchase/refund counts, and store fees correctly. Unknown renewal status
  stays unknown. The app Pro badge uses the actual stored account entitlement, and stored
  subscription records are distinguished from a fresh RevenueCat verification.
- Support distinguishes Firebase acceptance, provider rejection, unconfirmed outcomes,
  and actual device acknowledgements. Token age alone is not evidence of invalidity.
  A different report's success cannot erase an unresolved failure, and a free compatibility
  preview cannot stand in for a paid report. Refund/purchase conflicts require verification.
  Unknown checks are counted as inconclusive instead of "No problems found."
- New account export pages discover nested collections, missing document parents, all
  journal versions/chunks, legacy wallet/entitlement records and account-linked server
  records. The dashboard waits for every page before downloading. A failed/interrupted
  page produces no purportedly complete file. Existing JSON export consumers retain the
  readable current-journal view; undecodable raw records remain available with a note.
- Exports carry a permission manifest, observation interval and notes. Structured birth
  fields, JSON-encoded nested fields and raw birth fingerprints are excluded unless
  `users.pii` and explicit inclusion are present. Private Ask records and stored ledger
  answers require `ai.logs.read` and explicit inclusion. Retention is enforced. Auth
  metadata is exported without credentials. Signed cursors expire after 24 hours and
  remain constrained to this account and current permissions. Every page is audited.

Evidence:
- 423 backend tests passed. The new checks cover 625 payments/reports, unknown prices,
  failures in every relevant surface, over 600 wallet entries, all nested journal versions,
  Unicode document IDs across pages, permission narrowing, cursor tampering and ownership.
- 15 browser checks passed (14 subtests plus parent), including a real multi-page download,
  selected private content, an interrupted second page with no download, and inconclusive
  support copy. These continue to use isolated fixtures and actual UI/API handlers.
- Test logs: `backend-tests.log`, `browser-tests.log`, `account-accuracy-tests.log` under
  `build/admin-dashboard-audit/`. Release verification follows below.
- Firestore discovery behavior was checked against the installed SDK and its primary
  [CollectionReference documentation](https://googleapis.dev/nodejs/firestore/latest/CollectionReference.html)
  and [subcollection documentation](https://firebase.google.com/docs/firestore/query-data/get-data).

The entire dashboard is still not declared complete. Combined analytics filters, remaining
bounded list queries, external provider operations, and live authenticated operator flows
still need their full action-level audit. No customer pushes, purchases, entitlement grants,
deletions or paid model calls were generated to create production test evidence.

Release verified at 13:15 UTC:
- API `api-00086-bey`, scheduler `controlcenterscheduler-00025-xud` and maintenance
  `adminmaintenance-00024-fud` are ACTIVE. API health is 200/ok; all six checked hosting
  files match local hashes. Both retention policies remain ACTIVE.
- Five private read endpoints and an export POST reject unauthenticated requests with
  401. The configured backend signing secret is non-empty; no secret value was printed
  or saved in verification artifacts.
- Cloud Logging returned zero API HTTP 5xx records in the inspected 13:14:34–13:23:47 UTC
  window for this revision, without truncation. This is an observation of that interval,
  not proof of every production action.
- Three recent organic Ask records contain questions, returned answers, completed status
  and OpenRouter-reported cost attribution. No question/answer text was printed or copied
  into artifacts. The latest captured provider generation was fetched read-only from
  OpenRouter: HTTP 200, generation ID matched, token counts present, and provider charge
  exactly equalled the stored call charge ($0.001361425). This is one call's charge,
  not a price claim for every reading. Response model alias `openai/gpt-6-luna` and provider
  generation model `openai/gpt-6-luna-20260922` are the identifiers returned by their
  respective provider responses; the provider-detail UI retains those source values.
- Artifacts: `account-live-verification.json`, `account-release-monitoring.json`, and
  `openrouter-live-verification.json` in `build/admin-dashboard-audit/`.
- The actual registered admin router contains 97 endpoints, inventoried in
  `admin-endpoints.json`. This is a scope inventory, not a claim that all 97 have been
  individually verified through an authenticated production operator session.

Source findings from that pass, resolved in the following pass:
- `searchUsers` still stops an unfiltered scan at 2,000 accounts, caps name-prefix matches
  at 50, and returns no search cursor after slicing the first page. Its trial option uses
  a summary function that never returns trial. These filters/list results need genuine
  pagination, trial evidence, and strict signup-date validation.
- Product analytics accepts multiple audience dimensions but uses only the first. The
  current warning is honest; complete combined filtering still needs real evidence/data
  support, preserving historical limitations rather than inventing missing aggregates.

## Search, trial evidence and combined analytics — 30 October, 18:16 UTC

- User search follows all projected account pages, removes the hidden 2,000-account and
  50-name cutoffs, and returns stable cursors for all matches. Email/UID comparisons are
  case-insensitive; names use a case-insensitive prefix. Trial status requires the actual
  account entitlement and a non-expired production trial subscription record. Invalid or
  reversed signup dates, future date bounds, and invalid filter enums are rejected.
- Joint country/version/source/platform daily segments and fixed signup/first-seen cohort
  segments support AND filters on all analytics panels. Legacy marginal totals cannot
  prove intersections, so historical gaps remain explicit. The first organic event creates
  the coverage timestamp. No production events were seeded. Stable event IDs are deduplicated
  transactionally and receipt markers expire after 90 days.
- Financial analytics uses complete RevenueCat receipt pages and audience captured at the
  webhook, never today's user profile or client purchase amounts. Missing historical
  attribution/amount/type evidence stays unknown. Known subsets and period ratios are
  identified; app-reported purchase funnel steps are labelled separately from receipts.
- Delayed dimension choices preserve URL-selected and manually selected filters. Every
  analytics panel receives all selected dimensions and displays coverage notes.
- 430 backend tests and 16 browser checks passed in this release. New cases include 2,105
  accounts, 75 name matches, trial evidence, joint filters, replayed telemetry, immutable
  receipt attribution and delayed UI choices. A timing-dependent AI hedge test now uses
  deterministic response control instead of relying on OS scheduling.
- API `api-00087-hop`, scheduler `controlcenterscheduler-00026-xiv` and maintenance
  `adminmaintenance-00025-vab` were ACTIVE. Six hosted files matched local hashes; health
  returned 200/ok and private reads returned 401 without sign-in. Actual production queries
  for joint/cohort/trial filters were accepted; no recorded joint/cohort/trial rows existed
  at the initial check. `event_receipts.expireAt` became ACTIVE at the authoritative recheck.
- The 18:09:35–18:16:53 UTC monitoring window contained one API 503. A nearby provider log
  identified an upstream Prokerala HTTP 400 for the planet-position request. No request
  body or birth data was copied into evidence. The rejection's underlying payload cause
  remains unverified; this is not a zero-error release claim.
- Evidence under `build/admin-dashboard-audit/`: `audience-deployment.log`,
  `audience-live-verification.json`, `audience-live-query-checks.json`,
  `audience-release-monitoring.json`, and `audience-release-errors.json`.

## Remaining actions and experiment accuracy — 30 October

- Successful isolated HTTP execution is now recorded for all 97 registered admin endpoints.
  Added meaningful persistence/state tests for template edits, campaign edits, draft
  experiment changes and stopping, RevenueCat links, security configuration and immutable
  journal version reads. Endpoint execution coverage is not production operator proof.
- Experiment results previously counted client amounts as revenue and accepted invented
  variant assignments or purchases without a view. New behavior verifies the actual
  running assignment transactionally, requires a prior view for a reported purchaser and
  deduplicates both counters. Client money is ignored. New counters remain separate from
  the unvalidated legacy counters and amounts.
- The UI explicitly calls this app-reported behavior, marks experiment receipt revenue
  unavailable, and shows legacy data separately. Exploratory comparisons require valid
  counts and expected cells of at least five, apply a Bonferroni correction, and display
  adjusted p-values. The highest observed rate is not called a confirmed winner or a
  probability of winning. Receipt revenue remains available in Payments and Revenue.
- Variant percentages are normalized from actual weights. The form prevents unsupported
  variant counts and duplicate IDs after removing/adding variants, and stopped experiments
  no longer display a Start action that the backend rejects.
- Local verification: 434 backend tests and 17 browser checks passed; `git diff --check`
  passed. Evidence: `backend-tests.log`, `browser-tests.log`, `action-accuracy-tests.log`
  and `admin-route-coverage.json` in the audit artifact directory. Release follows below.
- Native Chrome inspection was retried through the supported computer-use API. The correct
  live admin tab was found and refreshed, but its content remained absent from AX and the
  screenshot was blank. No owner token was copied or impersonated. Authenticated production
  operator verification therefore remains unverified.

The broader A–Z audit remains open: some bounded list/history queries and config-read
fallbacks still need failure/coverage review, and consequential external actions have only
isolated-provider tests rather than real customer mutations. No production test sends,
purchases, account deletions, entitlement grants or paid model calls were made for QA.

Release verified at 18:33 UTC:
- API `api-00088-xek`, scheduler `controlcenterscheduler-00027-vif` and maintenance
  `adminmaintenance-00026-gug` are ACTIVE. Hosting completed successfully; all seven
  checked files, including the corrected paywall experiment page, match local hashes.
  API health is 200/ok. Five private read endpoints return 401 without sign-in, and all
  three retention policies are ACTIVE.
- Cloud Logging returned zero API HTTP 5xx records in the short inspected window
  18:32:25–18:33:30 UTC, without pagination truncation. This observation does not resolve
  the earlier provider HTTP 400 or prove all production actions.
- Evidence: `action-deployment.log`, `action-live-verification.json` and
  `action-release-monitoring.json` in `build/admin-dashboard-audit/`.

## Complete lists and visible read failures — 30 October, 18:43 UTC

- Admin app settings, feature flags and paywalls no longer return a cached/default object
  when a fresh read fails. They return a retryable 503, so the UI cannot present an editable
  fallback as the current configuration. App-facing cached availability behavior is kept.
  App-setting edits merge and revalidate against the transaction's current state rather
  than overwriting another edit with an earlier snapshot.
- Content search scans every document page, sorts ties by ID, and the browser now exposes
  Previous/Next controls. Notification templates/campaigns and delivery analytics remove
  their hidden scan cutoffs. A later failed analytics page returns an error without totals.
  Complete content and journal history follows stable metadata-only pages rather than
  silently stopping after 50 versions. Public published-content reads reach matching
  locales beyond the former arbitrary 300-document cutoff.
- Product totals now come from complete production receipt pages, with exact timestamp
  bounds. Trial/test events are excluded. Gross, recorded refunds and gross-less-refunds
  are distinguished from a store payout; missing prices and unclassified charge events
  leave the affected amount/count unknown, with known subtotals separately available.
  Explicit null prices remain null during webhook normalization. Unknown renewal intent
  now displays Unknown rather than No in the subscription list.
- AI monitoring reads complete prompt-version history and the newest 25 failures within
  the selected range. An unavailable auxiliary query returns an error instead of a false
  "no failures" result. Notification purchase conversions are explicitly app-reported;
  their rate uses opened recipients, and Firebase acceptance is distinguished from a
  device acknowledgement. Published-content edits no longer say "Save draft" while
  changing live copy, and a role without publish permission sees the live item read-only.
- Evidence: all 442 backend tests and 20 browser checks passed; `git diff --check` passed.
  The eight new backend cases cover 2,055 content items, 1,125 campaigns, 625 templates,
  625 revisions per history, 5,125 refunds, later-page failures, warm-cache failures,
  concurrent config edits, range-bound AI failures and published locale filtering.
  Browser cases cover content paging/search reset, unknown receipt amounts, an unavailable
  configuration with no editable form and successful retry, and actual published edits.
- Read-only production query checks accepted all five new query shapes with HTTP 200.
  Metadata-history checks use nonexistent nonreserved parents and returned no documents;
  this proves query acceptance, not a real customer's history. The initial check used a
  reserved parent ID and was corrected. No production records were created for QA.
  Evidence: `list-accuracy-tests.log`, `list-live-query-checks.json`, `backend-tests.log`
  and `browser-tests.log` under `build/admin-dashboard-audit/`.

The full audit is still open. Next source-level checks include bounded subscription and
security-session reads, partial revocation outcomes, configuration action concurrency,
and confirming that each remote control is actually consumed by the mobile app. Live
authenticated operator verification and the earlier rejected provider request also remain
unverified. No emulator was launched.

Release verification and follow-up, 31 October:
- The completed list pass is live: API `api-00089-vod`, scheduler
  `controlcenterscheduler-00028-wiw`, maintenance `adminmaintenance-00027-nol`, all ACTIVE.
  All 12 inspected hosted files match local hashes, health is 200/ok, private reads return
  401 without authentication and all three retention policies are ACTIVE. Evidence:
  `list-deployment.log`, `list-live-verification.json`, `list-verification.log`.
- The monitoring window extends from 30 October 18:46:15 UTC to 31 October 16:49:23 UTC;
  it is not a short zero-error check. There were 13 API HTTP 503 requests, all on
  `/astrology/planet-position`, each associated with a Prokerala HTTP 400 log. No dashboard
  route failures appeared in this returned set. This does not prove every dashboard flow.
  Evidence: `list-release-monitoring.json` and `list-release-errors.json`, with request
  query strings, bodies, birth data and identities omitted.
- Gross/null-price semantics were checked against RevenueCat's primary documentation:
  [webhook fields](https://www.revenuecat.com/docs/integrations/webhooks/event-types-and-fields)
  and [taxes/commissions](https://www.revenuecat.com/docs/dashboard-and-metrics/taxes-and-commissions).

## Provider contract repair — 31 October

The production rejection investigation found two concrete source/contract mismatches:
- Android's proxy bodies omit `ayanamsa` for both planet positions and matching. Its
  direct-provider path supplies `ayanamsa=1`; the backend previously passed the omission
  through. Prokerala's [official OpenAPI schema](https://api.prokerala.com/spec/astrology.v2.yaml),
  linked by its [API reference](https://api.prokerala.com/docs), requires this parameter
  and identifies 1 as Lahiri, with 3/5/45 as its other supported choices.
- Android sends `girlCoordinates`, `girlDob`, `boyCoordinates`, `boyDob`. The proxy
  previously forwarded those names, while Prokerala requires `girl_coordinates`,
  `girl_dob`, `boy_coordinates`, `boy_dob`.

The proxy now supplies the canonical Lahiri default and maps the installed app's fields
to the required provider names. Explicit supported choices remain valid; unsupported or
ambiguous inputs are rejected. Explicit and omitted Lahiri requests share a cache key.
The calculation formula/convention has not changed; this repairs delivery of the existing
convention. Old APKs benefit from the server correction. No paid provider request or
synthetic production chart was generated for verification.

64 focused HTTP/security/contract tests passed. The actual installed-app payloads now
run through the real Express handler to a strict fixture that rejects missing/wrong
provider parameters, rather than the prior always-success fixture. They verify actual
returned payloads, canonical cache reuse, both naming forms and rejection of conflicting
or unsupported inputs. Full-suite/release evidence follows below. An organic successful
provider response after release remains necessary to close production verification.

Full verification before the provider release:
- The initial fully parallel suite had three simultaneous local request timeouts (report
  cancellation, user unblock and App Check), each around 42 seconds. The provider-specific
  tests passed. Those three files then passed all 63 tests without a code/test change.
- The full suite passed all 443 tests using `node --test --test-concurrency=2
  'src/**/*.test.js'` (13.96 seconds). No timeout was relaxed and no case was skipped.
  The machine also had an unrelated Xcode build active; resource contention is a possible
  contributor, not a proven root cause. Logs retain both the initial failure and rechecks:
  `backend-tests.log`, `provider-recheck-tests.log`, `provider-full-tests.log`.
- `provider-build-manifest.json` captures SHA256 values for 83 runtime/dependency files
  without reading/saving environment or secret files. `git diff --check` passed. The
  earlier 20 browser checks still cover the unchanged dashboard release.

Provider release verified at 17:13 UTC on 31 October:
- API `api-00090-cec` is ACTIVE; health is 200/ok. The unchanged scheduler and maintenance
  functions remain ACTIVE. All 12 checked hosting files match local hashes, five private
  reads refuse unauthenticated access, and the three retention policies remain ACTIVE.
- Monitoring from 17:07:25 to 17:13:02 UTC returned zero API HTTP 5xx records without
  truncation. It also returned zero successful organic planet-position requests and zero
  new provider cache records. Consequently live provider success remains unverified; no
  paid synthetic call was made. An initial monitoring API read failed and the read-only
  queries were retried successfully; no missing response was interpreted as zero.
- Evidence: `provider-deployment.log`, `provider-live-verification.json`,
  `provider-release-monitoring.json` and the runtime source manifest in the audit directory.
- A supported native-browser recheck reported that the Mac is locked and automatic unlock
  failed. The user has been asked to unlock it and leave the owner dashboard signed in.
  Signed-in operator checks cannot proceed until then. Other audit work remains available,
  so this is not a declaration that the whole goal is blocked or complete.

Mobile-control audit evidence (read only so far): `PaywallOverride` does not parse product
order, price display, trial copy or enabled state. Pro reads only the headline/subtitle
snapshot; its current content ignores subtitle and the supplied benefit list. The other
paid report/credit surfaces are independent implementations. No mobile request to the
admin's `/content/published` endpoint was found. These are concrete remaining integration
gaps, not proof that saving the backend config controls those app surfaces. The Android
CLI skill and official Compose state documentation have been read; no emulator or device
was launched during these checks.

## Security action outcomes — 31 October

- Administrator and session history reads follow every document page. Session history
  includes older records without a last-seen field and is labelled Recorded sessions,
  rather than asserting that each observation is a currently valid token.
- Deactivation looks up the Firebase account by email, so it can revoke tokens even if
  the browser never completed a session ping. Dashboard access is disabled before sign-out
  attempts. Failed Auth calls are counted explicitly, and device records are marked only
  after successful token revocation or confirmation that the Auth account no longer exists.
- Responses distinguish account-wide revocation, session-history lookup/update, and
  outcome-audit failures. Partial results remain partial, with retry actions available.
  An interrupted deactivation retains a pending outcome rather than an earlier success.
  Requested and completed/partial actions have separate append-only audit entries.
- UI copy describes the real 30-second role-cache window and explains that Firebase
  token revocation affects app and dashboard devices for the same account. It never
  reports all sessions revoked after a failed Auth operation.
- 13 focused security/report tests passed, including 625 administrators, 626 session
  observations, sign-out without a prior ping, failed Auth followed by retry, an unavailable
  history, failed markers, failed outcome auditing, and rejection of an old fixture token.
  Evidence: `build/admin-dashboard-audit/security-accuracy-tests.log`.
- Firebase semantics were checked against its primary [session-management](https://firebase.google.com/docs/auth/admin/manage-sessions)
  and [user-management](https://firebase.google.com/docs/auth/admin/manage-users) documentation.
  No production administrator was deactivated and no production token was revoked for QA.
- After the user unlocked the Mac, owner reauthentication completed through the normal
  Google popup and the live user-prefix search returned one matching row and "1 total".
  No owner credentials or tokens were copied. Other live flows are not claimed verified.

The user then requested stopping the checks and confirming the work from our side. Live
checking stops here; the tested security change is being saved/published. The broader
audit is paused with subscription/revenue edge cases and mobile remote-control integration
still unfinished. No emulator was run. This is not a claim of full A–Z audit completion.
