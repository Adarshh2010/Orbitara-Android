/**
 * Test harness for the users / payments / reports / support / security / data routes
 * (not a route module: src/admin/index.js loads only the names in ROUTE_MODULES).
 *
 * Boots the real Express app against the in-memory Firestore. Firebase Auth and App Check
 * are stubbed: `admin:<email>` is a Google sign-in for that email (signed in just now),
 * `uid:<uid>` is an app user.
 */

const http = require('node:http');
const path = require('node:path');
const { installFirestoreFake } = require('../../services/testFirestore');

const OWNER = 'admin@example.com';

function stubModule(name, exports) {
  const id = require.resolve(name);
  require.cache[id] = { id, filename: id, loaded: true, children: [], paths: [], exports };
}

function clearAppModules() {
  const root = path.resolve(__dirname, '..', '..', '..');
  for (const key of Object.keys(require.cache)) {
    if (key.includes('node_modules')) continue;
    if (key.startsWith(root) && !key.endsWith('testFirestore.js') && !key.endsWith('.test.js') && !key.endsWith('a2TestHarness.js')) {
      delete require.cache[key];
    }
  }
}

function installFetch(routes = {}) {
  const calls = [];
  const realFetch = global.fetch;
  global.fetch = async (url, init = {}) => {
    const target = String(url);
    calls.push({ url: target, init });
    for (const [prefix, handler] of Object.entries(routes)) {
      if (target.startsWith(prefix)) return handler(target, init);
    }
    throw new Error(`unexpected outbound request in test: ${target}`);
  };
  return { calls, restore: () => { global.fetch = realFetch; } };
}

function jsonResponse(status, body) {
  return { ok: status >= 200 && status < 300, status, json: async () => body, text: async () => JSON.stringify(body) };
}

/** A welcomed app account. */
function account(uid, fields = {}) {
  return {
    [`users/${uid}`]: {
      questions: 5, credits: 5, isPremium: false, compatibilityReportsRemaining: 0, compatibilityUsed: 0,
      lastDailyFreeQuestionDate: new Date().toISOString().slice(0, 10),
      createdAt: new Date('2026-09-20T00:00:00Z'),
      email: `${uid}@example.com`,
      name: `User ${uid}`,
      ...fields,
    },
    [`users/${uid}/ledger/initial_grant`]: { type: 'grant', amount: 5, reason: 'WELCOME' },
  };
}

function adminDoc(email, role, extra = {}) {
  return { [`admin_users/${email}`]: { email, role, active: true, addedBy: OWNER, ...extra } };
}

async function boot(seed = {}, options = {}) {
  clearAppModules();
  process.env.APPCHECK_REQUIRED = 'true';
  delete process.env.FUNCTIONS_EMULATOR;
  process.env.TELEMETRY_DISABLED = 'true';
  process.env.BACKEND_API_KEY ||= 'fixture-only-backend-key-for-admin-tests';
  const fake = installFirestoreFake(seed);
  const auth = { deleted: [], updated: [], revoked: [] };
  const authAgeSec = options.authAgeSec || 0;
  stubModule('firebase-admin/auth', {
    getAuth: () => ({
      verifyIdToken: async (token) => {
        const t = String(token);
        if (t.startsWith('admin:')) {
          const email = t.slice(6);
          if (options.enforceRevocations && auth.revoked.includes(`adm_${email.split('@')[0]}`)) throw new Error('Fixture token revoked');
          return {
            uid: `adm_${email.split('@')[0]}`,
            email,
            email_verified: true,
            auth_time: Math.floor(Date.now() / 1000) - authAgeSec,
            firebase: { sign_in_provider: 'google.com' },
          };
        }
        if (t.startsWith('uid:')) return { uid: t.slice(4) };
        throw new Error('invalid token');
      },
      getUser: async (uid) => ({ uid }),
      getUserByEmail: options.getUserByEmail || (async (email) => ({ uid: `adm_${email.split('@')[0]}`, email })),
      deleteUser: async (uid) => { auth.deleted.push(uid); },
      updateUser: async (uid, patch) => { auth.updated.push({ uid, ...patch }); return { uid }; },
      revokeRefreshTokens: async (uid) => { if (options.revokeRefreshTokens) await options.revokeRefreshTokens(uid); auth.revoked.push(uid); },
    }),
  });
  stubModule('firebase-admin/app-check', {
    getAppCheck: () => ({ verifyToken: async (t) => { if (t !== 'valid-app-check') throw new Error('bad'); return {}; } }),
  });

  const aiService = require('../../services/aiService');
  const aiCalls = [];
  aiService.generateOracleResponse = async (args) => {
    aiCalls.push(args);
    if (options.generate) return options.generate(args, aiService);
    aiService.noteUsage(1200, 150, 'openai/gpt-4o-mini');
    return `Reading #${aiCalls.length}`;
  };
  const reconciled = [];
  require('../../services/subscriptionService').reconcileRevenueCatUser = options.reconcile || (async (uid) => { reconciled.push(uid); return true; });

  const { createApp } = require('../../app');
  const server = http.createServer(createApp());
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  function call(method, route, { body, token, appCheck = 'valid-app-check', headers = {} } = {}) {
    const payload = body === undefined ? undefined : JSON.stringify(body);
    const h = { ...headers };
    if (token) h.authorization = `Bearer ${token}`;
    if (appCheck) h['x-firebase-appcheck'] = appCheck;
    if (payload !== undefined) {
      h['content-type'] = 'application/json';
      h['content-length'] = Buffer.byteLength(payload);
    }
    return new Promise((resolve, reject) => {
      const req = http.request({ host: '127.0.0.1', port, method, path: route, headers: h }, (res) => {
        let raw = '';
        res.on('data', (c) => { raw += c; });
        res.on('end', () => {
          let json = null;
          try { json = JSON.parse(raw); } catch (_) { /* non-JSON */ }
          resolve({ status: res.statusCode, body: json, raw, headers: res.headers });
        });
      });
      req.on('error', reject);
      req.setTimeout(10_000, () => req.destroy(new Error(`timeout ${method} ${route}`)));
      if (payload !== undefined) req.write(payload);
      req.end();
    });
  }

  const as = (email) => ({
    get: (route, opts = {}) => call('GET', `/admin${route}`, { ...opts, token: `admin:${email}` }),
    post: (route, body = {}, opts = {}) => call('POST', `/admin${route}`, { ...opts, body, token: `admin:${email}` }),
  });

  const auditActions = () => fake.paths()
    .filter((p) => p.startsWith('admin_audit/'))
    .map((p) => fake.read(p).action);

  return {
    fake,
    call,
    as,
    owner: as(OWNER),
    auth,
    aiCalls,
    reconciled,
    auditActions,
    close: () => new Promise((resolve) => server.close(resolve)),
  };
}

/** Waits for fire-and-forget writes (delivery tracking) to land. */
async function settle(check, { tries = 50 } = {}) {
  for (let i = 0; i < tries; i += 1) {
    if (await check()) return true;
    await new Promise((r) => setTimeout(r, 10));
  }
  return false;
}

module.exports = { OWNER, boot, account, adminDoc, installFetch, jsonResponse, settle };
