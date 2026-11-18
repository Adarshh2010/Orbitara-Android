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

/**
 * What to do, by the Moon's house from the sign: eight for each house, so a fallback headline
 * changes with the sign and the day instead of repeating. Each at most 6 words, verb first,
 * one thing a reader can actually do today.
 */
const HOUSE_SITUATION = {
  1: ['Put your own plan first', 'Say yes to what you want', 'Wear the thing you love', 'Start before you feel ready',
    'Back yourself in the first meeting', 'Take the seat at the front', 'Let them see you try', 'Choose you, just this once'],
  2: ['Check one bill or payment', 'Ask what it really costs', 'Keep the receipt this time', 'Name your price out loud',
    'Sleep on the big purchase', 'Count what you already have', 'Move one payment off autopilot', 'Spend on what lasts'],
  3: ['Send the message you delayed', 'Say it in one line', 'Call instead of typing', 'Ask the question you keep skipping',
    'Reply to the one that matters', 'Write it down before you forget', 'Take the short trip', 'Listen to the end'],
  4: ['Fix one thing at home', 'Call the family member first', 'Make your room feel yours', 'Eat a proper meal at home',
    'Let home be quiet tonight', 'Clear the space you avoid', 'Visit the people who raised you', 'Stay in and mean it'],
  5: ['Make a plan for fun', 'Flirt a little more than usual', 'Do the thing just for joy', 'Show them what you made',
    'Say yes to the late invite', 'Play before you work', 'Text the one you think about', 'Make something with your hands'],
  6: ['Clear one nagging work task', 'Drink water before coffee', 'Finish what you started Monday', 'Walk before the long sitting',
    'Book the appointment you postponed', 'Do the dull part first', 'Tidy the desk, then begin', 'Leave work on time'],
  7: ['Speak plainly with your partner', 'Meet them halfway today', 'Ask what they need from you', 'Let them go first',
    'Say the kind thing first', 'Keep the promise you made', 'Agree on one small thing', 'Look them in the eye'],
  8: ['Settle a shared money question', 'Say what you have been holding', 'Trust them with one secret', 'Let the old hurt go',
    'Read the fine print twice', 'Ask for what you are owed', 'Close one door gently', 'Keep this one to yourself'],
  9: ['Ask a mentor one question', 'Read the thing you saved', 'Plan the trip you keep imagining', 'Learn one new word of it',
    'Say what you actually believe', 'Take the longer view today', 'Sign up for the class', 'Ask someone far away'],
  10: ['Pitch your boss one idea', 'Ask for the bigger task', 'Put your name on it', 'Dress for the job ahead',
    'Show the work you hide', 'Say yes to being seen', 'Make the call you dread', 'Lead the first five minutes'],
  11: ['Call back a waiting friend', 'Join the group you watch', 'Ask a friend for help', 'Make the plan with them',
    'Share the dream out loud', 'Introduce two people you like', 'Say yes to the group chat', 'Thank the one who showed up'],
  12: ['Go to bed early', 'Take an hour for yourself', 'Say no without explaining', 'Let the day be slow',
    'Write down what you feel', 'Rest before you decide', 'Turn the phone face down', 'Keep your plans to yourself'],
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
  // The day and sign choose which of the house's lines, so the same house reads differently.
  const pick = (house) => {
    const lines = HOUSE_SITUATION[house];
    return lines[seed(`${sign}|${safeDate}|line`) % lines.length];
  };
  if (moon && signIndex >= 0) {
    const house = ((((moon.signIndex - signIndex) % 12) + 12) % 12) + 1;
    return pick(house);
  }
  const house = (seed(`${sign}|${safeDate}`) % 12) + 1;
  return pick(house);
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
