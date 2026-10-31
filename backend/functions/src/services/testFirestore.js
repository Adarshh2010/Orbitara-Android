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
const DELETE_FIELD = Symbol('deleteField');

/** Sentinel produced by `FieldValue.arrayUnion(...)`. */
class ArrayUnion {
  constructor(items) {
    this.items = items;
  }
}

/** Sentinel produced by `FieldValue.increment(n)`. */
class Increment {
  constructor(by) {
    this.by = by;
  }
}

const FieldValue = {
  increment: (by) => new Increment(by),
  serverTimestamp: () => SERVER_TIMESTAMP,
  delete: () => DELETE_FIELD,
  arrayUnion: (...items) => new ArrayUnion(items),
};

function applyValue(current, incoming, now) {
  if (incoming === SERVER_TIMESTAMP) return now;
  if (incoming instanceof ArrayUnion) {
    const base = Array.isArray(current) ? [...current] : [];
    for (const item of incoming.items) {
      if (!base.some((x) => JSON.stringify(x) === JSON.stringify(item))) base.push(item);
    }
    return base;
  }
  if (incoming instanceof Increment) {
    const base = typeof current === 'number' && Number.isFinite(current) ? current : 0;
    return base + incoming.by;
  }
  return incoming;
}

function isPlainMap(v) {
  return v !== null && typeof v === 'object' && Object.getPrototypeOf(v) === Object.prototype;
}

/**
 * Applies a patch. With `deep` (set with merge: true) nested maps are merged field by field
 * and sentinels inside them (increment, serverTimestamp) are resolved, as Firestore does;
 * without it (update, plain set) a nested map replaces the stored one.
 */
function materialize(target, patch, now, deep = false) {
  for (const [key, value] of Object.entries(patch)) {
    if (value === DELETE_FIELD) {
      delete target[key];
      continue;
    }
    if (isPlainMap(value)) {
      // Firestore merge writes replace an explicit empty map; a nonempty map merges leaves.
      const base = deep && Object.keys(value).length && isPlainMap(target[key]) ? { ...target[key] } : {};
      target[key] = materialize(base, value, now, deep);
      continue;
    }
    target[key] = applyValue(target[key], value, now);
  }
  return target;
}

let autoIdCounter = 0;
function autoId() {
  autoIdCounter += 1;
  return `auto${String(autoIdCounter).padStart(8, '0')}${Math.random().toString(36).slice(2, 8)}`;
}

