/**
 * App configuration (config.read / config.write). Storage: remote_config/app (+ history).
 * The app reads the same values through the public GET /app-config (src/admin/public.js).
 */

const appConfigService = require('../../services/appConfigService');
const { writeConfigDoc } = require('../../services/remoteConfigStore');
const { handleValidation } = require('../controlUtil');

function register(router, kit) {
  const { requirePermission, requireReason, audit, safe } = kit;

  router.get('/config', requirePermission('config.read'), safe(async (req, res) => {
    res.json(await appConfigService.loadAppConfig({ fresh: true }));
  }));

  router.put('/config', requirePermission('config.write'), requireReason(), safe(async (req, res) => {
    const current = await appConfigService.loadAppConfig({ fresh: true });
    let next;
    try {
      next = appConfigService.validateAppConfig(req.body, current);
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      throw error;
    }
    const changed = appConfigService.FIELDS.filter((k) => JSON.stringify(current[k]) !== JSON.stringify(next[k]));
    if (!changed.length) return res.json(current);
    await writeConfigDoc('app', () => next, { by: req.admin.email, reason: req.reason });
    appConfigService.clearAppConfigCache();
    const stored = await appConfigService.loadAppConfig({ fresh: true });
    await audit(req, 'config.update', {
      target: 'config:app',
      reason: req.reason,
      meta: { changed, maintenance: stored.maintenance.enabled, minSupportedVersionCode: stored.minSupportedVersionCode },
    });
    return res.json(stored);
  }));
}

module.exports = { register };
