'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { registerDailyHoroscopeRoutes } = require('../../dailyHoroscope');

function day(offset = 0) {
  const now = new Date();
  return new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() + offset)).toISOString().slice(0, 10);
}

function harness() {
  const routes = new Map();
  const store = new Map();
  const calls = { reads: 0, writes: 0, models: 0 };
  const forbidden = () => { calls.writes += 1; throw new Error('Published reads must not write'); };
  let failRead = false;
  const deps = {
    db: {
      collection: (collection) => ({ doc: (id) => ({
        get: async () => { calls.reads += 1; if (failRead) throw new Error('fixture outage'); const value = store.get(`${collection}/${id}`); return { exists: Boolean(value), data: () => value }; },
        set: forbidden,
      }) }),
      runTransaction: forbidden,
    },
    perUserLimiter: (_req, _res, next) => next(),
    hasServiceKey: () => false,
    verifyAuthenticatedRequest: (req, res, next) => req.headers.authorization === 'Bearer valid' ? next() : res.status(401).json({ error: 'Unauthorized' }),
    generateOracleResponse: async () => { calls.models += 1; throw new Error('Must not generate'); },
    generateWithGemini: async () => { calls.models += 1; throw new Error('Must not generate'); },
    fetchProkeralaJson: forbidden,
  };
  registerDailyHoroscopeRoutes({ get: (path, ...handlers) => routes.set(path, handlers), post: () => {} }, deps);
  async function request(query, headers = {}) {
    const req = { query, headers };
    const result = { status: 200 };
    const res = { status(code) { result.status = code; return this; }, json(body) { result.body = body; return this; } };
    const handlers = routes.get('/horoscope/published');
    async function step(index) { if (index < handlers.length) await handlers[index](req, res, () => step(index + 1)); }
    await step(0);
    assert.equal(calls.writes, 0); assert.equal(calls.models, 0);
    return result;
  }
  return { store, calls, request, fail: () => { failRead = true; } };
}

test('published route reads ready words without generating, including today and yesterday', async () => {
  const h = harness();
  for (const offset of [0, -1, -2, -6, -8]) {
    const date = day(offset);
    h.store.set(`dailyHoroscopes/${date}_taurus`, { status: 'ready', sign: 'taurus', dateId: date, headline: 'Kept headline', text: 'The words from that day.', internalSecret: 'never public' });
    const result = await h.request({ sign: 'Taurus', date });
    assert.equal(result.status, 200);
    assert.equal(result.body.text, 'The words from that day.');
    assert.equal(result.body.archived, true);
    assert.equal(result.body.internalSecret, undefined);
  }
  assert.equal(h.calls.reads, 5);
});

test('missing, unfinished and empty days remain missing without creating a document', async () => {
  const h = harness();
  for (const value of [null, { status: 'generating', text: 'Partial' }, { status: 'failed' }, { status: 'ready', text: '' }, { status: 'ready', text: 'Reply with strictly 150 words' }]) {
    if (value) h.store.set(`dailyHoroscopes/${day(-1)}_aries`, value);
    else h.store.clear();
    const before = h.store.size;
    const result = await h.request({ sign: 'aries', date: day(-1) });
    assert.equal(result.status, 404);
    assert.equal(h.store.size, before);
  }
});

test('invalid signs/dates are rejected before storage and optional auth retains its rules', async () => {
  const h = harness();
  for (const query of [{ sign: 'bogus', date: day(-1) }, { sign: 'aries', date: '2026-02-30' }, { sign: 'aries' }, { sign: 'aries', date: day(-30) }, { sign: 'aries', date: day(4) }]) {
    assert.equal((await h.request(query)).status, 400);
  }
  assert.equal(h.calls.reads, 0);
  assert.equal((await h.request({ sign: 'aries', date: day(-1) }, { authorization: 'Bearer invalid' })).status, 401);
  assert.equal(h.calls.reads, 0);
  assert.equal((await h.request({ sign: 'aries', date: day(-1) }, { authorization: 'Bearer valid' })).status, 404);
});

test('a storage outage returns 503 rather than substituting a new reading', async () => {
  const h = harness(); h.fail();
  assert.equal((await h.request({ sign: 'aries', date: day(-1) })).status, 503);
});
