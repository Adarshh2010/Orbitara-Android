/**
 * Support (support.read): rule-based answers to the questions support actually gets,
 * computed from the users doc, the RevenueCat webhook record, subscriptions, report jobs
 * and notification deliveries. Each check says ok / problem / unknown, why, and the
 * evidence it used — so an agent can act on it or escalate with facts.
 */

const { getFirestore } = require('firebase-admin/firestore');
const { allDocuments, requiredRead } = require('../dataReads');
const { toIso, buildTimeline, loadUser } = require('../userData');
const { periodForProduct, productLabel } = require('../../services/paymentEventsService');

const DAY_MS = 24 * 3600 * 1000;

function fmt(ms) {
  return ms ? new Date(ms).toISOString().replace('.000Z', 'Z') : 'unknown time';
}

function checkPro(user, events, sub) {
  const question = "Why didn't Pro activate?";
  const subEvents = events.filter((e) => periodForProduct(e.productId)).sort((a, b) => b.atMs - a.atMs);
  const evidence = [`App account Pro: ${user.isPremium === true ? 'yes' : 'no'}`];
  if (user.manualPro === true) evidence.push('A manual Pro grant is active');
  if (sub) evidence.push(`Subscription record: ${sub.status} (${sub.productId}), expires ${fmt(sub.expiresAtMs)}`);
  subEvents.slice(0, 5).forEach((e) => evidence.push(`${fmt(e.atMs)} ${e.type} ${productLabel(e.productId)} (${e.environment || 'PRODUCTION'})`));

  if (user.isPremium === true) {
    return { question, verdict: 'ok', explanation: 'Pro is active on this account.', evidence };
  }
  if (!subEvents.length) {
    return {
      question,
      verdict: 'unknown',
      explanation: 'RevenueCat has not reported any subscription purchase for this account. The purchase may be under a '
        + 'different sign-in, still pending at the store, or the webhook is not configured. Run Verify to ask RevenueCat directly.',
      evidence,
    };
  }
  const production = subEvents.filter((e) => e.environment !== 'SANDBOX');
  const latest = production[0];
  if (!latest) {
    return { question, verdict: 'problem', explanation: 'Only sandbox (test) purchases were recorded; a sandbox purchase does not unlock Pro in production.', evidence };
  }
  if (latest.type === 'BILLING_ISSUE') {
    return { question, verdict: 'problem', explanation: 'The store reported a billing problem with the latest payment. The user must update their payment method in the Play Store.', evidence };
  }
  if (latest.type === 'EXPIRATION' || (sub && sub.status === 'expired')) {
    return { question, verdict: 'ok', explanation: 'The subscription expired, so Pro is correctly off.', evidence };
  }
  if (latest.status === 'refunded') {
    return { question, verdict: 'ok', explanation: 'The purchase was refunded, so Pro is correctly off.', evidence };
  }
  const stillValid = Number(latest.expirationAtMs || sub?.expiresAtMs) > Date.now();
  if (stillValid && ['INITIAL_PURCHASE', 'RENEWAL', 'UNCANCELLATION', 'PRODUCT_CHANGE', 'CANCELLATION'].includes(latest.type)) {
    return {
      question,
      verdict: 'problem',
      explanation: 'RevenueCat reported a valid subscription but the account is not Pro. The entitlement sync did not complete — '
        + 'use Resync (Payments) and ask the user to reopen the app.',
      evidence,
    };
  }
  return { question, verdict: 'unknown', explanation: 'The records do not explain it. Run Verify to compare with RevenueCat.', evidence };
}

