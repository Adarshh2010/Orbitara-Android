/**
 * Support (support.read): rule-based answers to the questions support actually gets,
 * computed from the users doc, the RevenueCat webhook record, subscriptions, report jobs
 * and notification deliveries. Each check says ok / problem / unknown, why, and the
 * evidence it used — so an agent can act on it or escalate with facts.
 */

const { getFirestore } = require('firebase-admin/firestore');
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
  const latest = subEvents[0];
  if (subEvents.every((e) => e.environment === 'SANDBOX')) {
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
  const stillValid = !latest.expirationAtMs || latest.expirationAtMs > Date.now();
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
  const recovered = jobs.some((j) => j.type === latest.type && ['generated', 'delivered'].includes(j.status) && (j.updatedAtMs || 0) > (latest.updatedAtMs || 0));
  if (recovered) {
    return { question, verdict: 'ok', explanation: `An earlier ${latest.type} report failed, but a later attempt succeeded.`, evidence };
  }
  let why = `The latest ${latest.type} report failed: ${latest.error || 'unknown error'}.`;
  if (latest.stuck) why = `The ${latest.type} report got stuck while generating (over 10 minutes) and was stopped.`;
  else if (/timeout|abort/i.test(latest.error || '')) why += ' The AI provider timed out.';
  else if (/parts failed|503|unavailable|OpenRouter|model/i.test(latest.error || '')) why += ' The AI provider returned an error.';
  return { question, verdict: 'problem', explanation: `${why} Use Retry on the report (Reports); the user is not charged again.`, evidence };
}

function checkPaidReportMissing(user, events, jobs) {
  const question = 'Payment succeeded but report missing?';
  const evidence = [];
  const problems = [];
  const paidOk = (pid) => events.filter((e) => e.productId === pid && ['completed'].includes(e.status) && e.environment !== 'SANDBOX');
  const done = (types) => jobs.some((j) => types.includes(j.type) && ['generated', 'delivered'].includes(j.status));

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
  deliveries.slice(0, 5).forEach((d) => evidence.push(`${fmt(d.sentAtMs)} campaign ${d.campaignId}: ${d.delivered ? 'delivered' : 'not delivered'}${d.opened ? ', opened' : ''}`));

  if (!user.fcmToken) {
    return { question, verdict: 'problem', explanation: 'This device has no push token registered. Notifications may be turned off for Orbitara, or the app has not been opened since install/update.', evidence };
  }
  if (tokenAt && Date.now() - tokenAt > 60 * DAY_MS) {
    return { question, verdict: 'problem', explanation: 'The push token is over 60 days old and may no longer be valid. Ask the user to open the app once.', evidence };
  }
  const undelivered = deliveries.filter((d) => d.delivered === false);
  if (deliveries.length && undelivered.length === deliveries.length) {
    return { question, verdict: 'problem', explanation: 'Recent notifications to this user were sent but none were delivered. Battery optimisation or disabled notifications on the phone are the usual cause.', evidence };
  }
  if (deliveries.length) {
    return { question, verdict: 'ok', explanation: 'Recent notifications were delivered to this device.', evidence };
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
    const safeGet = (p) => p.catch(() => ({ docs: [] }));
    const [events, sub, jobs, deliveries] = await Promise.all([
      safeGet(db.collection('payment_events').where('uid', '==', uid).limit(200).get()),
      db.collection('subscriptions').doc(uid).get().catch(() => null),
      safeGet(db.collection('report_jobs').where('uid', '==', uid).limit(200).get()),
      safeGet(db.collection('notification_deliveries').where('uid', '==', uid).limit(50).get()),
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
