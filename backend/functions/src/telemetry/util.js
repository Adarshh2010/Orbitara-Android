/**
 * Small helpers shared by the telemetry writers and the Control Center readers.
 * No Firestore access here, so everything is a pure function and easy to test.
 */

const crypto = require('node:crypto');

const DAY_MS = 24 * 60 * 60 * 1000;

/** `YYYY-MM-DD` (UTC). */
function dateId(ms = Date.now()) {
  return new Date(ms).toISOString().slice(0, 10);
}

/** `YYYY-MM-DDTHH` (UTC). */
function hourId(ms = Date.now()) {
  return new Date(ms).toISOString().slice(0, 13);
}

/** `YYYY-MM-DDTHH:mm` (UTC), the readable minute stored inside ops_minute docs. */
function minuteLabel(ms = Date.now()) {
  return new Date(ms).toISOString().slice(0, 16);
}

/** `YYYYMMDDHHmm` (UTC), the ops_minute document id. */
function minuteDocId(ms = Date.now()) {
  return minuteLabel(ms).replace(/[-T:]/g, '');
}

function dayStartMs(id) {
  return Date.parse(`${id}T00:00:00.000Z`);
}

function addDays(id, n) {
  return dateId(dayStartMs(id) + n * DAY_MS);
}

/** Every date id from `from` to `to`, inclusive (capped to protect the caller). */
function dateRange(from, to, cap = 3700) {
  const out = [];
  for (let d = from; d <= to && out.length < cap; d = addDays(d, 1)) out.push(d);
  return out;
}

/** sha256(uid) first 16 hex: lets support correlate a user's calls without storing the uid. */
function uidHash(uid) {
  if (!uid) return null;
  return crypto.createHash('sha256').update(String(uid)).digest('hex').slice(0, 16);
}

/** Milliseconds from a Firestore Timestamp, Date, ISO string or number; null if none. */
function toMs(value) {
  if (value == null) return null;
  if (typeof value === 'number') return Number.isFinite(value) ? value : null;
  if (value instanceof Date) return value.getTime();
  if (typeof value.toMillis === 'function') return value.toMillis();
  if (typeof value === 'string') {
    const n = Date.parse(value);
    return Number.isFinite(n) ? n : null;
  }
  if (typeof value._seconds === 'number') return value._seconds * 1000;
  return null;
}

/**
 * A map key that is safe as a Firestore field name in any write style: no dots, slashes,
 * backticks or brackets, never empty, never the reserved `__x__` form, bounded length.
 */
function safeKey(value, max = 60) {
  const key = String(value == null ? '' : value)
    .replace(/[.\/`[\]*~\s]+/g, '_')
    .replace(/^_+|_+$/g, '')
    .slice(0, max);
  if (!key || /^__.*__$/.test(key)) return 'unknown';
  return key;
}

/**
 * Reversible map key for user-visible values (country, app version, source): dots,
 * slashes and other path characters are percent-encoded so `1.4.2` survives as a key.
 */
function encodeKey(value, max = 60) {
  const enc = encodeURIComponent(String(value == null ? '' : value).trim())
    .replace(/\./g, '%2E').replace(/\*/g, '%2A').replace(/~/g, '%7E').replace(/'/g, '%27');
  return enc && enc.length <= max && !/^__.*__$/.test(enc) ? enc : null;
}

function decodeKey(key) {
  try {
    return decodeURIComponent(key);
  } catch (_) {
    return key;
  }
}

/** Strips things that could identify a person from an error message, then bounds it. */
function scrubMessage(message, max = 300) {
  return String(message == null ? '' : message)
    .replace(/[\w.+-]+@[\w-]+\.[\w.-]+/g, '[email]')
    .replace(/Bearer\s+[\w.-]+/gi, 'Bearer [token]')
    .replace(/([?&](key|token|secret|api_key)=)[^&\s]+/gi, '$1[redacted]')
    .replace(/\b\d{4}-\d{2}-\d{2}\b/g, '[date]')
    .replace(/\d{6,}/g, '[number]')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, max);
}

function num(v) {
  const n = Number(v);
  return Number.isFinite(n) ? n : 0;
}

function round(v, digits = 2) {
  if (v == null || !Number.isFinite(v)) return null;
  const f = 10 ** digits;
  return Math.round(v * f) / f;
}

module.exports = {
  DAY_MS,
  dateId,
  hourId,
  minuteLabel,
  minuteDocId,
  dayStartMs,
  addDays,
  dateRange,
  uidHash,
  toMs,
  safeKey,
  encodeKey,
  decodeKey,
  scrubMessage,
  num,
  round,
};
