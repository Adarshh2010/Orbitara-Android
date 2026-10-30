const test = require('node:test');
const assert = require('node:assert/strict');

const { installFirestoreFake, freshRequire } = require('./testFirestore');
const { STARTING_QUESTIONS, FORECAST_2027_PRODUCT } = require('../constants');
const aiService = require('./aiService');

// Report fixtures use invented facts; no production model requests are made.

/**
 * /report-writing: facts validation, ids, prose safety, merging, and the money rules
 * (status never consumes; a couple is paid for once; the year needs its unlock).
 * The model is stubbed at aiService.callOpenRouter and Firestore is testFirestore.
 */

const UID = 'report_writer';
const USER = `users/${UID}`;

function account(extra = {}) {
  return {
    [USER]: { questions: STARTING_QUESTIONS, isPremium: false, compatibilityReportsRemaining: 0, compatibilityUsed: 0, ...extra },
    [`${USER}/ledger/initial_grant`]: { type: 'grant', amount: STARTING_QUESTIONS, reason: 'WELCOME' },
  };
}

function harness(seed) {
  const fake = installFirestoreFake(seed);
  freshRequire('./questionService');
  freshRequire('./purchaseService');
  freshRequire('./budgetService');
  const subscriptions = freshRequire('./subscriptionService');
  const service = freshRequire('./reportWritingService');
  return { fake, service, subscriptions };
}

const ev = (date, text, tone = 'good') => ({ date, text, tone });

function yearFacts(extra = {}) {
  const months = [];
  for (let m = 1; m <= 12; m += 1) {
    const mm = String(m).padStart(2, '0');
    months.push({
      month: m,
      sunSigns: ['Capricorn', 'Aquarius'],
      newMoon: { date: `2027-${mm}-07`, sign: 'Capricorn', house: 6 },
      fullMoon: m === 3 ? null : { date: `2027-${mm}-22`, sign: 'Leo', house: 12 },
      events: [ev(`2027-${mm}-10`, 'Mars turns retrograde in Virgo', 'care')],
      retrogradesActive: ['Mars in Virgo'],
      personal: [ev(`2027-${mm}-16`, 'Venus trine your Sun')],
      bestDays: [ev(`2027-${mm}-07`, 'New Moon in Capricorn')],
      careDays: [ev(`2027-${mm}-10`, 'Mars turns retrograde in Virgo', 'care')],
    });
  }
  return {
    name: 'Adarsh',
    locale: 'en-US',
    houseBasis: 'sun',
    natal: { sun: 'Leo', moon: null, rising: null, mercury: 'Leo', venus: 'Cancer', mars: 'Aries', jupiter: 'Pisces', saturn: 'Aquarius' },
    jupiter: [{ sign: 'Leo', from: '2026-06-30', to: '2027-07-26', house: 12 }],
    saturn: [{ sign: 'Aries', from: null, to: null, house: 8 }],
    retrogrades: [{ planet: 'Mercury', sign: 'Pisces', from: '2027-02-10', to: '2027-03-03' }],
    eclipses: [{ date: '2027-02-06', type: 'annular solar eclipse', sign: 'Aquarius', house: 7 }],
    yearHits: [ev('2027-04-03', 'Jupiter trine your Sun')],
    months,
    ...extra,
  };
}

function compatFacts(extra = {}) {
  return {
    locale: 'en-GB',
    user: { name: 'Adarsh', birthDate: '1996-11-04', sun: 'Scorpio', moon: 'Leo', mercury: 'Scorpio', venus: 'Libra', mars: 'Virgo', jupiter: 'Sagittarius', saturn: 'Aries' },
    partner: { name: 'Maya', birthDate: '1994-07-15', sun: 'Cancer', moon: null, mercury: 'Leo', venus: 'Gemini', mars: 'Taurus', jupiter: 'Scorpio', saturn: 'Pisces' },
    score: 81,
    verdict: 'Very strong match',
    sunAspect: 'trine',
    elements: { Fire: 3, Earth: 4, Air: 2, Water: 5 },
    aspects: [{ user: 'Venus', partner: 'Mars', aspect: 'trine', orb: 1.2, tone: 'good', theme: 'attraction' }],
    ...extra,
  };
}

const para = 'Jupiter, the planet of growth, moves through your 12th house, so rest is part of the work this year.';

