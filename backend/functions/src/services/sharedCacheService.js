const { randomUUID } = require('node:crypto');
const { createAsyncCache } = require('./asyncCache');

/** A Firestore lease prevents identical provider work across instances. Local memory
 * removes repeated reads, and local coalescing removes duplicate polling loops. */
function createSharedCache({ db, now = Date.now, sleep = (ms) => new Promise((r) => setTimeout(r, ms)), waitMs = 20_000 }) {
  const memory = createAsyncCache({ ttlMs: (v) => Math.max(0, Math.min(60_000, v.expires - now())),
    cacheable: (v) => v?.payload != null, maxEntries: 128, now });
  return async function get(key, ttlMs, load) {
    const result = await memory.get(`${key}:${ttlMs}`, async () => {
      const ref = db.collection('shared_cache').doc(key);
      const fresh = (d) => {
        const fetched = Number.isFinite(d.fetchedAtMs) ? d.fetchedAtMs
          : typeof d.fetchedAt?.toMillis === 'function' ? d.fetchedAt.toMillis()
          : d.fetchedAt instanceof Date ? d.fetchedAt.getTime() : 0;
        return d.payload != null && now() >= fetched && now() - fetched < ttlMs;
      };
      const value = (d) => ({ payload: d.payload, expires: (Number.isFinite(d.fetchedAtMs) ? d.fetchedAtMs
        : typeof d.fetchedAt?.toMillis === 'function' ? d.fetchedAt.toMillis()
        : d.fetchedAt instanceof Date ? d.fetchedAt.getTime() : 0) + ttlMs });
      let snap = await ref.get();
      if (snap.exists && fresh(snap.data())) return value(snap.data());
      const owner = randomUUID();
      const claim = await db.runTransaction(async (tx) => {
        const doc = await tx.get(ref);
        const d = doc.exists ? doc.data() : {};
        if (fresh(d)) return { value: value(d) };
        if (d.leaseUntilMs > now() || d.retryAtMs > now()) return { busy: true };
        tx.set(ref, { leaseOwner: owner, leaseUntilMs: now() + 45_000 }, { merge: true });
        return { claimed: true };
      });
      if (claim.value) return claim.value;
      if (claim.busy) {
        const deadline = now() + waitMs;
        while (now() < deadline) {
          await sleep(500);
          snap = await ref.get();
          const d = snap.exists ? snap.data() : {};
          if (fresh(d)) return value(d);
          if (!d.leaseUntilMs || d.leaseUntilMs <= now()) break;
        }
        return null;
      }
      try {
        const payload = await load();
        const fetchedAtMs = now();
        await db.runTransaction(async (tx) => {
          const doc = await tx.get(ref);
          if (!doc.exists || doc.data().leaseOwner !== owner) return;
          tx.update(ref, { ...(payload != null ? { payload, fetchedAtMs } : {}),
            leaseOwner: null, leaseUntilMs: 0, retryAtMs: payload == null ? now() + 5000 : 0 });
        });
        return payload == null ? null : { payload, expires: fetchedAtMs + ttlMs };
      } catch (error) {
        // Release only our own lease; a late worker cannot overwrite a newer result.
        await db.runTransaction(async (tx) => {
          const doc = await tx.get(ref);
          if (doc.exists && doc.data().leaseOwner === owner) {
            tx.set(ref, { leaseOwner: null, leaseUntilMs: 0, retryAtMs: now() + 5000 }, { merge: true });
          }
        }).catch(() => {});
        throw error;
      }
    });
    return result?.payload ?? null;
  };
}
module.exports = { createSharedCache };
