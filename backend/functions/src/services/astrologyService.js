const { getFirestore, FieldValue } = require('firebase-admin/firestore');

const PROKERALA_BASE = 'https://api.prokerala.com/v2/astrology';
let prokeralaToken = null;
let prokeralaTokenExpiry = 0;

async function getProkeralaToken() {
  const clientId = process.env.ASTROLOGY_CLIENT_ID;
  const clientSecret = process.env.ASTROLOGY_CLIENT_SECRET;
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
    body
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
const COORD_RE = /^-?\d{1,3}(\.\d+)?,-?\d{1,3}(\.\d+)?$/;
const DATETIME_RE = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}([+-]\d{2}:\d{2}|Z)?$/;

function validateProkeralaParams(params) {
  if (params.coordinates && !COORD_RE.test(params.coordinates)) return false;
  if (params.datetime && !DATETIME_RE.test(params.datetime)) return false;
  if (params.ayanamsa && !/^\d$/.test(params.ayanamsa)) return false;
  return true;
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
     const ageMs = Date.now() - (data.fetchedAt?.toMillis() || 0);
     if (ageMs < ttlHours * 60 * 60 * 1000) {
        return data.payload;
     }
  }

  const payload = await fetchProkeralaJson(path, params);
  if (payload) {
    await cacheRef.set({
      payload,
      fetchedAt: FieldValue.serverTimestamp()
    });
  }
  return payload;
}

async function fetchProkeralaJson(path, params) {
  const token = await getProkeralaToken();
  if (!token) return null;

  const url = `${PROKERALA_BASE}${path}?${new URLSearchParams(params).toString()}`;
  const upstream = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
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
  if (!validateProkeralaParams(params)) {
    return res.status(400).json({ error: 'Malformed coordinates or datetime' });
  }

  const token = await getProkeralaToken();
  if (!token) {
    return res.status(503).json({ error: 'Astrology provider not configured' });
  }

  const url = `${PROKERALA_BASE}${path}?${new URLSearchParams(params).toString()}`;
  const upstream = await fetch(url, { headers: { Authorization: `Bearer ${token}` } });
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
  validateProkeralaParams
};
