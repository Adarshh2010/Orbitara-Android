/**
 * Payments (payments.read): purchases, refunds and failures from the RevenueCat webhook
 * record (`payment_events`), subscription state (`subscriptions`), per-product totals
 * (`revenue_daily`), and per-user actions: verify against RevenueCat, resync, manual
 * grants (owner / super admin, reason + recent sign-in, audited) and their revocation.
 *
 * There is deliberately no bulk grant.
 */

const { getFirestore } = require('firebase-admin/firestore');
const subscriptionService = require('../../services/subscriptionService');
const manualGrantService = require('../../services/manualGrantService');
const {
  PRODUCT_LABELS, PAID_TYPES, normalizeProductId, periodForProduct, productLabel, productType, toPurchase,
} = require('../../services/paymentEventsService');
const { toIso, pageParams, rangeFromQuery, scanPage, emailsFor, loadUser } = require('../userData');
const { allDocuments, requiredRead } = require('../dataReads');

const API_STATUSES = ['completed', 'refunded', 'failed', 'pending', 'cancelled'];

async function listPayments(query, { status } = {}) {
  const { limit, offset } = pageParams(query);
  const hasRange = query.from || query.to || query.range;
  const { fromMs, toMs } = rangeFromQuery(query, 'lifetime');
  const wantStatus = status || (API_STATUSES.includes(query.status) ? query.status : null);
  const productId = query.productId ? normalizeProductId(String(query.productId)) : null;
  const keep = (d) => {
    const p = toPurchase('', d);
    if (wantStatus) {
      if (p.status !== wantStatus) return false;
    } else if (!PAID_TYPES.has(d.type)) {
      return false; // the purchases list shows purchases and renewals by default
    }
    if (productId && d.productId !== productId) return false;
    if (query.environment && d.environment !== String(query.environment).toUpperCase()) return false;
    return true;
  };
  let base = getFirestore().collection('payment_events');
  if (hasRange) base = base.where('atMs', '>=', fromMs).where('atMs', '<=', toMs);
  base = base.orderBy('atMs', 'desc');
  const { docs, nextCursor } = await scanPage(base, { offset, limit, keep, maxScan: 2000 });
  const emails = await emailsFor(docs.map((d) => d.data().uid));
  return { items: docs.map((d) => toPurchase(d.id, d.data(), emails[d.data().uid] || null)), nextCursor };
}

function rcSummary(subscriber) {
  const now = Date.now();
  const entitlements = Object.entries(subscriber.entitlements || {}).map(([id, e]) => {
    const exp = e && e.expires_date ? Date.parse(e.expires_date) : null;
    return {
      id,
      productId: normalizeProductId(e && e.product_identifier),
      expiresAt: exp ? new Date(exp).toISOString() : null,
      active: !exp || exp > now,
    };
  });
  const activeSubscriptions = Object.entries(subscriber.subscriptions || {})
    .map(([productId, s]) => {
      const exp = s && s.expires_date ? Date.parse(s.expires_date) : null;
      return {
        productId: normalizeProductId(productId),
        label: productLabel(productId),
        expiresAt: exp ? new Date(exp).toISOString() : null,
        active: !exp || exp > now,
        willRenew: !(s && (s.unsubscribe_detected_at || s.billing_issues_detected_at)),
        billingIssue: Boolean(s && s.billing_issues_detected_at),
        periodType: (s && s.period_type) || null,
        store: (s && s.store) || null,
        isSandbox: Boolean(s && s.is_sandbox),
        refundedAt: (s && s.refunded_at) || null,
      };
    })
    .filter((s) => s.active);
  const nonSubscriptions = [];
  for (const [productId, entries] of Object.entries(subscriber.non_subscriptions || {})) {
    for (const entry of Array.isArray(entries) ? entries : []) {
      nonSubscriptions.push({
        productId: normalizeProductId(productId),
        label: productLabel(productId),
        id: (entry && (entry.id || entry.store_transaction_id)) || null,
        purchasedAt: (entry && entry.purchase_date) || null,
        store: (entry && entry.store) || null,
        isSandbox: Boolean(entry && entry.is_sandbox),
      });
    }
  }
  return { entitlements, activeSubscriptions, nonSubscriptions };
}

