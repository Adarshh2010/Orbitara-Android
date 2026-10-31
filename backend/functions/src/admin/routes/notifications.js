/**
 * Notifications (notifications.read / .write / .send). Logic: services/notificationService.js.
 */

const { getFirestore } = require('firebase-admin/firestore');
const ns = require('../../services/notificationService');
const { newId, validator, handleValidation, rangeFrom, encodeCursor, decodeCursor, pageLimit, DEEP_LINK_RE } = require('../controlUtil');
const { allDocuments, documentPages, requiredRead } = require('../dataReads');

const SEND_NOW_BUDGET_MS = 45 * 1000;

function register(router, kit) {
  const { requirePermission, requireReason, audit, safe } = kit;
  const templates = () => getFirestore().collection('notification_templates');
  const campaigns = () => getFirestore().collection('notification_campaigns');

  const validate = (res, fn) => {
    try {
      return { ok: true, value: fn() };
    } catch (error) {
      if (handleValidation(res, error)) return { ok: false };
      throw error;
    }
  };

  // ---------------- templates
  router.get('/notifications/templates', requirePermission('notifications.read'), safe(async (req, res) => {
    await ns.ensureDefaultTemplates();
    const snap = await requiredRead('Notification templates', () => allDocuments(templates()));
    const items = snap.docs.map((d) => ns.toTemplate(d.id, d.data())).sort((a, b) => a.key.localeCompare(b.key));
    res.json({ items, nextCursor: null, total: items.length });
  }));

  router.post('/notifications/templates', requirePermission('notifications.write'), safe(async (req, res) => {
    const r = validate(res, () => ns.validateTemplate(req.body));
    if (!r.ok) return undefined;
    const id = newId('tpl');
    const now = Date.now();
    const doc = { ...r.value, createdAtMs: now, updatedAtMs: now, updatedBy: req.admin.email };
    await templates().doc(id).set(doc);
    await audit(req, 'notifications.template.create', { target: `template:${id}`, meta: { key: doc.key } });
    return res.status(201).json(ns.toTemplate(id, doc));
  }));

  router.put('/notifications/templates/:id', requirePermission('notifications.write'), safe(async (req, res) => {
    const ref = templates().doc(String(req.params.id));
    const snap = await ref.get();
    if (!snap.exists) return res.status(404).json({ error: 'No template with that id' });
    const r = validate(res, () => ns.validateTemplate(req.body, { partial: true }));
    if (!r.ok) return undefined;
    for (const k of Object.keys(r.value)) if (r.value[k] === undefined) delete r.value[k];
    const doc = { ...snap.data(), ...r.value, updatedAtMs: Date.now(), updatedBy: req.admin.email };
    await ref.set(doc);
    await audit(req, 'notifications.template.update', { target: `template:${ref.id}`, meta: { fields: Object.keys(r.value) } });
    return res.json(ns.toTemplate(ref.id, doc));
  }));

  // ---------------- campaigns
  router.get('/notifications/campaigns', requirePermission('notifications.read'), safe(async (req, res) => {
    const status = req.query.status;
    if (status && !ns.CAMPAIGN_STATUSES.includes(status)) return res.status(400).json({ error: 'Unknown status' });
    let q = campaigns();
    if (status) q = ['not_sent', 'failed'].includes(status) ? q.where('status', 'in', [status, 'sent']) : q.where('status', '==', status);
    const snap = await requiredRead('Notification campaigns', () => allDocuments(q));
    const items = snap.docs.map((d) => ns.toCampaign(d.id, d.data()))
      .filter((c) => !status || c.status === status)
      .sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')) || a.id.localeCompare(b.id));
    const limit = pageLimit(req.query.limit);
    const offset = Math.max(0, Number((decodeCursor(req.query.cursor) || {}).o) || 0);
    res.json({
      items: items.slice(offset, offset + limit),
      nextCursor: offset + limit < items.length ? encodeCursor({ o: offset + limit }) : null,
      total: items.length,
      truncated: false,
    });
  }));

  const checkTemplate = async (res, templateId) => {
    if (!templateId) return true;
    const t = await templates().doc(templateId).get();
    if (!t.exists) {
      res.status(400).json({ error: 'templateId does not match a template' });
      return false;
    }
    return true;
  };

  router.post('/notifications/campaigns', requirePermission('notifications.write'), safe(async (req, res) => {
    const r = validate(res, () => ns.validateCampaign(req.body));
    if (!r.ok) return undefined;
    if (!(await checkTemplate(res, r.value.templateId))) return undefined;
    const id = newId('cmp');
    const now = Date.now();
    const doc = { ...r.value, status: 'draft', queue: [], createdAtMs: now, createdBy: req.admin.email, updatedAtMs: now, updatedBy: req.admin.email };
    await campaigns().doc(id).set(doc);
    await audit(req, 'notifications.campaign.create', { target: `campaign:${id}`, meta: { preset: doc.audience.preset, schedule: doc.schedule.type } });
    return res.status(201).json(ns.toCampaign(id, doc));
  }));

  router.put('/notifications/campaigns/:id', requirePermission('notifications.write'), safe(async (req, res) => {
    const ref = campaigns().doc(String(req.params.id));
    const snap = await ref.get();
    if (!snap.exists) return res.status(404).json({ error: 'No campaign with that id' });
    const cur = snap.data();
    if (!['draft', 'paused', 'scheduled'].includes(cur.status)) {
      return res.status(409).json({ error: `A ${cur.status} campaign cannot be edited` });
    }
    const r = validate(res, () => ns.validateCampaign(req.body, { partial: true }));
    if (!r.ok) return undefined;
    if (r.value.templateId && !(await checkTemplate(res, r.value.templateId))) return undefined;
    const merged = { ...cur, ...r.value };
    if (!merged.templateId && (!merged.title || !merged.body)) return res.status(400).json({ error: 'title and body are required without a template' });
    const patch = { ...r.value, updatedAtMs: Date.now(), updatedBy: req.admin.email };
    if (r.value.schedule && cur.status === 'scheduled') {
      // A new schedule starts fresh: forget the old run markers.
      Object.assign(patch, { lastRunId: null, lastRunDate: null, dailyCursorMs: Date.now() });
    }
    await ref.set(patch, { merge: true });
    await audit(req, 'notifications.campaign.update', { target: `campaign:${ref.id}`, meta: { fields: Object.keys(r.value) } });
    return res.json(ns.toCampaign(ref.id, { ...cur, ...patch }));
  }));

  router.post('/notifications/audience/preview', requirePermission('notifications.read'), safe(async (req, res) => {
    const r = validate(res, () => {
      const v = validator();
      const a = ns.validateAudience((req.body || {}).audience ?? { preset: 'all' }, v);
      v.done();
      return a;
    });
    if (!r.ok) return undefined;
    const frequencyCapHours = Number(req.body?.frequencyCapHours ?? 24);
    if (!Number.isFinite(frequencyCapHours) || frequencyCapHours < 1 || frequencyCapHours > 168) return res.status(400).json({ error: 'frequencyCapHours must be between 1 and 168' });
    return res.json(await ns.previewAudience(r.value, { frequencyCapHours }));
  }));

  router.post('/notifications/campaigns/:id/send', requirePermission('notifications.send'), requireReason(), safe(async (req, res) => {
    const ref = campaigns().doc(String(req.params.id));
    const snap = await ref.get();
    if (!snap.exists) return res.status(404).json({ error: 'No campaign with that id' });
    const cur = snap.data();
    if (!['draft', 'paused', 'scheduled'].includes(cur.status)) {
      return res.status(409).json({ error: `A ${cur.status} campaign cannot be sent` });
    }
    if (!cur.templateId && (!cur.title || !cur.body)) return res.status(400).json({ error: 'The campaign has no title or body' });
    const type = (cur.schedule && cur.schedule.type) || 'now';
    const pending = Array.isArray(cur.queue) && cur.queue.length > 0;
    let status;
    if (type === 'now' || pending) {
      if (type === 'now' && !pending && cur.lastRunId === 'now') {
        return res.status(409).json({ error: 'This campaign was already sent; duplicate it to send again' });
      }
      const queue = pending ? cur.queue : [{ runId: 'now' }];
      await ref.set({ status: 'sending', queue, lastRunId: type === 'now' ? 'now' : (cur.lastRunId || null), updatedAtMs: Date.now(), updatedBy: req.admin.email }, { merge: true });
      await audit(req, 'notifications.campaign.send', { target: `campaign:${ref.id}`, reason: req.reason, meta: { preset: cur.audience && cur.audience.preset } });
      const r = await ns.drainCampaign(ref.id, Date.now() + SEND_NOW_BUDGET_MS);
      status = r.status || 'sending';
    } else {
      await ref.set({ status: 'scheduled', dailyCursorMs: Date.now(), updatedAtMs: Date.now(), updatedBy: req.admin.email }, { merge: true });
      await audit(req, 'notifications.campaign.schedule', { target: `campaign:${ref.id}`, reason: req.reason, meta: { schedule: cur.schedule } });
      status = 'scheduled';
    }
    const after = (await ref.get()).data();
    const stats = ns.toCampaign(ref.id, after).stats;
    let targeted = stats.targeted;
    if (status === 'scheduled' && !targeted) targeted = (await ns.previewAudience(cur.audience || { preset: 'all' })).count;
    return res.json({ status, targeted, stats, continuing: status === 'sending' });
  }));

  for (const [action, target] of [['pause', 'paused'], ['cancel', 'cancelled']]) {
    router.post(`/notifications/campaigns/:id/${action}`, requirePermission('notifications.send'), requireReason(), safe(async (req, res) => {
      const ref = campaigns().doc(String(req.params.id));
      const snap = await ref.get();
      if (!snap.exists) return res.status(404).json({ error: 'No campaign with that id' });
      const cur = snap.data();
      const allowed = action === 'pause' ? ['scheduled', 'sending'] : ['draft', 'scheduled', 'sending', 'paused'];
      if (!allowed.includes(cur.status)) return res.status(409).json({ error: `A ${cur.status} campaign cannot be ${target}` });
      const patch = { status: target, updatedAtMs: Date.now(), updatedBy: req.admin.email };
      if (action === 'cancel') patch.queue = [];
      await ref.set(patch, { merge: true });
      await audit(req, `notifications.campaign.${action}`, { target: `campaign:${ref.id}`, reason: req.reason });
      return res.json(ns.toCampaign(ref.id, { ...cur, ...patch }));
    }));
  }

  // ---------------- test send (own device only)
  router.post('/notifications/test', requirePermission('notifications.send'), safe(async (req, res) => {
    const body = req.body || {};
    const r = validate(res, () => {
      const v = validator();
      const out = {
        title: v.str(body.title, 'title', { required: true, max: 65 }),
        body: v.str(body.body, 'body', { required: true, max: 240 }),
        deepLink: v.str(body.deepLink, 'deepLink', { max: 300, pattern: DEEP_LINK_RE }),
      };
      v.done();
      return out;
    });
    if (!r.ok) return undefined;
    const email = String(body.email || req.admin.email).trim().toLowerCase();
    if (email !== req.admin.email) return res.status(403).json({ error: 'Test pushes go only to your own account\'s devices' });
    const result = await ns.sendTestToEmail(req.admin.email, r.value);
    await audit(req, 'notifications.test', { target: `email:${req.admin.email}`, meta: { devices: result.devices, sent: result.sent } });
    if (!result.devices) {
      return res.status(404).json({ error: 'No app install signed in with your email has a push token yet. Open the app signed in with this Google account, allow notifications, and try again.' });
    }
    return res.json(result);
  }));

  // ---------------- analytics
  router.get('/notifications/analytics', requirePermission('notifications.read'), safe(async (req, res) => {
    const { fromMs, toMs, label } = rangeFrom(req.query, '30d');
    const query = getFirestore().collection('notification_deliveries')
      .where('sentAtMs', '>=', fromMs).where('sentAtMs', '<', toMs).orderBy('sentAtMs');
    const keys = ['sent', 'delivered', 'opened', 'clicked', 'converted'];
    const zero = () => Object.fromEntries(keys.map((k) => [k, 0]));
    const totals = zero();
    const byCampaign = new Map();
    await requiredRead('Notification delivery analytics', async () => {
      for await (const page of documentPages(query)) for (const doc of page) {
        const d = doc.data();
        if (d.status !== 'sent') continue;
        const row = byCampaign.get(d.campaignId) || { campaignId: d.campaignId, templateId: d.templateId || null, ...zero() };
        row.sent += 1;
        totals.sent += 1;
        for (const k of keys.slice(1)) if (d[k] === true) { row[k] += 1; totals[k] += 1; }
        byCampaign.set(d.campaignId, row);
      }
    });
    const campaignRows = [...byCampaign.values()];
    // Names for the rows (one read per campaign shown).
    const byTemplate = new Map();
    for (const row of campaignRows) {
      const c = await campaigns().doc(row.campaignId).get();
      row.name = c.exists ? c.data().name : null;
      const tid = row.templateId || (c.exists ? c.data().templateId : null) || 'custom';
      const t = byTemplate.get(tid) || { templateId: tid, ...zero() };
      for (const k of keys) t[k] += row[k];
      byTemplate.set(tid, t);
    }
    const rate = (n, d) => (d > 0 ? n / d : null);
    res.json({
      range: label,
      totals,
      rates: { deliveryRate: rate(totals.delivered, totals.sent), openRate: rate(totals.opened, totals.delivered), conversionRate: rate(totals.converted, totals.opened) },
      byTemplate: [...byTemplate.values()],
      byCampaign: campaignRows.sort((a, b) => b.sent - a.sent),
      status: totals.sent ? 'ok' : 'no_data',
      hint: totals.sent ? undefined : 'No campaign pushes were sent in this range. Delivered/opened need the app to report notification_received / notification_opened events.',
      truncated: false,
    });
  }));
}

module.exports = { register };
