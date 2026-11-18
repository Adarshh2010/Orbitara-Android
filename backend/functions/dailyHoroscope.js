'use strict';

/**
 * One daily horoscope per zodiac sign, shared by every user of that sign.
 *
 * WHY THIS EXISTS
 *
 * The reading used to be generated on the device, once per user, per day. Each reveal cost
 * three Prokerala calls (daily horoscope, current sky for the ring scores, live transits for
 * the prompt context) plus one AI completion. That is ~4 upstream calls per daily active
 * user: at 10k DAU, 40,000 calls a day to say twelve different things.
 *
 * A sun-sign horoscope is not a personal document. Every Taurus gets the same reading on
 * every site that publishes one, including the ones this app competes with, because the
 * input — "the sky today, viewed from Taurus" — has exactly twelve values. Generating it per
 * user paid N times for 12 answers and made them *inconsistent*: two Taurus users comparing
 * phones saw different predictions for the same day, which reads as made up, because it is.
 *
 * So it is generated once per sign per day, server-side, and cached in Firestore:
 *
 *   dailyTransits/{date}            one ephemeris call, reused by all twelve signs
 *   dailyHoroscopes/{date}_{sign}   one AI call + one Prokerala call per sign
 *
 * Steady-state upstream cost is 12 AI + 12 Prokerala horoscope + 1 ephemeris = 25 calls per
 * day for the entire user base, regardless of how many users there are. Every user read after
 * the first is a single Firestore document get, and the client caches that locally for the
 * rest of the day (see DailyHoroscopeRepository), so the common case is zero network.
 *
 * WHAT THIS DELIBERATELY DOES NOT DO
 *
 * It does not personalise. The old prompt included the reader's name, age, natal chart and
 * dasha, which is genuinely better content — and is why the *personal* layer did not move
 * here. It stayed on the device, where the cached chart and the locally computed Vimshottari
 * timeline already are, and costs nothing to render. Shared text is shared; personal text is
 * local. Nothing in between needs a per-user API call.
 *
 * This endpoint is also unmetered: it does not spend credits and does not draw on the
 * per-user ephemeris quota, because serving it costs nothing per user. Charging for a
 * Firestore read would be charging for the cache.
 */

const { HEADLINE_RULE, ensureConcreteHeadline } = require('./src/services/headlineGuard');
const { RELATABLE_TRUTHS } = require('./src/services/relatableTruths');

const ZODIAC_SIGNS = [
  'aries', 'taurus', 'gemini', 'cancer', 'leo', 'virgo',
  'libra', 'scorpio', 'sagittarius', 'capricorn', 'aquarius', 'pisces',
];

const SIGN_LABEL = Object.fromEntries(
  ZODIAC_SIGNS.map((s) => [s, s.charAt(0).toUpperCase() + s.slice(1)])
);

/** How long a generation claim is honoured before another worker may retry it. */
const LEASE_MS = 45_000;

/** How long a request will wait on someone else's in-flight generation. */
const WAIT_TIMEOUT_MS = 8_000;
const WAIT_POLL_MS = 600;

/** Fourteen previous readings plus the current day for repetition context. */
const RETAIN_DAYS = 15;

/**
 * Reference frame for the shared transit snapshot.
 *
 * Noon UTC at 0,0. The observer position is arbitrary *because nothing observer-dependent is
 * used*: only the geocentric sidereal longitude of each body, which is the same from every
 * point on Earth to far better precision than a sign boundary. The Ascendant and Midheaven
 * are the two rows that would depend on it, and both are dropped in [usablePlanets] rather
 * than left in to be silently wrong for everyone but a fictional observer in the Gulf of
 * Guinea.
 */
const SNAPSHOT_COORDINATES = '0,0';
const SNAPSHOT_TIME = 'T12:00:00+00:00';

/**
 * Contribution of each transiting body, before house weighting.
 *
 * Classical benefic/malefic assignment. The magnitudes are a deliberate simplification —
 * this drives progress bars, not a prediction — but the signs are not arbitrary: a Jupiter
 * transit lifting the house it occupies and a Saturn transit weighing on it is the one thing
 * every school of this agrees about.
 *
 * The Sun is mildly positive here (vitality, visibility) rather than malefic, which is the
 * usual treatment for gochara as opposed to natal affliction.
 */
const PLANET_WEIGHT = {
  jupiter: 0.22,
  venus: 0.18,
  mercury: 0.12,
  moon: 0.10,
  sun: 0.06,
  mars: -0.10,
  ketu: -0.08,
  rahu: -0.10,
  saturn: -0.14,
};

/**
 * Which houses feed which life area, counted *from the sign* — gochara, not the natal chart.
 *
 * A negative multiplier means occupancy works against the category: a body in the 6th or 8th
 * counting from the sign pulls physique and health down rather than up. This is why twelve
 * signs get twelve different score sets from one sky: the planets do not move, the house
 * numbering does.
 */
const CATEGORY_HOUSES = {
  physique: { 1: 1.0, 6: -0.6, 8: -0.4 },
  status: { 10: 1.0, 1: 0.6, 11: 0.4 },
  finances: { 2: 1.0, 11: 0.8, 9: 0.3 },
  relationship: { 7: 1.0, 5: 0.6, 2: 0.3 },
  career: { 10: 1.0, 6: 0.5, 2: 0.3 },
  travel: { 9: 1.0, 3: 0.8, 12: 0.5 },
  family: { 4: 1.0, 2: 0.6, 7: 0.3 },
  friends: { 11: 1.0, 3: 0.6, 5: 0.4 },
  health: { 1: 0.8, 6: -1.0, 8: -0.6 },
  mind: { 5: 0.6, 3: 0.5, 9: 0.4, 1: 0.4, 12: -0.4 },
};

/** The three the home screen rings read, mapped onto the category set. */
const RING_CATEGORIES = { love: 'relationship', mind: 'mind', career: 'career' };

/**
 * The planet whose day it is, and the life area to lead with.
 *
 * Keyed on the requested date rather than "now" — this module generates tomorrow's reading
 * today, and a rotation read off the server clock would give Wednesday's angle to Thursday.
 */
const WEEKDAY_FOCUS = [
  ['Sun', 'identity, confidence and creative expression'],       // 0 Sunday
  ['Moon', 'emotional intelligence and home life'],
  ['Mars', 'ambition, courage and physical energy'],
  ['Mercury', 'communication, learning and clarity of mind'],
  ['Jupiter', 'growth, luck and higher purpose'],
  ['Venus', 'relationships, money and beauty'],
  ['Saturn', 'discipline, structure and long-term goals'],
];

/**
 * The day's number and colour, by the Vedic rule of the day's ruling planet (vara lord): Sunday
 * Sun, 1, orange; Monday Moon, 2, white; Tuesday Mars, 9, red; Wednesday Mercury, 5, green;
 * Thursday Jupiter, 3, yellow; Friday Venus, 6, pink; Saturday Saturn, 8, navy. A real,
 * checkable tradition, the same ruler the reading is built around (WEEKDAY_FOCUS), never a hash.
 */
const DAY_LORD_EXTRAS = [
  { number: 1, colour: 'Orange' },
  { number: 2, colour: 'White' },
  { number: 9, colour: 'Red' },
  { number: 5, colour: 'Green' },
  { number: 3, colour: 'Yellow' },
  { number: 6, colour: 'Pink' },
  { number: 8, colour: 'Navy' },
];

function dayLordExtras(dateId) {
  const weekday = new Date(`${dateId}T00:00:00Z`).getUTCDay();
  return DAY_LORD_EXTRAS[Number.isInteger(weekday) && weekday >= 0 ? weekday : 0];
}

/**
 * Four shades of each day lord's colour. The day lord picks the family (Mars is always a red),
 * the Moon's house for the sign picks the shade, so two Tuesdays are both red but rarely the
 * same red.
 */
const DAY_LORD_SHADES = [
  ['Orange', 'Saffron', 'Amber', 'Copper'],
  ['White', 'Pearl', 'Silver', 'Cream'],
  ['Red', 'Crimson', 'Coral', 'Maroon'],
  ['Green', 'Emerald', 'Sage', 'Mint'],
  ['Yellow', 'Gold', 'Mustard', 'Lemon'],
  ['Pink', 'Rose', 'Blush', 'Magenta'],
  ['Navy', 'Indigo', 'Charcoal', 'Midnight blue'],
];

