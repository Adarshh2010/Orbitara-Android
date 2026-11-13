/** Private, short-lived Ask history for authorized operators. Never store chart context,
 * system prompts, conversation history, API credentials, or hidden model reasoning. */
const crypto = require('node:crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { addCounters } = require('../telemetry/counterBuffer');
const pricing = require('../pricing');

const RETENTION_DAYS = 30;
const RETENTION_MS = RETENTION_DAYS * 86400000;
const finite = (n) => typeof n === 'number' && Number.isFinite(n) && n >= 0;

function buildLog(input, now = Date.now()) {
  const calls = (input.usage?.calls || []).slice(0, 20).map((c) => {
    const measured = finite(c.inputTokens) && finite(c.outputTokens);
    const reported = finite(c.reportedCostUsd);
    return {
      model: c.modelId || null,
      generationId: typeof c.generationId === 'string' && /^gen-[\w-]{1,124}$/.test(c.generationId) ? c.generationId : null,
      inputTokens: measured ? c.inputTokens : null, outputTokens: measured ? c.outputTokens : null,
      costUsd: reported ? c.reportedCostUsd : measured ? pricing.estimateCallCost(c.modelId, c.inputTokens, c.outputTokens) : null,
      costSource: reported ? 'openrouter' : measured ? 'estimate' : 'unknown',
    };
  });
  const reportedCostUsd = calls.filter((c) => c.costSource === 'openrouter').reduce((n, c) => n + c.costUsd, 0);
  const estimatedCostUsd = calls.filter((c) => c.costSource === 'estimate').reduce((n, c) => n + c.costUsd, 0);
  const costKnown = calls.length > 0 && calls.every((c) => c.costUsd != null);
  return {
    uid: input.uid, requestId: input.requestId || null,
    atMs: now, at: new Date(now), expireAt: new Date(now + RETENTION_MS),
    question: String(input.question || '').slice(0, 6000),
    answer: input.answer == null ? null : String(input.answer).slice(0, 32000),
    status: input.error ? 'failed' : 'completed',
    error: input.error ? 'The reading service could not complete this answer.' : null,
    language: String(input.language || 'English').slice(0, 30),
    category: String(input.category || 'ask').slice(0, 40),
    plan: input.isPremium ? 'pro' : 'free', depth: input.depth === 'deep' ? 'deep' : 'standard',
    chargedQuestions: input.charged ? pricing.QUESTION_COST : 0,
    refundedQuestions: input.error && input.charged ? input.refunded ? pricing.QUESTION_COST : null : 0,
    latencyMs: Math.max(0, now - (input.startedAtMs || now)),
    calls, inputTokens: calls.length && calls.every((c) => c.inputTokens != null) ? calls.reduce((n, c) => n + c.inputTokens, 0) : null,
    outputTokens: calls.length && calls.every((c) => c.outputTokens != null) ? calls.reduce((n, c) => n + c.outputTokens, 0) : null,
    reportedCostUsd, estimatedCostUsd,
    costUsd: costKnown ? reportedCostUsd + estimatedCostUsd : null,
    costSource: !costKnown ? 'unknown' : calls.every((c) => c.costSource === 'openrouter') ? 'openrouter' : 'estimate',
  };
}

/** Logging failure must never hide the reader's paid answer. An idempotent transaction
 * writes the log once; the daily totals are added only when it did, through the counter
 * buffer (every Ask adds to the same day's document). Replayed readings change nothing. */
async function recordAsk(input) {
  if (process.env.ASK_LOGS_DISABLED === 'true') return;
  try {
    const record = buildLog(input);
    const db = getFirestore();
    const id = crypto.createHash('sha256').update(`${input.uid}:${input.requestId || crypto.randomUUID()}`).digest('hex');
    const ref = db.collection('ask_logs').doc(id);
    const created = await db.runTransaction(async (tx) => {
      if ((await tx.get(ref)).exists) return false;
      tx.set(ref, record);
      return true;
    });
    if (created) {
      const inc = FieldValue.increment;
      await addCounters('ask_log_daily', new Date(record.atMs).toISOString().slice(0, 10), {
        questions: inc(1), completed: inc(record.status === 'completed' ? 1 : 0), failed: inc(record.status === 'failed' ? 1 : 0),
        chargedQuestions: inc(record.chargedQuestions), reportedCostUsd: inc(record.reportedCostUsd), estimatedCostUsd: inc(record.estimatedCostUsd),
        unknownCosts: inc(record.costUsd == null ? 1 : 0), unknownTokenUsage: inc(record.inputTokens == null || record.outputTokens == null ? 1 : 0),
        inputTokens: inc(record.inputTokens || 0), outputTokens: inc(record.outputTokens || 0),
      });
    }
  } catch (error) { console.warn('[ask logs] write unavailable:', error.code || 'unknown'); }
}

module.exports = { recordAsk, buildLog, RETENTION_DAYS, RETENTION_MS };