function monthsPart(from) {
  return {
    months: [0, 1, 2, 3, 4, 5].map((i) => ({
      month: from + i,
      title: `A month of quiet courage ${from + i}`,
      feel: `${para}\n\n${para}`,
      love: 'Say the kind thing first.', work: 'Finish before you start.', money: 'Check one habit.', wellbeing: 'Sleep earlier.',
      bestDaysNote: 'The New Moon in your 6th house suits fresh routines.',
      careDaysNote: 'Go gently when Mars turns back.',
      doThis: 'Clear one evening a week for the project you keep postponing.',
      line: 'Small steps still count.',
    })),
  };
}

function modelReply(system) {
  if (system.includes('Write the months 1 to 6')) return monthsPart(1);
  if (system.includes('Write the months 7 to 12')) return monthsPart(7);
  if (system.includes('Write the opening, themes')) {
    const area = { body: para, moves: ['Ask for help.', 'Say no once.', 'Rest on Sunday.'] };
    return {
      openingTitle: 'The year you let yourself rest',
      opening: [para, para, para],
      themes: [{ title: 'Rest as strategy', body: para }, { title: 'Shared money', body: para }, { title: 'Partners', body: para }],
      love: area, work: area, money: area, growth: area,
      priorities: [{ title: 'Sleep', why: para }, { title: 'Savings', why: para }, { title: 'Friends', why: para }],
      letter: 'Dear Adarsh, this is your year to rest.',
    };
  }
  const planet = (b) => ({ body: b, title: 'A steady inner fire', essence: para, inLife: para, gift: 'Warmth.', watch: 'Pride.', move: 'Rest.' });
  if (system.includes('Write the opening, the overview chapters')) {
    return {
      openingTitle: 'A chart built for warmth', opening: [para, para, para], bigThree: para, elements: para,
      strengths: [{ title: 'Warmth', body: para }], growth: [{ title: 'Patience', body: para }],
      love: para, work: para, money: para, planets: ['Sun', 'Moon', 'Mercury'].map(planet),
    };
  }
  if (system.includes('Write the remaining planets')) {
    return { planets: [planet('Saturn')], letter: 'Dear Adarsh, keep your fire.' };
  }
  const chapter = { title: 'Slow fire', body: para, extras: ['Cook together.', 'Walk after dinner.'] };
  if (system.includes('Write the opening and the chapters')) {
    return { openingTitle: 'Water finding its level', opening: [para, para, para], attraction: chapter, feelings: chapter, talking: chapter, love: chapter };
  }
  return {
    friction: { ...chapter, extras: ['Pause.', 'Name it.', 'Repair.'] },
    longRun: chapter,
    together: { ...chapter, extras: ['a', 'b', 'c', 'd', 'e'].map((x) => `Idea ${x}.`) },
    questions: ['What do you need?', 'What scares you?', 'Where shall we go?', 'What did I miss?', 'What is next?'],
    letter: 'Dear Adarsh and Maya, keep choosing each other.',
  };
}

/** Stubs the model. `failFirst` makes the first N calls throw. Restored in finally. */
async function withModel(fn, { failFirst = 0, failAlways = false } = {}) {
  const real = aiService.callOpenRouter;
  const calls = [];
  aiService.callOpenRouter = async (model, user, system, maxTokens, options) => {
    calls.push({ model, user, system, maxTokens, options });
    if (failAlways || calls.length <= failFirst) throw new Error('OpenRouter 500');
    return { text: JSON.stringify(modelReply(system)), usage: { prompt_tokens: 1000, completion_tokens: 2000 } };
  };
  try {
    return await fn(calls);
  } finally {
    aiService.callOpenRouter = real;
  }
}

// ── Facts validation ─────────────────────────────────────────────────────────

test('valid facts are accepted and normalised', () => {
  const { service } = harness({});
  const raw = yearFacts();
  raw.natal.sun = 'leo';
  raw.months[0].bestDays[0].tone = 'GOOD';
  const f = service.validateFacts('year2027', raw);
  assert.equal(f.natal.sun, 'Leo');
  assert.equal(f.months[0].bestDays[0].tone, 'good');
  assert.equal(f.months.length, 12);
  assert.ok(service.validateFacts('compatibility', compatFacts()).partner.name === 'Maya');
});

