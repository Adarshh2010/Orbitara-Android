/**
 * Security (security.read): admins and roles, the audit log, admin sessions, and the
 * status of the backend's secrets.
 *
 * - Only the owner holds security.manage. Nobody can be given the owner role, and the
 *   owner (fixed by email) cannot be changed or deactivated from here.
 * - Secrets are never returned: `/security/keys` lists the names the code reads with
 *   `configured: true|false` and the last recorded rotation.
 * - The dashboard pings /security/session-ping on load; a new IP or browser for an admin
 *   who has signed in before writes a `security.new_admin_device` audit alert.
 */

const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const { getFirestore } = require('firebase-admin/firestore');
const rbac = require('../rbac');
const { clearAdminCache } = require('../auth');
const { toIso, pageParams, rangeFromQuery, scanPage } = require('../userData');
const { allDocuments, requiredRead } = require('../dataReads');
const { revokeSessions, revocationHint } = require('../sessionRevocation');

const EMAIL_RE = /^[^\s@/]+@[^\s@/]+\.[^\s@/]+$/;
const ROTATION_DAYS = 90;

const KEY_PURPOSES = {
  REVENUECAT_SECRET_KEY: 'RevenueCat REST API (verify purchases, reconcile entitlements)',
  REVENUECAT_WEBHOOK_SECRET: 'Authenticates RevenueCat webhook calls',
  REVENUECAT_PROJECT_ID: 'Links to RevenueCat customer pages',
  OPENROUTER_API_KEY: 'Model provider for every reading, report and fallback (the only model key)',
  ASTROLOGY_CLIENT_ID: 'Prokerala ephemeris API client id',
  ASTROLOGY_CLIENT_SECRET: 'Prokerala ephemeris API client secret',
  BACKEND_API_KEY: 'Internal service key (scheduled jobs, ops tooling)',
  FIREBASE_SERVICE_ACCOUNT: 'Service account credentials (only outside Google Cloud)',
  ADMIN_OWNER_EMAIL: 'Control Center owner (defaults to the built-in owner)',
  ADMIN_REQUIRE_MFA: 'Require a second factor for admin sign-in',
  ADMIN_SESSION_HOURS: 'Admin session length',
  APPCHECK_REQUIRED: 'Enforce App Check on user routes',
};

const SECRET_RE = /(KEY|SECRET|TOKEN|PASSWORD|SERVICE_ACCOUNT|CLIENT_ID)$/;

