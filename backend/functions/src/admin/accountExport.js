/** Account export in bounded pages. Cursors contain paths, never customer content.
 * Every cursor frame is checked against the authenticated account and current permissions.
 * Subcollection discovery includes missing parent documents (Firestore listDocuments).
 */
const { getFirestore, FieldPath } = require('firebase-admin/firestore');
const { getAuth } = require('firebase-admin/auth');
const crypto = require('node:crypto');
const { AdminInputError, BIRTH_FIELDS, toMs } = require('./userData');
const { requiredRead, AdminDataError } = require('./dataReads');
const { uidHash } = require('../telemetry/util');
const { RETENTION_MS } = require('../services/askLogService');

const OWNED = ['payment_events', 'report_jobs', 'report_sources', 'manual_grants', 'notification_deliveries', 'notification_copy', 'referralCodes'];
const FIXED = ['subscriptions', 'referrals', 'rate_limits', 'wallets', 'entitlements'];
const escape = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
const copyId = (uid, id) => new RegExp(`^${escape(uid)}_\\d{4}-\\d{2}-\\d{2}$`).test(id);
function sign(payload) {
  const key = require('../envSecret').envSecret('BACKEND_API_KEY');
  if (!key) throw new AdminDataError('Export signing is unavailable. Configure the backend signing secret before exporting.');
  return crypto.createHmac('sha256', key).update(`account-export-v2|${payload}`).digest('base64url');
}

