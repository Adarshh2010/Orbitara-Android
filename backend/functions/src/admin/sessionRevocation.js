const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const { allDocuments } = require('./dataReads');

const missingUser = (error) => error?.code === 'auth/user-not-found';
const validUid = (uid) => typeof uid === 'string' && uid.length > 0 && uid.length <= 128 && !uid.includes('/');

/** Revocation is a real Firebase action; session documents are only observation history. */
async function revokeSessions({ uid, email, by, now = Date.now() }) {
  const auth = getAuth(); const db = getFirestore();
  const result = { status: 'complete', authLookup: uid ? 'not_needed' : 'complete', sessionLookup: 'complete',
    authAccountsRevoked: 0, authAccountsMissing: 0, authRevocationFailures: 0,
    sessionRecordsFound: null, sessionRecordsUpdated: 0, sessionRecordsMissing: 0, sessionRecordFailures: 0 };
  const uids = new Set(uid ? [uid] : []);
  let records = [];
  // The Auth lookup covers an administrator who never completed the dashboard ping.
  if (!uid) {
    try { const user = await auth.getUserByEmail(email); if (validUid(user.uid)) uids.add(user.uid); else result.authLookup = 'unavailable'; }
    catch (error) { if (!missingUser(error)) result.authLookup = 'unavailable'; }
  }
  try {
    records = (await allDocuments(db.collection('admin_sessions').where(uid ? 'uid' : 'email', '==', uid || email))).docs;
    result.sessionRecordsFound = records.length;
    for (const doc of records) if (validUid(doc.data().uid)) uids.add(doc.data().uid);
  } catch (_) { result.sessionLookup = 'unavailable'; }
  const successful = new Set();
  // Small concurrent batches keep an unusually large history from flooding Firebase.
  const ids = [...uids];
  for (let offset = 0; offset < ids.length; offset += 10) {
    await Promise.all(ids.slice(offset, offset + 10).map(async (id) => {
      try { await auth.revokeRefreshTokens(id); result.authAccountsRevoked++; successful.add(id); }
      catch (error) {
        if (missingUser(error)) { result.authAccountsMissing++; successful.add(id); }
        else result.authRevocationFailures++;
      }
    }));
  }
  for (let offset = 0; offset < records.length; offset += 20) {
    await Promise.all(records.slice(offset, offset + 20).map(async (doc) => {
      if (!successful.has(doc.data().uid)) return;
      try { await doc.ref.update({ revokedAtMs: now, revokedBy: by }); result.sessionRecordsUpdated++; }
      catch (error) {
        if (error.code === 5 || error.code === 'not-found') result.sessionRecordsMissing++;
        else result.sessionRecordFailures++;
      }
    }));
  }
  if (result.authLookup === 'unavailable' || result.sessionLookup === 'unavailable'
    || result.authRevocationFailures || result.sessionRecordFailures
    || records.some((d) => !validUid(d.data().uid))) result.status = 'partial';
  return result;
}

function revocationHint(result) {
  if (result.authLookup === 'unavailable' || result.authRevocationFailures) return 'Some account sign-outs could not be confirmed. Retry sign-out.';
  if (result.sessionLookup === 'unavailable' || result.sessionRecordFailures) return 'Account sign-out requests completed, but some session-history records could not be checked or updated. Retry to finish recording the result.';
  if (result.status === 'partial') return 'Some session records have no usable account ID. The result is incomplete.';
  return result.authAccountsRevoked ? 'Firebase confirmed account-wide token revocation. Devices must sign in again.'
    : 'No existing Firebase account was found to sign out.';
}

module.exports = { revokeSessions, revocationHint };
