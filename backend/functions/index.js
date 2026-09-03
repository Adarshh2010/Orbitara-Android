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
  const prompt = req.body?.prompt;
  const requestId = req.body?.requestId;
  
  if (typeof prompt !== 'string' || !prompt.trim() || prompt.length > 4000) return res.status(400).json({ error: 'Invalid prompt' });
  if (!/^[0-9a-f-]{36}$/i.test(requestId)) return res.status(400).json({ error: 'Invalid request id' });

  try {
    let account = await creditService.getAccountState(uid);
    
    const spent = await creditService.spendCredits(uid, QUESTION_COST, 'PALMISTRY', requestId);
    if (!spent) return res.status(402).json({ error: 'Insufficient credits', account });

    const systemOverride = "You are a master palmist analyzing a reading request. Be mystical but precise.";
    const responseText = await aiService.generateOracleResponse({ 
      prompt, 
      systemOverride, 
      isPremium: account.isPremium,
      taskType: 'reading',
      userProfile: account 
    });
    
    account = await creditService.getAccountState(uid);
    return res.json({ responseText, account });
  } catch (error) {
    await creditService.grantCredits(uid, QUESTION_COST, 'PALMISTRY_REFUND', `${requestId}_refund`);
    res.status(503).json({ error: 'The reading service is temporarily unavailable' });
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
    if (!result.signatureValid) return res.status(401).send('invalid');
    if (!result.reward) return res.status(200).send('ok');
    
    try { await getAuth().getUser(result.reward.uid); } catch(e) { return res.status(200).send('ok'); }
    
    await adRewardService.grantVerifiedAdReward(result.reward);
    return res.status(200).send('ok');
  } catch (error) {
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
    res.status(500).json({ error: 'Webhook Handler Error' });
  }
});

app.delete('/account-data', verifyAuthenticatedRequest, async (req, res) => {
  try {
    const { getFirestore } = require('firebase-admin/firestore');
    const db = getFirestore();
    await db.collection('users').doc(req.user.uid).delete();
    // In a real app we'd recursively delete ledger/subcollections or use a background function.
    await getAuth().deleteUser(req.user.uid);
    res.json({ success: true });
  } catch(e) {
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
