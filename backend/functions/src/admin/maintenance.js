/**
 * Control Center housekeeping, run every 15 minutes inside the `controlCenterScheduler` scheduled
 * function (index.js): report jobs stuck in "generating" are marked failed/stuck, and
 * manual grants past their expiry are revoked. Each task runs even if the other fails.
 */

const reportJobService = require('../services/reportJobService');
const manualGrantService = require('../services/manualGrantService');

async function runAdminMaintenance(now = Date.now()) {
  const result = { stuckJobs: null, expiredGrants: null, errors: [] };
  try {
    result.stuckJobs = (await reportJobService.sweepStuckJobs(now)).marked;
  } catch (error) {
    result.errors.push(`stuck jobs: ${error.message}`);
  }
  try {
    result.expiredGrants = (await manualGrantService.sweepExpiredGrants(now)).revoked;
  } catch (error) {
    result.errors.push(`expired grants: ${error.message}`);
  }
  return result;
}

module.exports = { runAdminMaintenance };
