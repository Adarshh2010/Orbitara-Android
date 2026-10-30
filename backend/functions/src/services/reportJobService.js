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
 * is guarded by a unique attempt ID so late responses cannot overwrite a newer run.
 * Initial recording outages do not prevent a purchased report; once recorded,
 * cancellation and replacement are enforced before provider calls and cache writes.
 *
 * `request` is a sanitized summary: enough to describe (and, for the compatibility
 * report, re-run) the job, and never more birth data than the route already stores.
 */

const crypto = require('node:crypto');
const { AsyncLocalStorage } = require('node:async_hooks');
const { getFirestore } = require('firebase-admin/firestore');
const pricing = require('../pricing');

const STUCK_MINUTES = 10;
const MAX_LOGS = 50;
const controls = new AsyncLocalStorage();
class ReportCancelledError extends Error { constructor() { super('Report generation was cancelled'); this.code = 'report_cancelled'; this.status = 409; } }
class ReportBusyError extends Error { constructor() { super('This report is already generating'); this.code = 'report_generating'; this.status = 409; } }

function assertCurrent(job, control) {
  if (!job || !['generating', 'generated', 'delivered'].includes(job.status) || (control.attemptId && job.attemptId !== control.attemptId)) throw new ReportCancelledError();
}
async function checkControl() {
  const control = controls.getStore();
  if (!control) return;
  if (control.controller.signal.aborted) throw control.controller.signal.reason;
  const snap = await jobsRef().doc(control.id).get();
  try { assertCurrent(snap.exists ? snap.data() : null, control); }
  catch (error) { control.controller.abort(error); throw error; }
}
function controlSignal() { return controls.getStore()?.controller.signal || null; }
async function runWithControl(handle, fn) {
  if (!handle) return fn();
  const control = { id: handle.id, attemptId: handle.attemptId, controller: new AbortController() };
  return controls.run(control, async () => {
    await checkControl();
    let stopped = false;
    let timer;
    const poll = async () => {
      try { await checkControl(); } catch (error) { control.controller.abort(error); }
      if (!stopped && !control.controller.signal.aborted) { timer = setTimeout(poll, 3000); timer.unref?.(); }
    };
    timer = setTimeout(poll, 3000); timer.unref?.();
    try { const result = await fn(); await checkControl(); return result; }
    finally { stopped = true; clearTimeout(timer); }
  });
}
/** Serialize report-cache writes with cancellation and attempt replacement. */
async function writeUnderControl(ref, data, options) {
  const control = controls.getStore();
  if (!control) return options ? ref.set(data, options) : ref.set(data);
  return getFirestore().runTransaction(async (tx) => {
    const snap = await tx.get(jobsRef().doc(control.id));
    assertCurrent(snap.exists ? snap.data() : null, control);
    if (options) tx.set(ref, data, options); else tx.set(ref, data);
  });
}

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
    return await getFirestore().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const prev = snap.exists ? snap.data() : null;
    const now = Date.now();
    if (prev?.status === 'generating' && !prev.stuck && now - (prev.startedAtMs || 0) < STUCK_MINUTES * 60000) throw new ReportBusyError();
    const attemptId = crypto.randomUUID();
    const doc = {
      id,
      attemptId,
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
    tx.set(ref, doc);
    return { id, attemptId, previous: prev };
    });
  } catch (error) {
    if (error instanceof ReportBusyError) throw error;
    console.error('[report-jobs] start failed:', error.message);
    return null;
  }
}

async function patchJob(id, build, attemptId = controls.getStore()?.attemptId) {
  if (!id) return;
  const ref = jobsRef().doc(id);
  try {
    await getFirestore().runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) return;
    const prev = snap.data();
    if (prev.status === 'cancelled' || (attemptId && prev.attemptId !== attemptId)) return;
    const patch = build(prev);
    if (!patch) return;
    patch.updatedAtMs = Date.now();
    tx.set(ref, patch, { merge: true });
    });
  } catch (error) {
    console.error('[report-jobs] update failed:', error.message);
  }
}

