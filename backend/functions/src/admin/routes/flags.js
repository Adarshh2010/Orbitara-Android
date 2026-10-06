/**
 * Feature flags (flags.read / flags.write). Storage and evaluation: services/flagService.js.
 */

const flagService = require('../../services/flagService');
const { writeConfigDoc } = require('../../services/remoteConfigStore');
const { validator, handleValidation } = require('../controlUtil');

function publicFlag(flag) {
  return {
    key: flag.key,
    label: flag.label || flag.key,
    enabled: flag.enabled === true,
    rollout: Number(flag.rollout) || 0,
    description: flag.description || '',
    updatedAt: flag.updatedAt || null,
    updatedBy: flag.updatedBy || null,
  };
}

function storedFlagsOf(current) {
  return { ...((current && current.flags) || {}) };
}

function register(router, kit) {
  const { requirePermission, requireReason, audit, safe } = kit;

  router.get('/flags', requirePermission('flags.read'), safe(async (req, res) => {
    const flags = await flagService.loadFlags({ fresh: true });
    res.json({ items: Object.values(flags).map(publicFlag) });
  }));

  router.put('/flags/:key', requirePermission('flags.write'), requireReason(), safe(async (req, res) => {
    const key = String(req.params.key);
    const all = await flagService.loadFlags({ fresh: true });
    if (!all[key]) return res.status(404).json({ error: 'No flag with that key' });
    const body = req.body || {};
    let patch;
    try {
      const v = validator();
      patch = {
        enabled: v.bool(body.enabled, 'enabled'),
        rollout: v.int(body.rollout, 'rollout', { min: 0, max: 100 }),
        label: v.str(body.label, 'label', { max: 60, allowEmpty: false }),
        description: v.str(body.description, 'description', { max: 300 }),
      };
      if (Object.values(patch).every((x) => x === undefined)) v.fail('Nothing to change: send enabled and/or rollout');
      v.done();
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      throw error;
    }
    for (const k of Object.keys(patch)) if (patch[k] === undefined) delete patch[k];
    const before = publicFlag(all[key]);
    const now = new Date().toISOString();
    await writeConfigDoc('flags', (current) => {
      const flags = storedFlagsOf(current);
      flags[key] = { ...(flags[key] || {}), ...patch, updatedAt: now, updatedBy: req.admin.email };
      return { flags };
    }, { by: req.admin.email, reason: req.reason });
    flagService.clearFlagCache();
    const after = publicFlag((await flagService.loadFlags({ fresh: true }))[key]);
    await audit(req, 'flags.update', {
      target: `flag:${key}`,
      reason: req.reason,
      meta: { before: { enabled: before.enabled, rollout: before.rollout }, after: { enabled: after.enabled, rollout: after.rollout } },
    });
    return res.json(after);
  }));

  router.post('/flags', requirePermission('flags.write'), safe(async (req, res) => {
    const body = req.body || {};
    let flag;
    try {
      const v = validator();
      flag = {
        key: v.str(body.key, 'key', { required: true, max: 40, pattern: flagService.KEY_RE }),
        label: v.str(body.label, 'label', { required: true, max: 60 }),
        description: v.str(body.description, 'description', { max: 300 }) || '',
        enabled: v.bool(body.enabled, 'enabled') === true,
        rollout: v.int(body.rollout, 'rollout', { min: 0, max: 100 }),
      };
      v.done();
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      throw error;
    }
    if (flag.rollout === undefined) flag.rollout = flag.enabled ? 100 : 0;
    const all = await flagService.loadFlags({ fresh: true });
    if (all[flag.key]) return res.status(409).json({ error: 'A flag with that key already exists' });
    const reason = String(body.reason || '').slice(0, 500);
    const now = new Date().toISOString();
    await writeConfigDoc('flags', (current) => {
      const flags = storedFlagsOf(current);
      flags[flag.key] = { ...flag, updatedAt: now, updatedBy: req.admin.email };
      return { flags };
    }, { by: req.admin.email, reason });
    flagService.clearFlagCache();
    await audit(req, 'flags.create', { target: `flag:${flag.key}`, reason, meta: { enabled: flag.enabled, rollout: flag.rollout } });
    return res.status(201).json(publicFlag({ ...flag, updatedAt: now, updatedBy: req.admin.email }));
  }));
}

module.exports = { register };
