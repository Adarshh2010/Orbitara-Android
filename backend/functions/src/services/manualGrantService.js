/**
 * Manual entitlement grants from the Control Center (support goodwill, store mishaps).
 *
 * A grant sets the same flag the app already reads, so nothing on the client changes:
 *   pro           → manualPro + isPremium (subscriptionService.reconcileRevenueCatUser keeps
 *                   isPremium true while manualPro is set or premiumProductId is 'admin_override')
 *   natal         → natalChartUnlocked
 *   forecast2027  → forecast2027Unlocked
 *   compatibility → one compatibility report allowance (compatibilityReportsRemaining + 1)
 *
 * Every grant is recorded twice: on `users/{uid}.manualGrants` (what the user has, as
 * DATA.md describes) and as `manual_grants/{id}` (server-only), which is what the revoke
 * route looks a grant up by and what the expiry sweep queries.
 *
 * Revoking clears only what the grant gave: a flag that was already set before the grant
 * (a real purchase) is left alone, and RevenueCat is reconciled afterwards so a purchase
 * made in the meantime is restored.
 */

const crypto = require('node:crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const subscriptionService = require('./subscriptionService');
const { initializeUserDocSafe } = require('./questionService');

const GRANTS = ['pro', 'natal', 'forecast2027', 'compatibility'];
const FLAG = { natal: 'natalChartUnlocked', forecast2027: 'forecast2027Unlocked' };

function grantsRef() {
  return getFirestore().collection('manual_grants');
}

/**
 * @returns {Promise<object>} the grant record
 */
async function grantEntitlement({ uid, grant, by, reason, expiresAtMs = null }) {
  if (!GRANTS.includes(grant)) throw new Error('Unknown grant');
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const id = crypto.randomUUID();
  const now = Date.now();
  const record = {
    id,
    grant,
    by,
    reason: String(reason || '').slice(0, 500),
    at: new Date(now).toISOString(),
    atMs: now,
    expiresAt: expiresAtMs ? new Date(expiresAtMs).toISOString() : null,
    expiresAtMs: expiresAtMs || null,
    revokedAt: null,
  };

  await db.runTransaction(async (t) => {
    const user = await initializeUserDocSafe(t, userRef);
    const patch = { updatedAt: FieldValue.serverTimestamp() };
    if (grant === 'pro') {
      record.previous = { isPremium: user.isPremium === true, premiumProductId: user.premiumProductId || null };
      patch.manualPro = true;
      patch.isPremium = true;
      // Only take over the plan fields when no real subscription is active, so a paying
      // subscriber keeps their plan (and model budget) through the grant.
      if (user.isPremium !== true || user.premiumProductId === 'admin_override') {
        patch.premiumProductId = 'admin_override';
        patch.premiumPlan = 'monthly';
        patch.premiumExpiresAtMs = expiresAtMs || 0;
      }
    } else if (FLAG[grant]) {
      record.previous = { [FLAG[grant]]: user[FLAG[grant]] === true };
      patch[FLAG[grant]] = true;
    } else if (grant === 'compatibility') {
      patch.compatibilityReportsRemaining = FieldValue.increment(1);
    }
    const existing = Array.isArray(user.manualGrants) ? user.manualGrants : [];
    patch.manualGrants = [...existing, publicRecord(record)].slice(-50);
    t.update(userRef, patch);
    t.set(grantsRef().doc(id), { ...record, uid, active: true });
  });
  return publicRecord(record);
}

function publicRecord(r) {
  return {
    id: r.id,
    grant: r.grant,
    // The user can read their own document, so the admin's identity and reason stay in
    // the server-only manual_grants collection, never here.
    at: r.at,
    expiresAt: r.expiresAt,
    revokedAt: r.revokedAt || null,
  };
}

/**
 * Revokes a grant. Returns null when it does not exist, `{ alreadyRevoked: true }` when it
 * was revoked before.
 */
async function revokeGrant(grantId, { by, reason, expired = false } = {}) {
  const db = getFirestore();
  const grantRef = grantsRef().doc(grantId);
  const snap = await grantRef.get();
  if (!snap.exists) return null;
  const g = snap.data();
  if (g.active !== true) return { grant: publicRecord(g), uid: g.uid, alreadyRevoked: true };
  const uid = g.uid;
  const userRef = db.collection('users').doc(uid);
  const now = Date.now();
  const revokedAt = new Date(now).toISOString();

  await db.runTransaction(async (t) => {
    const userSnap = await t.get(userRef);
    const fresh = await t.get(grantRef);
    if (!fresh.exists || fresh.data().active !== true) return;
    t.set(grantRef, {
      active: false, revokedAt, revokedAtMs: now, revokedBy: by || null,
      revokeReason: reason ? String(reason).slice(0, 500) : null, expired,
    }, { merge: true });
    if (!userSnap.exists) return;
    const user = userSnap.data();
    const grants = Array.isArray(user.manualGrants) ? user.manualGrants : [];
    const remainingSameKind = grants.filter((x) => x.id !== grantId && x.grant === g.grant && !x.revokedAt
      && !(x.expiresAt && Date.parse(x.expiresAt) <= now));
    const patch = {
      manualGrants: grants.map((x) => (x.id === grantId ? { ...x, revokedAt } : x)),
      updatedAt: FieldValue.serverTimestamp(),
    };
    if (!remainingSameKind.length) {
      if (g.grant === 'pro') {
        patch.manualPro = false;
        if (user.premiumProductId === 'admin_override') {
          patch.isPremium = false;
          patch.premiumProductId = null;
          patch.premiumPlan = '';
          patch.premiumExpiresAtMs = 0;
        }
      } else if (FLAG[g.grant]) {
        const hadBefore = g.previous && g.previous[FLAG[g.grant]] === true;
        if (!hadBefore) patch[FLAG[g.grant]] = false;
      }
    }
    if (g.grant === 'compatibility') {
      const remaining = Math.max(0, Number(user.compatibilityReportsRemaining || 0));
      const used = Math.max(0, Number(user.compatibilityUsed || 0));
      // An allowance already spent on a report is not clawed back.
      if (remaining - used > 0) patch.compatibilityReportsRemaining = remaining - 1;
    }
    t.update(userRef, patch);
  });

  // A real purchase made meanwhile wins: reconcile restores whatever RevenueCat says.
  let reconciled = false;
  if (g.grant !== 'compatibility') {
    try {
      await subscriptionService.reconcileRevenueCatUser(uid);
      reconciled = true;
    } catch (error) {
      console.error(`Reconcile after grant revoke failed for ${uid}:`, error.message);
    }
  }
  return { grant: { ...publicRecord(g), revokedAt }, uid, reconciled };
}

/** Revokes every active grant whose expiry has passed. */
async function sweepExpiredGrants(now = Date.now()) {
  const snap = await grantsRef()
    .where('active', '==', true)
    .where('expiresAtMs', '<=', now)
    .limit(500)
    .get();
  let revoked = 0;
  for (const doc of snap.docs) {
    const d = doc.data();
    if (!d.expiresAtMs) continue;
    try {
      const result = await revokeGrant(doc.id, { by: 'system:expiry', reason: 'Grant expired', expired: true });
      if (result && !result.alreadyRevoked) revoked += 1;
    } catch (error) {
      console.error(`Grant expiry failed for ${doc.id}:`, error.message);
    }
  }
  return { revoked };
}

module.exports = { GRANTS, grantEntitlement, revokeGrant, sweepExpiredGrants };
