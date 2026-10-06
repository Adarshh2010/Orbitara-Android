/**
 * Independent chart computation for the Control Center's engine tests.
 *
 * Uses astronomy-engine (MIT; VSOP87 planets, ELP/MPP02-derived Moon, ~1 arcminute) to
 * recompute what the app shows, so a provider or app regression shows up as a mismatch
 * against something that shares none of its code:
 *  - geocentric apparent ecliptic longitudes (true ecliptic of date) for the Sun, Moon and
 *    the five classical planets; retrograde from the sign of the daily motion;
 *  - mean lunar node (Meeus 47.7), Ketu opposite;
 *  - ascendant from apparent sidereal time and true obliquity
 *    (asc = atan2(cos θ, −(sin θ cos ε + tan φ sin ε)), θ = local apparent sidereal time);
 *  - Lahiri ayanamsa with the same linear model as the app's PlanetaryTransitEngine
 *    (23.85306° at J2000 + 0.0139552°/yr), so a disagreement is never the ayanamsa model;
 *  - whole-sign houses (the app's convention) or equal houses from the ascendant.
 */

const Astronomy = require('astronomy-engine');
const { ENGINE } = require('../engineVersion');

const SIGNS = ['Aries', 'Taurus', 'Gemini', 'Cancer', 'Leo', 'Virgo', 'Libra', 'Scorpio', 'Sagittarius', 'Capricorn', 'Aquarius', 'Pisces'];
const NAKSHATRAS = [
  'Ashwini', 'Bharani', 'Krittika', 'Rohini', 'Mrigashira', 'Ardra', 'Punarvasu', 'Pushya', 'Ashlesha',
  'Magha', 'Purva Phalguni', 'Uttara Phalguni', 'Hasta', 'Chitra', 'Swati', 'Vishakha', 'Anuradha', 'Jyeshtha',
  'Mula', 'Purva Ashadha', 'Uttara Ashadha', 'Shravana', 'Dhanishta', 'Shatabhisha', 'Purva Bhadrapada', 'Uttara Bhadrapada', 'Revati',
];
const PLANETS = ['Sun', 'Moon', 'Mercury', 'Venus', 'Mars', 'Jupiter', 'Saturn'];
const ASPECTS = [
  { name: 'conjunction', angle: 0, orb: 8 },
  { name: 'opposition', angle: 180, orb: 8 },
  { name: 'trine', angle: 120, orb: 7 },
  { name: 'square', angle: 90, orb: 7 },
  { name: 'sextile', angle: 60, orb: 5 },
];
const TOLERANCE_DEG = 1;

const norm360 = (x) => ((x % 360) + 360) % 360;
const rad = (d) => (d * Math.PI) / 180;
const deg = (r) => (r * 180) / Math.PI;
const round = (n, d = 2) => Math.round(n * 10 ** d) / 10 ** d;

/** Smallest angle between two longitudes, 0..180. */
function separation(a, b) {
  const d = Math.abs(norm360(a) - norm360(b)) % 360;
  return d > 180 ? 360 - d : d;
}

function julianDay(ms) {
  return ms / 86400000 + 2440587.5;
}

function lahiriAyanamsa(ms) {
  const years = (julianDay(ms) - 2451545.0) / 365.25;
  return ENGINE.ayanamsaFormula.j2000Deg + ENGINE.ayanamsaFormula.degPerYear * years;
}

function tropicalLongitude(body, date) {
  if (body === 'Sun') return Astronomy.SunPosition(date).elon;
  if (body === 'Moon') return Astronomy.EclipticGeoMoon(date).lon;
  return Astronomy.Ecliptic(Astronomy.GeoVector(Astronomy.Body[body], date, true)).elon;
}

/** Mean ascending lunar node, tropical (Meeus 47.7). */
function meanNode(ms) {
  const T = (julianDay(ms) - 2451545.0) / 36525;
  return norm360(125.0445479 - 1934.1362891 * T + 0.0020754 * T * T + (T ** 3) / 467441 - (T ** 4) / 60616000);
}

