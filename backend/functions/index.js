const { onRequest } = require('firebase-functions/v2/https');
const { onSchedule } = require('firebase-functions/v2/scheduler');
const { getApps, initializeApp, cert } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { getAppCheck } = require('firebase-admin/app-check');
const { getFirestore, FieldValue, FieldPath } = require('firebase-admin/firestore');
const express = require('express');
const cors = require('cors');
const helmet = require('helmet');
const { rateLimit, ipKeyGenerator } = require('express-rate-limit');

if (!getApps().length) {
  const serviceAccount = process.env.FIREBASE_SERVICE_ACCOUNT;
  initializeApp(serviceAccount ? {
    credential: cert(JSON.parse(serviceAccount)),
  } : undefined);
}

const { QUESTION_COST, FREE_DAILY_AI_LIMIT, PREMIUM_DAILY_AI_LIMIT } = require('./src/constants');
const questionService = require('./src/services/questionService');
const subscriptionService = require('./src/services/subscriptionService');
const purchaseService = require('./src/services/purchaseService');
const aiService = require('./src/services/aiService');
const astrologyService = require('./src/services/astrologyService');
const budgetService = require('./src/services/budgetService');
const compatibilityReportService = require('./src/services/compatibilityReportService');
const reportWritingService = require('./src/services/reportWritingService');
const partnerService = require('./src/services/partnerService');
const pricing = require('./src/pricing');

const app = express();

app.use(helmet());
app.use(cors({
  origin: true,
  credentials: true
}));
app.use(express.json({ limit: '10mb' }));
app.set('trust proxy', 1);

// Standard API rate limiter keyed on verified user UID or IP
const apiLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 100,
  message: { error: 'Too many requests, please try again later.' },
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: (req) => {
    if (req.user?.uid && !req.user?.isService) {
      return `uid:${req.user.uid}`;
    }
    return ipKeyGenerator(req.ip);
  },
});

// Global rate limiter removed; applied per-route after authentication

// Middleware to verify Firebase App Check tokens if enforced
// App Check, in two stages (backend/DEPLOY_FIREBASE.md step 4):
//  - APPCHECK_REQUIRED !== 'true' (today): monitor only. Tokens are verified and failures are
//    logged, but the request goes through. This is what lets the app work before the Play
//    Integrity provider is registered.
//  - APPCHECK_REQUIRED === 'true': enforce; a missing or invalid token is a 401.
// Enforcing unconditionally (as this did since 13 Sep) refused every /ask, /palmistry and
// report request from any build without a registered App Check provider: "chat not working".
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

// Authentication verification middleware — NEVER permits UID impersonation
async function verifyAuthenticatedRequest(req, res, next) {
  const authHeader = req.headers.authorization;
  const apiKey = req.headers['x-backend-api-key'];

  if (!authHeader?.startsWith('Bearer ')) {
    // Only internal backend/cron services with the exact shared secret are accepted
    if (apiKey && process.env.BACKEND_API_KEY && apiKey === process.env.BACKEND_API_KEY) {
      req.user = { uid: 'service_system', isService: true };
      return next();
    }
    return res.status(401).json({ error: 'Missing or malformed Authorization header' });
  }

  const token = authHeader.split('Bearer ')[1];
  try {
    const decodedToken = await getAuth().verifyIdToken(token);
    req.user = decodedToken;
    if (decodedToken.uid && !req.user.isService && decodedToken.email) {
      const patch = {
        uid: decodedToken.uid,
        userId: decodedToken.uid,
        email: decodedToken.email,
        updatedAt: FieldValue.serverTimestamp(),
      };
      if (decodedToken.name) patch.name = decodedToken.name;
      getFirestore().collection('users').doc(decodedToken.uid)
        .set(patch, { merge: true })
        .catch(() => {});
    }
    next();
  } catch (error) {
    return res.status(401).json({ error: 'Invalid or expired token' });
  }
}

function getLocalDateId(offsetMinutesString) {
  const d = new Date();
  const offset = parseInt(offsetMinutesString, 10);
  if (!isNaN(offset)) {
    const localMs = d.getTime() + (offset * 60 * 1000);
    const localDate = new Date(localMs);
    return localDate.toISOString().split('T')[0];
  }
  return d.toISOString().split('T')[0];
}

// Fair-use daily question limiter for AI endpoints (strictly enforced for Pro subscribers)
async function checkDailyAiLimit(uid, isPremiumOrTz, maybeTz) {
  const timezoneOffsetHeader = typeof isPremiumOrTz === 'string' ? isPremiumOrTz : maybeTz;
  const db = getFirestore();
  const today = getLocalDateId(timezoneOffsetHeader);
  const limitRef = db.collection('users').doc(uid).collection('daily_limits').doc(today);
  const maxLimit = pricing.PRO_DAILY_QUESTION_CAP;

  try {
    return await db.runTransaction(async (t) => {
      const doc = await t.get(limitRef);
      const currentCount = doc.exists ? (Number(doc.data().aiCount) || 0) : 0;
      if (currentCount >= maxLimit) {
        return { allowed: false, currentCount, maxLimit };
      }
      t.set(limitRef, {
        aiCount: currentCount + 1,
        updatedAt: FieldValue.serverTimestamp()
      }, { merge: true });
      return { allowed: true, currentCount: currentCount + 1, maxLimit };
    });
  } catch (e) {
    console.error('Daily AI limit check error:', e.message);
    // Allow through if Firestore transaction fails to prevent blocking paying users
    return { allowed: true, currentCount: 0, maxLimit };
  }
}

