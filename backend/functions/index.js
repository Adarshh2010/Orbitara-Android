const { onRequest } = require('firebase-functions/v2/https');
const { onSchedule } = require('firebase-functions/v2/scheduler');
const { onDocumentWritten } = require('firebase-functions/v2/firestore');
const { defineSecret } = require('firebase-functions/params');
const { getApps, initializeApp, cert } = require('firebase-admin/app');
const { getFirestore, FieldPath } = require('firebase-admin/firestore');

if (!getApps().length) {
  const serviceAccount = process.env.FIREBASE_SERVICE_ACCOUNT;
  initializeApp(serviceAccount ? {
    credential: cert(JSON.parse(serviceAccount)),
  } : undefined);
}

// Secret keys live in Secret Manager, not in .env: a .env file is deployed with the code,
// unencrypted. Each is exposed to the functions below as process.env.<NAME>, so the code that
// reads them is unchanged. A secret must not also appear in .env (the deploy refuses).
const SECRETS = [
  'OPENROUTER_API_KEY',
  'REVENUECAT_SECRET_KEY',
  'REVENUECAT_WEBHOOK_SECRET',
  'ASTROLOGY_CLIENT_SECRET',
  'BACKEND_API_KEY',
].map((name) => defineSecret(name));

// Only the functions that send email get the Resend key: the API (bought reports by email) and the
// email jobs.
const RESEND_API_KEY = defineSecret('RESEND_API_KEY');

// Routes live in src/app.js so they can be exercised end to end in tests.
const { createApp, buildHoroscopeDeps } = require('./src/app');
const subscriptionService = require('./src/services/subscriptionService');
const { warmSharedHoroscopes, pruneSharedHoroscopes } = require('./dailyHoroscope');

// Preserve entries arriving from older Android/iOS clients as individual versioned documents.
exports.preserveJournalBackup = onDocumentWritten({
  document: 'users/{uid}/backups/latest', region: 'us-central1', retry: true,
  memory: '256MiB', timeoutSeconds: 540, maxInstances: 10,
}, async (event) => {
  const after = event.data?.after;
  if (!after?.exists) return;
  const before = event.data.before.exists ? event.data.before.data().journal : null;
  try {
    await require('./src/services/journalService').ingestLegacy(event.params.uid, before, after.data().journal, {
      sourceAtMs: after.updateTime.toMillis(), eventId: event.id,
    });
  } catch (error) {
    // A malformed old snapshot cannot heal by retrying; leave it intact for recovery.
    if (!error.permanent) throw error;
    console.warn('Legacy journal migration rejected an invalid snapshot', { uid: event.params.uid });
  }
});

exports.api = onRequest({
  region: 'us-central1',
  // An Express proxy that awaits network calls needs far less than the previous 1 GiB;
  // palm photos (the largest payload, 4 MB) fit comfortably in 512 MiB. Memory is also
  // the CPU dial on Cloud Functions v2, so this halves per-instance cost.
  memory: '512MiB',
  // Paid report writing runs several model calls in one request; the app waits 150 s.
  timeoutSeconds: 180,
  minInstances: 0,
  // A ceiling, not a reservation: instances that are not running cost nothing. 200 x 80
  // concurrent requests covers a burst of about 500k readers opening the app within a
  // minute (docs/audit/backend-cost-and-scale-2026-11-13.md). Above 100, check the Cloud
  // Run "max instances" quota for us-central1 before relying on it.
  maxInstances: 200,
  concurrency: 80,
  secrets: [...SECRETS, RESEND_API_KEY],
}, createApp());

// The website's beta list (src/waitlist.js). Separate from `api` so only it accepts the
// site's origin, and small: it does one Firestore write per sign-up.
exports.waitlist = onRequest({
  region: 'us-central1',
  memory: '256MiB',
  timeoutSeconds: 15,
  minInstances: 0,
  maxInstances: 5,
  concurrency: 80,
}, require('./src/waitlist').createWaitlistApp());

