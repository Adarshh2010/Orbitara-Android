/**
 * The Orbitara HTTP API as a plain Express app.
 *
 * `index.js` wraps this in a Cloud Function; tests mount it directly on an ephemeral port
 * with an in-memory Firestore (see src/app.test.js). Keeping the routes here — rather than
 * inline in index.js next to `onRequest` — is what makes every handler testable end to
 * end. Before the split, no test exercised a handler, which is how a scoping bug in
 * /palmistry shipped that failed every photo reading.
 */

const crypto = require('node:crypto');
const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const { rateLimit, ipKeyGenerator } = require('express-rate-limit');
const { getAuth } = require('firebase-admin/auth');
const { getAppCheck } = require('firebase-admin/app-check');
const burstGuard = require('./services/burstGuard');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');

const { QUESTION_COST } = require('./constants');
const pricing = require('./pricing');
const { utcDateId, normalizeTzOffset, dateIdAt } = require('./time');
const questionService = require('./services/questionService');
const subscriptionService = require('./services/subscriptionService');
const purchaseService = require('./services/purchaseService');
const aiService = require('./services/aiService');
const askLogService = require('./services/askLogService');
const { normalizePalmReading } = require('./services/palmReading');
const astrologyService = require('./services/astrologyService');
const budgetService = require('./services/budgetService');
const compatibilityReportService = require('./services/compatibilityReportService');
const reportWritingService = require('./services/reportWritingService');
const partnerService = require('./services/partnerService');
const streakService = require('./services/streakService');
const { getStreakMilestoneReward } = require('./streakMilestones');
const { registerDailyHoroscopeRoutes } = require('../dailyHoroscope');
const { createAdminRouter } = require('./admin');
const { registerPublicControlRoutes } = require('./admin/public');
const telemetry = require('./telemetry');
const accountService = require('./services/accountService');
const paymentEventsService = require('./services/paymentEventsService');
const reportJobService = require('./services/reportJobService');
const notificationCopyService = require('./services/notificationCopyService');
const weeklyEmailService = require('./services/weeklyEmailService');
const lifecycleService = require('./services/lifecycleService');

const REQUEST_ID_RE = /^[0-9a-f-]{36}$/i;

/** Free compatibility previews generated per user per UTC day (cached re-opens are free). */
const REPORT_PREVIEWS_PER_DAY = 10;
/**
 * App-initiated readings a free account may request without spending a question (the
 * one-line compatibility insight, a transit notification's wording, the day-30 streak
 * reveal). Small and capped per UTC day, so they can never become a free chat.
 */
const FREE_SYSTEM_CATEGORIES = new Set(['compat_insight', 'transit_notification', 'streak_reveal']);
const FREE_SYSTEM_DAILY_CAP = 8;
// "Invite a friend, you both get 5 questions." Matches ReferralManager.REWARD_QUESTIONS on the client.
const REFERRAL_REWARD_QUESTIONS = 5;
const MAX_REFERRER_PAYOUTS = 25;
// Invites are for new readers: an account older than this cannot claim one (two existing
// readers reinstalling through each other's links would otherwise pay both sides).
const REFERRAL_NEW_ACCOUNT_DAYS = 30;
const STREAK_RESTORE_COST = 4; // Matches StreakManager.RESTORE_COST on the client.

/** Constant-time string comparison for shared secrets. */
function safeEqual(a, b) {
  if (typeof a !== 'string' || typeof b !== 'string') return false;
  const left = Buffer.from(a);
  const right = Buffer.from(b);
  if (left.length !== right.length) return false;
  return crypto.timingSafeEqual(left, right);
}

/** True when the request carries the internal service key (cron, ops tooling). */
function hasServiceKey(req) {
  const expected = require('./envSecret').envSecret('BACKEND_API_KEY');
  if (typeof expected !== 'string' || expected.length < 24) return false;
  return safeEqual(req.headers['x-backend-api-key'], expected);
}

