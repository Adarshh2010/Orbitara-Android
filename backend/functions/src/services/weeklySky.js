/**
 * The week ahead for one reader, for the Sunday email. Mirrors the apps' SkyAhead.kt
 * (shared/src/commonMain/.../SkyAhead.kt): the same sidereal (Lahiri) whole-sign houses from
 * the rising sign, the same planets, the same copy. Keep the tables here in step with it.
 *
 * Positions come from astronomy-engine, which is more precise than the apps' series, so a
 * sign change that falls near midnight can land a day apart; the copy names weekdays, not
 * hours, so that is acceptable.
 */
const Astronomy = require('astronomy-engine');

const SIGNS = [
  'Aries', 'Taurus', 'Gemini', 'Cancer', 'Leo', 'Virgo',
  'Libra', 'Scorpio', 'Sagittarius', 'Capricorn', 'Aquarius', 'Pisces',
];

const HOUSE_THEMES = [
  'you, your body and how you meet the world',
  'money, what you value and what you own',
  'messages, siblings, short trips and how you think',
  'home, family and what makes you feel safe',
  'joy, romance, creativity and play',
  'work routines, health and daily habits',
  'partners, close ties and agreements',
  'intimacy, shared money and deep change',
  'travel, study, beliefs and the bigger picture',
  'career, reputation and what you are building',
  'friends, groups and hopes for the future',
  'rest, endings and your inner life',
];

const HOUSE_PROMPTS = [
  'What do I want people to notice about me now?',
  'What am I spending on that no longer matches what I value?',
  'What conversation have I been putting off?',
  'What would make home feel safer this month?',
  'When did I last do something only because it was fun?',
  'Which small habit would change my week the most?',
  'What do I need from the people closest to me?',
  'What am I holding on to that I am ready to change?',
  'What would I learn if nobody was watching?',
  'What am I building, and is it still mine?',
  'Who makes my future feel bigger?',
  'What do I need to rest from?',
];

const VERBS = {
  Sun: 'puts the light on',
  Mercury: 'turns your thinking towards',
  Venus: 'brings ease and affection to',
  Mars: 'brings energy, and some friction, to',
  Jupiter: 'opens doors in',
  Saturn: 'asks for patience and structure in',
};

const LASTS = {
  Sun: 'about a month',
  Mercury: 'about three weeks',
  Venus: 'about four weeks',
  Mars: 'about six weeks',
  Jupiter: 'about a year',
  Saturn: 'about two and a half years',
};

const WEIGHT = { Saturn: 0, Jupiter: 1, Moon: 2, Mars: 3, Venus: 4, Mercury: 5, Sun: 6 };
const STEP_DAYS = { Sun: 1, Mercury: 1, Venus: 1, Mars: 2, Jupiter: 5, Saturn: 5 };
const WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const DAY_MS = 86400000;

function ordinal(n) {
  const mod100 = n % 100;
  if (mod100 >= 11 && mod100 <= 13) return `${n}th`;
  return `${n}${({ 1: 'st', 2: 'nd', 3: 'rd' })[n % 10] || 'th'}`;
}

function norm360(d) {
  const r = d % 360;
  return r < 0 ? r + 360 : r;
}

/** Lahiri ayanamsa, the same linear form as the apps' PlanetaryTransitEngine.ayanamsaDeg. */
function ayanamsa(date) {
  const years = (date.getTime() / DAY_MS + 2440587.5 - 2451545.0) / 365.25;
  return 23.85306 + 0.0139552 * years;
}

function tropical(body, date) {
  if (body === 'Sun') return Astronomy.SunPosition(date).elon;
  if (body === 'Moon') return Astronomy.EclipticGeoMoon(date).lon;
  return Astronomy.Ecliptic(Astronomy.GeoVector(Astronomy.Body[body], date, true)).elon;
}

function siderealSign(body, date) {
  return Math.floor(norm360(tropical(body, date) - ayanamsa(date)) / 30) % 12;
}

function houseOf(sign, rising) {
  return Number.isInteger(rising) ? ((sign - rising + 12) % 12) + 1 : null;
}

function validSign(v) {
  const n = Number(v);
  return Number.isInteger(n) && n >= 0 && n <= 11 ? n : null;
}

function ingressItem(planet, sign, on, retro, rising) {
  const house = houseOf(sign, rising);
  const again = retro ? ' again' : '';
  const title = house ? `${planet} enters your ${ordinal(house)} house${again}` : `${planet} enters ${SIGNS[sign]}${again}`;
  const body = house
    ? `${planet} ${VERBS[planet]} ${HOUSE_THEMES[house - 1]}. It stays ${LASTS[planet]}.`
    : `${planet} ${VERBS[planet]} the part of your chart in ${SIGNS[sign]}. It stays ${LASTS[planet]}.`;
  const prompt = house ? HOUSE_PROMPTS[house - 1] : `What would I like to begin while ${planet} is in ${SIGNS[sign]}?`;
  return { kind: 'ingress', planet, sign, house, on, title, body, prompt };
}

