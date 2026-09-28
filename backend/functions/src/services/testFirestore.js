/**
 * An in-memory stand-in for `firebase-admin/firestore`, for tests only.
 *
 * ## Why this exists
 *
 * The money paths in this backend — who gets a compatibility report, who is marked Pro,
 * what a replayed webhook does — all live inside Firestore transactions. Until this file
 * existed, every backend test was a pure-function test, so the grant and consume logic
 * that decides whether a person receives something they paid for had no coverage at all.
 * The Firestore emulator would be the other option; it needs a JVM and a downloaded
 * binary, which would mean the money tests only run on a machine that has both, which
 * in practice means they stop running.
 *
 * ## The two behaviours it deliberately reproduces
 *
 * A fake that just stores objects would let every test pass while the real code failed
 * in production. Two Firestore rules are modelled exactly because breaking them is the
 * realistic way this code breaks:
 *
 *  1. `update()` on a document that does not exist **throws**. This is what makes
 *     `initializeUserDocSafe` load-bearing rather than decorative: remove that call and
 *     `FieldValue.increment` targets nothing. A permissive fake turns that regression
 *     into a green test.
 *
 *  2. Reads must precede writes within a transaction. The real Node SDK refuses a
 *     `get()` issued after any write in the same transaction, and the failure surfaces
 *     only under load, so it is worth catching in a unit test instead.
 *
 * Writes are buffered and applied in order at commit, which is also what Firestore does
 * — so `set()` followed by `update()` on the same document inside one transaction is
 * legal here, exactly as it is in production.
 *
 * ## What it does not do
 *
 * No queries, no contention retries, no field paths with dots, no subcollection
 * listing. Those are not used by the code under test; adding them speculatively would
 * mean maintaining a database.
 */

const SERVER_TIMESTAMP = Symbol('serverTimestamp');

/** Sentinel produced by `FieldValue.increment(n)`. */
class Increment {
  constructor(by) {
    this.by = by;
  }
}

const FieldValue = {
  increment: (by) => new Increment(by),
  serverTimestamp: () => SERVER_TIMESTAMP,
  // `delete()` is unused by the code under test; present so a future caller fails loudly
  // rather than silently writing a sentinel object into a document.
  delete: () => {
    throw new Error('testFirestore: FieldValue.delete() is not modelled');
  },
};

function applyValue(current, incoming, now) {
  if (incoming === SERVER_TIMESTAMP) return now;
  if (incoming instanceof Increment) {
    const base = typeof current === 'number' && Number.isFinite(current) ? current : 0;
    return base + incoming.by;
  }
  return incoming;
}

function materialize(target, patch, now) {
  for (const [key, value] of Object.entries(patch)) {
    target[key] = applyValue(target[key], value, now);
  }
  return target;
}

/**
 * Builds a fake `firebase-admin/firestore` module plus a handle for inspecting state.
 *
 * @param {Record<string, object>} seed documents keyed by path, e.g. `{'users/u1': {credits: 150}}`
 */