function checkReportFailure(jobs) {
  const question = 'Why did my report fail?';
  const failed = jobs.filter((j) => j.status === 'failed').sort((a, b) => (b.updatedAtMs || 0) - (a.updatedAtMs || 0));
  const evidence = failed.slice(0, 5).map((j) => `${fmt(j.finishedAtMs || j.updatedAtMs)} ${j.type}: ${j.error || 'failed'} (attempt ${j.attempts || 1})`);
  if (!jobs.length) return { question, verdict: 'unknown', explanation: 'No report jobs are recorded for this account.', evidence };
  if (!failed.length) return { question, verdict: 'ok', explanation: 'No report has failed for this account.', evidence: [`${jobs.length} report job(s), none failed`] };
  const latest = failed[0];
  const recovered = jobs.some((j) => latest.reportId && j.reportId === latest.reportId && ['generated', 'delivered'].includes(j.status) && (j.updatedAtMs || 0) > (latest.updatedAtMs || 0));
  if (recovered) {
    return { question, verdict: 'ok', explanation: `An earlier ${latest.type} report failed, but a later attempt succeeded.`, evidence };
  }
  let why = `The latest ${latest.type} report failed: ${latest.error || 'unknown error'}.`;
  if (latest.stuck) why = `The ${latest.type} report got stuck while generating (over 10 minutes) and was stopped.`;
  else if (/timeout|abort/i.test(latest.error || '')) why += ' A timeout or abort was recorded; this alone does not identify its cause.';
  return { question, verdict: 'problem', explanation: `${why} Open the job in Reports to see whether original inputs are available for retry. A retry does not require another purchase.`, evidence };
}

function checkPaidReportMissing(user, events, jobs) {
  const question = 'Payment succeeded but report missing?';
  const evidence = [];
  const problems = [];
  const paidOk = (pid) => events.filter((e) => e.productId === pid && e.status === 'completed' && !e.isTrial && e.environment !== 'SANDBOX');
  const done = (types) => jobs.some((j) => types.includes(j.type) && ['generated', 'delivered'].includes(j.status)
    && (j.type !== 'compatibility' || j.paid === true || j.request?.mode === 'full' || j.request?.route === '/report-writing'));

  const checks = [
    { pid: 'orbitara_compatibility_report', flag: Number(user.compatibilityReportsRemaining || 0) > 0, flagName: 'compatibility allowance', types: ['compatibility'] },
    { pid: 'orbitara_natal_chart_lifetime', flag: user.natalChartUnlocked === true, flagName: 'natalChartUnlocked', types: ['natal'] },
    { pid: 'orbitara_forecast_2027', flag: user.forecast2027Unlocked === true, flagName: 'forecast2027Unlocked', types: ['forecast2027'] },
  ];
  let anyPurchase = false;
  for (const c of checks) {
    const bought = paidOk(c.pid);
    if (!bought.length) continue;
    anyPurchase = true;
    if (events.some((e) => e.productId === c.pid && e.status === 'refunded' && e.environment !== 'SANDBOX')) {
      evidence.push(`${productLabel(c.pid)} has both purchase and refund records. Verify current access against RevenueCat before diagnosing a missing entitlement.`);
      return { question, verdict: 'unknown', explanation: 'Purchase and refund records both exist. Their current entitlement cannot be inferred from purchases alone; run Verify.', evidence };
    }
    evidence.push(`${productLabel(c.pid)}: ${bought.length} purchase(s), entitlement ${c.flag ? 'present' : 'missing'}, report ${done(c.types) ? 'generated' : 'not generated'}`);
    if (!c.flag) problems.push(`${productLabel(c.pid)} was paid for but the ${c.flagName} entitlement is missing — use Resync.`);
    else if (!done(c.types)) {
      const failed = jobs.find((j) => c.types.includes(j.type) && j.status === 'failed');
      problems.push(failed
        ? `${productLabel(c.pid)} is unlocked but generation failed (${failed.error || 'error'}) — use Retry.`
        : `${productLabel(c.pid)} is unlocked but no report has been generated yet — the user may not have opened it.`);
    }
  }
  if (!anyPurchase) {
    return { question, verdict: 'unknown', explanation: 'No paid report purchase is recorded from RevenueCat for this account. Run Verify.', evidence };
  }
  if (!problems.length) return { question, verdict: 'ok', explanation: 'Every paid report is unlocked and generated.', evidence };
  return { question, verdict: 'problem', explanation: problems.join(' '), evidence };
}