function lunationItem(kind, sign, on, rising) {
  const house = houseOf(sign, rising);
  const name = kind === 'new_moon' ? 'New Moon' : 'Full Moon';
  const theme = house ? HOUSE_THEMES[house - 1] : null;
  const title = house ? `${name} in your ${ordinal(house)} house` : `${name} in ${SIGNS[sign]}`;
  let body;
  if (kind === 'new_moon') body = theme ? `A fresh start for ${theme}. Plant one small intention.` : 'A fresh start. Plant one small intention.';
  else body = theme ? `Something around ${theme} comes to light. Notice it, then let one thing go.` : 'Something comes to light. Notice it, then let one thing go.';
  const prompt = house ? HOUSE_PROMPTS[house - 1] : (kind === 'new_moon' ? 'What do I want to begin this month?' : 'What am I ready to let go of?');
  return { kind, planet: 'Moon', sign, house, on, title, body, prompt };
}

function ingresses(planet, start, end, rising) {
  const out = [];
  const step = STEP_DAYS[planet] * DAY_MS;
  let t = start.getTime();
  let sign = siderealSign(planet, new Date(t));
  while (t < end.getTime()) {
    const next = Math.min(t + step, end.getTime());
    const nextSign = siderealSign(planet, new Date(next));
    if (nextSign !== sign) {
      let lo = t;
      let hi = next;
      for (let i = 0; i < 24; i++) {
        const mid = (lo + hi) / 2;
        if (siderealSign(planet, new Date(mid)) === sign) lo = mid; else hi = mid;
      }
      out.push(ingressItem(planet, nextSign, new Date(hi), ((nextSign - sign + 12) % 12) === 11, rising));
      sign = nextSign;
    }
    t = next;
  }
  return out;
}

function lunations(start, end, rising) {
  const out = [];
  for (const [phase, kind] of [[0, 'new_moon'], [180, 'full_moon']]) {
    let from = start;
    while (from < end) {
      const found = Astronomy.SearchMoonPhase(phase, from, (end - from) / DAY_MS);
      if (!found) break;
      const when = found.date;
      out.push(lunationItem(kind, siderealSign('Moon', when), when, rising));
      from = new Date(when.getTime() + DAY_MS);
    }
  }
  return out;
}

/** The reader's weekday for [date], using their UTC offset in minutes. */
function weekdayFor(date, tzOffsetMinutes) {
  return WEEKDAYS[new Date(date.getTime() + (tzOffsetMinutes || 0) * 60000).getUTCDay()];
}

/**
 * The seven days from [from] for a reader with [risingSign] (0–11 sidereal, or null).
 * Returns the same shape as SkyAhead.Week on the apps.
 */
function week({ risingSign, from = new Date(), tzOffsetMinutes = 0 } = {}) {
  const rising = validSign(risingSign);
  const end = new Date(from.getTime() + 7 * DAY_MS);
  const items = [];
  for (const planet of Object.keys(STEP_DAYS)) items.push(...ingresses(planet, from, end, rising));
  items.push(...lunations(from, end, rising));
  items.sort((a, b) => (a.on - b.on) || ((WEIGHT[a.planet] ?? 9) - (WEIGHT[b.planet] ?? 9)));
  const lead = items.reduce((best, it) => (!best || (WEIGHT[it.planet] ?? 9) < (WEIGHT[best.planet] ?? 9) ? it : best), null);
  const moon = items.find((it) => it.kind !== 'ingress');
  const weekIndex = Math.floor(from.getTime() / (7 * DAY_MS));
  return {
    items,
    headline: lead ? lead.title : 'A quiet week in the sky',
    lines: items.length
      ? items.map((it) => `${weekdayFor(it.on, tzOffsetMinutes)}: ${it.title}. ${it.body}`)
      : ['No planet changes sign this week. It is a good week to finish what you started.'],
    practice: moon
      ? (moon.kind === 'new_moon' ? 'Sit for five minutes with the Moon meditation.' : 'Play a calm sound for ten minutes and let the day settle.')
      : 'Five minutes of the breathing meditation, once this week.',
    prompt: lead ? lead.prompt : HOUSE_PROMPTS[weekIndex % 12],
    needsBirthTime: rising === null,
  };
}

module.exports = { week, ordinal, houseOf, siderealSign, SIGNS, HOUSE_THEMES, HOUSE_PROMPTS };