// Cloud Scheduler bills every job past the first three per billing account, so the backend
// keeps exactly three: this one, dailyCreditRenewal and controlCenterScheduler.
exports.warmDailyHoroscopes = onSchedule({
  schedule: '0 0,6,12,18 * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
  timeoutSeconds: 300,
  secrets: SECRETS,
}, async () => {
  const deps = buildHoroscopeDeps();
  // Once a day, also delete readings past their retention (this was pruneOldHoroscopes).
  if (new Date().getUTCHours() === 0) {
    await pruneSharedHoroscopes(deps).catch((e) => console.error('pruneSharedHoroscopes failed:', e.message));
  }
  await warmSharedHoroscopes(deps);
});

/**
 * Daily entitlement reconciliation.
 *
 * Runs once a day and reconciles every active Pro user against RevenueCat.
 * This is the safety net that ensures entitlements and plan identifiers are
 * correct even when the user does not open the app (which triggers
 * /sync-purchases) and when RevenueCat's webhook is delayed or missed.
 *
 * Under the current monetization model Pro is unmetered — no credits are
 * granted per billing period. This cron persists the plan identifier that
 * budgetService uses to derive the monthly model-spend ceiling, and catches
 * expirations that neither the webhook nor the client reported.
 *
 * The export name is kept as `dailyCreditRenewal` for deployment stability;
 * renaming a Cloud Function export requires deleting and recreating it.
 */
exports.dailyCreditRenewal = onSchedule({
  schedule: '0 1 * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
  timeoutSeconds: 300,
  secrets: SECRETS,
}, async () => {
  const db = getFirestore();
  let reconciled = 0;
  let failed = 0;
  const startTime = Date.now();
  const maxExecutionTime = 270 * 1000; // 4.5 minutes

  // Resume where the last run stopped. Without this, a run that hits the time limit starts
  // from the first user again tomorrow, and the users at the end of the list are never
  // reconciled once there are more Pro users than one run can cover.
  const cursorRef = db.collection('system_state').doc('entitlement_reconcile');
  const cursorSnap = await cursorRef.get().catch(() => null);
  const resumeAfter = cursorSnap && cursorSnap.exists ? String(cursorSnap.data().lastUid || '') : '';
  const base = () => db.collection('users').where('isPremium', '==', true).orderBy(FieldPath.documentId());
  let query = resumeAfter ? base().startAfter(resumeAfter).limit(500) : base().limit(500);
  let lastUid = '';
  let finished = false;

  while (true) {
    const usersSnap = await query.get();
    if (usersSnap.empty) { finished = true; break; }

    const docs = usersSnap.docs;
    
    // Process in bounded chunks of 10 to avoid sequential blocking or memory exhaustion
    const chunks = [];
    for (let i = 0; i < docs.length; i += 10) {
      chunks.push(docs.slice(i, i + 10));
    }

    for (const chunk of chunks) {
      await Promise.allSettled(chunk.map(async (userDoc) => {
        try {
          await subscriptionService.reconcileRevenueCatUser(userDoc.id);
          reconciled++;
        } catch (error) {
          console.error(`Entitlement reconciliation failed for ${userDoc.id}:`, error.message);
          failed++;
        }
      }));
    }

    const lastVisible = docs[docs.length - 1];
    lastUid = lastVisible.id;
    if (docs.length < 500) { finished = true; break; }
    if (Date.now() - startTime > maxExecutionTime) {
      console.log('Time limit reached, stopping early to avoid Cloud Function timeout.');
      break;
    }
    query = base().startAfter(lastVisible).limit(500);
  }

  // Finished: the next run starts from the beginning. Stopped early: it resumes after lastUid.
  await cursorRef.set({ lastUid: finished ? '' : lastUid, updatedAt: Date.now() }, { merge: true })
    .catch((e) => console.error('Reconcile cursor save failed:', e.message));
  console.log(`dailyEntitlementReconciliation: reconciled=${reconciled}, failed=${failed}, finished=${finished}`);
});

/**
 * Control Center tick every 15 minutes, one job so it stays inside the free Scheduler tier:
 * 1. publishes content whose scheduled time has come, then plans and sends due push campaigns
 *    (one-off and daily). See src/admin/scheduler.js.
 * 2. housekeeping (was adminMaintenance): report jobs stuck in "generating" for more than
 *    10 minutes are marked stuck, and manual grants past their expiry are revoked.
 *    See src/admin/maintenance.js.
 */
