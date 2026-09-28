const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { localDateId, isLaterDay } = require('../time');

/**
 * Server-side proof of daily use, for paying streak milestones.
 *
 * Streaks live on the device (freezes, vacation holds, restores). The server used to
 * pay a milestone for whatever `day` the client named, so a single request for day 30
 * minted a free $9.99 compatibility report. The device's number cannot be trusted and
 * cannot simply be recomputed here either: freezes and vacations legitimately keep a
 * streak alive across days the app was never opened.
 *
 * What the server can know for certain is how many distinct days this account opened
 * the app, counted on the server's clock. A client streak of N always implies at least
 * N such days — a freeze or vacation preserves the count, it never adds to it — so
 * `activeDays >= N` is a necessary condition that a real streak always meets and a
 * forged one cannot, short of actually opening the app on N separate days.
 *
 * Accounts that predate this tracking had no way to record their days. Their first
 * check-in is seeded from the account's age (a server timestamp, so it cannot be
 * forged), capped by the streak the device reports. New accounts get no seed.
 */

const STREAK_DOC = 'streak';

/**
 * Accounts created before this instant existed before server-side day tracking and are
 * eligible for the one-time age-based seed. Overridable for staging.
 */
const TRACKING_LAUNCH_MS = Date.parse(process.env.STREAK_TRACKING_LAUNCH || '2026-10-01T00:00:00Z');

function streakRef(uid) {
  return getFirestore().collection('users').doc(uid).collection('progress').doc(STREAK_DOC);
}

function millisOf(value) {
  if (!value) return 0;
  if (typeof value.toMillis === 'function') return value.toMillis();
  if (value instanceof Date) return value.getTime();
  if (typeof value === 'number') return value;
  return 0;
}

/**
 * Records today's open (idempotent per local day) and returns the tally.
 *
 * @param {string} uid
 * @param {string} [timezoneOffsetHeader]
 * @param {number} [clientStreak] the device's streak, used only to cap a legacy seed
 * @returns {Promise<{activeDays: number, lastActiveDate: string}>}
 */
async function recordCheckIn(uid, timezoneOffsetHeader, clientStreak = 0, now = new Date()) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);
  const ref = streakRef(uid);
  const today = localDateId(timezoneOffsetHeader, now);

  return db.runTransaction(async (t) => {
    const doc = await t.get(ref);
    const userDoc = await t.get(userRef);

    if (doc.exists) {
      const data = doc.data();
      const activeDays = Number(data.activeDays) || 0;
      if (!isLaterDay(today, data.lastActiveDate)) {
        return { activeDays, lastActiveDate: data.lastActiveDate };
      }
      t.update(ref, {
        activeDays: activeDays + 1,
        lastActiveDate: today,
        updatedAt: FieldValue.serverTimestamp(),
      });
      return { activeDays: activeDays + 1, lastActiveDate: today };
    }

    let seed = 1;
    const createdAtMs = userDoc.exists ? millisOf(userDoc.data().createdAt) : 0;
    if (createdAtMs > 0 && createdAtMs < TRACKING_LAUNCH_MS) {
      const ageDays = Math.floor((now.getTime() - createdAtMs) / 86_400_000) + 1;
      const reported = Number.isInteger(clientStreak) && clientStreak > 0 ? clientStreak : 1;
      seed = Math.max(1, Math.min(ageDays, reported));
    }

    t.set(ref, {
      activeDays: seed,
      lastActiveDate: today,
      seededFromAccountAge: seed > 1,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
    return { activeDays: seed, lastActiveDate: today };
  });
}

module.exports = { recordCheckIn, TRACKING_LAUNCH_MS };
