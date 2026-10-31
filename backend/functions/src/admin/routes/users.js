/**
 * Users (users.read): search, detail, timeline, and the account actions — reveal birth
 * data (audited), block / unblock, soft delete / restore, GDPR export.
 *
 * Birth date, time and place appear only in POST /users/:uid/reveal. Every action that
 * changes an account writes its audit entry first (auditOrFail): if the entry cannot be
 * stored the action does not happen.
 */

const { getFirestore } = require('firebase-admin/firestore');
const accountService = require('../../services/accountService');
const journalService = require('../../services/journalService');
const accountExport = require('../accountExport');
const { allDocuments, requiredRead } = require('../dataReads');
const { toPurchase } = require('../../services/paymentEventsService');
const {
  toIso, toMs, pageParams, encodeCursor, userSummary, statusOf, rangeFromQuery, AdminInputError,
  toJob, buildTimeline, loadUser, BIRTH_FIELDS,
} = require('../userData');

function cleanQ(v, max = 200) {
  return typeof v === 'string' ? v.trim().slice(0, max) : '';
}

function validUid(uid) {
  return typeof uid === 'string' && uid.length > 0 && uid.length <= 128 && !uid.includes('/');
}

/** In-memory filters that are not the primary Firestore filter. */
function rowFilter(q, trialUids) {
  const dates = q.signupFrom || q.signupTo ? rangeFromQuery({ from: q.signupFrom, to: q.signupTo }, 'lifetime') : null;
  return (u, uid) => {
    const s = userSummary(uid, u);
    if (u.isPremium === true && trialUids.has(uid)) s.subscription = 'trial';
    if (q.country && String(u.country || '').toUpperCase() !== String(q.country).toUpperCase()) return false;
    if (q.subscription && ['free', 'pro', 'expired', 'trial'].includes(q.subscription) && s.subscription !== q.subscription) return false;
    if (q.status && ['active', 'blocked', 'deleted'].includes(q.status) && s.status !== q.status) return false;
    if (dates) {
      const signup = toMs(u.signupAt) || toMs(u.createdAt);
      if (!signup) return false;
      if (signup < dates.fromMs || signup > dates.toMs) return false;
    }
    return true;
  };
}

function sortComparator(sort) {
  if (sort === 'oldest') {
    return (a, b) => {
      const tA = toMs(a.signupAt) || 0;
      const tB = toMs(b.signupAt) || 0;
      if (tA && tB) return tA - tB;
      if (tA && !tB) return -1;
      if (!tA && tB) return 1;
      return String(a.uid).localeCompare(String(b.uid));
    };
  }
  if (sort === 'last_active') {
    return (a, b) => {
      const tA = toMs(a.lastActiveAt) || 0;
      const tB = toMs(b.lastActiveAt) || 0;
      if (tA && tB) return tB - tA;
      if (tA && !tB) return -1;
      if (!tA && tB) return 1;
      const sA = toMs(a.signupAt) || 0;
      const sB = toMs(b.signupAt) || 0;
      if (sA !== sB) return sB - sA;
      return String(a.uid).localeCompare(String(b.uid));
    };
  }
  // Default: 'newest' (new to old)
  return (a, b) => {
    const tA = toMs(a.signupAt) || 0;
    const tB = toMs(b.signupAt) || 0;
    if (tA && tB) return tB - tA;
    if (tA && !tB) return -1;
    if (!tA && tB) return 1;
    return String(a.uid).localeCompare(String(b.uid));
  };
}

