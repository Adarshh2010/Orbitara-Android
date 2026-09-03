const { onRequest } = require('firebase-functions/v2/https');
const { onSchedule } = require('firebase-functions/v2/scheduler');
const { getApps, initializeApp, cert } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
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

const { QUESTION_COST } = require('./src/constants');
const creditService = require('./src/services/creditService');
const subscriptionService = require('./src/services/subscriptionService');
const purchaseService = require('./src/services/purchaseService');
const aiService = require('./src/services/aiService');
const astrologyService = require('./src/services/astrologyService');
const adRewardService = require('./src/services/adRewardService');

const app = express();

app.use(helmet());
app.use(cors({
  origin: true,
  credentials: true
}));
app.use(express.json({ limit: '10mb' }));
app.set('trust proxy', 1);

const apiLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 100,
  message: { error: 'Too many requests, please try again later.' },
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: (req) => {
    const clientId = req.headers['x-client-id'];
    if (typeof clientId === 'string' && clientId.length > 0 && clientId.length <= 128) {
      return `cid:${clientId}`;
    }
    return ipKeyGenerator(req.ip);
  },
});

app.use('/', (req, res, next) => {
  if (req.path === '/admob-reward' || req.path === '/revenuecat-webhook') return next();
  return apiLimiter(req, res, next);
});

async function verifyAuthenticatedRequest(req, res, next) {
  const authHeader = req.headers.authorization;
  const apiKey = req.headers['x-backend-api-key'];

  if (!authHeader?.startsWith('Bearer ')) {
    if (apiKey && process.env.BACKEND_API_KEY && apiKey === process.env.BACKEND_API_KEY) {
      req.user = { uid: req.headers['x-client-id'] || 'service_client', isApiKey: true };
      return next();
    }
    return res.status(401).json({ error: 'Missing or malformed Authorization header' });
  }

  const token = authHeader.split('Bearer ')[1];
  try {
    const decodedToken = await getAuth().verifyIdToken(token);
    req.user = decodedToken;
    next();
  } catch (error) {
    if (apiKey && process.env.BACKEND_API_KEY && apiKey === process.env.BACKEND_API_KEY) {
      req.user = { uid: req.headers['x-client-id'] || 'service_client', isApiKey: true };
      return next();
    }
    return res.status(401).json({ error: 'Invalid or expired token' });
  }
}

app.get('/health', (req, res) => res.status(200).json({ status: 'ok' }));

app.get('/account-state', verifyAuthenticatedRequest, async (req, res) => {
  try {
    const state = await creditService.getAccountState(req.user.uid);
    res.json(state);
  } catch (error) {
    res.status(503).json({ error: 'Account state unavailable' });
  }
});

app.post('/sync-purchases', verifyAuthenticatedRequest, async (req, res) => {
  try {
    await subscriptionService.reconcileRevenueCatUser(req.user.uid);
    res.json(await creditService.getAccountState(req.user.uid));
  } catch (error) {
    console.error('Purchase reconciliation failed:', error.message);
    res.status(503).json({ error: 'Purchase verification unavailable' });
  }
});

