'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { buildPrompt, parseGenerated } = require('../dailyHoroscope');

const planets = [
  { name: 'Moon', longitude: 212, signIndex: 7, rasi: 'Vrischika', retrograde: false },
  { name: 'Saturn', longitude: 335, signIndex: 11, rasi: 'Meena', retrograde: true },
];

test('the prompt anchors the day on the Moon and its house from the sign', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '');
  assert.match(systemOverride, /WHAT IS NEW TODAY: the Moon is in Vrischika, the 9th house from Pisces/);
  assert.match(systemOverride, /learning, travel, beliefs and advice from mentors/);
});

test('the prompt tells the model not to repeat yesterday', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '', {
    headline: 'Quiet Waters Run Deep',
    todo: 'Call your sister tonight.',
    opening: 'Today feels slow',
  });
  assert.match(systemOverride, /Quiet Waters Run Deep/);
  assert.match(systemOverride, /Do not reuse that headline/);
});

test('without positions the prompt names nothing and has no Moon block', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', null, '');
  assert.doesNotMatch(systemOverride, /WHAT IS NEW TODAY/);
  assert.match(systemOverride, /No verified transit data/);
});

test('headline, embrace and release survive parsing (they were being dropped)', () => {
  const parsed = parseGenerated(JSON.stringify({
    headline: 'A message worth sending',
    text: 'The Moon moves into your 9th house today. Plans feel bigger.',
    embrace: ['Ask a mentor'],
    release: ['Scrolling late'],
    todo: 'Text one person you learn from.',
  }));
  assert.equal(parsed.headline, 'A message worth sending');
  assert.deepEqual(parsed.embrace, ['Ask a mentor']);
  assert.deepEqual(parsed.release, ['Scrolling late']);
});
