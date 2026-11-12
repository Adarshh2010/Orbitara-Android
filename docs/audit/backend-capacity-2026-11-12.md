# Backend readiness work — 12 November 2026

Goal: reliable operation for thousands of users, with effective limits, bounded caching,
correct charging, failure recovery, and measured capacity. Status: in progress.

## Changes verified locally

- Config, flags, paywall and anonymous public responses coalesce simultaneous cache misses.
  Cache storage and pending keys are bounded. Clearing a cache fences older reads.
  Admin edits still bypass cached data, and failures keep the strict admin read behavior.
- Prokerala results use a shared Firestore lease plus bounded instance memory. Identical
  requests on different instances share provider work. Failed results are not cached;
  failures release ownership with a five-second cooldown. Crashed workers' leases expire.
  An expired worker cannot overwrite a replacement worker's saved result.
- Chart proxy now has a distributed per-user burst limit of 12/minute, in addition to its
  existing daily quota. Existing Ask/palm/report limits remain separate.
- Failure or exhausted contention retries in the distributed limiter returns 503 and
  Retry-After before paid work starts. It no longer silently grants permission.
- Fixed a rule overlap: the recursive owner-read grant also granted reads on answer_reports,
  despite that collection's explicit deny. The grant now excludes answer_reports.
- Backend tests run four files at once. The original unrestricted run launched enough
  expensive fixture tests to time out one admin request; bounded parallelism passes it.

## Evidence

- Live GET /health: HTTP 200. Recent maintenance and scheduler logs show successful runs.
- Backend suite after all changes: 480/480 pass, including the config concurrency test
  (1,000 readers cause exactly three document reads).
- Firestore rules emulator after fixing the overlap: 16/16 pass. Before: 15/16.
- In-memory tests cover expiry, invalidation during a pending load, retry after failure,
  bounded pending keys, stale-worker fencing, and nearly expired stored cache results.
- Real local Firestore emulator capacity check (provider stubbed):
  - 1,000 distinct users, concurrency 80: all 1,000 checks accepted in 5,830 ms.
  - One account flooded with 40 calls: eight accepted, 32 refused; stored count eight.
  - 1,000 identical chart requests across 20 simulated instances: one provider call,
    all responses valid, 3,395 ms elapsed including real database transactions.

Reproduce from `backend` with Java 21 on PATH:

```sh
firebase emulators:exec --only firestore --project demo-orbitara 'node functions/scripts/capacity-check.cjs'
```

The script refuses a non-local emulator address and cleans its own fixtures. It is a
component capacity check, not an HTTP benchmark or proof of production throughput.

## Remaining completion gates

1. Exercise mixed authenticated HTTP traffic, payload sizes and resource use under sustained
   load, including independent cache keys and slow upstream calls.
2. Verify provider account concurrency/rate allowances and available spend against the
   intended peak; instance slot counts alone do not establish supported user capacity.
3. Review hot-path database fan-out, shared telemetry contention, scheduled job paging,
   request idempotency and wallet recovery against real database contention.
4. Review the existing uncommitted wallet/reporting/security work before including it in
   a deployment. This worktree already had changes in app.js, questionService.js, rules,
   their tests and the lockfile before this review began.
5. Deploy reviewed changes, smoke-test public and authenticated paths, observe latency,
   errors, maintenance and provider responses, and document rollback.
6. Keep App Check/MFA enforcement staged until installed clients/admin enrollment are
   verified. Enabling them blindly can lock out legitimate users.

No production load claim is made from these local measurements. No production deploy
has been performed during this readiness pass.