/** Minimal Timestamp: fromMillis/fromDate/now and toMillis/toDate, like the SDK's. */
class FakeTimestamp {
  constructor(ms) { this.ms = ms; }
  toMillis() { return this.ms; }
  toDate() { return new Date(this.ms); }
  static fromMillis(ms) { return new FakeTimestamp(ms); }
  static fromDate(d) { return new FakeTimestamp(d.getTime()); }
  static now() { return new FakeTimestamp(Date.now()); }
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
      async listCollections() {
        const prefix = `${path}/`;
        const names = new Set([...store.keys()].filter((key) => key.startsWith(prefix)).map((key) => key.slice(prefix.length).split('/')[0]));
        return [...names].sort().map((name) => collectionRef(`${path}/${name}`));
      },
      async get() {
        return snapshotOf(path);
      },
      // Non-transactional writes, with the same NOT_FOUND rule as transactions.
      async set(data, options) {
        stats.writes += 1;
        const existing = store.get(path);
        const merge = Boolean(options && options.merge);
        const base = merge && existing !== undefined ? { ...existing } : {};
        store.set(path, materialize(base, data, commitNow(), merge));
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

  /** Documents in any collection with this id, at any depth (collectionGroup). */
  function groupChildren(collectionId) {
    return [...store.keys()]
      .filter((key) => {
        const parts = key.split('/');
        return parts.length >= 2 && parts.length % 2 === 0 && parts[parts.length - 2] === collectionId;
      })
      .sort();
  }

  /** Dotted field paths are read through nested maps, as Firestore does in queries. */
  function fieldOf(data, field) {
    if (field === '__name__') return undefined; // the document id: see fieldAt()
    return String(field).split('.').reduce((acc, k) => (acc == null ? undefined : acc[k]), data);
  }

  function comparable(v) {
    if (v instanceof Date) return v.getTime();
    if (v && typeof v.toMillis === 'function') return v.toMillis();
    return v;
  }

  /** Like fieldOf, but `__name__` (FieldPath.documentId()) resolves to the document id. */
  function fieldAt(key, field) {
    if (field === '__name__') return key.split('/').pop();
    return fieldOf(store.get(key), field);
  }

  function matches(data, f, key) {
    const left = comparable(key && f.field === '__name__' ? key.split('/').pop() : fieldOf(data, f.field));
    const right = Array.isArray(f.value) ? f.value.map(comparable) : comparable(f.value);
    switch (f.op) {
      case '==': return left === right;
      case '!=': return left !== undefined && left !== right;
      case '<': return left !== undefined && left < right;
      case '<=': return left !== undefined && left <= right;
      case '>': return left !== undefined && left > right;
      case '>=': return left !== undefined && left >= right;
      case 'in': return right.includes(left);
      case 'not-in': return left !== undefined && !right.includes(left);
      case 'array-contains': return Array.isArray(fieldOf(data, f.field)) && fieldOf(data, f.field).some((x) => comparable(x) === right);
      case 'array-contains-any': return Array.isArray(fieldOf(data, f.field)) && fieldOf(data, f.field).some((x) => right.includes(comparable(x)));
      default: throw new Error(`testFirestore: where op '${f.op}' is not modelled`);
    }
  }

  function queryRef(collectionPath, opts = {}) {
    const { filters = [], max = Infinity, skip = 0, order = [], group = false, after = null } = opts;
    const next = (patch) => queryRef(collectionPath, { filters, max, skip, order, group, after, ...patch });
    async function run() {
      let keys = group ? groupChildren(collectionPath) : directChildren(collectionPath);
      keys = keys.filter((key) => filters.every((f) => matches(store.get(key), f, key)));
      const compareTo = (key, values) => {
        for (let i = 0; i < order.length && i < values.length; i += 1) {
          const o = order[i];
          const x = comparable(fieldAt(key, o.field));
          const y = comparable(values[i]);
          if (x < y) return o.dir === 'desc' ? 1 : -1;
          if (x > y) return o.dir === 'desc' ? -1 : 1;
        }
        return 0;
      };
      if (order.length) {
        // Firestore omits documents that lack an orderBy field.
        keys = keys.filter((key) => order.every((o) => fieldAt(key, o.field) !== undefined));
        keys.sort((a, b) => compareTo(a, order.map((o) => fieldAt(b, o.field))));
      }
      if (after) {
        // startAfter(snapshot) or startAfter(...values) over the orderBy fields.
        const values = after.length === 1 && after[0] && after[0].ref && typeof after[0].data === 'function'
          ? order.map((o) => (o.field === '__name__' ? after[0].id : fieldOf(after[0].data(), o.field)))
          : after;
        keys = keys.filter((key) => compareTo(key, values) > 0);
      }
      return keys.slice(skip, skip + max);
    }
    return {
      where: (field, op, value) => next({ filters: [...filters, { field, op, value }] }),
      orderBy: (field, dir = 'asc') => next({ order: [...order, { field: String(field), dir }] }),
      startAfter: (...values) => next({ after: values }),
      limit: (n) => next({ max: n }),
      offset: (n) => next({ skip: n }),
      select: () => next({}),
      count: () => ({
        async get() {
          const keys = await run();
          return { data: () => ({ count: keys.length }) };
        },
      }),
      async get() {
        const docs = (await run()).map(snapshotOf);
        return { empty: docs.length === 0, size: docs.length, docs };
      },
    };
  }

  function collectionRef(collectionPath) {
    return {
      ...queryRef(collectionPath),
      id: collectionPath.split('/').at(-1),
      path: collectionPath,
      async listDocuments() {
        const prefix = `${collectionPath}/`;
        const ids = new Set([...store.keys()].filter((key) => key.startsWith(prefix)).map((key) => key.slice(prefix.length).split('/')[0]));
        return [...ids].sort((a, b) => Buffer.compare(Buffer.from(a), Buffer.from(b))).map((id) => docRef(`${collectionPath}/${id}`));
      },
      // No id → an auto id, as Firestore does (telemetry writes ai_calls/ops_errors this way).
      doc: (id) => docRef(`${collectionPath}/${id === undefined ? autoId() : id}`),
      async add(data) {
        const ref = docRef(`${collectionPath}/${autoId()}`);
        await ref.set(data);
        return ref;
      },
    };
  }

  let transactionChain = Promise.resolve();

  const db = {
    collection: (name) => collectionRef(name),
    doc: (path) => docRef(path),
    collectionGroup: (id) => queryRef(id, { group: true }),

    /** Batched writes, applied in order on commit. */
    batch() {
      const ops = [];
      return {
        set: (ref, data, options) => { ops.push(() => ref.set(data, options)); },
        update: (ref, data) => { ops.push(() => ref.update(data)); },
        delete: (ref) => { ops.push(() => ref.delete()); },
        async commit() {
          for (const op of ops) await op();
        },
      };
    },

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
              ref,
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
          store.set(write.path, materialize(base, write.data, now, write.merge));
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
    module: { getFirestore: () => db, FieldValue, FieldPath: { documentId: () => '__name__' }, Timestamp: FakeTimestamp },
    db,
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