function createFirestoreFake(seed = {}) {
  /** @type {Map<string, object>} path → document data */
  const store = new Map(Object.entries(seed).map(([path, data]) => [path, { ...data }]));
  const stats = { transactions: 0, writes: 0 };

  const commitNow = () => new Date('2026-09-05T00:00:00.000Z');

  function snapshotOf(path) {
    const data = store.get(path);
    return {
      exists: data !== undefined,
      id: path.split('/').pop(),
      ref: docRef(path),
      data: () => (data === undefined ? undefined : { ...data }),
    };
  }

  function docRef(path) {
    return {
      id: path.split('/').pop(),
      path,
      collection: (name) => collectionRef(`${path}/${name}`),
      async get() {
        return snapshotOf(path);
      },
      // Non-transactional writes, with the same NOT_FOUND rule as transactions.
      async set(data, options) {
        stats.writes += 1;
        const existing = store.get(path);
        const base = options && options.merge && existing !== undefined ? { ...existing } : {};
        store.set(path, materialize(base, data, commitNow()));
      },
      async update(data) {
        stats.writes += 1;
        const existing = store.get(path);
        if (existing === undefined) {
          throw new Error(`testFirestore: NOT_FOUND — update() on missing document ${path}.`);
        }
        store.set(path, materialize({ ...existing }, data, commitNow()));
      },
      async delete() {
        stats.writes += 1;
        store.delete(path);
      },
    };
  }

  /** Documents directly inside a collection path (not in deeper subcollections). */
  function directChildren(collectionPath) {
    const prefix = `${collectionPath}/`;
    return [...store.keys()]
      .filter((key) => key.startsWith(prefix) && !key.slice(prefix.length).includes('/'))
      .sort();
  }

  function queryRef(collectionPath, filters = [], max = Infinity) {
    return {
      where: (field, op, value) => {
        if (op !== '==') throw new Error(`testFirestore: where op '${op}' is not modelled`);
        return queryRef(collectionPath, [...filters, { field, value }], max);
      },
      limit: (n) => queryRef(collectionPath, filters, n),
      async get() {
        const docs = directChildren(collectionPath)
          .filter((key) => filters.every((f) => store.get(key)[f.field] === f.value))
          .slice(0, max)
          .map(snapshotOf);
        return { empty: docs.length === 0, size: docs.length, docs };
      },
    };
  }

  function collectionRef(collectionPath) {
    return {
      ...queryRef(collectionPath),
      doc: (id) => docRef(`${collectionPath}/${id}`),
    };
  }

  let transactionChain = Promise.resolve();

  const db = {
    collection: (name) => collectionRef(name),

    async recursiveDelete(ref) {
      const prefix = `${ref.path}/`;
      for (const key of [...store.keys()]) {
        if (key === ref.path || key.startsWith(prefix)) store.delete(key);
      }
    },

    async runTransaction(fn) {
      const execute = async () => {
        stats.transactions += 1;
        const writes = [];
        let sawWrite = false;

        const transaction = {
          async get(ref) {
            if (sawWrite) {
              throw new Error(
                'testFirestore: transaction read after write — Firestore requires all reads ' +
                `before all writes (offending read: ${ref.path})`
              );
            }
            const data = store.get(ref.path);
            return {
              exists: data !== undefined,
              id: ref.id,
              data: () => (data === undefined ? undefined : { ...data }),
            };
          },
          set(ref, data, options) {
            sawWrite = true;
            writes.push({ kind: 'set', path: ref.path, data, merge: Boolean(options && options.merge) });
          },
          update(ref, data) {
            sawWrite = true;
            writes.push({ kind: 'update', path: ref.path, data });
          },
          delete(ref) {
            sawWrite = true;
            writes.push({ kind: 'delete', path: ref.path });
          },
        };

        const result = await fn(transaction);

        // Commit. Applied in declaration order, so a `set` earlier in the same transaction
        // satisfies a later `update` on the same path — as in production.
        const now = new Date('2026-09-05T00:00:00.000Z');
        for (const write of writes) {
          stats.writes += 1;
          if (write.kind === 'delete') {
            store.delete(write.path);
            continue;
          }
          const existing = store.get(write.path);
          if (write.kind === 'update') {
            if (existing === undefined) {
              throw new Error(
                `testFirestore: NOT_FOUND — update() on missing document ${write.path}. ` +
                'Real Firestore rejects this; the document must be created first.'
              );
            }
            store.set(write.path, materialize({ ...existing }, write.data, now));
            continue;
          }
          const base = write.merge && existing !== undefined ? { ...existing } : {};
          store.set(write.path, materialize(base, write.data, now));
        }

        return result;
      };

      const next = transactionChain.then(execute, execute);
      transactionChain = next;
      return next;
    },
  };

  return {
    /** Drop-in replacement for `require('firebase-admin/firestore')`. */
    module: { getFirestore: () => db, FieldValue, Timestamp: { now: () => new Date() } },
    /** Reads a document's committed data, or `undefined`. */
    read: (path) => {
      const data = store.get(path);
      return data === undefined ? undefined : { ...data };
    },
    exists: (path) => store.has(path),
    paths: () => [...store.keys()].sort(),
    stats,
  };
}

/**
 * Installs a fake into the module cache so that modules requiring
 * `firebase-admin/firestore` receive it.
 *
 * Must be called before the modules under test are required, and the require cache for
 * those modules must be cleared between installs — hence `freshRequire` below, which the
 * suites use so each test gets its own empty database instead of inheriting the previous
 * test's balances.
 */
function installFirestoreFake(seed) {
  const fake = createFirestoreFake(seed);
  const id = require.resolve('firebase-admin/firestore');
  require.cache[id] = {
    id,
    filename: id,
    loaded: true,
    children: [],
    paths: [],
    exports: fake.module,
  };
  return fake;
}

/**
 * Requires a module in this directory with its own fresh instance, bypassing the cache.
 * Services capture `getFirestore()` per call rather than at import time, so this is
 * belt-and-braces — but a service that ever memoizes the handle would otherwise leak
 * one test's database into the next, and that failure is confusing to diagnose.
 */
function freshRequire(relativePath) {
  const id = require.resolve(relativePath);
  delete require.cache[id];
  return require(id);
}

module.exports = { createFirestoreFake, installFirestoreFake, freshRequire, FieldValue };
