/**
 * Per-user burst limits that hold across every instance.
 *
 * express-rate-limit keeps its counts in the memory of one instance. `api` scales out to many
 * instances, so a client spreading requests across them never meets that limit. The routes
 * that spend money on every call (model answers, palm photos, paid writing) also take a slot
 * here: one small Firestore document per user, a fixed one-minute window per route, updated in
 * a transaction. Daily allowances (the question ledger, model budgets) still bound spend over
 * a day; this bounds how fast it can be spent.
 *
 * If Firestore is unavailable or contention exhausts its retries, refuse before any
 * paid work starts. Treating a failed check as permission lets parallel floods bypass it.
 */

const { getFirestore } = require('firebase-admin/firestore');

const MINUTE = 60_000;

/** Calls per minute per user. Generous for a person, tight for a script. */
const LIMITS = {
  ask: { limit: 8, windowMs: MINUTE },
  ephemeris: { limit: 12, windowMs: MINUTE },
  palmistry: { limit: 3, windowMs: MINUTE },
  reportWriting: { limit: 6, windowMs: MINUTE },
  compatibilityReport: { limit: 6, windowMs: MINUTE },
  notificationCopy: { limit: 10, windowMs: MINUTE },
};

/** Documents are only needed for a minute; a Firestore TTL policy on expireAt removes them. */
const DOC_TTL_MS = 24 * 60 * 60 * 1000;

/**
 * Takes one slot for [uid] on [key].
 * @returns {Promise<{allowed: boolean, retryAfterMs: number}>}
 */
async function take(uid, key, now = Date.now(), db = getFirestore()) {
  const rule = LIMITS[key];
  if (!rule) throw new Error(`Unknown burst key: ${key}`);
  const ref = db.collection('rate_limits').doc(uid);
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const slot = (snap.exists ? snap.data() : {})[key] || {};
    const windowStart = Number(slot.windowStart || 0);
    const count = Number(slot.count || 0);
    const inWindow = now - windowStart < rule.windowMs;
    if (inWindow && count >= rule.limit) {
      return { allowed: false, retryAfterMs: rule.windowMs - (now - windowStart) };
    }
    const next = inWindow ? { windowStart, count: count + 1 } : { windowStart: now, count: 1 };
    tx.set(ref, { [key]: next, expireAt: new Date(now + DOC_TTL_MS) }, { merge: true });
    return { allowed: true, retryAfterMs: 0 };
  });
}

/** Express middleware for [key]. Service and guest callers are not users and are skipped. */
function middleware(key) {
  return async (req, res, next) => {
    const uid = req.user?.uid;
    if (!uid || req.user?.isService || req.user?.isGuest) return next();
    let verdict;
    try {
      verdict = await take(uid, key);
    } catch (error) {
      console.warn(`[burstGuard] ${key} check unavailable:`, error.message);
      res.set('Retry-After', '5');
      return res.status(503).json({ error: 'Please try again in a few seconds.', retryAfterMs: 5000 });
    }
    if (verdict.allowed) return next();
    res.set('Retry-After', String(Math.max(1, Math.ceil(verdict.retryAfterMs / 1000))));
    return res.status(429).json({ error: "That's a lot at once. Try again in a minute.", retryAfterMs: verdict.retryAfterMs });
  };
}

module.exports = { LIMITS, take, middleware };