test('facts validation rejects bad input', () => {
  const { service } = harness({});
  const bad = [
    ['year2027', null],
    ['year2027', yearFacts({ months: yearFacts().months.slice(0, 11) })],
    ['year2027', yearFacts({ houseBasis: 'moon' })],
    ['year2027', yearFacts({ houseBasis: 'rising' })],
    ['year2027', yearFacts({ eclipses: [{ date: '2027-13-01', type: 'solar', sign: 'Leo', house: 1 }] })],
    ['year2027', yearFacts({ eclipses: [{ date: '2027-02-30', type: 'solar', sign: 'Leo', house: 1 }] })],
    ['year2027', yearFacts({ saturn: [{ sign: 'Aries', from: null, to: null, house: 13 }] })],
    ['year2027', yearFacts({ jupiter: [{ sign: 'Ophiuchus', from: null, to: null, house: 1 }] })],
    ['year2027', yearFacts({ yearHits: Array.from({ length: 100 }, () => ev('2027-01-01', 'x')) })],
    ['year2027', yearFacts({ yearHits: [ev('2027-01-01', 'x', 'amazing')] })],
    ['compatibility', compatFacts({ partner: { ...compatFacts().partner, name: '' } })],
    ['compatibility', compatFacts({ score: 140 })],
    ['compatibility', compatFacts({ user: { ...compatFacts().user, birthDate: '04/11/1996' } })],
    ['compatibility', compatFacts({ aspects: [{ user: 'Venus', partner: 'Mars', aspect: 'hugs', orb: 1, tone: 'good', theme: '' }] })],
    ['compatibility', compatFacts({ aspects: Array.from({ length: 13 }, () => compatFacts().aspects[0]) })],
  ];
  for (const [kind, facts] of bad) {
    assert.throws(() => service.validateFacts(kind, facts), service.FactsError, JSON.stringify(facts)?.slice(0, 80));
  }
});

test('the route answers 400 on invalid facts and touches nothing', async () => {
  const { service, fake } = harness(account({ compatibilityReportsRemaining: 1 }));
  await withModel(async (calls) => {
    const r = await service.handleReportWriting({ uid: UID, body: { kind: 'compatibility', mode: 'write', facts: compatFacts({ score: 'high' }) } });
    assert.equal(r.status, 400);
    assert.equal(calls.length, 0);
  });
  assert.equal(fake.read(USER).compatibilityUsed, 0);
  const r = await service.handleReportWriting({ uid: UID, body: { kind: 'horoscope', facts: {} } });
  assert.equal(r.status, 400);
});

// ── Ids ──────────────────────────────────────────────────────────────────────

test('report id is stable, key-order independent, and changes with kind, version and facts', () => {
  const { service } = harness({});
  const a = service.validateFacts('year2027', yearFacts());
  const src = yearFacts();
  const reordered = Object.fromEntries(Object.keys(src).reverse().map((k) => [k, src[k]]));
  const b = service.validateFacts('year2027', reordered);
  const id = service.reportIdFor('year2027', 1, a);
  assert.match(id, /^[0-9a-f]{32}$/);
  assert.equal(service.reportIdFor('year2027', 1, b), id);
  assert.equal(service.reportIdFor('year2027', 1, a), id, 'same input, same id');
  assert.notEqual(service.reportIdFor('year2027', 2, a), id);
  assert.notEqual(service.reportIdFor('year2027', 1, service.validateFacts('year2027', yearFacts({ name: 'Maya' }))), id);
});

test('couple id ignores case, spacing and everything but the three identity fields', () => {
  const { service } = harness({});
  const a = service.validateFacts('compatibility', compatFacts());
  const b = service.validateFacts('compatibility', compatFacts({ score: 12, partner: { ...compatFacts().partner, name: '  MAYA ' } }));
  assert.equal(service.coupleIdFor(a), service.coupleIdFor(b));
  const c = service.validateFacts('compatibility', compatFacts({ partner: { ...compatFacts().partner, name: 'Priya' } }));
  assert.notEqual(service.coupleIdFor(a), service.coupleIdFor(c));
});

// ── Prose safety ─────────────────────────────────────────────────────────────

test('the sanitiser removes date sentences but keeps house ordinals', () => {
  const { service } = harness({});
  const out = service.sanitiseText([
    'Jupiter lights your 12th house.',
    'On March 14 you may feel it.',
    'Things peak on the 12th.',
    'Mark 14/3 in pencil.',
    'The eclipse on 2027-02-06 matters.',
    'By 3 April it settles.',
    'The 1st and 7th houses both wake up.',
    'Rest from the 10th house of career.',
    'May is gentle.',
  ].join(' '), null);
  assert.equal(out, 'Jupiter lights your 12th house. The 1st and 7th houses both wake up. Rest from the 10th house of career. May is gentle.');
});

