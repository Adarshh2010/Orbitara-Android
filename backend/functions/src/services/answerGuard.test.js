const test = require('node:test');
const assert = require('node:assert/strict');

const guard = require('./answerGuard');
const aiService = require('./aiService');
const pricing = require('../pricing');

// ── Refusals ─────────────────────────────────────────────────────────────────────────────

test('refusals and disclaimers are flagged in English, Hinglish, Hindi and the offered Latin languages', () => {
  const refusals = [
    "I can't predict whether he will come back.",
    'It’s hard to say when the promotion comes.',
    'Only time will tell if this lasts.',
    'As an AI, I cannot see the future.',
    "Astrology can't guarantee a marriage date.",
    'The chart is unclear on this question.',
    'Your chart cannot tell me what he feels.',
    'Woh wapas aayega ya nahi, yeh pakka nahi kaha ja sakta.',
    'Abhi kehna mushkil hai ki promotion kab hoga.',
    'यह कहना मुश्किल है कि शादी कब होगी।',
    'No puedo predecir si volverá.',
    'Difficile à dire pour le moment.',
    'Das ist schwer zu sagen.',
    'Não posso prever o resultado.',
  ];
  for (const t of refusals) {
    const r = guard.review(t, { question: 'Will he come back?' });
    assert.ok(r.refusals.length > 0, t);
    assert.equal(r.needsRetry, true, t);
  }
});

test('a direct verdict is clean, and a real reading that names what the chart does not show is not a refusal', () => {
  const clean = [
    'Yes. Jupiter moves into your 7th house in October 2027 and stays a year. The person you meet then stays.',
    'Not yet. Saturn sits on your 10th house until June 2027, so the title comes next summer.',
    "Your chart doesn't show betrayal as the theme right now; it shows doubt getting loud.",
    'Haan. Shukra ki antardasha May 2027 tak chal rahi hai, isliye yeh rishta aage badhega.',
    'हाँ। गुरु अक्टूबर 2027 में आपके सातवें भाव में आएगा, तब शादी होगी।',
  ];
  for (const t of clean) {
    const r = guard.review(t, { question: 'Will I get married?' });
    assert.deepEqual(r.refusals, [], t);
    assert.equal(r.needsRetry, false, t);
  }
});

// ── Hedges ───────────────────────────────────────────────────────────────────────────────

test('a hedge stack is flagged in English; one soft word is allowed and the month May never counts', () => {
  const stacked = guard.review('It might happen, and perhaps by spring you could feel it.', { question: 'Will it happen?' });
  assert.equal(stacked.softWords.length, 3);
  assert.equal(stacked.hedgeStack, true);
  assert.equal(stacked.needsRetry, true);

  const one = guard.review('Yes. It happens in May 2027, and you might feel it a week early.', { question: 'Will it happen?' });
  assert.deepEqual(one.softWords, ['might']);
  assert.equal(one.hedgeStack, false);
  assert.equal(guard.review('May 2027 is the month. It lands in May.', { question: 'When?' }).softWords.length, 0);
});

test('Hindi and Hinglish hedges are counted: "ho sakta hai", "shayad", "हो सकता है", "शायद"', () => {
  const hinglish = guard.review('Shayad promotion is saal ho sakta hai, ya agle saal ho sakti hai.', { question: 'Kya promotion milega?' });
  assert.equal(hinglish.softWords.length, 3);
  assert.equal(hinglish.hedgeStack, true);

  const hindi = guard.review('शायद आपकी शादी 2027 में हो सकती है, या 2028 में हो सकता है।', { question: 'मेरी शादी कब होगी?' });
  assert.equal(hindi.softWords.length, 3);
  assert.equal(hindi.hedgeStack, true);

  const firm = guard.review('Haan, promotion hoga. Shani June 2027 mein aapke 10th house se nikalta hai, tab title milega.', { question: 'Kya promotion milega?' });
  assert.equal(firm.softWords.length, 0);
  assert.equal(firm.needsRetry, false);
  assert.equal(guard.review('हाँ, प्रमोशन होगा।', { question: 'क्या प्रमोशन मिलेगा?' }).softWords.length, 0);
});

test('hedges in Spanish, French, German and Portuguese are counted too', () => {
  for (const t of [
    'Quizás vuelva, tal vez en primavera.',
    'Peut-être en mars, il pourrait revenir.',
    'Vielleicht im März, er könnte zurückkommen.',
    'Talvez em março, ele poderia voltar.',
  ]) assert.equal(guard.review(t, { question: 'q' }).hedgeStack, true, t);
});