/** The Moon's house counted from [sign] in today's sky, or null when the sky is not known. */
function moonHouseFor(sign, planets) {
  const signIndex = ZODIAC_SIGNS.indexOf(sign);
  const moon = Array.isArray(planets) ? planets.find((p) => String(p.name).toLowerCase() === 'moon') : null;
  if (signIndex < 0 || !moon || !Number.isInteger(moon.signIndex)) return null;
  return houseFrom(signIndex, moon.signIndex);
}

/** Today's colour: the day lord's family, the shade set by the Moon's house. */
function dailyLuckyColour(dateId, moonHouse) {
  const weekday = new Date(`${dateId}T00:00:00Z`).getUTCDay();
  const shades = DAY_LORD_SHADES[Number.isInteger(weekday) && weekday >= 0 ? weekday : 0];
  if (!Number.isInteger(moonHouse) || moonHouse < 1) return shades[0];
  return shades[(moonHouse - 1) % shades.length];
}

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/;

/**
 * Western (tropical) positions for the reading.
 *
 * Orbitara's readers are mostly in the US, UK, Canada and Australia, where a "Pisces" is a
 * tropical Pisces (Feb 19 – Mar 20) — the sign the app assigns from their birthday. The
 * ephemeris snapshot is fetched sidereal (Lahiri) because the natal chart uses it, and the two
 * zodiacs sit ~24° apart, so scoring or describing the day from sidereal signs put the Moon in
 * the wrong sign — and named it in Sanskrit — for every one of those readers.
 *
 * Tropical = sidereal + ayanamsa. Same Lahiri model as the app's own engine
 * (PlanetaryTransitEngine.ayanamsaDeg): 23°51'11" at J2000, ~50.24"/year.
 */
const WESTERN_SIGN = [
  'Aries', 'Taurus', 'Gemini', 'Cancer', 'Leo', 'Virgo',
  'Libra', 'Scorpio', 'Sagittarius', 'Capricorn', 'Aquarius', 'Pisces',
];

function lahiriAyanamsa(dateId) {
  const years = (Date.parse(`${dateId}T12:00:00Z`) - Date.parse('2000-01-01T12:00:00Z')) / (365.25 * 86400000);
  return 23.85306 + 0.0139552 * years;
}

function toWestern(planets, dateId) {
  if (!Array.isArray(planets)) return planets;
  const ayanamsa = lahiriAyanamsa(dateId);
  return planets.map((p) => {
    const longitude = (((Number(p.longitude) || 0) + ayanamsa) % 360 + 360) % 360;
    const signIndex = Math.floor(longitude / 30);
    return { ...p, longitude, signIndex, rasi: WESTERN_SIGN[signIndex], sign: WESTERN_SIGN[signIndex] };
  });
}

/** Failed generations back off, and a sign gets a bounded number of attempts in a row. */
const FAILED_BACKOFF_MS = 10 * 60 * 1000;
const MAX_ATTEMPTS_PER_DAY = 4;
/**
 * After this long with no new failure, a sign that used its attempts gets them back. A provider
 * outage (the model account out of credit on 16 Oct) spent every sign's attempts in a few hours,
 * and the cap then kept Libra and Pisces on the offline card for the whole of the next day after
 * the provider was back. Failed calls are not billed, so this bounds spend at a few attempts
 * every two hours rather than at zero for the day.
 */
const ATTEMPTS_RESET_MS = 2 * 60 * 60 * 1000;

function utcDateId(offsetDays = 0) {
  const d = new Date();
  d.setUTCDate(d.getUTCDate() + offsetDays);
  return d.toISOString().slice(0, 10);
}

/**
 * True when [dateId] is a real date inside the window this service will generate for.
 *
 * The window is what bounds how many documents — and therefore how many AI calls — a client
 * can cause to exist. Without it, a loop over `?date=1900-01-01` onwards is a bill.
 * Yesterday through the day after tomorrow covers every timezone on Earth asking for "today"
 * or "tomorrow" at any instant.
 */
function isServableDate(dateId) {
  if (!DATE_RE.test(dateId)) return false;
  const parsed = new Date(`${dateId}T00:00:00Z`);
  if (Number.isNaN(parsed.getTime()) || parsed.toISOString().slice(0, 10) !== dateId) {
    return false;
  }
  return dateId >= utcDateId(-1) && dateId <= utcDateId(2);
}

/**
 * True for the six days before the servable window: the reading timeline's past week.
 * These dates are read-only. A reading that was never generated stays missing; nothing is
 * created after the fact, so this window cannot cause a single model call.
 */
function isArchiveDate(dateId) {
  if (!DATE_RE.test(dateId)) return false;
  const parsed = new Date(`${dateId}T00:00:00Z`);
  if (Number.isNaN(parsed.getTime()) || parsed.toISOString().slice(0, 10) !== dateId) return false;
  return dateId >= utcDateId(-8) && dateId < utcDateId(-1);
}

/** A stored, finished reading for a past date, or null. Never generates. */
async function readArchivedHoroscope(sign, dateId, deps) {
  const snap = await deps.db.collection('dailyHoroscopes').doc(docId(dateId, sign)).get();
  const data = snap.exists ? snap.data() : null;
  return data?.status === 'ready' && !isCorruptedHoroscope(data) ? publicShape(data) : null;
}

function docId(dateId, sign) {
  return `${dateId}_${sign}`;
}

function signIndexFromLongitude(longitude) {
  const normalised = ((Number(longitude) % 360) + 360) % 360;
  return Math.floor(normalised / 30);
}

/**
 * The bodies that carry a usable sidereal longitude.
 *
 * Ascendant and Midheaven are excluded: they are functions of the observer's place and
 * moment, and this snapshot has no real observer. Including them would put a house cusp
 * derived from a fictional location into every reader's scores.
 */
function usablePlanets(planetPositions) {
  return planetPositions
    .filter((p) => {
      const name = String(p?.name || '').toLowerCase();
      return name && name !== 'ascendant' && name !== 'midheaven';
    })
    .map((p) => ({
      name: String(p.name),
      longitude: Number(p.longitude) || 0,
      signIndex: signIndexFromLongitude(p.longitude),
      rasi: String(p?.rasi?.name || ''),
      retrograde: p?.is_retrograde === true,
    }));
}

function julianDayFromDateId(dateId) {
  return Date.parse(`${dateId}T12:00:00Z`) / 86400000.0 + 2440587.5;
}

const ORBITAL_ELEMENTS = {
  mercury: { a: 0.38709927, aDot: 0.00000037, e: 0.20563593, eDot: 0.00001906, inc: 7.00497902, incDot: -0.00594749, meanLong: 252.25032350, meanLongDot: 149472.67411175, longPeri: 77.45779628, longPeriDot: 0.16047689, longNode: 48.33076593, longNodeDot: -0.12534081 },
  venus: { a: 0.72333566, aDot: 0.00000390, e: 0.00677672, eDot: -0.00004107, inc: 3.39467605, incDot: -0.00078890, meanLong: 181.97909950, meanLongDot: 58517.81538729, longPeri: 131.60246718, longPeriDot: 0.00268329, longNode: 76.67984255, longNodeDot: -0.27769418 },
  earth: { a: 1.00000261, aDot: 0.00000562, e: 0.01671123, eDot: -0.00004392, inc: -0.00001531, incDot: -0.01294668, meanLong: 100.46457166, meanLongDot: 35999.37244981, longPeri: 102.93768193, longPeriDot: 0.32327364, longNode: 0.0, longNodeDot: 0.0 },
  mars: { a: 1.52371034, aDot: 0.00001847, e: 0.09339410, eDot: 0.00007882, inc: 1.84969142, incDot: -0.00813131, meanLong: -4.55343205, meanLongDot: 19140.30268499, longPeri: -23.94362959, longPeriDot: 0.44441088, longNode: 49.55953891, longNodeDot: -0.29257343 },
  jupiter: { a: 5.20288700, aDot: -0.00011607, e: 0.04838624, eDot: -0.00013253, inc: 1.30439695, incDot: -0.00183714, meanLong: 34.39644051, meanLongDot: 3034.74612775, longPeri: 14.72847983, longPeriDot: 0.21252668, longNode: 100.47390909, longNodeDot: 0.20469106 },
  saturn: { a: 9.53667594, aDot: -0.00125060, e: 0.05386179, eDot: -0.00050991, inc: 2.48599187, incDot: 0.00193609, meanLong: 49.95424423, meanLongDot: 1222.49362201, longPeri: 92.59887831, longPeriDot: -0.41897216, longNode: 113.66242448, longNodeDot: -0.28867794 }
};

