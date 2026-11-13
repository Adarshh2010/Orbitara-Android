# Backend cost and 500k-reader scale — 13 November 2026

Commits `204cdf0` (fewer scheduled jobs) and the counter-buffer commit after it. Backend suite:
485/485 pass. Nothing was deployed and no emulator was run (owner's rule).

## 1. What changed and what it does to behaviour

| Change | Behaviour difference readers or admins can notice |
|---|---|
| `adminMaintenance` runs inside `controlCenterScheduler`, every 15 min (was 5 and 10) | Scheduled content and campaigns start up to 15 min late (was 5). Stuck report jobs are flagged within 25 min (was 20). Expired manual grants are revoked within 15 min (was 10). |
| `pruneOldHoroscopes` runs inside the 00:00 UTC `warmDailyHoroscopes` | Old readings are deleted at 00:00 instead of 03:00 UTC. Same cutoff date, so the same documents go. |
| Scheduled jobs 512 → 256 MiB | None. They are network-bound. CPU stays at 1 vCPU, so this saves very little (see section 3). |
| A tick may send a campaign for up to 8 min (was 4); the campaign lease is 9 min (was 3) | Large campaigns send more per tick. The old 3-min lease was shorter than one run, so a manual send could overlap a running one. It no longer can. |
| `api` maxInstances 80 → 200 | None at normal traffic. Unused instances cost nothing. |
| Shared counters buffered (see section 2) | Admin dashboard totals (daily analytics, model calls, Ask totals, campaign delivered/opened, experiment views) appear up to 10 s later. If an instance is killed with no warning, up to 10 s of its counts can be lost (it flushes on the normal SIGTERM shutdown). Money, credits, quotas and question balances are not buffered. |

## 2. Why 500k readers needed the counter buffer

Firestore sustains about **one write per second on a single document**. Before this change, every
`POST /events` updated `analytics_daily/{day_audience}`, `analytics_segments/...`, `cohorts/...`
and `cohort_segments/...` inside the reader's transaction, and read `analytics_meta/segments`.
Every model call wrote `ai_daily/{day}`, every Ask wrote `ask_log_daily/{day}` in a transaction,
every campaign open wrote the campaign document in a transaction, and every experiment view
read and wrote `paywall_experiment_stats/{exp}` in a transaction.

With 500k readers, those few documents would take hundreds of writes a second. The transactions
abort and retry, requests slow down, and slow requests hold instance slots that every other route
shares. So one hot analytics document could slow the whole API.

Now each reader's transaction touches only that reader's documents. Shared totals are summed in
memory and written **once per document per 10 s per instance** (`src/telemetry/counterBuffer.js`).
At 200 instances that is at most 20 writes/s on one document, and usually far fewer.

## 3. Measured capacity (one process, in-memory database)

Real Express app, real middleware, Auth and App Check stubbed, 80 concurrent connections,
8 seconds each, on this Mac:

| Route | Requests/s, one process |
|---|---|
| `GET /horoscope/daily` (served from instance memory) | 6,332 |
| `POST /events` (3 events) | 3,467 |

A Cloud Run vCPU is slower than a Mac core, and the real Firestore SDK and token checks add CPU,
so plan on **about 300 requests/s per instance** (10–20× below the measurement).

**500k readers opening the app within one minute**, about 5 requests each, is about 42,000
requests/s. That needs about 140 instances, which is why the ceiling is now 200.

- Above 100 instances, check the Cloud Run quota for us-central1 (IAM & Admin → Quotas, "max
  instances") and request more if needed.
- From zero, scaling takes 10–30 s, so a sudden spike gets some slow or 429 responses at first.
  The app retries.
- Firestore ramps new traffic gradually ("500/50/5": 500 ops/s, then +50% every 5 min), and its
  soft write limit is about 10,000/s per database. 500k readers in one minute write about 3.5M
  reader-owned documents (event receipts and timeline), so `/events` would queue and some batches
  would be retried later. Readings, Ask and payments do not wait on `/events`.
- 500k in the *same second* is not a realistic target for any backend on this budget.
- Ask and reports are bounded by OpenRouter and Prokerala rate limits and spend, not by this
  backend. Check those accounts before a big launch push.

Reproduce from `backend/functions`: `node scripts/route-throughput.cjs horoscope` (or `events`).
No emulator and no network.

## 4. Cost, before vs after

Prices: Google list prices in us-central1 (Cloud Run request-based billing $0.000024/vCPU-s,
$0.0000025/GiB-s, $0.40 per million requests; free each month: 180k vCPU-s, 360k GiB-s, 2M
requests; Cloud Scheduler $0.10/job/month after 3 free jobs; Firestore regional $0.03/100k reads,
$0.09/100k writes, about double for a multi-region database). ₹ at about 85 per $. These are
estimates: the exact split is in Billing → Reports → group by SKU.

### Now (pre-launch)

| Item | Before | After |
|---|---|---|
| Cloud Scheduler | 5 jobs, 2 billed: $0.20/mo (≈ ₹17) | 3 jobs: $0 |
| Scheduled runs per month | ≈ 13,100 | ≈ 3,000 |
| Scheduled-job compute | ≈ 17k vCPU-s, inside the free 180k: $0 | ≈ 15k vCPU-s (more cold starts, fewer runs): $0 |
| Secret Manager reads | mostly inside the free 10k | ≈ 14k (cold start every tick): ≈ $0.01 |
| Function images (Artifact Registry) | every deploy kept: grows each deploy | kept 1 day, 2 fewer functions |
| **Backend total** | **≈ ₹40–50/mo** (₹18.91 for 1–13 Nov) | **≈ ₹0–10/mo** |

The ₹18.91 was paid from free credit ("Savings"), so the bill was ₹0. The backend stopped because
the billing account was suspended, not because of this cost.

### At 500k daily readers (illustrative)

Assumes 6 API calls, 2 event batches, about 10 reads and 6 own-document writes per reader per day.

| Item | Before | After |
|---|---|---|
| API requests (90M/mo) | ≈ $35 | ≈ $35 |
| API compute | ≈ $100–250 | ≈ $100–250 |
| Firestore reader reads and writes | ≈ $125–250 | ≈ $125–250 |
| Shared-counter writes (30M event batches) | ≈ 120M writes + 30M meta reads: ≈ $115–235 | ≈ 60–80M writes, no meta reads: ≈ $55–145 |
| Scheduler and scheduled jobs | ≈ $0.20 | $0 |
| **Backend total** | **≈ $375–770/mo**, plus contention errors at peak | **≈ $315–680/mo**, no hot-document contention |

Model calls (OpenRouter) and Prokerala are billed separately and are not in these tables.
