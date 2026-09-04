#!/usr/bin/env bash
#
# Everything that can be checked without an Android toolchain, in one command.
#
# ## Why this file exists
#
# Three separate guards had been written and each had to be remembered individually. A guard
# nobody remembers to run is documentation. This is the single entry point, so the release
# checklist can say "run scripts/verify.sh" and mean all of it.
#
# ## What it deliberately does NOT do
#
# It does not compile Kotlin or run the JVM unit tests. Those need an Android SDK and JDK 17,
# and pretending otherwise would make this script fail on a machine where nothing is actually
# wrong — which is the fastest way to teach a team to ignore a red check. The Kotlin side is
# covered by `./gradlew testDebugUnitTest`, which the release checklist lists separately
# because it has a real prerequisite this script cannot satisfy.
#
# Exit code is non-zero if any check fails, so this can gate a commit hook or a CI job.

set -uo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

pass=0
fail=0

run() {
  local name="$1"; shift
  printf '\n\033[1m── %s ──\033[0m\n' "$name"
  if "$@"; then
    printf '\033[32m✓ %s\033[0m\n' "$name"
    pass=$((pass + 1))
  else
    printf '\033[31m✗ %s\033[0m\n' "$name"
    fail=$((fail + 1))
  fi
}

# Backend money paths: margin floors, entitlement lifecycle, model-ladder pricing.
# Run first because it is the check most likely to catch a real regression.
run "backend unit tests" bash -c 'cd backend/functions && npm test --silent'

# BRAND.md §4: no "AI", no "oracle" in anything a user can read, in the app itself.
run "app copy (no banned vocabulary)" node scripts/check_user_facing_copy.js

# Play Console field limits, keyword coverage, and the paired non-human disclosure.
run "store listing (limits + listing rules)" node scripts/check_aso_limits.js

printf '\n\033[1m%s\033[0m\n' "$(printf '─%.0s' {1..60})"
if [ "$fail" -eq 0 ]; then
  printf '\033[32mAll %d checks passed.\033[0m\n' "$pass"
  printf 'Still required before a release: ./gradlew testDebugUnitTest (needs JDK 17 + Android SDK).\n'
  exit 0
fi
printf '\033[31m%d of %d checks failed.\033[0m\n' "$fail" "$((pass + fail))"
exit 1