function ascendantTropical(date, latDeg, lonDeg) {
  const gast = Astronomy.SiderealTime(date); // hours
  const theta = rad(norm360(gast * 15 + lonDeg));
  const eps = rad(Astronomy.e_tilt(Astronomy.MakeTime(date)).tobl);
  const phi = rad(latDeg);
  const asc = Math.atan2(Math.cos(theta), -(Math.sin(theta) * Math.cos(eps) + Math.tan(phi) * Math.sin(eps)));
  const mc = Math.atan2(Math.sin(theta), Math.cos(theta) * Math.cos(eps));
  return { asc: norm360(deg(asc)), mc: norm360(deg(mc)) };
}

function describe(lon) {
  const l = norm360(lon);
  const signIndex = Math.floor(l / 30);
  const nakIndex = Math.floor(l / (360 / 27));
  const pada = Math.floor((l % (360 / 27)) / (360 / 108)) + 1;
  return {
    longitude: round(l, 4),
    sign: SIGNS[signIndex],
    signIndex,
    degree: round(l - signIndex * 30, 4),
    nakshatra: NAKSHATRAS[nakIndex],
    pada,
  };
}

/**
 * Parses { date: 'YYYY-MM-DD', time: 'HH:MM', lat, lon, tzOffset } into a UTC instant.
 * tzOffset: minutes east of UTC (330) or '+05:30'. Throws a readable error.
 */
function parseBirth(birth) {
  const b = birth || {};
  const problems = [];
  if (typeof b.date !== 'string' || !/^\d{4}-\d{2}-\d{2}$/.test(b.date)) problems.push('birth.date must be YYYY-MM-DD');
  if (typeof b.time !== 'string' || !/^([01]\d|2[0-3]):[0-5]\d(:[0-5]\d)?$/.test(b.time)) problems.push('birth.time must be HH:MM (24h)');
  const lat = Number(b.lat);
  const lon = Number(b.lon);
  if (!Number.isFinite(lat) || lat < -89.9 || lat > 89.9) problems.push('birth.lat must be between -89.9 and 89.9');
  if (!Number.isFinite(lon) || lon < -180 || lon > 180) problems.push('birth.lon must be between -180 and 180');
  let tz = null;
  if (typeof b.tzOffset === 'number') tz = b.tzOffset;
  else if (typeof b.tzOffset === 'string') {
    const m = /^([+-])(\d{2}):?(\d{2})$/.exec(b.tzOffset.trim());
    if (m) tz = (m[1] === '-' ? -1 : 1) * (Number(m[2]) * 60 + Number(m[3]));
    else if (/^-?\d+(\.\d+)?$/.test(b.tzOffset.trim())) tz = Number(b.tzOffset);
  }
  if (tz === null || !Number.isFinite(tz) || tz < -720 || tz > 840) problems.push('birth.tzOffset must be minutes east of UTC (e.g. 330) or "+05:30"');
  if (problems.length) throw Object.assign(new Error(problems[0]), { status: 400, problems });
  const time = b.time.length === 5 ? `${b.time}:00` : b.time;
  const localMs = Date.parse(`${b.date}T${time}Z`);
  if (!Number.isFinite(localMs)) throw Object.assign(new Error('birth.date is not a real date'), { status: 400, problems: ['birth.date is not a real date'] });
  const year = Number(b.date.slice(0, 4));
  if (year < 1700 || year > 2200) throw Object.assign(new Error('birth.date must be between 1700 and 2200'), { status: 400, problems: ['birth.date must be between 1700 and 2200'] });
  return { utcMs: localMs - tz * 60000, lat, lon, tzOffsetMinutes: tz, date: b.date, time: time.slice(0, 5) };
}

function offsetString(minutes) {
  const sign = minutes < 0 ? '-' : '+';
  const m = Math.abs(Math.round(minutes));
  return `${sign}${String(Math.floor(m / 60)).padStart(2, '0')}:${String(m % 60).padStart(2, '0')}`;
}

