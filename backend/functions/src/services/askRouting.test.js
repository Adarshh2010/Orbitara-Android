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

test('Pro: the first 10 questions of the day on GPT-4o, the rest of the 15 on GPT-4o-mini', async () => {
  assert.equal(pricing.STANDARD_MODEL, 'openai/gpt-4o-mini');
  const first = await resolveModelForUser({ uid: 'p', isPremium: true, deep: false, dailyCount: 1 });
  const tenth = await resolveModelForUser({ uid: 'p', isPremium: true, deep: true, dailyCount: pricing.PRO_DAILY_DEEP_QUESTIONS });
  const eleventh = await resolveModelForUser({ uid: 'p', isPremium: true, deep: true, dailyCount: pricing.PRO_DAILY_DEEP_QUESTIONS + 1 });
  const last = await resolveModelForUser({ uid: 'p', isPremium: true, dailyCount: pricing.PRO_DAILY_QUESTION_CAP });
  assert.equal(first.modelId, pricing.DEEP_MODEL);
  assert.equal(tenth.modelId, pricing.DEEP_MODEL);
  assert.equal(tenth.tier, 'deep');
  assert.equal(eleventh.modelId, pricing.STANDARD_MODEL);
  assert.equal(last.modelId, pricing.STANDARD_MODEL);
  assert.equal(eleventh.tier, 'premium_standard');
});

test('free questions are answered by the best model; Deep Reading depth stays Pro-only', async () => {
  const freeDeep = await resolveModelForUser({ uid: 'f', isPremium: false, deep: true });
  const freePlain = await resolveModelForUser({ uid: 'f', isPremium: false });
  for (const r of [freeDeep, freePlain]) assert.equal(r.modelId, pricing.DEEP_MODEL);
  assert.equal(freeDeep.tier, 'standard');
});

test('the main model keeps its own follow-ups when it wrote enough; evidence is kept', () => {
  const raw = 'Likely by spring.\n[[ORBITARA_META]]\n{"followUps":["Who will it be?","When exactly?","What should I do now?"],"basis":{"label":"Venus in 7th"}}';
  const out = mergeFollowUps(raw, ['Gemini one?', 'Gemini two?']);
  const meta = JSON.parse(out.split('[[ORBITARA_META]]')[1]);
  assert.deepEqual(meta.followUps, ['Who will it be?', 'When exactly?', 'What should I do now?']);
  assert.equal(meta.basis.label, 'Venus in 7th');
  assert.ok(out.startsWith('Likely by spring.'));
});

test('Gemini follow-ups stand in when the main model wrote fewer than three', () => {
  const raw = 'Likely by spring.\n[[ORBITARA_META]]\n{"followUps":["old"],"basis":{"label":"Venus in 7th"}}';
  const out = mergeFollowUps(raw, ['Who will it be?', 'Love or arranged?']);
  const meta = JSON.parse(out.split('[[ORBITARA_META]]')[1]);
  assert.deepEqual(meta.followUps, ['Who will it be?', 'Love or arranged?']);
  assert.equal(meta.basis.label, 'Venus in 7th');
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