function solveKepler(meanAnomalyRad, e) {
  let eA = meanAnomalyRad;
  for (let i = 0; i < 12; i++) {
    const delta = (eA - e * Math.sin(eA) - meanAnomalyRad) / (1.0 - e * Math.cos(eA));
    eA -= delta;
    if (Math.abs(delta) < 1e-10) break;
  }
  return eA;
}

function helioCoords(orbit, jd) {
  const t = (jd - 2451545.0) / 36525.0;
  const a = orbit.a + orbit.aDot * t;
  const e = orbit.e + orbit.eDot * t;
  const inc = (orbit.inc + orbit.incDot * t) * Math.PI / 180.0;
  const meanLong = orbit.meanLong + orbit.meanLongDot * t;
  const longPeri = orbit.longPeri + orbit.longPeriDot * t;
  const node = (orbit.longNode + orbit.longNodeDot * t) * Math.PI / 180.0;

  const argPeri = (longPeri - (orbit.longNode + orbit.longNodeDot * t)) * Math.PI / 180.0;
  let meanAnomaly = (meanLong - longPeri) % 360.0;
  if (meanAnomaly > 180.0) meanAnomaly -= 360.0;
  if (meanAnomaly < -180.0) meanAnomaly -= 360.0;

  const eA = solveKepler(meanAnomaly * Math.PI / 180.0, e);
  const xOrb = a * (Math.cos(eA) - e);
  const yOrb = a * Math.sqrt(1.0 - e * e) * Math.sin(eA);

  const cosArg = Math.cos(argPeri), sinArg = Math.sin(argPeri);
  const cosNode = Math.cos(node), sinNode = Math.sin(node);
  const cosInc = Math.cos(inc), sinInc = Math.sin(inc);

  return {
    x: (cosArg * cosNode - sinArg * sinNode * cosInc) * xOrb + (-sinArg * cosNode - cosArg * sinNode * cosInc) * yOrb,
    y: (cosArg * sinNode + sinArg * cosNode * cosInc) * xOrb + (-sinArg * sinNode + cosArg * cosNode * cosInc) * yOrb,
    z: (sinArg * sinInc) * xOrb + (cosArg * sinInc) * yOrb
  };
}

function geoLon(orbit, jd) {
  const planet = helioCoords(orbit, jd);
  const earth = helioCoords(ORBITAL_ELEMENTS.earth, jd);
  let v = Math.atan2(planet.y - earth.y, planet.x - earth.x) * 180.0 / Math.PI;
  return ((v % 360.0) + 360.0) % 360.0;
}

function calcSunLon(jd) {
  const D = jd - 2451545.0;
  const g = (((357.529 + 0.98560028 * D) % 360.0) + 360.0) % 360.0;
  const q = (((280.459 + 0.98564736 * D) % 360.0) + 360.0) % 360.0;
  const radG = g * Math.PI / 180.0;
  return (((q + 1.915 * Math.sin(radG) + 0.020 * Math.sin(2 * radG)) % 360.0) + 360.0) % 360.0;
}

function calcMoonLon(jd) {
  const D = jd - 2451545.0;
  const L0 = (((218.316 + 13.176396 * D) % 360.0) + 360.0) % 360.0;
  const M  = (((134.963 + 13.064993 * D) % 360.0) + 360.0) % 360.0;
  const F  = (((93.272  + 13.229350 * D) % 360.0) + 360.0) % 360.0;
  const Ds = (((297.85  + 12.190749 * D) % 360.0) + 360.0) % 360.0;
  const rM = M * Math.PI / 180.0;
  const rF = F * Math.PI / 180.0;
  const rDs = Ds * Math.PI / 180.0;
  const v = L0
    + 6.289 * Math.sin(rM)
    - 1.274 * Math.sin(2 * rDs - rM)
    + 0.658 * Math.sin(2 * rDs)
    - 0.214 * Math.sin(2 * rM)
    - 0.110 * Math.sin(rDs)
    + 0.060 * Math.sin(rF);
  return ((v % 360.0) + 360.0) % 360.0;
}

function calculateSiderealPlanets(dateId) {
  const jd = julianDayFromDateId(dateId);
  const ayanamsa = lahiriAyanamsa(dateId);
  const bodies = [
    { name: 'Sun', trop: calcSunLon(jd) },
    { name: 'Moon', trop: calcMoonLon(jd) },
    { name: 'Mercury', trop: geoLon(ORBITAL_ELEMENTS.mercury, jd) },
    { name: 'Venus', trop: geoLon(ORBITAL_ELEMENTS.venus, jd) },
    { name: 'Mars', trop: geoLon(ORBITAL_ELEMENTS.mars, jd) },
    { name: 'Jupiter', trop: geoLon(ORBITAL_ELEMENTS.jupiter, jd) },
    { name: 'Saturn', trop: geoLon(ORBITAL_ELEMENTS.saturn, jd) },
  ];
  const t = (jd - 2451545.0) / 36525.0;
  const rahuTrop = (((125.044555 - 1934.1361849 * t + 0.0020762 * t * t) % 360.0) + 360.0) % 360.0;
  bodies.push({ name: 'Rahu', trop: rahuTrop });
  bodies.push({ name: 'Ketu', trop: (rahuTrop + 180.0) % 360.0 });

  return bodies.map((b) => {
    let isRetrograde = false;
    if (b.name === 'Rahu' || b.name === 'Ketu') {
      isRetrograde = true;
    } else if (ORBITAL_ELEMENTS[b.name.toLowerCase()]) {
      const lonTomorrow = geoLon(ORBITAL_ELEMENTS[b.name.toLowerCase()], jd + 0.5);
      const diff = ((lonTomorrow - b.trop + 540) % 360) - 180;
      isRetrograde = diff < 0;
    }
    const siderealLon = (((b.trop - ayanamsa) % 360.0) + 360.0) % 360.0;
    const signIndex = Math.floor(siderealLon / 30);
    return {
      name: b.name,
      longitude: Math.round(siderealLon * 100) / 100,
      signIndex,
      rasi: WESTERN_SIGN[signIndex],
      retrograde: isRetrograde,
    };
  });
}

/**
 * Today's sky, fetched once and shared by all twelve signs.
 *
 * Written to Firestore before it is used so that the twelve generations triggered by the
 * scheduler — or by twelve unlucky users at midnight — make one ephemeris call between them
 * rather than twelve. Falls back to pure astronomical calculation if the remote provider
 * is unreachable or out of credits.
 */
async function transitSnapshot(dateId, deps) {
  const ref = deps.db.collection('dailyTransits').doc(dateId);
  const existing = await ref.get();
  if (existing.exists && Array.isArray(existing.data()?.planets) && existing.data().planets.length) {
    return existing.data().planets;
  }

  let planets = null;
  try {
    const payload = await deps.fetchProkeralaJson('/planet-position', {
      ayanamsa: 1,
      datetime: `${dateId}${SNAPSHOT_TIME}`,
      coordinates: SNAPSHOT_COORDINATES,
    });
    const positions = payload?.data?.planet_position;
    if (Array.isArray(positions) && positions.length > 0) {
      planets = usablePlanets(positions);
    }
  } catch (err) {
    console.warn('[horoscope] Prokerala planet-position failed:', err.message);
  }

  // Astronomical ephemeris fallback if remote provider is unavailable or exhausted
  if (!Array.isArray(planets) || planets.length === 0) {
    planets = calculateSiderealPlanets(dateId);
  }

  if (planets && planets.length > 0) {
    await ref.set({
      planets,
      dateId,
      fetchedAtMs: Date.now(),
    });
  }
  return planets;
}

/** House occupied by a body in [planetSignIndex], counted from [signIndex]. */
function houseFrom(signIndex, planetSignIndex) {
  return (((planetSignIndex - signIndex) % 12) + 12) % 12 + 1;
}