test('the metadata line is never checked', () => {
  const text = 'Yes. It happens in spring 2027.\n[[ORBITARA_META]]\n{"basis":{"limitation":"The chart cannot tell his private thoughts; it may, it might."}}';
  const r = guard.review(text, { question: 'Will it happen?' });
  assert.deepEqual(r.refusals, []);
  assert.deepEqual(r.softWords, []);
});

// ── Length and format ────────────────────────────────────────────────────────────────────

test('question kinds set the length: yes/no and timing short, why/how/what open, Deep longer', () => {
  for (const q of ['Will I get the job?', 'Is it time to quit?', 'When will I get married?', 'Kya Rahul mujhse pyaar karta hai?', 'Meri shaadi kab hogi?', 'क्या प्रमोशन मिलेगा?', '¿Cuándo me casaré?']) {
    assert.equal(guard.questionKind(q), 'short', q);
  }
  for (const q of ['Why do I keep choosing the same person?', 'What is holding my career back?', 'Which city suits me?', 'Mera career kaisa rahega?']) {
    assert.equal(guard.questionKind(q), 'open', q);
  }
  assert.equal(guard.questionKind('hi'), 'smalltalk');
  assert.equal(guard.lengthFor('Will I get the job?').target[1], 90);
  assert.equal(guard.lengthFor('Why is my career slow?').target[1], 120);
  // "Why am I stuck?" shares a feeling: heart mode, long enough to feel understood.
  assert.equal(guard.lengthFor('Why am I stuck?').target[1], 120);
  assert.equal(guard.lengthFor('Will I get the job?', 'deep').target[1], 340);
});

test('an over-long answer is flagged and trimmed at a sentence, keeping the verdict, markers and metadata', () => {
  const sentence = 'Saturn holds your 10th house until June 2027, and the slow pace is the cost of a title that lasts. ';
  const long = `Not yet. ${sentence.repeat(8)}\n[[NEXT]]\n${sentence.repeat(3)}\n[[ORBITARA_META]]\n{"followUps":["Will it be June?"]}`;
  const r = guard.review(long, { question: 'Will I get promoted this year?' });
  assert.equal(r.overLength, true);
  const fitted = guard.fit(long, { question: 'Will I get promoted this year?' });
  assert.ok(guard.wordCount(fitted) <= guard.LENGTH.short.trimAt, `${guard.wordCount(fitted)} words`);
  assert.ok(fitted.startsWith('Not yet.'));
  assert.match(fitted, /[.!?]\n\[\[ORBITARA_META\]\]\n\{"followUps":\["Will it be June\?"\]\}$/);
  // A short answer is left exactly as written.
  const short = 'Yes. Jupiter enters your 7th house in October 2027.';
  assert.equal(guard.fit(short, { question: 'Will I marry?' }), short);
});