function appEntitlements(u) {
  return {
    isPro: u.isPremium === true,
    manualPro: u.manualPro === true,
    premiumProductId: u.premiumProductId || null,
    premiumPlan: u.premiumPlan || null,
    premiumExpiresAt: toIso(u.premiumExpiresAtMs),
    natalChartUnlocked: u.natalChartUnlocked === true,
    forecast2027Unlocked: u.forecast2027Unlocked === true,
    compatibilityReportsRemaining: Math.max(0, Number(u.compatibilityReportsRemaining || 0) - Number(u.compatibilityUsed || 0)),
    compatibilityReportsGranted: Number(u.compatibilityReportsRemaining || 0),
    questions: Number.isFinite(Number(u.questions)) ? Number(u.questions) : null,
  };
}

function envList(name, fallback) {
  return (process.env[name] || fallback).split(',').map((s) => s.trim()).filter(Boolean);
}

/** Differences between what RevenueCat says and what the app will show. */
function compare(rc, app) {
  const differences = [];
  const proIds = envList('PREMIUM_ENTITLEMENT_ID', 'Astrocat Pro,pro');
  const natalIds = envList('NATAL_CHART_ENTITLEMENT_ID', 'natal_chart,natal_chart_lifetime');
  const forecastIds = envList('FORECAST_2027_ENTITLEMENT_ID', 'forecast_2027');
  const activeEnt = (ids) => rc.entitlements.some((e) => ids.includes(e.id) && e.active);
  const bought = (pid) => rc.nonSubscriptions.filter((n) => n.productId === pid).length;

  const rcPro = activeEnt(proIds);
  if (rcPro && !app.isPro) differences.push('RevenueCat has an active Pro entitlement but the app account is not Pro');
  if (!rcPro && app.isPro && !app.manualPro && app.premiumProductId !== 'admin_override') {
    differences.push('The app account is Pro but RevenueCat has no active Pro entitlement');
  }
  const rcNatal = activeEnt(natalIds) || bought('orbitara_natal_chart_lifetime') > 0;
  if (rcNatal && !app.natalChartUnlocked) differences.push('Natal Chart was bought but is not unlocked in the app');
  const rcForecast = activeEnt(forecastIds) || bought('orbitara_forecast_2027') > 0;
  if (rcForecast && !app.forecast2027Unlocked) differences.push('Your 2027 was bought but is not unlocked in the app');
  const compatBought = bought('orbitara_compatibility_report');
  if (compatBought > app.compatibilityReportsGranted) {
    differences.push(`${compatBought} compatibility report purchase(s) but only ${app.compatibilityReportsGranted} granted in the app`);
  }
  return differences;
}