async function searchUsers(query) {
  const db = getFirestore();
  const users = db.collection('users');
  const { limit, offset } = pageParams(query);
  const q = cleanQ(query.q);
  for (const [key, allowed] of Object.entries({ field: ['uid', 'email', 'name', 'any'], sort: ['newest', 'oldest', 'last_active'], status: ['active', 'blocked', 'deleted'], subscription: ['free', 'pro', 'expired', 'trial'] })) {
    if (query[key] && !allowed.includes(query[key])) throw new AdminInputError(`Unknown ${key} filter.`);
  }
  if (query.country && (typeof query.country !== 'string' || !/^[a-z]{2}$/i.test(query.country))) throw new AdminInputError('Country must be a two-letter code.');
  if (query.q != null && (typeof query.q !== 'string' || query.q.length > 200)) throw new AdminInputError('Search text must be at most 200 characters.');
  if (query.signupFrom || query.signupTo) rangeFromQuery({ from: query.signupFrom, to: query.signupTo }, 'lifetime');
  const field = query.field || 'any';
  const sort = query.sort || 'newest';
  const cmp = sortComparator(sort);
  const trials = await requiredRead('Trial subscription evidence', () => allDocuments(db.collection('subscriptions').where('status', '==', 'trial')));
  const trialUids = new Set(trials.docs.filter((doc) => Number(doc.data().expiresAtMs) > Date.now() && doc.data().environment !== 'SANDBOX').map((doc) => doc.data().uid || doc.id));
  const keep = rowFilter(query, trialUids);
  // Project only safe list fields, read every candidate page, then apply the stable global
  // sort. This preserves old accounts with createdAt but no signupAt and case-insensitive
  // historical names/emails without pretending a capped prefix query found every match.
  let base = users;
  if (query.status === 'blocked' || query.status === 'deleted') base = base.where('status', '==', query.status);
  else if (['pro', 'trial'].includes(query.subscription)) base = base.where('isPremium', '==', true);
  const snap = await requiredRead('User search', () => allDocuments(base.select('name', 'email', 'signupAt', 'createdAt', 'lastActiveAt', 'country', 'isPremium', 'premiumExpiresAtMs', 'premiumProductId', 'status', 'platform', 'appVersion')));
  const rows = [];
  const text = q.toLocaleLowerCase('en-US');
  for (const doc of snap.docs) {
    const data = doc.data();
    const matches = !q || (['uid', 'any'].includes(field) && doc.id === q)
      || (['email', 'any'].includes(field) && String(data.email || '').toLocaleLowerCase('en-US') === text)
      || (['name', 'any'].includes(field) && String(data.name || '').toLocaleLowerCase('en-US').startsWith(text));
    if (matches && keep(data, doc.id)) {
      const row = userSummary(doc.id, data);
      if (data.isPremium === true && trialUids.has(doc.id)) row.subscription = 'trial';
      rows.push(row);
    }
  }
  rows.sort(cmp);
  const items = rows.slice(offset, offset + limit);
  const nextCursor = (offset + limit < rows.length) ? encodeCursor(offset + limit) : null;
  return { items, nextCursor, total: rows.length };
}

