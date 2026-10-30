/**
 * System health (API.md "System health", permission system.read).
 *
 * Thresholds live in src/telemetry/health.js. Availability ("uptimePct") is the share of
 * API requests over the last 24 h that did not end in a 5xx — the server cannot observe
 * its own downtime, so this measures what callers experienced while it was reachable.
 * The OpenAI public status page is fetched (3 s timeout, cached 60 s) as a hint about the
 * upstream of OpenRouter's GPT models; any failure there is "unknown", never an error.
 */

const { getFirestore } = require('firebase-admin/firestore');
const R = require('../../telemetry/readers');
const H = require('../../telemetry/health');
const { dateId, num, round } = require('../../telemetry/util');

const STATUS_URL = 'https://status.openai.com/api/v2/status.json';
const STATUS_CACHE_MS = 60 * 1000;
let statusCache = { at: 0, value: null };

/** OpenAI's public status page indicator → Health. Never throws. */
async function openAiStatus(now = Date.now()) {
  if (statusCache.value && now - statusCache.at < STATUS_CACHE_MS) return statusCache.value;
  let value;
  try {
    const res = await fetch(STATUS_URL, { signal: AbortSignal.timeout(3000) });
    if (!res.ok) throw new Error(`status ${res.status}`);
    const data = await res.json();
    const indicator = data && data.status && data.status.indicator;
    const description = (data && data.status && data.status.description) || 'No description';
    const state = { none: 'healthy', minor: 'warning', major: 'critical', critical: 'critical', maintenance: 'warning' }[indicator] || 'unknown';
    value = H.health(state, `status.openai.com: ${description}`);
  } catch (_) {
    value = H.health('unknown', 'status.openai.com unreachable');
  }
  statusCache = { at: now, value };
  return value;
}

function providerHealth(name, stats) {
  if (!stats || !stats.calls) return { name, health: H.health('unknown', 'No calls in the last hour') };
  const h = H.rateState(stats.failures, stats.calls, H.THRESHOLDS.aiFailureRate, 'calls failed');
  return { name, health: h };
}

async function timedRead(db) {
  const started = Date.now();
  try {
    await db.collection('ops_minute').limit(1).get();
    return Date.now() - started;
  } catch (_) {
    return null;
  }
}

function register(router, kit) {
  const { requirePermission, safe } = kit;

  router.get('/system', requirePermission('system.read'), safe(async (req, res) => {
    const db = getFirestore();
    const now = Date.now();
    const [readLatencyMs, facts, day, aiToday, openai] = await Promise.all([
      timedRead(db),
      H.gatherFacts(now, db),
      R.readOpsMinutes(now - 24 * 3600 * 1000, db),
      db.collection('ai_daily').doc(dateId(now)).get(),
      openAiStatus(now),
    ]);
    const health = H.healthFromFacts(facts);
    const lastHour = R.summarizeMinutes(day.filter((m) => m.minute >= new Date(now - 3600 * 1000).toISOString().slice(0, 16)));
    const daySummary = R.summarizeMinutes(day);

    const backend = {
      uptimePct: daySummary.requests ? round((1 - daySummary.errors / daySummary.requests) * 100, 3) : null,
      errorRatePct: lastHour.requests ? round(lastHour.errorRate * 100, 2) : null,
      latencyP50Ms: lastHour.p50,
      latencyP95Ms: lastHour.p95,
      requestsLast24h: daySummary.requests,
      health: health.api,
    };
    const database = { readLatencyMs, health: H.dbHealth(readLatencyMs) };

    const ai = {
      errorRatePct: facts.ai.total ? round((facts.ai.failures / facts.ai.total) * 100, 2) : null,
      costTodayUsd: aiToday.exists ? round(num(aiToday.data().costUsd), 4) : null,
      providers: [
        providerHealth('OpenRouter', facts.ai.byProvider.openrouter),
        providerHealth('Gemini', facts.ai.byProvider.gemini),
        { name: 'OpenAI (status page)', health: openai },
      ],
      health: health.ai,
    };

    const webhookConfigured = Boolean(process.env.REVENUECAT_WEBHOOK_SECRET);
    let revenuecat;
    if (!webhookConfigured) revenuecat = H.health('critical', 'REVENUECAT_WEBHOOK_SECRET is not configured');
    else if (!facts.payments.connected) revenuecat = H.health('unknown', 'Webhook configured; no events received yet');
    else if (facts.payments.lastEventAtMs) revenuecat = H.health('healthy', `Last event ${new Date(facts.payments.lastEventAtMs).toISOString()}`);
    else revenuecat = H.health('warning', 'No webhook events in the last 24 h');
    const payments = {
      revenuecat,
      store: H.health('unknown', 'No store API connected (Google Play status is not monitored).'),
      failedLast24h: facts.payments.connected ? facts.payments.failed24h : null,
      health: H.worst([health.payments, revenuecat]),
    };

    const reports = {
      queueLength: facts.reports.connected ? facts.reports.queued : null,
      generating: facts.reports.connected ? facts.reports.generating : null,
      failedLast24h: facts.reports.connected ? facts.reports.failed24h : null,
      stuck: facts.reports.connected ? facts.reports.stuck : null,
      stuckThresholdMin: H.THRESHOLDS.reportStuck.stuckAfterMin,
      health: health.reports,
    };

    const notifications = {
      fcm: health.fcm,
      deliveryFailuresLast24h: facts.fcm.connected ? facts.fcm.sent24h - facts.fcm.delivered24h : null,
      health: health.fcm,
    };

    const overall = H.worst([backend.health, database.health, ai.health, payments.health, reports.health, notifications.health]);
    return res.json({
      overall,
      sections: { backend, database, ai, payments, reports, notifications },
      thresholds: H.THRESHOLDS,
      checkedAt: new Date(now).toISOString(),
    });
  }));
}

function _resetStatusCache() {
  statusCache = { at: 0, value: null };
}

module.exports = { register, openAiStatus, _resetStatusCache };
