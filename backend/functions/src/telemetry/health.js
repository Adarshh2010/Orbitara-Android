/**
 * Health states for the Control Center (overview health tiles, /system, alerts).
 *
 * Thresholds (a rate is only judged on a minimum sample; below it, any failure is a
 * warning and none is healthy, so one failed request at 3 a.m. is not "critical"):
 *
 *   API (last 15 min of ops_minute)       5xx rate  > 2% warning, > 5% critical
 *                                          p95       > 3 s warning, > 8 s critical
 *   AI (ai_calls, last 60 min)            failure   > 5% warning, > 15% critical
 *   Reports (report_jobs, last 24 h)      failed    > 10% warning, > 25% critical;
 *                                          stuck (queued/generating, no update for 15 min)
 *                                          ≥ 1 warning, ≥ 5 critical
 *   Payments (payment_events, last 24 h)  failed / (paid + failed) > 10% warning, > 25% critical
 *   FCM (notification_deliveries, 24 h)   undelivered / sent > 10% warning, > 30% critical
 *   Database (one small read)             > 1 s warning, > 3 s critical
 *
 * "unknown" means the source has no data to judge (not connected, or no traffic).
 */

const { getFirestore } = require('firebase-admin/firestore');
const { readOpsMinutes, summarizeMinutes, readSince } = require('./readers');
const { num, round } = require('./util');

const THRESHOLDS = Object.freeze({
  apiErrorRate: { warning: 0.02, critical: 0.05, minSample: 20 },
  apiP95Ms: { warning: 3000, critical: 8000 },
  aiFailureRate: { warning: 0.05, critical: 0.15, minSample: 10 },
  reportFailureRate: { warning: 0.10, critical: 0.25, minSample: 5 },
  reportStuck: { warning: 1, critical: 5, stuckAfterMin: 15 },
  paymentFailureRate: { warning: 0.10, critical: 0.25, minSample: 5 },
  fcmFailureRate: { warning: 0.10, critical: 0.30, minSample: 20 },
  dbReadMs: { warning: 1000, critical: 3000 },
});

const RANK = { unknown: 0, healthy: 1, warning: 2, critical: 3 };

function health(state, detail) {
  return { state, detail };
}

/** Unknown coverage cannot establish overall health. Known incidents still take priority. */
function worst(list) {
  let out = health('unknown', 'No data');
  for (const h of list) if (h && RANK[h.state] > RANK[out.state]) out = h;
  if (out.state === 'healthy' && list.some((h) => !h || h.state === 'unknown')) return health('unknown', 'Some services have no verified health data; review the individual sections.');
  return out;
}

function pct(x) {
  return `${round(x * 100, 1)}%`;
}

/** Judges a failure rate with a minimum sample. */
function rateState(failures, total, t, what) {
  if (!total) return null;
  const rate = failures / total;
  if (total < t.minSample) {
    return failures
      ? health('warning', `${failures} ${what} out of ${total} (small sample)`)
      : health('healthy', `No ${what} in ${total}`);
  }
  if (rate > t.critical) return health('critical', `${pct(rate)} ${what} (${failures}/${total})`);
  if (rate > t.warning) return health('warning', `${pct(rate)} ${what} (${failures}/${total})`);
  return health('healthy', `${pct(rate)} ${what} (${failures}/${total})`);
}

function apiHealth(s) {
  if (!s || !s.requests) return health('unknown', 'No API traffic in the last 15 minutes');
  const t = THRESHOLDS.apiP95Ms;
  const byRate = rateState(s.errors, s.requests, THRESHOLDS.apiErrorRate, 'server errors');
  let byLatency = health('healthy', `p95 ${s.p95} ms`);
  if (s.p95 != null && s.p95 > t.critical) byLatency = health('critical', `p95 latency ${s.p95} ms`);
  else if (s.p95 != null && s.p95 > t.warning) byLatency = health('warning', `p95 latency ${s.p95} ms`);
  return RANK[byLatency.state] > RANK[byRate.state] ? byLatency : byRate;
}

