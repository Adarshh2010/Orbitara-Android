/**
 * Account status (active / blocked / deleted) and erasure.
 *
 * - `users/{uid}.status` is server-only (not in the rules' client allowlist). A blocked or
 *   soft-deleted account gets 403 on every user route; the status is cached per instance
 *   for STATUS_CACHE_MS so the check is not a Firestore read per request.
 * - Soft delete keeps the data for GRACE_DAYS (so a mistaken delete can be restored) and
 *   disables the Firebase Auth user. `purgeDeletedUsers` then erases accounts whose grace
 *   period has passed, with the same erasure the app's own "delete my account" uses.
 */

const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const { uidHash } = require('./paymentEventsService');

const STATUS_CACHE_MS = 60 * 1000;
const GRACE_DAYS = 30;
const SUSPENDED_ERROR = 'This account is suspended. Contact support.';

const statusCache = new Map(); // uid -> { at, status }

function clearStatusCache(uid) {
  if (uid) statusCache.delete(uid);
  else statusCache.clear();
}

/** 'active' | 'blocked' | 'deleted'. Fails open: a read error is treated as active. */
async function accountStatus(uid) {
  const cached = statusCache.get(uid);
  if (cached && Date.now() - cached.at < STATUS_CACHE_MS) return cached.status;
  let status = 'active';
  try {
    const snap = await getFirestore().collection('users').doc(uid).get();
    const s = snap.exists ? snap.data().status : null;
    if (s === 'blocked' || s === 'deleted') status = s;
  } catch (error) {
    console.error('Account status read failed:', error.message);
    return 'active';
  }
  if (statusCache.size > 50_000) statusCache.clear();
  statusCache.set(uid, { at: Date.now(), status });
  return status;
}

/** Express middleware for user routes. */
async function enforceAccountStatus(req, res, next) {
  const uid = req.user && req.user.uid;
  if (!uid || req.user.isService) return next();
  const status = await accountStatus(uid);
  if (status === 'blocked' || status === 'deleted') {
    return res.status(403).json({ error: SUSPENDED_ERROR, blocked: true });
  }
  return next();
}

/**
 * Complete erasure of one account (GDPR Art. 17, CCPA, Google Play account deletion):
 * the profile with every subcollection, the referral record and owned codes, the
 * server-side records keyed to the user, and the Firebase Auth user. Payment events are
 * kept as accounting records with the uid replaced by a one-way hash.
 */
async function eraseAccountData(uid, { deleteAuthUser = true } = {}) {
  const db = getFirestore();
  // Fence journal writers before recursively removing their documents and versions.
  const account = db.collection('users').doc(uid);
  if ((await account.get()).exists) await account.set({ status: 'deleted' }, { merge: true });
  await db.recursiveDelete(db.collection('users').doc(uid));

  const referralDoc = db.collection('referrals').doc(uid);
  if ((await referralDoc.get()).exists) await referralDoc.delete();

  const ownedCodes = await db.collection('referralCodes').where('uid', '==', uid).get();
  await Promise.all(ownedCodes.docs.map((doc) => doc.ref.delete()));

  // Server-side records added for the Control Center.
  const subscription = db.collection('subscriptions').doc(uid);
  if ((await subscription.get()).exists) await subscription.delete();
  const jobs = await db.collection('report_jobs').where('uid', '==', uid).get();
  await Promise.all(jobs.docs.map((doc) => doc.ref.delete()));
  const sources = await db.collection('report_sources').where('uid', '==', uid).get();
  await Promise.all(sources.docs.map((doc) => doc.ref.delete()));
  const grants = await db.collection('manual_grants').where('uid', '==', uid).get();
  await Promise.all(grants.docs.map((doc) => doc.ref.delete()));
  // Push records and the day's written notification lines (which carry the reader's name and
  // recent questions). Notification lines are keyed `${uid}_${date}`.
  const deliveries = await db.collection('notification_deliveries').where('uid', '==', uid).get();
  await Promise.all(deliveries.docs.map((doc) => doc.ref.delete()));
  const copies = await db.collection('notification_copy').where('uid', '==', uid).get();
  await Promise.all(copies.docs.map((doc) => doc.ref.delete()));
  const askLogs = await db.collection('ask_logs').where('uid', '==', uid).get();
  await Promise.all(askLogs.docs.map((doc) => doc.ref.delete()));
  // Lines written before they carried a uid field: the recent days, by id.
  for (let d = -8; d <= 2; d += 1) {
    const day = new Date(Date.now() + d * 86_400_000).toISOString().slice(0, 10);
    await db.collection('notification_copy').doc(`${uid}_${day}`).delete().catch(() => {});
  }
  // The per-minute burst counters (burstGuard).
  await db.collection('rate_limits').doc(uid).delete().catch(() => {});
  const payments = await db.collection('payment_events').where('uid', '==', uid).get();
  const hashed = `erased:${uidHash(uid)}`;
  await Promise.all(payments.docs.map((doc) => doc.ref.set({ uid: hashed }, { merge: true })));

  if (deleteAuthUser) {
    try {
      await getAuth().deleteUser(uid);
    } catch (error) {
      if (!(error && error.code === 'auth/user-not-found')) throw error;
    }
  }
  clearStatusCache(uid);
}

