const test = require('node:test');
const assert = require('node:assert/strict');

const guard = require('./answerGuard');

test('a vague chart announcement earns a rewrite while a situational opening can stand', () => {
  const options = { question: 'My ex texted after six months. Do you see us marrying?' };
  const draft = guard.review('Your chart shows a possible reconnection. Her message has opened the door.', options);
  assert.equal(draft.scriptedOpening, true);
  assert.equal(draft.needsRetry, true);
  assert.match(guard.retryNote(draft), /responding to the reader’s situation/);
  const direct = guard.review('I’d treat her first message in six months as an invitation to talk. Rahu in your 7th gives old ties a strong pull, so I’d give more weight to what she says about the breakup next.', options);
  assert.equal(direct.needsRetry, false);
});

test('several chart factors can stand when the reply explains a tension', () => {
  const question = 'Why do I want closeness and then ask for space?';
  const reply = 'Venus in your 7th house reaches for closeness. The Moon in your 11th house wants room for friendships, and Saturn in the 1st makes it important to set your own pace. That tension can show up when dating starts to take over time you used to spend with friends.';
  assert.equal(guard.review(reply, { question }).needsRetry, false);
});

test('a new question gets a new opening even when the chart stays relevant', () => {
  const firstQuestion = 'Is there a reason I keep thinking about my ex?';
  const opening = 'Rahu in your 7th makes old relationships feel hard to put down.';
  const history = [{ q: firstQuestion, a: opening + ' Missing someone can come in waves.' }];
  const repeated = guard.review(opening, { question: 'She just texted. How should I reply?', history });
  assert.equal(repeated.repeatedExplanation, true);
  assert.match(guard.retryNote(repeated), /the new question/);
  assert.equal(guard.review(opening, { question: firstQuestion, history }).repeatedExplanation, false);
  const next = 'Ask what prompted her to reach out. ' + opening;
  assert.equal(guard.review(next, { question: 'She just texted. How should I reply?', history }).repeatedExplanation, false);
});

test('binary phrasing cannot repeat through bold text or a dash', () => {
  const options = { question: 'Should I wait for her to send another message?', history: [{ a: '**Haan.** Ask her what she wants to talk about.' }] };
  assert.equal(guard.review('Nahi — answer when you have a moment.', options).repeatedOpening, true);
  assert.equal(guard.review('No pressure to answer while you are at work.', options).repeatedOpening, false);
});

test('five consultation drafts distinguish recycled language from a fresh reading', () => {
  const former = { q: 'Why do I keep thinking about my ex?', a: 'Rahu in your 7th makes old relationships feel hard to put down.' };
  const cases = [
    {
      question: 'She just texted. Do you see us marrying?',
      reply: 'In your 7th house, Rahu makes old relationships feel hard to put down.',
      history: [former], issue: 'repeatedExplanation',
    },
    {
      question: 'How should I answer her text?',
      reply: 'Ask what made her reach out now. Rahu in your 7th can make the familiar feel urgent, so I’d give her room to be specific before making a plan.',
      history: [former], issue: null,
    },
    {
      question: 'Should I start applying for other jobs?',
      reply: 'Yes. You already lead two projects, so start applying while you ask for a decision date.',
      history: [{ a: 'Yes. That would help.' }, { a: 'No. Wait until Friday.' }, { a: 'Your workload deserves a clear plan.' }],
      issue: 'repeatedOpening',
    },
    {
      question: 'When is a stronger window to meet someone?',
      reply: 'October 2027 is the stronger window in the dates you supplied. Jupiter enters your 7th house then, so I would make space for settings where you can meet the same people more than once.',
      history: [former], issue: null,
    },
    {
      question: 'I never gave you my birth time. Can you redo the career reading?',
      reply: 'Without your birth time, I can’t verify your houses. Start with the work you already enjoy: editing and quality review both give your Gemini Sun a concrete problem to sort through.',
      history: [{ a: 'Your tenth house favors management.' }], issue: null,
    },
  ];
  for (const { question, reply, history, issue } of cases) {
    const review = guard.review(reply, { question, history });
    assert.equal(review.needsRetry, issue != null, question);
    if (issue) assert.equal(review[issue], true, question);
  }
});

test('an unsolicited timing disclaimer is removed without changing the advice or metadata', () => {
  const advice = 'Start applying while you keep leading the projects.';
  const metadata = '\n[[ORBITARA_META]]\n{"followUps":[]}';
  const answer = advice + ' I can’t time a promotion window from the chart details provided.' + metadata;
  assert.equal(guard.fit(answer, { question: 'Do I keep waiting or start applying?' }), advice + metadata);
  assert.equal(guard.fit(answer, { question: 'When should I expect the promotion?' }), answer);
});

test('only a repeated caveat about a partner’s choice is removed', () => {
  const options = { question: 'My ex texted. Do you see us marrying?' };
  const useful = 'Her message doesn’t yet show she is ready to rebuild. I’d give more weight to what she says about the breakup.';
  const caveat = ' Marriage is possible only if you both choose that work; this chart can’t settle her decision for her.';
  const metadata = '\n[[ORBITARA_META]]\n{"followUps":["What should we talk about?"]}';
  assert.equal(guard.fit(useful + caveat + metadata, options), useful + metadata);
  const soleCaveat = 'Rahu in your 7th can make a reunion feel compelling.' + caveat;
  assert.equal(guard.fit(soleCaveat, options), soleCaveat);
});