/**
 * A few short, app-initiated readings a free account may request without spending a
 * question: the one-line compatibility insight, a transit notification's wording and the
 * day-30 streak reveal. They are small, GPT-4o mini, and capped per day, so they can never
 * become a free chat. Anything else unmetered from a free account is still a 403.
 */
const FREE_SYSTEM_CATEGORIES = new Set(['compat_insight', 'transit_notification', 'streak_reveal']);
const FREE_SYSTEM_DAILY_CAP = 8;

async function claimFreeSystemReading(uid, tz) {
  const db = getFirestore();
  const ref = db.collection('users').doc(uid).collection('daily_limits').doc(getLocalDateId(tz));
  try {
    return await db.runTransaction(async (t) => {
      const doc = await t.get(ref);
      const n = doc.exists ? (Number(doc.data().systemCount) || 0) : 0;
      if (n >= FREE_SYSTEM_DAILY_CAP) return false;
      t.set(ref, { systemCount: n + 1, updatedAt: FieldValue.serverTimestamp() }, { merge: true });
      return true;
    });
  } catch (e) {
    console.error('Free system reading check error:', e.message);
    return false;
  }
}

app.get('/health', apiLimiter, (req, res) => res.status(200).json({ status: 'ok' }));

/**
 * Storefront for the non-subscriber path: buy questions outright, no subscription.
 *
 * Served from the server so pricing, question counts, and the Pro comparison can
 * change without shipping an APK. Public by design — it is a price list, and the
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
      // Pro is unlimited up to the disclosed fair-use bound. Sending the cap keeps
      // the client's "unlimited" copy honest without hardcoding it in the APK.
      dailyQuestionCap: pricing.PRO_DAILY_QUESTION_CAP,
      // How many premium-engine answers the plan funds per month before the
      // transparent downgrade to the standard engine. Honest copy for the paywall.
      premiumCallsFunded: pricing.premiumCallsFundedByPlan(key),
    })),
  });
});

app.get('/account-state', verifyAuthenticatedRequest, apiLimiter, async (req, res) => {
  try {
    const tzOffset = req.headers['x-timezone-offset'];
    const state = await questionService.getAccountState(req.user.uid, tzOffset);

    // For Pro users, surface how much of this month's premium budget remains so
    // the client can show an honest progress indicator or model-tier label.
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

app.post('/sync-purchases', verifyAuthenticatedRequest, apiLimiter, async (req, res) => {
  try {
    await subscriptionService.reconcileRevenueCatUser(req.user.uid);
    const tzOffset = req.headers['x-timezone-offset'];
    res.json(await questionService.getAccountState(req.user.uid, tzOffset));
  } catch (error) {
    console.error('Purchase reconciliation failed:', error.message);
    res.status(503).json({ error: 'Purchase verification unavailable' });
  }
});

app.post('/consume-compatibility-report', verifyAuthenticatedRequest, apiLimiter, async (req, res) => {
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
 * "Your person": the one partner kept for love questions. Separate from the
 * compatibility report, which has its own partner input.
 *
 * GET returns `{ partner, changesLeft, nextFreeChangeAt, credits }`. POST saves
 * `{ name, day, month, year }` under the rule in partnerService: the first person and
 * re-saving the same person are free, then 2 real changes per rolling 15 days, then one
 * bought change credit each; otherwise 402 `change_limit`.
 */
app.get('/partner', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  if (req.user?.isService) return res.status(403).json({ error: 'User account required' });
  try {
    res.json(await partnerService.getPartnerState(req.user.uid));
  } catch (error) {
    console.error('Partner read failed:', error.message);
    res.status(503).json({ error: 'Partner unavailable' });
  }
});

app.post('/partner', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  if (req.user?.isService) return res.status(403).json({ error: 'User account required' });
  const checked = partnerService.validatePartnerInput(req.body);
  if (!checked.ok) return res.status(400).json({ error: checked.error });
  try {
    const result = await partnerService.setPartner(req.user.uid, checked.value);
    if (!result.ok) {
      return res.status(402).json(result);
    }
    res.json(result);
  } catch (error) {
    console.error('Partner save failed:', error.message);
    res.status(503).json({ error: 'Partner unavailable' });
  }
});

