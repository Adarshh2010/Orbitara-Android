const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { getAccountState, initializeUserDocSafe } = require('./creditService');

async function consumeCompatibilityReport(uid) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);

  return db.runTransaction(async (transaction) => {
    const userData = await initializeUserDocSafe(transaction, userRef);
    const { PREMIUM_COMPATIBILITY_REPORTS } = require('../constants');
    
    const includedReports = userData.isPremium ? PREMIUM_COMPATIBILITY_REPORTS : 0;
    const compatibilityCredits = Math.max(0, Number(userData.compatibilityReportsRemaining || 0));
    const compatibilityUsed = Math.max(0, Number(userData.compatibilityUsed || 0));
    
    const remaining = includedReports + compatibilityCredits - compatibilityUsed;

    if (remaining > 0) {
      transaction.update(userRef, {
        compatibilityUsed: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp()
      });
      return { consumed: true, account: null }; 
    }
    
    return { consumed: false, account: userData };
  }).then(async (result) => {
    if (result.consumed) {
       // Return fresh state
       result.account = await getAccountState(uid);
    }
    return result;
  });
}

module.exports = {
  consumeCompatibilityReport
};