function aiHealth(calls) {
  if (!calls.length) return health('unknown', 'No AI calls in the last hour');
  const failures = calls.filter((c) => c.ok !== true).length;
  return rateState(failures, calls.length, THRESHOLDS.aiFailureRate, 'AI calls failed');
}

function reportsHealth(r) {
  if (!r.connected) return health('unknown', 'No report jobs recorded yet');
  const t = THRESHOLDS.reportStuck;
  let byStuck = null;
  if (r.stuck >= t.critical) byStuck = health('critical', `${r.stuck} reports stuck for over ${t.stuckAfterMin} min`);
  else if (r.stuck >= t.warning) byStuck = health('warning', `${r.stuck} report(s) stuck for over ${t.stuckAfterMin} min`);
  const byRate = rateState(r.failed24h, r.total24h, THRESHOLDS.reportFailureRate, 'reports failed in 24 h')
    || health('healthy', 'No report jobs in the last 24 h');
  return byStuck && RANK[byStuck.state] > RANK[byRate.state] ? byStuck : byRate;
}

function paymentsHealth(p) {
  if (!p.connected) return health('unknown', 'Payment webhook not connected (no payment events yet)');
  const total = p.paid24h + p.failed24h;
  return rateState(p.failed24h, total, THRESHOLDS.paymentFailureRate, 'payments failed in 24 h')
    || health('healthy', 'No payment attempts in the last 24 h');
}

function fcmHealth(f) {
  if (!f.connected) return health('unknown', 'No notification deliveries recorded yet');
  return rateState(f.sent24h - f.delivered24h, f.sent24h, THRESHOLDS.fcmFailureRate, 'notifications undelivered in 24 h')
    || health('healthy', 'No notifications sent in the last 24 h');
}

function dbHealth(ms) {
  if (ms == null) return health('critical', 'Database read failed');
  const t = THRESHOLDS.dbReadMs;
  if (ms > t.critical) return health('critical', `Read took ${ms} ms`);
  if (ms > t.warning) return health('warning', `Read took ${ms} ms`);
  return health('healthy', `Read took ${ms} ms`);
}

async function safeRead(fn, fallback) {
  try {
    return await fn();
  } catch (error) {
    console.warn('[health] read failed:', error && error.message);
    return fallback;
  }
}