/**
 * Percentage bars for one sign, from one sky.
 *
 * Deterministic: the same date and sign always produce the same numbers, so the bars do not
 * shift while the user is looking at them and two users of the same sign see the same
 * reading — which is the entire point of sharing it. The previous implementation added a
 * `((longitude * 17.3) % 30) / 100` term, which is a pseudo-random number wearing an
 * ephemeris costume; there is no astrology in the constant 17.3. Nothing here is random.
 */
function scoresForSign(sign, planets) {
  const signIndex = ZODIAC_SIGNS.indexOf(sign);
  if (signIndex < 0 || !Array.isArray(planets) || planets.length === 0) return null;

  const scores = {};
  for (const [category, houses] of Object.entries(CATEGORY_HOUSES)) {
    let value = 0.5;
    for (const planet of planets) {
      const weight = PLANET_WEIGHT[planet.name.toLowerCase()];
      if (weight === undefined) continue;
      const multiplier = houses[houseFrom(signIndex, planet.signIndex)];
      if (multiplier === undefined) continue;
      // Retrogression is treated as a muted, delayed expression rather than a reversal.
      // Halving would erase it; flipping the sign would claim a doctrine this does not hold.
      value += weight * multiplier * (planet.retrograde ? 0.7 : 1);
    }
    scores[category] = Math.round(Math.min(0.96, Math.max(0.12, value)) * 100) / 100;
  }
  return scores;
}

/** One line per body: where it is, and which house that is from this sign. */
function transitLinesForSign(sign, planets) {
  const signIndex = ZODIAC_SIGNS.indexOf(sign);
  return planets
    .map((p) => {
      const house = houseFrom(signIndex, p.signIndex);
      const rasi = p.rasi || ZODIAC_SIGNS[p.signIndex];
      return `${p.name} in ${rasi} (house ${house} from ${SIGN_LABEL[sign]})${p.retrograde ? ', retrograde' : ''}`;
    })
    .join('; ');
}

/**
 * What a house means in daily life, in the words a reader would use.
 *
 * The Moon's house from the sign is the one input that changes every two to three days, so it
 * is what makes Tuesday's reading different from Monday's. Handing the model "house 7" alone
 * produced textbook sentences; handing it the everyday meaning produces ones a person
 * recognises from their own week.
 */
const HOUSE_IN_DAILY_LIFE = {
  1: 'your body, energy and how you come across to people',
  2: 'money in hand, spending, food and what you value',
  3: 'messages, calls, short trips, siblings and neighbours',
  4: 'home, family, rest and feeling settled',
  5: 'fun, romance, children and creative work',
  6: 'daily work, chores, health habits and small problems to fix',
  7: 'your partner, close one-to-one relationships and agreements',
  8: 'shared money, debts, private matters and things that change you',
  9: 'learning, travel, beliefs and advice from mentors',
  10: 'your job, reputation, bosses and public role',
  11: 'friends, groups, networks and long-term hopes',
  12: 'sleep, solitude, endings, hidden worries and letting go',
};

const ORDINAL = ['', '1st', '2nd', '3rd', '4th', '5th', '6th', '7th', '8th', '9th', '10th', '11th', '12th'];

/** Yesterday's headline and advice for this sign, so today's can deliberately differ. */
/**
 * The last fourteen days of this sign's reading, newest first, to vary headlines and advice.
 */
async function previousReading(sign, dateId, deps) {
  const days = Array.from({ length: 14 }, (_, i) => i + 1).map((back) => {
    const d = new Date(`${dateId}T00:00:00Z`);
    d.setUTCDate(d.getUTCDate() - back);
    return d.toISOString().slice(0, 10);
  });
  const snaps = await Promise.all(days.map((day) =>
    deps.db.collection('dailyHoroscopes').doc(docId(day, sign)).get().catch(() => null)));
  const ready = snaps
    .map((snap) => (snap && snap.exists ? snap.data() : null))
    .filter((data) => data && data.status === 'ready');
  if (ready.length === 0) return null;
  const latest = ready[0];
  const distinct = (key) => [...new Set(ready.map((d) => String(d[key] || '').trim()).filter(Boolean))];
  return {
    headline: latest.headline || '',
    todo: latest.todo || '',
    opening: String(latest.text || '').split('. ')[0],
    recentHeadlines: distinct('headline'),
    recentTodos: distinct('todo'),
    recentMoods: distinct('mood'),
    recentColors: distinct('luckyColor'),
    recentTimes: distinct('bestTime'),
    recentPicks: [...new Set(ready.flatMap((d) => [...(d.embrace || []), ...(d.release || [])])
      .map((x) => String(x || '').trim()).filter(Boolean))].slice(0, 40),
  };
}

/** Colours anyone can picture. The model picks from these; anything else is mapped onto them. */
const SIMPLE_COLOURS = [
  'Red', 'Blue', 'Green', 'Yellow', 'Orange', 'Purple', 'Pink', 'White',
  'Black', 'Grey', 'Brown', 'Gold', 'Silver', 'Navy', 'Cream', 'Teal',
];

/** One-word moods a reader in any country understands. */
const SIMPLE_MOODS = [
  'Calm', 'Hopeful', 'Focused', 'Busy', 'Playful', 'Restless', 'Steady', 'Cheerful',
  'Thoughtful', 'Confident', 'Curious', 'Patient', 'Lively', 'Relaxed', 'Brave', 'Warm',
];

function simpleColour(value) {
  const v = String(value || '').toLowerCase();
  if (!v) return '';
  if (/gr[ae]y/.test(v)) return 'Grey';
  const hit = SIMPLE_COLOURS.find((c) => new RegExp(`\\b${c.toLowerCase()}\\b`).test(v));
  if (hit) return hit;
  const near = [
    [/crimson|scarlet|ruby|maroon|burgundy|coral/, 'Red'],
    [/azure|sky|cobalt|sapphire|indigo|cyan/, 'Blue'],
    [/emerald|olive|sage|mint|jade|lime/, 'Green'],
    [/lemon|mustard|amber|saffron/, 'Yellow'],
    [/peach|apricot|tangerine|rust|copper/, 'Orange'],
    [/violet|lavender|lilac|plum|mauve|magenta/, 'Purple'],
    [/rose|blush|fuchsia/, 'Pink'],
    [/ivory|pearl|beige|champagne/, 'Cream'],
    [/turquoise|aqua/, 'Teal'],
    [/charcoal|ebony|jet/, 'Black'],
    [/tan|chocolate|bronze|sand/, 'Brown'],
  ].find(([re]) => re.test(v));
  return near ? near[1] : '';
}

function simpleMood(value) {
  const words = String(value || '').trim().split(/[\s,/&-]+/).filter(Boolean);
  if (words.length === 0) return '';
  const known = words
    .map((w) => SIMPLE_MOODS.find((m) => m.toLowerCase() === w.toLowerCase()))
    .find(Boolean);
  if (known) return known;
  const first = words[0].replace(/[^A-Za-z]/g, '');
  return first ? first.charAt(0).toUpperCase() + first.slice(1).toLowerCase() : '';
}

/**
 * A stable 32-bit hash of sign + date + salt (FNV-1a). Same inputs, same value, on every
 * server and every run, so anything derived from it is shared by every reader of a sign
 * and changes from one day to the next.
 */
function daySeed(sign, dateId, salt = '') {
  let h = 0x811c9dc5;
  const input = `${sign}|${dateId}|${salt}`;
  for (let i = 0; i < input.length; i += 1) {
    h ^= input.charCodeAt(i);
    h = Math.imul(h, 0x01000193) >>> 0;
  }
  return h >>> 0;
}

/**
 * Today's number: the day lord's number (see DAY_LORD_EXTRAS) moved by the Moon's house from the
 * sign, folded into 1 to 9. The day lord alone gave every Tuesday a 9 all year; the Moon changes
 * house every two to three days, so the number moves with the real sky. Without a known sky it
 * is the day lord's own number.
 */
function dailyLuckyNumber(sign, dateId, moonHouse = null) {
  const lord = dayLordExtras(dateId).number;
  if (!Number.isInteger(moonHouse) || moonHouse < 1) return lord;
  return ((lord + moonHouse) % 9) || 9;
}