app.post('/consume-compatibility-report', verifyAuthenticatedRequest, async (req, res) => {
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

app.post('/ask', verifyAuthenticatedRequest, async (req, res) => {
  const uid = req.user.uid;
  const prompt = typeof req.body?.prompt === 'string' ? req.body.prompt.trim() : '';
  const systemOverride = typeof req.body?.systemOverride === 'string' ? req.body.systemOverride.trim() : '';
  const requestId = typeof req.body?.requestId === 'string' ? req.body.requestId : '';
  const metered = req.body?.metered === true;
  const depth = req.body?.depth === 'deep';
  
  if (!prompt || prompt.length > 6000 || systemOverride.length > 12000) return res.status(400).json({ error: 'Invalid prompt' });
  if (metered && !/^[0-9a-f-]{36}$/i.test(requestId)) return res.status(400).json({ error: 'Invalid request id' });

  try {
    let account = await creditService.getAccountState(uid);
    
    if (metered) {
      const spent = await creditService.spendCredits(uid, QUESTION_COST, 'ASK', requestId);
      if (!spent) return res.status(402).json({ error: 'Insufficient credits', account });
    } else if (!account.isPremium) {
      return res.status(403).json({ error: 'Premium entitlement required', account });
    }

    const responseText = await aiService.generateOracleResponse({ 
      prompt, 
      systemOverride, 
      isPremium: account.isPremium,
      taskType: 'chat',
      userProfile: account 
    });
    
    account = await creditService.getAccountState(uid);
    return res.json({ responseText, account });
  } catch (error) {
    if (metered) {
       await creditService.grantCredits(uid, QUESTION_COST, 'ASK_REFUND', `${requestId}_refund`);
    }
    res.status(503).json({ error: 'The reading service is temporarily unavailable' });
  }
});

app.post('/palmistry', verifyAuthenticatedRequest, async (req, res) => {
  const uid = req.user.uid;
  const base64Image = req.body?.base64Image;
  const prompt = req.body?.prompt;
  const userName = typeof req.body?.userName === 'string' ? req.body.userName.trim() : '';
  const requestId = typeof req.body?.requestId === 'string' ? req.body.requestId : '';
  
  if (!requestId || !/^[0-9a-f-]{36}$/i.test(requestId)) {
    return res.status(400).json({ error: 'Invalid request id' });
  }

  try {
    let account = await creditService.getAccountState(uid);
    
    const spent = await creditService.spendCredits(uid, QUESTION_COST, 'PALMISTRY', requestId);
    if (!spent) return res.status(402).json({ error: 'Insufficient credits', account });

    // Build a vision-capable prompt when an image is provided, otherwise text-only
    const systemOverride = [
      'You are a master palmist performing a professional palm reading.',
      userName ? `The seeker\'s name is ${userName}.` : '',
      'Analyze the palm image and return ONLY a JSON object with these exact fields:',
      '{',
      '  "isValidPalm": true/false (is this actually a palm image?),',
      '  "healthScore": 0-99,',
      '  "loveScore": 0-99,',
      '  "wealthScore": 0-99,',
      '  "wisdomScore": 0-99,',
      '  "lifeLine": "2-3 sentences about the life line",',
      '  "heartLine": "2-3 sentences about the heart line",',
      '  "headLine": "2-3 sentences about the head line",',
      '  "mounts": "2-3 sentences about the mounts"',
      '}',
      'Be mystical but precise. If the image is not a palm, set isValidPalm to false and leave other fields empty.',
    ].filter(Boolean).join('\n');

    let responseText;
    if (base64Image && base64Image.length > 100) {
      // Vision model call via OpenRouter with image
      const openrouterKey = process.env.OPENROUTER_API_KEY;
      if (!openrouterKey) throw new Error('OpenRouter not configured');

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
          model: 'openai/gpt-4o',
          messages,
          max_tokens: 1500,
          temperature: 0.7,
        }),
        signal: AbortSignal.timeout(45_000),
      });

      if (!visionResponse.ok) throw new Error(`Vision model ${visionResponse.status}`);
      const visionData = await visionResponse.json();
      responseText = visionData.choices?.[0]?.message?.content;
    } else {
      // Fallback to text-only when no image provided
      responseText = await aiService.generateOracleResponse({
        prompt: prompt || 'Provide a general palm reading.',
        systemOverride,
        isPremium: account.isPremium,
        taskType: 'reading',
        userProfile: account,
      });
    }

    if (typeof responseText !== 'string' || !responseText.trim()) {
      throw new Error('Empty palm reading response');
    }

    // Parse the JSON from the AI response
    let parsed;
    try {
      const jsonStart = responseText.indexOf('{');
      const jsonEnd = responseText.lastIndexOf('}');
      if (jsonStart >= 0 && jsonEnd > jsonStart) {
        parsed = JSON.parse(responseText.slice(jsonStart, jsonEnd + 1));
      }
    } catch (_) { /* fall through to raw response */ }

    account = await creditService.getAccountState(uid);

    if (parsed) {
      return res.json({
        isValidPalm: Boolean(parsed.isValidPalm),
        healthScore: Math.min(99, Math.max(0, Number(parsed.healthScore) || 0)),
        loveScore: Math.min(99, Math.max(0, Number(parsed.loveScore) || 0)),
        wealthScore: Math.min(99, Math.max(0, Number(parsed.wealthScore) || 0)),
        wisdomScore: Math.min(99, Math.max(0, Number(parsed.wisdomScore) || 0)),
        lifeLine: String(parsed.lifeLine || ''),
        heartLine: String(parsed.heartLine || ''),
        headLine: String(parsed.headLine || ''),
        mounts: String(parsed.mounts || ''),
        account,
      });
    }
    return res.json({ responseText, account });
  } catch (error) {
    console.error('Palmistry error:', error.message);
    await creditService.grantCredits(uid, QUESTION_COST, 'PALMISTRY_REFUND', `${requestId}_refund`).catch(() => {});
    res.status(503).json({ error: 'The reading service is temporarily unavailable' });
  }
});

// ── Streak Endpoints ──────────────────────────────────────────────────────────

app.post('/streak/claim', verifyAuthenticatedRequest, async (req, res) => {
  const uid = req.user.uid;
  const day = Number(req.body?.day);
  const credits = Number(req.body?.credits);

  if (!Number.isInteger(day) || day < 1 || day > 10000) {
    return res.status(400).json({ error: 'Invalid milestone day' });
  }
  if (!Number.isInteger(credits) || credits < 0 || credits > 5000) {
    return res.status(400).json({ error: 'Invalid credit amount' });
  }

  try {
    const idempotencyKey = `streak_milestone_day_${day}`;
    if (credits > 0) {
      await creditService.grantCredits(uid, credits, `STREAK_MILESTONE_DAY_${day}`, idempotencyKey);
    }
    const account = await creditService.getAccountState(uid);
    res.json({ granted: true, day, credits, account });
  } catch (error) {
    console.error('Streak claim error:', error.message);
    res.status(503).json({ error: 'Could not claim streak reward' });
  }
});

