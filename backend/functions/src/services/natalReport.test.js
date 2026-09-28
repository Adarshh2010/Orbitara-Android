'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const r = require('./reportWritingService');

const facts = {
  name: 'Aarav',
  birthTimeKnown: true,
  rising: 'Virgo',
  placements: [
    { body: 'Sun', sign: 'Leo', house: 12, degree: 22.4 },
    { body: 'Moon', sign: 'Aries', house: 8, nakshatra: 'Bharani' },
    { body: 'Venus', sign: 'Cancer', house: 11 },
    { body: 'Saturn', sign: 'Pisces', house: 7, retrograde: true },
    { body: 'Rahu', sign: 'Pisces', house: 7 },
  ],
  elements: { Fire: 2, Earth: 0, Air: 0, Water: 3 },
  aspects: [{ a: 'Sun', b: 'Moon', aspect: 'trine', orb: 2.3 }],
};

test('natal is a report kind with validated facts', () => {
  assert.ok(r.KINDS.includes('natal'));
  const f = r.validateFacts('natal', facts);
  assert.equal(f.rising, 'Virgo');
  assert.equal(f.placements.length, 5);
  assert.equal(f.placements[3].retrograde, true);
});

test('unknown birth time strips houses and rising, and the prompt forbids them', () => {
  const f = r.validateFacts('natal', { ...facts, birthTimeKnown: false });
  assert.equal(f.rising, null);
  assert.ok(f.placements.every((p) => p.house === null));
  const { system } = r.buildPrompt('natal', f, r.partsFor('natal', f)[0]);
  assert.match(system, /Never mention a house number, a rising sign or an ascendant/);
});

test('natal facts reject invented bodies, duplicates and a missing Sun', () => {
  assert.throws(() => r.validateFacts('natal', { ...facts, placements: [...facts.placements, { body: 'Chiron', sign: 'Leo' }] }));
  assert.throws(() => r.validateFacts('natal', { ...facts, placements: [...facts.placements, { body: 'Sun', sign: 'Leo' }] }));
  assert.throws(() => r.validateFacts('natal', { ...facts, placements: facts.placements.slice(1) }));
});

test('natal parts cover every planet once, and the prompt never names a zodiac system', () => {
  const f = r.validateFacts('natal', facts);
  const parts = r.partsFor('natal', f);
  const bodies = parts.flatMap((p) => (p.template.planets || []).map((x) => x.body));
  assert.deepEqual(bodies.sort(), f.placements.map((p) => p.body).sort());
  const { system } = r.buildPrompt('natal', f, parts[0]);
  assert.match(system, /Do not mention which zodiac system/);
});

test('natal merge keeps planets by body and every overview field', () => {
  const f = r.validateFacts('natal', facts);
  const merged = r.mergeParts('natal', {
    overview: { openingTitle: 'A quiet fire', opening: ['One.', 'Two.', 'Three.'], planets: [{ body: 'Sun', title: 'The private sun', essence: 'Your Sun in Leo sits in your 12th house.' }] },
    planets: { planets: [{ body: 'Rahu', title: 'Pulled toward partnership', essence: 'Rahu in your 7th house.' }], letter: 'Dear Aarav, keep going.' },
  }, r.sanitiseContext('natal', f));
  assert.deepEqual(Object.keys(merged.planets).sort(), ['Rahu', 'Sun']);
  assert.equal(merged.openingTitle, 'A quiet fire');
  assert.ok(merged.letter.startsWith('Dear Aarav'));
  assert.ok(Array.isArray(merged.strengths));
});
