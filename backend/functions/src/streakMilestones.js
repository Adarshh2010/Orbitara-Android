/**
 * Streak milestone rewards — the server's authoritative table.
 *
 * This lives in its own module for one reason: `securityAndMilestones.test.js` used
 * to open with the comment "Extract getStreakMilestoneCredits logic from index.js"
 * followed by a hand-copied duplicate of the table, because `index.js` is a Functions
 * entry point and requiring it from a test boots Express and firebase-admin. The test
 * therefore asserted against its own copy. When the day-30 reward changed from 300
 * credits to a compatibility report, all 49 tests stayed green and the suite reported
 * a reward the server no longer paid. A test that cannot fail when the code changes is
 * worse than no test, because it is counted as coverage.
 *
 * Anything the client is told about a milestone must be derived from here.
 * `StreakManager.milestonesFor(day)` on the client mirrors this table for display; the
 * client's copy is advisory and the endpoint recomputes from this module, so a
 * tampered request cannot dictate its own reward.
 */

/**
 * @typedef {{kind: 'questions', questions: number, credits: number}} QuestionReward
 * @typedef {{kind: 'report'}} ReportReward
 */

/**
 * The reward for reaching `day`, or null if `day` is not a milestone.
 *
 * Returns a reward *shape* rather than a raw count because day 30 does not pay in
 * questions. It grants one compatibility report — one of exactly two ways to obtain one,
 * the other being a $9.99 one-time purchase.
 *
 * Day 30 pays the report INSTEAD OF questions, not in addition.
 *
 * @param {number} day
 * @returns {QuestionReward | ReportReward | null}
 */
function getStreakMilestoneReward(day) {
  if (!Number.isInteger(day) || day < 1) return null;
  if (day === 3) return { kind: 'questions', questions: 1, credits: 1 };
  if (day === 7) return { kind: 'questions', questions: 3, credits: 3 };
  if (day === 14) return { kind: 'questions', questions: 5, credits: 5 };
  if (day === 30) return { kind: 'report' };
  if (day === 50) return { kind: 'questions', questions: 15, credits: 15 };
  if (day === 75) return { kind: 'questions', questions: 25, credits: 25 };
  if (day === 100) return { kind: 'questions', questions: 35, credits: 35 };
  if (day === 365) return { kind: 'questions', questions: 100, credits: 100 };

  // Recurring milestones past day 50: every 25 days below 100, every 50 above it,
  // with the century marks paying the larger amount (matching StreakManager.kt).
  if (day > 50) {
    if (day < 100 && day % 25 === 0) return { kind: 'questions', questions: 8, credits: 8 };
    if (day >= 100 && day % 50 === 0) {
      const q = (day % 100 === 0) ? 35 : 8;
      return { kind: 'questions', questions: q, credits: q };
    }
  }
  return null;
}

module.exports = { getStreakMilestoneReward };
