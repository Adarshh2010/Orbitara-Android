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
  // 80 instances x 80 concurrent requests is far above what 10k daily users need, and caps
  // what a flood of requests can scale the bill to. Raise it with real traffic data.
  maxInstances: 80,
  concurrency: 80,
  secrets: SECRETS,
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

exports.warmDailyHoroscopes = onSchedule({
  schedule: '0 0,6,12,18 * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '512MiB',
  timeoutSeconds: 300,
  secrets: SECRETS,
}, async () => {
  await warmSharedHoroscopes(buildHoroscopeDeps());
});

exports.pruneOldHoroscopes = onSchedule({
  schedule: '0 3 * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
}, async () => {
  await pruneSharedHoroscopes(buildHoroscopeDeps());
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
  memory: '512MiB',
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
 * Control Center housekeeping every 10 minutes: report jobs stuck in "generating" for more
 * than 10 minutes are marked stuck, and manual entitlement grants past their expiry are
 * revoked. See src/admin/maintenance.js.
 */
exports.adminMaintenance = onSchedule({
  schedule: 'every 10 minutes',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
  timeoutSeconds: 300,
  secrets: SECRETS,
}, async () => {
  // eslint-disable-next-line global-require
  const { runAdminMaintenance } = require('./src/admin/maintenance');
  const result = await runAdminMaintenance();
  console.log(`adminMaintenance: stuckJobs=${result.stuckJobs}, expiredGrants=${result.expiredGrants}`
    + (result.errors.length ? `, errors=${result.errors.join('; ')}` : ''));
});

/**
 * Control Center scheduler every 5 minutes: publishes content whose scheduled time has come,
 * then plans and sends due push campaigns (one-off and daily). See src/admin/scheduler.js.
 */
exports.controlCenterScheduler = onSchedule({
  schedule: 'every 5 minutes',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '512MiB',
  timeoutSeconds: 300,
  secrets: SECRETS,
}, async () => {
  // eslint-disable-next-line global-require
  const { runControlCenterTick } = require('./src/admin/scheduler');
  const result = await runControlCenterTick();
  console.log(`controlCenterScheduler: published=${result.published}, campaignsPlanned=${result.planned}, `
    + `campaignsDrained=${result.drained}` + (result.errors.length ? `, errors=${result.errors.join('; ')}` : ''));
});