function checkNotifications(user, deliveries) {
  const question = "Why didn't notification arrive?";
  const evidence = [];
  const tokenAt = user.lastTokenUpdate ? Date.parse(toIso(user.lastTokenUpdate) || '') : null;
  evidence.push(`Push token: ${user.fcmToken ? 'present' : 'missing'}${tokenAt ? `, updated ${fmt(tokenAt)}` : ''}`);
  if (user.notifStats) evidence.push(`Received ${Number(user.notifStats.received) || 0}, opened ${Number(user.notifStats.opened) || 0}`);
  const lastActive = Date.parse(toIso(user.lastActiveAt) || '') || null;
  if (lastActive) evidence.push(`Last active ${fmt(lastActive)}`);
  deliveries.slice(0, 5).forEach((d) => evidence.push(`${fmt(d.sentAtMs)} campaign ${d.campaignId}: ${d.delivered || d.opened ? 'device acknowledgement recorded' : d.status === 'sent' ? 'Firebase accepted; no device acknowledgement' : d.status === 'failed' ? `Firebase rejected (${d.error || 'no error code'})` : 'send outcome not confirmed'}${d.opened ? ', opened' : ''}`));

  if (!user.fcmToken) {
    return { question, verdict: 'problem', explanation: 'This account has no registered push token, so a new push cannot be sent to it. Open the app with this account, allow notifications, and check registration.', evidence };
  }
  if (tokenAt && Date.now() - tokenAt > 60 * DAY_MS) {
    evidence.push('Token registration is over 60 days old; its age alone does not prove it is invalid.');
  }
  const latest = deliveries[0];
  if (latest?.status === 'failed') {
    return { question, verdict: 'problem', explanation: `Firebase rejected the latest recorded send (${latest.error || 'no error code stored'}). This is a sending failure; review the token and recorded error.`, evidence };
  }
  if (latest?.delivered || latest?.opened) {
    return { question, verdict: 'ok', explanation: 'A device acknowledgement or open was recorded for the latest stored campaign delivery on this account.', evidence };
  }
  if (latest) {
    return { question, verdict: 'unknown', explanation: latest.status === 'sent'
      ? 'Firebase accepted the latest send, but no device acknowledgement is recorded. This does not prove either delivery or a device failure.'
      : 'The latest stored send has no confirmed outcome. Check its campaign details before sending another notification.', evidence };
  }
  return { question, verdict: 'unknown', explanation: 'A push token is registered, but no delivery records exist for this user. Check that the notification was sent to their audience.', evidence };
}

function register(router, kit) {
  const { requirePermission, safe } = kit;

  router.get('/support/diagnose/:uid', requirePermission('support.read'), safe(async (req, res) => {
    const uid = req.params.uid;
    const user = await loadUser(uid);
    if (!user) return res.status(404).json({ error: 'User not found' });
    const db = getFirestore();
    const [events, sub, jobs, deliveries] = await Promise.all([
      requiredRead('Payment evidence', () => allDocuments(db.collection('payment_events').where('uid', '==', uid))),
      requiredRead('Subscription evidence', () => db.collection('subscriptions').doc(uid).get()),
      requiredRead('Report evidence', () => allDocuments(db.collection('report_jobs').where('uid', '==', uid))),
      requiredRead('Notification evidence', () => allDocuments(db.collection('notification_deliveries').where('uid', '==', uid))),
    ]);
    const ev = events.docs.map((d) => d.data());
    const jb = jobs.docs.map((d) => ({ id: d.id, ...d.data() }));
    const dl = deliveries.docs.map((d) => d.data()).sort((a, b) => (b.sentAtMs || 0) - (a.sentAtMs || 0));
    const subscription = sub && sub.exists ? sub.data() : null;
    res.json({
      checks: [
        checkPro(user, ev, subscription),
        checkReportFailure(jb),
        checkPaidReportMissing(user, ev, jb),
        checkNotifications(user, dl),
      ],
      timeline: await buildTimeline(uid, user, { max: 100 }),
    });
  }));
}

module.exports = { register, checkPro, checkReportFailure, checkPaidReportMissing, checkNotifications };
