'use strict';

/**
 * Headline guard for daily readings.
 *
 * Models (and our own old local fallbacks) drift towards mood-poetry titles like
 * "Serene Alignment & Luminous Inner Peace": two abstract nouns stacked with "&", dressed in
 * words that would be just as true of any sign on any day. A reader cannot act on that.
 *
 * A headline must name a concrete life situation and a timing, in at most 8 words:
 * "Say the hard thing before Thursday", "A money conversation goes your way after 3 PM".
 *
 * `vagueHeadlineReasons` says why a headline fails; `concreteFallbackHeadline` builds a
 * deterministic replacement from the day's real transit data (the Moon's house from the sign,
 * and when the Moon leaves its current sign); `ensureConcreteHeadline` combines the two.
 * The app mirrors the word list in data/HeadlineGuard.kt — keep them in step.
 */

// "About 8": the prompt asks for 8; one extra word of slack so "after 3 PM" timings fit.
const MAX_HEADLINE_WORDS = 9;

/** Words that never belong in a headline. Matched as whole words, case-insensitive. */
const VAGUE_TITLE_WORDS = [
  'serene', 'serenity', 'luminous', 'cosmic', 'cosmos', 'alignment', 'aligned', 'harmony',
  'harmonious', 'harmonic', 'radiant', 'radiance', 'ethereal', 'celestial', 'energy',
  'energies', 'abundance', 'journey', 'equilibrium', 'tranquil', 'tranquility', 'divine',
  'mystical', 'mystic', 'sacred', 'soulful', 'transcendent', 'awakening', 'vibration',
  'vibrations', 'universe', 'sovereign', 'resonance', 'elevated',
  'elevation', 'tapestry', 'realm', 'inner peace',
];

const VAGUE_RE = new RegExp(`\\b(?:${VAGUE_TITLE_WORDS.map((w) => w.replace(/ /g, '\\s+')).join('|')})\\b`, 'i');

/** Abstract-noun endings. Two or more in one short title reads as a stack of abstractions. */
const ABSTRACT_SUFFIX_RE = /^[a-z-]{4,}(?:ity|ness|ence|ance|ment|tion|sion|ism|hood|dom)$/i;

function words(title) {
  return String(title || '').trim().split(/\s+/).filter(Boolean);
}

/** Every reason the headline is not concrete. Empty array means it passes. */
function vagueHeadlineReasons(title) {
  const t = typeof title === 'string' ? title.trim() : '';
  const reasons = [];
  if (!t) return ['empty'];
  const w = words(t);
  if (w.length > MAX_HEADLINE_WORDS) reasons.push('too_long');
  if (/&|\+/.test(t)) reasons.push('ampersand_stack');
  if (VAGUE_RE.test(t)) reasons.push('vague_word');
  const abstract = w.filter((x) => ABSTRACT_SUFFIX_RE.test(x.replace(/[^a-z-]/gi, ''))).length;
  if (abstract >= 2) reasons.push('abstract_nouns');
  // "Noun & Noun" in Title Case with no verb-ish lowercase word: a label, not a headline.
  if (w.length >= 3 && w.every((x) => /^[A-Z]/.test(x) || /^(?:and|of|in|&|the|a|to)$/i.test(x)) &&
      /\band\b/i.test(t)) {
    reasons.push('label_stack');
  }
  return reasons;
}

function isVagueHeadline(title) {
  return vagueHeadlineReasons(title).length > 0;
}

/** What to do, by the Moon's house from the sign. Each at most 5 words. */
const HOUSE_SITUATION = {
  1: 'Put your own plan first',
  2: 'Check where your money goes',
  3: 'Send the message you delayed',
  4: 'Make home feel easy again',
  5: 'Make room for some fun',
  6: 'Clear one small nagging task',
  7: 'Speak plainly with someone close',
  8: 'Say the true thing gently',
  9: 'Learn one new thing',
  10: 'Let your effort be seen',
  11: 'Call back a waiting friend',
  12: 'Rest more than you think',
};

const WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const SIGNS = [
  'aries', 'taurus', 'gemini', 'cancer', 'leo', 'virgo',
  'libra', 'scorpio', 'sagittarius', 'capricorn', 'aquarius', 'pisces',
];
/** Mean daily motion of the Moon, degrees. */
const MOON_DEG_PER_DAY = 13.18;

function seed(str) {
  let h = 0;
  for (let i = 0; i < str.length; i += 1) h = (h * 31 + str.charCodeAt(i)) >>> 0;
  return h;
}

function weekdayAfter(dateId, days) {
  const ms = Date.parse(`${dateId}T12:00:00Z`) + days * 86400000;
  return WEEKDAYS[new Date(ms).getUTCDay()];
}