let envNamesCache = null;
/** Every `process.env.NAME` the backend reads (scanned once per instance). */
function envNamesInCode() {
  if (envNamesCache) return envNamesCache;
  const root = path.resolve(__dirname, '..', '..', '..'); // backend/functions
  const names = new Set(Object.keys(KEY_PURPOSES));
  const visit = (dir) => {
    let entries = [];
    try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch (_) { return; }
    for (const e of entries) {
      if (e.name === 'node_modules' || e.name.startsWith('.')) continue;
      const full = path.join(dir, e.name);
      if (e.isDirectory()) visit(full);
      else if (e.name.endsWith('.js') && !e.name.endsWith('.test.js')) {
        try {
          const text = fs.readFileSync(full, 'utf8');
          for (const m of text.matchAll(/process\.env\.([A-Z][A-Z0-9_]+)/g)) names.add(m[1]);
          for (const m of text.matchAll(/process\.env\[['"]([A-Z][A-Z0-9_]+)['"]\]/g)) names.add(m[1]);
        } catch (_) { /* skip */ }
      }
    }
  };
  visit(path.join(root, 'src'));
  for (const f of ['index.js', 'dailyHoroscope.js']) {
    try {
      const text = fs.readFileSync(path.join(root, f), 'utf8');
      for (const m of text.matchAll(/process\.env\.([A-Z][A-Z0-9_]+)/g)) names.add(m[1]);
    } catch (_) { /* skip */ }
  }
  // Runtime-provided by Cloud Functions, not something to configure.
  ['FUNCTIONS_EMULATOR', 'NODE_ENV', 'K_SERVICE', 'GCLOUD_PROJECT'].forEach((n) => names.delete(n));
  envNamesCache = [...names].sort();
  return envNamesCache;
}

function sessionKey(uid, ip, ua) {
  return `${uid}__${crypto.createHash('sha256').update(`${ip}|${ua}`).digest('hex').slice(0, 16)}`;
}

function register(router, kit) {
  const { requirePermission, requireReason, requireRecentLogin, audit, auditOrFail, safe } = kit;
  const read = requirePermission('security.read');
  const manage = requirePermission('security.manage');
  const db = () => getFirestore();

  router.get('/security/admins', read, safe(async (req, res) => {
    const snap = await requiredRead('Administrator list', () => allDocuments(db().collection('admin_users')));
    const owner = rbac.ownerEmail();
    const items = [{
      email: owner, role: 'owner', roleLabel: rbac.ROLES.owner.label, active: true,
      addedBy: null, addedAt: null, lastLoginAt: null, permissions: null, fixed: true,
    }];
    for (const doc of snap.docs) {
      const a = doc.data();
      if (a.email === owner || doc.id === owner) continue;
      items.push({
        email: a.email || doc.id,
        role: a.role,
        roleLabel: rbac.isRole(a.role) ? rbac.ROLES[a.role].label : a.role,
        active: a.active === true,
        addedBy: a.addedBy || null,
        addedAt: toIso(a.addedAt),
        lastLoginAt: toIso(a.lastLoginAt),
        permissions: Array.isArray(a.permissions) && a.permissions.length ? a.permissions : null,
        revocation: a.revocation || null,
      });
    }
    res.json({
      items,
      roles: Object.entries(rbac.ROLES).map(([key, r]) => ({ key, label: r.label, permissions: r.permissions })),
      permissions: rbac.PERMISSIONS,
    });
  }));

  router.post('/security/admins', manage, requireRecentLogin(15), requireReason(), safe(async (req, res) => {
    const email = String((req.body && req.body.email) || '').trim().toLowerCase();
    const role = req.body && req.body.role;
    if (!EMAIL_RE.test(email) || email.length > 320) return res.status(400).json({ error: 'A valid email is required' });
    if (email === rbac.ownerEmail()) return res.status(400).json({ error: 'The owner cannot be changed here' });
    if (role === 'owner') return res.status(400).json({ error: 'The owner role cannot be given to anyone else' });
    if (!rbac.isRole(role)) return res.status(400).json({ error: `role must be one of ${Object.keys(rbac.ROLES).filter((r) => r !== 'owner').join(', ')}` });
    let permissions = null;
    if (req.body.permissions != null) {
      if (!Array.isArray(req.body.permissions)) return res.status(400).json({ error: 'permissions must be a list' });
      const allowed = new Set(rbac.ROLES[role].permissions);
      const bad = req.body.permissions.filter((p) => !allowed.has(p));
      if (bad.length) return res.status(400).json({ error: `Not part of the ${role} role: ${bad.join(', ')}` });
      permissions = [...new Set(req.body.permissions)];
      if (!permissions.length) permissions = null;
    }
    const ref = db().collection('admin_users').doc(email);
    const existing = await ref.get();
    const before = existing.exists ? { role: existing.data().role, active: existing.data().active, permissions: existing.data().permissions || null } : null;
    await auditOrFail(req, existing.exists ? 'security.admin_update' : 'security.admin_add', {
      target: `admin:${email}`, reason: req.reason, meta: { before, after: { role, permissions, active: true } },
    });
    const now = new Date();
    await ref.set({
      email,
      role,
      permissions,
      active: true,
      addedBy: existing.exists ? (existing.data().addedBy || req.admin.email) : req.admin.email,
      addedAt: existing.exists ? (existing.data().addedAt || now) : now,
      updatedBy: req.admin.email,
      updatedAt: now,
    }, { merge: true });
    clearAdminCache();
    return res.json({ email, role, roleLabel: rbac.ROLES[role].label, permissions, active: true });
  }));

  router.post('/security/admins/:email/deactivate', manage, requireReason(), safe(async (req, res) => {
    const email = String(req.params.email || '').trim().toLowerCase();
    if (!EMAIL_RE.test(email) || email.length > 320) return res.status(400).json({ error: 'A valid administrator email is required' });
    if (email === rbac.ownerEmail()) return res.status(400).json({ error: 'The owner cannot be deactivated' });
    const ref = db().collection('admin_users').doc(email);
    const snap = await ref.get();
    if (!snap.exists) return res.status(404).json({ error: 'Admin not found' });
    await auditOrFail(req, 'security.admin_deactivate', { target: `admin:${email}`, reason: req.reason, meta: { role: snap.data().role, phase: 'requested' } });
    await ref.update({ active: false, deactivatedBy: req.admin.email, deactivatedAt: new Date(), revocation: { status: 'pending', atMs: Date.now() } });
    clearAdminCache();
    const outcome = await revokeSessions({ email, by: req.admin.email });
    let historyRecorded = true;
    try { await ref.update({ revocation: { ...outcome, atMs: Date.now() } }); }
    catch (_) { historyRecorded = false; }
    let auditRecorded = true;
    try { await auditOrFail(req, 'security.admin_deactivate.result', { target: `admin:${email}`, reason: req.reason, meta: { ...outcome, historyRecorded } }); }
    catch (_) { auditRecorded = false; }
    return res.json({ email, active: false, sessionsRevoked: outcome.authAccountsRevoked,
      ...outcome, status: outcome.status === 'complete' && historyRecorded && auditRecorded ? 'complete' : 'partial',
      historyRecorded, auditRecorded, hint: `${revocationHint(outcome)}${!historyRecorded || !auditRecorded ? ' The result could not be fully recorded. Retry sign-out.' : ''}` });
  }));

  router.get('/security/audit', requirePermission('audit.read'), safe(async (req, res) => {
    const q = req.query || {};
    const { limit, offset } = pageParams(q);
    const hasRange = q.from || q.to || q.range;
    const { fromMs, toMs } = rangeFromQuery(q, 'lifetime');
    const actor = q.actor ? String(q.actor).toLowerCase() : null;
    const keep = (a) => {
      if (actor && !String(a.actorEmail || '').toLowerCase().includes(actor)) return false;
      if (q.action && !String(a.action || '').startsWith(String(q.action))) return false;
      if (q.target && !String(a.target || '').includes(String(q.target))) return false;
      return true;
    };
    let base = db().collection('admin_audit');
    if (hasRange) base = base.where('atMs', '>=', fromMs).where('atMs', '<=', toMs);
    const { docs, nextCursor } = await scanPage(base.orderBy('atMs', 'desc'), { offset, limit, keep, maxScan: 3000 });
    res.json({
      items: docs.map((d) => {
        const a = d.data();
        return {
          id: a.id || d.id,
          at: toIso(a.atMs),
          actorEmail: a.actorEmail || null,
          actorRole: a.actorRole || null,
          action: a.action || null,
          target: a.target || null,
          reason: a.reason || null,
          ip: a.ip || null,
          userAgent: a.userAgent || null,
          meta: a.meta || {},
        };
      }),
      nextCursor,
    });
  }));

  router.get('/security/sessions', read, safe(async (req, res) => {
    const snap = await requiredRead('Recorded admin sessions', () => allDocuments(db().collection('admin_sessions')));
    snap.docs.sort((a, b) => (Number(b.data().lastSeenAtMs) || 0) - (Number(a.data().lastSeenAtMs) || 0) || a.id.localeCompare(b.id));
    const currentKey = sessionKey(req.admin.uid, req.ip || '', req.headers['user-agent'] || '');
    res.json({
      items: snap.docs.map((d) => {
        const s = d.data();
        return {
          email: s.email || null,
          uid: s.uid || null,
          ip: s.ip || null,
          userAgent: s.userAgent || null,
          startedAt: toIso(s.startedAtMs),
          lastSeenAt: toIso(s.lastSeenAtMs),
          revokedAt: toIso(s.revokedAtMs),
          current: d.id === currentKey,
        };
      }),
    });
  }));

  router.post('/security/sessions/:uid/revoke', manage, requireReason(), safe(async (req, res) => {
    const uid = String(req.params.uid || '');
    if (!uid || uid.length > 128 || uid.includes('/')) return res.status(400).json({ error: 'Invalid uid' });
    await auditOrFail(req, 'security.session_revoke', { target: `admin_uid:${uid}`, reason: req.reason, meta: { phase: 'requested' } });
    const outcome = await revokeSessions({ uid, by: req.admin.email });
    let auditRecorded = true;
    try { await auditOrFail(req, 'security.session_revoke.result', { target: `admin_uid:${uid}`, reason: req.reason, meta: outcome }); }
    catch (_) { auditRecorded = false; }
    return res.json({ ...outcome, status: outcome.status === 'complete' && auditRecorded ? 'complete' : 'partial',
      revoked: outcome.authAccountsRevoked > 0, accountMissing: outcome.authAccountsMissing > 0,
      sessions: outcome.sessionRecordsFound, auditRecorded,
      hint: `${revocationHint(outcome)}${!auditRecorded ? ' The result could not be fully audited. Retry to record the result.' : ''}` });
  }));

  router.post('/security/session-ping', safe(async (req, res) => {
    const ip = String(req.ip || '').slice(0, 64);
    const ua = String(req.headers['user-agent'] || '').slice(0, 300);
    const key = sessionKey(req.admin.uid, ip, ua);
    const ref = db().collection('admin_sessions').doc(key);
    const snap = await ref.get();
    const now = Date.now();
    let newDevice = false;
    if (!snap.exists) {
      const previous = await db().collection('admin_sessions').where('uid', '==', req.admin.uid).limit(1).get();
      newDevice = previous.docs.length > 0;
      await ref.set({ uid: req.admin.uid, email: req.admin.email, ip, userAgent: ua, startedAtMs: req.admin.authTimeMs || now, lastSeenAtMs: now });
      if (newDevice) {
        await audit(req, 'security.new_admin_device', { target: `admin:${req.admin.email}`, meta: { ip, userAgent: ua.slice(0, 200) } });
      }
    } else {
      await ref.set({ lastSeenAtMs: now, startedAtMs: req.admin.authTimeMs || snap.data().startedAtMs, revokedAtMs: null }, { merge: true });
    }
    if (req.admin.role !== 'owner') {
      const adminRef = db().collection('admin_users').doc(req.admin.email);
      if ((await adminRef.get()).exists) await adminRef.set({ lastLoginAt: new Date(req.admin.authTimeMs || now) }, { merge: true });
    }
    return res.json({ ok: true, newDevice });
  }));

  router.get('/security/keys', read, safe(async (req, res) => {
    const rotations = await db().collection('admin_keys').limit(200).get();
    const rotated = Object.fromEntries(rotations.docs.map((d) => [d.id, d.data()]));
    res.json({
      items: envNamesInCode().map((name) => {
        const last = rotated[name] ? (rotated[name].lastRotatedAtMs || Date.parse(toIso(rotated[name].lastRotatedAt) || '')) : null;
        const secret = SECRET_RE.test(name);
        return {
          name,
          purpose: KEY_PURPOSES[name] || null,
          kind: secret ? 'secret' : 'setting',
          configured: typeof process.env[name] === 'string' && process.env[name].length > 0,
          lastRotatedAt: last ? new Date(last).toISOString() : null,
          rotationDueAt: secret && last ? new Date(last + ROTATION_DAYS * 24 * 3600 * 1000).toISOString() : null,
        };
      }),
    });
  }));

  router.post('/security/keys/:name/rotated', manage, requireReason(), safe(async (req, res) => {
    const name = String(req.params.name || '');
    if (!envNamesInCode().includes(name)) return res.status(404).json({ error: 'Unknown key name' });
    await auditOrFail(req, 'security.key_rotated', { target: `key:${name}`, reason: req.reason });
    const now = Date.now();
    await db().collection('admin_keys').doc(name).set({ name, lastRotatedAt: new Date(now), lastRotatedAtMs: now, rotatedBy: req.admin.email }, { merge: true });
    return res.json({ name, lastRotatedAt: new Date(now).toISOString(), rotationDueAt: new Date(now + ROTATION_DAYS * 24 * 3600 * 1000).toISOString() });
  }));

  router.get('/security/settings', read, safe(async (req, res) => {
    const hours = Number(process.env.ADMIN_SESSION_HOURS);
    res.json({
      mfaRequired: process.env.ADMIN_REQUIRE_MFA === 'true',
      sessionHours: Number.isFinite(hours) && hours > 0 ? hours : 12,
      recentLoginMinutes: 15,
      rateLimits: { adminPer15Min: 1500, userPer15Min: 100 },
      appCheckEnforced: process.env.APPCHECK_REQUIRED === 'true',
    });
  }));
}

module.exports = { register, envNamesInCode, sessionKey };
