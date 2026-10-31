const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { envSecret } = require('../envSecret');
const { ENGINE } = require('../engineVersion');

const PROKERALA_BASE = 'https://api.prokerala.com/v2/astrology';
let prokeralaToken = null;
let prokeralaTokenExpiry = 0;
// One refresh at a time: when the token expires under load, every waiting request shares
// the same token call instead of each sending its own.
let prokeralaTokenInFlight = null;

async function getProkeralaToken() {
  const now = Date.now();
  if (prokeralaToken && now < prokeralaTokenExpiry) return prokeralaToken;
  if (!prokeralaTokenInFlight) {
    prokeralaTokenInFlight = fetchProkeralaToken().finally(() => { prokeralaTokenInFlight = null; });
  }
  return prokeralaTokenInFlight;
}

async function fetchProkeralaToken() {
  const clientId = envSecret('ASTROLOGY_CLIENT_ID');
  const clientSecret = envSecret('ASTROLOGY_CLIENT_SECRET');
  if (!clientId || !clientSecret || clientId === 'NO_API_KEY' || clientSecret === 'NO_API_KEY') {
    return null;
  }

  const now = Date.now();
  if (prokeralaToken && now < prokeralaTokenExpiry) {
    return prokeralaToken;
  }

  const body = new URLSearchParams({
    grant_type: 'client_credentials',
    client_id: clientId,
    client_secret: clientSecret
  });

  const response = await fetch('https://api.prokerala.com/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body,
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) {
    console.error('Prokerala token request failed:', response.status);
    return null;
  }

  const data = await response.json();
  if (!data.access_token) return null;
  prokeralaToken = data.access_token;
  prokeralaTokenExpiry = now + (data.expires_in * 1000) - 60000;
  return prokeralaToken;
}

/**
 * Validates coordinate and datetime parameters securely.
 */
const DATETIME_RE = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}([+-]\d{2}:\d{2}|Z)?$/;

function isValidCoordinate(str) {
  if (typeof str !== 'string') return false;
  const parts = str.split(',');
  if (parts.length !== 2) return false;
  const lat = Number(parts[0]);
  const lon = Number(parts[1]);
  return !isNaN(lat) && !isNaN(lon) && lat >= -90 && lat <= 90 && lon >= -180 && lon <= 180;
}

function isValidDateTime(str) {
  if (typeof str !== 'string') return false;
  return DATETIME_RE.test(str);
}

function validateProkeralaParams(params) {
  if (!params || typeof params !== 'object') return false;
  if (params.coordinates && !isValidCoordinate(params.coordinates)) return false;
  if (params.datetime && !isValidDateTime(params.datetime)) return false;
  if (params.ayanamsa && !/^\d+$/.test(String(params.ayanamsa))) return false;
  return true;
}

const ALLOWED_PROXY_PATHS = new Set(['/planet-position', '/kundli-matching']);

function validateProkeralaProxyRequest(rawPath, params) {
  if (!rawPath || typeof rawPath !== 'string') {
    return { valid: false, error: 'Path required' };
  }
  // Disallow path traversal sequences
  if (rawPath.includes('..') || rawPath.includes('%2e') || rawPath.includes('%2E')) {
    return { valid: false, error: 'Path traversal disallowed' };
  }

  const normalizedPath = '/' + rawPath.replace(/^\/+/, '').trim();
  if (!ALLOWED_PROXY_PATHS.has(normalizedPath)) {
    return { valid: false, error: 'Endpoint not supported' };
  }

  if (!params || typeof params !== 'object') {
    return { valid: false, error: 'Missing request parameters' };
  }

  // Older Android builds omit this required provider parameter on the proxy path,
  // even though their direct-provider path supplies Lahiri. Supply the same convention
  // on the server so existing installations work without an APK update.
  const ayanamsa = params.ayanamsa ?? ENGINE.providerAyanamsaId;
  if (!['string', 'number'].includes(typeof ayanamsa) || !['1', '3', '5', '45'].includes(String(ayanamsa))) {
    return { valid: false, error: 'Unsupported ayanamsa (use 1, 3, 5 or 45)' };
  }
  const sanitizedParams = { ayanamsa: String(ayanamsa) };

  if (normalizedPath === '/planet-position') {
    if (!isValidCoordinate(params.coordinates)) {
      return { valid: false, error: 'Invalid coordinates (must be lat,lon within bounds)' };
    }
    if (!isValidDateTime(params.datetime)) {
      return { valid: false, error: 'Invalid datetime format (must be ISO-8601)' };
    }
    sanitizedParams.coordinates = params.coordinates;
    sanitizedParams.datetime = params.datetime;
  } else if (normalizedPath === '/kundli-matching') {
    const values = {};
    for (const [client, provider] of [['girlCoordinates', 'girl_coordinates'], ['girlDob', 'girl_dob'],
      ['boyCoordinates', 'boy_coordinates'], ['boyDob', 'boy_dob']]) {
      if (params[client] != null && params[provider] != null && params[client] !== params[provider]) {
        return { valid: false, error: `Conflicting ${provider} parameters` };
      }
      values[provider] = params[client] ?? params[provider];
    }
    if (!isValidCoordinate(values.girl_coordinates) || !isValidCoordinate(values.boy_coordinates)) {
      return { valid: false, error: 'Invalid girl or boy coordinates' };
    }
    if (!isValidDateTime(values.girl_dob) || !isValidDateTime(values.boy_dob)) {
      return { valid: false, error: 'Invalid girl or boy datetime format' };
    }
    Object.assign(sanitizedParams, values);
  }

  return { valid: true, normalizedPath, sanitizedParams };
}

