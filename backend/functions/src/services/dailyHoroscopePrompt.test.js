'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const { buildPrompt, parseGenerated, toWestern, lahiriAyanamsa } = require('../../dailyHoroscope');

// Sidereal (as the ephemeris snapshot stores them), converted the way production does.
const planets = toWestern([
  { name: 'Moon', longitude: 212, signIndex: 7, rasi: 'Vrischika', retrograde: false },
  { name: 'Saturn', longitude: 335, signIndex: 11, rasi: 'Meena', retrograde: true },
], '2026-09-23');

test('the prompt anchors the day on the Moon and its house from the sign', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '');
  assert.match(systemOverride, /WHAT IS NEW TODAY: the Moon is in Scorpio, the 9th house from Pisces/);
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

test('positions are converted to the Western zodiac for Tier-1 readers', () => {
  const ayanamsa = lahiriAyanamsa('2026-09-23');
  assert.ok(ayanamsa > 24.1 && ayanamsa < 24.3, `ayanamsa ${ayanamsa}`);
  // 350° sidereal (late Pisces) is early Aries in the tropical zodiac.
  const [p] = toWestern([{ name: 'Sun', longitude: 350, signIndex: 11, rasi: 'Meena' }], '2026-09-23');
  assert.equal(p.sign, 'Aries');
  assert.equal(p.signIndex, 0);
});

test('the prompt is Western and names no Sanskrit signs', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '');
  assert.match(systemOverride, /Western tropical zodiac/);
  assert.doesNotMatch(systemOverride, /Vrischika|Meena|sidereal/);
});

test('mood and colour are kept to simple words anyone can picture', () => {
  const { simpleColour, simpleMood } = require('../../dailyHoroscope');
  assert.equal(simpleColour('Deep sapphire'), 'Blue');
  assert.equal(simpleColour('rose gold'), 'Gold');
  assert.equal(simpleColour('Charcoal grey'), 'Grey');
  assert.equal(simpleColour('Lavender'), 'Purple');
  assert.equal(simpleColour('Ultraviolet shimmer'), 'Purple');
  assert.equal(simpleColour(''), '');
  assert.equal(simpleMood('Quietly hopeful'), 'Hopeful');
  assert.equal(simpleMood('calm'), 'Calm');
  assert.equal(simpleMood('reflective, open'), 'Reflective');
});

test('parsed readings carry the simplified mood and colour', () => {
  const parsed = parseGenerated(JSON.stringify({
    headline: 'A good day to finish things',
    text: 'Today feels steady and clear.',
    mood: 'serenely confident',
    luckyColor: 'Emerald',
  }));
  assert.equal(parsed.mood, 'Confident');
  assert.equal(parsed.luckyColor, 'Green');
});

test('the prompt lists the last three days of advice so the todo never repeats', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '', {
    headline: 'Slow start, strong finish',
    todo: 'Reply to one message you have left unread.',
    opening: 'Today starts slow',
    recentTodos: ['Reply to one message you have left unread.', 'Take a ten minute walk after lunch.'],
    recentMoods: ['Calm'],
    recentColors: ['Blue'],
  });
  assert.match(systemOverride, /Take a ten minute walk after lunch/);
  assert.match(systemOverride, /pick different ones today/);
  assert.match(systemOverride, /12 words maximum/);
  assert.match(systemOverride, /No idioms or slang/);
});

test('previousReading reads fourteen days and skips missing ones', async () => {
  const { previousReading } = require('../../dailyHoroscope');
  const store = {
    '2026-09-22_pisces': { status: 'ready', headline: 'H1', todo: 'Todo one', text: 'Open one. Rest.', mood: 'Calm', luckyColor: 'Blue' },
    '2026-09-09_pisces': { status: 'ready', headline: 'Older headline' },
    '2026-09-08_pisces': { status: 'ready', headline: 'Outside window' },
    '2026-09-20_pisces': { status: 'ready', headline: 'H3', todo: 'Todo three', text: 'Open three.', mood: 'Busy', luckyColor: 'Red' },
  };
  const deps = { db: { collection: () => ({ doc: (id) => ({ get: async () => ({ exists: !!store[id], data: () => store[id] }) }) }) } };
  const prev = await previousReading('pisces', '2026-09-23', deps);
  assert.equal(prev.headline, 'H1');
  assert.deepEqual(prev.recentHeadlines, ['H1', 'H3', 'Older headline']);
  assert.deepEqual(prev.recentTodos, ['Todo one', 'Todo three']);
  assert.deepEqual(prev.recentMoods, ['Calm', 'Busy']);
  assert.deepEqual(prev.recentColors, ['Blue', 'Red']);
});

test('daily writing supports agency and varied everyday examples without invented timed events', () => {
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '');
  assert.match(systemOverride, /No ominous warnings/);
  assert.match(systemOverride, /manageable next step/);
  assert.match(systemOverride, /fits the supplied Moon and house theme/);
  assert.match(systemOverride, /Day-sized predictions only; never an exact clock time or a life-sized event/);
  assert.match(systemOverride, /THE DAY, TRUTHFULLY\./);
  assert.match(systemOverride, /Genuinely useful: by the end the\n  reader knows what to do differently today/);
  assert.match(systemOverride, /no "not X, but Y" or "X, not Y" contrasts/);
  assert.doesNotMatch(systemOverride, /say what it means straight after/);
});

test('the twelve signs of one day get different openings and pick areas', () => {
  const { dailyVariety, ZODIAC_SIGNS } = require('../../dailyHoroscope');
  for (const day of ['2026-10-30', '2026-10-31', '2027-02-28']) {
    const v = ZODIAC_SIGNS.map((s) => dailyVariety(s, day));
    for (const key of ['opening', 'pickArea']) {
      assert.equal(new Set(v.map((x) => x[key])).size, 12, `${day} ${key}`);
    }
  }
  assert.notEqual(dailyVariety('aries', '2026-10-30').opening, dailyVariety('aries', '2026-10-31').opening);
});

test('the prompt carries the sign\'s opening, pick area and recent picks, and no scripted beat', () => {
  const { dailyVariety } = require('../../dailyHoroscope');
  const v = dailyVariety('pisces', '2026-09-23');
  const { systemOverride } = buildPrompt('pisces', '2026-09-23', planets, '', {
    headline: 'H', todo: 'T', opening: 'O', recentPicks: ['Blue pen', 'Late coffee'],
  });
  assert.ok(systemOverride.includes(v.opening));
  assert.ok(systemOverride.includes(v.pickArea));
  assert.doesNotMatch(systemOverride, /this exact beat/);
  assert.deepEqual(parseGenerated(JSON.stringify({ headline: 'Go', text: 'Short text here.', embrace: ['ink pen'] })).embrace, ['Ink pen']);
  assert.match(systemOverride, /do not reuse any: Blue pen, Late coffee/);
});
