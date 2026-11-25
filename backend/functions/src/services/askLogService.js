/** Private, short-lived Ask history for authorized operators. Never store chart context,
 * system prompts, conversation history, API credentials, or hidden model reasoning. */
const crypto = require('node:crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { addCounters } = require('../telemetry/counterBuffer');
const pricing = require('../pricing');

const RETENTION_DAYS = 30;
const RETENTION_MS = RETENTION_DAYS * 86400000;
const finite = (n) => typeof n === 'number' && Number.isFinite(n) && n >= 0;

// ── Reading memory ────────────────────────────────────────────────────────────────────
// The same reader asking the same question again should hear the same verdict. The model
// cannot be made repeatable by settings, so the earlier answer is found here and handed back
// to it (aiService: "an earlier reading you gave"). Only hashes are added to the log: the
// question key and a key of the birth details, never the chart context itself.

const STOP_WORDS = new Set(('a an the is are am was were be been do does did will would shall should can could may might '
  + 'of to in on at for with about from by this that these those it its and or but so if then than really actually ever just '
  + 'please tell me my mine i you your kya hai hain ka ki ke ko se mein me mera meri mere toh to bhi aur').split(' '));

/** A stable key for a question: case, punctuation, word order and filler words do not change it. */
function questionKey(question) {
  const words = String(question || '').normalize('NFKC').toLowerCase()
    .replace(/[^\p{L}\p{N}\s]/gu, ' ').split(/\s+/).filter((w) => w && !STOP_WORDS.has(w));
  if (words.length < 2) return '';
  return crypto.createHash('sha256').update([...new Set(words)].sort().join(' ')).digest('hex').slice(0, 32);
}

/** A key of the birth details in the app's context, so a corrected birth time starts afresh. */
function chartKey(context) {
  const lines = String(context || '').split('\n')
    .filter((l) => /^\s*(?:DOB:|Birth date:|Birth time:|Birth place:)/i.test(l)).map((l) => l.trim().toLowerCase());
  return lines.length ? crypto.createHash('sha256').update(lines.join('|')).digest('hex').slice(0, 32) : '';
}

const MEMORY_MS = 21 * 86400000;

/**
 * The newest completed answer this reader got for the same question on the same birth details
 * in the last three weeks, or null. Never throws: memory must not cost anyone their answer.
 */
async function findEarlierReading({ uid, question, context }, now = Date.now()) {
  if (process.env.ASK_LOGS_DISABLED === 'true') return null;
  const key = questionKey(question);
  if (!uid || !key) return null;
  try {
    const chart = chartKey(context);
    const snap = await getFirestore().collection('ask_logs')
      .where('uid', '==', uid).where('questionKey', '==', key).limit(20).get();
    const earlier = snap.docs.map((d) => d.data())
      .filter((r) => r && r.status === 'completed' && r.answer && (r.chartKey || '') === chart && now - (r.atMs || 0) <= MEMORY_MS)
      .sort((a, b) => b.atMs - a.atMs)[0];
    if (!earlier) return null;
    const text = String(earlier.answer).split('[[ORBITARA_META]]')[0].replace(/\[\[NEXT\]\]/g, ' ').replace(/\s+/g, ' ').trim();
    return text ? { atMs: earlier.atMs, text: text.slice(0, 700) } : null;
  } catch (error) {
    console.warn('[ask memory] read unavailable:', error.code || 'unknown');
    return null;
  }
}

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
    questionKey: questionKey(input.question), chartKey: chartKey(input.context),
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

/**
 * The questions this reader's recent answers ended on (newest first, at most [max]), so the next
 * answer asks something new. Never throws: memory must not cost anyone their answer.
 */
async function recentClosingQuestions({ uid }, max = 8) {
  if (process.env.ASK_LOGS_DISABLED === 'true' || !uid) return [];
  try {
    const snap = await getFirestore().collection('ask_logs').where('uid', '==', uid).limit(60).get();
    return snap.docs.map((d) => d.data())
      .filter((r) => r && r.status === 'completed' && r.answer)
      .sort((a, b) => (b.atMs || 0) - (a.atMs || 0))
      .map((r) => {
        const body = String(r.answer).split('[[ORBITARA_META]]')[0].trim();
        const m = body.match(/([^.!?\n]{2,220}\?)["'”’)\]]*\s*$/u);
        return m ? m[1].trim() : '';
      })
      .filter(Boolean)
      .slice(0, max);
  } catch (error) {
    console.warn('[ask memory] recent questions unavailable:', error.code || 'unknown');
    return [];
  }
}

module.exports = { recordAsk, buildLog, findEarlierReading, recentClosingQuestions, questionKey, chartKey, RETENTION_DAYS, RETENTION_MS };
