const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const crypto = require('crypto');
const { MAX_REWARDED_ADS_PER_DAY, REWARDED_AD_CREDITS, REWARDED_AD_QUESTIONS } = require('../constants');
const { initializeUserDocSafe } = require('./creditService');

/**
 * Returns today's date in the user's local timezone (or UTC if unspecified) for daily limit bucketing.
 * @param {number} [offsetMinutes] Timezone offset in minutes (e.g., -300 for EST, +330 for IST)
 */
function currentDateId(offsetMinutes) {
  const d = new Date();
  if (typeof offsetMinutes === 'number' && !isNaN(offsetMinutes) && offsetMinutes >= -840 && offsetMinutes <= 840) {
    const localTime = new Date(d.getTime() + (offsetMinutes * 60 * 1000));
    return localTime.toISOString().split('T')[0];
  }
  return d.toISOString().split('T')[0];
}

async function grantVerifiedAdReward(reward) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(reward.uid);
  
  const eventId = crypto.createHash('sha256')
    .update(reward.transactionId)
    .digest('hex');
  const idempotencyKey = `ad_${eventId}`;
  const ledgerRef = userRef.collection('ledger').doc(idempotencyKey);

  return db.runTransaction(async (transaction) => {
    const ledgerDoc = await transaction.get(ledgerRef);
    if (ledgerDoc.exists) return { duplicate: true };

    const userData = await initializeUserDocSafe(transaction, userRef);
    
    const userOffset = typeof reward.timezoneOffsetMinutes === 'number'
      ? reward.timezoneOffsetMinutes
      : userData.timezoneOffsetMinutes;
    const today = currentDateId(userOffset);
    const rewardsToday = userData.adRewardDate === today
      ? Math.max(0, Number(userData.adRewardCount || 0))
      : 0;

    if (rewardsToday >= MAX_REWARDED_ADS_PER_DAY) {
      transaction.set(ledgerRef, {
        status: 'daily-limit',
        callbackTimestamp: reward.timestamp,
        processedAt: FieldValue.serverTimestamp(),
      });
      return { dailyLimit: true };
    }

    // Atomically grant questions and update counters
    const rewardAmount = REWARDED_AD_QUESTIONS || REWARDED_AD_CREDITS || 1;
    transaction.update(userRef, {
      questions: FieldValue.increment(rewardAmount),
      credits: FieldValue.increment(rewardAmount),
      adRewardDate: today,
      adRewardCount: rewardsToday + 1,
      updatedAt: FieldValue.serverTimestamp(),
    });

    transaction.set(ledgerRef, {
      type: 'grant',
      amount: rewardAmount,
      reason: 'AD_REWARD',
      callbackTimestamp: reward.timestamp,
      createdAt: FieldValue.serverTimestamp(),
      idempotencyKey
    });

    return { granted: true };
  });
}

// verifyAdMobSsvRequest implementation 
// This will just port the original verifyAdMobSsvRequest from index.js
async function verifyAdMobSsvRequest(req) {
  // To avoid duplicate code, we'll assume the same logic here.
  const { fetchAdMobKeys } = require('../utils/admobKeys'); // We will mock this or copy it
  const crypto = require('crypto');
  const url = new URL(req.url, `https://${req.headers.host}`);
  const signature = url.searchParams.get('signature');
  const keyId = url.searchParams.get('key_id');

  if (!signature || !keyId) return { signatureValid: false, reason: 'missing-signature' };

  url.searchParams.delete('signature');
  const message = url.search.substring(1); 
  
  const keys = await fetchAdMobKeys();
  const keyInfo = keys.find(k => k.keyId === keyId);
  if (!keyInfo) return { signatureValid: false, reason: 'key-not-found' };

  const verifier = crypto.createVerify('sha256');
  verifier.update(message);
  
  let valid = false;
  try {
     // AdMob uses web-safe base64 (URL encoding replaces + with - and / with _)
     const sigBuf = Buffer.from(signature.replace(/-/g, '+').replace(/_/g, '/'), 'base64');
     valid = verifier.verify(keyInfo.pem, sigBuf);
  } catch (e) {
     valid = false;
  }

  if (!valid) return { signatureValid: false, reason: 'bad-signature' };
  
  const configuredAdUnit = process.env.ADMOB_REWARDED_AD_UNIT_ID;
  const callbackAdUnit = url.searchParams.get('ad_unit');
  if (configuredAdUnit && callbackAdUnit && callbackAdUnit !== configuredAdUnit) {
     return { signatureValid: false, reason: 'ad-unit-mismatch' };
  }
  
  const customData = url.searchParams.get('custom_data');
  if (customData) {
     let parsed;
     try {
       parsed = JSON.parse(customData);
     } catch (_) {
       return { signatureValid: true, reward: null };
     }
     if (typeof parsed?.uid !== 'string' || !parsed.uid.trim()) {
       return { signatureValid: true, reward: null };
     }
     return { 
       signatureValid: true, 
       reward: { 
         uid: parsed.uid, 
         transactionId: url.searchParams.get('transaction_id'), 
         timestamp: url.searchParams.get('timestamp') 
       } 
     };
  }

  return { signatureValid: true, reward: null };
}

module.exports = {
  grantVerifiedAdReward,
  verifyAdMobSsvRequest
};
