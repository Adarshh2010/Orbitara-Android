/**
 * Calendar-day helpers for anything that resets "daily".
 *
 * The client reports its UTC offset in the `x-timezone-offset` header so a user's day
 * rolls over at their own midnight. That header is attacker-controlled. Unbounded, an
 * offset of 1440, 2880, 4320 ... minutes names a new calendar date on every request,
 * and anything keyed on "today" (the daily free question, the Pro fair-use cap) resets
 * each time. Real offsets span UTC−12:00 to UTC+14:00, so anything outside that range
 * is not a timezone and is ignored.
 *
 * Even inside the range a client can pick among at most three adjacent dates at any
 * instant (yesterday, today, tomorrow). Callers that grant something per day must
 * therefore also refuse to move backwards — see `isLaterDay`.
 */

const MIN_OFFSET_MINUTES = -12 * 60;
const MAX_OFFSET_MINUTES = 14 * 60;

/** The offset in minutes if it is a real UTC offset, otherwise `null`. */
function normalizeTzOffset(raw) {
  if (raw === undefined || raw === null) return null;
  const text = String(raw).trim();
  if (!/^[+-]?\d{1,4}$/.test(text)) return null;
  const minutes = Number.parseInt(text, 10);
  if (!Number.isFinite(minutes)) return null;
  if (minutes < MIN_OFFSET_MINUTES || minutes > MAX_OFFSET_MINUTES) return null;
  return minutes;
}

/** `YYYY-MM-DD` for the instant `now` shifted by `offsetMinutes` (UTC when null). */
function dateIdAt(now, offsetMinutes) {
  const shifted = new Date(now.getTime() + (offsetMinutes || 0) * 60 * 1000);
  return shifted.toISOString().slice(0, 10);
}

/** The caller's local date, or the UTC date when the header is missing or invalid. */
function localDateId(rawOffset, now = new Date()) {
  return dateIdAt(now, normalizeTzOffset(rawOffset));
}

/** UTC calendar date. Used where a client must not be able to choose the bucket. */
function utcDateId(now = new Date()) {
  return now.toISOString().slice(0, 10);
}

/** True when `candidate` is strictly after `previous` (both `YYYY-MM-DD`; previous may be empty). */
function isLaterDay(candidate, previous) {
  if (!previous) return true;
  return String(candidate) > String(previous);
}

module.exports = {
  MIN_OFFSET_MINUTES,
  MAX_OFFSET_MINUTES,
  normalizeTzOffset,
  dateIdAt,
  localDateId,
  utcDateId,
  isLaterDay,
};
