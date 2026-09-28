const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { initializeUserDocSafe } = require('./questionService');

/**
 * "Your person": the one partner a user keeps in the app for love questions.
 *
 * Stored on the user document as `partner = { name, day, month, year, setAt }`, with
 * `partnerChanges` (epoch-ms timestamps of real changes) and `partnerExtraChanges`
 * (bought through the `orbitara_partner_change` consumable, granted in
 * subscriptionService's reconciliation).
 *
 * The rule, enforced here and nowhere else:
 *  - the first person is always allowed and is not a change;
 *  - saving the same person again is never a change;
 *  - a real change is free while fewer than MAX_FREE_CHANGES happened in the last
 *    WINDOW_MS (rolling);
 *  - otherwise one bought extra change is spent, in the same transaction;
 *  - otherwise the change is refused with `change_limit` and the moment the next free
 *    change opens.
 */

const WINDOW_MS = 15 * 24 * 60 * 60 * 1000;
const MAX_FREE_CHANGES = 2;
const NAME_MAX = 40;

function cleanName(raw) {
  if (typeof raw !== 'string') return '';
  // Control characters out, runs of whitespace collapsed.
  return raw.replace(/[\u0000-\u001F\u007F]/g, ' ').replace(/\s+/g, ' ').trim();
}

function toInt(v) {
  if (typeof v === 'number' && Number.isInteger(v)) return v;
  if (typeof v === 'string' && /^\d{1,4}$/.test(v.trim())) return Number(v.trim());
  return NaN;
}

/**
 * Validates `{ name, day, month, year }`. A real calendar date, year 1900 to the current
 * year, not in the future, and a name of 1 to 40 characters.
 */
function validatePartnerInput(body, nowMs = Date.now()) {
  const src = body && typeof body === 'object' ? body : {};
  const name = cleanName(src.name);
  const nameLength = [...name].length;
  if (nameLength < 1 || nameLength > NAME_MAX) {
    return { ok: false, error: 'invalid_name' };
  }
  const day = toInt(src.day);
  const month = toInt(src.month);
  const year = toInt(src.year);
  const now = new Date(nowMs);
  const currentYear = now.getUTCFullYear();
  if (!Number.isInteger(year) || year < 1900 || year > currentYear) {
    return { ok: false, error: 'invalid_date' };
  }
  if (!Number.isInteger(month) || month < 1 || month > 12) {
    return { ok: false, error: 'invalid_date' };
  }
  if (!Number.isInteger(day) || day < 1 || day > 31) {
    return { ok: false, error: 'invalid_date' };
  }
  const date = new Date(Date.UTC(year, month - 1, day));
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) {
    return { ok: false, error: 'invalid_date' };
  }
  // A day ahead of UTC is allowed for readers east of Greenwich; anything later is future.
  if (date.getTime() > nowMs + 24 * 60 * 60 * 1000) {
    return { ok: false, error: 'invalid_date' };
  }
  return { ok: true, value: { name, day, month, year } };
}

function samePerson(a, b) {
  if (!a || !b) return false;
  return cleanName(a.name).toLowerCase() === cleanName(b.name).toLowerCase() &&
    Number(a.day) === Number(b.day) &&
    Number(a.month) === Number(b.month) &&
    Number(a.year) === Number(b.year);
}

function toMs(v) {
  if (typeof v === 'number' && Number.isFinite(v)) return v;
  if (v instanceof Date) return v.getTime();
  if (v && typeof v.toMillis === 'function') return v.toMillis();
  return NaN;
}

/** Change timestamps still inside the rolling window, oldest first. */
function recentChanges(changes, nowMs) {
  const list = Array.isArray(changes) ? changes : [];
  return list
    .map(toMs)
    .filter((t) => Number.isFinite(t) && t > nowMs - WINDOW_MS && t <= nowMs + 60 * 1000)
    .sort((a, b) => a - b);
}

/**
 * Free changes left and, when none are left, when the next one opens (epoch ms, or null).
 */
function changeWindow(changes, nowMs) {
  const recent = recentChanges(changes, nowMs);
  const changesLeft = Math.max(0, MAX_FREE_CHANGES - recent.length);
  let nextFreeChangeAt = null;
  if (changesLeft === 0) {
    // One more change opens when all but (MAX_FREE_CHANGES - 1) of the recent ones expire.
    const pivot = recent[recent.length - MAX_FREE_CHANGES];
    nextFreeChangeAt = pivot + WINDOW_MS;
  }
  return { recent, changesLeft, nextFreeChangeAt };
}

