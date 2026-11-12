const test = require('node:test');
const fs = require('node:fs');
const path = require('node:path');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');
const { doc, getDoc, setDoc, updateDoc, deleteDoc, serverTimestamp, writeBatch } = require('firebase/firestore');

/**
 * firestore.rules, run against the real Firestore emulator.
 *
 * The rules are the only thing between a signed-in client and its own user document,
 * which holds its balances and entitlements. The audit found a blocklist that missed
 * `forecast2027Unlocked`, so a client could unlock a $14.99 product with one write.
 * These tests pin the allowlist that replaced it.
 */

let env;

test.before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-orbitara',
    firestore: { rules: fs.readFileSync(path.join(__dirname, '..', 'firestore.rules'), 'utf8') },
  });
});

test.after(async () => {
  await env.cleanup();
});

test.beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users/alice'), { questions: 5, isPremium: false, compatibilityReportsRemaining: 0 });
    await setDoc(doc(db, 'users/alice/ledger/initial_grant'), { amount: 5 });
    await setDoc(doc(db, 'referralCodes/ALICE123'), { uid: 'alice' });
  });
});

const alice = () => env.authenticatedContext('alice').firestore();
const bob = () => env.authenticatedContext('bob').firestore();

test('a user may write only their push token to their profile', async () => {
  await assertSucceeds(updateDoc(doc(alice(), 'users/alice'), { fcmToken: 'tok', lastTokenUpdate: serverTimestamp() }));
});

test('a user cannot grant themselves entitlements or balances', async () => {
  for (const field of [
    { forecast2027Unlocked: true },
    { isPremium: true },
    { questions: 999 },
    { compatibilityReportsRemaining: 5 },
    { natalChartUnlocked: true },
    { lastDailyFreeQuestionDate: '1999-01-01' },
    { dossiersGenerated: -10 },
    { referralPayoutPending: 'bob' },
    // Reconciliation treats manualPro as a live Pro subscription.
    { manualPro: true },
    { premiumProductId: 'admin_override' },
    { forecast2027ReportIds: [] },
    // Control Center fields: an account cannot unblock itself or mint a manual grant.
    { status: 'active' },
    { manualGrants: [{ grant: 'pro' }] },
    { hardDeleteAfterMs: 0 },
  ]) {
    await assertFails(updateDoc(doc(alice(), 'users/alice'), field));
  }
});

test('the identity mirror the app writes is accepted, but only about the caller', async () => {
  await assertSucceeds(setDoc(doc(alice(), 'users/alice'), {
    uid: 'alice', userId: 'alice', email: 'a@example.com', name: 'Alice', streak: 12,
    zodiacSign: 'Leo', gender: 'female', birthDate: '1994-08-01', birthPlace: 'London',
    lastActiveAt: serverTimestamp(), updatedAt: serverTimestamp(),
  }, { merge: true }));
  await assertFails(setDoc(doc(alice(), 'users/alice'), { uid: 'bob' }, { merge: true }));
  await assertFails(setDoc(doc(alice(), 'users/alice'), { streak: 'lots' }, { merge: true }));
  await assertFails(setDoc(doc(alice(), 'users/alice'), { name: 'x'.repeat(500) }, { merge: true }));
});

test('a new profile document may carry only client fields', async () => {
  await assertFails(setDoc(doc(bob(), 'users/bob'), { fcmToken: 't', isPremium: true }));
  await assertSucceeds(setDoc(doc(bob(), 'users/bob'), { fcmToken: 't' }));
});

test('users cannot read or write each other', async () => {
  await assertFails(getDoc(doc(bob(), 'users/alice')));
  await assertFails(updateDoc(doc(bob(), 'users/alice'), { fcmToken: 'x' }));
});

test('ledger, counters, streak tally and stored reports are server-only', async () => {
  for (const p of [
    'users/alice/ledger/x',
    'users/alice/daily_limits/2026-09-28',
    'users/alice/progress/streak',
    'users/alice/model_budget/2026-09',
    'users/alice/compatibility_reports/r1',
    'users/alice/chats/c1',
  ]) {
    await assertFails(setDoc(doc(alice(), p), { any: 1 }));
  }
  await assertSucceeds(getDoc(doc(alice(), 'users/alice/ledger/initial_grant')));
});

test('referrals cannot be created or marked paid by clients', async () => {
  await assertFails(setDoc(doc(bob(), 'referrals/bob'), {
    code: 'ALICE123', referrerUid: 'alice', refereeUid: 'bob', referrerPaid: false, createdAt: serverTimestamp(),
  }));
});

test('backups accept the documented shape only', async () => {
  await assertSucceeds(setDoc(doc(alice(), 'users/alice/backups/latest'), { streak: 3, updatedAt: serverTimestamp() }));
  await assertFails(setDoc(doc(alice(), 'users/alice/backups/latest'), { streak: 3, questions: 500 }));
});

test('users can register their own referral code but not someone else\'s', async () => {
  await assertSucceeds(setDoc(doc(bob(), 'referralCodes/BOB12345'), { uid: 'bob', createdAt: serverTimestamp() }));
  await assertFails(setDoc(doc(bob(), 'referralCodes/FAKE1234'), { uid: 'alice', createdAt: serverTimestamp() }));
  await assertFails(deleteDoc(doc(bob(), 'referralCodes/ALICE123')));
});

