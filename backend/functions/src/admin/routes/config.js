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
    let stored;
    let changed;
    try {
      const next = appConfigService.validateAppConfig(req.body, current);
      if (!appConfigService.FIELDS.some((k) => JSON.stringify(current[k]) !== JSON.stringify(next[k]))) return res.json(current);
      stored = appConfigService.mergeAppConfig(await writeConfigDoc('app', (latest) => {
        const base = appConfigService.mergeAppConfig(latest);
        const patch = appConfigService.validateAppConfig(req.body, base);
        changed = appConfigService.FIELDS.filter((k) => JSON.stringify(base[k]) !== JSON.stringify(patch[k]));
        return patch;
      }, { by: req.admin.email, reason: req.reason }));
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      throw error;
    }
    appConfigService.clearAppConfigCache();
    await audit(req, 'config.update', {
      target: 'config:app',
      reason: req.reason,
      meta: { changed, maintenance: stored.maintenance.enabled, minSupportedVersionCode: stored.minSupportedVersionCode },
    });
    return res.json(stored);
  }));
}

module.exports = { register };
