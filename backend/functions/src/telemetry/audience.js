/** Recorded audience attributes only. Never reconstruct old event attributes from
 * today's user profile, or put user identifiers into aggregate segment documents. */
const crypto = require('node:crypto');
const DIMENSIONS = ['country', 'appVersion', 'source', 'platform'];
const str = (v, re, max) => typeof v === 'string' && v.length <= max && re.test(v) ? v : null;
function snapshot(context = {}, user = {}) {
  const country = String(context.country || user.country || '').toUpperCase();
  return {
    country: str(country, /^[A-Z]{2}$/, 2),
    appVersion: str(context.appVersion || user.appVersion, /^[\w.+-]+$/, 24),
    source: str(user.source || context.source, /^[\w.:-]+$/, 40),
    platform: str(String(context.platform || user.platform || '').toLowerCase(), /^(android|ios|web|other)$/, 10),
  };
}
const key = (dimensions) => crypto.createHash('sha256').update(JSON.stringify(DIMENSIONS.map((d) => dimensions[d] || null))).digest('hex');
function matches(dimensions, filters) {
  let unknown = false;
  for (const { dim, value } of filters) {
    if (!dimensions?.[dim]) unknown = true;
    else if (dimensions[dim] !== value) return false;
  }
  return unknown ? null : true;
}
module.exports = { DIMENSIONS, snapshot, key, matches };