/**
 * Fetch and return the parsed body, heavily cached in Firestore.
 */
async function fetchProkeralaJsonWithCache(path, params, cacheKey, ttlHours = 6) {
  const db = getFirestore();
  const cacheRef = db.collection('shared_cache').doc(cacheKey);
  const cacheDoc = await cacheRef.get();
  
  if (cacheDoc.exists) {
     const data = cacheDoc.data();
     const fetchedAt = data.fetchedAt;
     // fetchedAtMs is a plain number written alongside the server timestamp, so the age
     // check never depends on how a sentinel was resolved.
     const fetchedMs = Number.isFinite(data.fetchedAtMs) ? data.fetchedAtMs
       : typeof fetchedAt?.toMillis === 'function'
         ? fetchedAt.toMillis()
         : (fetchedAt instanceof Date ? fetchedAt.getTime() : 0);
     const ageMs = Date.now() - fetchedMs;
     if (ageMs < ttlHours * 60 * 60 * 1000) {
        return data.payload;
     }
  }

  const payload = await fetchProkeralaJson(path, params);
  if (payload) {
    await cacheRef.set({
      payload,
      fetchedAt: FieldValue.serverTimestamp(),
      fetchedAtMs: Date.now(),
    });
  }
  return payload;
}

async function fetchProkeralaJson(path, params) {
  const token = await getProkeralaToken();
  if (!token) return null;

  const base = path.startsWith('/horoscope') ? 'https://api.prokerala.com/v2' : PROKERALA_BASE;
  const url = `${base}${path}?${new URLSearchParams(params).toString()}`;
  const upstream = await fetch(url, {
    headers: { Authorization: `Bearer ${token}` },
    // A slow provider must fail fast: the app gives up on a chart after 25 seconds.
    signal: AbortSignal.timeout(15_000),
  });
  if (!upstream.ok) {
    if (upstream.status === 401) {
      prokeralaToken = null;
      prokeralaTokenExpiry = 0;
    }
    console.error(`Prokerala ${path} failed:`, upstream.status);
    return null;
  }
  try {
    return await upstream.json();
  } catch (error) {
    console.error(`Prokerala ${path} JSON parse failed:`, error.message);
    return null;
  }
}

async function proxyProkerala(res, path, params) {
  const validation = validateProkeralaProxyRequest(path, params);
  if (!validation.valid) {
    return res.status(400).json({ error: validation.error });
  }

  const token = await getProkeralaToken();
  if (!token) {
    return res.status(503).json({ error: 'Astrology provider not configured' });
  }

  const url = `${PROKERALA_BASE}${validation.normalizedPath}?${new URLSearchParams(validation.sanitizedParams).toString()}`;
  const upstream = await fetch(url, {
    headers: { Authorization: `Bearer ${token}` },
    // A slow provider must fail fast: the app gives up on a chart after 25 seconds.
    signal: AbortSignal.timeout(15_000),
  });
  const text = await upstream.text();

  if (!upstream.ok) {
    if (upstream.status === 401) {
      prokeralaToken = null;
      prokeralaTokenExpiry = 0;
    }
    return res.status(upstream.status === 401 ? 503 : upstream.status)
      .json({ error: 'Astrology provider request failed' });
  }
  res.type('application/json').send(text);
}

module.exports = {
  getProkeralaToken,
  fetchProkeralaJson,
  fetchProkeralaJsonWithCache,
  proxyProkerala,
  validateProkeralaParams,
  validateProkeralaProxyRequest,
  isValidCoordinate,
  isValidDateTime
};
