/**
 * Versioned server config documents in `remote_config/{docId}` (app, flags, paywall).
 *
 * Each write keeps the previous document in `remote_config/{docId}/history/{version}`, so a
 * bad change can be inspected and rolled back by hand, and every write carries who and why.
 * Writes are transactional: two admins saving at once cannot silently drop each other's
 * history entry.
 */

const { getFirestore } = require('firebase-admin/firestore');

function docRef(docId) {
  return getFirestore().collection('remote_config').doc(docId);
}

async function readConfigDoc(docId) {
  const snap = await docRef(docId).get();
  return snap.exists ? snap.data() : null;
}

/**
 * Replaces `remote_config/{docId}` with `mutate(current)` and files the previous version.
 *
 * @param {string} docId
 * @param {(current: object|null) => object} mutate returns the new document body (without meta)
 * @param {{ by: string, reason?: string }} meta
 * @returns {Promise<object>} the stored document
 */
async function writeConfigDoc(docId, mutate, { by, reason = '' }) {
  const db = getFirestore();
  const ref = docRef(docId);
  return db.runTransaction(async (t) => {
    const snap = await t.get(ref);
    const current = snap.exists ? snap.data() : null;
    const body = mutate(current);
    const version = (current && Number(current.version)) ? Number(current.version) + 1 : 1;
    if (current) {
      const prevVersion = Number(current.version) || 0;
      t.set(ref.collection('history').doc(String(prevVersion).padStart(6, '0')), {
        ...current,
        supersededAt: new Date().toISOString(),
        supersededBy: by,
        supersedeReason: String(reason).slice(0, 500),
      });
    }
    const stored = { ...body, version, updatedAt: new Date().toISOString(), updatedBy: by };
    t.set(ref, stored);
    return stored;
  });
}

module.exports = { readConfigDoc, writeConfigDoc };