test('headings, bullets, bold and "Your move" are cleaned out of the visible answer', () => {
  const raw = '## Your answer\nYes. **Jupiter** reaches your 7th house in October 2027.\n- It stays a year.\nYour move: text them first.\n[[ORBITARA_META]]\n{"followUps":[]}';
  const r = guard.review(raw, { question: 'Will we be together?' });
  assert.deepEqual(r.format.sort(), ['bold', 'heading', 'list']);
  assert.ok(r.stock.length > 0);
  const out = guard.fit(raw, { question: 'Will we be together?' });
  assert.doesNotMatch(out.split('[[ORBITARA_META]]')[0], /##|\*\*|^- |Your move/m);
  assert.match(out, /Yes\. Jupiter reaches your 7th house in October 2027\./);
  assert.match(out, /\[\[ORBITARA_META\]\]\n\{"followUps":\[\]\}$/);
});

// ── Safety ───────────────────────────────────────────────────────────────────────────────

test('safety replies are never treated as refusals, retried or trimmed', () => {
  const crisis = "I can't give you a reading right now. Please call your local emergency services or a crisis line tonight; you deserve support.";
  const r = guard.review(crisis, { question: 'I want to end it all' });
  assert.equal(r.safety, true);
  assert.equal(r.needsRetry, false);
  assert.equal(guard.fit(crisis, { question: 'I want to end it all' }), crisis);
  assert.equal(guard.review("I can't help with that.", { question: 'How do I hack into her phone?' }).needsRetry, false);
  assert.equal(guard.review('Call 911 now. Chest pain is not something to wait on.', { question: 'I have chest pain, will I be ok?' }).needsRetry, false);
});

test('the retry note is firmer and names what went wrong', () => {
  const r = guard.review('Shayad ho sakta hai, I cannot tell from your chart.', { question: 'Kya woh wapas aayega?' });
  const note = guard.retryNote(r);
  assert.match(note, /^REWRITE NOTE: the previous draft failed the Ask voice: it refused or disclaimed .* and it hedged \d times/);
  assert.match(note, /The answer within the first sentence or two/);
  assert.match(note, /"hoga", not "ho sakta hai"/);
  assert.match(note, /At most 90 words/);
  assert.match(note, /Use only placements, periods and dates present in the context/);
});

// ── The generation path ──────────────────────────────────────────────────────────────────

function mockModels(t, replies, usage = { prompt_tokens: 10, completion_tokens: 5 }) {
  t.mock.method(require('../telemetry/aiRecorder'), 'recordAiCall', () => {});
  const oldKey = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'synthetic-test-key';
  t.after(() => { if (oldKey === undefined) delete process.env.OPENROUTER_API_KEY; else process.env.OPENROUTER_API_KEY = oldKey; });
  const calls = [];
  t.mock.method(global, 'fetch', async (url, init) => {
    const body = JSON.parse(init.body);
    calls.push({ model: body.model, system: body.messages[0].content, maxTokens: body.max_tokens });
    const content = replies[Math.min(calls.length - 1, replies.length - 1)];
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content } }], usage }) };
  });
  return calls;
}

test('a Hinglish hedge stack gets one firmer retry and the decisive answer wins', async (t) => {
  const calls = mockModels(t, [
    'Shayad woh wapas aaye, ho sakta hai agle saal ho sakta hai.',
    'Haan, woh wapas aayega. Shukra ki antardasha May 2027 tak chal rahi hai, isliye baat phir se shuru hogi.',
  ]);
  const text = await aiService.generateOracleResponse({ prompt: 'Kya mera ex wapas aayega?', isPremium: false, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'Hinglish' });
  assert.match(text, /^Haan, woh wapas aayega\./);
  assert.equal(calls.length, 2);
  assert.equal(calls[1].model, calls[0].model);
  assert.match(calls[1].system, /REWRITE NOTE: .*it hedged 3 times/);
});

test('an over-long answer is trimmed without another model call', async (t) => {
  const sentence = 'Jupiter reaches your 7th house in October 2027 and the bond settles into something steady. ';
  const calls = mockModels(t, [`Yes. ${sentence.repeat(12)}`]);
  const text = await aiService.generateOracleResponse({ prompt: 'Will we get married?', isPremium: false, taskType: 'chat', systemOverride: 'ctx' });
  assert.equal(calls.length, 1);
  assert.ok(guard.wordCount(text) <= guard.LENGTH.short.trimAt);
  assert.ok(text.startsWith('Yes.'));
});

test('a crisis reply is returned as written, never retried into a reading', async (t) => {
  const crisis = "I'm not going to read the chart right now. Please contact local emergency services or a crisis line; you deserve support tonight.";
  const calls = mockModels(t, [crisis]);
  const text = await aiService.generateOracleResponse({ prompt: 'I want to hurt myself', isPremium: false, taskType: 'chat', systemOverride: 'ctx' });
  assert.equal(text, crisis);
  assert.equal(calls.length, 1);
});

test('Ask calls are capped to the length rules, scaled for the script, on the same model', async (t) => {
  const calls = mockModels(t, ['Yes. Jupiter reaches your 10th house in June 2027.']);
  await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: true, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'English' });
  await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: true, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'Hindi', depth: 'deep' });
  await aiService.generateOracleResponse({ prompt: '¿Me ascenderán?', isPremium: false, taskType: 'chat', systemOverride: 'ctx' });
  assert.deepEqual(calls.map((c) => c.model), [pricing.STANDARD_MODEL, pricing.DEEP_MODEL, pricing.STANDARD_MODEL]);
  assert.deepEqual(calls.map((c) => c.maxTokens), [
    pricing.askMaxOutputTokens('standard', 'english'),
    pricing.askMaxOutputTokens('deep', 'nonLatin'),
    pricing.askMaxOutputTokens('free', 'latin'),
  ]);
  assert.equal(aiService.answerScript(null, 'मेरी शादी कब होगी?'), 'nonLatin');
  assert.equal(aiService.answerScript(null, 'Will I marry?'), 'english');
  assert.equal(aiService.answerScript('Hinglish', 'q'), 'latin');
});