/** Collects the facts every health state is judged from. */
async function gatherFacts(now = Date.now(), db = getFirestore()) {
  const DAY = 24 * 3600 * 1000;
  const stuckBefore = now - THRESHOLDS.reportStuck.stuckAfterMin * 60 * 1000;
  const readFailures = new Set();
  const read = (section, fn, fallback) => safeRead(async () => {
    try { return await fn(); } catch (error) { readFailures.add(section); throw error; }
  }, fallback);
  const [minutes, aiCalls, jobs24h, openJobs, payments24h, anyPayment, deliveries24h, anyDelivery, anyJob] = await Promise.all([
    read('api', () => readOpsMinutes(now - 15 * 60 * 1000, db), []),
    read('ai', () => readSince('ai_calls', 'atMs', now - 3600 * 1000, { db }), []),
    read('reports', () => readSince('report_jobs', 'createdAtMs', now - DAY, { db }), []),
    read('reports', async () => (await db.collection('report_jobs').where('status', 'in', ['queued', 'generating']).limit(2000).get()).docs.map((d) => d.data()), []),
    read('payments', () => readSince('payment_events', 'atMs', now - DAY, { db }), []),
    read('payments', async () => !(await db.collection('payment_events').limit(1).get()).empty, false),
    read('fcm', () => readSince('notification_deliveries', 'sentAtMs', now - DAY, { db, limit: 20000 }), []),
    read('fcm', async () => !(await db.collection('notification_deliveries').limit(1).get()).empty, false),
    read('reports', async () => !(await db.collection('report_jobs').limit(1).get()).empty, false),
  ]);

  const byProvider = {};
  for (const c of aiCalls) {
    const p = byProvider[c.provider || 'unknown'] || (byProvider[c.provider || 'unknown'] = { calls: 0, failures: 0 });
    p.calls += 1;
    if (c.ok !== true) p.failures += 1;
  }

  const isFailedPayment = (e) => e.status === 'failed' || e.type === 'BILLING_ISSUE';
  return {
    now,
    readFailures: [...readFailures],
    api: summarizeMinutes(minutes),
    ai: { calls: aiCalls, total: aiCalls.length, failures: aiCalls.filter((c) => c.ok !== true).length, byProvider },
    reports: {
      connected: anyJob && !readFailures.has('reports'),
      total24h: jobs24h.length,
      failed24h: jobs24h.filter((j) => j.status === 'failed').length,
      failedJobs: jobs24h.filter((j) => j.status === 'failed'),
      queued: openJobs.filter((j) => j.status === 'queued').length,
      generating: openJobs.filter((j) => j.status === 'generating').length,
      stuck: openJobs.filter((j) => num(j.updatedAtMs || j.createdAtMs) < stuckBefore).length,
    },
    payments: {
      connected: anyPayment && !readFailures.has('payments'),
      paid24h: payments24h.filter((e) => ['completed', 'renewal'].includes(e.status)).length,
      failed24h: payments24h.filter(isFailedPayment).length,
      lastEventAtMs: payments24h.reduce((m, e) => Math.max(m, num(e.atMs)), 0) || null,
    },
    fcm: {
      connected: anyDelivery && !readFailures.has('fcm'),
      sent24h: deliveries24h.length,
      delivered24h: deliveries24h.filter((d) => d.delivered === true).length,
    },
  };
}

function healthFromFacts(f) {
  const states = {
    api: apiHealth(f.api),
    ai: aiHealth(f.ai.calls),
    reports: reportsHealth(f.reports),
    payments: paymentsHealth(f.payments),
    fcm: fcmHealth(f.fcm),
  };
  for (const section of f.readFailures || []) states[section] = health('unknown', 'Monitoring data could not be read. Health is unverified; retry or check database access.');
  return states;
}

const SEVERITY = { warning: 'warning', critical: 'critical' };

/** Alerts for the overview: unhealthy tiles plus failures in the last 24 h. */
function buildAlerts(f, h) {
  const alerts = [];
  const links = { api: '#/system', ai: '#/ai', reports: '#/reports?status=failed', payments: '#/payments?tab=failed', fcm: '#/notifications' };
  const titles = { api: 'API errors or latency', ai: 'AI provider failures', reports: 'Report generation', payments: 'Payment failures', fcm: 'Notification delivery' };
  for (const key of Object.keys(links)) {
    const s = h[key];
    if (SEVERITY[s.state]) alerts.push({ id: `health_${key}`, severity: SEVERITY[s.state], title: titles[key], detail: s.detail, link: links[key] });
  }
  if (f.reports.failed24h > 0 && !alerts.some((a) => a.id === 'health_reports')) {
    alerts.push({ id: 'reports_failed_24h', severity: 'info', title: `${f.reports.failed24h} report(s) failed in 24 h`, detail: 'Open the failed reports to retry them.', link: links.reports });
  }
  if (f.payments.failed24h > 0 && !alerts.some((a) => a.id === 'health_payments')) {
    alerts.push({ id: 'payments_failed_24h', severity: 'info', title: `${f.payments.failed24h} payment failure(s) in 24 h`, detail: 'Billing issues or failed purchases reported by RevenueCat.', link: links.payments });
  }
  const order = { critical: 0, warning: 1, info: 2 };
  return alerts.sort((a, b) => order[a.severity] - order[b.severity]);
}

module.exports = {
  THRESHOLDS,
  health,
  worst,
  apiHealth,
  aiHealth,
  reportsHealth,
  paymentsHealth,
  fcmHealth,
  dbHealth,
  gatherFacts,
  healthFromFacts,
  buildAlerts,
  rateState,
};
