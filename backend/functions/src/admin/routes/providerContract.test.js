const test = require('node:test');
const assert = require('node:assert/strict');
const { boot, account, installFetch, jsonResponse } = require('./a2TestHarness');

// Contract: https://api.prokerala.com/spec/astrology.v2.yaml
// Match exactly the camelCase bodies sent by AstrologyApiClient in installed Android builds.
test('installed-app chart and matching payloads produce the required provider query parameters', async (t) => {
  process.env.ASTROLOGY_CLIENT_ID = 'fixture-client';
  process.env.ASTROLOGY_CLIENT_SECRET = 'fixture-secret';
  const outbound = installFetch({
    'https://api.prokerala.com/token': async () => jsonResponse(200, { access_token: 'fixture-token', expires_in: 3600 }),
    'https://api.prokerala.com/v2/astrology/planet-position': async (url) => {
      const q = new URL(url).searchParams;
      const valid = q.get('ayanamsa') === '1' && q.get('datetime') === '1994-08-01T10:00:00+05:30' && q.get('coordinates') === '28.61,77.21';
      return jsonResponse(valid ? 200 : 400, valid ? { status: 'ok', data: { planet_position: [{ name: 'Sun' }] } } : { status: 'error' });
    },
    'https://api.prokerala.com/v2/astrology/kundli-matching': async (url) => {
      const q = new URL(url).searchParams;
      const valid = q.get('ayanamsa') === '1' && q.get('girl_coordinates') === '28.61,77.21'
        && q.get('girl_dob') === '1995-05-12T10:30:00+05:30' && q.get('boy_coordinates') === '19.07,72.88'
        && q.get('boy_dob') === '1994-08-20T14:15:00+05:30' && !q.has('girlCoordinates') && !q.has('boyDob');
      return jsonResponse(valid ? 200 : 400, valid ? { status: 'ok', data: { guna_milan: { total_points: 28, maximum_points: 36 } } } : { status: 'error' });
    },
  });
  const app = await boot(account('reader'));
  t.after(async () => { await app.close(); outbound.restore(); delete process.env.ASTROLOGY_CLIENT_ID; delete process.env.ASTROLOGY_CLIENT_SECRET; });
  const call = (route, body) => app.call('POST', `/astrology/${route}`, { token: 'uid:reader', body });
  const chartBody = { coordinates: '28.61,77.21', datetime: '1994-08-01T10:00:00+05:30' };
  const chart = await call('planet-position', chartBody);
  assert.equal(chart.status, 200, chart.raw);
  assert.equal(chart.body.data.planet_position[0].name, 'Sun');
  assert.equal((await call('planet-position', { ...chartBody, ayanamsa: 1 })).status, 200);
  assert.equal(outbound.calls.filter((c) => c.url.includes('/planet-position')).length, 1, 'omitted and explicit Lahiri share the canonical cache key');
  const match = await call('kundli-matching', { girlCoordinates: '28.61,77.21', girlDob: '1995-05-12T10:30:00+05:30',
    boyCoordinates: '19.07,72.88', boyDob: '1994-08-20T14:15:00+05:30' });
  assert.equal(match.status, 200, match.raw);
  assert.equal(match.body.data.guna_milan.total_points, 28);
  const service = require('../../services/astrologyService');
  const snake = service.validateProkeralaProxyRequest('kundli-matching', {
    girl_coordinates: '28.61,77.21', girl_dob: '1995-05-12T10:30:00+05:30', boy_coordinates: '19.07,72.88', boy_dob: '1994-08-20T14:15:00+05:30',
  });
  assert.equal(snake.valid, true);
  assert.equal(snake.sanitizedParams.ayanamsa, '1');
  assert.equal(service.validateProkeralaProxyRequest('kundli-matching', { ...snake.sanitizedParams, girlCoordinates: '0,0' }).valid, false);
  assert.equal((await call('planet-position', { ...chartBody, ayanamsa: 999 })).status, 400);
  assert.equal((await call('planet-position', { ...chartBody, ayanamsa: [1] })).status, 400);
});