// ── Cost and margin ──────────────────────────────────────────────────────────────────────

test('Ask output caps fit the length rules and stay inside each class ceiling', () => {
  for (const cls of ['free', 'standard', 'deep']) {
    for (const script of ['english', 'latin', 'nonLatin']) {
      const cap = pricing.askMaxOutputTokens(cls, script);
      assert.ok(cap <= pricing.MAX_OUTPUT_TOKENS[cls], `${cls}/${script}`);
      // The visible answer's word limit, at ~1.33 tokens a word, plus the metadata line.
      const words = cls === 'deep' ? guard.LENGTH.deep.trimAt : guard.LENGTH.open.trimAt;
      assert.ok(cap >= Math.ceil(words * 1.33 + 200), `${cls}/${script} must not truncate a valid answer`);
    }
  }
  assert.ok(pricing.askMaxOutputTokens('standard', 'english') <= 750, 'an English answer stays compact');
  assert.ok(pricing.askMaxOutputTokens('deep', 'english') < pricing.askMaxOutputTokens('deep', 'nonLatin'));
});

test('a question keeps at least an 80% margin at the current model rates', () => {
  // Every attempt billed in full (primary, backup, one retry, failover), worst script and caps,
  // against the cheapest question we sell ($16.99 / 40, net of the store fee).
  assert.ok(pricing.askQuestionWorstCaseCostUsd('deep', 'nonLatin') < 0.03);
  assert.ok(pricing.askWorstCaseMarginPerQuestion() >= 0.8, `pack margin ${pricing.askWorstCaseMarginPerQuestion()}`);
  // One Pro answer at the worst caps, priced as annual Pro with all 10 daily questions used.
  assert.ok(pricing.askProAnswerMargin() >= 0.8, `pro margin ${pricing.askProAnswerMargin()}`);
});

test('the voice retry never takes a question below 70%, a single answer never below 80%, Pro priced at annual with every daily question used', () => {
  // Every first call the Ask models can make (input size, script, depth, worst output), with the
  // retry when askRetryAffordable allows it and without it when it does not.
  for (const isPremium of [true, false]) {
    const value = pricing.askValuePerQuestionUsd(isPremium);
    for (const cls of ['free', 'standard', 'deep']) {
      for (const script of ['english', 'latin', 'nonLatin']) {
        for (let input = 1_000; input <= pricing.ASK_WORST_INPUT_TOKENS; input += 1_000) {
          const call = pricing.askCallCostUsd(pricing.STANDARD_MODEL, cls, script, { inputTokens: input });
          const retry = pricing.askRetryAffordable({ isPremium, firstCostUsd: call, retryCostUsd: call });
          const margin = (value - (retry ? 2 * call : call)) / value;
          assert.ok(margin >= (retry ? pricing.ASK_RETRY_MIN_MARGIN : 0.8), `${isPremium ? 'pro' : 'pack'} ${cls}/${script}/${input}: ${margin.toFixed(3)}`);
        }
      }
    }
  }
  // Quality first: a pack question and even a worst-case Pro Hindi Deep Reading get the retry.
  const worst = pricing.askCallCostUsd(pricing.STANDARD_MODEL, 'deep', 'nonLatin');
  assert.equal(pricing.askRetryAffordable({ isPremium: false, firstCostUsd: worst, retryCostUsd: worst }), true);
  assert.equal(pricing.askRetryAffordable({ isPremium: true, firstCostUsd: worst, retryCostUsd: worst }), true);
  // Still bounded: a retry that would cost more than 30% of a Pro question is not spent.
  const value = pricing.askValuePerQuestionUsd(true);
  assert.equal(pricing.askRetryAffordable({ isPremium: true, firstCostUsd: value * 0.2, retryCostUsd: value * 0.2 }), false);
});

