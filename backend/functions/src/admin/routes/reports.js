/**
 * Reports (reports.read): the `report_jobs` written by the report routes, their health,
 * and retry / regenerate / cancel (reports.manage, reason, audited).
 *
 * What can be re-run on the server:
 *  - compatibility reports (/compatibility-report): the job keeps the names, signs and
 *    scores the prompt needs (no birth data), so retry and regenerate run here and the
 *    user finds the report when they next open it.
 *  - /report-writing: validated inputs are retained separately for 30 days. Retry
 *    resumes saved parts; regeneration replaces prose only after success. Older jobs
 *    without these inputs explicitly refuse reruns instead of inventing queued work.
 */

const { getFirestore } = require('firebase-admin/firestore');
const compatibilityReportService = require('../../services/compatibilityReportService');
const reportJobService = require('../../services/reportJobService');
const reportWritingService = require('../../services/reportWritingService');
const reportSourceService = require('../../services/reportSourceService');
const pricing = require('../../pricing');
const { toIso, pageParams, rangeFromQuery, scanPage, emailsFor, toJob } = require('../userData');

const STATUSES = ['queued', 'generating', 'generated', 'delivered', 'failed', 'cancelled'];

/** The job's input without names or birth data. */
function inputSummary(request) {
  const r = request && typeof request === 'object' ? request : {};
  if (r.route === '/compatibility-report') {
    const s = r.subject || {};
    return {
      route: r.route,
      mode: r.mode,
      userSign: s.userSign || null,
      partnerSign: s.partnerSign || null,
      userElement: s.userElement || null,
      partnerElement: s.partnerElement || null,
      aspect: s.aspect || null,
      verdict: s.verdict || null,
      overall: s.overall ?? null,
      facets: Array.isArray(s.facets) ? s.facets.map((f) => ({ label: f.label, score: f.score })) : [],
      serverRetry: true,
    };
  }
  return {
    route: r.route || null,
    kind: r.kind || null,
    version: r.version || null,
    locale: r.locale || null,
    resumesSavedParts: r.resumesSavedParts === true,
    serverRetry: false,
  };
}

function jobRef(id) {
  return getFirestore().collection('report_jobs').doc(id);
}

async function loadJob(id) {
  if (typeof id !== 'string' || !/^[0-9a-f]{8,64}$/.test(id)) return null;
  const snap = await jobRef(id).get();
  return snap.exists ? snap.data() : null;
}

/** Splits stored report text/prose into dashboard sections. */
function sectionsFromText(text) {
  const blocks = String(text || '').split(/\n{2,}/).map((b) => b.trim()).filter(Boolean);
  return blocks.map((body, i) => ({ title: i === 0 ? 'Opening' : `Part ${i + 1}`, body }));
}

function sectionsFromProse(prose) {
  return Object.entries(prose || {}).map(([title, body]) => ({
    title,
    body: typeof body === 'string' ? body : JSON.stringify(body),
  }));
}

/** Re-runs a compatibility job on the server; the result is stored for the user's next open. */
async function rerunCompatibility(job, { force }) {
  const req = job.request || {};
  const subject = req.subject;
  const reportId = req.reportId;
  const mode = req.mode === 'full' ? 'full' : 'preview';
  if (!subject || !reportId) throw new Error('This job has no stored request to re-run');
  await reportJobService.runTracked({
    requireTracking: true,
    type: job.type,
    uid: job.uid,
    reportId: job.reportId,
    paid: job.paid === true,
    model: pricing.REPORT_MODEL,
    promptFeature: 'compatibility',
    request: req,
  }, () => compatibilityReportService.generateReportText({ uid: job.uid, reportId, mode, subject, force }));
}

