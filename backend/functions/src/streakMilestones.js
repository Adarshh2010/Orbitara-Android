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
 * @typedef {{kind: 'credits', credits: number}} CreditReward
 * @typedef {{kind: 'report'}} ReportReward
 */

/**
 * The reward for reaching `day`, or null if `day` is not a milestone.
 *
 * Returns a reward *shape* rather than a credit count because day 30 does not pay in
 * credits. It grants one compatibility report — one of exactly two ways to obtain one,
 * the other being a $9.99 one-time purchase. Thirty consecutive days is genuinely
 * scarce, which is what makes it a fair second price rather than a giveaway, and it
 * gives the free tier a real destination that is not "buy something".
 *
 * Day 30 pays the report INSTEAD OF the 300 credits it used to pay, not in addition.
 * Paying both would make the milestone worth strictly more than the SKU it substitutes
 * for — the same mistake that bundling reports into Pro made, and the reason that
 * bundle was removed (see the note in `constants.js`).
 *
 * @param {number} day
 * @returns {CreditReward | ReportReward | null}
 */
function getStreakMilestoneReward(day) {
  if (!Number.isInteger(day) || day < 1) return null;
  if (day === 3) return { kind: 'credits', credits: 50 };
  if (day === 7) return { kind: 'credits', credits: 100 };
  if (day === 14) return { kind: 'credits', credits: 150 };
  if (day === 30) return { kind: 'report' };
  if (day === 50) return { kind: 'credits', credits: 500 };
  if (day === 75) return { kind: 'credits', credits: 750 };
  if (day === 100) return { kind: 'credits', credits: 1000 };
  if (day === 365) return { kind: 'credits', credits: 3000 };

  // Recurring milestones past day 50: every 25 days below 100, every 50 above it,
  // with the century marks paying the larger amount.
  if (day > 50) {
    if (day < 100 && day % 25 === 0) return { kind: 'credits', credits: 250 };
    if (day >= 100 && day % 50 === 0) {
      return { kind: 'credits', credits: (day % 100 === 0) ? 1000 : 250 };
    }
  }
  return null;
}

module.exports = { getStreakMilestoneReward };
