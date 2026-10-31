/**
 * Public, app-facing endpoints backed by the Control Center's config:
 *  - GET /app-config        flags (resolved booleans), maintenance, announcement, version gate,
 *                           support/legal links, defaults, paywall overrides + experiment variants
 *  - GET /content/published published editorial content
 *
 * No sign-in is required. When a valid Firebase ID token is sent, its uid is used for
 * rollout and experiment bucketing and the response is private; anonymous responses are
 * the same for everyone and may be cached for 60 s.
 */

const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const flagService = require('../services/flagService');
const appConfigService = require('../services/appConfigService');
const paywallService = require('../services/paywallService');
const contentService = require('../services/contentService');
const { allDocuments } = require('./dataReads');

async function optionalUid(req) {
  const header = req.headers.authorization || '';
  if (!header.startsWith('Bearer ')) return null;
  const token = header.slice(7).trim();
  // A Firebase ID token is ~1 KB; anything far larger is not worth a verification call.
  if (!token || token.length > 4096) return null;
  try {
    const decoded = await getAuth().verifyIdToken(token);
    return decoded && typeof decoded.uid === 'string' ? decoded.uid : null;
  } catch (_) {
    return null;
  }
}

async function buildAppConfig(uid) {
  const [flags, config, paywall] = await Promise.all([
    flagService.resolveFlagsFor(uid),
    appConfigService.loadAppConfig(),
    paywallService.loadPaywall(),
  ]);
  const { paywall: placements, experimentAssignments } = paywallService.resolvePaywallFor(paywall, uid);
  return {
    flags,
    maintenance: config.maintenance,
    announcement: config.announcement,
    minSupportedVersionCode: config.minSupportedVersionCode,
    latestVersionCode: config.latestVersionCode,
    supportEmail: config.supportEmail,
    privacyUrl: config.privacyUrl,
    termsUrl: config.termsUrl,
    featureDefaults: config.featureDefaults,
    notificationDefaults: config.notificationDefaults,
    paywall: placements,
    experimentAssignments,
    configVersion: config.version || 0,
    generatedAt: new Date().toISOString(),
  };
}

// Anonymous responses are identical for everyone, so each instance answers repeats from
// memory for a short window. Without this, unauthenticated traffic spread across many IPs
// (each under the per-IP limit) turned straight into Firestore reads.
const ANON_TTL_MS = 30 * 1000;
const anonCache = new Map();

// Only on a deployed instance (Cloud Run / Functions set K_SERVICE), so local runs and
// tests always see the current config.
const cacheEnabled = () => Boolean(process.env.K_SERVICE);

async function cached(key, load) {
  if (!cacheEnabled()) return load();
  const hit = anonCache.get(key);
  if (hit && hit.expires > Date.now()) return hit.value;
  const value = await load();
  if (anonCache.size > 50) anonCache.clear();
  anonCache.set(key, { value, expires: Date.now() + ANON_TTL_MS });
  return value;
}

function _resetPublicCache() {
  anonCache.clear();
}

function registerPublicControlRoutes(app, { limiter } = {}) {
  const pre = limiter ? [limiter] : [];

  app.get('/app-config', ...pre, async (req, res) => {
    try {
      const uid = await optionalUid(req);
      const body = uid ? await buildAppConfig(uid) : await cached('app-config', () => buildAppConfig(null));
      res.set('Vary', 'Authorization');
      res.set('Cache-Control', uid ? 'private, no-store' : 'public, max-age=60');
      res.json(body);
    } catch (error) {
      console.error('app-config failed:', error.message);
      res.status(503).json({ error: 'Configuration temporarily unavailable' });
    }
  });

  app.get('/content/published', ...pre, async (req, res) => {
    const type = req.query.type;
    if (type !== undefined && (typeof type !== 'string' || !contentService.TYPES.includes(type))) {
      return res.status(400).json({ error: 'Unknown content type' });
    }
    const locale = typeof req.query.locale === 'string' && /^[a-z]{2}(-[A-Z]{2})?$/.test(req.query.locale) ? req.query.locale : null;
    try {
      let items = await cached(`content:${type || '*'}`, async () => {
        let q = getFirestore().collection('content').where('status', '==', 'published');
        if (type) q = q.where('type', '==', type);
        const snap = await allDocuments(q);
        return snap.docs.map((d) => contentService.toPublicItem(d.id, d.data()));
      });
      if (locale) items = items.filter((i) => i.locale === locale || i.locale === locale.slice(0, 2));
      items.sort((a, b) => String(b.publishedAt || '').localeCompare(String(a.publishedAt || '')));
      res.set('Cache-Control', 'public, max-age=300');
      return res.json({ items });
    } catch (error) {
      console.error('content/published failed:', error.message);
      return res.status(503).json({ error: 'Content temporarily unavailable' });
    }
  });
}

module.exports = { registerPublicControlRoutes, buildAppConfig, _resetPublicCache };