app.post('/streak/restore', verifyAuthenticatedRequest, async (req, res) => {
  const uid = req.user.uid;
  const streakDays = Number(req.body?.streakDays);
  const { QUESTION_COST: RESTORE_COST_UNIT } = require('./src/constants');
  const RESTORE_COST = 120; // Same as StreakManager.RESTORE_COST

  if (!Number.isInteger(streakDays) || streakDays < 1) {
    return res.status(400).json({ error: 'Invalid streak' });
  }

  try {
    let account = await creditService.getAccountState(uid);

    // Premium users restore for free
    if (!account.isPremium) {
      const requestId = `streak_restore_${uid}_${Date.now()}`;
      const spent = await creditService.spendCredits(uid, RESTORE_COST, 'STREAK_RESTORE', requestId);
      if (!spent) return res.status(402).json({ error: 'Insufficient credits', account });
    }

    account = await creditService.getAccountState(uid);
    res.json({ restored: true, streakDays, account });
  } catch (error) {
    console.error('Streak restore error:', error.message);
    res.status(503).json({ error: 'Could not restore streak' });
  }
});

app.all('/astrology/*', verifyAuthenticatedRequest, (req, res) => {
  const path = req.path.replace(/^\/astrology/, '');
  const params = { ...req.query, ...(req.body || {}) };
  return astrologyService.proxyProkerala(res, path, params);
});

app.get('/admob-reward', async (req, res) => {
  const signature = req.query.signature;
  if (!signature) return res.status(200).send('ok');
  try {
    const result = await adRewardService.verifyAdMobSsvRequest(req);
    if (!result.signatureValid) {
      console.error('AdMob SSV signature invalid:', result.reason);
      return res.status(401).send('invalid');
    }
    if (!result.reward) return res.status(200).send('ok');
    
    try { await getAuth().getUser(result.reward.uid); } catch(e) { return res.status(200).send('ok'); }
    
    await adRewardService.grantVerifiedAdReward(result.reward);
    return res.status(200).send('ok');
  } catch (error) {
    console.error('AdMob reward error:', error.message);
    res.status(503).send('retry');
  }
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
    const userRef = db.collection('users').doc(uid);

    // Recursively delete all subcollections before the parent document.
    // Without this, ledger entries, chats, backups and userdata persist as orphans.
    const subcollections = ['ledger', 'userdata', 'backups', 'chats'];
    for (const sub of subcollections) {
      const snap = await userRef.collection(sub).limit(500).get();
      if (!snap.empty) {
        const writer = db.bulkWriter();
        snap.docs.forEach((doc) => writer.delete(doc.ref));
        await writer.close();
      }
    }

    // Delete referral documents where this user is the referee or referrer
    const referralDoc = db.collection('referrals').doc(uid);
    const referralSnap = await referralDoc.get();
    if (referralSnap.exists) await referralDoc.delete();

    // Delete the user document itself
    await userRef.delete();

    // Finally delete the Firebase Auth user
    await getAuth().deleteUser(uid);
    res.json({ success: true });
  } catch(e) {
    console.error('Account deletion error:', e.message);
    res.status(500).json({ error: 'Deletion failed' });
  }
});

const { getFirestore } = require('firebase-admin/firestore');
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
  generateOracleResponse: aiService.generateOracleResponse
};

registerDailyHoroscopeRoutes(app, horoscopeDeps);

exports.api = onRequest({
  region: 'us-central1',
  memory: '512MiB',
  timeoutSeconds: 300,
  minInstances: 0,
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
 * Daily subscription credit renewal.
 *
 * Runs once a day and grants subscription credits to every active Pro user
 * who has not yet received their current period's allowance. This is the
 * safety net that ensures credits arrive even when the user does not open
 * the app (which triggers /sync-purchases) and when RevenueCat's webhook
 * is delayed or missed.
 *
 * Each grant is idempotent — the same period key never pays twice — so
 * running this alongside the webhook and client-driven sync is harmless.
 */
exports.dailyCreditRenewal = onSchedule({
  schedule: '0 1 * * *',
  timeZone: 'UTC',
  region: 'us-central1',
  memory: '512MiB',
  timeoutSeconds: 300,
}, async () => {
  const db = getFirestore();
  const usersSnap = await db.collection('users')
    .where('isPremium', '==', true)
    .get();

  let granted = 0;
  let skipped = 0;
  let failed = 0;

  for (const userDoc of usersSnap.docs) {
    try {
      await subscriptionService.reconcileRevenueCatUser(userDoc.id);
      granted++;
    } catch (error) {
      // RevenueCat may be unreachable for some users; log and continue.
      console.error(`Credit renewal failed for ${userDoc.id}:`, error.message);
      failed++;
    }
  }

  console.log(`dailyCreditRenewal: granted=${granted}, skipped=${skipped}, failed=${failed}`);
});