test('a second bare binary opening earns a rewrite even when the verdict changes', () => {
  const options = { question: 'Will we get back together?', history: [{ a: 'Yes. There is still room to talk.' }] };
  const repeated = guard.review('Not yet. Venus in Aquarius puts the friendship first.', options);
  assert.equal(repeated.needsRetry, true);
  assert.match(guard.retryNote(repeated), /another bare yes or no/);
  assert.equal(guard.review('I would give the relationship time to rebuild.', options).repeatedOpening, false);
});

test('a correction can acknowledge an unverified house without triggering a generic refusal rewrite', () => {
  const question = 'I never gave you my birth time. Can you redo the career reading?';
  const correction = "Without your birth time, I can't verify your ascendant or houses. Your Gemini Sun gives a broad clue toward editing and research.";
  assert.equal(guard.review(correction, { question }).needsRetry, false);
  assert.equal(guard.review(correction + " I can't tell if you'll find a job.", { question }).needsRetry, true);
});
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
  assert.equal(guard.lengthFor('Why is my career slow?').target[1], 150);
  // "Why am I stuck?" shares a feeling: heart mode, long enough to feel understood.
  assert.equal(guard.lengthFor('Why am I stuck?').target[1], 100);
  assert.equal(guard.lengthFor('Will I get the job?', 'deep').target[1], 320);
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
  assert.match(note, /timing window only when a supplied fact supports it/);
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
    calls.push({ model: body.model, system: [].concat(body.messages[0].content).map((part) => (typeof part === "string" ? part : part.text)).join("\n\n"), maxTokens: body.max_tokens });
    const content = replies[Math.min(calls.length - 1, replies.length - 1)];
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content } }], usage }) };
  });
  return calls;
}

test('Ask sends a connected reading with several relevant factors after one model call', async (t) => {
  const reply = 'You want warmth and enough room to keep your own life. Venus in your 7th house reaches for closeness, your Moon in the 11th makes time with friends matter, and Saturn in the 1st puts you in charge of the pace. Try keeping a regular evening with friends as a relationship gets more serious.';
  const calls = mockModels(t, [reply]);
  const text = await aiService.generateOracleResponse({
    prompt: 'Why do I want closeness and then ask for space?',
    systemOverride: 'Fictional chart: Venus in the 7th, Moon in the 11th, Saturn in the 1st.',
    answerLanguage: 'English',
  });
  assert.equal(text, reply);
  assert.equal(calls.length, 1);
});

test('Ask uses its existing retry when a follow-up repeats the prior opening', async (t) => {
  const opening = 'Rahu in your 7th makes old relationships feel hard to put down.';
  const revised = 'Ask what prompted her to reach out after six months. With Rahu in the 7th, an old bond can feel urgent, so give yourself time to hear what she actually wants before you make plans.';
  const calls = mockModels(t, [opening, revised]);
  const text = await aiService.generateOracleResponse({
    prompt: 'She just texted after six months. How should I reply?',
    history: [{ q: 'Why do I still think about my ex?', a: opening }],
    systemOverride: 'Fictional chart: Rahu in the 7th house.',
    answerLanguage: 'English',
  });
  assert.equal(calls.length, 2);
  assert.match(calls[1].system, /REWRITE NOTE: .*repeated an earlier opening/);
  assert.equal(text, revised);
});

test('Ask rewrites an old interpretation even when the verdict sentence changed', async (t) => {
  const interpretation = 'Rahu in your 7th makes old relationships feel hard to put down. Venus in your 12th can make a private connection feel stronger than the time you spend together.';
  const revised = 'Ask whether she wants to talk through why things ended and suggest a time for that conversation. Her message brings the connection out of the private space shown by Venus in your 12th. Give more weight to whether she follows through on the call.';
  const calls = mockModels(t, [`I'd reply. ${interpretation}`, revised]);
  const args = {
    prompt: 'She texted that she misses me, but hasn’t offered to talk. What should I say?',
    history: [{ q: 'Why do I keep thinking about my ex?', a: interpretation }],
    systemOverride: 'Fictional chart: Rahu in the 7th house and Venus in the 12th house.',
    answerLanguage: 'English',
  };
  assert.equal(await aiService.generateOracleResponse(args), revised);
  assert.equal(calls.length, 2);
  assert.match(calls[1].system, /repeated an earlier opening or explanation/);
  assert.equal(guard.review(interpretation, { question: 'Can you remind me what you said?', history: args.history }).repeatedExplanation, false);
});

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
  // Routed by question and plan (aiService.routeAskModel): a Pro work question and a Pro Deep
  // Reading go to the timing model, a two-word bought question to the quick model.
  // The thinking model gets room to think; the quick model gets the class ceiling.
  assert.deepEqual(calls.map((c) => c.model), [pricing.ASK_TIMING_MODEL, pricing.ASK_TIMING_MODEL, pricing.ASK_QUICK_MODEL]);
  assert.deepEqual(calls.map((c) => c.maxTokens), [
    Math.max(pricing.MAX_OUTPUT_TOKENS.standard, 2400),
    Math.max(pricing.MAX_OUTPUT_TOKENS.deep, 2400),
    pricing.MAX_OUTPUT_TOKENS.free,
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
  assert.ok(pricing.askMaxOutputTokens('standard', 'english') <= 700, 'an English answer stays compact');
  assert.ok(pricing.askMaxOutputTokens('deep', 'english') < pricing.askMaxOutputTokens('deep', 'nonLatin'));
});

