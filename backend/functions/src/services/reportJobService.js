/**
 * Report generation jobs (`report_jobs/{jobId}`) for the Control Center.
 *
 * The report routes still generate synchronously inside the request; a job document is the
 * record of that work, not a queue the routes read from. Its lifecycle:
 *
 *   queued → generating → generated → delivered      (the response reached the app)
 *                       ↘ failed                      (generation threw / 5xx)
 *   generating for > STUCK_MINUTES                    → marked stuck by sweepStuckJobs
 *
 * A job is keyed by (type, uid, report id) so a second attempt at the same report is the
 * same job with `attempts` incremented, which is what support wants to see. Every write
 * here is best-effort: a job that cannot be recorded never changes what the user gets.
 *
 * `request` is a sanitized summary: enough to describe (and, for the compatibility
 * report, re-run) the job, and never more birth data than the route already stores.
 */

const crypto = require('node:crypto');
const { getFirestore } = require('firebase-admin/firestore');
const pricing = require('../pricing');

const STUCK_MINUTES = 10;
const MAX_LOGS = 50;

/** Prompt versions, from A1's registry when it exists; otherwise this local fallback. */
const FALLBACK_PROMPT_VERSIONS = {
  compatibility: 'compatibility@local-1',
  'report-writing': 'report-writing@local-1',
};

function promptVersionFor(feature) {
  try {
    // eslint-disable-next-line global-require
    const registry = require('../telemetry/promptVersions');
    if (registry) {
      if (typeof registry.promptVersionFor === 'function') return registry.promptVersionFor(feature) || FALLBACK_PROMPT_VERSIONS[feature] || null;
      if (typeof registry.versionFor === 'function') return registry.versionFor(feature) || FALLBACK_PROMPT_VERSIONS[feature] || null;
      const table = registry.PROMPT_VERSIONS || registry;
      if (table && typeof table[feature] === 'string') return table[feature];
    }
  } catch (_) { /* registry not present */ }
  return FALLBACK_PROMPT_VERSIONS[feature] || null;
}

function engineVersion() {
  try {
    // eslint-disable-next-line global-require
    const { CALCULATION_VERSION } = require('../engineVersion');
    if (CALCULATION_VERSION) return CALCULATION_VERSION;
  } catch (_) { /* not present */ }
  return process.env.ENGINE_VERSION || null;
}

function jobIdFor(type, uid, reportId) {
  return crypto.createHash('sha256').update(`${type}|${uid}|${reportId}`).digest('hex').slice(0, 28);
}

function jobsRef() {
  return getFirestore().collection('report_jobs');
}

function logEntry(level, message) {
  return { atMs: Date.now(), level, message: String(message || '').slice(0, 300) };
}

function boundedLogs(prev, ...entries) {
  const logs = Array.isArray(prev) ? prev.slice() : [];
  logs.push(...entries);
  return logs.slice(-MAX_LOGS);
}

/** Cost of the calls captured by aiService.withUsage, or null when none were measured. */
function costOfUsage(usage) {
  if (!usage || !usage.measured || !Array.isArray(usage.calls) || !usage.calls.length) return null;
  let total = 0;
  for (const call of usage.calls) {
    total += pricing.estimateCallCost(call.modelId, call.inputTokens, call.outputTokens);
  }
  return Math.round(total * 1e6) / 1e6;
}

/**
 * Starts (or restarts) a job and marks it generating.
 * @returns {Promise<{id: string, previous: object|null}|null>} null when it could not be written
 */
async function startJob({ type, uid, reportId, paid, model, promptFeature, request }) {
  const id = jobIdFor(type, uid, reportId);
  const ref = jobsRef().doc(id);
  try {
    const snap = await ref.get();
    const prev = snap.exists ? snap.data() : null;
    const now = Date.now();
    const doc = {
      id,
      uid,
      type,
      reportId,
      status: 'generating',
      createdAt: prev && prev.createdAt ? prev.createdAt : new Date(now),
      createdAtMs: prev && prev.createdAtMs ? prev.createdAtMs : now,
      queuedAtMs: now,
      startedAtMs: now,
      updatedAtMs: now,
      finishedAtMs: null,
      paid: Boolean(paid) || Boolean(prev && prev.paid),
      generationMs: null,
      delivery: 'pending',
      model: model || null,
      promptVersion: promptVersionFor(promptFeature || type),
      engineVersion: engineVersion(),
      costUsd: prev && Number.isFinite(prev.costUsd) ? prev.costUsd : null,
      attempts: (prev && Number(prev.attempts) || 0) + 1,
      error: null,
      stuck: false,
      retryRequested: false,
      request: request || (prev && prev.request) || {},
      logs: boundedLogs(prev && prev.logs,
        logEntry('info', 'queued'),
        logEntry('info', `generating (attempt ${(prev && Number(prev.attempts) || 0) + 1})`)),
    };
    await ref.set(doc);
    return { id, previous: prev };
  } catch (error) {
    console.error('[report-jobs] start failed:', error.message);
    return null;
  }
}

