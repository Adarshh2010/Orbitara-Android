'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const pricing = require('../pricing');
const { resolveModel, normalizeAskFollowUps, buildOracleSystemPrompt } = require('./aiService');
const { resolveModelForUser } = require('./budgetService');

test('the daily horoscope keeps the strongest writer for everyone; Deep Reading shares the answer model', () => {
  assert.equal(resolveModel('horoscope', false), pricing.HOROSCOPE_MODEL);
  assert.equal(resolveModel('horoscope', true), pricing.HOROSCOPE_MODEL);
  assert.equal(pricing.HOROSCOPE_MODEL, 'anthropic/claude-sonnet-5.5');
  assert.equal(pricing.DEEP_MODEL, pricing.STANDARD_MODEL);
});

test('Ask: GPT-6 Luna answers everyone; only a Pro Deep Reading reaches GPT-6.1 Sol', async () => {
  assert.equal(pricing.STANDARD_MODEL, 'openai/gpt-6-luna');
  const proDeep = await resolveModelForUser({ uid: 'p', isPremium: true, deep: true, dailyCount: 25 });
  const proPlain = await resolveModelForUser({ uid: 'p', isPremium: true, deep: false, dailyCount: 1 });
  const freeDeep = await resolveModelForUser({ uid: 'f', isPremium: false, deep: true });
  const freePlain = await resolveModelForUser({ uid: 'f', isPremium: false });
  assert.equal(proDeep.modelId, pricing.DEEP_MODEL);
  for (const r of [proPlain, freeDeep, freePlain]) assert.equal(r.modelId, pricing.STANDARD_MODEL);
  assert.equal(proDeep.tier, 'deep');
  assert.equal(freeDeep.tier, 'standard', 'Deep Reading stays Pro-only');
});

test('normalization preserves answer-specific follow-ups and evidence', () => {
  const raw = 'Likely by spring.\n[[ORBITARA_META]]\n{"followUps":["Who will it be?","When exactly?","What should I do now?"],"basis":{"label":"Venus in 7th"}}';
  const out = normalizeAskFollowUps(raw);
  const meta = JSON.parse(out.split('[[ORBITARA_META]]')[1]);
  // Follow-ups are no longer offered (each answer ends with its own question): always empty.
  assert.deepEqual(meta.followUps, []);
  assert.equal(meta.basis.label, 'Venus in 7th');
  assert.ok(out.startsWith('Likely by spring.'));
});

test('normalization puts flat chart evidence in basis and drops dates the reading never mentioned', () => {
  const raw = 'Venus in Capricorn favors moving slowly.\n[[ORBITARA_META]]\n' + JSON.stringify({
    label: 'Vedic birth chart',
    evidence: [{ title: 'Venus in Capricorn', detail: 'Twelfth house' }],
    followUps: ['What changes in October 2027?', 'What would show that we are ready?'],
  });
  const meta = JSON.parse(normalizeAskFollowUps(raw).split('[[ORBITARA_META]]')[1]);
  assert.deepEqual(meta.basis, { label: 'Vedic birth chart', evidence: [{ title: 'Venus in Capricorn', detail: 'Twelfth house' }] });
  // Follow-ups are no longer offered (each answer ends with its own question): always empty.
  assert.deepEqual(meta.followUps, []);
});

test('suggestions keep decisions with the reader instead of asking which friend will act', () => {
  const raw = 'Try sharing the planning.\n[[ORBITARA_META]]\n' + JSON.stringify({ followUps: [
    'Kaunse dost khud se mujhse milne ki koshish karenge?',
    'Which friends will reach out first?',
    'Which friend would you reach out to?',
    'How can I ask someone else to make the next plan?',
  ] });
  const meta = JSON.parse(normalizeAskFollowUps(raw).split('[[ORBITARA_META]]')[1]);
  // Follow-ups are no longer offered (each answer ends with its own question): always empty.
  assert.deepEqual(meta.followUps, []);
});

test('a short suggestion list is never padded by another model or generic filler', () => {
  const raw = 'Likely by spring.\n[[ORBITARA_META]]\n{"followUps":["How could I prepare for spring?"],"basis":{"label":"Venus in 7th"}}';
  const out = normalizeAskFollowUps(raw);
  const meta = JSON.parse(out.split('[[ORBITARA_META]]')[1]);
  // Follow-ups are no longer offered (each answer ends with its own question): always empty.
  assert.deepEqual(meta.followUps, []);
  assert.equal(meta.basis.label, 'Venus in 7th');
});

test('small talk keeps no follow-ups', () => {
  const raw = 'Hello! Good to see you.\n[[ORBITARA_META]]\n{"followUps":[]}';
  const out = normalizeAskFollowUps(raw);
  assert.deepEqual(JSON.parse(out.split('[[ORBITARA_META]]')[1]).followUps, []);
});