const BEST_TIME_WINDOWS = [
  '7–9 AM', '8–10 AM', '9–11 AM', '10 AM–12 PM', '11 AM–1 PM', '12–2 PM',
  '1–3 PM', '2–4 PM', '3–5 PM', '4–6 PM', '5–7 PM', '6–8 PM', '7–9 PM',
];

/**
 * The model's value unless it is missing or repeats one of the last three days, in which case
 * the first seeded option that does not repeat. Keeps mood, colour and time moving day to day
 * even when the model settles on a favourite.
 */
function freshPick(value, recent, options, seed) {
  const seen = new Set((recent || []).map((r) => String(r).toLowerCase()));
  if (value && !seen.has(String(value).toLowerCase())) return value;
  for (let i = 0; i < options.length; i += 1) {
    const candidate = options[(seed + i) % options.length];
    if (!seen.has(candidate.toLowerCase())) return candidate;
  }
  return value || options[seed % options.length];
}

/** Seeded stand-ins used only when the model left a field out, so nothing reads constant. */
function seededExtras(sign, dateId) {
  return {
    mood: SIMPLE_MOODS[daySeed(sign, dateId, 'mood') % SIMPLE_MOODS.length],
    luckyColor: SIMPLE_COLOURS[daySeed(sign, dateId, 'colour') % SIMPLE_COLOURS.length],
    bestTime: BEST_TIME_WINDOWS[daySeed(sign, dateId, 'time') % BEST_TIME_WINDOWS.length],
  };
}

/**
 * What each sign may open on and where its picks come from, so the twelve readings of one
 * day never share an opening. Each sign reads only its own
 * history, so left alone the model gave eight of twelve signs "You keep rereading a message"
 * and "Enough." on the same day. The day number steps through the lists with multipliers
 * coprime to 12, so every sign gets a different entry each day and a new one tomorrow.
 */
const OPENING_MOVES = [
  'something the reader does with their phone, said as "You keep ..." but not about rereading a message',
  'a small money moment, such as a basket left full or a price checked twice, said plainly as a fact',
  'one object in their room or bag that says how they feel, opening with that object',
  'what their body is doing: shoulders, jaw, sleep or appetite, opening with the body part',
  'a conversation they keep replaying, opening with the line someone said',
  'a plan they keep changing, opening with "The plan" or the plan itself',
  'one person they keep thinking about, opening with "Someone"',
  'a task they keep stepping around, opening with the task',
  'something they keep saying yes to when they mean no, opening with "Yes"',
  'something they notice in other people that is really about themselves, opening with "They"',
  'what they do late at night, opening with the hour or "At night"',
  'what they do first thing in the morning, opening with "Before"',
];

const PICK_AREAS = [
  'the kitchen and food', 'clothes and what you wear', 'outdoors and walking', 'the desk and work tools',
  'sound and music', 'drinks', 'paper and writing', 'light and colour', 'scent and touch',
  'travel and getting around', 'hands and small making', 'sleep and evening',
];

/** Picks every model reached for on every sign; named so the model looks further. */
const STOCK_PICKS = [
  'Background noise', 'Group chats', 'Doomscrolling', 'Open tabs', 'Old receipts', 'Fresh sheets',
  'Window light', 'Window seat', 'Clean desk', 'Cold water', 'Soft music', 'Mixed signals', 'People pleasing',
];

function dailyVariety(sign, dateId) {
  const i = Math.max(0, ZODIAC_SIGNS.indexOf(sign));
  const day = Math.floor(Date.parse(`${dateId}T00:00:00Z`) / 86400000) || 0;
  const pick = (list, a, b) => list[(((i * a + day * b) % 12) + 12) % 12];
  return {
    opening: pick(OPENING_MOVES, 1, 5),
    pickArea: pick(PICK_AREAS, 5, 7),
  };
}

