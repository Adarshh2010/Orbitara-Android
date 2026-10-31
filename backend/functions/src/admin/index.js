/**
 * The Orbitara Control Center API, mounted at /admin (and /api/admin, the path Firebase
 * Hosting forwards from the dashboard at https://<project>.web.app/admin).
 *
 * Each feature area lives in routes/<area>.js and exports `register(router, kit)`.
 * The kit gives every module the same guards, so no route can forget authentication:
 * authenticateAdmin runs for the whole router before any module's handlers.
 */

const fs = require('node:fs');
const path = require('node:path');
const express = require('express');
const { rateLimit } = require('express-rate-limit');
const { authenticateAdmin, requirePermission, requireRecentLogin, requireReason } = require('./auth');
const { audit, auditOrFail } = require('./audit');
const rbac = require('./rbac');
const { AdminInputError } = require('./userData');
const { AdminDataError } = require('./dataReads');

const ROUTE_MODULES = [
  'overview', 'analytics', 'ai', 'askLogs', 'system',
  'users', 'payments', 'reports', 'support', 'security', 'data',
  'content', 'notifications', 'paywall', 'flags', 'config', 'engine',
];

/** Wraps async handlers so a thrown error becomes a JSON 500, never a hung request. */
function safe(handler) {
  return (req, res, next) => {
    Promise.resolve(handler(req, res, next)).catch((error) => {
      if (error instanceof AdminInputError && !res.headersSent) return res.status(400).json({ error: error.message });
      if (error instanceof AdminDataError && !res.headersSent) return res.status(503).json({ error: error.message });
      console.error(`Admin route error ${req.method} ${req.path}:`, error && error.message);
      if (!res.headersSent) res.status(500).json({ error: 'Something went wrong. It has been logged.' });
    });
  };
}

function createAdminRouter() {
  const router = express.Router();

  router.use((req, res, next) => {
    res.set('Cache-Control', 'no-store');
    next();
  });
  router.use(authenticateAdmin);
  router.use(rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 1500,
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: (req) => `admin:${req.admin.uid}`,
    message: { error: 'Too many admin requests. Slow down for a minute.' },
  }));

  router.get('/me', (req, res) => {
    res.json({
      email: req.admin.email,
      name: req.admin.name,
      role: req.admin.role,
      roleLabel: rbac.ROLES[req.admin.role].label,
      permissions: req.admin.permissions,
      sessionStartedAt: new Date(req.admin.authTimeMs).toISOString(),
    });
  });

  const kit = { requirePermission, requireRecentLogin, requireReason, audit, auditOrFail, safe };
  for (const name of ROUTE_MODULES) {
    const file = path.join(__dirname, 'routes', `${name}.js`);
    if (!fs.existsSync(file)) continue;
    // eslint-disable-next-line global-require, import/no-dynamic-require
    require(file).register(router, kit);
  }

  router.use((req, res) => res.status(404).json({ error: 'Not found' }));
  return router;
}

module.exports = { createAdminRouter, ROUTE_MODULES };
