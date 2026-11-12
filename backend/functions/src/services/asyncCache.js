/** Bounded instance cache. Concurrent misses share work; clearing fences older loaders. */
function createAsyncCache({ ttlMs, maxEntries = 100, cacheable = (value) => value != null, now = Date.now }) {
  const entries = new Map();
  const pending = new Map();
  let generation = 0;
  function clear() {
    generation += 1;
    entries.clear();
    pending.clear();
  }
  async function get(key, loader) {
    const hit = entries.get(key);
    if (hit && hit.expires > now()) return hit.value;
    if (hit) entries.delete(key);
    if (pending.has(key)) return pending.get(key);
    // Do not evict running work: that would let another request start a duplicate.
    if (pending.size >= maxEntries) throw new Error('Cache loaders at capacity. Please retry.');
    const started = generation;
    const work = Promise.resolve().then(loader).then((value) => {
      if (started === generation && cacheable(value)) {
        if (entries.size >= maxEntries) entries.delete(entries.keys().next().value);
        entries.set(key, { value, expires: now() + (typeof ttlMs === 'function' ? ttlMs(value) : ttlMs) });
      }
      return value;
    }).finally(() => {
      if (pending.get(key) === work) pending.delete(key);
    });
    pending.set(key, work);
    return work;
  }
  return { get, clear };
}
module.exports = { createAsyncCache };