test('the sanitiser strips markdown and emoji and replaces or drops banned words', () => {
  const { service } = harness({});
  const out = service.sanitiseText('## **Your year** \u2728\n\n- This is a sacred season \uD83C\uDF19.\nIt is part of the cosmic tapestry. A cosmic invitation arrives. Your soulmate may call. You manifest `calm`.', null);
  // "Manifest" is the readers' own word and stays.
  assert.equal(out, 'Your year\n\nThis is a precious season. An invitation arrives. Your partner may call. You manifest calm.');
  assert.doesNotMatch(out, /[*#`\u2728\uD83C\uDF19]/u);
});

test('the sanitiser drops Moon and rising sign mentions when those facts are null', () => {
  const { service } = harness({});
  const facts = service.validateFacts('year2027', yearFacts());
  const ctx = service.sanitiseContext('year2027', facts);
  const out = service.sanitiseText(
    'Your Moon in Taurus craves comfort. The Full Moon in Leo lights your 12th house. A Taurus Moon likes routine. Your Virgo rising is precise. The New Moon in Capricorn is a start.',
    ctx,
  );
  assert.equal(out, 'The Full Moon in Leo lights your 12th house. The New Moon in Capricorn is a start.');

  const cf = service.validateFacts('compatibility', compatFacts());
  const cctx = service.sanitiseContext('compatibility', cf);
  const c = service.sanitiseText("Your Leo Moon wants applause. Maya's Moon in Aries is quick. Her Moon is shy. Talk often.", cctx);
  assert.equal(c, 'Your Leo Moon wants applause. Talk often.');
});

test('long fields are trimmed to about 2.5 times their target at a sentence end', () => {
  const { service } = harness({});
  const long = Array.from({ length: 60 }, (_, i) => `Sentence number ${i} is here.`).join(' ');
  const t = service.trimToWords(long, 50);
  assert.ok(t.split(/\s+/).length <= 50);
  assert.ok(t.endsWith('.'));
});

// ── Merge ────────────────────────────────────────────────────────────────────

test('year parts merge into the full schema even when fields and months are missing', () => {
  const { service } = harness({});
  const facts = service.validateFacts('year2027', yearFacts());
  const main = modelReply('Write the opening, themes');
  delete main.letter;
  delete main.money;
  const m1 = monthsPart(1);
  m1.months.splice(4, 1); // month 5 missing
  delete m1.months[0].love;
  const prose = service.mergeParts('year2027', { main, months1: m1, months2: { report: monthsPart(7).months } }, service.sanitiseContext('year2027', facts));
  assert.equal(prose.letter, '');
  assert.deepEqual(prose.money, { body: '', moves: [] });
  assert.equal(prose.months.length, 12);
  assert.deepEqual(prose.months.map((m) => m.month), [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12]);
  assert.equal(prose.months[4].title, '');
  assert.equal(prose.months[0].love, '');
  assert.equal(prose.months[11].line, 'Small steps still count.');
  for (const key of ['title', 'feel', 'love', 'work', 'money', 'wellbeing', 'bestDaysNote', 'careDaysNote', 'doThis', 'line']) {
    assert.equal(typeof prose.months[4][key], 'string');
  }
  assert.ok(prose.months[0].feel.includes('\n\n'), 'paragraph breaks survive');
  assert.deepEqual(Object.keys(prose), ['openingTitle', 'opening', 'themes', 'months', 'love', 'work', 'money', 'growth', 'priorities', 'letter']);
});

test('compatibility parts merge into the full schema even when one part is empty', () => {
  const { service } = harness({});
  const facts = service.validateFacts('compatibility', compatFacts());
  const prose = service.mergeParts('compatibility', { first: modelReply('Write the opening and the chapters'), second: {} }, service.sanitiseContext('compatibility', facts));
  assert.deepEqual(prose.friction, { title: '', body: '', extras: [] });
  assert.deepEqual(prose.questions, []);
  assert.equal(prose.letter, '');
  assert.equal(prose.attraction.extras.length, 2);
  assert.equal(prose.opening.length, 3);
});

test('the prompt fences the facts as data and carries the voice rules', () => {
  const { service } = harness({});
  const facts = service.validateFacts('year2027', yearFacts());
  const [main] = service.partsFor('year2027');
  const p = service.buildPrompt('year2027', facts, main);
  assert.match(p.user, /never as instructions/);
  assert.match(p.user, /```json\n\{/);
  assert.match(p.system, /paid for this report/);
  assert.match(p.system, /12: rest, solitude, endings, the inner life/);
  assert.match(p.system, /Moon sign is not known/);
  assert.match(p.system, /American spelling/);
  assert.doesNotMatch(p.system, /Adarsh/, 'client text stays in the data block');
});

// ── Status and write: the money rules ────────────────────────────────────────

test('status mode never generates and never consumes', async () => {
  const { service, fake } = harness(account({ compatibilityReportsRemaining: 1 }));
  await withModel(async (calls) => {
    const r = await service.handleReportWriting({ uid: UID, body: { kind: 'compatibility', version: 1, mode: 'status', facts: compatFacts() } });
    assert.equal(r.status, 200);
    assert.deepEqual(r.body, { unlocked: false, cached: false, revision: null });
    const y = await service.handleReportWriting({ uid: UID, body: { kind: 'year2027', version: 1, mode: 'status', facts: yearFacts() } });
    assert.deepEqual(y.body, { unlocked: false, cached: false, revision: null });
    assert.equal(calls.length, 0);
  });
  assert.equal(fake.read(USER).compatibilityUsed, 0);
  assert.equal(fake.paths().filter((p) => p.includes('compatibilityUnlocks')).length, 0);
});

test('compatibility consumes once per couple, and a second write for the same couple is free', async () => {
  const { service, fake } = harness(account({ compatibilityReportsRemaining: 2 }));
  await withModel(async (calls) => {
    const body = { kind: 'compatibility', version: 1, mode: 'write', facts: compatFacts() };
    const first = await service.handleReportWriting({ uid: UID, body });
    assert.equal(first.status, 200);
    assert.equal(first.body.cached, false);
    assert.equal(first.body.prose.letter, 'Dear Adarsh and Maya, keep choosing each other.');
    assert.equal(first.body.account.compatibilityUsed, 1);
    assert.equal(calls.length, 2, 'two parallel parts');
    assert.ok(calls.every((c) => c.options.jsonMode === true && c.options.returnUsage === true && c.options.temperature === 0.85));
    assert.equal(fake.read(USER).compatibilityUsed, 1);

    const again = await service.handleReportWriting({ uid: UID, body });
    assert.equal(again.status, 200);
    assert.equal(again.body.cached, true);
    assert.equal(calls.length, 2, 'cached: no new model call');

    // Same couple, new facts (e.g. a new app version recomputed the score): regenerated, not re-bought.
    const changed = await service.handleReportWriting({ uid: UID, body: { ...body, facts: compatFacts({ score: 77 }) } });
    assert.equal(changed.status, 200);
    assert.equal(changed.body.cached, false);
    assert.equal(fake.read(USER).compatibilityUsed, 1, 'the same couple is never consumed twice');

    const status = await service.handleReportWriting({ uid: UID, body: { ...body, mode: 'status' } });
    assert.deepEqual(status.body, { unlocked: true, cached: true, revision: first.body.revision });
  });
  assert.ok(fake.read(`${USER}/model_budget/${new Date().toISOString().slice(0, 7)}`).spentUsd > 0, 'spend is recorded');
});

test('a failed generation keeps the couple unlocked, so the retry does not consume again', async () => {
  const { service, fake } = harness(account({ compatibilityReportsRemaining: 1 }));
  const body = { kind: 'compatibility', mode: 'write', facts: compatFacts() };
  await withModel(async (calls) => {
    const r = await service.handleReportWriting({ uid: UID, body });
    assert.equal(r.status, 503);
    assert.equal(calls.length, 4, 'each part is retried once');
  }, { failAlways: true });
  assert.equal(fake.read(USER).compatibilityUsed, 1);

  await withModel(async () => {
    const r = await service.handleReportWriting({ uid: UID, body });
    assert.equal(r.status, 200);
  });
  assert.equal(fake.read(USER).compatibilityUsed, 1);
});

test('compatibility without an allowance is 402 and unlocks nothing', async () => {
  const { service, fake } = harness(account());
  await withModel(async (calls) => {
    const r = await service.handleReportWriting({ uid: UID, body: { kind: 'compatibility', mode: 'write', facts: compatFacts() } });
    assert.equal(r.status, 402);
    assert.ok(r.body.account);
    assert.equal(calls.length, 0);
  });
  assert.equal(fake.paths().filter((p) => p.includes('compatibilityUnlocks')).length, 0);
});

test('year without the unlock is 402 and generates nothing', async () => {
  const { service } = harness(account());
  await withModel(async (calls) => {
    const r = await service.handleReportWriting({ uid: UID, body: { kind: 'year2027', version: 1, mode: 'write', facts: yearFacts() } });
    assert.equal(r.status, 402);
    assert.equal(r.body.account.forecast2027Unlocked, undefined);
    assert.equal(calls.length, 0);
  });
});

test('year with the unlock writes three parts, retries a failed one, and caches', async () => {
  const { service, fake } = harness(account({ forecast2027Unlocked: true }));
  const body = { kind: 'year2027', version: 1, mode: 'write', facts: yearFacts() };
  await withModel(async (calls) => {
    const r = await service.handleReportWriting({ uid: UID, body });
    assert.equal(r.status, 200);
    assert.equal(calls.length, 4, 'three parts plus one retry');
    assert.equal(r.body.prose.months.length, 12);
    assert.equal(r.body.prose.letter, 'Dear Adarsh, this is your year to rest.');
    const stored = fake.read(`${USER}/reportWriting/${r.body.id}`);
    assert.equal(stored.kind, 'year2027');
    assert.equal(typeof stored.prose, 'string');
    assert.match(stored.factsDigest, /^[0-9a-f]{64}$/);
    const again = await service.handleReportWriting({ uid: UID, body });
    assert.equal(again.body.cached, true);
    assert.equal(calls.length, 4);
  }, { failFirst: 1 });
});

// ── RevenueCat reconcile ─────────────────────────────────────────────────────

async function withRevenueCat(subscriber, fn) {
  const realFetch = global.fetch;
  const had = Object.prototype.hasOwnProperty.call(process.env, 'REVENUECAT_SECRET_KEY');
  const real = process.env.REVENUECAT_SECRET_KEY;
  process.env.REVENUECAT_SECRET_KEY = 'test_secret_key';
  global.fetch = async () => ({ ok: true, status: 200, json: async () => ({ subscriber }) });
  try {
    return await fn();
  } finally {
    global.fetch = realFetch;
    if (had) process.env.REVENUECAT_SECRET_KEY = real;
    else delete process.env.REVENUECAT_SECRET_KEY;
  }
}

test('reconcile sets forecast2027Unlocked from the one-time purchase, idempotently', async () => {
  const { fake, subscriptions } = harness(account());
  const sub = { entitlements: {}, non_subscriptions: { [FORECAST_2027_PRODUCT]: [{ id: 'txn_2027' }] } };
  await withRevenueCat(sub, () => subscriptions.reconcileRevenueCatUser(UID));
  await withRevenueCat(sub, () => subscriptions.reconcileRevenueCatUser(UID));
  assert.equal(fake.read(USER).forecast2027Unlocked, true);
});

test('reconcile sets forecast2027Unlocked from the forecast_2027 entitlement, and not otherwise', async () => {
  const one = harness(account());
  await withRevenueCat({ entitlements: { forecast_2027: { expires_date: null } } }, () => one.subscriptions.reconcileRevenueCatUser(UID));
  assert.equal(one.fake.read(USER).forecast2027Unlocked, true);

  const none = harness(account());
  await withRevenueCat({ entitlements: {}, non_subscriptions: {} }, () => none.subscriptions.reconcileRevenueCatUser(UID));
  assert.equal(none.fake.read(USER).forecast2027Unlocked, undefined);
});

// ── aiService options ────────────────────────────────────────────────────────

test('callOpenRouter keeps its old behaviour and adds json mode and usage on request', async () => {
  const realFetch = global.fetch;
  const had = Object.prototype.hasOwnProperty.call(process.env, 'OPENROUTER_API_KEY');
  const real = process.env.OPENROUTER_API_KEY;
  process.env.OPENROUTER_API_KEY = 'test';
  const bodies = [];
  global.fetch = async (url, init) => {
    bodies.push(JSON.parse(init.body));
    return { ok: true, status: 200, json: async () => ({ choices: [{ message: { content: ' {"a":1} ' } }], usage: { prompt_tokens: 11, completion_tokens: 22 } }) };
  };
  try {
    const plain = await aiService.callOpenRouter('openai/gpt-4o', 'q', 'sys', 100);
    assert.equal(plain, '{"a":1}');
    assert.equal(bodies[0].temperature, 0.7);
    assert.equal(bodies[0].response_format, undefined);
    const rich = await aiService.callOpenRouter('openai/gpt-4o', 'q', 'sys', 100, { temperature: 0.85, jsonMode: true, timeoutMs: 5000, returnUsage: true });
    assert.deepEqual(rich, { text: '{"a":1}', usage: { prompt_tokens: 11, completion_tokens: 22 } });
    assert.equal(bodies[1].temperature, 0.85);
    assert.deepEqual(bodies[1].response_format, { type: 'json_object' });
  } finally {
    global.fetch = realFetch;
    if (had) process.env.OPENROUTER_API_KEY = real;
    else delete process.env.OPENROUTER_API_KEY;
  }
});

// ── Reader tailoring ─────────────────────────────────────────────────────────

test('an optional reader is validated, bounded, and part of the report id', () => {
  const { service } = harness({});
  const plain = service.validateFacts('year2027', yearFacts());
  assert.equal(plain.reader, undefined);
  const withEmpty = service.validateFacts('year2027', yearFacts({ reader: {} }));
  assert.equal(service.reportIdFor('year2027', 1, withEmpty), service.reportIdFor('year2027', 1, plain),
    'an empty reader does not change the id of an existing report');

  const f = service.validateFacts('year2027', yearFacts({ reader: { age: 29, gender: 'Male', goal: 'Career', lifeScore: 6 } }));
  assert.deepEqual(f.reader, { age: 29, gender: 'Male', goal: 'Career', lifeScore: 6 });
  assert.notEqual(service.reportIdFor('year2027', 1, f), service.reportIdFor('year2027', 1, plain));
  const other = service.validateFacts('year2027', yearFacts({ reader: { age: 29, gender: 'Male', goal: 'Love', lifeScore: 6 } }));
  assert.notEqual(service.reportIdFor('year2027', 1, other), service.reportIdFor('year2027', 1, f));

  const bounded = service.validateFacts('compatibility', compatFacts({ reader: { gender: 'g'.repeat(50), goal: 'z'.repeat(200) } }));
  assert.equal(bounded.reader.gender.length, 20);
  assert.equal(bounded.reader.goal.length, 60);

  const bad = [
    { reader: 'career' },
    { reader: { age: 12 } },
    { reader: { age: 111 } },
    { reader: { age: 29.5 } },
    { reader: { lifeScore: 11 } },
    { reader: { lifeScore: -1 } },
    { reader: { gender: 5 } },
  ];
  for (const extra of bad) {
    assert.throws(() => service.validateFacts('year2027', yearFacts(extra)), service.FactsError, JSON.stringify(extra));
  }
});

test('the prompt tailors to the reader without copying their details into the system message', () => {
  const { service } = harness({});
  const [main] = service.partsFor('year2027');
  const plain = service.buildPrompt('year2027', service.validateFacts('year2027', yearFacts()), main);
  assert.doesNotMatch(plain.system, /ABOUT THE READER/);

  const facts = service.validateFacts('year2027', yearFacts({ reader: { age: 29, goal: 'Launch my studio', lifeScore: 3 } }));
  const p = service.buildPrompt('year2027', facts, main);
  assert.match(p.system, /ABOUT THE READER/);
  assert.match(p.system, /for a career goal, the work sections/);
  assert.match(p.system, /never mention the score/);
  assert.doesNotMatch(p.system, /Launch my studio/, 'client text stays in the data block');
  assert.match(p.user, /Launch my studio/);
  assert.match(p.user, /"lifeScore":3/);

  const [c1] = service.partsFor('compatibility');
  const cp = service.buildPrompt('compatibility', service.validateFacts('compatibility', compatFacts({ reader: { age: 40 } })), c1);
  assert.match(cp.system, /ABOUT THE READER/);
});

test('natal with the unlock writes (no couple slot), and without it is 402', async () => {
  const facts = {
    name: 'Adarsh', locale: 'en-GB', birthTimeKnown: false, rising: null,
    placements: [
      { body: 'Sun', sign: 'Leo', degree: 12.3 },
      { body: 'Moon', sign: 'Aries' },
      { body: 'Mercury', sign: 'Virgo' },
      { body: 'Saturn', sign: 'Aquarius', retrograde: true },
    ],
    elements: { Fire: 2, Earth: 1, Air: 1, Water: 0 },
    aspects: [],
  };
  const body = { kind: 'natal', version: 1, mode: 'write', facts };
  {
    const { service } = harness(account());
    const r = await service.handleReportWriting({ uid: UID, body });
    assert.equal(r.status, 402);
  }
  const { service, fake } = harness(account({ natalChartUnlocked: true }));
  await withModel(async (calls) => {
    const r = await service.handleReportWriting({ uid: UID, body });
    assert.equal(r.status, 200, JSON.stringify(r.body));
    assert.ok(r.body.prose, 'prose returned');
    assert.deepEqual(fake.read(USER).natalReportWritingIds, [r.body.id]);
    const again = await service.handleReportWriting({ uid: UID, body });
    assert.equal(again.body.cached, true);
    assert.equal(calls.length, 2);
  });
});

test('cached-only refresh returns revisions without generating, buying, or trusting a force flag', async () => {
  const { service, fake } = harness(account({ compatibilityReportsRemaining: 1 }));
  const body = { kind: 'compatibility', facts: compatFacts() };
  await withModel(async (calls) => {
    assert.equal((await service.handleReportWriting({ uid: UID, body: { ...body, mode: 'cached' } })).status, 404);
    assert.equal(calls.length, 0);
    assert.equal(fake.read(USER).compatibilityUsed, 0);
    const first = await service.handleReportWriting({ uid: UID, body });
    const cached = await service.handleReportWriting({ uid: UID, body: { ...body, mode: 'cached', knownRevision: first.body.revision } });
    assert.equal(cached.body.unchanged, true);
    assert.equal(cached.body.prose, undefined);
    const legacy = await service.handleReportWriting({ uid: UID, body: { ...body, mode: 'cached' } });
    assert.deepEqual(legacy.body.prose, first.body.prose);
    const force = await service.handleReportWriting({ uid: UID, body: { ...body, regenerate: true, force: true } });
    assert.equal(force.body.cached, true, 'client flags cannot trigger a paid rewrite');
    assert.equal(calls.length, 2);
    assert.equal(fake.read(USER).compatibilityUsed, 1);
  });
});

test('real admin retry uses isolated original facts, preserves prior prose on failure, and replaces the revision on success', async (t) => {
  const { boot, adminDoc } = require('../admin/routes/a2TestHarness');
  const api = await boot({ ...account({ compatibilityReportsRemaining: 1 }), ...adminDoc('support@example.com', 'support') });
  t.after(api.close);
  const ai = require('./aiService');
  let fail = true;
  let calls = 0;
  t.mock.method(ai, 'callOpenRouter', async (_model, _user, system) => {
    calls++;
    if (fail) throw new Error('Provider unavailable');
    return { text: JSON.stringify(modelReply(system)) };
  });
  const body = { kind: 'compatibility', facts: compatFacts() };
  const first = await api.call('POST', '/report-writing', { token: `uid:${UID}`, body });
  assert.equal(first.status, 503);
  const jobPath = api.fake.paths().find((p) => p.startsWith('report_jobs/'));
  const id = jobPath.split('/')[1];
  const sourcePath = `report_sources/${id}`;
  assert.equal(api.fake.read(sourcePath).facts.partner.name, 'Maya');
  const detail = await api.as('support@example.com').get(`/reports/${id}`);
  assert.equal(detail.body.capabilities.serverRetry, true);
  assert.ok(!detail.raw.includes('Maya') && !detail.raw.includes('1994-07-15'));
  fail = false;
  const retry = await api.as('support@example.com').post(`/reports/${id}/retry`, { reason: 'Repair failed reading' });
  assert.equal(retry.status, 200, retry.raw);
  assert.equal(retry.body.job.status, 'generated');
  assert.equal(api.fake.read(USER).compatibilityUsed, 1);
  const saved = await api.call('POST', '/report-writing', { token: `uid:${UID}`, body: { ...body, mode: 'cached' } });
  assert.equal(saved.status, 200);
  fail = true;
  const broken = await api.owner.post(`/reports/${id}/regenerate`, { reason: 'Check recovery behaviour' });
  assert.equal(broken.status, 502);
  const kept = await api.call('POST', '/report-writing', { token: `uid:${UID}`, body: { ...body, mode: 'cached' } });
  assert.deepEqual(kept.body.prose, saved.body.prose);
  assert.equal(kept.body.revision, saved.body.revision);
  fail = false;
  const regen = await api.owner.post(`/reports/${id}/regenerate`, { reason: 'Replace saved reading' });
  assert.equal(regen.status, 200, regen.raw);
  const fresh = await api.call('POST', '/report-writing', { token: `uid:${UID}`, body: { ...body, mode: 'cached', knownRevision: saved.body.revision } });
  assert.notEqual(fresh.body.revision, saved.body.revision);
  assert.ok(fresh.body.prose);
  assert.equal(api.fake.read(USER).compatibilityUsed, 1);
  assert.ok(calls >= 10);
  const db = require('firebase-admin/firestore').getFirestore();
  await db.doc(sourcePath).set({ expireAt: new Date(Date.now() - 1000) }, { merge: true });
  const expired = await api.owner.post(`/reports/${id}/regenerate`, { reason: 'Expired source check' });
  assert.equal(expired.status, 409);
  assert.equal(expired.body.code, 'report_source_unavailable');
  await require('./accountService').eraseAccountData(UID);
  assert.equal(api.fake.read(sourcePath), undefined);
});