async function setAuthDisabled(uid, disabled) {
  try {
    await getAuth().updateUser(uid, { disabled });
    return true;
  } catch (error) {
    console.error(`Auth ${disabled ? 'disable' : 'enable'} failed for ${uid}:`, error.message);
    return false;
  }
}

/** Soft delete: status 'deleted', grace period, Auth user disabled. */
async function softDeleteUser(uid, { by, reason } = {}) {
  const now = Date.now();
  const hardDeleteAfterMs = now + GRACE_DAYS * 24 * 3600 * 1000;
  await getFirestore().collection('users').doc(uid).set({
    status: 'deleted',
    deletedAt: new Date(now),
    deletedAtMs: now,
    deletedBy: by || null,
    statusReason: reason ? String(reason).slice(0, 300) : null,
    hardDeleteAfter: new Date(hardDeleteAfterMs),
    hardDeleteAfterMs,
  }, { merge: true });
  clearStatusCache(uid);
  const authDisabled = await setAuthDisabled(uid, true);
  if (authDisabled) await getAuth().revokeRefreshTokens(uid).catch(() => {});
  return { hardDeleteAfterMs, authDisabled };
}

async function restoreUser(uid) {
  await getFirestore().collection('users').doc(uid).set({
    status: 'active',
    deletedAt: null,
    deletedAtMs: null,
    hardDeleteAfter: null,
    hardDeleteAfterMs: null,
    statusReason: null,
  }, { merge: true });
  clearStatusCache(uid);
  const authEnabled = await setAuthDisabled(uid, false);
  return { authEnabled };
}

async function setBlocked(uid, blocked, { by, reason } = {}) {
  const now = Date.now();
  await getFirestore().collection('users').doc(uid).set(blocked
    ? { status: 'blocked', blockedAtMs: now, blockedBy: by || null, blockedReason: reason ? String(reason).slice(0, 300) : null }
    : { status: 'active', blockedAtMs: null, blockedBy: null, blockedReason: null },
  { merge: true });
  clearStatusCache(uid);
}

/** Erases soft-deleted accounts whose grace period has passed. */
async function purgeDeletedUsers({ now = Date.now(), limit = 200 } = {}) {
  const users = getFirestore().collection('users');
  // The two-field query needs the (status, hardDeleteAfterMs) index from firestore.indexes.json.
  // Until it has finished building, read the deleted accounts and filter by grace period here,
  // so an erasure the admin asked for never fails on an index that is still on its way.
  let snap;
  try {
    snap = await users.where('status', '==', 'deleted').where('hardDeleteAfterMs', '<=', now).limit(limit).get();
  } catch (err) {
    console.warn('purgeDeletedUsers: composite index not ready, filtering in memory:', err.message);
    const all = await users.where('status', '==', 'deleted').limit(limit).get();
    snap = { docs: all.docs.filter((d) => Number(d.data().hardDeleteAfterMs || 0) <= now) };
  }
  const purged = [];
  const failed = [];
  for (const doc of snap.docs) {
    try {
      await eraseAccountData(doc.id);
      purged.push(doc.id);
    } catch (error) {
      console.error(`Purge failed for ${doc.id}:`, error.message);
      failed.push(doc.id);
    }
  }
  return { purged, failed };
}

module.exports = {
  STATUS_CACHE_MS,
  GRACE_DAYS,
  SUSPENDED_ERROR,
  accountStatus,
  enforceAccountStatus,
  clearStatusCache,
  eraseAccountData,
  softDeleteUser,
  restoreUser,
  setBlocked,
  purgeDeletedUsers,
};