function register(router, kit) {
  const { requirePermission, requireReason, audit, auditOrFail, safe } = kit;
  const read = requirePermission('reports.read');
  const manage = requirePermission('reports.manage');

  router.get('/reports', read, safe(async (req, res) => {
    const q = req.query || {};
    if (q.status && ![...STATUSES, 'stuck'].includes(q.status)) return res.status(400).json({ error: 'Unknown report status' });
    const { limit, offset } = pageParams(q);
    const hasRange = q.from || q.to || q.range;
    const { fromMs, toMs } = rangeFromQuery(q, 'lifetime');
    const keep = (d) => {
      if (q.type && d.type !== q.type) return false;
      if (q.status === 'stuck') return d.stuck === true || (d.status === 'generating' && (d.startedAtMs || 0) <= Date.now() - reportJobService.STUCK_MINUTES * 60000);
      if (STATUSES.includes(q.status) && d.status !== q.status) return false;
      if (q.uid && d.uid !== q.uid) return false;
      return true;
    };
    let base = getFirestore().collection('report_jobs');
    if (hasRange) base = base.where('createdAtMs', '>=', fromMs).where('createdAtMs', '<=', toMs);
    const { docs, nextCursor } = await scanPage(base.orderBy('createdAtMs', 'desc'), { offset, limit, keep, maxScan: 2000 });
    const emails = await emailsFor(docs.map((d) => d.data().uid));
    res.json({ items: docs.map((d) => toJob(d.id, d.data(), emails[d.data().uid] || null)), nextCursor });
  }));

  // Registered before /reports/:id so "health" is not taken for an id.
  router.get('/reports/health', read, safe(async (req, res) => {
    const { fromMs, toMs, label } = rangeFromQuery(req.query || {}, '7d');
    const snap = await getFirestore().collection('report_jobs')
      .where('createdAtMs', '>=', fromMs).where('createdAtMs', '<=', toMs).orderBy('createdAtMs', 'desc').limit(10001).get();
    const truncated = snap.size > 10000;
    const jobs = snap.docs.slice(0, 10000).map((d) => d.data());
    const total = jobs.length;
    const pct = (n) => (total ? Math.round((n / total) * 1000) / 10 : null);
    const ok = jobs.filter((j) => ['generated', 'delivered'].includes(j.status));
    const failed = jobs.filter((j) => j.status === 'failed');
    const stuckCutoff = Date.now() - reportJobService.STUCK_MINUTES * 60 * 1000;
    const isStuck = (j) => j.stuck === true || (j.status === 'generating' && (j.startedAtMs || 0) <= stuckCutoff);
    const stuck = jobs.filter(isStuck);
    const times = ok.map((j) => j.generationMs).filter((n) => Number.isFinite(n));
    const byType = {};
    for (const j of jobs) {
      const t = byType[j.type] || (byType[j.type] = { type: j.type, total: 0, generated: 0, failed: 0, stuck: 0 });
      t.total += 1;
      if (['generated', 'delivered'].includes(j.status)) t.generated += 1;
      if (j.status === 'failed') t.failed += 1;
      if (isStuck(j)) t.stuck += 1;
    }
    res.json({
      range: label,
      total,
      truncated,
      ...(truncated ? { hint: 'Partial results: showing the latest 10,000 jobs in this range. Narrow the dates for complete totals.' } : {}),
      generatedPct: pct(ok.length),
      failedPct: pct(failed.length),
      stuckPct: pct(stuck.length),
      avgGenerationMs: times.length ? Math.round(times.reduce((a, b) => a + b, 0) / times.length) : null,
      byType: Object.values(byType),
      queueLength: jobs.filter((j) => j.status === 'queued' || (j.status === 'generating' && !isStuck(j))).length,
      stuckThresholdMin: reportJobService.STUCK_MINUTES,
      ...(total ? {} : { status: 'no_data', hint: 'Jobs are recorded as reports are generated.' }),
    });
  }));

  router.get('/reports/:id', read, safe(async (req, res) => {
    const job = await loadJob(req.params.id);
    if (!job) return res.status(404).json({ error: 'Report job not found' });
    const emails = await emailsFor([job.uid]);
    const source = job.request?.route === '/report-writing' ? await reportSourceService.load({ ...job, id: req.params.id }) : null;
    return res.json({
      ...toJob(req.params.id, job, emails[job.uid] || null),
      logs: (Array.isArray(job.logs) ? job.logs : []).map((l) => ({ at: toIso(l.atMs), level: l.level, message: l.message })),
      input: { ...inputSummary(job.request), serverRetry: job.request?.route === '/compatibility-report' || Boolean(source) },
      capabilities: { serverRetry: job.request?.route === '/compatibility-report' || Boolean(source),
        sourceExpiresAt: source ? toIso(source.expireAt) : null,
        sourceNote: job.request?.route === '/report-writing' && !source ? 'This older report has no retained retry inputs, or they have expired. No server regeneration can be started without its original facts.' : null },
    });
  }));

  router.get('/reports/:id/content', read, safe(async (req, res) => {
    const job = await loadJob(req.params.id);
    if (!job) return res.status(404).json({ error: 'Report job not found' });
    const r = job.request || {};
    const userRef = getFirestore().collection('users').doc(job.uid);
    let sections = null;
    if (r.route === '/compatibility-report' && r.reportId) {
      const snap = await userRef.collection(compatibilityReportService.COLLECTION).doc(r.reportId).get();
      const d = snap.exists ? snap.data() : {};
      const text = r.mode === 'full' ? d.bodyText : d.previewText;
      if (typeof text === 'string' && text.trim()) sections = sectionsFromText(text);
    } else if (r.route === '/report-writing' && r.reportWritingId) {
      const snap = await userRef.collection('reportWriting').doc(r.reportWritingId).get();
      const d = snap.exists ? snap.data() : {};
      if (typeof d.prose === 'string' && d.prose) {
        try { sections = sectionsFromProse(JSON.parse(d.prose)); } catch (_) { sections = null; }
      }
    }
    await audit(req, 'reports.view_content', { target: `report:${req.params.id}`, meta: { uid: job.uid, stored: Boolean(sections) } });
    return res.json(sections ? { sections } : { status: 'not_stored' });
  }));

  const action = (name, handler) => router.post(`/reports/:id/${name}`, manage, requireReason(), safe(async (req, res) => {
    const id = req.params.id;
    const job = await loadJob(id);
    if (!job) return res.status(404).json({ error: 'Report job not found' });
    return handler(req, res, id, job);
  }));

  const rerun = (force) => async (req, res, id, job) => {
    const actionName = force ? 'reports.regenerate' : 'reports.retry';
    if (job.status === 'generating' && job.stuck !== true
      && Date.now() - (job.startedAtMs || 0) < reportJobService.STUCK_MINUTES * 60 * 1000) {
      return res.status(409).json({ error: 'This report is generating right now. Try again in a few minutes.' });
    }
    if (!force && ['generated', 'delivered'].includes(job.status)) {
      return res.status(409).json({ error: 'This report was generated. Use regenerate to write it again.' });
    }
    const r = job.request || {};
    const source = r.route === '/report-writing' ? await reportSourceService.load({ ...job, id }) : null;
    if (r.route !== '/compatibility-report' && !source) return res.status(409).json({ error: 'The original facts for this report were not retained or have expired. No generation was started.', code: 'report_source_unavailable' });
    await auditOrFail(req, actionName, { target: `report:${id}`, reason: req.reason, meta: { uid: job.uid, type: job.type, before: job.status } });

    if (r.route === '/compatibility-report') {
      try {
        await rerunCompatibility(job, { force });
      } catch (error) {
        const after = await loadJob(id);
        return res.status(error.status === 409 ? 409 : 502).json({ error: `Generation failed: ${error.message}`, code: error.code, job: toJob(id, after || job) });
      }
      const after = await loadJob(id);
      return res.json({
        job: toJob(id, after),
        serverSide: true,
        message: 'Generated on the server. Supported app versions refresh saved reports on the next online open; previously exported PDFs keep their original content.',
      });
    }

    try {
      await reportJobService.runTracked({ requireTracking: true, type: job.type, uid: job.uid, reportId: job.reportId, paid: job.paid,
        model: pricing.REPORT_MODEL, promptFeature: 'report-writing', request: r }, async () => {
        const result = await reportWritingService.handleReportWriting({ uid: job.uid,
          body: { kind: source.kind, version: source.version, facts: source.facts }, regenerate: force });
        if (result.status !== 200) {
          const error = new Error(result.body?.error || 'Report generation failed'); error.status = result.status; throw error;
        }
        return result.body;
      });
    } catch (error) {
      return res.status(error.status === 409 ? 409 : 502).json({ error: error.message, code: error.code,
        job: toJob(id, await loadJob(id)) });
    }
    return res.json({
      job: toJob(id, await loadJob(id)),
      serverSide: true,
      message: 'Generated on the server without another purchase. Supported app versions refresh the saved reading on the next online open. Already exported PDFs do not change.',
    });
  };

  action('retry', rerun(false));
  action('regenerate', rerun(true));

  action('cancel', async (req, res, id, job) => {
    if (['generated', 'delivered', 'cancelled'].includes(job.status)) {
      return res.status(409).json({ error: `This report is already ${job.status}` });
    }
    await auditOrFail(req, 'reports.cancel', { target: `report:${id}`, reason: req.reason, meta: { uid: job.uid, before: job.status } });
    const cancelled = await getFirestore().runTransaction(async (tx) => {
      const current = await tx.get(jobRef(id));
      if (!current.exists || ['generated', 'delivered', 'cancelled'].includes(current.data().status)
        || current.data().attemptId !== job.attemptId) return false;
      tx.set(jobRef(id), {
      status: 'cancelled',
      stuck: false,
      delivery: 'cancelled',
      finishedAtMs: Date.now(),
      retryRequested: false,
      updatedAtMs: Date.now(),
      logs: reportJobService.boundedLogs(current.data().logs, reportJobService.logEntry('warn', `cancelled by ${req.admin.email}`)),
      }, { merge: true });
      return true;
    });
    if (!cancelled) return res.status(409).json({ error: 'This report has finished, was cancelled, or a newer attempt has started. Refresh its status.' });
    return res.json({ job: toJob(id, await loadJob(id)) });
  });
}

module.exports = { register, inputSummary };