test('Control Center collections are closed to clients', async () => {
  for (const p of [
    'payment_events/e1', 'revenue_daily/2026-10-01', 'subscriptions/alice', 'manual_grants/g1',
    'report_jobs/j1', 'admin_users/alice@example.com', 'admin_sessions/s1', 'admin_audit/a1', 'admin_keys/k1',
  ]) {
    await assertFails(getDoc(doc(alice(), p)));
    await assertFails(setDoc(doc(alice(), p), { any: 1 }));
  }
});

const journalKey = 'a'.repeat(64);
const versionPath = `users/alice/journal/${journalKey}/versions/revision1`;
function journalMeta(extra = {}) {
  return { formatVersion: 1, entryId: 'entry1', revisionId: 'revision1', deleted: false,
    chunkCount: 1, payloadHash: 'b'.repeat(64), dateIso: '2026-10-27T10:00:00', moodName: 'CALM',
    excerpt: 'Private words', origin: 'app', updatedAt: serverTimestamp(), ...extra };
}
async function publishJournal(db, extra = {}) {
  const batch = writeBatch(db);
  const data = journalMeta(extra);
  batch.set(doc(db, versionPath), data);
  batch.set(doc(db, `users/alice/journal/${journalKey}`), data);
  return batch.commit();
}

test('journal owners can upload large chunks then atomically publish a matching immutable version and head', async () => {
  const db = alice();
  await assertSucceeds(setDoc(doc(db, `${versionPath}/chunks/0`), { text: '🌙'.repeat(25000) }));
  await assertSucceeds(publishJournal(db));
  await assertSucceeds(getDoc(doc(db, `${versionPath}/chunks/0`)));
  await assertFails(getDoc(doc(bob(), `${versionPath}/chunks/0`)));
  await assertFails(publishJournal(bob()));
});

test('journal history cannot be changed or deleted, while identical interrupted chunk writes can retry', async () => {
  const db = alice();
  const chunk = doc(db, `${versionPath}/chunks/0`);
  await assertSucceeds(setDoc(chunk, { text: 'Saved words' }));
  await assertSucceeds(setDoc(chunk, { text: 'Saved words' }));
  await assertFails(setDoc(chunk, { text: 'Different words' }));
  await assertSucceeds(publishJournal(db));
  await assertFails(updateDoc(doc(db, versionPath), { excerpt: 'Replaced' }));
  await assertFails(deleteDoc(doc(db, versionPath)));
  await assertFails(deleteDoc(chunk));
  await assertFails(deleteDoc(doc(db, `users/alice/journal/${journalKey}`)));
});

test('journal heads need a matching version and deleted or missing accounts cannot publish journals', async () => {
  await assertFails(setDoc(doc(alice(), `users/alice/journal/${journalKey}`), journalMeta()));
  await assertFails(publishJournal(alice(), { chunkCount: -1 }));
  await assertFails(publishJournal(alice(), { origin: 'legacy' }));
  await assertFails(setDoc(doc(alice(), `${versionPath}/chunks/0`), { text: 'x'.repeat(200001) }));
  await env.withSecurityRulesDisabled((ctx) => updateDoc(doc(ctx.firestore(), 'users/alice'), { status: 'deleted' }));
  await assertFails(publishJournal(alice()));
  await assertFails(setDoc(doc(alice(), `${versionPath}/chunks/0`), { text: 'Later words' }));
  await assertFails(setDoc(doc(bob(), `users/bob/journal/${journalKey}/versions/revision1/chunks/0`), { text: 'Words' }));
});

test('an explicit journal deletion publishes a zero-chunk tombstone without erasing old versions', async () => {
  await assertSucceeds(publishJournal(alice(), { deleted: true, chunkCount: 0, excerpt: '' }));
  await assertFails(publishJournal(alice(), { deleted: true, chunkCount: 1 }));
});

test('the Prokerala cache, keyed by birth data, is server only', async () => {
  await env.withSecurityRulesDisabled((ctx) => setDoc(doc(ctx.firestore(), 'shared_cache/prokerala_abc'), { body: '{}' }));
  await assertFails(getDoc(doc(alice(), 'shared_cache/prokerala_abc')));
  await assertFails(setDoc(doc(alice(), 'shared_cache/prokerala_abc'), { body: '{}' }));
});

test('a reader can report an answer but never read, change or delete a report', async () => {
  const report = {
    reason: 'harmful', note: 'felt cruel', answer: 'An answer.', question: 'A question?',
    messageId: 'm1', appVersion: '2.3.13', createdAt: serverTimestamp(),
  };
  await assertSucceeds(setDoc(doc(alice(), 'users/alice/answer_reports/r1'), report));
  await assertFails(getDoc(doc(alice(), 'users/alice/answer_reports/r1')));
  await assertFails(updateDoc(doc(alice(), 'users/alice/answer_reports/r1'), { note: 'changed' }));
  await assertFails(deleteDoc(doc(alice(), 'users/alice/answer_reports/r1')));
  // Only one's own account, only the listed reasons, only the listed fields, bounded sizes.
  await assertFails(setDoc(doc(bob(), 'users/alice/answer_reports/r2'), report));
  await assertFails(setDoc(doc(alice(), 'users/alice/answer_reports/r3'), { ...report, reason: 'spam' }));
  await assertFails(setDoc(doc(alice(), 'users/alice/answer_reports/r4'), { ...report, extra: true }));
  await assertFails(setDoc(doc(alice(), 'users/alice/answer_reports/r5'), { ...report, answer: 'x'.repeat(8001) }));
});
