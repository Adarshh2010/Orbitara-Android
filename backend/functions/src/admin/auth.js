/**
 * Authentication and authorization for every /admin route.
 *
 * - The caller must present a Firebase ID token from a Google sign-in with a verified email.
 * - The owner (rbac.ownerEmail()) is always an admin with every permission.
 * - Any other email must have an active `admin_users/{email}` document created by the owner.
 * - Admin sessions expire: a token whose sign-in (auth_time) is older than
 *   ADMIN_SESSION_HOURS (default 12) is refused, and sensitive actions call
 *   requireRecentLogin(minutes) so a stolen long-lived session cannot delete users or grant
 *   purchases.
 * - When ADMIN_REQUIRE_MFA === 'true', tokens without a second factor are refused.
 *
 * Nothing here trusts the client: the role and permissions come from the server only.
 */

const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const rbac = require('./rbac');

const ROLE_CACHE_MS = 30 * 1000;
const roleCache = new Map(); // email -> { at, record }

async function loadAdminRecord(email) {
  const cached = roleCache.get(email);
  if (cached && Date.now() - cached.at < ROLE_CACHE_MS) return cached.record;
  const doc = await getFirestore().collection('admin_users').doc(email).get();
  const record = doc.exists ? doc.data() : null;
  roleCache.set(email, { at: Date.now(), record });
  if (roleCache.size > 500) roleCache.clear();
  return record;
}

function clearAdminCache() {
  roleCache.clear();
}

function sessionHours() {
  const n = Number(process.env.ADMIN_SESSION_HOURS);
  return Number.isFinite(n) && n > 0 ? n : 12;
}

/** Verifies the caller and attaches req.admin = { uid, email, role, permissions, authTime }. */
async function authenticateAdmin(req, res, next) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) return res.status(401).json({ error: 'Sign in required' });
  let decoded;
  try {
    decoded = await getAuth().verifyIdToken(header.slice(7), true);
  } catch (_) {
    return res.status(401).json({ error: 'Session expired. Sign in again.' });
  }
  const email = String(decoded.email || '').toLowerCase();
  if (!email || decoded.email_verified !== true) {
    return res.status(403).json({ error: 'A verified Google account is required' });
  }
  const provider = decoded.firebase && decoded.firebase.sign_in_provider;
  if (provider && provider !== 'google.com') {
    return res.status(403).json({ error: 'Sign in with Google' });
  }
  if (process.env.ADMIN_REQUIRE_MFA === 'true' && !(decoded.firebase && decoded.firebase.sign_in_second_factor)) {
    return res.status(403).json({ error: 'Two-step verification is required for admin access' });
  }
  const authTimeMs = Number(decoded.auth_time || 0) * 1000;
  if (!authTimeMs || Date.now() - authTimeMs > sessionHours() * 3600 * 1000) {
    return res.status(401).json({ error: 'Admin session expired. Sign in again.', reauth: true });
  }

  let role = null;
  let narrowTo = null;
  if (email === rbac.ownerEmail()) {
    role = 'owner';
  } else {
    let record = null;
    try {
      record = await loadAdminRecord(email);
    } catch (error) {
      console.error('Admin role lookup failed:', error.message);
      return res.status(503).json({ error: 'Admin service unavailable' });
    }
    if (!record || record.active !== true || !rbac.isRole(record.role) || record.role === 'owner') {
      return res.status(403).json({ error: 'This account does not have admin access' });
    }
    role = record.role;
    narrowTo = record.permissions || null;
  }

  req.admin = {
    uid: decoded.uid,
    email,
    name: decoded.name || '',
    role,
    permissions: rbac.permissionsFor(role, narrowTo),
    authTimeMs,
  };
  return next();
}

/** Route guard: the admin must hold every listed permission. */
function requirePermission(...needed) {
  return (req, res, next) => {
    const have = new Set((req.admin && req.admin.permissions) || []);
    const missing = needed.filter((p) => !have.has(p));
    if (missing.length) {
      return res.status(403).json({ error: 'You do not have permission for this action', missing });
    }
    return next();
  };
}

/** Sensitive actions need a sign-in from the last `minutes` minutes (default 15). */
function requireRecentLogin(minutes = 15) {
  return (req, res, next) => {
    const age = Date.now() - ((req.admin && req.admin.authTimeMs) || 0);
    if (age > minutes * 60 * 1000) {
      return res.status(401).json({ error: 'Please confirm it is you: sign in again to continue.', reauth: true });
    }
    return next();
  };
}

/** Destructive and money actions must carry a written reason. */
function requireReason(min = 8) {
  return (req, res, next) => {
    const reason = String((req.body && req.body.reason) || '').trim();
    if (reason.length < min) {
      return res.status(400).json({ error: `A reason of at least ${min} characters is required` });
    }
    req.reason = reason.slice(0, 500);
    return next();
  };
}

module.exports = {
  authenticateAdmin,
  requirePermission,
  requireRecentLogin,
  requireReason,
  clearAdminCache,
};