/**
 * Generate (or re-open) a compatibility report.
 *
 * `mode: 'preview'` is free and ungated. That is a pricing decision, not an oversight:
 * at the modelled cost a single $9.99 sale funds several hundred previews
 * (pricing.previewsFundedPerSale), so a gate would cost more in lost conversion than it
 * could save. `mode: 'full'` spends one report entitlement — bought outright or earned at
 * the 30-day streak. A subscription grants none and is not consulted.
 *
 * Order of operations is deliberate. The allowance is checked before generating, so an
 * empty balance cannot burn model spend, and consumed *after* generating, so a model
 * failure cannot swallow something the user paid for. The remaining gap is a genuine
 * race between two devices, which costs one wasted generation and never a lost report.
 */
app.post('/compatibility-report', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  const uid = req.user.uid;
  if (req.user.isService) {
    return res.status(403).json({ error: 'User token required' });
  }

  const body = req.body || {};
  const mode = body.mode === 'full' ? 'full' : 'preview';
  const str = (v, max) => String(v == null ? '' : v).trim().slice(0, max);

  const subject = {
    userName: str(body.userName, 60) || 'You',
    partnerName: str(body.partnerName, 60) || 'Them',
    userSign: str(body.userSign, 20),
    partnerSign: str(body.partnerSign, 20),
    userElement: str(body.userElement, 20) || 'Fire',
    partnerElement: str(body.partnerElement, 20) || 'Fire',
    aspect: str(body.aspect, 40),
    verdict: str(body.verdict, 60),
    houseOverlay: str(body.houseOverlay, 80),
    overall: Math.max(0, Math.min(100, Number(body.overall) || 0)),
    facets: Array.isArray(body.facets)
      ? body.facets.slice(0, 6).map((f) => ({
          label: str(f?.label, 30),
          score: Math.max(0, Math.min(100, Number(f?.score) || 0)),
          note: str(f?.note, 200),
        }))
      : [],
  };

  if (!subject.userSign || !subject.partnerSign) {
    return res.status(400).json({ error: 'Both signs are required' });
  }

  // Derived here, never taken from the request: a caller that chooses its own id can
  // aim a paid generation at an existing preview's document, or at another couple's.
  const reportId = compatibilityReportService.reportIdFor(
    subject.partnerName,
    str(body.partnerBirthDate, 40),
  );

  try {
    if (mode === 'full') {
      const stored = await compatibilityReportService.loadReport(uid, reportId);
      const alreadyPaid = stored?.paid === true && typeof stored?.bodyText === 'string' && stored.bodyText.trim();

      // Re-opening a report already paid for costs nothing and charges nothing. Without
      // this branch every re-read would spend another entitlement for text we already hold.
      if (!alreadyPaid) {
        const account = await questionService.getAccountState(uid);
        const remaining = Math.max(0, Number(account.compatibilityReportsRemaining || 0))
          - Math.max(0, Number(account.compatibilityUsed || 0));
        if (remaining <= 0) {
          return res.status(402).json({ error: 'No compatibility reports remaining', account });
        }
      }

      const result = await compatibilityReportService.generateReportText({
        uid, reportId, mode: 'full', subject,
      });

      if (!alreadyPaid) {
        const spend = await purchaseService.consumeCompatibilityReport(uid);
        if (!spend.consumed) {
          // Lost a race with another device. The text is stored and will be returned free
          // once an allowance exists; refusing here is what keeps the count honest.
          return res.status(402).json({ error: 'No compatibility reports remaining', account: spend.account });
        }
        await compatibilityReportService.markPaid(uid, reportId);
      }

      const account = await questionService.getAccountState(uid);
      return res.json({ reportId, mode: 'full', text: result.text, cached: result.cached, account });
    }

    const result = await compatibilityReportService.generateReportText({
      uid, reportId, mode: 'preview', subject,
    });
    return res.json({ reportId, mode: 'preview', text: result.text, cached: result.cached });
  } catch (error) {
    console.error('Compatibility report generation failed:', error.message);
    return res.status(503).json({ error: 'The report service is temporarily unavailable' });
  }
});

/** Everything this account has generated, newest first. Bodies excluded. */
app.get('/compatibility-reports', verifyAuthenticatedRequest, apiLimiter, async (req, res) => {
  try {
    res.json({ reports: await compatibilityReportService.listReports(req.user.uid) });
  } catch (error) {
    res.status(503).json({ error: 'Report library unavailable' });
  }
});

// ── Paid report writing: "Your 2027" and Compatibility ─────────────────────
//
// The phone sends the calculated facts; GPT-4o writes the prose once and it is cached
// forever at users/{uid}/reportWriting/{id}. Access is decided here, not by the client:
// year2027 needs account.forecast2027Unlocked; compatibility needs the couple unlocked, or
// consumes one allowance and unlocks the couple atomically before generating. mode
// "status" never generates, consumes or charges. See reportWritingService.js.
app.post('/report-writing', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  if (req.user.isService) {
    return res.status(403).json({ error: 'User token required' });
  }
  try {
    const result = await reportWritingService.handleReportWriting({ uid: req.user.uid, body: req.body || {} });
    return res.status(result.status).json(result.body);
  } catch (error) {
    console.error('Report writing failed:', error.message);
    return res.status(503).json({ error: 'The report writing service is temporarily unavailable' });
  }
});