function register(router, kit) {
  const { requirePermission, requireReason, requireRecentLogin, audit, auditOrFail, safe } = kit;
  const read = requirePermission('payments.read');

  router.get('/payments/purchases', read, safe(async (req, res) => {
    res.json(await listPayments(req.query || {}));
  }));
  router.get('/payments/refunds', read, safe(async (req, res) => {
    res.json(await listPayments(req.query || {}, { status: 'refunded' }));
  }));
  router.get('/payments/failed', read, safe(async (req, res) => {
    res.json(await listPayments(req.query || {}, { status: 'failed' }));
  }));

  router.get('/payments/subscriptions', read, safe(async (req, res) => {
    const db = getFirestore();
    const subs = db.collection('subscriptions');
    const count = async (q) => {
      try {
        return (await q.count().get()).data().count;
      } catch (_) {
        return null;
      }
    };
    const live = ['active', 'trial'];
    const [weekly, monthly, yearly, active, trial, cancelled, expired] = await Promise.all([
      count(subs.where('period', '==', 'weekly').where('status', 'in', live)),
      count(subs.where('period', '==', 'monthly').where('status', 'in', live)),
      count(subs.where('period', '==', 'yearly').where('status', 'in', live)),
      count(subs.where('status', '==', 'active')),
      count(subs.where('status', '==', 'trial')),
      count(subs.where('status', '==', 'cancelled')),
      count(subs.where('status', '==', 'expired')),
    ]);
    const { limit, offset } = pageParams(req.query || {});
    const status = typeof req.query.status === 'string' ? req.query.status : null;
    const keep = (d) => !status || d.status === status;
    const { docs, nextCursor } = await scanPage(subs.orderBy('updatedAtMs', 'desc'), { offset, limit, keep });
    const emails = await emailsFor(docs.map((d) => d.data().uid || d.id));
    res.json({
      counts: { weekly, monthly, yearly, active, trial, cancelled, expired },
      items: docs.map((d) => {
        const s = d.data();
        return {
          uid: s.uid || d.id,
          userEmail: emails[s.uid || d.id] || null,
          productId: s.productId || null,
          productLabel: productLabel(s.productId),
          period: s.period || periodForProduct(s.productId),
          status: s.status || null,
          startedAt: toIso(s.startedAtMs),
          expiresAt: toIso(s.expiresAtMs),
          willRenew: typeof s.willRenew === 'boolean' ? s.willRenew : null,
        };
      }),
      nextCursor,
      source: 'webhook',
    });
  }));

  router.get('/payments/products', read, safe(async (req, res) => {
    const db = getFirestore();
    const { fromMs, toMs } = rangeFromQuery(req.query || {}, 'lifetime');
    const receipts = await requiredRead('Product payment totals', () => allDocuments(db.collection('payment_events')
      .where('atMs', '>=', fromMs).where('atMs', '<=', toMs).orderBy('atMs')));
    const totals = {};
    const empty = () => ({ purchases: 0, knownGrossUsd: 0, unknownGrossPrices: 0, refunds: 0, knownRefundsUsd: 0, unknownRefundPrices: 0, unclassifiedEvents: 0 });
    for (const id of Object.keys(PRODUCT_LABELS)) totals[id] = empty();
    const finite = (n) => typeof n === 'number' && Number.isFinite(n);
    const nonCharges = new Set(['UNCANCELLATION', 'CANCELLATION', 'PRODUCT_CHANGE', 'TRANSFER', 'TEST', 'EXPIRATION', 'BILLING_ISSUE', 'SUBSCRIPTION_PAUSED']);
    for (const doc of receipts.docs) {
      const r = doc.data();
      if (String(r.environment || '').toUpperCase() === 'SANDBOX' || r.isSandbox || r.is_sandbox || r.isTrial || r.status === 'trial' || r.type === 'TEST') continue;
      const key = r.productId || '(not recorded)';
      const row = totals[key] ||= empty();
      if (r.status === 'refunded') {
        row.refunds++;
        if (finite(r.amountUsd)) row.knownRefundsUsd += Math.abs(r.amountUsd); else row.unknownRefundPrices++;
      } else if (PAID_TYPES.has(r.type)) {
        row.purchases++;
        if (finite(r.amountUsd) && r.amountUsd >= 0) row.knownGrossUsd += r.amountUsd; else row.unknownGrossPrices++;
      } else if (['completed', 'renewal'].includes(r.status) && !nonCharges.has(r.type)) row.unclassifiedEvents++;
    }
    const round = (n) => Math.round((n + Number.EPSILON) * 100) / 100;
    res.json({
      items: Object.entries(totals).map(([productId, t]) => ({
        productId,
        label: productLabel(productId),
        type: productType(productId),
        purchases: t.unclassifiedEvents ? null : t.purchases,
        knownPurchases: t.purchases,
        revenueUsd: t.unknownGrossPrices || t.unclassifiedEvents ? null : round(t.knownGrossUsd),
        knownGrossUsd: round(t.knownGrossUsd),
        refundsUsd: t.unknownRefundPrices ? null : round(t.knownRefundsUsd),
        knownRefundsUsd: round(t.knownRefundsUsd),
        netUsd: t.unknownGrossPrices || t.unknownRefundPrices || t.unclassifiedEvents ? null : round(t.knownGrossUsd - t.knownRefundsUsd),
        unknownGrossPrices: t.unknownGrossPrices, unknownRefundPrices: t.unknownRefundPrices, unclassifiedEvents: t.unclassifiedEvents,
        refunds: t.refunds,
      })).sort((a, b) => b.knownGrossUsd - a.knownGrossUsd),
      source: 'webhook',
      notes: ['Totals use all recorded production payment events in this range. Test events and trial starts are excluded.',
        'Gross amounts and recorded refunds are before store fees and taxes. Net here means gross less recorded refunds, not a store payout.',
        'Missing USD prices or charge types leave the affected amount unknown. Known subtotals are shown separately; no catalog price is substituted.'],
      ...(receipts.docs.length ? {} : { status: 'no_data', hint: 'No payment events are recorded in this range yet.' }),
    });
  }));

  router.post('/payments/users/:uid/verify', requirePermission('payments.manage'), safe(async (req, res) => {
    const uid = req.params.uid;
    const user = await loadUser(uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    if (!process.env.REVENUECAT_SECRET_KEY) {
      return res.status(503).json({ error: 'RevenueCat is not connected', status: 'not_connected', hint: 'Set the REVENUECAT_SECRET_KEY secret' });
    }
    let subscriber;
    try {
      subscriber = await subscriptionService.fetchRevenueCatSubscriber(uid);
    } catch (error) {
      return res.status(502).json({ error: `RevenueCat could not be reached: ${error.message}` });
    }
    const revenuecat = rcSummary(subscriber);
    const app = appEntitlements(user);
    const differences = compare(revenuecat, app);
    await audit(req, 'payments.verify', { target: `user:${uid}`, meta: { consistent: differences.length === 0 } });
    return res.json({ revenuecat, app, consistent: differences.length === 0, differences });
  }));

  router.post('/payments/users/:uid/resync', requirePermission('payments.manage'), requireReason(), safe(async (req, res) => {
    const uid = req.params.uid;
    const user = await loadUser(uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    const before = appEntitlements(user);
    await auditOrFail(req, 'payments.resync', { target: `user:${uid}`, reason: req.reason, meta: { before } });
    try {
      await subscriptionService.reconcileRevenueCatUser(uid);
    } catch (error) {
      return res.status(502).json({ error: `Resync failed: ${error.message}`, before });
    }
    const after = appEntitlements(await loadUser(uid) || {});
    return res.json({ before, after });
  }));

  router.post('/payments/users/:uid/grant', requirePermission('payments.grant'), requireRecentLogin(15), requireReason(), safe(async (req, res) => {
    const uid = req.params.uid;
    const grant = req.body && req.body.grant;
    if (!manualGrantService.GRANTS.includes(grant)) {
      return res.status(400).json({ error: `grant must be one of ${manualGrantService.GRANTS.join(', ')}` });
    }
    let expiresAtMs = null;
    if (req.body.expiresAt != null && req.body.expiresAt !== '') {
      expiresAtMs = Date.parse(req.body.expiresAt);
      if (!Number.isFinite(expiresAtMs) || expiresAtMs <= Date.now()) {
        return res.status(400).json({ error: 'expiresAt must be a future ISO date' });
      }
      if (expiresAtMs > Date.now() + 366 * 24 * 3600 * 1000) {
        return res.status(400).json({ error: 'expiresAt can be at most one year ahead' });
      }
    }
    const user = await loadUser(uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    await auditOrFail(req, 'payments.grant', {
      target: `user:${uid}`, reason: req.reason, meta: { grant, expiresAt: expiresAtMs ? new Date(expiresAtMs).toISOString() : null },
    });
    const granted = await manualGrantService.grantEntitlement({ uid, grant, by: req.admin.email, reason: req.reason, expiresAtMs });
    return res.json({ granted });
  }));

  router.post('/payments/grants/:grantId/revoke', requirePermission('payments.grant'), requireReason(), safe(async (req, res) => {
    const grantId = String(req.params.grantId || '');
    if (!/^[0-9a-f-]{36}$/i.test(grantId)) return res.status(404).json({ error: 'Grant not found' });
    const snap = await getFirestore().collection('manual_grants').doc(grantId).get();
    if (!snap.exists) return res.status(404).json({ error: 'Grant not found' });
    if (snap.data().active !== true) return res.status(409).json({ error: 'This grant is already revoked' });
    await auditOrFail(req, 'payments.revoke_grant', {
      target: `user:${snap.data().uid}`, reason: req.reason, meta: { grantId, grant: snap.data().grant },
    });
    const result = await manualGrantService.revokeGrant(grantId, { by: req.admin.email, reason: req.reason });
    return res.json({ revoked: result.grant, reconciled: result.reconciled === true });
  }));

  router.get('/payments/revenuecat-link/:uid', read, safe(async (req, res) => {
    const project = process.env.REVENUECAT_PROJECT_ID;
    const uid = encodeURIComponent(String(req.params.uid || ''));
    if (!project) {
      return res.json({ url: null, status: 'not_connected', hint: 'Set REVENUECAT_PROJECT_ID to link to the RevenueCat customer page' });
    }
    return res.json({ url: `https://app.revenuecat.com/projects/${encodeURIComponent(project)}/customers/${uid}` });
  }));
}

module.exports = { register, listPayments, rcSummary, appEntitlements, compare };
