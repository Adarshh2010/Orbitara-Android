/**
 * Content (content.read / content.write / content.publish). Logic: services/contentService.js.
 * The app reads published items through the public GET /content/published.
 */

const { getFirestore } = require('firebase-admin/firestore');
const contentService = require('../../services/contentService');
const { handleValidation, encodeCursor, decodeCursor, pageLimit } = require('../controlUtil');
const { allDocuments, requiredRead } = require('../dataReads');

function register(router, kit) {
  const { requirePermission, audit, safe } = kit;

  const fail = (res, error) => {
    if (handleValidation(res, error)) return true;
    if (error && error.status) {
      res.status(error.status).json({ error: error.message });
      return true;
    }
    return false;
  };

  router.get('/content', requirePermission('content.read'), safe(async (req, res) => {
    const { type, status } = req.query;
    if (type && !contentService.TYPES.includes(type)) return res.status(400).json({ error: 'Unknown content type' });
    if (status && !contentService.STATUSES.includes(status)) return res.status(400).json({ error: 'Unknown status' });
    let query = getFirestore().collection('content');
    if (type) query = query.where('type', '==', type);
    if (status) query = query.where('status', '==', status);
    const snap = await requiredRead('Content list', () => allDocuments(query));
    const q = String(req.query.q || '').trim().toLowerCase().slice(0, 100);
    let items = snap.docs.map((d) => contentService.toItem(d.id, d.data()));
    if (q) {
      items = items.filter((i) => i.title.toLowerCase().includes(q)
        || i.tags.some((t) => t.includes(q)) || i.id === q);
    }
    items.sort((a, b) => String(b.updatedAt || '').localeCompare(String(a.updatedAt || '')) || a.id.localeCompare(b.id));
    const limit = pageLimit(req.query.limit);
    const offset = Math.max(0, Number((decodeCursor(req.query.cursor) || {}).o) || 0);
    const page = items.slice(offset, offset + limit);
    return res.json({
      items: page,
      nextCursor: offset + limit < items.length ? encodeCursor({ o: offset + limit }) : null,
      total: items.length,
      truncated: false,
    });
  }));

  router.get('/content/:id', requirePermission('content.read'), safe(async (req, res) => {
    const ref = getFirestore().collection('content').doc(String(req.params.id));
    const snap = await ref.get();
    if (!snap.exists) return res.status(404).json({ error: 'No content item with that id' });
    const versions = await requiredRead('Content version history', () => allDocuments(ref.collection('versions')
      .select('version', 'atMs', 'by', 'action').orderBy('version', 'desc'), { idDirection: 'desc' }));
    return res.json({
      ...contentService.toItem(snap.id, snap.data()),
      versions: versions.docs.map((d) => {
        const v = d.data();
        return { version: v.version, at: new Date(v.atMs).toISOString(), by: v.by, action: v.action || null };
      }),
    });
  }));

  router.get('/content/:id/preview', requirePermission('content.read'), safe(async (req, res) => {
    const snap = await getFirestore().collection('content').doc(String(req.params.id)).get();
    if (!snap.exists) return res.status(404).json({ error: 'No content item with that id' });
    const pub = contentService.toPublicItem(snap.id, snap.data());
    // Exactly what GET /content/published would hand the app for this item.
    return res.json({ rendered: { title: pub.title, body: pub.body, data: pub.data }, item: pub, status: snap.data().status });
  }));

  router.post('/content', requirePermission('content.write'), safe(async (req, res) => {
    let fields;
    try {
      fields = contentService.validateContent(req.body);
    } catch (error) {
      if (fail(res, error)) return undefined;
      throw error;
    }
    const { id, doc } = await contentService.createItem(fields, req.admin.email);
    await audit(req, 'content.create', { target: `content:${id}`, meta: { type: fields.type } });
    return res.status(201).json(contentService.toItem(id, doc));
  }));

  router.put('/content/:id', requirePermission('content.write'), safe(async (req, res) => {
    let fields;
    try {
      fields = contentService.validateContent(req.body, { partial: true });
      if (!Object.keys(fields).length) contentService.refuse(400, 'Nothing to change');
    } catch (error) {
      if (fail(res, error)) return undefined;
      throw error;
    }
    const canPublish = req.admin.permissions.includes('content.publish');
    let next;
    try {
      next = await contentService.mutateItem(String(req.params.id), req.admin.email, 'edit', (cur) => {
        // Editing live copy changes what users see, so it needs the publish permission.
        if (cur.status === 'published' && !canPublish) contentService.refuse(403, 'Editing published content needs content.publish');
        return fields;
      });
    } catch (error) {
      if (fail(res, error)) return undefined;
      throw error;
    }
    await audit(req, 'content.update', { target: `content:${req.params.id}`, meta: { fields: Object.keys(fields), version: next.version } });
    return res.json(contentService.toItem(String(req.params.id), next));
  }));

  for (const action of ['publish', 'schedule', 'archive', 'unpublish']) {
    router.post(`/content/:id/${action}`, requirePermission('content.publish'), safe(async (req, res) => {
      let next;
      try {
        const opts = {};
        if (action === 'schedule') opts.publishAtMs = contentService.validatePublishAt((req.body || {}).publishAt);
        next = await contentService.mutateItem(String(req.params.id), req.admin.email, action,
          (cur) => contentService.TRANSITIONS[action](cur, opts));
      } catch (error) {
        if (fail(res, error)) return undefined;
        throw error;
      }
      await audit(req, `content.${action}`, {
        target: `content:${req.params.id}`,
        reason: String((req.body && req.body.reason) || '').slice(0, 500),
        meta: { status: next.status, publishAtMs: next.publishAtMs || null },
      });
      return res.json(contentService.toItem(String(req.params.id), next));
    }));
  }
}

module.exports = { register };