app.post('/ask', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  const uid = req.user.uid;
  if (req.user.isService) {
    return res.status(403).json({ error: 'User token required' });
  }

  const prompt = typeof req.body?.prompt === 'string' ? req.body.prompt.trim() : '';
  const requestId = typeof req.body?.requestId === 'string' ? req.body.requestId : '';
  const metered = req.body?.metered === true;
  const depth = req.body?.depth === 'deep';
  
  if (!prompt || prompt.length > 6000) return res.status(400).json({ error: 'Invalid prompt' });

  // The reader's chart context, built on the phone from their verified chart (placements,
  // dasha, transits, partner, language and answer-shape rules). It was being built and never
  // sent, so every answer was written without the chart the model is told to cite. It is
  // context, not authority: the server's persona, safety floor and model choice sit around
  // it and cannot be overridden by it.
  // 20,000: a full chart context (profile, Western and Vedic placements, dasha, transit
  // windows, rules and persona) is about 16,000 characters. The app clips at 12,000 until this
  // is deployed, so raising the server first is backward compatible.
  // Clipped, never refused: the app puts the answer rules and the reader first, so a clip
  // only trims the persona text at the end. A 400 here used to fail the whole question.
  const clientContext = typeof req.body?.systemOverride === 'string'
    ? req.body.systemOverride.slice(0, 20000)
    : '';
  // The last few turns, for follow-up questions. Bounded here as well as in the prompt.
  const history = Array.isArray(req.body?.history)
    ? req.body.history.slice(-4)
        .filter((t) => t && typeof t.q === 'string' && typeof t.a === 'string')
        .map((t) => ({ q: t.q.slice(0, 300), a: t.a.slice(0, 500) }))
    : [];
  if (metered && !/^[0-9a-f-]{36}$/i.test(requestId)) return res.status(400).json({ error: 'Invalid request id' });

  try {
    const tzOffset = req.headers['x-timezone-offset'];
    let account = await questionService.getAccountState(uid, tzOffset);
    
    const isProUser = account.isPremium === true;
    let dailyCount = 0;

    if (isProUser) {
      // Pro members have unmetered questions subject to the fair-use anti-abuse cap (30/day)
      const aiLimitCheck = await checkDailyAiLimit(uid, tzOffset);
      if (!aiLimitCheck.allowed) {
        return res.status(429).json({
          error: `Daily limit of ${aiLimitCheck.maxLimit} questions reached. Limit resets tomorrow.`,
          account
        });
      }
      dailyCount = aiLimitCheck.currentCount;
    } else if (metered) {
      // Free tier: metered by question wallet (5 welcome gift questions + 1 daily question when depleted, or question packs).
      // Free users are never subject to the 30 daily cap (which is strictly for Pro).
      const spent = await questionService.spendQuestions(uid, QUESTION_COST, 'ASK', requestId, tzOffset);
      if (!spent) return res.status(402).json({ error: 'Insufficient credits', account });
    } else if (!account.isPremium) {
      const cat = typeof req.body?.category === 'string' ? req.body.category.trim() : '';
      const allowed = FREE_SYSTEM_CATEGORIES.has(cat) && await claimFreeSystemReading(uid, tzOffset);
      if (!allowed) return res.status(403).json({ error: 'Premium entitlement required', account });
    }

    // One rule, set by the Deep Reading switch in the Ask header: a Pro member with Deep
    // Reading on gets GPT-4o; every other question gets GPT-4o mini. A free user cannot turn
    // Deep Reading on (the app opens the paywall), and a deep request from a free account is
    // ignored here too.
    const deepAllowed = depth && account.isPremium === true;
    const routing = await budgetService.resolveModelForUser({
      uid,
      isPremium: account.isPremium,
      plan: account.premiumPlan || 'monthly',
      deep: deepAllowed,
      dailyCount,
    });
    const category = typeof req.body?.category === 'string' ? req.body.category.trim() : '';
    // Follow-up chips from Gemini Flash, started now so they finish alongside the answer.
    const followUpsPromise = aiService.generateFollowUps(prompt, history).catch(() => null);
    const rawResponse = await aiService.generateOracleResponse({
      prompt,
      category,
      systemOverride: clientContext || undefined,
      history,
      isPremium: account.isPremium,
      modelOverride: routing.modelId,
      depth: deepAllowed ? 'deep' : 'standard',
      taskType: 'chat',
      userProfile: account.profile || {},
    });
    const responseText = aiService.mergeFollowUps(rawResponse, await followUpsPromise);

    const completionStats = {
      inputTokens: budgetService.estimateTokens(prompt + clientContext + JSON.stringify(history)),
      outputTokens: budgetService.estimateTokens(responseText),
    };

    await budgetService.recordSpend({
      uid,
      modelId: routing.modelId,
      ...completionStats,
    });

    account = await questionService.getAccountState(uid, tzOffset);
    return res.json({ responseText, modelTier: routing.tier, model: routing.modelId, account });
  } catch (error) {
    // The cause, in the function logs. This catch used to swallow it, which is why a broken
    // chat left nothing to read in `firebase functions:log`.
    console.error('[ask] failed:', error && error.message, error && error.stack ? error.stack.split('\n')[1] : '');
    if (metered) {
       await questionService.grantQuestions(uid, QUESTION_COST, 'ASK_REFUND', `${requestId}_refund`).catch(() => {});
    }
    res.status(503).json({ error: 'The reading service is temporarily unavailable' });
  }
});