test('a question keeps at least an 85% margin at the current model rates', () => {
  // Every attempt billed in full (primary, backup, one retry, failover), worst script and caps,
  // against the cheapest question we sell ($16.99 / 40, net of the store fee).
  assert.ok(pricing.askQuestionWorstCaseCostUsd('deep', 'nonLatin') < 0.03);
  assert.ok(pricing.askWorstCaseMarginPerQuestion() >= 0.85, `pack margin ${pricing.askWorstCaseMarginPerQuestion()}`);
  // One Pro answer at the worst caps, priced as annual Pro with all 10 daily questions used.
  assert.ok(pricing.askProAnswerMargin() >= 0.85, `pro margin ${pricing.askProAnswerMargin()}`);
});

test('the voice retry never takes a question below 70%, a single answer never below 85%, Pro priced at annual with every daily question used', () => {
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
          assert.ok(margin >= (retry ? pricing.ASK_RETRY_MIN_MARGIN : pricing.ASK_MIN_MARGIN), `${isPremium ? 'pro' : 'pack'} ${cls}/${script}/${input}: ${margin.toFixed(3)}`);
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

test('a large bought Hindi Deep answer is retried; only a runaway-cost one is trimmed instead', async (t) => {
  const hedged = 'It might happen, and perhaps by spring you could feel it.';
  const firm = 'Yes. Jupiter reaches your 10th house in June 2027, and the title comes with it.';
  const big = mockModels(t, [hedged, firm], { prompt_tokens: 14_000, completion_tokens: 1_300 });
  const better = await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: false, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'Hindi', depth: 'deep' });
  assert.equal(big.length, 2, 'quality first: a large bought answer still gets its rewrite');
  assert.equal(better, firm);
  t.mock.restoreAll();
  const runaway = mockModels(t, [hedged, firm], { prompt_tokens: 60_000, completion_tokens: 1_300 });
  const kept = await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: false, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'Hindi', depth: 'deep' });
  assert.equal(runaway.length, 1, 'no second call when the cost has run away');
  assert.equal(kept, hedged);
  t.mock.restoreAll();
  const small = mockModels(t, [hedged, firm], { prompt_tokens: 6_000, completion_tokens: 120 });
  const fixed = await aiService.generateOracleResponse({ prompt: 'Will I get promoted?', isPremium: false, taskType: 'chat', systemOverride: 'ctx', answerLanguage: 'English' });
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

test('the /ask tier default does not switch question routing off; a deliberate override still wins', async (t) => {
  const calls = mockModels(t, ['Yes. Jupiter reaches your 10th house in June 2027.']);
  // /ask always passes budgetService's default (STANDARD_MODEL) as modelOverride.
  await aiService.generateOracleResponse({ prompt: 'Will my ex come back to me?', isPremium: false, taskType: 'chat', systemOverride: 'ctx', modelOverride: pricing.STANDARD_MODEL });
  await aiService.generateOracleResponse({ prompt: 'When will I get a new job?', isPremium: true, taskType: 'chat', systemOverride: 'ctx', modelOverride: pricing.STANDARD_MODEL });
  await aiService.generateOracleResponse({ prompt: 'Will my ex come back to me?', isPremium: false, taskType: 'chat', systemOverride: 'ctx', modelOverride: pricing.CROSS_PROVIDER_MODEL });
  assert.deepEqual(calls.map((c) => c.model), [pricing.ASK_HEART_MODEL, pricing.ASK_TIMING_MODEL, pricing.CROSS_PROVIDER_MODEL]);
});

test('an answer that ends on a question the reader already had is rewritten once', () => {
  const used = ['What kind of work makes you lose track of time?'];
  const repeat = 'Your best window runs until June 2027. Update your CV this week. What kind of work makes you lose track of time?';
  const fresh = 'Your best window runs until June 2027. Update your CV this week. Which company would you apply to first?';
  assert.equal(guard.review(repeat, { question: 'When will I get a new job?', usedQuestions: used }).needsRetry, true);
  assert.equal(guard.review(fresh, { question: 'When will I get a new job?', usedQuestions: used }).needsRetry, false);
  assert.equal(guard.isUsedQuestion('What kind of work makes you lose track of time?', used), true);
  assert.equal(guard.isUsedQuestion('Which company would you apply to first?', used), false);
  assert.match(guard.retryNote(guard.review(repeat, { question: 'When will I get a new job?', usedQuestions: used })), /already asked/);
});
