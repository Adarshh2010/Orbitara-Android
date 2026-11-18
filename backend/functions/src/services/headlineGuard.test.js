'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  isVagueHeadline,
  vagueHeadlineReasons,
  concreteFallbackHeadline,
  ensureConcreteHeadline,
  MAX_HEADLINE_WORDS,
} = require('./headlineGuard');
const { toWestern, parseGenerated, buildPrompt } = require('../../dailyHoroscope');

// Sample model outputs seen in production and in the old local fallback list.
const VAGUE = [
  'Serene Alignment & Luminous Inner Peace',
  'Cosmic Alignment & Clarity',
  'Radiant Authority & Creative Spark',
  'Harmonious Dialogue & Graceful Balance',
  'Intuitive Flow & Emotional Equilibrium',
  'Transformative Insight & Rebirth Energy',
  'Ethereal Calm Settles In',
  'Methodical Clarity and Professional Order',
  'A day when everything you have been waiting for finally starts to move',
  '',
];

const CONCRETE = [
  'Say the hard thing before Thursday',
  'A money conversation goes your way after 3 PM',
  'Answer the work email before lunch',
  'Call your sister back this evening',
];

test('vague mood-poetry headlines are rejected', () => {
  for (const h of VAGUE) assert.ok(isVagueHeadline(h), `should reject: "${h}" (${vagueHeadlineReasons(h)})`);
});

test('concrete situation + timing headlines pass', () => {
  for (const h of CONCRETE) assert.deepEqual(vagueHeadlineReasons(h), [], h);
});

// Sidereal Moon 212° on 2026-09-23 -> tropical Scorpio, the 9th house from Pisces.
const planets = toWestern([
  { name: 'Moon', longitude: 212, signIndex: 7, rasi: 'Vrischika', retrograde: false },
  { name: 'Saturn', longitude: 335, signIndex: 11, rasi: 'Meena', retrograde: true },
], '2026-09-23');

test('fallback is built from the Moon house without inventing a deadline, and is itself concrete', () => {
  const h = concreteFallbackHeadline({ sign: 'pisces', dateId: '2026-09-23', planets });
  // The Moon's 9th house from Pisces: one of that house's lines, chosen by sign and date.
  assert.ok(['Ask a mentor one question', 'Read the thing you saved', 'Plan the trip you keep imagining',
    'Learn one new word of it', 'Say what you actually believe', 'Take the longer view today',
    'Sign up for the class', 'Ask someone far away'].includes(h), h);
  assert.doesNotMatch(h, /before|after|tonight/);
  assert.equal(isVagueHeadline(h), false, h);
  // Deterministic.
  assert.equal(concreteFallbackHeadline({ sign: 'pisces', dateId: '2026-09-23', planets }), h);
});

test('every sign x every Moon house fallback stays concrete and within the word cap', () => {
  const signs = ['aries', 'taurus', 'gemini', 'cancer', 'leo', 'virgo', 'libra', 'scorpio',
    'sagittarius', 'capricorn', 'aquarius', 'pisces'];
  for (const sign of signs) {
    for (let moonSign = 0; moonSign < 12; moonSign += 1) {
      for (const deg of [1, 15, 29.5]) {
        const p = [{ name: 'Moon', longitude: moonSign * 30 + deg, signIndex: moonSign }];
        const h = concreteFallbackHeadline({ sign, dateId: '2026-10-06', planets: p });
        assert.equal(isVagueHeadline(h), false, `${sign}/${moonSign}/${deg}: ${h}`);
        assert.ok(h.split(/\s+/).length <= MAX_HEADLINE_WORDS, h);
      }
    }
    const noSky = concreteFallbackHeadline({ sign, dateId: '2026-10-06', planets: null });
    assert.equal(isVagueHeadline(noSky), false, noSky);
  }
});

test('ensureConcreteHeadline keeps good titles and rewrites vague ones', () => {
  const ctx = { sign: 'pisces', dateId: '2026-09-23', planets };
  assert.equal(ensureConcreteHeadline('Say the hard thing before Thursday.', ctx), 'Say the hard thing before Thursday');
  const fixed = ensureConcreteHeadline('Serene Alignment & Luminous Inner Peace', ctx);
  assert.notEqual(fixed, 'Serene Alignment & Luminous Inner Peace');
  assert.equal(isVagueHeadline(fixed), false);
});

test('validator over parsed sample model outputs', () => {
  const samples = [
    { headline: 'Serene Alignment & Luminous Inner Peace', ok: false },
    { headline: 'Cosmic Harmony Awaits You', ok: false },
    { headline: 'Settle the rent question before Friday', ok: true },
  ];
  for (const s of samples) {
    const raw = JSON.stringify({ headline: s.headline, text: 'Today feels steady. '.repeat(15) });
    const parsed = parseGenerated(raw);
    const out = ensureConcreteHeadline(parsed.headline, { sign: 'pisces', dateId: '2026-09-23', planets });
    assert.equal(out === s.headline, s.ok, s.headline);
    assert.equal(isVagueHeadline(out), false);
  }
});

test('the daily prompt asks for a concrete instruction headline', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '');
  assert.match(systemOverride, /At most 8 plain words giving one instruction the reader feels personally/);
  assert.match(systemOverride, /No "&"|No '&'/);
});

test('the fallback varies by day within the same house', () => {
  const seen = new Set();
  for (let d = 1; d <= 28; d += 1) {
    seen.add(concreteFallbackHeadline({ sign: 'pisces', dateId: `2026-09-${String(d).padStart(2, '0')}`, planets }));
  }
  assert.ok(seen.size >= 4, [...seen].join(' | '));
});
