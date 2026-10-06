/**
 * Append-only audit log for the Control Center (`admin_audit`).
 *
 * Every mutating admin action and every sensitive read (birth data reveal, exports) is
 * written here: who, did what, to which target, when, from which IP and device. Entries
 * are never updated or deleted by the API, and Firestore rules deny all client access.
 */

const crypto = require('node:crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');

function clip(value, max) {
  return String(value == null ? '' : value).slice(0, max);
}

/** Small JSON only: anything larger than 4 KB is replaced by a marker, never cut mid-way. */
function smallMeta(meta) {
  try {
    const text = JSON.stringify(meta || {});
    return text.length <= 4000 ? JSON.parse(text) : { truncated: true };
  } catch (_) {
    return { unserializable: true };
  }
}

/**
 * @param {object} req Express request carrying req.admin (set by requireAdmin)
 * @param {string} action e.g. 'users.block', 'paywall.update'
 * @param {object} [details]
 * @param {string} [details.target] e.g. 'user:abc', 'paywall:pro'
 * @param {string} [details.reason]
 * @param {object} [details.meta] small JSON (before/after summaries); never secrets or PII
 */
async function audit(req, action, { target = '', reason = '', meta = {} } = {}) {
  const admin = req.admin || {};
  const entry = {
    id: crypto.randomUUID(),
    at: FieldValue.serverTimestamp(),
    atMs: Date.now(),
    actorEmail: clip(admin.email, 320),
    actorUid: clip(admin.uid, 128),
    actorRole: clip(admin.role, 40),
    action: clip(action, 80),
    target: clip(target, 200),
    reason: clip(reason, 500),
    meta: smallMeta(meta),
    ip: clip(req.ip, 64),
    userAgent: clip(req.headers && req.headers['user-agent'], 300),
  };
  try {
    await getFirestore().collection('admin_audit').doc(entry.id).set(entry);
  } catch (error) {
    // An action whose audit entry cannot be written must not silently succeed elsewhere;
    // callers that need that guarantee use auditOrFail.
    console.error('Audit write failed:', error.message);
  }
  return entry;
}

/** Same as audit(), but throws when the entry cannot be stored (destructive actions). */
async function auditOrFail(req, action, details) {
  const admin = req.admin || {};
  const entry = {
    id: crypto.randomUUID(),
    at: FieldValue.serverTimestamp(),
    atMs: Date.now(),
    actorEmail: clip(admin.email, 320),
    actorUid: clip(admin.uid, 128),
    actorRole: clip(admin.role, 40),
    action: clip(action, 80),
    target: clip(details && details.target, 200),
    reason: clip(details && details.reason, 500),
    meta: smallMeta(details && details.meta),
    ip: clip(req.ip, 64),
    userAgent: clip(req.headers && req.headers['user-agent'], 300),
  };
  await getFirestore().collection('admin_audit').doc(entry.id).set(entry);
  return entry;
}

module.exports = { audit, auditOrFail };