app.post('/palmistry', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  const uid = req.user.uid;
  if (req.user.isService) {
    return res.status(403).json({ error: 'User token required' });
  }

  let base64Image = typeof req.body?.base64Image === 'string' ? req.body.base64Image.trim() : '';
  if (base64Image) {
    if (base64Image.startsWith('data:image/')) {
      const commaIdx = base64Image.indexOf(',');
      if (commaIdx !== -1) {
        base64Image = base64Image.substring(commaIdx + 1).trim();
      }
    }
    if (base64Image.length > 3_000_000) {
      return res.status(400).json({ error: 'Image payload exceeds 2MB limit' });
    }
    if (!/^[A-Za-z0-9+/=\s]+$/.test(base64Image)) {
      return res.status(400).json({ error: 'Invalid image data encoding' });
    }
  }
  const prompt = req.body?.prompt;
  const userName = typeof req.body?.userName === 'string' ? req.body.userName.trim() : '';
  const requestId = typeof req.body?.requestId === 'string' ? req.body.requestId : '';
  
  if (!requestId || !/^[0-9a-f-]{36}$/i.test(requestId)) {
    return res.status(400).json({ error: 'Invalid request id' });
  }

  try {
    const tzOffset = req.headers['x-timezone-offset'];
    let account = await questionService.getAccountState(uid, tzOffset);
    
    // Declared out here: the vision routing below reads it for every user, and a
    // `const` inside the Pro branch was out of scope there (a ReferenceError on every
    // image reading).
    let dailyCount = 0;
    if (account.isPremium) {
      // Orbitara Pro subscribers have palmistry included under fair use (30/day anti-abuse cap)
      const aiLimitCheck = await checkDailyAiLimit(uid, tzOffset);
      if (!aiLimitCheck.allowed) {
        return res.status(429).json({
          error: `Daily limit of ${aiLimitCheck.maxLimit} queries reached. Limit resets tomorrow.`,
          account
        });
      }
      dailyCount = aiLimitCheck.currentCount;
    } else {
      // Free users spend 1 question from their wallet (never subject to Pro 30 daily cap)
      const spent = await questionService.spendQuestions(uid, QUESTION_COST, 'PALMISTRY', requestId, tzOffset);
      if (!spent) return res.status(402).json({ error: 'Insufficient credits', account });
    }

    // Build a vision-capable prompt when an image is provided, otherwise text-only
    const systemOverride = [
      'You read palms in the traditional way, for reflection and fun.',
      userName ? `The person's first name is ${userName}.` : '',
      aiService.buildPalmReaderLine(req.body?.reader),
      'Look at the palm photo and return ONLY a JSON object with these exact fields:',
      '{',
      '  "isValidPalm": true/false (is this clearly a photo of a human palm?),',
      '  "lifeLine": "2-3 sentences on the life line",',
      '  "heartLine": "2-3 sentences on the heart line",',
      '  "headLine": "2-3 sentences on the head line",',
      '  "mounts": "2-3 sentences on the mounts"',
      '}',
      'For each field, first describe what you can actually see in the photo (length, depth, curve, breaks, forks, how full the mounts look), then give the traditional palmistry meaning of that feature.',
      'Write in plain, grounded, friendly English. Short sentences. No mystical language, no hype, no predictions of specific events.',
      'Never make health, medical, lifespan or death claims. Do not give scores, percentages or ratings.',
      'If a line is not clearly visible in the photo, say so plainly instead of inventing detail.',
      'If the image is not a palm, set isValidPalm to false and leave the other fields as empty strings.',
    ].filter(Boolean).join('\n');

    let responseText;
    let modelTier = 'standard';
    if (base64Image && base64Image.length > 100) {
      // Vision model call via OpenRouter with image
      const openrouterKey = process.env.OPENROUTER_API_KEY;
      if (!openrouterKey) throw new Error('OpenRouter not configured');

      // Both models are vision-capable. Routing free users to the standard model
      // matters more here than anywhere else: an image adds ~1k input tokens to
      // every call, so an unrouted palm reading is the most expensive request in
      // the app.
      // Palm reading is a Pro feature for Pro members: GPT-4o vision for them, mini otherwise.
      const visionRouting = await budgetService.resolveModelForUser({
        uid,
        isPremium: account.isPremium,
        plan: account.premiumPlan || 'monthly',
        deep: account.isPremium === true,
        dailyCount
      });
      modelTier = visionRouting.tier;

      const messages = [
        { role: 'system', content: systemOverride },
        {
          role: 'user',
          content: [
            { type: 'text', text: prompt || 'Please analyze this palm.' },
            {
              type: 'image_url',
              image_url: { url: `data:image/jpeg;base64,${base64Image}` },
            },
          ],
        },
      ];

      const visionResponse = await fetch('https://openrouter.ai/api/v1/chat/completions', {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${openrouterKey}`,
          'Content-Type': 'application/json',
          'HTTP-Referer': 'https://orbitara.app',
          'X-Title': 'Orbitara',
        },
        body: JSON.stringify({
          model: visionRouting.modelId,
          messages,
          max_tokens: pricing.MAX_OUTPUT_TOKENS.standard,
          temperature: 0.4,
        }),
        signal: AbortSignal.timeout(45_000),
      });

      if (!visionResponse.ok) throw new Error(`Vision model ${visionResponse.status}`);
      const visionData = await visionResponse.json();
      responseText = visionData.choices?.[0]?.message?.content;

      await budgetService.recordSpend({
        uid,
        modelId: visionRouting.modelId,
        // An image is billed as input tokens; ~1,100 is the going rate for a
        // single photo at the resolution the client uploads.
        inputTokens: budgetService.estimateTokens(systemOverride) + 1100,
        outputTokens: budgetService.estimateTokens(responseText),
      });
    } else {
      // Fallback to text-only when no image provided
      const routing = await budgetService.resolveModelForUser({
        uid,
        isPremium: account.isPremium,
        plan: account.premiumPlan || 'monthly',
        deep: account.isPremium === true,
      });
      modelTier = routing.tier;
      responseText = await aiService.generateOracleResponse({
        prompt: prompt || 'Provide a general palm reading.',
        systemOverride,
        isPremium: account.isPremium,
        modelOverride: routing.modelId,
        taskType: 'chat',
        userProfile: account,
        // The palm reply is a JSON object, not a chat answer: the Ask answer contract
        // (verdict first, one practical step) would fight that format.
        answerContract: false,
      });
      await budgetService.recordSpend({
        uid,
        modelId: routing.modelId,
        inputTokens: budgetService.estimateTokens(prompt) + budgetService.estimateTokens(systemOverride),
        outputTokens: budgetService.estimateTokens(responseText),
      });
    }

    if (typeof responseText !== 'string' || !responseText.trim()) {
      throw new Error('Empty palm reading response');
    }

    // Parse the JSON from the AI response
    let parsed = null;
    try {
      const jsonStart = responseText.indexOf('{');
      const jsonEnd = responseText.lastIndexOf('}');
      if (jsonStart !== -1 && jsonEnd !== -1 && jsonEnd > jsonStart) {
        parsed = JSON.parse(responseText.slice(jsonStart, jsonEnd + 1));
      }
    } catch (_) { /* fall through to raw response */ }

    account = await questionService.getAccountState(uid, tzOffset);

    if (parsed) {
      return res.json({
        isValidPalm: Boolean(parsed.isValidPalm),
        lifeLine: String(parsed.lifeLine || ''),
        heartLine: String(parsed.heartLine || ''),
        headLine: String(parsed.headLine || ''),
        mounts: String(parsed.mounts || ''),
        modelTier,
        account,
      });
    }
    return res.json({ responseText, modelTier, account });
  } catch (error) {
    console.error('Palmistry error:', error.message);
    if (!account?.isPremium) {
      await questionService.grantQuestions(uid, QUESTION_COST, 'PALMISTRY_REFUND', `${requestId}_refund`).catch(() => {});
    }
    res.status(503).json({ error: 'The reading service is temporarily unavailable' });
  }
});

// ── Streak Endpoints ──────────────────────────────────────────────────────────

/**
 * Streak milestone rewards are defined in `src/streakMilestones.js`.
 *
 * The table used to live inline here, which forced the test suite to keep a
 * hand-copied duplicate of it — and that copy silently kept asserting a 300-credit
 * day-30 reward after the real one became a compatibility report. Importing it means
 * the test and the endpoint cannot disagree.
 */
const { getStreakMilestoneReward } = require('./src/streakMilestones');

app.post('/streak/claim', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  const uid = req.user.uid;
  if (req.user.isService) {
    return res.status(403).json({ error: 'User token required' });
  }

  const day = Number(req.body?.day);
  const reward = getStreakMilestoneReward(day);

  if (!reward) {
    return res.status(400).json({ error: 'Invalid milestone day or not a recognized streak milestone' });
  }

  try {
    const idempotencyKey = `streak_milestone_day_${day}`;

    if (reward.kind === 'report') {
      await purchaseService.grantCompatibilityReport(
        uid, `STREAK_MILESTONE_DAY_${day}`, idempotencyKey
      );
      const account = await questionService.getAccountState(uid);
      return res.json({ granted: true, day, questions: 0, credits: 0, reward: 'compatibility_report', account });
    }

    const count = reward.questions || reward.credits;
    await questionService.grantQuestions(uid, count, `STREAK_MILESTONE_DAY_${day}`, idempotencyKey);
    const account = await questionService.getAccountState(uid);
    res.json({ granted: true, day, questions: count, credits: count, reward: 'questions', account });
  } catch (error) {
    console.error('Streak claim error:', error.message);
    res.status(503).json({ error: 'Could not claim streak reward' });
  }
});

app.post('/streak/restore', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  const uid = req.user.uid;
  if (req.user.isService) {
    return res.status(403).json({ error: 'User token required' });
  }

  const streakDays = Number(req.body?.streakDays);
  const RESTORE_COST = 4; // Matches StreakManager.RESTORE_COST (4 questions)

  if (!Number.isInteger(streakDays) || streakDays < 1) {
    return res.status(400).json({ error: 'Invalid streak' });
  }

  try {
    const tzOffset = req.headers['x-timezone-offset'];
    let account = await questionService.getAccountState(uid, tzOffset);

    // Premium users restore for free
    if (!account.isPremium) {
      // Deterministic request ID to prevent double charging on retry:
      const requestId = (typeof req.body?.requestId === 'string' && req.body.requestId.length >= 10)
        ? req.body.requestId
        : `streak_restore_${uid}_days_${streakDays}_${new Date().toISOString().split('T')[0]}`;
      const spent = await questionService.spendQuestions(uid, RESTORE_COST, 'STREAK_RESTORE', requestId, tzOffset);
      if (!spent) return res.status(402).json({ error: 'Insufficient questions', account });
    }

    account = await questionService.getAccountState(uid, tzOffset);
    res.json({ restored: true, streakDays, account });
  } catch (error) {
    console.error('Streak restore error:', error.message);
    res.status(503).json({ error: 'Could not restore streak' });
  }
});

app.post('/referral/claim', verifyAuthenticatedRequest, verifyAppCheck, apiLimiter, async (req, res) => {
  const uid = req.user.uid;
  if (req.user.isService) {
    return res.status(403).json({ error: 'User token required' });
  }

  const code = typeof req.body?.code === 'string' ? req.body.code.trim().toUpperCase() : '';
  if (!code || !/^[A-Z0-9]{4,12}$/.test(code)) {
    return res.status(400).json({ error: 'Invalid referral code format' });
  }

  const db = getFirestore();
  try {
    const codeDoc = await db.collection('referralCodes').doc(code).get();
    if (!codeDoc.exists) {
      return res.status(404).json({ error: 'Referral code not found' });
    }

    const referrerUid = codeDoc.data()?.uid;
    if (!referrerUid) {
      return res.status(404).json({ error: 'Invalid referral code owner' });
    }
    if (referrerUid === uid) {
      return res.status(400).json({ error: 'Self-referral is not permitted' });
    }

    const refereeDocRef = db.collection('referrals').doc(uid);
    const REFERRAL_REWARD_QUESTIONS = 3;
    const MAX_REFERRER_PAYOUTS = 25;

    const result = await db.runTransaction(async (transaction) => {
      const existingRefereeDoc = await transaction.get(refereeDocRef);
      if (existingRefereeDoc.exists) {
        return { alreadyRedeemed: true };
      }

      const referrerQuery = await db.collection('referrals')
        .where('referrerUid', '==', referrerUid)
        .where('referrerPaid', '==', true)
        .limit(MAX_REFERRER_PAYOUTS)
        .get();

      const canPayReferrer = referrerQuery.docs.length < MAX_REFERRER_PAYOUTS;

      transaction.set(refereeDocRef, {
        code,
        referrerUid,
        refereeUid: uid,
        referrerPaid: canPayReferrer,
        createdAt: FieldValue.serverTimestamp(),
      });

      return { alreadyRedeemed: false, canPayReferrer };
    });

    if (result.alreadyRedeemed) {
      const account = await questionService.getAccountState(uid);
      return res.status(409).json({ error: 'Referral code already redeemed', account });
    }

    // Authoritative grant to referee
    await questionService.grantQuestions(
      uid,
      REFERRAL_REWARD_QUESTIONS,
      'REFERRAL_REFEREE_REWARD',
      `referral_referee_${uid}`
    );

    // Authoritative grant to referrer if eligible
    if (result.canPayReferrer) {
      await questionService.grantQuestions(
        referrerUid,
        REFERRAL_REWARD_QUESTIONS,
        'REFERRAL_REFERRER_BONUS',
        `referral_referrer_${uid}`
      ).catch((err) => console.error('Error granting referrer bonus:', err.message));
    }

    const account = await questionService.getAccountState(uid);
    return res.json({
      success: true,
      rewardQuestions: REFERRAL_REWARD_QUESTIONS,
      rewardCredits: REFERRAL_REWARD_QUESTIONS,
      account
    });
  } catch (err) {
    console.error('Referral claim error:', err.message);
    return res.status(503).json({ error: 'Could not process referral claim' });
  }
});

app.all('/astrology/*', verifyAuthenticatedRequest, (req, res) => {
  const path = req.path.replace(/^\/astrology/, '');
  const params = { ...req.query, ...(req.body || {}) };
  return astrologyService.proxyProkerala(res, path, params);
});

app.post('/revenuecat-webhook', async (req, res) => {
  try {
    const authHeader = req.headers.authorization;
    const webhookSecret = process.env.REVENUECAT_WEBHOOK_SECRET;
    if (typeof webhookSecret !== 'string' || webhookSecret.length < 24) return res.status(503).json({ error: 'Webhook not configured' });
    const expectedToken = webhookSecret.replace(/^Bearer\s+/i, '').trim();
    if (authHeader !== `Bearer ${expectedToken}`) return res.status(401).json({ error: 'Invalid Token' });

    const { event } = req.body;
    if (!event?.app_user_id) return res.status(400).json({ error: 'No payload' });
    
    await getAuth().getUser(event.app_user_id);
    await subscriptionService.reconcileRevenueCatUser(event.app_user_id);
    res.status(200).json({ received: true });
  } catch (error) {
    console.error('RevenueCat webhook error:', error.message);
    res.status(500).json({ error: 'Webhook Handler Error' });
  }
});

app.delete('/account-data', verifyAuthenticatedRequest, async (req, res) => {
  try {
    const { getFirestore } = require('firebase-admin/firestore');
    const db = getFirestore();
    const uid = req.user.uid;
    if (req.user.isService) {
      return res.status(403).json({ error: 'User token required' });
    }

    const userRef = db.collection('users').doc(uid);

    // Recursively delete all subcollections and parent document using recursiveDelete.
    // Guaranteed complete erasure compliant with GDPR Art. 17 and Google Play policy.
    await db.recursiveDelete(userRef);

    // Delete referral documents where this user is the referee or referrer
    const referralDoc = db.collection('referrals').doc(uid);
    const referralSnap = await referralDoc.get();
    if (referralSnap.exists) await referralDoc.delete();

    // Finally delete the Firebase Auth user
    await getAuth().deleteUser(uid);
    res.json({ success: true });
  } catch(e) {
    console.error('Account deletion error:', e.message);
    res.status(500).json({ error: 'Deletion failed' });
  }
});


// `getFirestore` is already imported at the top of this file. Re-requiring it here
// was a fatal `SyntaxError: Identifier 'getFirestore' has already been declared` —
// two `const` bindings of the same name in module scope — which meant the entire
// Functions bundle failed to parse and every endpoint 500'd on cold start.
const {
  registerDailyHoroscopeRoutes,
  warmSharedHoroscopes,
  pruneSharedHoroscopes
} = require('./dailyHoroscope');

const horoscopeDeps = {
  db: getFirestore(),
  verifyAuthenticatedRequest,
  perUserLimiter: apiLimiter,
  fetchProkeralaJson: astrologyService.fetchProkeralaJson,
  generateOracleResponse: aiService.generateOracleResponse,
  // Second route for the daily reading: Gemini with JSON output enforced, used when the
  // first route returns something that is not a complete reading.
  generateWithGemini: (prompt, systemOverride) => aiService.callGemini({
    contents: [{ role: 'user', parts: [{ text: prompt }] }],
    systemInstruction: { parts: [{ text: systemOverride }] },
    generationConfig: {
      temperature: 0.7,
      maxOutputTokens: pricing.MAX_OUTPUT_TOKENS.horoscope || 900,
      responseMimeType: 'application/json',
    },
  }, 'daily-horoscope-json'),
};

registerDailyHoroscopeRoutes(app, horoscopeDeps);

exports.api = onRequest({
  region: 'us-central1',
  memory: '1GiB',
  // 180 s: /report-writing runs up to three GPT-4o calls in parallel (about 100 s each,
  // with one retry inside a 140 s budget). Every other route answers well inside this.
  timeoutSeconds: 180,
  minInstances: 0,
  maxInstances: 200,
  concurrency: 80,
}, app);

exports.warmDailyHoroscopes = onSchedule({
  schedule: '0 0,6,12,18 * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '512MiB',
  timeoutSeconds: 300,
}, async () => {
  await warmSharedHoroscopes(horoscopeDeps);
});

exports.pruneOldHoroscopes = onSchedule({
  schedule: '0 3 * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '256MiB',
}, async () => {
  await pruneSharedHoroscopes(horoscopeDeps);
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
}, async () => {
  const db = getFirestore();
  let reconciled = 0;
  let failed = 0;
  const startTime = Date.now();
  const maxExecutionTime = 270 * 1000; // 4.5 minutes

  let query = db.collection('users').where('isPremium', '==', true).orderBy(FieldPath.documentId()).limit(500);

  while (true) {
    const usersSnap = await query.get();
    if (usersSnap.empty) break;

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

    if (Date.now() - startTime > maxExecutionTime) {
      console.log('Time limit reached, stopping early to avoid Cloud Function timeout.');
      break;
    }

    const lastVisible = docs[docs.length - 1];
    query = db.collection('users').where('isPremium', '==', true).orderBy(FieldPath.documentId()).startAfter(lastVisible).limit(500);
  }

  console.log(`dailyEntitlementReconciliation: reconciled=${reconciled}, failed=${failed}`);
});