test('missing or malformed metadata never exposes JSON or invents suggestions', () => {
  assert.equal(normalizeAskFollowUps('Yes.'), 'Yes.');
  assert.equal(normalizeAskFollowUps('Yes.\n[[ORBITARA_META]]\n{broken'), 'Yes.\n[[ORBITARA_META]]\n{"followUps":[]}');
});

test('fenced metadata survives, but duplicate, repeated, retired and runaway questions do not', () => {
  const questions = ['How can I use my creativity?', ' How can I use my creativity? ', 'What is my life path?',
    'How can I set boundaries?', 'How does my dasha influence this?', 'What is the best timing to act?',
    'What hidden lesson is in my chart?', 42, 'x'.repeat(141), 'Where could I volunteer?'];
  const raw = 'Life path 9 favours empathy.\n[[ORBITARA_META]]\n```json\n' + JSON.stringify({ followUps: questions }) + '\n```';
  const out = normalizeAskFollowUps(raw, 'What is my life path?', [{ q: 'How can I set boundaries?', a: 'Start small.' }]);
  // Follow-ups are no longer offered (each answer ends with its own question): always empty.
  assert.deepEqual(JSON.parse(out.split('[[ORBITARA_META]]')[1]).followUps, []);
});

test('chat owns an answer-aware follow-up contract; other output formats remain intact', () => {
  const prompt = buildOracleSystemPrompt({ prompt: 'Life path 9?', followUpContract: true }).system;
  assert.match(prompt, /answer and its follow-ups together in this one response/);
  // No suggested follow-ups any more: the answer ends with its own question to the reader.
  assert.match(prompt, /followUps: \[\] \(always empty/);
  assert.doesNotMatch(buildOracleSystemPrompt({ taskType: 'horoscope', followUpContract: true }).system, /FOLLOW-UP CONTRACT/);
  assert.doesNotMatch(buildOracleSystemPrompt({ followUpContract: false }).system, /FOLLOW-UP CONTRACT/);
});

test('follow-ups deduplicate Unicode punctuation, spacing and previous questions without another call', () => {
  const response = 'A complete answer.\n[[ORBITARA_META]]\n' + JSON.stringify({followUps:[
    'How can I set boundaries？', 'How  can I set boundaries?', 'Where can I use my creativity?', 'Where can I use my creativity?!',
  ]});
  const result = normalizeAskFollowUps(response, 'How can I set boundaries?', [null]);
  // Follow-ups are no longer offered (each answer ends with its own question): always empty.
  assert.deepEqual(JSON.parse(result.split('[[ORBITARA_META]]')[1]).followUps, []);
});

test('history metadata is never recycled into the model conversation', () => {
  const {system} = buildOracleSystemPrompt({prompt:'What next?',history:[null,{q:'Earlier question',a:'Earlier answer.\n[[ORBITARA_META]]\n{"followUps":["STALE_QUESTION"]}'}]});
  assert.match(system,/Earlier answer/);
  assert.doesNotMatch(system,/STALE_QUESTION/);
});


test('Ask brevity does not truncate paid reports, horoscopes or structured outputs', () => {
  assert.match(buildOracleSystemPrompt({prompt:'q'}).system, /Visible answer: about 60 to 120 words, excluding metadata \(30 to 60 for a short reply to your last question\), ending with one short, warm question/);
  assert.match(buildOracleSystemPrompt({prompt:'q',depth:'deep'}).system, /Visible answer: 220 to about 340 words/);
  for (const args of [{taskType:'report'},{taskType:'horoscope'},{answerContract:false}]) {
    assert.doesNotMatch(buildOracleSystemPrompt({prompt:'q',...args}).system, /Visible answer:/);
  }
});

test('hidden answer data never shows: missing or misspelled markers and cut fragments are cleaned', () => {
  const { normalizeAskFollowUps } = require('./aiService');
  const visible = (t) => normalizeAskFollowUps(t, 'q', []).split('[[ORBITARA_META]]')[0].trim();
  assert.equal(visible('A smoother rhythm settles in after August 2028.\n, "How does he show he cares when he is stressed?"]'), 'A smoother rhythm settles in after August 2028.');
  assert.equal(visible('A smoother rhythm settles in.\n{"followUps":["Will he call?"]}'), 'A smoother rhythm settles in.');
  assert.equal(visible('A smoother rhythm settles in.\n[[ORBITARA META]]\n{"followUps":["Will he call?"]}'), 'A smoother rhythm settles in.');
  assert.equal(visible('He said "I am fine" and meant it. What will you ask him?'), 'He said "I am fine" and meant it. What will you ask him?');
  // Follow-ups are no longer offered, whatever the model wrote.
  assert.deepEqual(JSON.parse(normalizeAskFollowUps('Answer.\n[[ORBITARA_META]]\n{"followUps":["Will he call?"]}').split('[[ORBITARA_META]]')[1]).followUps, []);
});
