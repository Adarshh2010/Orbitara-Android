/**
 * Telemetry for the Orbitara Control Center (DATA.md, "Telemetry (A1)").
 *
 * How it hooks into the API (src/app.js):
 *   - `requestMetrics` is the first middleware: latency/status/route per request, counted in
 *     memory and flushed to ops_minute at most every 20 s; 5xx to ops_errors.
 *   - `aiContextMiddleware` runs after body parsing: lets every model call made while
 *     serving a request know its route (feature) and caller (uidHash).
 *   - services/aiService.js wraps callOpenRouter (the only model provider) and calls `recordAiCall`.
 *   - `registerEventRoutes` adds POST /events behind the user middleware chain.
 * Set TELEMETRY_DISABLED=true to turn all recording off.
 */

const requestMetrics = require('./requestMetrics');
const aiRecorder = require('./aiRecorder');
const events = require('./events');
const promptVersions = require('./promptVersions');

module.exports = {
  requestMetrics: requestMetrics.requestMetrics,
  flushNow: requestMetrics.flushNow,
  recordError: requestMetrics.recordError,
  recordAiCall: aiRecorder.recordAiCall,
  runWithAiContext: aiRecorder.runWithAiContext,
  aiContextMiddleware: aiRecorder.aiContextMiddleware,
  registerEventRoutes: events.registerEventRoutes,
  versionFor: promptVersions.versionFor,
};
