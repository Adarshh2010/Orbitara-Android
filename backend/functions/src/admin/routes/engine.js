/**
 * Astrology engine (engine.read / engine.test): what the product computes, and test charts
 * recomputed independently (services/engineService.js) and, when configured, by the provider.
 */

const crypto = require('node:crypto');
const { getFirestore } = require('firebase-admin/firestore');
const engineService = require('../../services/engineService');
const astrologyService = require('../../services/astrologyService');
const { ENGINE, CALCULATION_VERSION } = require('../../engineVersion');
const { validator, handleValidation } = require('../controlUtil');

function validateExpected(expected, v) {
  if (expected === undefined || expected === null) return {};
  if (typeof expected !== 'object' || Array.isArray(expected)) {
    v.fail('expected must be an object like { "Sun": "Leo" }');
    return {};
  }
  const bodies = [...engineService.PLANETS, 'Rahu', 'Ketu', 'Ascendant'];
  const out = {};
  for (const [body, sign] of Object.entries(expected)) {
    if (!bodies.includes(body)) v.fail(`expected.${body.slice(0, 20)} is not a body (${bodies.join(', ')})`);
    else if (!engineService.SIGNS.includes(sign)) v.fail(`expected.${body} must be a sign name like Leo`);
    else out[body] = sign;
  }
  return out;
}

async function ensureSeedTests() {
  const col = getFirestore().collection('engine_tests');
  const any = await col.limit(1).get();
  if (!any.empty) return;
  const batch = getFirestore().batch();
  for (const t of engineService.SEED_TESTS) {
    batch.set(col.doc(t.id), { ...t, seeded: true, createdAtMs: Date.now(), createdBy: 'seed' });
  }
  await batch.commit();
}

async function runChart(birth, expected) {
  const chart = engineService.computeChart(birth);
  const provider = await engineService.fetchProviderPlacements(birth, astrologyService);
  const { comparison, passed, toleranceDeg } = engineService.compare(chart, expected, provider.placements);
  const transits = engineService.computeTransits(Date.now(), [...chart.placements, chart.ascendant]);
  return {
    placements: [...chart.placements, ...provider.placements],
    ascendant: chart.ascendant,
    midheaven: chart.midheaven,
    houses: chart.houses,
    aspects: chart.aspects,
    transits: transits.transits,
    transitsAt: transits.at,
    comparison,
    passed,
    toleranceDeg,
    provider: { status: provider.status, hint: provider.hint || null, count: provider.placements.length },
    utc: chart.utc,
    zodiac: chart.zodiac,
    ayanamsaDeg: chart.ayanamsa,
    houseSystem: chart.houseSystem,
    calculationVersion: CALCULATION_VERSION,
  };
}

function register(router, kit) {
  const { requirePermission, audit, safe } = kit;

  router.get('/engine', requirePermission('engine.read'), safe(async (req, res) => {
    const providerConfigured = Boolean(process.env.ASTROLOGY_CLIENT_ID && process.env.ASTROLOGY_CLIENT_SECRET
      && process.env.ASTROLOGY_CLIENT_ID !== 'NO_API_KEY');
    res.json({
      zodiac: ENGINE.zodiac,
      ayanamsa: ENGINE.ayanamsa,
      houseSystem: ENGINE.houseSystem,
      ephemeris: ENGINE.ephemeris,
      calculationVersion: CALCULATION_VERSION,
      timezoneDb: ENGINE.timezoneDb,
      provider: ENGINE.provider,
      providerConfigured,
      notes: [
        `Provider calls use ayanamsa=${ENGINE.providerAyanamsaId} (Lahiri).`,
        `On-device ayanamsa model: ${ENGINE.ayanamsaFormula.j2000Deg}° at J2000 + ${ENGINE.ayanamsaFormula.degPerYear}°/yr.`,
        `Nodes: ${ENGINE.nodes}.`,
        ENGINE.westernReports,
        ENGINE.independentCheck,
        'The on-device fallback chart leaves nakshatras blank; the provider supplies them.',
      ],
    });
  }));

  router.get('/engine/tests', requirePermission('engine.read'), safe(async (req, res) => {
    await ensureSeedTests();
    const snap = await getFirestore().collection('engine_tests').limit(200).get();
    const items = snap.docs.map((d) => {
      const t = d.data();
      return {
        id: d.id,
        name: t.name,
        birth: t.birth,
        expected: t.expected || {},
        note: t.note || null,
        lastRun: t.lastRun || null,
      };
    }).sort((a, b) => a.name.localeCompare(b.name));
    res.json({ items, nextCursor: null, total: items.length });
  }));

  router.post('/engine/tests', requirePermission('engine.test'), safe(async (req, res) => {
    const body = req.body || {};
    let test;
    try {
      const v = validator();
      const name = v.str(body.name, 'name', { required: true, max: 120 });
      const expected = validateExpected(body.expected, v);
      const note = v.str(body.note, 'note', { max: 500 });
      v.done();
      const p = engineService.parseBirth(body.birth);
      test = {
        name,
        expected,
        note: note || null,
        birth: { date: p.date, time: p.time, lat: p.lat, lon: p.lon, tzOffset: p.tzOffsetMinutes },
      };
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      if (error.status === 400) return res.status(400).json({ error: error.message, problems: error.problems });
      throw error;
    }
    const id = typeof body.id === 'string' && /^[A-Za-z0-9_-]{1,40}$/.test(body.id) ? body.id : `t_${crypto.randomBytes(5).toString('hex')}`;
    const ref = getFirestore().collection('engine_tests').doc(id);
    const prev = await ref.get();
    await ref.set({ ...(prev.exists ? prev.data() : {}), ...test, updatedAtMs: Date.now(), updatedBy: req.admin.email });
    // Birth data of a test chart is a fixture, not a user's; still only the name is audited.
    await audit(req, 'engine.test.save', { target: `engine_test:${id}`, meta: { name: test.name } });
    return res.status(prev.exists ? 200 : 201).json({ id, ...test });
  }));

  router.post('/engine/run', requirePermission('engine.test'), safe(async (req, res) => {
    const body = req.body || {};
    let birth = body.birth;
    let expected;
    let testRef = null;
    try {
      if (body.testId !== undefined) {
        if (typeof body.testId !== 'string' || !/^[A-Za-z0-9_-]{1,40}$/.test(body.testId)) return res.status(400).json({ error: 'testId is invalid' });
        testRef = getFirestore().collection('engine_tests').doc(body.testId);
        const t = await testRef.get();
        if (!t.exists) return res.status(404).json({ error: 'No test chart with that id' });
        birth = t.data().birth;
        expected = t.data().expected || {};
      } else {
        const v = validator();
        expected = validateExpected(body.expected, v);
        v.done();
      }
      engineService.parseBirth(birth);
    } catch (error) {
      if (handleValidation(res, error)) return undefined;
      if (error.status === 400) return res.status(400).json({ error: error.message, problems: error.problems });
      throw error;
    }
    const result = await runChart(birth, expected);
    if (testRef) {
      await testRef.set({
        lastRun: {
          at: new Date().toISOString(),
          passed: result.passed,
          results: result.comparison,
          provider: result.provider.status,
          calculationVersion: CALCULATION_VERSION,
        },
      }, { merge: true });
    }
    return res.json(result);
  }));
}

module.exports = { register, runChart };
