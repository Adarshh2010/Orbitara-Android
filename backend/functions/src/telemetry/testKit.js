/**
 * Test helpers for the telemetry and Control Center route tests (not a test file itself).
 *
 * Boots the real Express app (src/app.js) against the in-memory Firestore, with Firebase
 * Auth stubbed:
 *   - token "owner"          → the owner (admin@example.com), Google, fresh sign-in
 *   - token "admin:<email>"  → that email, Google, fresh sign-in (needs admin_users/<email>)
 *   - token "uid:<uid>"      → an app user
 */

const http = require('node:http');
const path = require('node:path');
const { installFirestoreFake } = require('../services/testFirestore');

const OWNER_EMAIL = 'admin@example.com';

function stubModule(name, exports) {
  const id = require.resolve(name);
  require.cache[id] = { id, filename: id, loaded: true, children: [], paths: [], exports };
}

function clearAppModules() {
  const root = path.resolve(__dirname, '..', '..');
  for (const key of Object.keys(require.cache)) {
    if (key.includes('node_modules')) continue;
    if (key.startsWith(root) && !key.endsWith('testFirestore.js') && !key.endsWith('.test.js') && !key.endsWith('testKit.js')) {
      delete require.cache[key];
    }
  }
}

function decode(token) {
  const authTime = Math.floor(Date.now() / 1000);
  if (token === 'owner') {
    return { uid: 'owner_uid', email: OWNER_EMAIL, email_verified: true, auth_time: authTime, firebase: { sign_in_provider: 'google.com' } };
  }
  if (token.startsWith('admin:')) {
    const email = token.slice(6);
    return { uid: `uid_${email}`, email, email_verified: true, auth_time: authTime, firebase: { sign_in_provider: 'google.com' } };
  }
  if (token.startsWith('uid:')) return { uid: token.slice(4) };
  throw new Error('invalid token');
}

/**
 * @param {object} seed Firestore documents keyed by path
 * @param {object} [options]
 * @param {Record<string, string>} [options.creationTimes] uid -> Auth creationTime
 */
async function bootApp(seed = {}, options = {}) {
  clearAppModules();
  process.env.FUNCTIONS_EMULATOR = 'true'; // skip App Check in these tests
  const fake = installFirestoreFake(seed);
  stubModule('firebase-admin/auth', {
    getAuth: () => ({
      verifyIdToken: async (token) => decode(String(token)),
      getUser: async (uid) => {
        const creationTime = options.creationTimes && options.creationTimes[uid];
        if (!creationTime) throw new Error('no such user');
        return { uid, metadata: { creationTime } };
      },
      deleteUser: async () => {},
    }),
  });
  stubModule('firebase-admin/app-check', { getAppCheck: () => ({ verifyToken: async () => ({}) }) });

  const { createApp } = require('../app');
  const server = http.createServer(createApp());
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();

  function call(method, route, { body, token } = {}) {
    const payload = body === undefined ? undefined : JSON.stringify(body);
    const headers = {};
    if (token) headers.authorization = `Bearer ${token}`;
    if (payload !== undefined) {
      headers['content-type'] = 'application/json';
      headers['content-length'] = Buffer.byteLength(payload);
    }
    return new Promise((resolve, reject) => {
      const req = http.request({ host: '127.0.0.1', port, method, path: route, headers }, (res) => {
        let raw = '';
        res.on('data', (c) => { raw += c; });
        res.on('end', () => {
          let json = null;
          try { json = JSON.parse(raw); } catch (_) { /* not JSON */ }
          resolve({ status: res.statusCode, body: json });
        });
      });
      req.on('error', reject);
      if (payload !== undefined) req.write(payload);
      req.end();
    });
  }

  async function close() {
    await new Promise((resolve) => server.close(resolve));
    delete process.env.FUNCTIONS_EMULATOR;
  }

  return { fake, call, close, require: (rel) => require(rel) };
}

/** Outbound HTTP stub: routes map URL prefix -> handler(url, init). */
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

module.exports = { bootApp, installFetch, jsonResponse, stubModule, clearAppModules, OWNER_EMAIL };