async function userDetail(uid, user) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const [backup, natal, payments, subscription, jobs, ledger] = await Promise.all([
    requiredRead('Saved profile', () => userRef.collection('backups').doc('latest').get()),
    requiredRead('Chart', () => userRef.collection('userdata').doc('natalChart').get()),
    requiredRead('Payment history', () => allDocuments(db.collection('payment_events').where('uid', '==', uid))),
    requiredRead('Subscription', () => db.collection('subscriptions').doc(uid).get()),
    requiredRead('Report history', () => allDocuments(db.collection('report_jobs').where('uid', '==', uid))),
    requiredRead('Recent wallet entries', () => userRef.collection('ledger').orderBy('createdAt', 'desc').limit(30).get()),
  ]);

  const b = backup && backup.exists ? backup.data() : {};
  const hasBirthProfile = Boolean(user.birthDate || b.profile_birthYear || b.profile_birthDay);
  const hasChart = Boolean(natal && natal.exists);

  const featureCounts = user.featureCounts && typeof user.featureCounts === 'object' ? user.featureCounts : {};
  const featureLastAt = user.featureLastAt && typeof user.featureLastAt === 'object' ? user.featureLastAt : {};
  const featuresUsed = Object.entries(featureCounts)
    .map(([feature, count]) => ({ feature, count: Number(count) || 0, lastAt: toIso(featureLastAt[feature]) }))
    .sort((x, y) => y.count - x.count);

  const purchases = payments.docs
    .map((d) => toPurchase(d.id, d.data(), user.email || null))
    .sort((x, y) => Date.parse(y.at) - Date.parse(x.at));
  const paid = purchases.filter((p) => p.status === 'completed' && !p.isTrial && p.environment !== 'SANDBOX' && (p.amountUsd || 0) > 0
    && ['INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE'].includes(p.eventType));
  const refunds = purchases.filter((p) => p.status === 'refunded');
  const monetaryEvents = purchases.filter((p) => p.environment !== 'SANDBOX' && !p.isTrial
    && (p.status === 'refunded' || (p.status === 'completed' && ['INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE'].includes(p.eventType))));
  const unknownUsd = monetaryEvents.filter((p) => typeof p.amountUsd !== 'number' || !Number.isFinite(p.amountUsd)).length;
  const knownEventTypes = new Set(['INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE', 'UNCANCELLATION', 'CANCELLATION', 'PRODUCT_CHANGE', 'TRANSFER', 'TEST', 'EXPIRATION', 'BILLING_ISSUE', 'SUBSCRIPTION_PAUSED']);
  const unclassifiedPayments = purchases.filter((p) => !p.isTrial && p.environment !== 'SANDBOX' && p.status === 'completed' && !knownEventTypes.has(p.eventType)).length;
  const revenueUsd = Math.round((paid.reduce((s, p) => s + p.amountUsd, 0)
    - refunds.filter((p) => p.environment !== 'SANDBOX').reduce((s, p) => s + Math.abs(p.amountUsd || 0), 0)) * 100) / 100;

  let activeSubscription = null;
  const sub = subscription && subscription.exists ? subscription.data() : null;
  if (sub && ['active', 'trial', 'cancelled', 'billing_issue'].includes(sub.status) && (!sub.expiresAtMs || sub.expiresAtMs > Date.now())) {
    activeSubscription = {
      productId: sub.productId || null,
      period: sub.period || null,
      status: sub.status,
      expiresAt: toIso(sub.expiresAtMs),
      willRenew: typeof sub.willRenew === 'boolean' ? sub.willRenew : null,
      source: 'webhook',
    };
  } else if (user.isPremium === true) {
    activeSubscription = {
      productId: user.premiumProductId || null,
      period: user.premiumPlan || null,
      status: user.manualPro === true || user.premiumProductId === 'admin_override' ? 'manual_grant' : 'active',
      expiresAt: toIso(user.premiumExpiresAtMs),
      willRenew: null,
      source: 'users_doc',
    };
  }

  const jobDocs = jobs.docs.map((d) => ({ id: d.id, ...d.data() }));
  const reportsGenerated = jobDocs.filter((j) => ['generated', 'delivered'].includes(j.status)).length;
  const reportFailures = jobDocs
    .filter((j) => j.status === 'failed')
    .sort((x, y) => (y.updatedAtMs || 0) - (x.updatedAtMs || 0))
    .slice(0, 20)
    .map((j) => ({ jobId: j.id, type: j.type, at: toIso(j.finishedAtMs || j.updatedAtMs), error: j.error || null }));

  const askLedger = ledger.docs.map((d) => d.data()).filter((l) => l.type === 'spend' && /ASK|PALMISTRY/.test(String(l.reason)));
  const questionsAsked = Number.isFinite(Number(featureCounts.ask)) && featureCounts.ask != null
    ? Number(featureCounts.ask)
    : null;

  const notif = user.notifStats && typeof user.notifStats === 'object' ? user.notifStats : null;

  return {
    account: {
      uid,
      name: user.name || null,
      email: user.email || null,
      signupAt: toIso(user.signupAt) || toIso(user.createdAt),
      lastActiveAt: toIso(user.lastActiveAt),
      device: user.device || null,
      platform: user.platform || null,
      appVersion: user.appVersion || null,
      country: user.country || null,
      status: statusOf(user),
      ...(user.status === 'blocked' && user.blockedReason ? { blockedReason: user.blockedReason } : {}),
      ...(user.status === 'deleted' ? { hardDeleteAfter: toIso(user.hardDeleteAfterMs || user.hardDeleteAfter) } : {}),
    },
    astrology: {
      hasBirthProfile,
      chartStatus: hasChart ? 'ready' : (hasBirthProfile ? 'partial' : 'missing'),
      ...(user.zodiacSign ? { zodiacSign: String(user.zodiacSign).slice(0, 20) } : {}),
    },
    behavior: {
      lastSessionAt: toIso(user.lastActiveAt),
      featuresUsed,
      questionsAsked,
      recentQuestionSpends: askLedger.length,
      reportsGenerated,
      notificationInteractions: notif
        ? { received: Number(notif.received) || 0, opened: Number(notif.opened) || 0 }
        : { received: null, opened: null, status: 'no_data' },
      funnel: user.funnel && typeof user.funnel === 'object'
        ? Object.fromEntries(Object.entries(user.funnel).map(([k, v]) => [k, toIso(v)]))
        : {},
    },
    monetization: {
      activeSubscription,
      entitlements: {
        isPro: user.isPremium === true,
        manualPro: user.manualPro === true,
        natalChartUnlocked: user.natalChartUnlocked === true,
        forecast2027Unlocked: user.forecast2027Unlocked === true,
        compatibilityReportsRemaining: Math.max(0, Number(user.compatibilityReportsRemaining || 0) - Number(user.compatibilityUsed || 0)),
        partnerChangeCredits: Number(user.partnerChangeCredits) || 0,
      },
      purchases,
      refunds,
      revenueUsd: unknownUsd || unclassifiedPayments ? null : revenueUsd,
      knownRevenueUsd: revenueUsd,
      revenueHint: unknownUsd || unclassifiedPayments ? `${unknownUsd} payment/refund record(s) lack a USD amount; ${unclassifiedPayments} completed record(s) lack a known event type. The lifetime total is unknown; known amounts total $${revenueUsd.toFixed(2)}.` : 'Recorded production payments less refunds, before store fees. Not bank payouts.',
      subscriptionHint: activeSubscription?.source === 'users_doc' ? 'This is the stored app account flag, not a fresh store verification. Use Verify entitlement to compare with RevenueCat.' : 'This subscription record comes from stored webhook data. Use Verify entitlement for a current RevenueCat check.',
      paymentEventCount: purchases.length,
      purchaseCount: unclassifiedPayments ? null : purchases.filter((p) => !p.isTrial && p.environment !== 'SANDBOX' && ['INITIAL_PURCHASE', 'RENEWAL', 'NON_RENEWING_PURCHASE'].includes(p.eventType) && p.status === 'completed').length,
      refundCount: refunds.filter((p) => p.environment !== 'SANDBOX').length,
      questionBalance: Number.isFinite(Number(user.questions)) ? Number(user.questions) : null,
      manualGrants: Array.isArray(user.manualGrants) ? user.manualGrants : [],
      ledger: ledger.docs.map((d) => {
        const l = d.data();
        return { id: d.id, type: l.type || null, amount: Number(l.amount) || 0, reason: l.reason || null, at: toIso(l.createdAt) };
      }),
    },
    support: {
      tickets: [],
      reportFailures,
      accountStatus: statusOf(user),
      reportJobs: jobDocs
        .sort((x, y) => (y.createdAtMs || 0) - (x.createdAtMs || 0))
        .slice(0, 20)
        .map((j) => toJob(j.id, j, user.email || null)),
    },
  };
}