function buildPrompt(sign, dateId, planets, prokeralaText, previous = null) {
  const weekday = new Date(`${dateId}T00:00:00Z`).getUTCDay();
  const [ruler, focus] = WEEKDAY_FOCUS[weekday];
  const label = SIGN_LABEL[sign];
  const variety = dailyVariety(sign, dateId);

  const transitBlock = planets
    ? `Planet positions for ${dateId}, Western tropical zodiac: ${transitLinesForSign(sign, planets)}.`
    : 'No verified transit data is available for this date.';

  const signIndex = ZODIAC_SIGNS.indexOf(sign);
  const moon = Array.isArray(planets) ? planets.find((p) => p.name.toLowerCase() === 'moon') : null;
  const moonHouse = moon ? houseFrom(signIndex, moon.signIndex) : null;
  const moonBlock = moon
    ? [
        `WHAT IS NEW TODAY: the Moon is in ${moon.rasi || ZODIAC_SIGNS[moon.signIndex]}, the ${ORDINAL[moonHouse]} house from ${label}.`,
        `For ${label} that lights up ${HOUSE_IN_DAILY_LIFE[moonHouse]}.`,
        'The Moon changes sign every two to three days and sets the mood of the day. Build the reading around it;',
        'use the slower planets only as background.',
      ].join('\n')
    : '';

  const avoid = previous && (previous.headline || previous.todo)
    ? [
        `Yesterday this sign read: headline "${previous.headline}", advice "${previous.todo}", opening "${previous.opening}".`,
        'Do not reuse that headline, that advice, or that opening. Today must read as a different day.',
        (previous.recentHeadlines || []).length
          ? `Headlines from the last fourteen days: ${previous.recentHeadlines.join('; ')}. Avoid their phrasing and sentence patterns.`
          : '',
        (previous.recentTodos || []).length
          ? `Recent "todo" lines, do not repeat or rephrase any of them: ${previous.recentTodos.map((t) => `"${t}"`).join('; ')}.`
          : '',
        (previous.recentPicks || []).length
          ? `Picks used in the last fourteen days, do not reuse any: ${previous.recentPicks.join(', ')}.`
          : '',
        (previous.recentMoods || []).length || (previous.recentColors || []).length
          ? `Recent moods (${(previous.recentMoods || []).join(', ') || 'none'}), colours (${(previous.recentColors || []).join(', ') || 'none'}) and best times (${(previous.recentTimes || []).join(', ') || 'none'}): pick different ones today.`
          : '',
      ].filter(Boolean).join('\n')
    : '';

  // The provider's own daily text is kept only as a last-resort fallback (see
  // getSharedHoroscope), not fed to the model: it is written for the sidereal zodiac.
  const seed = '';

  const systemOverride = [
    `You are writing the daily horoscope for ${label} on ${dateId}.`,
    '',
    transitBlock,
    moonBlock,
    seed,
    avoid,
    '',
    `Today's planetary ruler is ${ruler}; let it colour ${focus}. Tone only: never write that a`,
    '  planet "rules the day" and never mention the weekday ruler by name.',
    '',
    'HOW TO WRITE (this matters more than what you say):',
    '- Write it like the daily horoscopes people screenshot and send to friends: blunt,',
    '  observant, a little uncomfortable, psychologically exact, warm underneath. A friend who',
    '  sees exactly what this sign is doing today and says it. Genuinely useful: by the end the',
    '  reader knows what to do differently today. Better than the famous horoscope apps: never',
    '  cryptic, never mean for effect, never vague enough to fit anyone. Our own words, always.',
    `- THE DAY, TRUTHFULLY. Three things, in whatever order reads best: what ${label} is likely`,
    '  doing or feeling today in the part of life the Moon house above touches (the pattern, said',
    '  plainly, the kind of line people recognise themselves in); what today brings there, said',
    '  with will and day-sized (a reply comes, a plan shifts, money goes out before it comes in);',
    '  and the one move that makes the day go better. No life-sized promises such as a windfall,',
    '  a proposal or a new job, and no exact clock times.',
    '- Have an opinion. Say the one thing this sign is doing today that it would rather not',
    '  hear, then say what happens. The reader should feel seen, a little caught out, and helped.',
    '- One sentence names something the reader feels but rarely hears said, in your own words and',
    '  tied to today (pick what fits the sign and the house; never more than one):',
    ...RELATABLE_TRUTHS.slice(0, 24).map((t) => `  - ${t}`),
    '- Commit to one thing. Never offer a menu joined by "or" ("a reply, call, or change of',
    '  plan"; "a boss, client, or coworker"): choose the likeliest one and say it happens.',
    '- From the house theme take ONE part of life and stay in it. Never list what the house',
    '  covers ("messages, errands, siblings and neighbours").',
    '- Never write "Keep it simple", "keep it plain" or any stock closing instruction. The last',
    '  sentence is the specific move for this day and this sign, and no other day could share it.',
    '- The headline says what is true of this sign today in a way a friend would text it, and',
    '  it could not sit on a motivational poster. Advice anyone could give anyone is a failure.',
    `- Open on what today brings, or on ${variety.opening}, whichever fits the house theme;`,
    '  never the same opening shape as yesterday. A behaviour, if you open on one, is one many',
    '  people of this sign share, never a private event only one reader could know.',
    '  Do not use "reread" or "rereading".',
    '- Name the placement behind it in a short clause, the way an astrologer does ("with the Moon',
    '  in your 7th"); say what it does to today, never a lesson on what a planet or house means.',
    '- Do not open with Today, a planet name, or a question. Never "you may", "you might",',
    '  "perhaps" or "it is possible": say it plainly.',
    '- Firm, never cruel. No ominous warnings, no shame, no fated failures, no fear-based hooks.',
    '  A hard day gets a manageable next step.',
    '- No self-help seminar: no healing language, no generic compliments, no caution notes,',
    '  no "for reflection" or "not a prediction" lines.',
    '- Write like a person, not generated text: no "not X, but Y" or "X, not Y" contrasts, no',
    '  groups of three, no matched pairs, no closing one-liner or moral, no rhetorical questions.',
    '  Vary sentence length; one short sentence among longer ones reads human.',
    '- Simple English for readers everywhere, including people who speak English as a second',
    '  language. Most sentences 4 to 12 words. One idea per sentence.',
    '- No idioms or slang: no "hit the ground running", "the ball is in your court", "go with the',
    '  flow", "on the same page". Say the plain thing instead.',
    '- The "text" field must be 55 to 85 words in length. Keep one theme and one useful step.',
    '- Everyday words only. Write "money" not "financial abundance", "job" not "career path",',
    '  "hard day" not "period of adversity", "talk to" not "communicate with".',
    '- A 12-year-old and a 70-year-old must both understand it on the first read.',
    '- Western astrology only: no Vedic terms (no rashi, nakshatra, dasha, Sanskrit sign names).',
    '- These words are banned: journey, realm, tapestry, embark, delve, navigate, profound,',
    '  testament, myriad, resonate, elevate, unleash, harness, cosmic dance, divine timing,',
    '  trust the process, the universe is telling you, energy, vibes.',
    '- Never start a sentence with "As", "Indeed", "Moreover", or "Remember that".',
    '- Describe situations people actually have: a message they have not answered, a bill,',
    '  a tired evening, a colleague waiting for an answer, a friend who needs a call back.',
    '',
    'RULES:',
    `1. Every ${label} reads this, so write to the sign, not to one person. Never use a name,`,
    '   an age, a birth time, or anything only one reader could know.',
    '2. Name at least one real placement from the positions above and say what it means for',
    `   ${label} today. A reading that names nothing is a newspaper column, which is the thing`,
    '   this replaces.',
    '3. Never invent a placement. If no positions are given above, write about the day',
    '   qualitatively and name nothing.',
    '4. No medical, legal or money instructions. Nothing about death or illness.',
    '5. No markdown, no emoji, no asterisks.',
    '',
    // Three separate fields rather than one paragraph, because the app renders them as three
    // cards. Asking one `text` field to "use short paragraphs" produced a single block that the
    // client then had to guess the seams of; naming the parts moves that structure into the
    // contract, where it cannot be lost. `text` keeps its meaning so the home widget and the
    // share sheet, which both read it alone, still get a complete short reading.
    '- Every pick is something any reader pictures at once and could do or skip today. Nothing',
    '  odd or private (no "Lip biting", "Coin tray", "Night picking").',
    `- Draw the "embrace" and "release" picks from ${variety.pickArea}. Never use these overused`,
    `  picks: ${STOCK_PICKS.join(', ')}.`,
    '',
    'Reply with strictly this JSON object and nothing else:',
    '{',
    `  "headline": "${HEADLINE_RULE.replace(/"/g, "'")} Base it on today's Moon house above.",`,
    '  "text": "55 to 85 words in one or two short paragraphs. Say what today brings for the sign in the part of life the supplied Moon house touches, which fits the supplied Moon and house theme, name the placement in a short clause, and end with one manageable step. Day-sized predictions only; never an exact clock time or a life-sized event.",',
    '  "embrace": ["1 to 3 words, a concrete thing, place or small act that fits the reading and is a little unexpected, like Cold water, Handwritten lists, Long walks; the first is the main Try pick", "another", "another"],',
    '  "release": ["1 to 3 words, a concrete low-stakes habit or thing to skip today, like Group chats, Second-guessing, Late coffee; never essential tasks, medical care, bills or deadlines", "another", "another"],',
    '  "why": "The one planet or house behind it, and what that means in plain words. 1 sentence, 20 words maximum.",',
    '  "todo": "One small, specific thing to do today that takes 10 minutes or less. 12 words maximum. Start with a verb. Plain words, no astrology terms. Example: Text one friend you have not spoken to this month.",',
    `  "mood": "exactly one simple word, ideally one of: ${SIMPLE_MOODS.join(', ')}",`,
    '  "focus": "three to five everyday words naming today\'s theme"',
    '}',
  ].filter(Boolean).join('\n');

  return {
    prompt: `Write today's ${label} horoscope.`,
    systemOverride,
  };
}

/**
 * One reading, from whichever model can produce a complete one.
 *
 * 1. The normal route: the OpenRouter model ladder, which itself falls back to Gemini when
 *    OpenRouter errors (rate limit, outage, retired model).
 * 2. If that returned something that is not a complete reading — truncated JSON, prose, no
 *    headline — one retry directly on Gemini with JSON output enforced.
 *
 * A reply that parses but is incomplete used to be stored as the day's reading for the whole
 * sign. At most two model calls per attempt, and attempts per sign per day are capped in
 * claimGeneration, so a bad day for one provider cannot become an unbounded bill.
 */
async function generateReading(deps, prompt, systemOverride) {
  let lastRaw = null;
  const routes = [
    () => deps.generateOracleResponse({ prompt, systemOverride, isPremium: false, taskType: 'horoscope' }),
  ];
  if (typeof deps.generateWithGemini === 'function') {
    routes.push(() => deps.generateWithGemini(prompt, systemOverride));
  }
  for (const route of routes) {
    try {
      const raw = await route();
      const generated = parseGenerated(raw);
      if (generated && generated.headline && generated.text) return { raw, generated };
      lastRaw = raw || lastRaw;
    } catch (error) {
      console.error('[horoscope] generation route failed:', error.message);
    }
  }
  if (lastRaw === null) throw new Error('No model produced a reading');
  return { raw: lastRaw, generated: parseGenerated(lastRaw) };
}

/** Checks whether a horoscope reading or candidate is corrupted or contains prompt leaks. */
function isCorruptedHoroscope(data) {
  if (!data || typeof data.text !== 'string' || !data.text.trim()) return true;
  const t = data.text.trim().toLowerCase();
  return t.startsWith('```') ||
         t.startsWith('{') ||
         t.includes('"text":') ||
         t.includes('"headline":') ||
         t.includes('6 aspects') ||
         t.includes('150 words') ||
         t.includes('10 sentences') ||
         t.includes('short sentences (~') ||
         t.includes('short sentences') ||
         t.includes('covering 6 aspects') ||
         t.includes('reply with strictly');
}