/** Positions of the seven planets and the nodes at an instant, in the engine's zodiac. */
function positionsAt(ms, { zodiac = ENGINE.zodiac } = {}) {
  const date = new Date(ms);
  const ayan = zodiac === 'sidereal' ? lahiriAyanamsa(ms) : 0;
  const out = [];
  for (const body of PLANETS) {
    const lon = tropicalLongitude(body, date);
    const before = tropicalLongitude(body, new Date(ms - 12 * 3600 * 1000));
    const after = tropicalLongitude(body, new Date(ms + 12 * 3600 * 1000));
    let speed = after - before;
    if (speed > 180) speed -= 360;
    if (speed < -180) speed += 360;
    out.push({ body, tropical: lon, lon: norm360(lon - ayan), speedDegPerDay: round(speed, 4), retrograde: speed < 0 });
  }
  const rahu = meanNode(ms);
  out.push({ body: 'Rahu', tropical: rahu, lon: norm360(rahu - ayan), speedDegPerDay: -0.053, retrograde: true });
  out.push({ body: 'Ketu', tropical: norm360(rahu + 180), lon: norm360(rahu + 180 - ayan), speedDegPerDay: -0.053, retrograde: true });
  return { ayanamsa: ayan, positions: out };
}

function aspectBetween(a, b, orbScale = 1) {
  const sep = separation(a, b);
  for (const asp of ASPECTS) {
    const orb = Math.abs(sep - asp.angle);
    if (orb <= asp.orb * orbScale) return { aspect: asp.name, orb: round(orb, 2) };
  }
  return null;
}

function computeAspects(placements) {
  const list = placements.filter((p) => PLANETS.includes(p.body));
  const out = [];
  for (let i = 0; i < list.length; i += 1) {
    for (let j = i + 1; j < list.length; j += 1) {
      const hit = aspectBetween(list[i].longitude, list[j].longitude);
      if (hit) out.push({ a: list[i].body, b: list[j].body, ...hit });
    }
  }
  return out.sort((x, y) => x.orb - y.orb);
}

/**
 * Full independent chart.
 * @returns {{ placements, ascendant, midheaven, houses, aspects, ayanamsa, utc }}
 */
function computeChart(birth, { houseSystem = ENGINE.houseSystem, zodiac = ENGINE.zodiac } = {}) {
  const p = parseBirth(birth);
  const date = new Date(p.utcMs);
  const { ayanamsa, positions } = positionsAt(p.utcMs, { zodiac });
  const { asc, mc } = ascendantTropical(date, p.lat, p.lon);
  const ascLon = norm360(asc - ayanamsa);
  const ascendant = { body: 'Ascendant', ...describe(ascLon), source: 'independent' };
  const houseOf = (lon) => (houseSystem === 'equal'
    ? Math.floor(norm360(lon - ascLon) / 30) + 1
    : ((Math.floor(norm360(lon) / 30) - ascendant.signIndex + 12) % 12) + 1);
  const placements = positions.map((x) => ({
    body: x.body,
    ...describe(x.lon),
    retrograde: x.retrograde,
    house: houseOf(x.lon),
    source: 'independent',
  }));
  const houses = [];
  for (let h = 1; h <= 12; h += 1) {
    const cusp = houseSystem === 'equal' ? norm360(ascLon + (h - 1) * 30) : ((ascendant.signIndex + h - 1) % 12) * 30;
    houses.push({ house: h, sign: SIGNS[Math.floor(cusp / 30)], cusp: round(cusp, 4) });
  }
  return {
    utc: new Date(p.utcMs).toISOString(),
    zodiac,
    houseSystem,
    ayanamsa: zodiac === 'sidereal' ? round(ayanamsa, 4) : 0,
    placements,
    ascendant,
    midheaven: describe(norm360(mc - ayanamsa)),
    houses,
    aspects: computeAspects(placements),
    parsed: p,
  };
}

