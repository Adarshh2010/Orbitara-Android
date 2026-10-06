/**
 * Small helpers shared by the config / content / notifications / paywall / flags / engine
 * route modules: input validation that collects every problem at once, and opaque cursors.
 */

const crypto = require('node:crypto');

/**
 * Random id of lowercase letters only. Ids that travel back through app analytics props
 * (experiment and campaign ids) must survive the events scrubber, which masks digit runs.
 */
function newId(prefix, length = 12) {
  const bytes = crypto.randomBytes(length);
  let out = '';
  for (const b of bytes) out += String.fromCharCode(97 + (b % 26));
  return `${prefix}_${out}`;
}

class ValidationError extends Error {
  constructor(problems) {
    super(problems.join('; '));
    this.problems = problems;
  }
}

/** Collects field problems; `done()` throws one ValidationError listing all of them. */
function validator() {
  const problems = [];
  const v = {
    problems,
    fail(msg) { problems.push(msg); return undefined; },
    str(value, name, { max = 200, min = 0, required = false, pattern, allowEmpty = true } = {}) {
      if (value === undefined || value === null) {
        if (required) v.fail(`${name} is required`);
        return undefined;
      }
      if (typeof value !== 'string') return v.fail(`${name} must be text`);
      const s = value.trim();
      if (!s && required) return v.fail(`${name} is required`);
      if (!s && !allowEmpty) return v.fail(`${name} cannot be empty`);
      if (s.length < min) return v.fail(`${name} must be at least ${min} characters`);
      if (s.length > max) return v.fail(`${name} must be at most ${max} characters`);
      if (s && pattern && !pattern.test(s)) return v.fail(`${name} has an invalid format`);
      return s;
    },
    bool(value, name, { required = false } = {}) {
      if (value === undefined || value === null) {
        if (required) v.fail(`${name} is required`);
        return undefined;
      }
      if (typeof value !== 'boolean') return v.fail(`${name} must be true or false`);
      return value;
    },
    int(value, name, { min = -Infinity, max = Infinity, required = false } = {}) {
      if (value === undefined || value === null || value === '') {
        if (required) v.fail(`${name} is required`);
        return undefined;
      }
      const n = Number(value);
      if (!Number.isInteger(n)) return v.fail(`${name} must be a whole number`);
      if (n < min || n > max) return v.fail(`${name} must be between ${min} and ${max}`);
      return n;
    },
    num(value, name, { min = -Infinity, max = Infinity, required = false } = {}) {
      if (value === undefined || value === null || value === '') {
        if (required) v.fail(`${name} is required`);
        return undefined;
      }
      const n = Number(value);
      if (!Number.isFinite(n)) return v.fail(`${name} must be a number`);
      if (n < min || n > max) return v.fail(`${name} must be between ${min} and ${max}`);
      return n;
    },
    oneOf(value, name, options, { required = false } = {}) {
      if (value === undefined || value === null) {
        if (required) v.fail(`${name} is required`);
        return undefined;
      }
      if (!options.includes(value)) return v.fail(`${name} must be one of: ${options.join(', ')}`);
      return value;
    },
    url(value, name, { required = false, allowEmpty = true, schemes = ['https:'] } = {}) {
      const s = v.str(value, name, { max: 500, required });
      if (!s) return s === '' && !allowEmpty ? v.fail(`${name} cannot be empty`) : s;
      try {
        const u = new URL(s);
        if (!schemes.includes(u.protocol)) return v.fail(`${name} must start with ${schemes.join(' or ')}`);
      } catch (_) {
        return v.fail(`${name} must be a full URL`);
      }
      return s;
    },
    done() {
      if (problems.length) throw new ValidationError(problems);
    },
  };
  return v;
}

/** Sends 400 for a ValidationError; rethrows anything else. */
function handleValidation(res, error) {
  if (error instanceof ValidationError) {
    res.status(400).json({ error: error.problems[0], problems: error.problems });
    return true;
  }
  return false;
}

const EMAIL_RE = /^[^\s@<>()]+@[^\s@<>()]+\.[^\s@<>()]+$/;
const DEEP_LINK_RE = /^(orbitara:\/\/[a-z0-9/_\-?=&.%]*|https:\/\/[^\s]+)$/i;

function encodeCursor(obj) {
  return Buffer.from(JSON.stringify(obj)).toString('base64url');
}

function decodeCursor(s) {
  if (!s || typeof s !== 'string' || s.length > 500) return null;
  try {
    return JSON.parse(Buffer.from(s, 'base64url').toString('utf8'));
  } catch (_) {
    return null;
  }
}

function pageLimit(raw, def = 50) {
  const n = Number(raw);
  return Number.isInteger(n) && n > 0 ? Math.min(n, 100) : def;
}

/** Bytes of a value as JSON (for size limits). */
function jsonBytes(value) {
  try {
    return Buffer.byteLength(JSON.stringify(value === undefined ? null : value));
  } catch (_) {
    return Infinity;
  }
}

/** "YYYY-MM-DD" range from ?range= / ?from&to, as epoch ms [fromMs, toMs). */
function rangeFrom(query, def = '30d') {
  const now = Date.now();
  const day = 24 * 3600 * 1000;
  const isDate = (s) => typeof s === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(s) && !Number.isNaN(Date.parse(`${s}T00:00:00Z`));
  if (isDate(query.from)) {
    const fromMs = Date.parse(`${query.from}T00:00:00Z`);
    const toMs = isDate(query.to) ? Date.parse(`${query.to}T00:00:00Z`) + day : now;
    return { fromMs, toMs, label: 'custom' };
  }
  const range = ['today', '7d', '30d', '90d', 'lifetime'].includes(query.range) ? query.range : def;
  const startOfToday = Math.floor(now / day) * day;
  const fromMs = {
    today: startOfToday, '7d': now - 7 * day, '30d': now - 30 * day, '90d': now - 90 * day, lifetime: 0,
  }[range];
  return { fromMs, toMs: now + 1, label: range };
}

module.exports = {
  newId,
  ValidationError,
  validator,
  handleValidation,
  EMAIL_RE,
  DEEP_LINK_RE,
  encodeCursor,
  decodeCursor,
  pageLimit,
  jsonBytes,
  rangeFrom,
};
