'use strict';

/**
 * Headline guard for daily readings.
 *
 * Models (and our own old local fallbacks) drift towards mood-poetry titles like
 * "Serene Alignment & Luminous Inner Peace": two abstract nouns stacked with "&", dressed in
 * words that would be just as true of any sign on any day. A reader cannot act on that.
 *
 * New headlines give one concrete instruction in at most 8 words.
 * Existing concrete titles remain readable without rewriting a published reading.
 *
 * `vagueHeadlineReasons` says why a headline fails; `concreteFallbackHeadline` builds a
 * deterministic replacement from the day's real transit data (the Moon's house from the sign,
 * without a predicted deadline); `ensureConcreteHeadline` combines the two.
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
  2: 'Check one bill or payment',
  3: 'Send the message you delayed',
  4: 'Fix one thing at home',
  5: 'Make a plan for fun',
  6: 'Clear one nagging work task',
  7: 'Speak plainly with your partner',
  8: 'Settle a shared money question',
  9: 'Ask a mentor one question',
  10: 'Pitch your boss one idea',
  11: 'Call back a waiting friend',
  12: 'Go to bed early',
};

const SIGNS = [
  'aries', 'taurus', 'gemini', 'cancer', 'leo', 'virgo',
  'libra', 'scorpio', 'sagittarius', 'capricorn', 'aquarius', 'pisces',
];
function seed(str) {
  let h = 0;
  for (let i = 0; i < str.length; i += 1) h = (h * 31 + str.charCodeAt(i)) >>> 0;
  return h;
}

/** A short instruction from the Moon's house; never invent a deadline. */
function concreteFallbackHeadline({ sign, dateId, planets } = {}) {
  const signIndex = SIGNS.indexOf(String(sign || '').toLowerCase());
  const moon = Array.isArray(planets)
    ? planets.find((p) => String(p.name || '').toLowerCase() === 'moon' && Number.isInteger(p.signIndex))
    : null;
  const safeDate = /^\d{4}-\d{2}-\d{2}$/.test(dateId || '') ? dateId : '2000-01-01';
  if (moon && signIndex >= 0) {
    const house = ((((moon.signIndex - signIndex) % 12) + 12) % 12) + 1;
    return HOUSE_SITUATION[house];
  }
  const house = (seed(`${sign}|${safeDate}`) % 12) + 1;
  return HOUSE_SITUATION[house];
}

/** The headline if it is concrete, otherwise the transit-built fallback. */
function ensureConcreteHeadline(title, ctx) {
  const t = typeof title === 'string' ? title.trim().replace(/[.!]+$/, '') : '';
  return isVagueHeadline(t) ? concreteFallbackHeadline(ctx) : t;
}

/** Prompt text shared by every generator that writes a headline. */
const HEADLINE_RULE =
  'At most 8 plain words giving one instruction the reader feels personally: how to act or ' +
  'feel today, not a chore. Start with a verb, e.g. "Let them come to you this time" or ' +
  '"Ask the question you keep putting off". No planet names, predicted outcomes or invented deadlines. ' +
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
};