/** Today's transits, and transit-to-natal aspects within a 3° orb when natal placements are given. */
function computeTransits(nowMs, natalPlacements = [], { zodiac = ENGINE.zodiac } = {}) {
  const { positions } = positionsAt(nowMs, { zodiac });
  const transits = positions.map((x) => ({ body: x.body, ...describe(x.lon), retrograde: x.retrograde }));
  for (const t of transits) {
    t.toNatal = [];
    if (!PLANETS.includes(t.body)) continue;
    for (const n of natalPlacements) {
      if (!PLANETS.includes(n.body) && n.body !== 'Ascendant') continue;
      const sep = separation(t.longitude, n.longitude);
      for (const asp of ASPECTS) {
        const orb = Math.abs(sep - asp.angle);
        if (orb <= 3) t.toNatal.push({ natal: n.body, aspect: asp.name, orb: round(orb, 2) });
      }
    }
  }
  return { at: new Date(nowMs).toISOString(), transits };
}

const PROVIDER_NAMES = {
  sun: 'Sun', moon: 'Moon', mercury: 'Mercury', venus: 'Venus', mars: 'Mars', jupiter: 'Jupiter', saturn: 'Saturn',
  rahu: 'Rahu', ketu: 'Ketu', ascendant: 'Ascendant', lagna: 'Ascendant',
};

/** Normalizes a Prokerala /planet-position body to [{ body, longitude, sign, degree }]. */
function parseProviderPlacements(json) {
  const list = json && json.data && Array.isArray(json.data.planet_position) ? json.data.planet_position : [];
  const out = [];
  for (const p of list) {
    const body = PROVIDER_NAMES[String(p.name || '').toLowerCase()];
    if (!body) continue;
    let lon = Number(p.longitude);
    if (!Number.isFinite(lon)) {
      // The app's own reconstruction (AstrologyApiClient.toNatalChart).
      const pos = Number(p.position);
      const d = Number(p.degree);
      if (!Number.isFinite(pos) || !Number.isFinite(d)) continue;
      lon = (pos - 1) * 30 + d;
    }
    out.push({ body, ...describe(lon), retrograde: p.is_retrograde === true, source: 'provider' });
  }
  return out;
}

/**
 * Fetches the provider chart when Prokerala credentials exist. Never throws.
 * @returns {Promise<{ status: 'ok'|'not_connected'|'error', placements: [], hint? }>}
 */
async function fetchProviderPlacements(birth, astrologyService) {
  try {
    const p = parseBirth(birth);
    const token = await astrologyService.getProkeralaToken();
    if (!token) return { status: 'not_connected', placements: [], hint: 'Set ASTROLOGY_CLIENT_ID / ASTROLOGY_CLIENT_SECRET to compare with Prokerala.' };
    const params = {
      datetime: `${p.date}T${p.time}:00${offsetString(p.tzOffsetMinutes)}`,
      coordinates: `${p.lat.toFixed(4)},${p.lon.toFixed(4)}`,
      ayanamsa: String(ENGINE.providerAyanamsaId),
    };
    const json = await Promise.race([
      astrologyService.fetchProkeralaJson('/planet-position', params),
      new Promise((resolve) => setTimeout(() => resolve('__timeout__'), 12000)),
    ]);
    if (json === '__timeout__') return { status: 'error', placements: [], hint: 'Provider timed out' };
    if (!json) return { status: 'error', placements: [], hint: 'Provider returned no data' };
    return { status: 'ok', placements: parseProviderPlacements(json) };
  } catch (error) {
    return { status: 'error', placements: [], hint: String(error.message || 'provider error').slice(0, 200) };
  }
}

/**
 * Compares expected signs (and the provider, when present) with the independent chart.
 * Bodies listed in `expected` must match by sign; independent vs provider must agree within
 * TOLERANCE_DEG for every body both computed.
 */