async function markGenerated(id, { model, costUsd, cached = false, attemptId } = {}) {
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
  }, attemptId);
}

async function markDelivered(id, attemptId) {
  return patchJob(id, (prev) => {
    if (prev.status !== 'generated') return null;
    return {
      status: 'delivered',
      delivery: 'delivered',
      deliveredAtMs: Date.now(),
      logs: boundedLogs(prev.logs, logEntry('info', 'delivered to app')),
    };
  }, attemptId);
}

async function markDeliveryFailed(id, attemptId) {
  return patchJob(id, (prev) => ({
    delivery: 'failed',
    logs: boundedLogs(prev.logs, logEntry('warn', 'response did not reach the app')),
  }), attemptId);
}

async function markFailed(id, error, { costUsd, attemptId } = {}) {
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
  }, attemptId);
}

/**
 * Undo a start that turned out not to be a generation (400/402/409 or a cached answer):
 * the previous state is put back, or the job removed when there was none.
 */
async function abandonJob(handle) {
  if (!handle) return;
  const ref = jobsRef().doc(handle.id);
  try {
    await getFirestore().runTransaction(async (tx) => {
      const snap = await tx.get(ref);
      if (!snap.exists || snap.data().status === 'cancelled' || (handle.attemptId && snap.data().attemptId !== handle.attemptId)) return;
      if (handle.previous) tx.set(ref, handle.previous); else tx.delete(ref);
    });
  } catch (error) {
    console.error('[report-jobs] abandon failed:', error.message);
  }
}

/**
 * Express helper: marks the job delivered once the response is fully sent, or delivery
 * failed when the connection closes first.
 */
function trackDelivery(res, id, attemptId) {
  if (!id) return;
  let done = false;
  res.on('finish', () => {
    done = true;
    if (res.statusCode < 400) markDelivered(id, attemptId);
  });
  res.on('close', () => {
    if (!done) markDeliveryFailed(id, attemptId);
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
  if (!handle && jobArgs.requireTracking) {
    const error = new Error('Report tracking is unavailable. No generation was started.');
    error.code = 'report_tracking_unavailable'; error.status = 503; throw error;
  }
  const jobId = handle ? handle.id : null;
  let out;
  try {
    out = await runWithControl(handle, async () => {
      const result = await aiService.withUsage(fn);
      const model = result.result?.model || result.usage?.modelId || jobArgs.model;
      await markGenerated(jobId, { model, costUsd: costOfUsage(result.usage), attemptId: handle?.attemptId });
      return result;
    });
  } catch (error) {
    await markFailed(jobId, error, { attemptId: handle?.attemptId, costUsd: costOfUsage(error.aiUsage) });
    throw error;
  }
  return { result: out.result, jobId, attemptId: handle?.attemptId };
}

/** Jobs generating for longer than STUCK_MINUTES are marked stuck (status stays visible). */
async function sweepStuckJobs(now = Date.now()) {
  const cutoff = now - STUCK_MINUTES * 60 * 1000;
  const snap = await jobsRef().where('status', '==', 'generating').where('startedAtMs', '<=', cutoff).limit(500).get();
  let marked = 0;
  for (const doc of snap.docs) {
    const changed = await getFirestore().runTransaction(async (tx) => {
      const current = await tx.get(doc.ref);
      const d = current.exists ? current.data() : null;
      if (!d || d.stuck || d.status !== 'generating' || d.startedAtMs > cutoff) return false;
      tx.set(doc.ref, {
      stuck: true,
      status: 'failed',
      delivery: 'failed',
      error: `Stuck: generating for more than ${STUCK_MINUTES} minutes`,
      finishedAtMs: now,
      updatedAtMs: now,
      logs: boundedLogs(d.logs, logEntry('error', `marked stuck after ${STUCK_MINUTES} minutes`)),
      }, { merge: true });
      return true;
    });
    if (changed) marked += 1;
  }
  return { marked };
}

module.exports = {
  ReportCancelledError, ReportBusyError, checkControl, controlSignal, runWithControl, writeUnderControl,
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
