'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const pricing = require('../pricing');
const { resolveModel, mergeFollowUps } = require('./aiService');
const { resolveModelForUser } = require('./budgetService');

test('daily horoscope is written by GPT-4o for everyone', () => {
  assert.equal(resolveModel('horoscope', false), pricing.DEEP_MODEL);
  assert.equal(resolveModel('horoscope', true), pricing.DEEP_MODEL);
  assert.equal(pricing.DEEP_MODEL, 'openai/gpt-4o');
});

test('free readers get GPT-4o for their first ten questions, then GPT-4o mini', () => {
  assert.equal(pricing.FREE_WELCOME_PREMIUM_READINGS, 10);
  assert.equal(pricing.STANDARD_MODEL, 'openai/gpt-4o-mini');
});

test('pro questions 1-10 of the day are GPT-4o, 11+ GPT-4o mini', async () => {
  const q10 = await resolveModelForUser({ uid: 'p', isPremium: true, dailyCount: 10 });
  const q11 = await resolveModelForUser({ uid: 'p', isPremium: true, dailyCount: 11 });
  assert.equal(q10.modelId, pricing.DEEP_MODEL);
  assert.equal(q11.modelId, pricing.STANDARD_MODEL);
});

test('Gemini follow-ups replace the model\'s, evidence is kept', () => {
  const raw = 'Likely by spring.\n[[ORBITARA_META]]\n{"followUps":["old"],"basis":{"label":"Venus in 7th"}}';
  const out = mergeFollowUps(raw, ['Who will it be?', 'Love or arranged?']);
  const meta = JSON.parse(out.split('[[ORBITARA_META]]')[1]);
  assert.deepEqual(meta.followUps, ['Who will it be?', 'Love or arranged?']);
  assert.equal(meta.basis.label, 'Venus in 7th');
  assert.ok(out.startsWith('Likely by spring.'));
});

test('small talk keeps no follow-ups even when Gemini offers some', () => {
  const raw = 'Hello! Good to see you.\n[[ORBITARA_META]]\n{"followUps":[]}';
  const out = mergeFollowUps(raw, ['What is my sign?', 'Tell me more']);
  assert.deepEqual(JSON.parse(out.split('[[ORBITARA_META]]')[1]).followUps, []);
});

test('an answer without metadata gains the follow-ups line; no follow-ups leaves it alone', () => {
  const out = mergeFollowUps('Yes, most likely.', ['When exactly?', 'What should I do?']);
  assert.ok(out.includes('[[ORBITARA_META]]'));
  assert.equal(mergeFollowUps('Yes.', null), 'Yes.');
  assert.equal(mergeFollowUps('Yes.', ['one']), 'Yes.');
});
