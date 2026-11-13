/**
 * Buffered writes for shared counter documents.
 *
 * Daily analytics totals, model-call totals, campaign delivery counts and experiment counts
 * live in a few documents that every request on every instance adds to. Firestore sustains
 * about one write a second on one document; past that, writes queue, transactions abort
 * and requests slow down for everyone sharing the instance. With hundreds of thousands of
 * readers, `analytics_daily/{today}` alone would see hundreds of writes a second.
 *
 * So increments are summed in memory per document and each document is written at most
 * once per flush interval per instance (a merge set with one FieldValue.increment per
 * field, exactly what a direct write would have sent, only added up).
 *
 * Trade-off: an instance that is shut down without warning loses up to one interval of
 * counts. Analytics only: never route money, credits, quotas or anything a reader is
 * charged by through this buffer.
 *
 * Outside Cloud Functions (unit tests, local scripts) the interval is 0 and every add is
 * written immediately, so callers and tests see the same documents as before.
 */

const { getFirestore, FieldValue } = require('firebase-admin/firestore');

const DEFAULT_FLUSH_MS = 10 * 1000;
/** Distinct documents held before a flush is forced, whatever the interval. */
const MAX_PENDING_DOCS = 400;
/** Firestore accepts at most 500 writes per batch. */
const BATCH_LIMIT = 450;

let pending = new Map(); // "collection/id" -> { collection, id, patch }
let lastFlushAt = Date.now();
let flushing = null;

function flushIntervalMs() {
  const configured = Number(process.env.COUNTER_FLUSH_MS);
  if (process.env.COUNTER_FLUSH_MS !== undefined && Number.isFinite(configured) && configured >= 0) return configured;
  return process.env.K_SERVICE ? DEFAULT_FLUSH_MS : 0;
}

/** True for the increment class of whichever Firestore is loaded (the real one or the test fake). */
function isIncrement(v) {
  return v !== null && typeof v === 'object' && v.constructor === FieldValue.increment(0).constructor;
}

function incrementBy(v) {
  return typeof v.operand === 'number' ? v.operand : Number(v.by) || 0;
}

function isPlainObject(v) {
  return v !== null && typeof v === 'object' && Object.getPrototypeOf(v) === Object.prototype;
}

/**
 * Merges `patch` into `target` the way two consecutive merge sets would land: increments
 * on the same field add up, nested maps merge, anything else is replaced by the later value.
 */
function mergePatch(target, patch) {
  for (const [key, value] of Object.entries(patch)) {
    const current = target[key];
    if (isIncrement(value) && isIncrement(current)) {
      target[key] = FieldValue.increment(incrementBy(current) + incrementBy(value));
    } else if (isPlainObject(value) && isPlainObject(current)) {
      mergePatch(current, value);
    } else if (isPlainObject(value)) {
      target[key] = mergePatch({}, value);
    } else {
      target[key] = value;
    }
  }
  return target;
}

/** Writes every pending document and clears them. Resolves even when Firestore fails. */
async function flushCounters() {
  if (flushing) await flushing;
  const docs = [...pending.values()];
  pending = new Map();
  lastFlushAt = Date.now();
  if (!docs.length) return;
  flushing = (async () => {
    try {
      const db = getFirestore();
      for (let i = 0; i < docs.length; i += BATCH_LIMIT) {
        const batch = db.batch();
        for (const d of docs.slice(i, i + BATCH_LIMIT)) {
          batch.set(db.collection(d.collection).doc(d.id), d.patch, { merge: true });
        }
        await batch.commit();
      }
    } catch (error) {
      // Dropped, not retried: memory must stay bounded whatever Firestore does.
      console.warn('[counters] flush failed:', error && error.message);
    } finally {
      flushing = null;
    }
  })();
  await flushing;
}

/**
 * Adds `patch` (a merge-set patch of FieldValue.increment and plain fields) to
 * `collection/id`. Never throws.
 */
async function addCounters(collection, id, patch) {
  try {
    if (flushIntervalMs() === 0) {
      await getFirestore().collection(collection).doc(id).set(patch, { merge: true });
      return;
    }
    const key = `${collection}/${id}`;
    const entry = pending.get(key);
    if (entry) mergePatch(entry.patch, patch);
    else pending.set(key, { collection, id, patch: mergePatch({}, patch) });
    if (pending.size >= MAX_PENDING_DOCS || Date.now() - lastFlushAt >= flushIntervalMs()) {
      await flushCounters();
    }
  } catch (error) {
    console.warn('[counters] write failed:', error && error.message);
  }
}

// Cloud Run sends SIGTERM and allows a few seconds before it stops an instance.
process.once('SIGTERM', () => { flushCounters().catch(() => {}); });

/** Test helper: documents waiting for the next flush. */
function pendingCount() {
  return pending.size;
}

module.exports = { addCounters, flushCounters, mergePatch, pendingCount, DEFAULT_FLUSH_MS };
