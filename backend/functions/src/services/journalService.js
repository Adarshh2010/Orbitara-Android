/** Versioned journals. Text is chunked; no journal history is trimmed to fit a single backup. */
const crypto = require('node:crypto');
const { getFirestore, FieldValue, FieldPath } = require('firebase-admin/firestore');

const hash = (s) => crypto.createHash('sha256').update(s, 'utf8').digest('hex');
const root = (uid) => getFirestore().collection('users').doc(uid);
const journal = (uid) => root(uid).collection('journal');
const validKey = (key) => typeof key === 'string' && /^[a-f0-9]{64}$/.test(key);
const iso = (v) => v && typeof v.toDate === 'function' ? v.toDate().toISOString()
  : v instanceof Date ? v.toISOString() : null;

function chunks(text) {
  const out = [];
  for (let start = 0; start < text.length;) {
    let end = Math.min(text.length, start + 50000);
    if (end < text.length && /[\uD800-\uDBFF]/.test(text[end - 1]) && /[\uDC00-\uDFFF]/.test(text[end])) end--;
    out.push(text.slice(start, end)); start = end;
  }
  return out;
}

function decodeLegacy(json) {
  let entries;
  try { entries = JSON.parse(json); } catch (_) {
    throw Object.assign(new Error('The legacy journal is not valid JSON'), { permanent: true });
  }
  if (!Array.isArray(entries)) throw Object.assign(new Error('The legacy journal is not an entry list'), { permanent: true });
  for (const e of entries) {
    if (!e || typeof e.id !== 'string' || !e.id || typeof e.content !== 'string'
      || typeof e.dateIso !== 'string' || !Number.isFinite(Date.parse(e.dateIso))) {
      throw Object.assign(new Error('The legacy journal contains an invalid entry'), { permanent: true });
    }
  }
  return entries;
}

async function preserveLegacy(uid, entry, { deleted = false, sourceAtMs = 0, eventId = '' } = {}) {
  const db = getFirestore();
  const payload = deleted ? '' : JSON.stringify([entry]);
  const revisionId = `legacy_${hash(`${entry.id}:${payload}:${sourceAtMs}:${deleted ? eventId : ''}`)}`;
  const ref = journal(uid).doc(hash(entry.id));
  const version = ref.collection('versions').doc(revisionId);
  if ((await version.get()).exists) return;
  const parts = chunks(payload);
  for (let start = 0; start < parts.length; start += 20) {
    // Reading the account in the same transaction prevents a delayed trigger from
    // recreating chunks after account erasure has deleted the parent document.
    const kept = await db.runTransaction(async (tx) => {
      const account = await tx.get(root(uid));
      if (!account.exists || account.data().status === 'deleted') return false;
      parts.slice(start, start + 20).forEach((text, n) => tx.set(version.collection('chunks').doc(String(start + n)), { text }));
      return true;
    });
    if (!kept) return;
  }
  const data = {
    formatVersion: 1, entryId: entry.id, revisionId, deleted,
    chunkCount: parts.length, payloadHash: hash(payload), dateIso: entry.dateIso,
    moodName: typeof entry.moodName === 'string' ? entry.moodName : 'CALM',
    excerpt: deleted ? '' : entry.content.slice(0, 240), origin: 'legacy', legacyWriteAtMs: sourceAtMs,
    updatedAt: FieldValue.serverTimestamp(),
  };
  await db.runTransaction(async (tx) => {
    const [head, seen, account] = await Promise.all([tx.get(ref), tx.get(version), tx.get(root(uid))]);
    if (!account.exists || account.data().status === 'deleted') return;
    if (seen.exists) return;
    tx.set(version, data);
    const before = head.exists ? head.data() : null;
    if (!before || (before.origin === 'legacy' && (before.legacyWriteAtMs || 0) <= sourceAtMs)) tx.set(ref, data);
  });
}

/** Safe for duplicate/out-of-order triggers and for on-demand migration of existing accounts. */
async function ingestLegacy(uid, before, after, { sourceAtMs = 0, eventId = '' } = {}) {
  if (typeof after !== 'string' || before === after) return;
  const account = await root(uid).get();
  if (!account.exists || account.data().status === 'deleted') return;
  const entries = decodeLegacy(after);
  for (const entry of entries) await preserveLegacy(uid, entry, { sourceAtMs, eventId });
  // Older clients trim this list to a byte budget. Absence is NOT a deletion.
  // Explicit deletions arrive through the new per-entry app protocol only.
}