function compare(chart, expected = {}, providerPlacements = []) {
  const indep = new Map([...chart.placements, chart.ascendant].map((p) => [p.body, p]));
  const prov = new Map(providerPlacements.map((p) => [p.body, p]));
  const bodies = new Set([...Object.keys(expected || {}), ...prov.keys()]);
  const rows = [];
  for (const body of bodies) {
    const i = indep.get(body);
    const pv = prov.get(body);
    const exp = expected ? expected[body] : undefined;
    const deltaDeg = i && pv ? round(separation(i.longitude, pv.longitude), 3) : null;
    let match = true;
    if (exp !== undefined && i && i.sign !== exp) match = false;
    if (exp !== undefined && pv && pv.sign !== exp) match = false;
    if (deltaDeg !== null && deltaDeg > TOLERANCE_DEG) match = false;
    if (exp !== undefined && !i) match = false;
    rows.push({
      body,
      expected: exp ?? null,
      independent: i ? `${i.sign} ${i.degree.toFixed(2)}°` : null,
      provider: pv ? `${pv.sign} ${pv.degree.toFixed(2)}°` : null,
      deltaDeg,
      match,
    });
  }
  return { comparison: rows, passed: rows.every((r) => r.match), toleranceDeg: TOLERANCE_DEG };
}

/**
 * Seed charts. Expected signs are sidereal (Lahiri), the engine's zodiac, computed with
 * astronomy-engine itself and cross-checked against the published charts named in each note
 * (asserted again in src/admin/controlCenterB.test.js). Margins to the nearest sign boundary
 * (independent computation, Oct 2026): J2000 Sun 13.5°, Moon 10.5°; Einstein Sun 1.3° (a
 * deliberate near-cusp case: it catches an ayanamsa off by more than ~1.3°), Moon 7.6°,
 * Ascendant 10.5°; Gandhi Sun 13.1°, Moon 2.1°, Ascendant 4.5°.
 * Times are local mean time at the birthplace, as recorded (tzOffset = longitude × 4 min).
 */
const SEED_TESTS = [
  {
    id: 'seed_j2000',
    name: 'J2000.0 epoch, Greenwich (2000-01-01 12:00 UTC)',
    birth: { date: '2000-01-01', time: '12:00', lat: 51.4779, lon: -0.0015, tzOffset: 0 },
    expected: { Sun: 'Sagittarius', Moon: 'Libra' },
    note: 'Tropical Sun 280.37°, Moon 223.32° (standard reference values); Lahiri 23.85° → Sun 256.5° Sagittarius, Moon 199.5° Libra.',
  },
  {
    id: 'seed_einstein',
    name: 'Albert Einstein, Ulm (1879-03-14 11:30 LMT)',
    birth: { date: '1879-03-14', time: '11:30', lat: 48.4011, lon: 9.9876, tzOffset: 40 },
    expected: { Sun: 'Pisces', Moon: 'Scorpio', Ascendant: 'Gemini' },
    note: 'Tropical Sun 23.5° Pisces, Moon 14.5° Sagittarius (Rodden AA data); sidereal: Sun 1° Pisces, Moon in Scorpio, Gemini lagna, as in published Vedic charts.',
  },
  {
    id: 'seed_gandhi',
    name: 'Mahatma Gandhi, Porbandar (1869-10-02 07:12 LMT)',
    birth: { date: '1869-10-02', time: '07:12', lat: 21.6417, lon: 69.6293, tzOffset: 279 },
    expected: { Sun: 'Virgo', Moon: 'Cancer', Ascendant: 'Libra' },
    note: 'Classical kundali: Libra lagna, Sun in Virgo, Moon in Cancer (sidereal).',
  },
];

module.exports = {
  SIGNS,
  NAKSHATRAS,
  PLANETS,
  ASPECTS,
  TOLERANCE_DEG,
  SEED_TESTS,
  lahiriAyanamsa,
  meanNode,
  separation,
  parseBirth,
  positionsAt,
  computeChart,
  computeTransits,
  computeAspects,
  parseProviderPlacements,
  fetchProviderPlacements,
  compare,
  offsetString,
};
