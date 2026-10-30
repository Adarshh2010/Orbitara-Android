/**
 * API client for /api/admin.
 *
 * - Sends the Firebase ID token as a Bearer token on every call (refreshed by the SDK).
 * - 401 + reauth:true  -> asks the admin to confirm with Google (popup) and retries once.
 * - 401 otherwise      -> forces a token refresh and retries once, then signs out.
 * - In mock mode (?mock=1) requests go to js/mock.js instead of the network.
 */

export const API_BASE = '/api/admin';

export class ApiError extends Error {
  constructor(message, { status = 0, body = null } = {}) {
    super(message);
    this.status = status;
    this.body = body;
    this.missing = body && body.missing;
    this.reauth = !!(body && body.reauth);
  }
}

const cfg = {
  getToken: async () => null,
  onReauth: async () => false,   // resolves true when the admin re-signed in
  onSignedOut: () => {},
  mock: null,                    // async (method, path, query, body) => { status, body }
};

export function configureApi(options) {
  Object.assign(cfg, options);
}

export function isMock() {
  return !!cfg.mock;
}

function buildQuery(query) {
  if (!query) return '';
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(query)) {
    if (v == null || v === '') continue;
    p.set(k, String(v));
  }
  const s = p.toString();
  return s ? `?${s}` : '';
}

async function send(method, path, { query, body, forceRefresh = false } = {}) {
  if (cfg.mock) {
    const res = await cfg.mock(method, path, query || {}, body);
    return { status: res.status, data: res.body };
  }
  const token = await cfg.getToken(forceRefresh);
  const headers = { Accept: 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  let res;
  try {
    res = await fetch(`${API_BASE}${path}${buildQuery(query)}`, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined,
      credentials: 'omit',
      cache: 'no-store',
    });
  } catch (_) {
    throw new ApiError('Network error: the API could not be reached.', { status: 0 });
  }
  let data = null;
  const text = await res.text();
  if (text) {
    try { data = JSON.parse(text); } catch (_) {
      throw new ApiError('The API returned an invalid response. Check the backend deployment and try again.', { status: 502 });
    }
  }
  if (res.ok && (!data || typeof data !== 'object' || Array.isArray(data))) {
    throw new ApiError('The API returned no usable data. Try again or check the backend deployment.', { status: 502 });
  }
  return { status: res.status, data };
}

export async function request(method, path, opts = {}) {
  let { status, data } = await send(method, path, opts);

  if (status === 401) {
    if (data && data.reauth) {
      const ok = await cfg.onReauth(data.error);
      if (!ok) {
        const e = new ApiError('Sign-in confirmation was cancelled.', { status: 401, body: data });
        throw e;
      }
      ({ status, data } = await send(method, path, { ...opts, forceRefresh: true }));
    } else {
      ({ status, data } = await send(method, path, { ...opts, forceRefresh: true }));
      if (status === 401 && !(data && data.reauth)) {
        cfg.onSignedOut((data && data.error) || 'Session expired. Sign in again.');
      }
    }
  }

  if (status >= 200 && status < 300) return data == null ? {} : data;

  const message = (data && data.error) || defaultMessage(status);
  throw new ApiError(message, { status, body: data });
}

function defaultMessage(status) {
  if (status === 403) return 'You do not have permission for this.';
  if (status === 404) return 'Not found.';
  if (status === 429) return 'Too many requests. Wait a minute and try again.';
  if (status >= 500) return 'The server had a problem. It has been logged.';
  return `Request failed (${status}).`;
}

export const api = {
  get: (path, query) => request('GET', path, { query }),
  post: (path, body = {}, query) => request('POST', path, { body, query }),
  put: (path, body = {}) => request('PUT', path, { body }),
  del: (path, body) => request('DELETE', path, { body }),
};

export const enc = encodeURIComponent;