function register(router, kit) {
  const { requirePermission, requireReason, requireRecentLogin, auditOrFail, safe } = kit;
  const read = requirePermission('users.read');

  router.get('/users', read, safe(async (req, res) => {
    res.json(await searchUsers(req.query || {}));
  }));

  router.get('/users/:uid', read, safe(async (req, res) => {
    const user = await loadUser(req.params.uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    return res.json(await userDetail(req.params.uid, user));
  }));

  router.get('/users/:uid/timeline', requirePermission('support.read'), safe(async (req, res) => {
    const user = await loadUser(req.params.uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    return res.json({ events: await buildTimeline(req.params.uid, user) });
  }));

  // Uses the user page's normal access. No PII-reveal gate, extra permission, or prompt.
  const journalRead = (action, handler) => [read, safe(async (req, res) => {
    if (!validUid(req.params.uid)) return res.status(400).json({ error: 'Invalid user' });
    const user = await loadUser(req.params.uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    await auditOrFail(req, action, { target: `user:${req.params.uid}`,
      meta: { ...(req.params.entry ? { entry: req.params.entry } : {}) } });
    res.set('Cache-Control', 'no-store');
    try { return await handler(req, res); }
    catch (error) { if (error.status === 400) return res.status(400).json({ error: error.message }); throw error; }
  })];
  router.get('/users/:uid/journal', ...journalRead('users.journal.list', async (req, res) => {
    let migrationWarning;
    try { await journalService.migrateLegacy(req.params.uid); }
    catch (error) {
      if (!error.permanent) throw error;
      migrationWarning = 'An older backup could not be read. It has been preserved; versioned entries are shown below.';
    }
    res.json({ ...await journalService.list(req.params.uid, req.query), ...(migrationWarning ? { migrationWarning } : {}) });
  }));
  router.get('/users/:uid/journal/:entry/versions', ...journalRead('users.journal.versions', async (req, res) => {
    res.json(await journalService.versions(req.params.uid, req.params.entry));
  }));
  router.get('/users/:uid/journal/:entry', ...journalRead('users.journal.read', async (req, res) => {
    const entry = await journalService.read(req.params.uid, req.params.entry, req.query);
    if (!entry) return res.status(404).json({ error: 'Journal entry not found' });
    return res.json(entry);
  }));

  router.post('/users/:uid/reveal', requirePermission('users.read', 'users.pii'), requireRecentLogin(15), requireReason(), safe(async (req, res) => {
    const uid = req.params.uid;
    const user = await loadUser(uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    const db = getFirestore();
    const backupSnap = await requiredRead('Birth profile', () => db.collection('users').doc(uid).collection('backups').doc('latest').get());
    const b = backupSnap.exists ? backupSnap.data() : {};

    let natalSnap = null;
    if (!user.birthDate && !b.profile_birthYear && !b.birthDate && !user.birthPlace && !b.profile_birthPlace && !b.birthPlace) {
      natalSnap = await requiredRead('Chart birth details', () => db.collection('users').doc(uid).collection('userdata').doc('natalChart').get());
    }
    const n = natalSnap && natalSnap.exists ? natalSnap.data() : {};

    let birthDate = typeof user.birthDate === 'string' && user.birthDate ? user.birthDate : null;
    if (!birthDate && typeof b.birthDate === 'string' && b.birthDate) birthDate = b.birthDate;
    if (!birthDate && typeof b.profile_birthDate === 'string' && b.profile_birthDate) birthDate = b.profile_birthDate;
    if (!birthDate && (b.profile_birthYear || b.birthYear || user.birthYear) && (b.profile_birthMonth || b.birthMonth || user.birthMonth) && (b.profile_birthDay || b.birthDay || user.birthDay)) {
      const y = b.profile_birthYear || b.birthYear || user.birthYear;
      const m = b.profile_birthMonth || b.birthMonth || user.birthMonth;
      const d = b.profile_birthDay || b.birthDay || user.birthDay;
      birthDate = `${y}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
    }
    if (!birthDate && typeof n.birthDate === 'string' && n.birthDate) birthDate = n.birthDate;

    let birthTime = (typeof user.birthTime === 'string' && user.birthTime)
      || (typeof b.profile_birthTime === 'string' && b.profile_birthTime)
      || (typeof b.birthTime === 'string' && b.birthTime)
      || (typeof user.profile_birthTime === 'string' && user.profile_birthTime)
      || (typeof n.birthTime === 'string' && n.birthTime)
      || null;

    let birthPlace = (typeof user.birthPlace === 'string' && user.birthPlace)
      || (typeof b.profile_birthPlace === 'string' && b.profile_birthPlace)
      || (typeof b.birthPlace === 'string' && b.birthPlace)
      || (typeof user.profile_birthPlace === 'string' && user.profile_birthPlace)
      || (typeof n.birthPlace === 'string' && n.birthPlace)
      || null;

    // The audit entry is written before anything is returned; values are never logged.
    await auditOrFail(req, 'users.reveal_pii', {
      target: `user:${uid}`,
      reason: req.reason,
      meta: { fields: ['birthDate', 'birthTime', 'birthPlace'].filter((f) => ({ birthDate, birthTime, birthPlace })[f]) },
    });
    return res.json({ birthDate, birthTime, birthPlace });
  }));

  const statusAction = (action, permission, apply, extra = []) => router.post(
    `/users/:uid/${action}`,
    requirePermission(permission),
    ...extra,
    requireReason(),
    safe(async (req, res) => {
      const uid = req.params.uid;
      const user = await loadUser(uid);
      if (!user) return res.status(404).json({ error: 'User not found' });
      return apply(req, res, uid, user);
    }),
  );

  statusAction('block', 'users.block', async (req, res, uid, user) => {
    if (user.status === 'deleted') return res.status(409).json({ error: 'This account is deleted. Restore it first.' });
    await auditOrFail(req, 'users.block', { target: `user:${uid}`, reason: req.reason, meta: { before: statusOf(user) } });
    await accountService.setBlocked(uid, true, { by: req.admin.email, reason: req.reason });
    return res.json({ status: 'blocked' });
  });

  statusAction('unblock', 'users.block', async (req, res, uid, user) => {
    if (user.status !== 'blocked') return res.status(409).json({ error: 'This account is not blocked' });
    await auditOrFail(req, 'users.unblock', { target: `user:${uid}`, reason: req.reason });
    await accountService.setBlocked(uid, false, { by: req.admin.email });
    return res.json({ status: 'active' });
  });

  statusAction('delete', 'users.delete', async (req, res, uid, user) => {
    if (!req.body || req.body.confirm !== uid) {
      return res.status(400).json({ error: 'Type the user id in "confirm" to delete this account' });
    }
    if (user.status === 'deleted') return res.status(409).json({ error: 'This account is already deleted' });
    await auditOrFail(req, 'users.soft_delete', { target: `user:${uid}`, reason: req.reason, meta: { before: statusOf(user) } });
    const result = await accountService.softDeleteUser(uid, { by: req.admin.email, reason: req.reason });
    return res.json({
      status: 'deleted',
      hardDeleteAfter: new Date(result.hardDeleteAfterMs).toISOString(),
      authDisabled: result.authDisabled,
    });
  }, [requireRecentLogin(15)]);

  statusAction('restore', 'users.delete', async (req, res, uid, user) => {
    if (user.status !== 'deleted') return res.status(409).json({ error: 'This account is not deleted' });
    await auditOrFail(req, 'users.restore', { target: `user:${uid}`, reason: req.reason });
    const result = await accountService.restoreUser(uid);
    return res.json({ status: 'active', authEnabled: result.authEnabled });
  });

  statusAction('export', 'users.export', async (req, res, uid, user) => {
    const includeBirthData = req.body && req.body.includeBirthData === true;
    if (includeBirthData && !req.admin.permissions.includes('users.pii')) {
      return res.status(403).json({ error: 'Including birth data needs the users.pii permission', missing: ['users.pii'] });
    }
    const includeAskData = req.body?.includeAskData === true;
    if (includeAskData && !req.admin.permissions.includes('ai.logs.read')) {
      return res.status(403).json({ error: 'Including Ask content needs ai.logs.read', missing: ['ai.logs.read'] });
    }
    const includeAiTelemetry = req.admin.permissions.includes('ai.read');
    await auditOrFail(req, req.body?.cursor ? 'users.export.page' : 'users.export', {
      target: `user:${uid}`, reason: req.reason, meta: { includeBirthData, includeAskData, includeAiTelemetry, paged: req.body?.paged === true },
    });
    const options = { uid, includeBirthData, includeAskData, includeAiTelemetry, cursor: req.body?.cursor };
    if (req.body?.paged === true) return res.json(await requiredRead('Account export', () => accountExport.exportPage(options)));
    if (options.cursor) return res.status(400).json({ error: 'An export cursor requires paged mode.' });
    return res.json({ data: await requiredRead('Account export', () => accountExport.fullExport(options)) });
  }, [requireRecentLogin(15)]);
}

module.exports = { register, searchUsers, userDetail, BIRTH_FIELDS };