/** Trims to `max` characters and drops control characters and prompt delimiters. */
function cleanText(value, max) {
  return String(value == null ? '' : value)
    .replace(/[\u0000-\u001f\u007f<>{}`]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, max);
}

/**
 * Per-user, per-UTC-day counters (`users/{uid}/daily_limits/{YYYY-MM-DD}`).
 *
 * Keyed on the UTC date on purpose: a local-date key lets the client choose its bucket
 * through the timezone header. Fails closed — a counter that cannot be read is treated
 * as exhausted, because the failure mode of failing open is unmetered model spend.
 *
 * @returns {Promise<{allowed: boolean, count: number, max: number, unavailable?: boolean}>}
 */
async function consumeDailyQuota(uid, field, max, requestId = null, dayId = utcDateId(), tracksAsk = false) {
  const db = getFirestore();
  const ref = db.collection('users').doc(uid).collection('daily_limits').doc(dayId);
  try {
    return await db.runTransaction(async (t) => {
      const doc = await t.get(ref);
      const count = doc.exists ? (Number(doc.data()[field]) || 0) : 0;
      const requestRef = requestId ? db.collection('users').doc(uid).collection('ledger').doc(requestId) : null;
      if (requestRef && (await t.get(requestRef)).exists) return { allowed: true, count, max, replay: true };
      if (count >= max) return { allowed: false, count, max };
      if (requestRef) t.set(requestRef, {
        claimed: true, reason: 'PRO_REQUEST', createdAt: FieldValue.serverTimestamp(),
        ...(tracksAsk ? { askQuotaDay: dayId } : {}),
      });
      t.set(ref, { [field]: count + 1, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
      return { allowed: true, count: count + 1, max };
    });
  } catch (error) {
    console.error(`Daily quota check failed (${field}):`, error.message);
    return { allowed: false, count: 0, max, unavailable: true };
  }
}

/** Gives back one unit of a daily quota after a failed generation. */
async function releaseDailyQuota(uid, field, dayId = utcDateId(), askRequestId = null) {
  const db = getFirestore();
  const ref = db.collection('users').doc(uid).collection('daily_limits').doc(dayId);
  const askRequest = askRequestId ? db.collection('users').doc(uid).collection('ledger').doc(askRequestId) : null;
  return db.runTransaction(async (t) => {
    if (askRequest) {
      const entry = (await t.get(askRequest)).data();
      if (!entry || entry.reason !== 'PRO_REQUEST' || entry.askQuotaDay !== dayId || entry.response) return false;
      if (entry.askState === 'released') return true;
    }
    const doc = await t.get(ref);
    if (!doc.exists) return false;
    const count = Number(doc.data()[field]) || 0;
    if (count <= 0) return false;
    t.update(ref, { [field]: count - 1 });
    if (askRequest) t.update(askRequest, { askState: 'released' });
    return true;
  }).catch(() => false);
}

/**
 * The day a Pro reader's questions are counted against: their own date, so the 15 come back at
 * their midnight rather than at midnight UTC.
 *
 * Never earlier than a day already used, so moving the phone's time zone backwards cannot reopen
 * a spent day. A new day opens at the midnight that ended the previous one, in the offset that
 * day was opened with, so moving the zone forwards cannot open tomorrow early either (at most
 * one day per 24 hours, whatever offsets are sent). Older records without that midnight fall
 * back to 20 hours after the day opened. Read and written in one transaction, so two
 * simultaneous requests cannot both open a day.
 */
async function proQuestionDay(uid, tzOffset) {
  const offset = normalizeTzOffset(tzOffset) ?? 0;
  const now = Date.now();
  const local = dateIdAt(new Date(now), offset);
  const db = getFirestore();
  const ref = db.collection('users').doc(uid).collection('daily_limits').doc('_pro_day');
  try {
    return await db.runTransaction(async (t) => {
      const snap = await t.get(ref);
      const data = snap.exists ? snap.data() : {};
      const latest = String(data.latest || '');
      if (latest && local <= latest) return latest;
      if (latest) {
        const opensAt = Number(data.nextOpensAt) || ((Number(data.startedAt) || 0) + 20 * 3600 * 1000);
        if (now < opensAt) return latest;
      }
      const nextOpensAt = Date.parse(`${local}T00:00:00Z`) + 24 * 3600 * 1000 - offset * 60 * 1000;
      t.set(ref, { latest: local, startedAt: now, nextOpensAt, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
      return local;
    });
  } catch (error) {
    console.error('Pro day lookup failed:', error.message);
    return utcDateId();
  }
}

/**
 * The Pro day /ask would spend from right now, without writing anything: the open day, or null
 * when the next ask would open a fresh one (so the full allowance is waiting). Same rules as
 * proQuestionDay.
 */
async function peekProQuestionDay(uid, tzOffset) {
  const offset = normalizeTzOffset(tzOffset) ?? 0;
  const now = Date.now();
  const local = dateIdAt(new Date(now), offset);
  const snap = await getFirestore().collection('users').doc(uid).collection('daily_limits').doc('_pro_day').get();
  const data = snap.exists ? snap.data() : {};
  const latest = String(data.latest || '');
  if (!latest) return null;
  if (local <= latest) return latest;
  const opensAt = Number(data.nextOpensAt) || ((Number(data.startedAt) || 0) + 20 * 3600 * 1000);
  return now < opensAt ? latest : null;
}

/**
 * The account as the app shows it: one number of questions.
 *
 * Pro gets PRO_DAILY_QUESTION_CAP questions each local day, counted on the same counter /ask
 * spends (daily_limits/{proDay}.aiCount). Bought packs, welcome and reward questions live in one
 * wallet (`questions`) that never expires; Pro spends today's first, then the wallet. So:
 *   questionsAvailable = today's remaining (Pro only) + wallet.
 * A day's allowance never accumulates: tomorrow starts again at the cap.
 */
async function accountState(uid, tzOffset) {
  const state = await questionService.getAccountState(uid, tzOffset);
  const wallet = Math.max(0, Number(state.questions) || 0);
  const cap = pricing.PRO_DAILY_QUESTION_CAP;
  if (state.isPremium === true) {
    let remaining = null;
    try {
      // Read-only: showing the account must never open or move the Pro day; only spending does.
      const dayId = await peekProQuestionDay(uid, tzOffset);
      let used = 0;
      if (dayId) {
        const snap = await getFirestore().collection('users').doc(uid).collection('daily_limits').doc(dayId).get();
        used = snap.exists ? Math.max(0, Number(snap.data().aiCount) || 0) : 0;
      }
      remaining = Math.max(0, cap - used);
    } catch (error) {
      console.error('Pro allowance lookup failed:', error.message);
    }
    return {
      ...state,
      dailyQuestionsCap: cap,
      dailyQuestionsRemaining: remaining,
      questionsAvailable: (remaining ?? 0) + wallet,
    };
  }
  return { ...state, dailyQuestionsCap: 0, dailyQuestionsRemaining: 0, questionsAvailable: wallet };
}

/** Pro after today's 15: purchased questions carry on; with none, a clear refusal. */
const PRO_CAP_MESSAGE = `You've used today's ${pricing.PRO_DAILY_QUESTION_CAP} Pro questions. They come back at midnight, or you can keep going with a question pack.`;

function quotaRefusal(res, quota, what, account) {
  if (quota.unavailable) {
    return res.status(503).json({ error: 'Usage limits are temporarily unavailable. Please try again shortly.' });
  }
  return res.status(429).json({
    error: `Daily limit of ${quota.max} ${what} reached. It resets at midnight UTC.`,
    account,
  });
}

/** Records model spend, preferring provider-reported token counts over the estimate. */
async function recordModelSpend({ uid, modelId, usage, estimatedInput, estimatedOutput }) {
  if (usage && usage.measured && Array.isArray(usage.calls) && usage.calls.length) {
    // Each provider call is priced at its own model's rate (a reading can involve the main
    // model plus a small follow-up model).
    for (const call of usage.calls) {
      await budgetService.recordSpend({
        uid,
        modelId: call.modelId || modelId,
        inputTokens: call.inputTokens,
        outputTokens: call.outputTokens,
      });
    }
    return;
  }
  await budgetService.recordSpend({ uid, modelId, inputTokens: estimatedInput, outputTokens: estimatedOutput });
}

/**
 * Pays a referrer once their referee has used the product.
 *
 * The referrer used to be paid the moment a new account entered their code, so every
 * throwaway Google account was 3 free questions for the referrer. Paying on the
 * referee's first answered question means a farmed account has to be used, not just
 * created. Idempotent on the referee's uid.
 */
async function settleReferrerPayout(refereeUid, account) {
  const referrerUid = account && account.referralPayoutPending;
  if (typeof referrerUid !== 'string' || !referrerUid) return;
  const db = getFirestore();
  const refereeRef = db.collection('users').doc(refereeUid);
  const referralRef = db.collection('referrals').doc(refereeUid);
  const ready = await db.runTransaction(async (t) => {
    const doc = await t.get(refereeRef);
    const referral = await t.get(referralRef);
    return doc.exists && doc.data().referralPayoutPending === referrerUid && referral.exists
      && referral.data().referrerUid === referrerUid && referral.data().referrerPaid !== true;
  });
  if (!ready) return;
  await questionService.grantQuestions(
    referrerUid,
    REFERRAL_REWARD_QUESTIONS,
    'REFERRAL_REFERRER_BONUS',
    `referral_referrer_${refereeUid}`,
  );
  // Clear only after the idempotent grant succeeds. A crash/retry cannot lose the payout
  // or count the same friend twice; the ledger and this marker each commit atomically.
  const finalized = await db.runTransaction(async (t) => {
    const doc = await t.get(refereeRef);
    const referral = await t.get(referralRef);
    if (!referral.exists || referral.data().referrerUid !== referrerUid || referral.data().referrerPaid === true) return false;
    if (doc.exists && doc.data().referralPayoutPending === referrerUid) {
      t.update(refereeRef, { referralPayoutPending: null, updatedAt: FieldValue.serverTimestamp() });
    }
    t.set(referralRef, { referrerPaid: true }, { merge: true });
    t.set(db.collection('users').doc(referrerUid), { referralBonusesPaid: FieldValue.increment(1) }, { merge: true });
    return true;
  });
  if (!finalized) return;
  await notifyReferrer(db, referrerUid).catch((e) => console.warn('Referral push failed:', e.message));
}

/** A completed replay may finish a pending referral payout without another paid reading. */
async function replayReading(res, uid, account, stored) {
  if ((typeof stored.responseText === 'string' && stored.responseText.trim()) || stored.isValidPalm === true) {
    await settleReferrerPayout(uid, account).catch((e) => console.error('Referral replay payout failed:', e.message));
  }
  return res.json({ ...stored, replayed: true, account });
}

async function replayAsk(res, uid, account, requestId) {
  const stored = await questionService.readLedgerResponse(uid, requestId);
  if (stored) return replayReading(res, uid, account, stored);
  if (await questionService.askWasReleased(uid, requestId, QUESTION_COST)) {
    return res.status(409).json({ error: 'The question was returned', code: 'ask_released', requestId, account });
  }
  return res.status(409).json({ error: 'The reply is not available yet', code: 'request_replayed', account });
}

/**
 * Tells the inviter their friend joined. Android uses its data-message pipeline; Apple uses
 * an APNs alert with the same words. Apple's notification permission/Focus settings apply.
 */
async function notifyReferrer(db, referrerUid) {
  const snap = await db.collection('users').doc(referrerUid).get();
  const token = snap.exists ? snap.data().fcmToken : null;
  if (typeof token !== 'string' || !token) return;
  // eslint-disable-next-line global-require
  await require('firebase-admin/messaging').getMessaging().send({
    token,
    data: {
      title: 'A friend joined with your invite',
      body: `${REFERRAL_REWARD_QUESTIONS} free questions are in your account. Ask the one you have been saving.`,
      category: 'ASK',
      deep_link: 'orbitara://ask',
    },
    android: { priority: 'high', ttl: 24 * 3600 * 1000, collapseKey: 'referral_joined' },
    apns: {
      headers: { 'apns-push-type': 'alert', 'apns-priority': '10', 'apns-expiration': String(Math.floor(Date.now() / 1000) + 24 * 3600) },
      payload: {
        aps: {
          alert: {
            title: 'A friend joined with your invite',
            body: `${REFERRAL_REWARD_QUESTIONS} free questions are in your account. Ask the one you have been saving.`,
          },
          sound: 'default',
        },
      },
    },
  });
}

/** report_jobs entry for a compatibility report (names and signs only, no birth data). */
function compatibilityJob(uid, reportId, mode, subject) {
  return {
    type: 'compatibility',
    uid,
    reportId: `${mode}:${reportId}`,
    paid: mode === 'full',
    model: pricing.REPORT_MODEL,
    promptFeature: 'compatibility',
    request: { route: '/compatibility-report', mode, reportId, subject },
  };
}

const REPORT_WRITING_TYPES = { year2027: 'forecast2027', compatibility: 'compatibility', natal: 'natal' };

/**
 * Starts a report job for a /report-writing write that will generate, or returns null.
 * The job summary contains no facts. Validated inputs are retained separately, with a
 * short expiry, only after the service verifies ownership of the report.
 */
async function startReportWritingJob(uid, body) {
  try {
    const kind = body.kind;
    const mode = body.mode === undefined ? 'write' : body.mode;
    if (mode !== 'write' || !REPORT_WRITING_TYPES[kind]) return null;
    const version = body.version === undefined ? 1 : Number(body.version);
    if (!Number.isInteger(version) || version < 1 || version > 1000) return null;
    const facts = reportWritingService.validateFacts(kind, body.facts);
    const id = reportWritingService.reportIdFor(kind, version, facts);
    const stored = await reportWritingService.loadStored(uid, id);
    if (stored.prose) return null;
    return await reportJobService.startJob({
      type: REPORT_WRITING_TYPES[kind],
      uid,
      reportId: `writing:${id}`,
      paid: true,
      model: pricing.STRUCTURED_MODEL,
      promptFeature: 'report-writing',
      request: {
        route: '/report-writing',
        kind,
        version,
        reportWritingId: id,
        locale: typeof facts.locale === 'string' ? facts.locale : null,
        factsDigest: crypto.createHash('sha256').update(reportWritingService.canonicalJson(facts)).digest('hex').slice(0, 16),
        resumesSavedParts: Boolean(stored.parts),
        serverRetry: false,
      },
    });
  } catch (_) {
    if (_?.code === 'report_generating') throw _;
    return null; // invalid facts: the handler answers 400 and nothing is recorded
  }
}

function createApp() {
  const app = express();

  // First: request metrics (latency, status, route template) for the Control Center.
  // Counted in memory and flushed at most every 20 s; see src/telemetry/requestMetrics.js.
  app.use(telemetry.requestMetrics);
  app.disable('x-powered-by');
  app.set('trust proxy', 1);
  app.use(helmet());
  // No browser client calls this API; the Android app is not subject to CORS. Reflecting
  // any origin with credentials, as before, only served a hostile page.
  app.use(cors({ origin: false }));

  // Palm photos are the only large payload. Everything else is small JSON, so a 10 MB
  // limit on every route was an easy way to make each instance parse garbage.
  // 256 KB covers the largest legitimate body: /ask's chart context (24,000 characters,
  // up to ~72 KB in non-Latin scripts) plus the question and history.
  const smallJson = express.json({ limit: '256kb' });
  const photoJson = express.json({ limit: '4mb' });
  // A report PDF, base64, for /report-email.
  const reportJson = express.json({ limit: '15mb' });
  app.use((req, res, next) => (req.path === '/palmistry' ? photoJson : req.path === '/report-email' ? reportJson : smallJson)(req, res, next));
  // After body parsing, so the context survives into handlers: model calls made while
  // serving a request are attributed to its route (src/telemetry/aiRecorder.js).
  app.use(telemetry.aiContextMiddleware);

  const apiLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 100,
    message: { error: 'Too many requests, please try again later.' },
    standardHeaders: true,
    legacyHeaders: false,
    // Burst protection per instance only. Spend limits that must hold across instances
    // are enforced in Firestore (consumeDailyQuota, the question ledger, model budgets).
    keyGenerator: (req) => {
      if (req.user?.uid && !req.user?.isService && !req.user?.isGuest) return `uid:${req.user.uid}`;
      return ipKeyGenerator(req.ip);
    },
  });

  // Separate buckets so unauthenticated, cacheable reads (/app-config, /content/published)
  // and analytics batches (/events) can neither be used to flood Firestore nor starve the
  // per-user budget of the routes that spend money.
  const publicLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 120,
    message: { error: 'Too many requests, please try again later.' },
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: (req) => ipKeyGenerator(req.ip),
  });
  const eventsLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 150,
    message: { error: 'Too many requests, please try again later.' },
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: (req) => (req.user?.uid ? `uid:${req.user.uid}` : ipKeyGenerator(req.ip)),
  });

  // App Check is staged. APPCHECK_REQUIRED !== 'true': tokens are verified and failures
  // logged, but requests go through (the app works before the Play Integrity provider is
  // registered). APPCHECK_REQUIRED === 'true': a missing or invalid token is a 401.
  async function verifyAppCheck(req, res, next) {
    if (process.env.FUNCTIONS_EMULATOR === 'true') return next();
    const enforce = process.env.APPCHECK_REQUIRED === 'true';
    const appCheckToken = req.header('X-Firebase-AppCheck');
    if (!appCheckToken) {
      if (!enforce) return next();
      return res.status(401).json({ error: 'App Check token missing' });
    }
    try {
      await getAppCheck().verifyToken(appCheckToken);
      return next();
    } catch (err) {
      console.error(`App Check verification failed (${enforce ? 'enforced' : 'monitor'}):`, err.message);
      if (!enforce) return next();
      return res.status(401).json({ error: 'Invalid App Check token' });
    }
  }

  // Replay protection for the routes that spend money, staged like App Check above.
  // The app sends a single-use token in X-Firebase-AppCheck-Limited on those calls; it is
  // verified with consume: true, so a captured request cannot be sent again. Monitor first
  // (APPCHECK_REPLAY_REQUIRED unset): reused or missing tokens are logged and let through.
  // With APPCHECK_REPLAY_REQUIRED === 'true' they are refused. Each check is one extra
  // round trip to App Check, which is why only these routes pay it.
  async function verifyReplayProtected(req, res, next) {
    if (process.env.FUNCTIONS_EMULATOR === 'true') return next();
    if (req.user?.isService) return next();
    const enforce = process.env.APPCHECK_REPLAY_REQUIRED === 'true';
    const token = req.header('X-Firebase-AppCheck-Limited');
    if (!token) {
      if (!enforce) return next();
      return res.status(401).json({ error: 'App Check token missing' });
    }
    try {
      const verdict = await getAppCheck().verifyToken(token, { consume: true });
      if (verdict.alreadyConsumed) {
        console.warn(`App Check token reused on ${req.path} (${enforce ? 'enforced' : 'monitor'})`);
        if (enforce) return res.status(401).json({ error: 'App Check token already used' });
      }
      return next();
    } catch (err) {
      console.error(`App Check replay check failed on ${req.path} (${enforce ? 'enforced' : 'monitor'}):`, err.message);
      if (!enforce) return next();
      return res.status(401).json({ error: 'Invalid App Check token' });
    }
  }

  // Mirrors email and name onto users/{uid} for the console. Once per user per instance:
  // doing it on every request doubled the Firestore writes of every API call.
  const identitySynced = new Set();
  function syncIdentity(decoded) {
    if (!decoded?.uid || !decoded.email) return;
    const key = `${decoded.uid}|${decoded.email}|${decoded.name || ''}`;
    if (identitySynced.has(key)) return;
    if (identitySynced.size > 50_000) identitySynced.clear();
    identitySynced.add(key);
    const patch = {
      uid: decoded.uid,
      userId: decoded.uid,
      email: decoded.email,
      updatedAt: FieldValue.serverTimestamp(),
    };
    if (decoded.name) patch.name = decoded.name;
    getFirestore().collection('users').doc(decoded.uid)
      .set(patch, { merge: true })
      .catch(() => identitySynced.delete(key));
  }

  /** Firebase ID token, or the internal service key. Never permits UID impersonation. */
  async function verifyAuthenticatedRequest(req, res, next) {
    const authHeader = req.headers.authorization;
    if (!authHeader?.startsWith('Bearer ')) {
      if (hasServiceKey(req)) {
        req.user = { uid: 'service_system', isService: true };
        return next();
      }
      return res.status(401).json({ error: 'Missing or malformed Authorization header' });
    }
    const token = authHeader.slice('Bearer '.length);
    try {
      req.user = await getAuth().verifyIdToken(token);
      syncIdentity(req.user);
      return next();
    } catch (error) {
      return res.status(401).json({ error: 'Invalid or expired token' });
    }
  }

  // A blocked or soft-deleted account (users/{uid}.status, set from the Control Center) is
  // refused on every user route. Erasing one's own account stays possible.
  function requireUser(req, res, next) {
    if (req.user?.isService) return res.status(403).json({ error: 'User token required' });
    if (req.method === 'DELETE' && req.path === '/account-data') return next();
    return accountService.enforceAccountStatus(req, res, next);
  }

  function requireService(req, res, next) {
    if (!req.user?.isService) return res.status(403).json({ error: 'Service credentials required' });
    return next();
  }

  const userRoute = [verifyAuthenticatedRequest, requireUser, verifyAppCheck, apiLimiter];

  // Product analytics from the app (src/telemetry/events.js).
  telemetry.registerEventRoutes(app, [verifyAuthenticatedRequest, requireUser, verifyAppCheck, eventsLimiter]);

  app.get('/health', apiLimiter, (req, res) => res.status(200).json({ status: 'ok' }));

  /**
   * Storefront for the non-subscriber path. Public by design — it is a price list, and the
   * paywall needs it before a user has an account.
   */
  app.get('/question-packs', apiLimiter, (req, res) => {
    res.set('Cache-Control', 'public, max-age=3600');
    res.json({
      questionCostCredits: pricing.QUESTION_COST,
      packs: pricing.questionPackCatalog(),
      plans: Object.entries(pricing.PLANS).map(([key, plan]) => ({
        key,
        productId: plan.productId,
        label: plan.label,
        priceUsd: plan.priceUsd,
        dailyQuestionCap: pricing.PRO_DAILY_QUESTION_CAP,
        premiumCallsFunded: pricing.premiumCallsFundedByPlan(key),
      })),
    });
  });

  app.get('/account-state', verifyAuthenticatedRequest, requireUser, apiLimiter, async (req, res) => {
    try {
      const tzOffset = req.headers['x-timezone-offset'];
      const state = await accountState(req.user.uid, tzOffset);
      if (state.isPremium) {
        const budgetInfo = await budgetService.resolveModelForUser({
          uid: req.user.uid,
          isPremium: true,
          plan: state.premiumPlan || 'monthly',
        });
        state.modelTier = budgetInfo.tier;
        state.budgetRemainingUsd = budgetInfo.budgetRemainingUsd;
      }
      res.json(state);
    } catch (error) {
      res.status(503).json({ error: 'Account state unavailable' });
    }
  });

  app.post('/sync-purchases', verifyAuthenticatedRequest, requireUser, apiLimiter, async (req, res) => {
    const probe = req.body?.questionPurchase;
    const questionPurchase = probe === undefined ? null : subscriptionService.parseQuestionPurchase(probe);
    if (probe !== undefined && !questionPurchase) {
      return res.status(400).json({ error: 'Invalid question purchase' });
    }
    try {
      const delivery = await subscriptionService.reconcileRevenueCatUser(req.user.uid, questionPurchase);
      const tzOffset = req.headers['x-timezone-offset'];
      const state = await accountState(req.user.uid, tzOffset);
      res.json(questionPurchase ? { ...state, questionPurchaseConfirmed: delivery.questionPurchaseConfirmed } : state);
    } catch (error) {
      console.error('Purchase reconciliation failed:', error.message);
      res.status(503).json({ error: 'Purchase verification unavailable' });
    }
  });

  // No App Check here, as before: this route only spends an allowance the user already
  // holds, so there is nothing for a scripted caller to gain.
  app.post('/consume-compatibility-report', verifyAuthenticatedRequest, requireUser, apiLimiter, async (req, res) => {
    try {
      const result = await purchaseService.consumeCompatibilityReport(req.user.uid);
      if (!result.consumed) {
        return res.status(402).json({ error: 'No compatibility reports remaining', ...result });
      }
      res.json(result);
    } catch (error) {
      res.status(503).json({ error: 'Compatibility report unavailable' });
    }
  });

  /**
   * Generate (or re-open) a compatibility report.
   *
   * `mode: 'preview'` is free — a pricing decision (one $9.99 sale funds hundreds of
   * previews). It is bounded per day, because "free" with no bound let one account turn
   * the report model into an unmetered text generator by varying the partner's name.
   * `mode: 'full'` spends one report entitlement, checked before generating and consumed
   * after, so a model failure can never swallow a paid report.
   */
  app.post('/compatibility-report', ...userRoute, verifyReplayProtected, burstGuard.middleware('compatibilityReport'), async (req, res) => {
    const uid = req.user.uid;
    const body = req.body || {};
    const mode = body.mode === 'full' ? 'full' : 'preview';

    const subject = {
      userName: cleanText(body.userName, 60) || 'You',
      partnerName: cleanText(body.partnerName, 60) || 'Them',
      userSign: cleanText(body.userSign, 20),
      partnerSign: cleanText(body.partnerSign, 20),
      userElement: cleanText(body.userElement, 20) || 'Fire',
      partnerElement: cleanText(body.partnerElement, 20) || 'Fire',
      aspect: cleanText(body.aspect, 40),
      verdict: cleanText(body.verdict, 60),
      houseOverlay: cleanText(body.houseOverlay, 80),
      overall: Math.max(0, Math.min(100, Number(body.overall) || 0)),
      facets: Array.isArray(body.facets)
        ? body.facets.slice(0, 6).map((f) => ({
            label: cleanText(f?.label, 30),
            score: Math.max(0, Math.min(100, Number(f?.score) || 0)),
            note: cleanText(f?.note, 200),
          }))
        : [],
    };

    if (!subject.userSign || !subject.partnerSign) {
      return res.status(400).json({ error: 'Both signs are required' });
    }

    // Derived here, never taken from the request.
    const reportId = compatibilityReportService.reportIdFor(
      subject.partnerName,
      cleanText(body.partnerBirthDate, 40),
    );

    try {
      const stored = await compatibilityReportService.loadReport(uid, reportId);

      if (mode === 'full') {
        const alreadyPaid = stored?.paid === true && typeof stored?.bodyText === 'string' && stored.bodyText.trim();
        if (!alreadyPaid) {
          const account = await accountState(uid);
          const remaining = Math.max(0, Number(account.compatibilityReportsRemaining || 0))
            - Math.max(0, Number(account.compatibilityUsed || 0));
          if (remaining <= 0) {
            return res.status(402).json({ error: 'No compatibility reports remaining', account });
          }
        }

        const fullCached = typeof stored?.bodyText === 'string' && stored.bodyText.trim();
        const generateFull = () => compatibilityReportService.generateReportText({ uid, reportId, mode: 'full', subject });
        let result;
        if (fullCached) {
          result = await generateFull();
        } else {
          // Recorded as a report job for the Control Center; never changes the response.
          const tracked = await reportJobService.runTracked(compatibilityJob(uid, reportId, 'full', subject), generateFull);
          result = tracked.result;
          reportJobService.trackDelivery(res, tracked.jobId, tracked.attemptId);
        }

        if (!alreadyPaid) {
          const spend = await purchaseService.consumeCompatibilityReport(uid);
          if (!spend.consumed) {
            return res.status(402).json({ error: 'No compatibility reports remaining', account: spend.account });
          }
          await compatibilityReportService.markPaid(uid, reportId);
        }

        const account = await accountState(uid);
        return res.json({ reportId, mode: 'full', text: result.text, cached: result.cached, account });
      }

      const previewCached = typeof stored?.previewText === 'string' && stored.previewText.trim();
      let quotaTaken = false;
      if (!previewCached) {
        const quota = await consumeDailyQuota(uid, 'reportPreviews', REPORT_PREVIEWS_PER_DAY);
        if (!quota.allowed) return quotaRefusal(res, quota, 'report previews');
        quotaTaken = true;
      }
      try {
        const generatePreview = () => compatibilityReportService.generateReportText({ uid, reportId, mode: 'preview', subject });
        let result;
        if (previewCached) {
          result = await generatePreview();
        } else {
          const tracked = await reportJobService.runTracked(compatibilityJob(uid, reportId, 'preview', subject), generatePreview);
          result = tracked.result;
          reportJobService.trackDelivery(res, tracked.jobId, tracked.attemptId);
        }
        return res.json({ reportId, mode: 'preview', text: result.text, cached: result.cached });
      } catch (error) {
        if (quotaTaken) await releaseDailyQuota(uid, 'reportPreviews');
        throw error;
      }
    } catch (error) {
      console.error('Compatibility report generation failed:', error.message);
      if (['report_cancelled', 'report_generating'].includes(error.code)) return res.status(409).json({ error: error.message, code: error.code });
      return res.status(503).json({ error: 'The report service is temporarily unavailable' });
    }
  });

  /** Everything this account has generated, newest first. Bodies excluded. */
  app.get('/compatibility-reports', verifyAuthenticatedRequest, requireUser, apiLimiter, async (req, res) => {
    try {
      res.json({ reports: await compatibilityReportService.listReports(req.user.uid) });
    } catch (error) {
      res.status(503).json({ error: 'Report library unavailable' });
    }
  });

  /**
   * "Your person": the one partner kept for love questions. GET returns the partner state;
   * POST applies the change window. PUT restores an offline first save only while empty.
   */
  app.get('/partner', ...userRoute, async (req, res) => {
    try {
      res.json(await partnerService.getPartnerState(req.user.uid));
    } catch (error) {
      console.error('Partner read failed:', error.message);
      res.status(503).json({ error: 'Partner unavailable' });
    }
  });

  const writePartner = async (req, res) => {
    const checked = partnerService.validatePartnerInput(req.body);
    if (!checked.ok) return res.status(400).json({ error: checked.error });
    try {
      const result = await partnerService.setPartner(req.user.uid, checked.value, Date.now(), {
        onlyIfEmpty: req.method === 'PUT',
      });
      if (!result.ok) return res.status(402).json(result);
      res.json(result);
    } catch (error) {
      console.error('Partner save failed:', error.message);
      res.status(503).json({ error: 'Partner unavailable' });
    }
  };
  app.post('/partner', ...userRoute, writePartner);
  app.put('/partner', ...userRoute, writePartner);

  /**
   * Paid report writing ("Your 2027" and Compatibility). Access, caching and the per-purchase
   * generation limits are decided in reportWritingService.
   */
  /**
   * Today's notification lines for one reader, written from the facts the app's daily loop
   * sends. One cheap model call per reader per day, cached; the app keeps its own lines on
   * any failure, so this never blocks a notification.
   */
  app.post('/notification-copy', ...userRoute, burstGuard.middleware('notificationCopy'), async (req, res) => {
    try {
      const result = await notificationCopyService.handleNotificationCopy({
        uid: req.user.uid,
        body: req.body || {},
        takeQuota: async () => (await consumeDailyQuota(req.user.uid, 'notificationCopy', 3)).allowed,
      });
      return res.status(result.status).json(result.body);
    } catch (error) {
      console.error('Notification copy failed:', error.message);
      return res.status(503).json({ error: 'copy unavailable' });
    }
  });

  app.post('/report-writing', ...userRoute, verifyReplayProtected, burstGuard.middleware('reportWriting'), async (req, res) => {
    // A report job is recorded for writes that will really generate (not cached, valid
    // facts); outcomes that turn out not to be a generation (402, 409) put it back.
    let job;
    try {
      job = await startReportWritingJob(req.user.uid, req.body || {});
      const { result, usage } = await reportJobService.runWithControl(job, () => aiService.withUsage(
        () => reportWritingService.handleReportWriting({ uid: req.user.uid, body: req.body || {} }),
      ));
      if (job) {
        if (result.status === 200 && result.body && result.body.cached === false) {
          await reportJobService.markGenerated(job.id, {
            model: (usage && usage.modelId) || pricing.STRUCTURED_MODEL,
            costUsd: reportJobService.costOfUsage(usage),
            attemptId: job.attemptId,
          });
          await reportJobService.runWithControl(job, async () => {});
          reportJobService.trackDelivery(res, job.id, job.attemptId);
        } else if (result.status >= 500) {
          await reportJobService.markFailed(job.id, (result.body && result.body.error) || `HTTP ${result.status}`, { attemptId: job.attemptId, costUsd: reportJobService.costOfUsage(usage) });
        } else {
          await reportJobService.abandonJob(job);
        }
      }
      return res.status(result.status).json(result.body);
    } catch (error) {
      if (job) await reportJobService.markFailed(job.id, error, { attemptId: job.attemptId, costUsd: reportJobService.costOfUsage(error.aiUsage) });
      if (['report_cancelled', 'report_generating'].includes(error.code)) return res.status(409).json({ error: error.message, code: error.code });
      console.error('Report writing failed:', error.message);
      return res.status(503).json({ error: 'The report writing service is temporarily unavailable' });
    }
  });

  /**
   * One reading.
   *
   * Pro: unmetered up to the disclosed fair-use cap, counted per UTC day in Firestore.
   * Free: one question from the wallet per `requestId`. A replayed `requestId` returns
   * the answer produced the first time; it never generates again.
   */
  app.post('/ask', ...userRoute, verifyReplayProtected, burstGuard.middleware('ask'), async (req, res) => {
    const askStartedAtMs = Date.now();
    const uid = req.user.uid;
    const prompt = typeof req.body?.prompt === 'string' ? req.body.prompt.trim() : '';
    const requestId = typeof req.body?.requestId === 'string' ? req.body.requestId : '';
    const metered = req.body?.metered === true;
    const depth = req.body?.depth === 'deep';
    const category = cleanText(req.body?.category, 40);

    if (!prompt || prompt.length > 6000) return res.status(400).json({ error: 'Invalid prompt' });
    if (!metered && FREE_SYSTEM_CATEGORIES.has(category) && prompt.length > 1500) {
      return res.status(400).json({ error: 'Invalid prompt' });
    }
    if (metered && !REQUEST_ID_RE.test(requestId)) return res.status(400).json({ error: 'Invalid request id' });

    // The reader's chart context, built on the phone from their verified chart. Context, not
    // authority: the server's persona, safety floor and model choice sit around it. Clipped,
    // never refused (a full context is ~16,000 characters).
    // Free app-initiated readings (FREE_SYSTEM_CATEGORIES) are short by design; clip them so
    // the free path cannot be used as an unmetered long-form generator.
    const isFreeSystemCall = !metered && FREE_SYSTEM_CATEGORIES.has(category);
    const sentContext = typeof req.body?.systemOverride === 'string'
      ? req.body.systemOverride.slice(0, isFreeSystemCall ? 6000 : 24000)
      : '';
    // An app before 2.3.3 sends older answer rules and no language field: its context is
    // brought up to the current rules, and its language setting read from it.
    const { context: clientContext, language: contextLanguage } = aiService.upgradeLegacyContext(sentContext);
    // The reader's Ask language from Profile; the answer is written in it. Unknown values are ignored.
    const sentLanguage = typeof req.body?.language === 'string' && req.body.language.trim() ? req.body.language : contextLanguage;
    const answerLanguage = aiService.resolveAnswerLanguage(sentLanguage || '');
    // The last few turns, for follow-up questions.
    const history = Array.isArray(req.body?.history)
      ? req.body.history.slice(-4)
          .filter((t) => t && typeof t.q === 'string' && typeof t.a === 'string')
          .map((t) => ({ q: t.q.slice(0, 300), a: t.a.slice(0, 500) }))
      : [];

    const tzOffset = req.headers['x-timezone-offset'];
    let account;
    let charged = false;
    let systemQuotaTaken = false;
    let dailyCount = 0;
    let proDay;

    try {
      account = await accountState(uid, tzOffset);

      if (account.isPremium === true) {
        proDay = await proQuestionDay(uid, tzOffset);
        const quota = await consumeDailyQuota(uid, 'aiCount', pricing.PRO_DAILY_QUESTION_CAP,
          REQUEST_ID_RE.test(requestId) ? requestId : null, proDay, true);
        if (quota.replay) {
          return await replayAsk(res, uid, account, requestId);
        }
        if (quota.allowed) {
          dailyCount = quota.count;
        } else if (quota.unavailable) {
          return quotaRefusal(res, quota, 'questions', account);
        } else {
          // Past today's 15: a Pro reader's purchased questions carry on. Spending needs the
          // request id as its ledger key, so it must be a real one.
          if (!REQUEST_ID_RE.test(requestId)) return res.status(400).json({ error: 'Invalid request id', account });
          const outcome = await questionService.spendQuestionsOnce(uid, QUESTION_COST, 'ASK_PRO_EXTRA', requestId, tzOffset);
          if (outcome === 'insufficient') {
            return res.status(429).json({ error: PRO_CAP_MESSAGE, code: 'pro_daily_cap', account });
          }
          if (outcome === 'replay') {
            account = await accountState(uid, tzOffset);
            return await replayAsk(res, uid, account, requestId);
          }
          charged = true;
          dailyCount = pricing.PRO_DAILY_QUESTION_CAP;
        }
      } else if (metered) {
        const outcome = await questionService.spendQuestionsOnce(uid, QUESTION_COST, 'ASK', requestId, tzOffset);
        if (outcome === 'insufficient') return res.status(402).json({ error: 'Insufficient credits', account });
        if (outcome === 'replay') {
          account = await accountState(uid, tzOffset);
          return await replayAsk(res, uid, account, requestId);
        }
        charged = true;
      } else {
        // A few short app-initiated readings are free, capped per UTC day. Keyed on the UTC
        // date like every other cap: a local-date key let the timezone header reset it.
        if (!FREE_SYSTEM_CATEGORIES.has(category)) {
          return res.status(403).json({ error: 'Premium entitlement required', account });
        }
        const quota = await consumeDailyQuota(uid, 'systemCount', FREE_SYSTEM_DAILY_CAP);
        if (!quota.allowed) return res.status(403).json({ error: 'Premium entitlement required', account });
        systemQuotaTaken = true;
      }
    } catch (error) {
      console.error('Ask pre-flight failed:', error.message);
      return res.status(503).json({ error: 'The reading service is temporarily unavailable' });
    }

    try {
      // The Deep Reading switch sets depth (a longer reading, higher output ceiling) and is
      // Pro-only; a deep request from a free account is ignored.
      const deepAllowed = depth && account.isPremium === true;
      const routing = await budgetService.resolveModelForUser({
        uid,
        isPremium: account.isPremium,
        plan: account.premiumPlan || 'monthly',
        deep: deepAllowed,
        dailyCount,
      });
      // The reading this reader already has for the same question, so the verdict holds.
      const [earlierReading, usedQuestions] = isFreeSystemCall ? [null, []] : await Promise.all([
        askLogService.findEarlierReading({ uid, question: prompt, context: clientContext }),
        // The questions this reader's recent answers ended on, so the next one asks something new.
        askLogService.recentClosingQuestions({ uid }),
      ]);
      const { result: responseText, usage } = await aiService.withUsage(async () => {
        // Answer and suggestions share one generation, with the complete answer in view.
        const rawResponse = await aiService.generateOracleResponse({
          prompt,
          category,
          systemOverride: clientContext || undefined,
          history,
          isPremium: account.isPremium,
          modelOverride: routing.modelId,
          depth: deepAllowed ? 'deep' : 'standard',
          taskType: 'chat',
          followUpContract: !isFreeSystemCall,
          userProfile: account.profile || {},
          uid, // new_ai_model flag bucketing (aiService.applyModelFlag)
          answerLanguage,
          earlierReading,
          usedQuestions,
        });
        return isFreeSystemCall ? rawResponse : aiService.normalizeAskFollowUps(rawResponse, prompt, history);
      });

      await recordModelSpend({
        uid,
        modelId: routing.modelId,
        usage,
        estimatedInput: budgetService.estimateTokens(prompt + clientContext + JSON.stringify(history)),
        estimatedOutput: budgetService.estimateTokens(typeof responseText === 'string' ? responseText : ''),
      });
      if (typeof responseText !== 'string' || !responseText.split('[[ORBITARA_META]]', 1)[0].trim()) {
        throw new Error('Ask returned no reading');
      }

      // From here the answer exists and has been paid for: bookkeeping must never cost the
      // reader their answer. A failure below is logged, and the answer is still returned.
      if (charged || (account.isPremium && REQUEST_ID_RE.test(requestId))) {
        await questionService.saveLedgerResponse(uid, requestId, { responseText, modelTier: routing.tier })
          .catch((e) => console.error('[ask] receipt save failed:', e.message));
      }
      // Only a question the reader asked pays their inviter, never an app-initiated reading.
      if (!isFreeSystemCall) {
        await settleReferrerPayout(uid, account).catch((e) => console.error('Referral payout failed:', e.message));
      }

      account = await accountState(uid, tzOffset).catch(() => account);
      if (!isFreeSystemCall) await askLogService.recordAsk({
        uid, requestId, question: prompt, answer: responseText, usage, startedAtMs: askStartedAtMs,
        isPremium: account.isPremium, charged, depth: deepAllowed ? 'deep' : 'standard', language: answerLanguage, category, context: clientContext,
      });
      return res.json({ responseText, modelTier: routing.tier, account });
    } catch (error) {
      console.error('[ask] failed:', error && error.message, error && error.stack ? error.stack.split('\n')[1] : '');
      let refunded = false;
      let released = false;
      if (charged) {
        refunded = await questionService.releaseAskWallet(uid, requestId, QUESTION_COST).catch(() => false);
        released = refunded;
      } else if (systemQuotaTaken) {
        await releaseDailyQuota(uid, 'systemCount');
      } else if (account?.isPremium) {
        const tracked = REQUEST_ID_RE.test(requestId) ? requestId : null;
        const returned = await releaseDailyQuota(uid, 'aiCount', proDay, tracked);
        released = tracked !== null && returned;
      }
      if (!isFreeSystemCall) await askLogService.recordAsk({
        uid, requestId, question: prompt, error: true, usage: error?.aiUsage, startedAtMs: askStartedAtMs,
        isPremium: account?.isPremium, charged, refunded, language: answerLanguage, category,
      });
      if (released) {
        account = await accountState(uid, tzOffset).catch(() => undefined);
        return res.status(503).json({ error: 'The question was returned', code: 'ask_released', requestId, account });
      }
      return res.status(503).json({ error: 'The reading service is temporarily unavailable' });
    }
  });

  app.post('/palmistry', ...userRoute, verifyReplayProtected, burstGuard.middleware('palmistry'), async (req, res) => {
    const uid = req.user.uid;

    let base64Image = typeof req.body?.base64Image === 'string' ? req.body.base64Image.trim() : '';
    if (base64Image) {
      if (base64Image.startsWith('data:image/')) {
        const commaIdx = base64Image.indexOf(',');
        if (commaIdx !== -1) base64Image = base64Image.substring(commaIdx + 1).trim();
      }
      if (base64Image.length > 3_000_000) {
        return res.status(400).json({ error: 'Image payload exceeds 2MB limit' });
      }
      if (!/^[A-Za-z0-9+/=\s]+$/.test(base64Image)) {
        return res.status(400).json({ error: 'Invalid image data encoding' });
      }
    }
    if (base64Image.length <= 100) return res.status(400).json({ error: 'A palm photo is required' });
    const prompt = cleanText(req.body?.prompt, 1000);
    const userName = cleanText(req.body?.userName, 40).replace(/[^\p{L}\p{M}' .-]/gu, '');
    const requestId = typeof req.body?.requestId === 'string' ? req.body.requestId : '';
    if (!REQUEST_ID_RE.test(requestId)) return res.status(400).json({ error: 'Invalid request id' });

    const tzOffset = req.headers['x-timezone-offset'];
    // Declared outside the try so the catch block can refund. Both used to be declared
    // inside inner blocks, so every photo reading threw a ReferenceError, the refund in
    // the catch threw a second one, and the request hung until the function timed out.
    let account;
    let charged = false;
    let dailyCount = 0;
    let proDay;

    try {
      account = await accountState(uid, tzOffset);
      if (account.isPremium) {
        proDay = await proQuestionDay(uid, tzOffset);
        const quota = await consumeDailyQuota(uid, 'aiCount', pricing.PRO_DAILY_QUESTION_CAP,
          REQUEST_ID_RE.test(requestId) ? requestId : null, proDay);
        if (quota.replay) {
          const stored = await questionService.readLedgerResponse(uid, requestId);
          if (stored) return replayReading(res, uid, account, stored);
          return res.status(409).json({ error: 'This request was already processed', code: 'request_replayed', account });
        }
        if (quota.allowed) {
          dailyCount = quota.count;
        } else if (quota.unavailable) {
          return quotaRefusal(res, quota, 'readings', account);
        } else {
          const outcome = await questionService.spendQuestionsOnce(uid, QUESTION_COST, 'PALMISTRY_PRO_EXTRA', requestId, tzOffset);
          if (outcome === 'insufficient') return res.status(429).json({ error: PRO_CAP_MESSAGE, code: 'pro_daily_cap', account });
          if (outcome === 'replay') {
            const stored = await questionService.readLedgerResponse(uid, requestId);
            account = await accountState(uid, tzOffset);
            if (stored) return replayReading(res, uid, account, stored);
            return res.status(409).json({ error: 'This request was already processed', code: 'request_replayed', account });
          }
          charged = true;
          dailyCount = pricing.PRO_DAILY_QUESTION_CAP;
        }
      } else {
        const outcome = await questionService.spendQuestionsOnce(uid, QUESTION_COST, 'PALMISTRY', requestId, tzOffset);
        if (outcome === 'insufficient') return res.status(402).json({ error: 'Insufficient credits', account });
        if (outcome === 'replay') {
          const stored = await questionService.readLedgerResponse(uid, requestId);
          account = await accountState(uid, tzOffset);
          if (stored) return replayReading(res, uid, account, stored);
          return res.status(409).json({ error: 'This request was already processed', code: 'request_replayed', account });
        }
        charged = true;
      }
    } catch (error) {
      console.error('Palmistry pre-flight failed:', error.message);
      return res.status(503).json({ error: 'The reading service is temporarily unavailable' });
    }

    const systemOverride = [
      'You write thoughtful, personal palmistry readings grounded in the visible photograph and classical symbolic tradition.',
      userName ? `The person's first name is ${userName}.` : '',
      aiService.buildPalmReaderLine(req.body?.reader),
      'Look at the palm photo and return ONLY a JSON object with these exact fields:',
      '{',
      '  "isValidPalm": true/false (is this clearly a photo of a human palm?),',
      '  "lifeLine": "Two short paragraphs on the life line, separated by an escaped newline pair",',
      '  "heartLine": "Two short paragraphs on the heart line, separated by an escaped newline pair",',
      '  "headLine": "Two short paragraphs on the head line, separated by an escaped newline pair",',
      '  "mounts": "Two short paragraphs on the mounts, separated by an escaped newline pair",',
      '  "traces": [{"id":"life|heart|head","points":[[0.2,0.4],[0.3,0.5],[0.4,0.6]]}],',
      '  "metrics": {"life":{"clarity":0-100,"strength":0-100,"length":"short|medium|long"},"heart":{...},"head":{...},"mounts":{"clarity":0-100,"strength":0-100}}',
      '}',
      'Traces are approximate image annotations, not measurements. Use 3-12 points following ONLY a clearly visible crease in the submitted photo. Coordinates are normalized from the top-left of the entire photo: x left-to-right, y top-to-bottom, 0 to 1. Never mirror, crop, or rotate the coordinate system. Omit a trace if its position is uncertain. Never copy the example coordinates or draw a generic hand pattern.',
      'Read the hand the way a practised palmist does, in their real vocabulary. Name what you see: where the heart line ends (under Jupiter at the index finger, under Saturn at the middle finger, or between them), whether it is curved or straight, chained or forked; whether the head line is straight or slopes towards Luna, long or short, joined to the life line at its start or separate; whether the life line sweeps wide into the palm or hugs the thumb, and any break or doubling; which mounts are full and which are flat (Jupiter, Saturn, Apollo, Mercury, Venus, Luna, Mars).',
      'Each field is two short paragraphs, 70 to 110 words in all, at most 800 characters. Paragraph one: the feature in one plain sentence ("Your heart line curves up and ends between your index and middle fingers."), then what palmists read in that exact shape, said to the reader as you: "You give your heart carefully, and once you do, you stay." Paragraph two: how that tends to show in an ordinary day, in two sentences the reader will recognise ("You notice when someone is off before they say a word."), then one short line on what to do with it. If visibility is poor, say so in one sentence and keep the field short.',
      'Speak to them directly and warmly: you feel, you tend to, you need, you notice. Every sentence must follow from the feature you named; never a trait the hand does not show. Plain words, no lists, no headings.',
      'Give each field its own subject: heart = how they love and are loved; head = how they think and decide; life = their energy, pace and how they start again; mounts = what drives them. Do not repeat a trait across fields.',
      'Classical background: the heart line concerns affection; the head line concerns practical thought and imagination; the life line curves around Venus at the thumb and is used here for pace and renewal, never duration of life. The mounts include Jupiter below the index finger, Apollo below the ring finger, Venus at the thumb and Luna at the outer palm. Use only an association relevant to a clearly visible feature. These are symbolic traditions, not proven measurements of character.',
      'Write as a thoughtful person talking to one reader. Use you, short sentences, familiar words and natural contractions. Use their first name at most once in the whole reading. No grand opening, generic flattery, cliffhanger threats, destiny claims, cosmic jargon, or phrases like unlock your potential, tapestry, delve, journey of self-discovery. Let one concrete detail lead naturally to the next. Write polished continuous prose with no bullet points, dot separators, ellipses or Markdown headings. Avoid formulaic openings such as In everyday terms and repeated you might / you may sentences. Be direct about what is visible and what the tradition associates with it, without presenting an interpretation as a verified personal fact. Match the requested language and script throughout; word targets are approximate in languages without space-delimited words.',
      'No predictions of specific events. Never invent visible features, personal history, relationships, occupation or trauma from reader details.',
      'Never make health, medical, lifespan or death claims. Do not put scores, percentages or ratings in the written fields.',
      'metrics are the only numbers. clarity = how plainly that line (or the mounts) can be seen in THIS photo: 90+ crisp and continuous, 50-70 visible but faint or broken, under 25 barely visible. strength = how strongly the visible features express the traditional theme (life line: energy and resilience, never health or lifespan; heart line: emotional depth; head line: focus and reasoning; mounts: ambition and confidence). Base both on what you described in the text so they agree. Use the full range; do not flatter. Omit strength when clarity is under 25.',
      'If a line is not clearly visible in the photo, say so plainly instead of inventing detail.',
      'If the image is not a palm, set isValidPalm to false and leave the other fields as empty strings.',
    ].filter(Boolean).join('\n');

    try {
      const routing = await budgetService.resolveModelForUser({
        uid,
        isPremium: account.isPremium,
        plan: account.premiumPlan || 'monthly',
        deep: account.isPremium === true,
        dailyCount,
      });
      const modelTier = routing.tier;
      let responseText;

      if (base64Image && base64Image.length > 100) {
        const openrouterKey = require('./envSecret').envSecret('OPENROUTER_API_KEY');
        if (!openrouterKey) throw new Error('OpenRouter not configured');

        // PALM_MODEL reads the photo for about a tenth of a cent; a failed or unreadable reply
        // is read again by STRUCTURED_MODEL, so the cheap path never costs the reader a reading.
        // One budget for both models, inside the app's 50-second wait.
        const palmDeadline = Date.now() + 40_000;
        const readPalm = async (modelId) => {
          const visionStarted = Date.now();
          const recordVision = (ok, error, usage) => telemetry.recordAiCall({
            provider: 'openrouter', label: 'palmistry-vision', feature: 'palmistry', model: modelId,
            ok, error, latencyMs: Date.now() - visionStarted,
            inputTokens: usage?.prompt_tokens, outputTokens: usage?.completion_tokens,
          });
          const visionResponse = await fetch('https://openrouter.ai/api/v1/chat/completions', {
            method: 'POST',
            headers: {
              Authorization: `Bearer ${openrouterKey}`,
              'Content-Type': 'application/json',
              'HTTP-Referer': 'https://orbitara.app',
              'X-Title': 'Orbitara',
            },
            body: JSON.stringify({
              model: modelId,
              messages: [
                { role: 'system', content: systemOverride },
                {
                  role: 'user',
                  content: [
                    { type: 'text', text: prompt || 'Please analyze this palm.' },
                    { type: 'image_url', image_url: { url: `data:image/jpeg;base64,${base64Image}` } },
                  ],
                },
              ],
              response_format: { type: 'json_object' },
              max_tokens: 3800, // Four developed chapters and bounded photo traces, within the same request deadline.
              ...aiService.openRouterSampling(modelId, 0.4),
            }),
            signal: AbortSignal.timeout(Math.max(1_000, Math.min(30_000, palmDeadline - Date.now() - 500))),
          }).catch((error) => { recordVision(false, error); throw error; });
          if (!visionResponse.ok) {
            recordVision(false, `Vision model ${visionResponse.status}`);
            throw new Error(`Vision model ${visionResponse.status}`);
          }
          const visionData = await visionResponse.json();
          const text = visionData.choices?.[0]?.message?.content;
          recordVision(typeof text === 'string' && text.trim() !== '', 'Empty response', visionData.usage);
          const measured = Number.isFinite(visionData.usage?.prompt_tokens);
          await budgetService.recordSpend({
            uid,
            modelId,
            // An image is billed as input tokens; ~1,100 for the resolution the client uploads.
            inputTokens: measured ? visionData.usage.prompt_tokens : budgetService.estimateTokens(systemOverride) + 1100,
            outputTokens: measured ? visionData.usage.completion_tokens : budgetService.estimateTokens(text),
          });
          return text;
        };
        const readable = (text) => {
          if (typeof text !== 'string') return false;
          const start = text.indexOf('{');
          const end = text.lastIndexOf('}');
          if (start === -1 || end <= start) return false;
          try { return typeof JSON.parse(text.slice(start, end + 1)).isValidPalm === 'boolean'; } catch (_) { return false; }
        };
        for (const modelId of [pricing.PALM_MODEL, pricing.STRUCTURED_MODEL]) {
          if (modelId === pricing.STRUCTURED_MODEL && palmDeadline - Date.now() < 8_000) {
            throw new Error('Palm time budget spent');
          }
          try {
            responseText = await readPalm(modelId);
            if (readable(responseText)) break;
            console.warn(`[palmistry] ${modelId} returned an unreadable reading`);
          } catch (error) {
            console.warn(`[palmistry] ${modelId} failed: ${error.message}`);
            if (modelId === pricing.STRUCTURED_MODEL) throw error;
          }
        }
      }

      if (typeof responseText !== 'string' || !responseText.trim()) {
        throw new Error('Empty palm reading response');
      }

      let parsed = null;
      try {
        const jsonStart = responseText.indexOf('{');
        const jsonEnd = responseText.lastIndexOf('}');
        if (jsonStart !== -1 && jsonEnd > jsonStart) {
          parsed = JSON.parse(responseText.slice(jsonStart, jsonEnd + 1));
        }
      } catch (_) { /* fall through to raw response */ }

      const payload = { ...normalizePalmReading(parsed), modelTier };

      // The reading exists and has been paid for: bookkeeping failures are logged, never
      // turned into a refunded error that throws the reading away.
      if (charged || (account.isPremium && REQUEST_ID_RE.test(requestId))) {
        await questionService.saveLedgerResponse(uid, requestId, payload)
          .catch((e) => console.error('[palmistry] receipt save failed:', e.message));
      }
      account = await accountState(uid, tzOffset).catch(() => account);
      if (payload.isValidPalm === true) {
        await settleReferrerPayout(uid, account).catch((e) => console.error('Referral palm payout failed:', e.message));
      }
      return res.json({ ...payload, account });
    } catch (error) {
      console.error('Palmistry error:', error.message);
      if (charged) {
        await questionService.grantQuestions(uid, QUESTION_COST, 'PALMISTRY_REFUND', `${requestId}_refund`).catch(() => {});
      } else if (account?.isPremium) {
        await releaseDailyQuota(uid, 'aiCount', proDay);
      }
      return res.status(503).json({ error: 'The reading service is temporarily unavailable' });
    }
  });

  // ── Streaks ───────────────────────────────────────────────────────────────

  /** Records today's app open on the server clock. Idempotent per local day. */
  app.post('/streak/checkin', ...userRoute, async (req, res) => {
    try {
      const clientStreak = Number(req.body?.currentStreak);
      const tally = await streakService.recordCheckIn(
        req.user.uid,
        req.headers['x-timezone-offset'],
        Number.isInteger(clientStreak) ? clientStreak : 0,
      );
      return res.json(tally);
    } catch (error) {
      console.error('Streak check-in error:', error.message);
      return res.status(503).json({ error: 'Could not record check-in' });
    }
  });

  /**
   * Pays a streak milestone only when the server has seen at least that many distinct
   * days of use (see streakService). It used to pay whatever day the client named.
   */
  app.post('/streak/claim', ...userRoute, async (req, res) => {
    const uid = req.user.uid;
    const day = Number(req.body?.day);
    const reward = getStreakMilestoneReward(day);
    if (!reward) {
      return res.status(400).json({ error: 'Invalid milestone day or not a recognized streak milestone' });
    }

    try {
      const clientStreak = Number(req.body?.currentStreak);
      const tally = await streakService.recordCheckIn(
        uid,
        req.headers['x-timezone-offset'],
        Number.isInteger(clientStreak) ? clientStreak : day,
      );
      if (tally.activeDays < day) {
        const account = await accountState(uid);
        return res.status(403).json({
          error: 'This milestone is not reached yet',
          code: 'milestone_not_reached',
          activeDays: tally.activeDays,
          account,
        });
      }

      // Each milestone pays once per account. A second claim (a new run, a new phone) is
      // answered as already claimed with nothing added, so the app never says "+3" for
      // questions that did not arrive.
      const idempotencyKey = `streak_milestone_day_${day}`;
      if (reward.kind === 'report') {
        const fresh = await purchaseService.grantCompatibilityReport(uid, `STREAK_MILESTONE_DAY_${day}`, idempotencyKey);
        const account = await accountState(uid);
        return res.json({ granted: true, alreadyClaimed: !fresh, day, questions: 0, credits: 0, reward: 'compatibility_report', account });
      }

      const count = reward.questions || reward.credits;
      const fresh = await questionService.grantQuestions(uid, count, `STREAK_MILESTONE_DAY_${day}`, idempotencyKey);
      const paid = fresh ? count : 0;
      const account = await accountState(uid);
      return res.json({ granted: true, alreadyClaimed: !fresh, day, questions: paid, credits: paid, reward: 'questions', account });
    } catch (error) {
      console.error('Streak claim error:', error.message);
      return res.status(503).json({ error: 'Could not claim streak reward' });
    }
  });

  /**
   * Charges for restoring a broken streak. At most one charge per local day: the key is
   * derived here, not taken from the client, so a restore cannot be charged twice and a
   * client-chosen key cannot collide with another spend.
   */
  app.post('/streak/restore', ...userRoute, async (req, res) => {
    const uid = req.user.uid;
    const streakDays = Number(req.body?.streakDays);
    if (!Number.isInteger(streakDays) || streakDays < 1 || streakDays > 3650) {
      return res.status(400).json({ error: 'Invalid streak' });
    }

    try {
      const tzOffset = req.headers['x-timezone-offset'];
      const day = questionService.resolveTodayDate(tzOffset);
      if (req.body?.expectedDay !== undefined && req.body.expectedDay !== day) {
        return res.status(409).json({ error: 'Restoration offer expired', code: 'streak_offer_expired' });
      }
      const outcome = await questionService.restoreStreakOnce(uid, day, streakDays, STREAK_RESTORE_COST, tzOffset);
      if (outcome.status === 'expired') {
        return res.status(409).json({ error: 'Restoration offer expired', code: 'streak_offer_expired' });
      }
      if (outcome.status === 'legacy' && req.body?.expectedDay !== undefined) {
        return res.status(409).json({ error: 'A restoration was already recorded', code: 'streak_restore_legacy' });
      }
      const account = await accountState(uid, tzOffset);
      if (outcome.status === 'insufficient') return res.status(402).json({ error: 'Insufficient questions', account });
      return res.json({ restored: true, streakDays: outcome.streakDays ?? streakDays, restorationDay: day, account });
    } catch (error) {
      console.error('Streak restore error:', error.message);
      return res.status(503).json({ error: 'Could not restore streak' });
    }
  });

  app.post('/streak/restore-status', ...userRoute, async (req, res) => {
    const day = req.body?.expectedDay;
    if (typeof day !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(day)) {
      return res.status(400).json({ error: 'Invalid restoration day' });
    }
    const instant = new Date(`${day}T00:00:00.000Z`);
    if (!Number.isFinite(instant.getTime()) || instant.toISOString().slice(0, 10) !== day) {
      return res.status(400).json({ error: 'Invalid restoration day' });
    }
    try {
      const outcome = await questionService.findStreakRestore(req.user.uid, day);
      return res.json(outcome);
    } catch (error) {
      console.error('Streak restore receipt lookup error:', error.message);
      return res.status(503).json({ error: 'Could not check streak restoration' });
    }
  });

  // ── Referrals ─────────────────────────────────────────────────────────────

  app.post('/referral/claim', ...userRoute, async (req, res) => {
    const uid = req.user.uid;
    const code = typeof req.body?.code === 'string' ? req.body.code.trim().toUpperCase() : '';
    if (!code || !/^[A-Z0-9]{4,12}$/.test(code)) {
      return res.status(400).json({ error: 'Invalid referral code format' });
    }

    const db = getFirestore();
    try {
      const codeDoc = await db.collection('referralCodes').doc(code).get();
      if (!codeDoc.exists) return res.status(404).json({ error: 'Referral code not found' });

      const referrerUid = codeDoc.data()?.uid;
      if (!referrerUid) return res.status(404).json({ error: 'Invalid referral code owner' });
      if (referrerUid === uid) return res.status(400).json({ error: 'Self-referral is not permitted' });

      const refereeDocRef = db.collection('referrals').doc(uid);
      const referrerStatsRef = db.collection('users').doc(referrerUid).collection('progress').doc('referrals');
      const refereeUserRef = db.collection('users').doc(uid);

      const result = await db.runTransaction(async (t) => {
        const existing = await t.get(refereeDocRef);
        if (existing.exists) return { alreadyRedeemed: true };
        const refereeUser = await t.get(refereeUserRef);
        const created = refereeUser.exists ? refereeUser.data().createdAt : null;
        const createdMs = created && typeof created.toMillis === 'function' ? created.toMillis()
          : created instanceof Date ? created.getTime() : NaN;
        if (Number.isFinite(createdMs) && Date.now() - createdMs > REFERRAL_NEW_ACCOUNT_DAYS * 86_400_000) {
          return { notNew: true };
        }
        const stats = await t.get(referrerStatsRef);
        await questionService.initializeUserDocSafe(t, refereeUserRef);
        const accepted = stats.exists ? Number(stats.data().accepted) || 0 : 0;
        const canPayReferrer = accepted < MAX_REFERRER_PAYOUTS;

        t.set(refereeDocRef, {
          code,
          referrerUid,
          refereeUid: uid,
          referrerPaid: false,
          createdAt: FieldValue.serverTimestamp(),
        });
        t.set(referrerStatsRef, { accepted: accepted + 1, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
        if (canPayReferrer) {
          // Paid on the referee's first answered question — see settleReferrerPayout.
          t.update(refereeUserRef, { referralPayoutPending: referrerUid, updatedAt: FieldValue.serverTimestamp() });
        }
        return { alreadyRedeemed: false };
      });

      if (result.alreadyRedeemed) {
        // The accepted referral may have committed before a failed wallet grant. This
        // ledger key repairs that interruption without issuing a second reward.
        await questionService.grantQuestions(uid, REFERRAL_REWARD_QUESTIONS,
          'REFERRAL_REFEREE_REWARD', `referral_referee_${uid}`);
        const account = await accountState(uid);
        return res.status(409).json({ error: 'Referral code already redeemed', account });
      }
      if (result.notNew) {
        return res.status(409).json({ error: 'Invites are for new accounts', code: 'not_new_account' });
      }

      await questionService.grantQuestions(
        uid, REFERRAL_REWARD_QUESTIONS, 'REFERRAL_REFEREE_REWARD', `referral_referee_${uid}`,
      );
      const account = await accountState(uid);
      return res.json({
        success: true,
        rewardQuestions: REFERRAL_REWARD_QUESTIONS,
        rewardCredits: REFERRAL_REWARD_QUESTIONS,
        account,
      });
    } catch (err) {
      console.error('Referral claim error:', err.message);
      return res.status(503).json({ error: 'Could not process referral claim' });
    }
  });

  // ── Ephemeris proxy ───────────────────────────────────────────────────────

  /**
   * Prokerala passthrough, restricted to two endpoints with validated parameters.
   * Planet positions for a given instant and place never change, so responses are cached
   * in Firestore and served to every user who asks the same question.
   */
  app.all('/astrology/*', ...userRoute, burstGuard.middleware('ephemeris'), async (req, res) => {
    const uid = req.user.uid;
    const path = req.path.replace(/^\/astrology/, '');
    const params = { ...req.query, ...(req.body || {}) };

    const validation = astrologyService.validateProkeralaProxyRequest(path, params);
    if (!validation.valid) return res.status(400).json({ error: validation.error });

    try {
      const account = await questionService.getAccountState(uid);
      const cap = account.isPremium ? pricing.PRO_DAILY_EPHEMERIS_CAP : pricing.FREE_DAILY_EPHEMERIS_CAP;
      const quota = await consumeDailyQuota(uid, 'ephemerisCount', cap);
      if (!quota.allowed) return quotaRefusal(res, quota, 'chart calculations');

      const cacheKey = `prokerala_${crypto.createHash('sha256')
        .update(`${validation.normalizedPath}?${new URLSearchParams(validation.sanitizedParams).toString()}`)
        .digest('hex')
        .slice(0, 40)}`;
      const payload = await astrologyService.fetchProkeralaJsonWithCache(
        validation.normalizedPath, validation.sanitizedParams, cacheKey, 24 * 30,
      );
      if (!payload) return res.status(503).json({ error: 'Astrology provider request failed' });
      return res.json(payload);
    } catch (error) {
      console.error('Astrology proxy error:', error.message);
      return res.status(503).json({ error: 'Astrology provider request failed' });
    }
  });

  // ── Webhooks and account ──────────────────────────────────────────────────

  app.post('/revenuecat-webhook', async (req, res) => {
    try {
      const webhookSecret = require('./envSecret').envSecret('REVENUECAT_WEBHOOK_SECRET');
      if (typeof webhookSecret !== 'string' || webhookSecret.length < 24) {
        return res.status(503).json({ error: 'Webhook not configured' });
      }
      const expected = `Bearer ${webhookSecret.replace(/^Bearer\s+/i, '').trim()}`;
      if (!safeEqual(req.headers.authorization, expected)) {
        return res.status(401).json({ error: 'Invalid Token' });
      }

      const event = req.body?.event;
      // TRANSFER events name the receiving user in transferred_to instead of app_user_id.
      const uid = event ? paymentEventsService.uidForEvent(event) : '';
      if (!uid) return res.status(400).json({ error: 'No payload' });

      // Bookkeeping for the Control Center (payment_events, revenue_daily, subscriptions).
      // Idempotent on event.id, and a failure here never fails the reconcile below.
      try {
        await paymentEventsService.recordRevenueCatEvent(event);
      } catch (recordError) {
        console.error('RevenueCat event recording failed:', recordError.message);
      }

      // A deleted account cannot be granted anything. Acknowledge the event (it is already
      // recorded above) so RevenueCat stops retrying it, instead of a 500 retried for days.
      try {
        await getAuth().getUser(uid);
      } catch (lookupError) {
        if (lookupError?.code === 'auth/user-not-found') return res.status(200).json({ received: true, skipped: 'no such user' });
        throw lookupError;
      }
      // A refunded one-time purchase is revoked before reconciling, so the reconcile below
      // sees the refund and does not grant the purchase back.
      try {
        const refund = await subscriptionService.revokeRefundedPurchase(uid, event);
        if (refund.revoked) console.log(`Refund revoked for ${event.product_id}`);
      } catch (refundError) {
        console.error('Refund revocation failed:', refundError.message);
      }
      await subscriptionService.reconcileRevenueCatUser(uid);
      return res.status(200).json({ received: true });
    } catch (error) {
      console.error('RevenueCat webhook error:', error.message);
      return res.status(500).json({ error: 'Webhook Handler Error' });
    }
  });

  app.delete('/account-data', verifyAuthenticatedRequest, requireUser, apiLimiter, async (req, res) => {
    try {
      // Complete erasure: GDPR Art. 17, CCPA, and Google Play's account-deletion policy.
      // Shared with the Control Center's purge of soft-deleted accounts.
      await accountService.eraseAccountData(req.user.uid);
      return res.json({ success: true, authDeleted: true });
    } catch (e) {
      console.error('Account deletion error:', e.message);
      return res.status(500).json({ error: 'Deletion failed' });
    }
  });

  // A report the reader bought, emailed to them as the PDF the app made (lifecycleService.reportEmail).
  // Only ever to the account's own email, at most 20 a day per reader.
  app.post('/report-email', verifyAuthenticatedRequest, requireUser, apiLimiter, async (req, res) => {
    try {
      const { title, filename, pdf } = req.body || {};
      if (typeof pdf !== 'string' || pdf.length < 100 || pdf.length > 14_000_000 || !/^[A-Za-z0-9+/=\s]+$/.test(pdf.slice(0, 2000))) {
        return res.status(400).json({ error: 'A PDF is required' });
      }
      if (!Buffer.from(pdf.slice(0, 16), 'base64').toString('latin1').startsWith('%PDF')) {
        return res.status(400).json({ error: 'Not a PDF' });
      }
      const ref = getFirestore().collection('users').doc(req.user.uid);
      const snap = await ref.get();
      const user = snap.exists ? { uid: req.user.uid, ...snap.data() } : null;
      const email = (user && user.email) || req.user.email;
      if (!email) return res.status(409).json({ error: 'No email on this account' });
      const today = new Date().toISOString().slice(0, 10);
      const sentToday = user && user.reportEmails && user.reportEmails.day === today ? user.reportEmails.count : 0;
      if (sentToday >= 20) return res.status(429).json({ error: 'Too many report emails today' });
      await lifecycleService.sendOne(lifecycleService.reportEmail({ ...(user || {}), uid: req.user.uid, email }, { title, filename, pdfBase64: pdf.replace(/\s/g, '') }));
      await ref.set({ reportEmails: { day: today, count: sentToday + 1 } }, { merge: true });
      return res.json({ sent: true, email });
    } catch (e) {
      console.error('Report email error:', e.message);
      return res.status(502).json({ error: 'Could not send the email' });
    }
  });

  // Forgot password: no account is signed in, so App Check and the caller's address are the gate.
  const resetLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 10,
    message: { error: 'Too many requests, please try again later.' },
    standardHeaders: true,
    legacyHeaders: false,
    keyGenerator: (req) => ipKeyGenerator(req.ip),
  });
  app.post('/password-reset', resetLimiter, verifyAppCheck, async (req, res) => {
    // Every answer takes about as long, so the wait says nothing about the address.
    const atLeast = new Promise((resolve) => { setTimeout(resolve, process.env.NODE_ENV === 'test' ? 0 : 1200); });
    try {
      const outcome = await require('./services/passwordResetService').request(req.body?.email);
      await atLeast;
      if (outcome === 'invalid') return res.status(400).json({ error: 'A valid email is required' });
      if (outcome === 'limited') return res.status(429).json({ error: 'Too many requests, please try again later.' });
      return res.json({ sent: true });
    } catch (error) {
      console.error('Password reset failed:', error.code || error.message);
      return res.status(503).json({ error: 'Could not send the email' });
    }
  });

  // The weekly email: the reader's choice and the signs it is written for.
  app.post('/email-prefs', verifyAuthenticatedRequest, requireUser, apiLimiter, async (req, res) => {
    try {
      const result = await weeklyEmailService.savePrefs(req.user.uid, req.body || {});
      return res.json(result);
    } catch (e) {
      console.error('Email prefs error:', e.message);
      return res.status(500).json({ error: 'Could not save' });
    }
  });

  // Unsubscribe link in every weekly email, and the one-click List-Unsubscribe POST that mail
  // apps send. Public: the signed token is the permission. /api/... is the Hosting path.
  const unsubscribeHandler = async (req, res) => {
    const uid = String(req.query.u || '');
    const token = String(req.query.t || '');
    let ok = false;
    if (weeklyEmailService.verifyToken(uid, token)) {
      ok = await weeklyEmailService.unsubscribe(uid).catch(() => false);
    }
    if (req.method === 'POST') return res.status(ok ? 200 : 400).json({ unsubscribed: ok });
    res.set('Content-Type', 'text/html; charset=utf-8');
    return res.status(ok ? 200 : 400).send(weeklyEmailService.unsubscribePage(ok));
  };
  app.get(['/email/unsubscribe', '/api/email/unsubscribe'], publicLimiter, unsubscribeHandler);
  // Buttons in emails already sent.
  app.get(['/open/week', '/api/open/week'], publicLimiter, (req, res) => res.redirect(302, require('./services/emailShell').openLink('week')));
  app.post(['/email/unsubscribe', '/api/email/unsubscribe'], publicLimiter, unsubscribeHandler);

  registerDailyHoroscopeRoutes(app, buildHoroscopeDeps({
    verifyAuthenticatedRequest,
    requireService,
    perUserLimiter: apiLimiter,
  }));

  // Public app config (flags, paywall copy, maintenance) and published content; src/admin/public.js.
  registerPublicControlRoutes(app, { limiter: publicLimiter });

  // The Control Center API. Every route inside requires an admin Google sign-in; see
  // src/admin/auth.js. /api/admin is the path Firebase Hosting forwards from the dashboard.
  app.use(['/admin', '/api/admin'], createAdminRouter());

  // Unknown routes and malformed JSON get JSON errors, not Express's HTML pages.
  app.use((req, res) => res.status(404).json({ error: 'Not found' }));
  // eslint-disable-next-line no-unused-vars
  app.use((err, req, res, next) => {
    if (err?.type === 'entity.too.large') return res.status(413).json({ error: 'Request body too large' });
    if (err?.type === 'entity.parse.failed') return res.status(400).json({ error: 'Malformed JSON body' });
    console.error('Unhandled API error:', err?.message);
    res.locals.telemetryError = `Unhandled: ${err?.message || 'error'}`;
    return res.status(500).json({ error: 'Internal error' });
  });

  return app;
}

/** Dependencies for the shared daily-horoscope routes and scheduled jobs. */
function buildHoroscopeDeps(extra = {}) {
  return {
    db: getFirestore(),
    fetchProkeralaJson: astrologyService.fetchProkeralaJson,
    generateOracleResponse: aiService.generateOracleResponse,
    hasServiceKey,
    ...extra,
  };
}

module.exports = {
  createApp,
  buildHoroscopeDeps,
  consumeDailyQuota,
  safeEqual,
  cleanText,
  REPORT_PREVIEWS_PER_DAY,
};