/** Pull the JSON object out of a model response that may have wrapped it in prose or code fences. */
function parseGenerated(raw) {
  if (typeof raw !== 'string') return null;
  let cleaned = raw.trim();
  if (cleaned.startsWith('```')) {
    cleaned = cleaned.replace(/^```(?:json)?\s*/i, '').replace(/\s*```$/, '').trim();
  }
  const start = cleaned.indexOf('{');
  const end = cleaned.lastIndexOf('}');
  if (start < 0 || end <= start) return null;
  let parsed;
  try {
    parsed = JSON.parse(cleaned.slice(start, end + 1));
  } catch (_) {
    return null;
  }
  const text = typeof parsed.text === 'string' ? parsed.text.trim() : '';
  if (!text || isCorruptedHoroscope({ text })) return null;

  const luckyNumber = Number.parseInt(parsed.luckyNumber, 10);
  const clip = (value, max) => (typeof value === 'string' ? value.trim().slice(0, max) : '');
  const parseList = (arr) => Array.isArray(arr)
    ? arr.filter(x => typeof x === 'string').map(x => clip(x, 40)).filter(Boolean)
      .map(x => x.charAt(0).toUpperCase() + x.slice(1)).slice(0, 4)
    : [];

  return {
    headline: clip(parsed.headline, 80),
    text,
    embrace: parseList(parsed.embrace),
    release: parseList(parsed.release),
    why: clip(parsed.why, 220),
    todo: clip(parsed.todo, 200),
    mood: simpleMood(clip(parsed.mood, 40)),
    luckyColor: simpleColour(clip(parsed.luckyColor, 40)),
    luckyNumber: Number.isInteger(luckyNumber) && luckyNumber > 0 && luckyNumber < 100 ? luckyNumber : 0,
    focus: clip(parsed.focus, 60),
    bestTime: clip(parsed.bestTime, 24),
  };
}

function publicShape(data) {
  const seeded = seededExtras(data.sign, data.dateId);
  return {
    sign: data.sign,
    date: data.dateId,
    // Documents written before the headline guard may hold mood-poetry titles; repair on read.
    headline: ensureConcreteHeadline(data.headline, { sign: data.sign, dateId: data.dateId }),
    text: data.text,
    embrace: data.embrace || [],
    release: data.release || [],
    why: data.why || '',
    todo: data.todo || '',
    mood: data.mood || seeded.mood,
    luckyColor: dailyLuckyColour(data.dateId, data.moonHouse),
    // Always derived, never read back: documents written before this fix all hold 7.
    luckyNumber: dailyLuckyNumber(data.sign, data.dateId, data.moonHouse),
    focus: data.focus || '',
    // Not shown until it can be computed from the reader's own sunrise.
    bestTime: '',
    scores: data.scores || null,
    ringScores: data.ringScores || null,
    generatedAtMs: data.generatedAtMs || 0,
  };
}

/**
 * Claim the right to generate, or report who else holds it.
 *
 * A transaction, not a read-then-write, because the case this exists for is simultaneity: at
 * a timezone midnight every user of a sign asks at once. Without the claim each of them
 * generates, and the saving this whole module exists for evaporates on the one request per
 * day where it matters most.
 *
 * Corrupted or prompt-leaked documents in Firestore are discarded and reclaimed rather than
 * served as valid readings.
 */
async function claimGeneration(ref, sign, dateId, db) {
  const now = Date.now();
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const data = snap.exists ? snap.data() : null;
    if (data?.status === 'ready' && !isCorruptedHoroscope(data)) return { ready: data };
    if (data?.status === 'generating' && now - Number(data.leaseAtMs || 0) < LEASE_MS) {
      return { busy: true };
    }
    // Every claim is a paid AI call. Without a limit, a provider outage turned every user
    // request into another failed generation for the same document.
    let attempts = Number(data?.attempts || 0);
    if (data?.status === 'failed') {
      const sinceFailure = now - Number(data.failedAtMs || 0);
      if (sinceFailure < FAILED_BACKOFF_MS) return { unavailable: true };
      if (attempts >= MAX_ATTEMPTS_PER_DAY) {
        if (sinceFailure < ATTEMPTS_RESET_MS) return { unavailable: true };
        attempts = 0;
      }
    }
    tx.set(ref, { sign, dateId, status: 'generating', leaseAtMs: now, attempts: attempts + 1 }, { merge: true });
    return { claimed: true };
  });
}

/**
 * The shared reading for [sign] on [dateId], generating it if this caller wins the claim.
 *
 * `wait` is false for the scheduler — a pre-warm that finds another worker already on a sign
 * should move to the next sign, not block. It is true for a user request, where waiting a few
 * seconds for the in-flight generation is better than serving that user a fallback.
 */
/**
 * Ready readings, held in instance memory for a few minutes, per Firestore instance.
 *
 * Every user who opens Today asks for one of twelve documents. Without this, each request
 * ran a transaction on that document (claimGeneration), so a morning rush became thousands
 * of contending transactions on a dozen hot documents. Now the common path is a memory hit,
 * then a plain read, and only a reading that is not ready yet goes to the transaction.
 * Keyed by the db object so tests with separate fakes never share entries.
 */
const READY_TTL_MS = 5 * 60 * 1000;
const readyCaches = new WeakMap();

function readyCacheFor(db) {
  let cache = readyCaches.get(db);
  if (!cache) {
    cache = new Map();
    readyCaches.set(db, cache);
  }
  return cache;
}

function rememberReady(db, id, data) {
  const cache = readyCacheFor(db);
  if (cache.size > 200) cache.clear();
  cache.set(id, { data, expiresAt: Date.now() + READY_TTL_MS });
}

async function getSharedHoroscope(sign, dateId, deps, { wait = true } = {}) {
  const id = docId(dateId, sign);
  const ref = deps.db.collection('dailyHoroscopes').doc(id);

  const hit = readyCacheFor(deps.db).get(id);
  if (hit && hit.expiresAt > Date.now()) return publicShape(hit.data);

  // A plain read first: almost always the reading is already there.
  const existing = await ref.get();
  const current = existing.exists ? existing.data() : null;
  if (current?.status === 'ready' && current.text && !isCorruptedHoroscope(current)) {
    rememberReady(deps.db, id, current);
    return publicShape(current);
  }

  const claim = await claimGeneration(ref, sign, dateId, deps.db);
  if (claim.ready) {
    rememberReady(deps.db, id, claim.ready);
    return publicShape(claim.ready);
  }
  if (claim.unavailable) return null;

  if (claim.busy) {
    if (!wait) return null;
    const deadline = Date.now() + WAIT_TIMEOUT_MS;
    while (Date.now() < deadline) {
      await new Promise((resolve) => setTimeout(resolve, WAIT_POLL_MS));
      const snap = await ref.get();
      const data = snap.exists ? snap.data() : null;
      if (data?.status === 'ready' && data.text) return publicShape(data);
      if (data?.status === 'failed') return null;
    }
    return null;
  }

  // This caller holds the lease.
  try {
    const planets = toWestern(await transitSnapshot(dateId, deps).catch(() => null), dateId);
    const scores = scoresForSign(sign, planets);

    // Seed text is best-effort. A missing seed produces a reading grounded in the real
    // positions instead, which is not worse; a failed seed must not cost the whole sign.
    // No per-sign provider text: it was sidereal, no longer fed to the model, and cost twelve
    // extra paid API calls a day. With a second model route, a failed generation is retried on
    // the next warm rather than papered over with another source's paragraph.
    const seedText = '';

    const previous = await previousReading(sign, dateId, deps).catch(() => null);
    const { prompt, systemOverride } = buildPrompt(sign, dateId, planets, seedText, previous);
    const { raw, generated } = await generateReading(deps, prompt, systemOverride);

    // A model reply that is not the requested JSON still usually contains the reading. The
    // seed is the last resort, and if there is neither, the sign is marked failed rather than
    // stored empty — the client has offline content for exactly this case and must not cache
    // a blank as if it were today's reading.
    const cleanRawText = typeof raw === 'string' &&
                         !raw.trim().startsWith('{') &&
                         !raw.trim().startsWith('```') &&
                         !raw.includes('"text":') &&
                         !raw.includes('"headline":') &&
                         !raw.toLowerCase().includes('6 aspects')
      ? raw.trim()
      : '';

    const text = generated?.text || cleanRawText || seedText;

    if (!text || isCorruptedHoroscope({ text })) {
      await ref.set({ status: 'failed', failedAtMs: Date.now() }, { merge: true });
      return null;
    }

    const record = {
      sign,
      dateId,
      status: 'ready',
      // headline / embrace / release were parsed and served by publicShape but never
      // written, so every reader got a blank headline and empty lists.
      // Vague titles ("Serene Alignment & Luminous Inner Peace") are replaced by a concrete
      // one built from today's Moon house and sign exit.
      headline: ensureConcreteHeadline(generated?.headline, { sign, dateId, planets }),
      text,
      embrace: generated?.embrace || [],
      release: generated?.release || [],
      why: generated?.why || '',
      todo: generated?.todo || '',
      mood: freshPick(generated?.mood, previous?.recentMoods, SIMPLE_MOODS, daySeed(sign, dateId, 'mood')),
      moonHouse: moonHouseFor(sign, planets),
      luckyColor: dailyLuckyColour(dateId, moonHouseFor(sign, planets)),
      luckyNumber: dailyLuckyNumber(sign, dateId, moonHouseFor(sign, planets)),
      focus: generated?.focus || '',
      bestTime: '',
      scores: scores || null,
      ringScores: scores
        ? Object.fromEntries(
            Object.entries(RING_CATEGORIES).map(([ring, category]) => [ring, scores[category]])
          )
        : null,
      generatedAtMs: Date.now(),
      leaseAtMs: null,
    };
    await ref.set(record, { merge: true });
    return publicShape(record);
  } catch (error) {
    // Release the lease. Left held, the sign would be unservable until the lease aged out,
    // and a transient provider error would cost every reader of that sign their reading.
    await ref.set({ status: 'failed', failedAtMs: Date.now() }, { merge: true }).catch(() => undefined);
    console.error(`Shared horoscope generation failed for ${sign} ${dateId}:`, error.message);
    return null;
  }
}