exports.controlCenterScheduler = onSchedule({
  schedule: 'every 15 minutes',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
  // A large campaign keeps sending for up to 8 minutes per tick; an idle tick takes about a second.
  timeoutSeconds: 540,
  secrets: SECRETS,
}, async () => {
  // eslint-disable-next-line global-require
  const { runControlCenterTick } = require('./src/admin/scheduler');
  // eslint-disable-next-line global-require
  const { runAdminMaintenance } = require('./src/admin/maintenance');
  // Each half runs even if the other fails.
  const result = await runControlCenterTick({ budgetMs: 480 * 1000 })
    .catch((e) => ({ published: 0, planned: 0, drained: 0, errors: [e.message] }));
  console.log(`controlCenterScheduler: published=${result.published}, campaignsPlanned=${result.planned}, `
    + `campaignsDrained=${result.drained}` + (result.errors.length ? `, errors=${result.errors.join('; ')}` : ''));
  const upkeep = await runAdminMaintenance()
    .catch((e) => ({ stuckJobs: 0, expiredGrants: 0, errors: [e.message] }));
  console.log(`adminMaintenance: stuckJobs=${upkeep.stuckJobs}, expiredGrants=${upkeep.expiredGrants}`
    + (upkeep.errors.length ? `, errors=${upkeep.errors.join('; ')}` : ''));
});

/**
 * "Your week" by email, every Sunday (src/services/weeklyEmailService.js). Runs hourly from
 * 13:00 to 20:00 UTC on Sundays: the first run sends as many as fit, later runs pick up from
 * the saved cursor, and a run after the week is done returns at once. 13:00 UTC is morning in
 * the Americas and afternoon in Europe.
 */
exports.weeklyEmail = onSchedule({
  schedule: '0 13-20 * * 0',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
  timeoutSeconds: 300,
  secrets: [...SECRETS, RESEND_API_KEY],
}, async () => {
  // eslint-disable-next-line global-require
  const { runWeeklyEmail } = require('./src/services/weeklyEmailService');
  const result = await runWeeklyEmail({ budgetMs: 240 * 1000 })
    .catch((e) => ({ week: '', sent: 0, skipped: 0, done: false, error: e.message }));
  console.log(`weeklyEmail: week=${result.week}, sent=${result.sent}, skipped=${result.skipped}, done=${result.done}`
    + (result.error ? `, error=${result.error}` : ''));
});

/**
 * Welcome, birthday and come-back messages (src/services/lifecycleService.js). Hourly, because
 * each reader is written to in their own 9 am hour.
 */
exports.lifecycleMessages = onSchedule({
  schedule: '5 * * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
  timeoutSeconds: 300,
  secrets: [...SECRETS, RESEND_API_KEY],
}, async () => {
  // eslint-disable-next-line global-require
  const { runLifecycle } = require('./src/services/lifecycleService');
  const counts = await runLifecycle({ budgetMs: 240 * 1000 }).catch((e) => ({ error: e.message }));
  console.log('lifecycleMessages:', JSON.stringify(counts));
});

/** The thank-you email, the first time a new account's document has an email on it. */
exports.welcomeEmail = onDocumentWritten({
  document: 'users/{uid}',
  region: 'us-central1',
  memory: '256MiB',
  secrets: [...SECRETS, RESEND_API_KEY],
}, async (event) => {
  // eslint-disable-next-line global-require
  const { maybeWelcome } = require('./src/services/lifecycleService');
  const before = event.data.before.exists ? event.data.before.data() : null;
  const afterSnap = event.data.after;
  if (!afterSnap.exists) return;
  const after = { uid: event.params.uid, ...afterSnap.data() };
  const created = afterSnap.createTime ? afterSnap.createTime.toMillis() : null;
  try {
    if (await maybeWelcome(before, after, created)) {
      await afterSnap.ref.set({ lifecycle: { welcomeSentAt: Date.now() } }, { merge: true });
    }
  } catch (e) {
    console.error('welcomeEmail failed:', e.message);
  }
});
