/**
 * Paywalls & experiments (paywall.read / paywall.write). Logic: services/paywallService.js.
 */

const { getFirestore } = require('firebase-admin/firestore');
const paywallService = require('../../services/paywallService');
const { writeConfigDoc } = require('../../services/remoteConfigStore');
const { validator, handleValidation, newId } = require('../controlUtil');

const DEFAULTS_NOTE = {
  meaning: 'A null field means the app shows its built-in copy for that field.',
  placement: paywallService.emptyPlacement(),
};

function register(router, kit) {
  const { requirePermission, requireReason, audit, safe } = kit;

  const save = (req, mutate) => writeConfigDoc('paywall', (current) => {
    const merged = paywallService.mergePaywall(current);
    const experiments = {};
    for (const e of merged.experiments) experiments[e.id] = e;
    const next = mutate({ placements: merged.placements, experiments });
    return { placements: next.placements, experiments: next.experiments };
  }, { by: req.admin.email, reason: req.reason || '' }).then((stored) => {
    paywallService.clearPaywallCache();
    return paywallService.mergePaywall(stored);
  });

  const findExperiment = async (id) => {
    const merged = await paywallService.loadPaywall({ fresh: true });
    return merged.experiments.find((e) => e.id === id) || null;
  };

  router.get('/paywall', requirePermission('paywall.read'), safe(async (req, res) => {
    const merged = await paywallService.loadPaywall({ fresh: true });
    res.json({ placements: merged.placements, experiments: merged.experiments, defaults: DEFAULTS_NOTE });
  }));

  router.put('/paywall/placements/:placement', requirePermission('paywall.write'), requireReason(), safe(async (req, res) => {
    const placement = String(req.params.placement);
    if (!paywallService.PLACEMENTS.includes(placement)) return res.status(404).json({ error: 'Unknown placement' });
    let fields;
    try {
      const v = validator();
      fields = paywallService.validatePlacementFields(req.body, v);
      v.done();
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      throw error;
    }
    const merged = await save(req, (state) => {
      state.placements[placement] = { ...state.placements[placement], ...fields };
      return state;
    });
    await audit(req, 'paywall.placement.update', { target: `paywall:${placement}`, reason: req.reason, meta: { fields: Object.keys(fields) } });
    return res.json(merged.placements[placement]);
  }));

  router.post('/paywall/experiments', requirePermission('paywall.write'), requireReason(), safe(async (req, res) => {
    let exp;
    try {
      exp = paywallService.validateExperiment(req.body, null);
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      throw error;
    }
    const id = newId('exp', 10);
    const experiment = {
      id, ...exp, status: 'draft', startedAt: null, stoppedAt: null,
      createdAt: new Date().toISOString(), createdBy: req.admin.email,
    };
    await save(req, (state) => {
      if (Object.keys(state.experiments).length >= 100) throw Object.assign(new Error('too many'), { status: 409 });
      state.experiments[id] = experiment;
      return state;
    }).catch((error) => {
      if (error.status === 409) return null;
      throw error;
    });
    if (!(await findExperiment(id))) return res.status(409).json({ error: 'Too many experiments stored; delete old ones first' });
    await audit(req, 'paywall.experiment.create', { target: `experiment:${id}`, reason: req.reason, meta: { placement: exp.placement } });
    return res.status(201).json(experiment);
  }));

  router.put('/paywall/experiments/:id', requirePermission('paywall.write'), requireReason(), safe(async (req, res) => {
    const existing = await findExperiment(String(req.params.id));
    if (!existing) return res.status(404).json({ error: 'No experiment with that id' });
    if (existing.status !== 'draft' && (req.body.variants !== undefined || req.body.placement !== undefined)) {
      return res.status(409).json({ error: 'Variants and placement can only change while the experiment is a draft' });
    }
    let exp;
    try {
      exp = paywallService.validateExperiment(req.body, existing);
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      throw error;
    }
    const merged = await save(req, (state) => {
      state.experiments[existing.id] = { ...state.experiments[existing.id], ...exp, updatedAt: new Date().toISOString() };
      return state;
    });
    await audit(req, 'paywall.experiment.update', { target: `experiment:${existing.id}`, reason: req.reason });
    return res.json(merged.experiments.find((e) => e.id === existing.id));
  }));

  router.post('/paywall/experiments/:id/start', requirePermission('paywall.write'), requireReason(), safe(async (req, res) => {
    const merged0 = await paywallService.loadPaywall({ fresh: true });
    const existing = merged0.experiments.find((e) => e.id === String(req.params.id));
    if (!existing) return res.status(404).json({ error: 'No experiment with that id' });
    if (existing.status !== 'draft') return res.status(409).json({ error: 'Only a draft experiment can start (a stopped one is final; copy it instead)' });
    const clash = merged0.experiments.find((e) => e.status === 'running' && e.placement === existing.placement);
    if (clash) return res.status(409).json({ error: `Experiment ${clash.id} is already running on the ${existing.placement} paywall` });
    const merged = await save(req, (state) => {
      state.experiments[existing.id] = { ...state.experiments[existing.id], status: 'running', startedAt: new Date().toISOString() };
      return state;
    });
    await audit(req, 'paywall.experiment.start', { target: `experiment:${existing.id}`, reason: req.reason });
    return res.json(merged.experiments.find((e) => e.id === existing.id));
  }));

  router.post('/paywall/experiments/:id/stop', requirePermission('paywall.write'), requireReason(), safe(async (req, res) => {
    const existing = await findExperiment(String(req.params.id));
    if (!existing) return res.status(404).json({ error: 'No experiment with that id' });
    if (existing.status !== 'running') return res.status(409).json({ error: 'Only a running experiment can stop' });
    const merged = await save(req, (state) => {
      state.experiments[existing.id] = { ...state.experiments[existing.id], status: 'stopped', stoppedAt: new Date().toISOString() };
      return state;
    });
    await audit(req, 'paywall.experiment.stop', { target: `experiment:${existing.id}`, reason: req.reason });
    return res.json(merged.experiments.find((e) => e.id === existing.id));
  }));

  router.get('/paywall/experiments/:id/results', requirePermission('paywall.read'), safe(async (req, res) => {
    const existing = await findExperiment(String(req.params.id));
    if (!existing) return res.status(404).json({ error: 'No experiment with that id' });
    const snap = await getFirestore().collection('paywall_experiment_stats').doc(existing.id).get();
    const results = paywallService.computeResults(existing, snap.exists ? snap.data() : null);
    return res.json({ ...results, experimentId: existing.id, status: results.status,
      method: 'Exploratory two-proportion z-tests vs control; Bonferroni-adjusted p-values; expected cells must each be at least 5' });
  }));
}

module.exports = { register };
