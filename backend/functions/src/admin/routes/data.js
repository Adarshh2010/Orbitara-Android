/**
 * Data management (data.manage): document counts per collection, safe summaries of each
 * (no birth data, no secrets, no message bodies), and the purge of soft-deleted accounts
 * whose 30-day grace period has passed.
 */

const { getFirestore } = require('firebase-admin/firestore');
const accountService = require('../../services/accountService');
const { toPurchase } = require('../../services/paymentEventsService');
const { toIso, pageParams, scanPage, userSummary, toJob } = require('../userData');

/** key → label, the query to count/list, and the safe summary of one document. */
const COLLECTIONS = {
  users: {
    label: 'Users',
    query: (db) => db.collection('users'),
    summary: (id, d) => {
      const s = userSummary(id, d);
      delete s.email;
      delete s.name;
      return s;
    },
  },
  profiles: {
    label: 'Birth profiles (backups)',
    query: (db) => db.collectionGroup('backups'),
    summary: (id, d, doc) => ({
      uid: doc && doc.ref && doc.ref.path ? doc.ref.path.split('/')[1] : null,
      hasBirthDate: Boolean(d.profile_birthYear || d.profile_birthDay),
      hasBirthTime: Boolean(d.profile_birthTime),
      hasJournal: Boolean(d.journal),
      updatedAt: toIso(d.updatedAt),
    }),
  },
  reports: {
    label: 'Report jobs',
    query: (db) => db.collection('report_jobs'),
    summary: (id, d) => toJob(id, d),
  },
  purchases: {
    label: 'Payment events',
    query: (db) => db.collection('payment_events'),
    summary: (id, d) => toPurchase(id, d),
  },
  subscriptions: {
    label: 'Subscriptions',
    query: (db) => db.collection('subscriptions'),
    summary: (id, d) => ({
      uid: d.uid || id, productId: d.productId || null, period: d.period || null, status: d.status || null,
      expiresAt: toIso(d.expiresAtMs), willRenew: typeof d.willRenew === 'boolean' ? d.willRenew : null,
    }),
  },
  notifications: {
    label: 'Notification deliveries',
    query: (db) => db.collection('notification_deliveries'),
    summary: (id, d) => ({
      id, campaignId: d.campaignId || null, uid: d.uid || null, sentAt: toIso(d.sentAtMs),
      delivered: d.delivered ?? null, opened: d.opened ?? null, clicked: d.clicked ?? null,
    }),
  },
  ai_jobs: {
    label: 'AI calls',
    query: (db) => db.collection('ai_calls'),
    summary: (id, d) => ({
      id, at: toIso(d.atMs || d.at), feature: d.feature || null, model: d.model || null, ok: d.ok ?? null,
      latencyMs: d.latencyMs ?? null, costUsd: d.costUsd ?? null, promptVersion: d.promptVersion || null,
    }),
  },
  content: {
    label: 'Content',
    query: (db) => db.collection('content'),
    summary: (id, d) => ({
      id, type: d.type || null, title: d.title || null, status: d.status || null, locale: d.locale || null,
      updatedAt: toIso(d.updatedAt || d.updatedAtMs),
    }),
  },
};

function register(router, kit) {
  const { requirePermission, requireReason, requireRecentLogin, auditOrFail, safe } = kit;
  const manage = requirePermission('data.manage');

  router.get('/data/collections', manage, safe(async (req, res) => {
    const db = getFirestore();
    const items = await Promise.all(Object.entries(COLLECTIONS).map(async ([key, c]) => {
      let count = null;
      try {
        count = (await c.query(db).count().get()).data().count;
      } catch (error) {
        console.error(`Count failed for ${key}:`, error.message);
      }
      return { key, label: c.label, count, ...(count == null ? { status: 'not_connected' } : {}) };
    }));
    res.json({ items });
  }));

  router.post('/data/purge-deleted-users', manage, requireRecentLogin(15), requireReason(), safe(async (req, res) => {
    const db = getFirestore();
    let dueDocs = [];
    try {
      const snap = await db.collection('users')
        .where('status', '==', 'deleted').where('hardDeleteAfterMs', '<=', Date.now()).limit(200).get();
      dueDocs = snap.docs;
    } catch (_) {
      try {
        const snap = await db.collection('users').where('status', '==', 'deleted').limit(200).get();
        dueDocs = snap.docs.filter((d) => (d.data().hardDeleteAfterMs || 0) <= Date.now());
      } catch (__) {
        dueDocs = [];
      }
    }
    await auditOrFail(req, 'data.purge_deleted_users', { reason: req.reason, target: 'users:deleted', meta: { due: dueDocs.length } });
    const { purged, failed } = await accountService.purgeDeletedUsers();
    return res.json({ purged: purged.length, failed: failed.length, purgedUids: purged, failedUids: failed });
  }));

  router.get('/data/:key', manage, safe(async (req, res) => {
    const c = COLLECTIONS[req.params.key];
    if (!c) return res.status(404).json({ error: 'Unknown collection' });
    const { limit, offset } = pageParams(req.query || {});
    const { docs, nextCursor } = await scanPage(c.query(getFirestore()), { offset, limit });
    return res.json({ items: docs.map((d) => c.summary(d.id, d.data(), d)), nextCursor });
  }));
}

module.exports = { register, COLLECTIONS };