function extraChanges(data) {
  const n = Number(data && data.partnerExtraChanges);
  return Number.isFinite(n) && n > 0 ? Math.floor(n) : 0;
}

function publicPartner(p) {
  if (!p || typeof p !== 'object' || !p.name) return null;
  const setAt = toMs(p.setAt);
  return {
    name: String(p.name),
    day: Number(p.day),
    month: Number(p.month),
    year: Number(p.year),
    setAt: Number.isFinite(setAt) ? setAt : null,
  };
}

function stateOf(data, nowMs) {
  const { changesLeft, nextFreeChangeAt } = changeWindow(data && data.partnerChanges, nowMs);
  return {
    partner: publicPartner(data && data.partner),
    changesLeft,
    nextFreeChangeAt,
    extraChanges: extraChanges(data),
  };
}

/** GET /partner. */
async function getPartnerState(uid, nowMs = Date.now()) {
  const db = getFirestore();
  const snap = await db.collection('users').doc(uid).get();
  return stateOf(snap.exists ? snap.data() : {}, nowMs);
}

/**
 * POST /partner. Returns `{ ok: true, changed, usedExtraChange, ...state }`, or
 * `{ ok: false, error: 'change_limit', nextFreeChangeAt, ...state }`.
 * Throws only on storage failure. Input must already be validated.
 */
async function setPartner(uid, input, nowMs = Date.now()) {
  const db = getFirestore();
  const userRef = db.collection('users').doc(uid);

  return db.runTransaction(async (t) => {
    const data = (await initializeUserDocSafe(t, userRef)) || {};
    const existing = publicPartner(data.partner);
    const window = changeWindow(data.partnerChanges, nowMs);
    const available = extraChanges(data);
    const nextPartner = { ...input, setAt: nowMs };

    // First person: always allowed, never counted.
    if (!existing) {
      t.update(userRef, {
        partner: nextPartner,
        partnerChanges: window.recent,
        updatedAt: FieldValue.serverTimestamp(),
      });
      return {
        ok: true, changed: false, usedExtraChange: false,
        ...stateOf({ partner: nextPartner, partnerChanges: window.recent, partnerExtraChanges: available }, nowMs),
      };
    }

    // Same person saved again: not a change. The spelling of the name may be refreshed.
    if (samePerson(existing, input)) {
      const kept = { ...input, setAt: Number.isFinite(existing.setAt) ? existing.setAt : nowMs };
      if (kept.name !== existing.name) {
        t.update(userRef, { partner: kept, updatedAt: FieldValue.serverTimestamp() });
      }
      return {
        ok: true, changed: false, usedExtraChange: false,
        ...stateOf({ partner: kept, partnerChanges: window.recent, partnerExtraChanges: available }, nowMs),
      };
    }

    if (window.changesLeft > 0) {
      const changes = [...window.recent, nowMs];
      t.update(userRef, {
        partner: nextPartner,
        partnerChanges: changes,
        updatedAt: FieldValue.serverTimestamp(),
      });
      return {
        ok: true, changed: true, usedExtraChange: false,
        ...stateOf({ partner: nextPartner, partnerChanges: changes, partnerExtraChanges: available }, nowMs),
      };
    }

    if (available > 0) {
      // A bought change does not enter the free window, so it never delays a free one.
      t.update(userRef, {
        partner: nextPartner,
        partnerChanges: window.recent,
        partnerExtraChanges: FieldValue.increment(-1),
        updatedAt: FieldValue.serverTimestamp(),
      });
      return {
        ok: true, changed: true, usedExtraChange: true,
        ...stateOf({ partner: nextPartner, partnerChanges: window.recent, partnerExtraChanges: available - 1 }, nowMs),
      };
    }

    return {
      ok: false,
      error: 'change_limit',
      ...stateOf(data, nowMs),
    };
  });
}

module.exports = {
  WINDOW_MS,
  MAX_FREE_CHANGES,
  validatePartnerInput,
  samePerson,
  changeWindow,
  getPartnerState,
  setPartner,
};