async function migrateLegacy(uid) {
  const ref = root(uid);
  const [backup, marker] = await Promise.all([
    ref.collection('backups').doc('latest').get(), ref.collection('journalState').doc('legacy').get(),
  ]);
  const json = backup.exists ? backup.data().journal : null;
  if (typeof json !== 'string' || !json.trim()) return;
  const fingerprint = hash(json);
  if (marker.exists && marker.data().fingerprint === fingerprint) return;
  const sourceAtMs = backup.updateTime?.toMillis?.() || backup.data().updatedAt?.toMillis?.() || 0;
  await ingestLegacy(uid, null, json, { sourceAtMs });
  await getFirestore().runTransaction(async (tx) => {
    const account = await tx.get(ref);
    if (account.exists && account.data().status !== 'deleted')
      tx.set(ref.collection('journalState').doc('legacy'), { fingerprint, migratedAt: FieldValue.serverTimestamp() });
  });
}

function summary(doc) {
  const d = doc.data();
  return { key: doc.id, entryId: d.entryId, revisionId: d.revisionId, dateIso: d.dateIso,
    moodName: d.moodName, excerpt: d.excerpt, deleted: d.deleted === true,
    updatedAt: iso(d.updatedAt), chunkCount: d.chunkCount, source: d.origin || 'app' };
}

async function list(uid, { cursor, limit = 20 } = {}) {
  const n = Math.max(1, Math.min(50, Math.trunc(Number(limit)) || 20));
  let q = journal(uid).orderBy(FieldPath.documentId()).limit(n + 1);
  if (cursor) {
    if (!validKey(cursor)) throw Object.assign(new Error('Invalid journal cursor'), { status: 400 });
    q = q.startAfter(cursor);
  }
  const page = await q.get();
  const docs = page.docs.slice(0, n);
  return { items: docs.map(summary), nextCursor: page.docs.length > n ? docs.at(-1).id : null };
}

async function read(uid, key, { revisionId, chunk = 0 } = {}) {
  if (!validKey(key)) throw Object.assign(new Error('Invalid journal entry'), { status: 400 });
  const ref = journal(uid).doc(key);
  const head = await ref.get();
  if (!head.exists) return null;
  const revision = revisionId || head.data().revisionId;
  if (!/^[a-zA-Z0-9_-]{1,100}$/.test(revision)) throw Object.assign(new Error('Invalid journal revision'), { status: 400 });
  const version = await ref.collection('versions').doc(revision).get();
  if (!version.exists) throw new Error('The saved journal version is unavailable');
  const d = version.data();
  const count = d.chunkCount;
  if (!Number.isInteger(count) || count < 0 || count > 100000) throw new Error('Invalid journal payload');
  const start = Number(chunk);
  if (!Number.isInteger(start) || start < 0 || start > count) throw Object.assign(new Error('Invalid journal chunk'), { status: 400 });
  const end = Math.min(count, start + 10);
  const pieces = await Promise.all(Array.from({ length: end - start }, (_, i) =>
    version.ref.collection('chunks').doc(String(start + i)).get()));
  if (pieces.some((p) => !p.exists || typeof p.data().text !== 'string')) throw new Error('The cloud journal is incomplete');
  const payload = pieces.map((p) => p.data().text).join('');
  if (start === 0 && end === count && hash(payload) !== d.payloadHash) throw new Error('The cloud journal failed its integrity check');
  return { ...summary(head), revisionId: revision, deleted: d.deleted === true,
    payload, payloadHash: d.payloadHash, nextChunk: end < count ? end : null };
}

async function versions(uid, key) {
  if (!validKey(key)) throw Object.assign(new Error('Invalid journal entry'), { status: 400 });
  const { allDocuments, requiredRead } = require('../admin/dataReads');
  const page = await requiredRead('Journal version history', () => allDocuments(journal(uid).doc(key).collection('versions')
    .select('updatedAt', 'deleted', 'origin').orderBy('updatedAt', 'desc'), { idDirection: 'desc' }));
  return { items: page.docs.map((d) => ({ revisionId: d.id, deleted: d.data().deleted === true,
    updatedAt: iso(d.data().updatedAt), source: d.data().origin || 'app' })) };
}

module.exports = { hash, chunks, decodeLegacy, ingestLegacy, migrateLegacy, list, read, versions };
