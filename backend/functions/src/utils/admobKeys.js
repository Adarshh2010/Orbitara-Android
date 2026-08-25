let cachedKeys = null;
let keysExpiry = 0;

/**
 * Fetches and caches AdMob verifier keys.
 * Caches for 24 hours as recommended by Google.
 */
async function fetchAdMobKeys() {
  const now = Date.now();
  if (cachedKeys && now < keysExpiry) {
    return cachedKeys;
  }

  try {
    const response = await fetch('https://www.gstatic.com/admob/reward/verifier-keys.json', {
      signal: AbortSignal.timeout(10_000)
    });
    
    if (!response.ok) {
      throw new Error(`Failed to fetch AdMob keys: ${response.status}`);
    }

    const data = await response.json();
    if (!data || !Array.isArray(data.keys)) {
      throw new Error('Invalid AdMob keys payload');
    }

    cachedKeys = data.keys;
    // Cache for 24 hours
    keysExpiry = now + 24 * 60 * 60 * 1000;
    
    return cachedKeys;
  } catch (error) {
    console.error('fetchAdMobKeys error:', error.message);
    // If fetch fails but we have stale keys, return them rather than failing everything
    if (cachedKeys) return cachedKeys;
    return [];
  }
}

module.exports = {
  fetchAdMobKeys
};