async function patchJob(id, build) {
  if (!id) return;
  const ref = jobsRef().doc(id);
  try {
    const snap = await ref.get();
    if (!snap.exists) return;
    const prev = snap.data();
    const patch = build(prev);
    if (!patch) return;
    patch.updatedAtMs = Date.now();
    await ref.set(patch, { merge: true });
  } catch (error) {
    console.error('[report-jobs] update failed:', error.message);
  }
}

async function markGenerated(id, { model, costUsd, cached = false } = {}) {
  return patchJob(id, (prev) => {
    const now = Date.now();
    const patch = {
      status: 'generated',
      finishedAtMs: now,
      generationMs: prev.startedAtMs ? now - prev.startedAtMs : null,
      error: null,
      stuck: false,
      logs: boundedLogs(prev.logs, logEntry('info', cached ? 'generated (from saved parts)' : 'generated')),
    };
    if (model) patch.model = model;
    if (Number.isFinite(costUsd)) patch.costUsd = Math.round(((Number(prev.costUsd) || 0) + costUsd) * 1e6) / 1e6;
    return patch;
  });
}

async function markDelivered(id) {
  return patchJob(id, (prev) => {
    if (prev.status !== 'generated') return null;
    return {
      status: 'delivered',
      delivery: 'delivered',
      deliveredAtMs: Date.now(),
      logs: boundedLogs(prev.logs, logEntry('info', 'delivered to app')),
    };
  });
}

async function markDeliveryFailed(id) {
  return patchJob(id, (prev) => ({
    delivery: 'failed',
    logs: boundedLogs(prev.logs, logEntry('warn', 'response did not reach the app')),
  }));
}

async function markFailed(id, error, { costUsd } = {}) {
  return patchJob(id, (prev) => {
    const now = Date.now();
    const message = String((error && error.message) || error || 'failed').slice(0, 300);
    const patch = {
      status: 'failed',
      finishedAtMs: now,
      generationMs: prev.startedAtMs ? now - prev.startedAtMs : null,
      delivery: 'failed',
      error: message,
      logs: boundedLogs(prev.logs, logEntry('error', message)),
    };
    if (Number.isFinite(costUsd)) patch.costUsd = Math.round(((Number(prev.costUsd) || 0) + costUsd) * 1e6) / 1e6;
    return patch;
  });
}

/**
 * Undo a start that turned out not to be a generation (400/402/409 or a cached answer):
 * the previous state is put back, or the job removed when there was none.
 */
async function abandonJob(handle) {
  if (!handle) return;
  const ref = jobsRef().doc(handle.id);
  try {
    if (handle.previous) await ref.set(handle.previous);
    else await ref.delete();
  } catch (error) {
    console.error('[report-jobs] abandon failed:', error.message);
  }
}

/**
 * Express helper: marks the job delivered once the response is fully sent, or delivery
 * failed when the connection closes first.
 */
function trackDelivery(res, id) {
  if (!id) return;
  let done = false;
  res.on('finish', () => {
    done = true;
    if (res.statusCode < 400) markDelivered(id);
  });
  res.on('close', () => {
    if (!done) markDeliveryFailed(id);
  });
}

/**
 * Runs one generation as a job: start → fn() (with model usage measured) → generated, or
 * failed and rethrown. The caller's result is returned untouched.
 * @returns {Promise<{result: *, jobId: string|null}>}
 */
async function runTracked(jobArgs, fn) {
  // Required here so tests that replace aiService functions see the same module.
  // eslint-disable-next-line global-require
  const aiService = require('./aiService');
  const handle = await startJob(jobArgs);
  const jobId = handle ? handle.id : null;
  let out;
  try {
    out = await aiService.withUsage(fn);
  } catch (error) {
    await markFailed(jobId, error);
    throw error;
  }
  const model = (out.result && out.result.model) || (out.usage && out.usage.modelId) || jobArgs.model;
  await markGenerated(jobId, { model, costUsd: costOfUsage(out.usage) });
  return { result: out.result, jobId };
}

/** Jobs generating for longer than STUCK_MINUTES are marked stuck (status stays visible). */
async function sweepStuckJobs(now = Date.now()) {
  const cutoff = now - STUCK_MINUTES * 60 * 1000;
  const snap = await jobsRef().where('status', '==', 'generating').where('startedAtMs', '<=', cutoff).limit(500).get();
  let marked = 0;
  for (const doc of snap.docs) {
    const d = doc.data();
    if (d.stuck === true) continue;
    await doc.ref.set({
      stuck: true,
      status: 'failed',
      delivery: 'failed',
      error: `Stuck: generating for more than ${STUCK_MINUTES} minutes`,
      finishedAtMs: now,
      updatedAtMs: now,
      logs: boundedLogs(d.logs, logEntry('error', `marked stuck after ${STUCK_MINUTES} minutes`)),
    }, { merge: true });
    marked += 1;
  }
  return { marked };
}

module.exports = {
  STUCK_MINUTES,
  MAX_LOGS,
  FALLBACK_PROMPT_VERSIONS,
  promptVersionFor,
  engineVersion,
  jobIdFor,
  costOfUsage,
  startJob,
  markGenerated,
  markDelivered,
  markFailed,
  abandonJob,
  trackDelivery,
  runTracked,
  sweepStuckJobs,
  boundedLogs,
  logEntry,
};
