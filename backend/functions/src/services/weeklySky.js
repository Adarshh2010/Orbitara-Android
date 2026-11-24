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
  if (v === null || v === undefined || v === '') return null;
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


/** How the Moon colours a day in each sign: the mood, what it suits, what to go easy on. */
const MOON_DAYS = [
  { mood: 'quick and direct', good: 'starting things, a hard workout, saying the sentence you have been holding back', easy: 'rushing, or arguing to win' },
  { mood: 'slow and steady', good: 'cooking, money admin, anything you can touch and finish', easy: 'digging in your heels, comfort spending' },
  { mood: 'curious and talkative', good: 'calls, writing, errands, learning one small thing', easy: 'scattering yourself across ten tabs' },
  { mood: 'tender and homeward', good: 'family, home, cooking for someone, an early night', easy: 'taking things personally' },
  { mood: 'warm and expressive', good: 'making things, dates, being seen, play', easy: 'needing applause' },
  { mood: 'precise and useful', good: 'lists, health habits, fixing what is broken', easy: 'picking at yourself or others' },
  { mood: 'social and fair-minded', good: 'making up, meetings, anything that needs both sides', easy: 'people-pleasing, putting off a decision' },
  { mood: 'deep and private', good: 'honest talks, research, letting something go', easy: 'suspicion and old grudges' },
  { mood: 'restless and hopeful', good: 'travel plans, study, the bigger picture', easy: 'promising more than the week holds' },
  { mood: 'serious and steady', good: 'work that matters, planning, a clear boundary', easy: 'working straight through your rest' },
  { mood: 'clear and independent', good: 'friends, groups, new ideas, sorting your tech', easy: 'stepping away from your own feelings' },
  { mood: 'soft and dreamy', good: 'rest, music, art, small kindnesses', easy: 'escaping, or vague promises' },
];

/** The planet each weekday is named for, in English and the Romance languages alike. */
const DAY_RULERS = {
  Monday: { planet: 'Moon', emoji: '🌙' },
  Tuesday: { planet: 'Mars', emoji: '🔥' },
  Wednesday: { planet: 'Mercury', emoji: '💬' },
  Thursday: { planet: 'Jupiter', emoji: '🌿' },
  Friday: { planet: 'Venus', emoji: '🌹' },
  Saturday: { planet: 'Saturn', emoji: '🪐' },
  Sunday: { planet: 'Sun', emoji: '☀️' },
};

// Quarters and the full and new Moon are named only near the exact moment; between them, the
// crescent or gibbous phase.
const PHASES = [
  [7, 'New Moon', '🌑'], [83, 'Waxing crescent', '🌒'], [97, 'First quarter', '🌓'], [173, 'Waxing gibbous', '🌔'],
  [187, 'Full Moon', '🌕'], [263, 'Waning gibbous', '🌖'], [277, 'Last quarter', '🌗'], [353, 'Waning crescent', '🌘'], [360, 'New Moon', '🌑'],
];

function phaseOf(date) {
  const angle = Astronomy.MoonPhase(date);
  const [, name, emoji] = PHASES.find(([limit]) => angle < limit);
  const lit = Math.round(Astronomy.Illumination(Astronomy.Body.Moon, date).phase_fraction * 100);
  return { angle, name, emoji, lit };
}

/** When the Moon changes sign between [start] and [end], to the minute, or null. */
function moonIngress(start, end) {
  const a = siderealSign('Moon', start);
  const b = siderealSign('Moon', end);
  if (a === b) return null;
  let lo = start.getTime();
  let hi = end.getTime();
  for (let i = 0; i < 30; i++) {
    const mid = (lo + hi) / 2;
    if (siderealSign('Moon', new Date(mid)) === a) lo = mid; else hi = mid;
  }
  return { at: new Date(hi), from: a, to: b };
}

/**
 * Monday to Saturday of the week that starts after [from], each as the reader lives it (their
 * UTC offset): the Moon's sign and phase at local noon, the minute it changes sign that day, the
 * part of the chart it lights (with a rising sign), and the week's events that fall on the day.
 */
function days({ risingSign, from = new Date(), tzOffsetMinutes = 0 } = {}) {
  const rising = validSign(risingSign);
  const tz = tzOffsetMinutes || 0;
  const local = new Date(from.getTime() + tz * 60000);
  const toMonday = ((8 - local.getUTCDay()) % 7) || 7;
  const mondayLocal = Date.UTC(local.getUTCFullYear(), local.getUTCMonth(), local.getUTCDate() + toMonday);
  const span = week({ risingSign: rising, from: new Date(mondayLocal - tz * 60000 - DAY_MS), tzOffsetMinutes: tz });
  const out = [];
  for (let i = 0; i < 6; i++) {
    const startUtc = new Date(mondayLocal + i * DAY_MS - tz * 60000);
    const endUtc = new Date(startUtc.getTime() + DAY_MS);
    const noon = new Date(startUtc.getTime() + DAY_MS / 2);
    const sign = siderealSign('Moon', noon);
    const house = houseOf(sign, rising);
    const weekday = WEEKDAYS[(1 + i) % 7];
    out.push({
      date: new Date(mondayLocal + i * DAY_MS),
      weekday,
      ruler: DAY_RULERS[weekday],
      moonSign: sign,
      moonHouse: house,
      theme: house ? HOUSE_THEMES[house - 1] : null,
      phase: phaseOf(noon),
      ingress: moonIngress(startUtc, endUtc),
      ...MOON_DAYS[sign],
      events: span.items.filter((it) => it.on >= startUtc && it.on < endUtc),
    });
  }
  return { days: out, items: span.items, week: span };
}

/**
 * The slow changes of the coming year for one reader: Jupiter and Saturn changing sign over the
 * next twelve months, then Mars, earliest first. For the birthday email's "your year ahead" and
 * the come-back email's "something big is coming".
 */
function yearAhead({ risingSign, from = new Date(), months = 12 } = {}) {
  const rising = validSign(risingSign);
  const end = new Date(from.getTime() + months * 30.44 * DAY_MS);
  const slow = [...ingresses('Jupiter', from, end, rising), ...ingresses('Saturn', from, end, rising)];
  const mars = ingresses('Mars', from, end, rising);
  return [...slow, ...mars].sort((a, b) => a.on - b.on);
}

module.exports = { week, days, yearAhead, phaseOf, ordinal, houseOf, siderealSign, SIGNS, HOUSE_THEMES, HOUSE_PROMPTS, MOON_DAYS, DAY_RULERS };