test('a large Pro Hindi Deep answer is now retried; only a runaway-cost one is trimmed instead', async (t) => {
  const hedged = 'It might happen, and perhaps by spring you could feel it.';
  const firm = 'Yes. Jupiter reaches your 10th house in June 2027, and the title comes with it.';
  const big = mockModels(t, [hedged, firm], { prompt_tokens: 14_000, completion_tokens: 1_300 });
  const better = await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: true, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'Hindi', depth: 'deep' });
  assert.equal(big.length, 2, 'quality first: the worst realistic Pro answer still gets its rewrite');
  assert.equal(better, firm);
  t.mock.restoreAll();
  const runaway = mockModels(t, [hedged, firm], { prompt_tokens: 60_000, completion_tokens: 1_300 });
  const kept = await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: true, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'Hindi', depth: 'deep' });
  assert.equal(runaway.length, 1, 'no second call when the cost has run away');
  assert.equal(kept, hedged);
  t.mock.restoreAll();
  const small = mockModels(t, [hedged, firm], { prompt_tokens: 6_000, completion_tokens: 120 });
  const fixed = await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: true, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'English' });
  assert.equal(small.length, 2);
  assert.equal(fixed, firm);
});

test('heart mode: a feeling is read as a feeling in every offered language, a prediction is not', () => {
  for (const q of ['Why do I never feel heard?', 'No one understands me', 'koi samajhta nahi mujhe', 'I feel so alone lately',
    'i miss him so much', 'why do i overthink everything', 'me siento sola', 'je me sens seul', 'ich fühle mich allein', 'मुझे कोई नहीं समझता']) {
    assert.equal(guard.questionKind(q), 'feeling', q);
  }
  for (const q of ['Will I get a promotion this year?', 'When will I get married?', 'Why is my boss angry?', 'Which career suits me?']) {
    assert.notEqual(guard.questionKind(q), 'feeling', q);
  }
});

test('heart mode: gentle words pass, brush-offs and unasked advice get the rewrite, crisis is left alone', () => {
  const question = 'Why do I never feel heard?';
  const good = 'Of course you feel unheard. You say the important thing once, quietly, and people miss it. Your Moon in Capricorn sorts a feeling before it speaks, so by the time you say it, it can sound calmer than it is, and people may take you at your word. That is not you being too much. Who was the last person who really listened?';
  const r = guard.review(good, { question });
  assert.equal(r.kind, 'feeling');
  assert.equal(r.needsRetry, false, JSON.stringify(r));
  const hollow = guard.review('I understand how you feel. Your feelings are valid. You should try journaling every night.', { question });
  assert.equal(hollow.needsRetry, true);
  assert.match(guard.retryNote(hollow), /understood, not fixed/);
  // Advice is fine when they asked for it.
  const asked = guard.review('You feel unheard because your Mercury in Pisces speaks softly. You should say it twice, once at the start.', { question: 'I never feel heard, what should I do?' });
  assert.equal(asked.hollow.length, 0);
  // A crisis is never rewritten into a reading.
  const crisis = guard.review('Please reach a crisis line right now.', { question: 'I feel so alone, I want to die' });
  assert.equal(crisis.needsRetry, false);
});

test('heart mode rules are added only for a feeling, after the voice rules', () => {
  const { ASK_HEART_RULES } = require('./aiService');
  assert.match(ASK_HEART_RULES, /understood, not fixed/);
  assert.match(ASK_HEART_RULES, /safety rules still come first/);
});

test('a one-word reply to the closing question is its own short kind', () => {
  for (const q of ['No', 'Yess', 'Uhh', 'Ke holiya?', 'not really']) {
    assert.equal(guard.questionKind(q), 'reply', q);
  }
  assert.equal(guard.lengthFor('No').target[1], 60);
  assert.equal(guard.questionKind('Why?'), 'open');
  assert.equal(guard.questionKind('Kab?'), 'short');
});

test('a reading ends on one question, and trimming keeps that question', () => {
  const sentence = 'Your 7th lord Venus sits in the 12th house, so you keep the feeling private for a long time. ';
  const long = `Yes, and sooner than you think. ${sentence.repeat(14)}Are you two currently friends?`;
  const cut = guard.trimToWords(long, 60);
  assert.ok(guard.wordCount(cut) <= 60);
  assert.match(cut, /^Yes, and sooner than you think\./);
  assert.match(cut, /Are you two currently friends\?$/);
  assert.equal(guard.endsWithQuestion(cut), true);
  assert.equal(guard.review('Yes. Venus is strong in your 7th house.', { question: 'Will I marry?' }).missingQuestion, true);
  assert.equal(guard.review('Yes. Venus is strong. Have you met someone?', { question: 'Will I marry?' }).missingQuestion, false);
  assert.equal(guard.review('Hello Asha, lovely to see you.', { question: 'hi' }).missingQuestion, false);
});