/**
 * The timing phrase: when the Moon leaves the sign it is in now (it sets the day's theme, so
 * that is when the window closes). Snapshot assumed at noon UTC of the date.
 */
function timingFromMoon(moon, dateId) {
  const degInSign = ((Number(moon.longitude) % 30) + 30) % 30;
  const daysLeft = (30 - degInSign) / MOON_DEG_PER_DAY;
  if (daysLeft < 0.45) return 'before this evening';
  if (daysLeft < 1.45) return 'before tomorrow night';
  return `before ${weekdayAfter(dateId, Math.floor(daysLeft + 0.5))}`;
}

/**
 * A deterministic, concrete headline from the day's sky.
 * With the Moon: its house from the sign picks the situation, its sign exit picks the timing.
 * Without positions: a situation seeded by sign and date, timed two days out.
 */
function concreteFallbackHeadline({ sign, dateId, planets } = {}) {
  const signIndex = SIGNS.indexOf(String(sign || '').toLowerCase());
  const moon = Array.isArray(planets)
    ? planets.find((p) => String(p.name || '').toLowerCase() === 'moon' && Number.isInteger(p.signIndex))
    : null;
  const safeDate = /^\d{4}-\d{2}-\d{2}$/.test(dateId || '') ? dateId : '2000-01-01';
  if (moon && signIndex >= 0) {
    const house = ((((moon.signIndex - signIndex) % 12) + 12) % 12) + 1;
    const timing = house === 12 ? 'tonight' : timingFromMoon(moon, safeDate);
    return `${HOUSE_SITUATION[house]} ${timing}`;
  }
  const house = (seed(`${sign}|${safeDate}`) % 12) + 1;
  const timing = house === 12 ? 'tonight' : `before ${weekdayAfter(safeDate, 2)}`;
  return `${HOUSE_SITUATION[house]} ${timing}`;
}

/** The headline if it is concrete, otherwise the transit-built fallback. */
/** Words that keep their capital in a sentence-case headline. */
const KEEP_CAPS = new Set([
  'I', 'Sun', 'Moon', 'Mercury', 'Venus', 'Mars', 'Jupiter', 'Saturn', 'Uranus', 'Neptune', 'Pluto',
  'Aries', 'Taurus', 'Gemini', 'Cancer', 'Leo', 'Virgo', 'Libra', 'Scorpio', 'Sagittarius', 'Capricorn',
  'Aquarius', 'Pisces', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday',
  'January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October',
  'November', 'December',
]);

/**
 * "Focus On Close Bonds" reads like a template; "Focus on close bonds" reads like a person.
 * Only a headline whose every longer word is capitalised is changed; names, planets, signs,
 * days and all-caps abbreviations (PM) keep their capitals.
 */
function sentenceCase(title) {
  const words = title.split(' ');
  if (words.length < 3) return title;
  const longer = words.filter((w) => /^[A-Za-z]/.test(w) && w.replace(/[^A-Za-z]/g, '').length > 3);
  if (longer.length === 0 || !longer.every((w) => /^[A-Z]/.test(w))) return title;
  return words.map((w, i) => {
    if (i === 0) return w;
    const bare = w.replace(/[^A-Za-z]/g, '');
    if (KEEP_CAPS.has(bare) || /^[A-Z]{2,}$/.test(bare)) return w;
    return w.toLowerCase();
  }).join(' ');
}

function ensureConcreteHeadline(title, ctx) {
  const t = typeof title === 'string' ? title.trim().replace(/[.!]+$/, '') : '';
  return isVagueHeadline(t) ? concreteFallbackHeadline(ctx) : sentenceCase(t);
}

/** Prompt text shared by every generator that writes a headline. */
const HEADLINE_RULE =
  'At most 8 plain words in sentence case, like a line a friend would text you: the feel of ' +
  'the day ("A soft, slow day at home") or the one thing worth doing ("Say yes to the small ' +
  'plan"). It must fit every reader of the sign, from a teenager to a grandparent: no meetings, ' +
  'bosses, colleagues, exams or children. Capital on the first word and on names only, never ' +
  'Title Case, never starting with "Focus on" or "Embrace". ' +
  'No "&", no stacked abstract nouns, and never: serene, luminous, cosmic, alignment, harmony, ' +
  'radiant, ethereal, energy, abundance, journey, celestial, inner peace.';

module.exports = {
  MAX_HEADLINE_WORDS,
  VAGUE_TITLE_WORDS,
  HEADLINE_RULE,
  vagueHeadlineReasons,
  isVagueHeadline,
  concreteFallbackHeadline,
  ensureConcreteHeadline,
  sentenceCase,
};