function json(value, includeBirthData) {
  if (value == null || typeof value !== 'object') {
    // Old backups contain JSON encoded inside strings. Preserve the encoding after redaction.
    if (!includeBirthData && typeof value === 'string' && /^[\s]*[\[{]/.test(value)) {
      try { return JSON.stringify(json(JSON.parse(value), false)); } catch (_) { /* ordinary text */ }
    }
    return value;
  }
  if (value instanceof Date) return value.toISOString();
  if (typeof value.toDate === 'function') return value.toDate().toISOString();
  if (Buffer.isBuffer(value)) return { encoding: 'base64', bytes: value.toString('base64') };
  if (typeof value.path === 'string' && typeof value.get === 'function') return { firestorePath: value.path };
  if (typeof value.latitude === 'number' && typeof value.longitude === 'number') return { latitude: value.latitude, longitude: value.longitude };
  if (Array.isArray(value)) return value.map((v) => json(v, includeBirthData));
  return Object.fromEntries(Object.entries(value).filter(([key]) => includeBirthData || !BIRTH_FIELDS.has(key))
    .map(([key, v]) => [key, json(v, includeBirthData)]));
}

function queries(uid, { includeAskData, includeAiTelemetry }) {
  const out = Object.fromEntries(OWNED.map((name) => [name, ['uid', uid]]));
  out.notification_copy_legacy = [FieldPath.documentId(), uid];
  out.admin_audit = ['target', `user:${uid}`];
  if (includeAskData) out.ask_logs = ['uid', uid];
  if (includeAiTelemetry) out.ai_calls = ['uidHash', uidHash(uid)];
  return out;
}

function validateFrame(frame, uid, allowed) {
  if (!frame || typeof frame !== 'object') throw new AdminInputError('Invalid export cursor.');
  if (frame.after != null && (typeof frame.after !== 'string' || frame.after.includes('/') || frame.after.length > 1500)) throw new AdminInputError('Invalid export continuation.');
  if (frame.t === 'query') {
    if (!Object.hasOwn(allowed, frame.key) || (frame.after && (typeof frame.after !== 'string' || frame.after.includes('/')))) throw new AdminInputError('Invalid export cursor scope.');
    return;
  }
  if (!['doc', 'col'].includes(frame.t)) throw new AdminInputError('Invalid export cursor frame.');
  const p = frame.p;
  if (typeof p !== 'string' || p.length > 6000 || p.split('/').some((part) => !part || part === '.' || part === '..')) throw new AdminInputError('Invalid export path.');
  if ((frame.t === 'doc' && p.split('/').length % 2 !== 0) || (frame.t === 'col' && p.split('/').length % 2 !== 1)) throw new AdminInputError('Invalid export path type.');
  if (p === `users/${uid}` || p.startsWith(`users/${uid}/`)) return;
  const [collection, id, ...rest] = p.split('/');
  if ((!FIXED.includes(collection) && !Object.hasOwn(allowed, collection)) || (frame.t === 'col' && !rest.length)) throw new AdminInputError('Invalid export document.');
  if (FIXED.includes(collection) && id !== uid) throw new AdminInputError('Invalid export account.');
}

async function exportPage({ uid, includeBirthData = false, includeAskData = false, includeAiTelemetry = false, cursor }) {
  const db = getFirestore();
  const scope = { includeBirthData, includeAskData, includeAiTelemetry };
  const allowed = queries(uid, scope);
  let state;
  if (cursor) {
    try {
      if (typeof cursor !== 'string' || cursor.length > 250000) throw new Error();
      const [payload, signature, extra] = cursor.split('.');
      const expected = sign(payload);
      if (extra || !signature || signature.length !== expected.length || !crypto.timingSafeEqual(Buffer.from(signature), Buffer.from(expected))) throw new Error();
      state = JSON.parse(Buffer.from(payload, 'base64url').toString('utf8'));
      if (state.uid !== uid || JSON.stringify(state.scope) !== JSON.stringify(scope) || !Array.isArray(state.frames)
        || state.frames.length > 1000 || !Number.isFinite(state.startedAtMs) || state.startedAtMs > Date.now() + 60000 || Date.now() - state.startedAtMs > 86400000) throw new Error();
    } catch (error) { if (error instanceof AdminDataError) throw error; throw new AdminInputError('This export cursor is invalid or expired. Start the export again.'); }
  } else {
    state = { uid, scope, startedAtMs: Date.now(), frames: [
      ...Object.keys(allowed).map((key) => ({ t: 'query', key })),
      ...FIXED.map((name) => ({ t: 'doc', p: `${name}/${uid}` })), { t: 'doc', p: `users/${uid}` },
    ] };
  }
  state.frames.forEach((frame) => validateFrame(frame, uid, allowed));
  const records = [];
  const cached = new Map();
  let bytes = 0;
  let steps = 0;
  while (state.frames.length && records.length < 50 && bytes < 1500000 && steps++ < 150) {
    const frame = state.frames.pop();
    validateFrame(frame, uid, allowed);
    if (frame.t === 'query') {
      const collection = frame.key === 'notification_copy_legacy' ? 'notification_copy' : frame.key;
      let q = db.collection(collection);
      if (frame.key === 'notification_copy_legacy') q = q.where(FieldPath.documentId(), '>=', `${uid}_`).where(FieldPath.documentId(), '<', `${uid}_\uf8ff`);
      else q = q.where(allowed[frame.key][0], '==', allowed[frame.key][1]);
      q = q.orderBy(FieldPath.documentId()).limit(50);
      if (frame.after) q = q.startAfter(frame.after);
      const page = await requiredRead('Export records', () => q.get());
      if (page.size === 50) state.frames.push({ ...frame, after: page.docs.at(-1).id });
      for (const doc of page.docs.slice().reverse()) {
        if (frame.key === 'notification_copy_legacy' && (!copyId(uid, doc.id) || doc.data().uid)) continue;
        cached.set(doc.ref.path, doc); state.frames.push({ t: 'doc', p: doc.ref.path });
      }
    } else if (frame.t === 'col') {
      if (!frame.p.startsWith(`users/${uid}/`)) {
        const [collection, id] = frame.p.split('/');
        if (!FIXED.includes(collection)) {
          const anchor = await requiredRead('Export subcollection ownership', () => db.doc(`${collection}/${id}`).get());
          const raw = anchor.exists ? anchor.data() : null;
          const owned = collection === 'admin_audit' ? raw?.target === `user:${uid}` : collection === 'ai_calls' ? includeAiTelemetry && raw?.uidHash === uidHash(uid)
            : collection === 'notification_copy' ? raw?.uid === uid || (!raw?.uid && copyId(uid, id)) : raw?.uid === uid;
          if (!owned) throw new AdminInputError('The export cursor includes a collection outside this account.');
        }
      }
      // listDocuments includes a deleted/missing parent with live child collections.
      const refs = await requiredRead('Export subcollections', () => db.collection(frame.p).listDocuments());
      const selected = refs.filter((r) => !frame.after || Buffer.compare(Buffer.from(r.id), Buffer.from(frame.after)) > 0).slice(0, 50);
      if (selected.length === 50) state.frames.push({ ...frame, after: selected.at(-1).id });
      state.frames.push(...selected.slice().reverse().map((r) => ({ t: 'doc', p: r.path })));
    } else {
      const ref = db.doc(frame.p);
      const snap = cached.get(frame.p) || await requiredRead('Export document', () => ref.get());
      const raw = snap.exists ? snap.data() : null;
      const [collection, id] = frame.p.split('/');
      let owner = raw;
      if (collection !== 'users' && frame.p.split('/').length > 2) {
        const parent = await requiredRead('Export record ownership', () => db.doc(`${collection}/${id}`).get());
        owner = parent.exists ? parent.data() : null;
      }
      if (collection !== 'users' && !FIXED.includes(collection)) {
        if (!owner) continue;
        const owned = collection === 'admin_audit' ? owner?.target === `user:${uid}`
          : collection === 'ai_calls' ? includeAiTelemetry && owner?.uidHash === uidHash(uid)
          : collection === 'notification_copy' ? owner?.uid === uid || (!owner?.uid && copyId(uid, id)) : owner?.uid === uid;
        if (!owned) throw new AdminInputError('The export cursor includes a record outside this account.');
      }
      if (collection === 'ask_logs' && !(Number(owner?.atMs) >= Date.now() - RETENTION_MS)) continue;
      if (collection === 'report_sources' && !(toMs(owner?.expireAt) > Date.now())) continue;
      if (raw) {
        const value = json(raw, includeBirthData);
        if (collection === 'report_sources' && !includeBirthData) delete value.facts;
        if (!includeAskData && frame.p.startsWith(`users/${uid}/ledger/`) && /ASK|PALMISTRY/i.test(String(raw.reason))) delete value.response;
        const record = { path: frame.p, data: value };
        records.push(record); bytes += Buffer.byteLength(JSON.stringify(record));
      }
      const cols = await requiredRead('Export collection discovery', () => ref.listCollections());
      state.frames.push(...cols.slice().reverse().map((c) => ({ t: 'col', p: c.path })));
    }
  }
  let auth;
  if (!cursor) {
    auth = await requiredRead('Authentication account', async () => {
      try {
        const u = await getAuth().getUser(uid);
        return json({ uid: u.uid, email: u.email || null, displayName: u.displayName || null, emailVerified: u.emailVerified === true,
          phoneNumber: u.phoneNumber || null, photoURL: u.photoURL || null, tenantId: u.tenantId || null,
          disabled: u.disabled === true, metadata: u.metadata || null, providerData: u.providerData || [],
          tokensValidAfterTime: u.tokensValidAfterTime || null, customClaims: u.customClaims || null }, includeBirthData);
      } catch (error) { if (error.code === 'auth/user-not-found') return { status: 'not_found' }; throw error; }
    });
  }
  const payload = state.frames.length ? Buffer.from(JSON.stringify(state)).toString('base64url') : null;
  return { uid, format: 'orbitara-account-export-v2', scope, startedAt: new Date(state.startedAtMs).toISOString(), observedAt: new Date().toISOString(),
    records, ...(auth ? { auth } : {}), complete: state.frames.length === 0,
    nextCursor: payload ? `${payload}.${sign(payload)}` : null,
    notes: ['Records are read over the export interval, not an atomic snapshot. Aggregate statistics, credentials and other accounts are outside this account export.',
      ...(!includeBirthData ? ['Structured birth fields and retained retry facts are excluded. Free-text entries can still contain personal details.'] : []),
      ...(!includeAskData ? ['Private Ask questions and answers are excluded from this export scope.'] : []),
      ...(!includeAiTelemetry ? ['AI-call metadata is excluded because this administrator does not have ai.read.'] : [])] };
}

async function fullExport(options) {
  const data = { uid: options.uid, collections: {}, documents: [] };
  let cursor;
  do {
    const page = await exportPage({ ...options, cursor });
    data.exportedAt = page.observedAt; data.startedAt = page.startedAt; data.scope = page.scope; data.notes = page.notes;
    if (page.auth) data.auth = page.auth;
    for (const record of page.records) {
      data.documents.push(record);
      const parts = record.path.split('/');
      if (parts.length === 2 && parts[0] === 'users') data.profile = record.data;
      else {
        const name = parts[0] === 'users' ? parts[2] : parts[0];
        (data.collections[name] ||= []).push({ id: parts.at(-1), path: record.path, ...record.data });
      }
    }
    cursor = page.nextCursor;
  } while (cursor);
  // Retain the readable current-entry view for older export consumers. The complete
  // immutable manifests, versions, and chunks remain in documents even if decoding fails.
  const stored = new Map(data.documents.map((r) => [r.path, r.data]));
  const heads = data.documents.filter((r) => r.path.startsWith(`users/${options.uid}/journal/`) && r.path.split('/').length === 4);
  data.collections.journal = heads.map(({ path, data: head }) => {
    if (head.deleted) return { key: path.split('/').at(-1), ...head, entries: [] };
    try {
      const versionPath = `${path}/versions/${head.revisionId}`;
      const version = stored.get(versionPath);
      const pieces = data.documents.filter((r) => r.path.startsWith(`${versionPath}/chunks/`) && r.path.split('/').length === 8)
        .sort((a, b) => Number(a.path.split('/').at(-1)) - Number(b.path.split('/').at(-1)));
      if (!version || pieces.length !== version.chunkCount || pieces.some((r, i) => r.path.split('/').at(-1) !== String(i) || typeof r.data.text !== 'string')) throw new Error();
      const payload = pieces.map((r) => r.data.text).join('');
      return { key: path.split('/').at(-1), ...head, entries: require('../services/journalService').decodeLegacy(payload) };
    } catch (_) {
      return { key: path.split('/').at(-1), ...head, entries: null, decodeStatus: 'unavailable', note: 'Stored journal data could not be decoded. Its original records are preserved in documents.' };
    }
  });
  data.complete = true;
  return data;
}

module.exports = { exportPage, fullExport, json };
