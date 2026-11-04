const { getFirestore, FieldPath } = require('firebase-admin/firestore');
const { RETENTION_DAYS, RETENTION_MS } = require('../../services/askLogService');
const R = require('../../telemetry/readers');
const pricing = require('../../pricing');

function summary(id, log) {
  const { answer, expireAt, at, ...rest } = log;
  return { id, ...rest, at: new Date(log.atMs).toISOString(), hasAnswer: typeof answer === 'string' && answer.length > 0 };
}

/** Attaches the reader's name and email from their users doc, one read per distinct uid. */
async function withReaders(items) {
  const uids = [...new Set(items.map((i) => i.uid).filter((u) => typeof u === 'string' && u && !u.includes('/')))];
  const users = new Map(await Promise.all(uids.map(async (uid) => {
    const snap = await getFirestore().collection('users').doc(uid).get().catch(() => null);
    const u = snap && snap.exists ? snap.data() : {};
    return [uid, { userName: u.name || null, userEmail: u.email || null }];
  })));
  return items.map((i) => ({ ...i, ...(users.get(i.uid) || { userName: null, userEmail: null }) }));
}

function register(router, { requirePermission, auditOrFail, safe }) {
  const read = requirePermission('ai.logs.read');
  router.get('/ai/logs/summary', read, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '7d', allowed: new Set(['today', '7d', '30d']) });
    if (!range) return;
    const docs = await R.readDaily('ask_log_daily', range.from, range.to);
    const totals = Object.fromEntries(['questions', 'completed', 'failed', 'chargedQuestions', 'reportedCostUsd', 'estimatedCostUsd', 'unknownCosts', 'unknownTokenUsage', 'inputTokens', 'outputTokens']
      .map((key) => [key, R.sumField(docs, key)]));
    res.json({ range, totals, status: docs.size ? 'ok' : 'no_data', retentionDays: RETENTION_DAYS,
      note: 'Only Ask requests captured after this feature is deployed. Provider charges and budget estimates are separate; unknown charges are excluded from totals. Token totals include only reported usage.' });
  }));
  router.get('/ai/logs/pricing', read, safe(async (req, res) => {
    res.json({ models: Object.entries(pricing.MODEL_COSTS).map(([model, rates]) => ({ model, ...rates })),
      plans: Object.entries(pricing.PLANS).map(([period, plan]) => ({ period, ...plan })),
      questionPacks: pricing.questionPackCatalog(),
      note: 'USD reference prices configured in the backend. Model rates include a 10% budget reserve; they are estimates, not OpenRouter invoices. Store prices vary by region, tax, offer and currency. Payments shows observed purchase amounts.' });
  }));
  router.get('/ai/logs', read, safe(async (req, res) => {
    const range = R.rangeOr400(req, res, { defaultRange: '7d', allowed: new Set(['today', '7d', '30d']) });
    if (!range) return;
    const limit = Math.max(1, Math.min(100, parseInt(req.query.limit, 10) || 25));
    if (typeof req.query.uid === 'string' && req.query.uid) {
      // One reader's questions: equality-only query (no composite index), retention window, newest first.
      const uid = req.query.uid;
      if (uid.length > 128 || uid.includes('/')) return res.status(400).json({ error: 'Invalid uid' });
      const snap = await getFirestore().collection('ask_logs').where('uid', '==', uid).limit(500).get();
      const minMs = Math.max(range.fromMs, Date.now() - RETENTION_MS);
      const docs = snap.docs.filter((d) => d.data().atMs >= minMs && d.data().atMs < range.toMs)
        .sort((a, b) => b.data().atMs - a.data().atMs).slice(0, 200);
      await auditOrFail(req, 'ai.logs.list', { target: `user:${uid}`, meta: { count: docs.length, from: range.from, to: range.to } });
      return res.json({ items: await withReaders(docs.map((d) => summary(d.id, d.data()))), nextCursor: null,
        retentionDays: RETENTION_DAYS, status: docs.length ? 'ok' : 'no_data' });
    }
    let cursor = null;
    if (req.query.cursor) {
      try {
        cursor = JSON.parse(Buffer.from(req.query.cursor, 'base64url').toString());
        if (!Number.isFinite(cursor.at) || !/^[a-f0-9]{64}$/.test(cursor.id)) throw new Error();
      } catch (_) { return res.status(400).json({ error: 'Invalid page cursor. Refresh the list.' }); }
    }
    let query = getFirestore().collection('ask_logs').where('atMs', '>=', Math.max(range.fromMs, Date.now() - RETENTION_MS))
      .where('atMs', '<', range.toMs).orderBy('atMs', 'desc').orderBy(FieldPath.documentId(), 'desc');
    if (cursor) query = query.startAfter(cursor.at, cursor.id);
    const snap = await query.limit(limit + 1).get();
    const docs = snap.docs.slice(0, limit);
    const last = docs[docs.length - 1];
    await auditOrFail(req, 'ai.logs.list', { target: 'ask_logs', meta: { count: docs.length, from: range.from, to: range.to } });
    res.json({ items: await withReaders(docs.map((d) => summary(d.id, d.data()))),
      nextCursor: snap.docs.length > limit ? Buffer.from(JSON.stringify({ at: last.data().atMs, id: last.id })).toString('base64url') : null,
      retentionDays: RETENTION_DAYS, status: docs.length ? 'ok' : 'no_data' });
  }));
  router.get('/ai/logs/:id', read, safe(async (req, res) => {
    if (!/^[a-f0-9]{64}$/.test(req.params.id)) return res.status(404).json({ error: 'Ask log not found' });
    const doc = await getFirestore().collection('ask_logs').doc(req.params.id).get();
    if (!doc.exists || doc.data().atMs < Date.now() - RETENTION_MS) return res.status(404).json({ error: 'Ask log expired or not found' });
    await auditOrFail(req, 'ai.logs.read', { target: `ask_log:${doc.id}` });
    const [item] = await withReaders([summary(doc.id, doc.data())]);
    res.json({ ...item, answer: doc.data().answer });
  }));
  router.get('/ai/logs/:id/openrouter', read, safe(async (req, res) => {
    if (!/^[a-f0-9]{64}$/.test(req.params.id)) return res.status(404).json({ error: 'Ask log not found' });
    const doc = await getFirestore().collection('ask_logs').doc(req.params.id).get();
    if (!doc.exists || doc.data().atMs < Date.now() - RETENTION_MS) return res.status(404).json({ error: 'Ask log expired or not found' });
    const ids = [...new Set((doc.data().calls || []).map((c) => c.generationId).filter((id) => /^gen-[\w-]{1,124}$/.test(id || '')))];
    const key = require('../../envSecret').envSecret('OPENROUTER_API_KEY');
    if (!key) return res.json({ status: 'not_connected', items: [], hint: 'The backend OpenRouter API key is not configured.' });
    await auditOrFail(req, 'ai.logs.openrouter', { target: `ask_log:${doc.id}`, meta: { generations: ids.length } });
    const items = await Promise.all(ids.map(async (id) => {
      try {
        const response = await fetch(`https://openrouter.ai/api/v1/generation?id=${encodeURIComponent(id)}`, {
          headers: { Authorization: `Bearer ${key}` }, signal: AbortSignal.timeout(8000),
        });
        if (!response.ok) return { id, status: 'unavailable', hint: response.status === 404 ? 'OpenRouter has not indexed this generation yet, or it is no longer retained.' : `OpenRouter returned ${response.status}.` };
        const { data } = await response.json();
        if (!data || data.id !== id) return { id, status: 'unavailable', hint: 'OpenRouter returned an invalid generation record.' };
        const out = { id, status: 'ok' };
        for (const field of ['model', 'provider_name', 'created_at', 'total_cost', 'tokens_prompt', 'tokens_completion', 'native_tokens_prompt', 'native_tokens_completion', 'latency', 'generation_time', 'finish_reason']) {
          if (typeof data[field] === 'string' || (typeof data[field] === 'number' && Number.isFinite(data[field]))) out[field] = data[field];
        }
        return out;
      } catch (_) { return { id, status: 'unavailable', hint: 'OpenRouter could not be reached. Try again.' }; }
    }));
    res.json({ status: ids.length ? 'ok' : 'no_data', items, hint: ids.length ? null : 'This request did not capture a provider generation ID.' });
  }));
}
module.exports = { register, summary };
