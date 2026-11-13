/**
 * The Control Center's 15-minute tick (index.js `controlCenterScheduler`): scheduled content
 * goes live, and due push campaigns are planned and sent. Each step is isolated so one
 * failing does not stop the other.
 */

const contentService = require('../services/contentService');
const notificationService = require('../services/notificationService');

async function runControlCenterTick({ budgetMs = 240 * 1000 } = {}) {
  const result = { published: 0, planned: 0, drained: 0, errors: [] };
  try {
    result.published = await contentService.publishDueContent();
  } catch (error) {
    result.errors.push(`content: ${error.message}`);
  }
  try {
    const s = await notificationService.dispatchDueCampaigns({ budgetMs });
    result.planned = s.planned;
    result.drained = s.drained;
  } catch (error) {
    result.errors.push(`campaigns: ${error.message}`);
  }
  return result;
}

module.exports = { runControlCenterTick };