/**
 * Pre-generate every sign for today and tomorrow.
 *
 * Both days, because "today" is a different date in Auckland and Los Angeles at the same
 * instant, and a user who opens the app just after their local midnight should find a warm
 * document rather than trigger a generation and wait for it. Already-ready signs are a single
 * transaction each, so re-running this is cheap and idempotent.
 */
async function warmSharedHoroscopes(deps) {
  const dates = [utcDateId(0), utcDateId(1)];
  const summary = { generated: 0, alreadyWarm: 0, skipped: 0, failed: 0 };

  for (const dateId of dates) {
    for (const sign of ZODIAC_SIGNS) {
      const ref = deps.db.collection('dailyHoroscopes').doc(docId(dateId, sign));
      const snap = await ref.get();
      const data = snap.exists ? snap.data() : null;
      if (data?.status === 'ready' && !isCorruptedHoroscope(data)) {
        summary.alreadyWarm += 1;
        continue;
      }
      const result = await getSharedHoroscope(sign, dateId, deps, { wait: false });
      if (result) summary.generated += 1;
      else if (snap.exists && snap.data()?.status === 'generating') summary.skipped += 1;
      else summary.failed += 1;

      // Throttle sequential sign generations to protect upstream rate limits
      await new Promise((resolve) => setTimeout(resolve, 800));
    }
  }
  return summary;
}

/** Drop readings and transit snapshots older than the retention window. */
async function pruneSharedHoroscopes(deps) {
  const cutoff = utcDateId(-RETAIN_DAYS);
  const writer = deps.db.bulkWriter();
  let deleted = 0;

  for (const collection of ['dailyHoroscopes', 'dailyTransits']) {
    const stale = await deps.db.collection(collection).where('dateId', '<', cutoff).get();
    stale.docs.forEach((document) => {
      writer.delete(document.ref);
      deleted += 1;
    });
  }
  await writer.close();
  return deleted;
}

/**
 * GET /horoscope/daily?sign=taurus&date=2026-08-11
 *
 * Authenticated and rate-limited like every other route, but not metered: it spends no
 * credits and no ephemeris quota, because after the first reader of a sign it is a single
 * document read. The date comes from the client so that every timezone can ask for its own
 * "today" and "tomorrow"; [isServableDate] is what stops that from being an open invitation
 * to generate arbitrary dates.
 */
function registerDailyHoroscopeRoutes(app, deps) {
  const softAuth = async (req, res, next) => {
    const authHeader = req.headers.authorization;
    const hasKey = typeof deps.hasServiceKey === 'function' && deps.hasServiceKey(req);
    if (authHeader?.startsWith('Bearer ') || hasKey) {
      return deps.verifyAuthenticatedRequest(req, res, next);
    }
    // Guests are rate limited by IP (the limiter ignores guest uids), never by a
    // client-chosen id, which would give each request its own fresh bucket.
    req.user = { uid: 'guest_user', isGuest: true };
    return next();
  };

  // Unlike /daily this route never creates a missing reading, even yesterday while
  // it is still in the generation window. Clients must not fall back to /daily.
  app.get('/horoscope/published', softAuth, deps.perUserLimiter, async (req, res) => {
    const sign = String(req.query.sign || '').toLowerCase();
    const dateId = String(req.query.date || '');
    if (!ZODIAC_SIGNS.includes(sign)) return res.status(400).json({ error: 'Valid zodiac sign is required' });
    if (!isArchiveDate(dateId) && !isServableDate(dateId)) {
      return res.status(400).json({ error: 'Date is outside the servable window' });
    }
    try {
      const published = await readArchivedHoroscope(sign, dateId, deps);
      if (!published) return res.status(404).json({ error: 'No reading was published for that date' });
      return res.json({ ...published, archived: true });
    } catch (error) {
      console.error('Error reading published horoscope:', error.message);
      return res.status(503).json({ error: 'Reading service temporarily unavailable' });
    }
  });

  app.get(
    '/horoscope/daily',
    softAuth,
    deps.perUserLimiter,
    async (req, res) => {
      const sign = String(req.query.sign || '').toLowerCase();
      const dateId = String(req.query.date || utcDateId(0));

      if (!ZODIAC_SIGNS.includes(sign)) {
        return res.status(400).json({ error: 'Valid zodiac sign is required' });
      }
      if (isArchiveDate(dateId)) {
        try {
          const archived = await readArchivedHoroscope(sign, dateId, deps);
          if (!archived) return res.status(404).json({ error: 'No reading was published for that date' });
          return res.json({ ...archived, archived: true });
        } catch (error) {
          console.error('Error reading archived horoscope:', error.message);
          return res.status(503).json({ error: 'Reading service temporarily unavailable' });
        }
      }
      if (!isServableDate(dateId)) {
        return res.status(400).json({ error: 'Date is outside the servable window' });
      }

      try {
        const horoscope = await getSharedHoroscope(sign, dateId, deps);
        if (!horoscope) {
          // 503, not 200-with-empty: the client has offline content for this and must be able
          // to tell "not ready" from "this is today's reading", or it caches a blank all day.
          return res.status(503).json({ error: 'Reading is still being prepared', retryAfterMs: 4000 });
        }
        return res.json(horoscope);
      } catch (error) {
        console.error('Error in /horoscope/daily:', error.message);
        return res.status(503).json({ error: 'Reading service temporarily unavailable' });
      }
    }
  );

  // Regenerates every sign for several dates. Service credentials only: any signed-in
  // user used to be able to trigger it, which is dozens of model calls per request.
  app.post(
    '/horoscope/warm',
    deps.verifyAuthenticatedRequest,
    deps.requireService || ((req, res, next) => (req.user?.isService ? next() : res.status(403).json({ error: 'Service credentials required' }))),
    async (req, res) => {
      try {
        const summary = await warmSharedHoroscopes(deps);
        return res.json({ success: true, summary });
      } catch (error) {
        console.error('Error in /horoscope/warm:', error.message);
        return res.status(500).json({ error: 'Warm-up failed' });
      }
    }
  );
}

module.exports = {
  isArchiveDate,
  dailyLuckyColour,
  moonHouseFor,
  ZODIAC_SIGNS,
  CATEGORY_HOUSES,
  registerDailyHoroscopeRoutes,
  warmSharedHoroscopes,
  pruneSharedHoroscopes,
  // Exported for tests and for reasoning about the model in isolation.
  scoresForSign,
  houseFrom,
  isServableDate,
  buildPrompt,
  parseGenerated,
  previousReading,
  dailyVariety,
  simpleColour,
  simpleMood,
  dailyLuckyNumber,
  seededExtras,
  freshPick,
  toWestern,
  lahiriAyanamsa,
  generateReading,
  getSharedHoroscope,
};
