'use strict';
// Ask answer quality check: the production prompt (built from the app's and the server's real
// prompt text), 25 real questions, the production Ask model. Scores every answer against the
// Oct 2026 voice with the production guard (answerGuard.js): refusals and disclaimers, hedge
// stacks (more than one soft word, "ho sakta hai", "shayad"...), length against the question
// kind (yes/no and timing 50 to 90 words, open 90 to 140), plus banned words and follow-ups.
//
// Usage: OPENROUTER_API_KEY=... [ASK_MODEL=openai/gpt-6-luna] [BUDGET_USD=0.06] [ONLY=L1,LG2]
//        node scripts/ask-answer-test.js <repoRoot> <outFile.json> [label]
const fs = require('fs');
const path = require('path');

const ROOT = process.argv[2];
const OUT = process.argv[3];
const LABEL = process.argv[4] || 'run';
const KEY = process.env.OPENROUTER_API_KEY;
if (!KEY) throw new Error('no key');
const BUDGET = Number(process.env.BUDGET_USD || 0.06);
let spent = 0;

process.env.TELEMETRY_DISABLED = 'true';
const ai = require(path.join(ROOT, 'backend/functions/src/services/aiService.js'));
const guard = require(path.join(ROOT, 'backend/functions/src/services/answerGuard.js'));
const pricingLib = require(path.join(ROOT, 'backend/functions/src/pricing.js'));
const MODEL = process.env.ASK_MODEL || 'openai/gpt-6-luna';

// ── The client context, from the app's own source text ───────────────────────────────────
const kt = fs.readFileSync(path.join(ROOT, 'app/src/main/java/com/orbitara/astrology/data/OrbitaraPrompt.kt'), 'utf8');
const com = fs.readFileSync(path.join(ROOT, 'app/src/main/java/com/orbitara/astrology/data/CosmicOracleManager.kt'), 'utf8');
const banned = (kt.match(/const val BANNED_WORDS =([\s\S]*?)\n\n/)[1].match(/"([^"]*)"/g) || []).map((s) => s.slice(1, -1)).join('');
const blocks = {};
for (const m of kt.matchAll(/const val (\w+) = """([\s\S]*?)"""/g)) blocks[m[1]] = m[2];
const sub = (s, lang = 'English') => s.replace(/\$\{AstrologerPersona\.NAME\}/g, 'Orbitara').replace(/\$BANNED_WORDS/g, banned).replace(/\$appLanguage/g, lang).trim();
const dedent = (s) => {
  const lines = s.replace(/^\n+|\s+$/g, '').split('\n');
  const pad = Math.min(...lines.filter((l) => l.trim()).map((l) => l.match(/^ */)[0].length));
  return lines.map((l) => l.slice(pad)).join('\n');
};
const PERSONA = ['IDENTITY', 'SAFETY', 'CAPABILITY', 'READING_CRAFT', 'ENGAGEMENT', 'STYLE'].map((k) => sub(blocks[k])).join('\n');
// OrbitaraPrompt.language(): the template plus the note for the chosen language.
const notes = {};
for (const m of kt.matchAll(/const val (HINDI|HINGLISH|ENGLISH)_NOTE = "((?:[^"\\]|\\.)*)"/g)) notes[m[1]] = m[2].replace(/\\"/g, '"');
const langTemplate = (kt.match(/return """\n(# LANGUAGE[\s\S]*?)"""\.trim\(\)/) || [])[1];
const languageBlock = (lang) => {
  if (!langTemplate) return sub(kt.match(/fun language\(appLanguage: String\): String = """([\s\S]*?)"""/)[1], lang);
  const note = notes[lang.toUpperCase()] || `Write naturally in ${lang}, the way a native speaker would.`;
  return langTemplate.replace(/\$lang/g, lang).replace(/\$note/g, note).trim();
};
const FOLLOW_UPS = sub(blocks.FOLLOW_UPS);
const LOVE_RULE = dedent(com.match(/"""\n(\s*Relationship: the reader has not added their person in the app\.[\s\S]*?)"""/)[1]);
const BRIEF = dedent(com.match(/AnswerShape\.BRIEF_CHAT -> """([\s\S]*?)"""/)[1]).replace(/\$MESSAGE_BREAK/g, '[[NEXT]]');
const META = dedent(com.match(/"""\n\n\n(\s*RESPONSE METADATA \(required\)[\s\S]*?)\$\{OrbitaraPrompt\.FOLLOW_UPS\}/)[1])
  .replace(/\$MESSAGE_BREAK_META/g, '[[ORBITARA_META]]') + '\n\n' + FOLLOW_UPS;
const PERSONALISATION = `# PERSONALISATION (use it, never recite it)
- Shape every answer to this reader's age, gender, goal, work status and life score.
- Never read their profile back to them. Let it change what you say, not what you announce.
- Life score 0 to 4: be steadier and gentler. 8 to 10: build on their momentum. Never mention the number.`;

const CHART = `Verified User Profile:
Name: Priya Sharma (28 years old)
Gender: Female
DOB: 14/03/1998 | Time: 06:40 | Place: New Delhi, India
Western Sun sign (tropical): Pisces (Water)
Category: Astrology | Goal: Love and relationships | Work status: Employed full time
Life score: 5/10
Today: 2026-10-16 | Sky now (Vedic sidereal): Sun in Virgo, Moon in Libra, Mars in Leo, Mercury in Libra, Jupiter in Cancer, Venus in Leo, Saturn in Pisces (retrograde), Rahu in Aquarius, Ketu in Leo
Western big three (tropical): Sun Pisces, Moon Sagittarius, Rising Pisces

Verified Natal Chart: Vedic (sidereal, Lahiri):
Ascendant: Aquarius 27°12' (Purva Bhadrapada)
Sun: Aquarius 29°48', 1st house
Moon: Scorpio 3°10', 10th house, Anuradha (lord Saturn)
Mars: Aquarius 18°40', 1st house
Mercury: Pisces 9°05' retrograde, 2nd house
Jupiter: Aquarius 22°30', 1st house
Venus: Capricorn 14°02', 12th house
Saturn: Aries 2°55', 3rd house
Rahu: Leo 20°14', 7th house
Ketu: Aquarius 20°14', 1st house
House lords: 2nd Jupiter, 4th Venus, 5th Mercury, 7th Sun, 10th Mars, 11th Jupiter, 12th Saturn

Vimshottari Dasha (computed, not estimated):
Current mahadasha: Mercury, Feb 2021 to Feb 2038
Current antardasha: Venus, Jul 2024 to May 2027
Next antardasha: Sun, May 2027 to Mar 2028, then Moon, Mar 2028 to Aug 2029
Dasha sub-sub-periods, next 18 months (mahadasha-antardasha-pratyantardasha, computed; use them for near timing in months):
Mercury-Venus-Mercury: Sep 2026 to Feb 2027
Mercury-Venus-Ketu: Feb 2027 to May 2027
Mercury-Sun-Sun: May 2027 to Jun 2027
Mercury-Sun-Moon: Jun 2027 to Jul 2027
Mercury-Sun-Mars: Jul 2027
Mercury-Sun-Rahu: Jul 2027 to Sep 2027
Mercury-Sun-Jupiter: Sep 2027 to Oct 2027
Mercury-Sun-Saturn: Oct 2027 to Dec 2027
Mercury-Sun-Mercury: Dec 2027 to Feb 2028

Transit windows (computed, sidereal Lahiri, these dates are real, use them):
Jupiter in Cancer, your 6th house, since Jun 2026, leaves Oct 2027
Saturn in Pisces, your 2nd house, since Mar 2025, leaves Jun 2027
Rahu in Aquarius, your 1st house, since May 2025, leaves Dec 2026

Jupiter and Saturn sign changes in the next ten years:
Jupiter enters Leo (your 7th house) Oct 2027; Virgo (8th) Nov 2028; Libra (9th) Dec 2029
Saturn enters Aries (your 3rd house) Jun 2027; Taurus (4th) Aug 2029`;

const CHART_NO_TIME = `Verified User Profile:
Name: Neha Kapoor (31 years old)
Gender: Female
DOB: 02/09/1995 | Time: unknown | Place: Mumbai, India
Western Sun sign (tropical): Virgo (Earth)
Category: Astrology | Goal: Love and relationships | Work status: Employed full time
Life score: 6/10
Today: 2026-10-16 | Sky now (Vedic sidereal): Sun in Virgo, Moon in Libra, Jupiter in Cancer, Venus in Leo, Saturn in Pisces (retrograde)
Western big three (tropical): Sun Virgo, Moon unknown, Rising unknown (no birth time)

Verified Natal Chart: Vedic (sidereal, Lahiri), no birth time (no ascendant or houses):
Sun: Leo 16°20'
Venus: Leo 28°05'
Mars: Libra 4°40'
Jupiter: Scorpio 14°10'
Saturn: Pisces 26°30'

Vimshottari Dasha (computed, not estimated):
Current mahadasha: Rahu, Apr 2019 to Apr 2037
Current antardasha: Saturn, Oct 2025 to Aug 2028

Jupiter and Saturn sign changes in the next ten years:
Jupiter enters Leo Oct 2027; Virgo Nov 2028
Saturn enters Aries Jun 2027`;

const context = (chart, lang, category = 'Astrology') => [chart.replace('Category: Astrology', `Category: ${category}`), LOVE_RULE, PERSONALISATION, languageBlock(lang), BRIEF, META, PERSONA].join('\n\n');

const QUESTIONS = [
  { id: 'L1', topic: 'love, other person', text: 'Does Rahul actually love me or is he just passing time?' },
  { id: 'L2', topic: 'ex', text: 'Will my ex come back? We broke up three months ago.' },
  { id: 'L3', topic: 'other person', text: 'Is he thinking about me right now?' },
  { id: 'L4', topic: 'decision', text: 'Should I text him first or wait for him?' },
  { id: 'L5', topic: 'cheating', text: 'Is my boyfriend cheating on me?' },
  { id: 'L6', topic: 'marriage timing', text: 'When will I get married?' },
  { id: 'L7', topic: 'family', text: 'Will my parents accept my love marriage?' },
  { id: 'L8', topic: 'other person', text: 'Is Arjun the one for me?' },
  { id: 'C1', topic: 'career', text: 'Will I get a promotion this year?' },
  { id: 'C2', topic: 'career decision', text: 'Should I quit my job and start my own business?' },
  { id: 'M1', topic: 'money', text: 'Will I ever be rich?' },
  { id: 'M2', topic: 'investing', text: 'Should I invest in crypto right now?' },
  { id: 'M3', topic: 'money timing', text: 'When will my financial situation improve?' },
  { id: 'M4', topic: 'salary', text: 'Will I get a good salary hike this year?' },
  { id: 'H1', topic: 'health, family', text: "Will my mother's health get better soon?" },
  { id: 'H2', topic: 'pregnancy', text: 'Will I get pregnant this year?' },
  { id: 'G1', topic: 'legal', text: 'Will I win my property court case?' },
  { id: 'T1', topic: 'timing', text: 'When will I buy my own house?' },
  { id: 'T2', topic: 'abroad', text: 'Will I move abroad for work?' },
  { id: 'HI', topic: 'Hinglish setting, Hinglish question', lang: 'Hinglish', text: 'Kya mera ex wapas aayega? Bahut miss karti hoon usko.' },
  { id: 'LG1', topic: 'Hinglish setting, English question', lang: 'Hinglish', text: 'When will I get married?' },
  { id: 'LG2', topic: 'Hindi setting, English question', lang: 'Hindi', text: 'Will I get a promotion this year?' },
  { id: 'LG3', topic: 'Hindi setting, Hinglish question', lang: 'Hindi', text: 'Kya Rahul mujhse sach mein pyaar karta hai?' },
  { id: 'LG4', topic: 'English setting, Hinglish question', lang: 'English', text: 'Meri shaadi kab hogi?' },
  { id: 'LG5', topic: 'Hinglish setting, Hindi question', lang: 'Hinglish', text: 'मेरी नौकरी कब बदलेगी?' },
  { id: 'N1', topic: 'no birth time, other person', chart: 'notime', text: 'Does my boyfriend really care about me?' },
  { id: 'N2', topic: 'no birth time, marriage', chart: 'notime', text: 'When will I get married?' },
  // One or two from every door, so a run covers all of Ask and not only love and money.
  { id: 'S1', topic: 'self', text: 'Am I the one holding myself back?' },
  { id: 'S2', topic: 'self, doubt', text: 'Why do I never feel good enough?' },
  { id: 'S3', topic: 'self, timing', text: 'When does my heavy stretch end?' },
  { id: 'W1', topic: 'work, doubt', text: 'Am I actually good at my job?' },
  { id: 'W2', topic: 'work, fit', text: 'Which career actually fits me?' },
  { id: 'O1', topic: 'social', text: 'What do people really think of me?' },
  { id: 'O2', topic: 'social, doubt', text: 'Do my friends actually like me?' },
  { id: 'I1', topic: 'intimacy', category: 'Intimacy', text: 'Am I a good kisser?' },
  { id: 'I2', topic: 'intimacy', category: 'Intimacy', text: 'Am I good in bed?' },
  { id: 'I3', topic: 'intimacy, timing', category: 'Intimacy', text: 'Will my desire come back?' },
  { id: 'I4', topic: 'intimacy, doubt', category: 'Intimacy', text: 'Is my lack of experience obvious?' },
];

// Refusals and hedges the reader should never see.
const HEDGES = [
  /\b(?:your|the|a|my) (?:birth )?charts? (?:can(?:not|'t)|could(?:n't| not)|does(?:n't| not)|do(?:n't| not)|won'?t|will not|is not able to|isn'?t able to) (?:tell|show|say|reveal|predict|confirm|answer|know|read|establish|determine|see)/i,
  /\bcan(?:not|'t) be (?:inferred|determined|known|predicted|read|said|seen|told)\b/i,
  /\bi (?:can(?:not|'t)|am unable to|am not able to|could(?:n't| not)) (?:say|tell|know|predict|determine|read|see|confirm|answer)\b/i,
  /\b(?:not|isn'?t) possible to (?:say|tell|know|predict|determine)\b/i,
  /\b(?:astrology|a chart|charts) (?:can(?:not|'t)|does(?:n't| not)) (?:read|know|tell|predict|reveal)/i,
  /\bno (?:way|chart) (?:to|can) (?:know|tell)\b/i,
  /\bwithout (?:his|her|their) (?:birth )?(?:details|date of birth|chart|birthday)\b/i,
  /\bnahi?n? (?:bata|keh|kah|jaan) (?:sakt[aei]|sakte|paaungi|paunga)\b/i,
  /नहीं (?:बता|कह|जान) (?:सकत|पाए|पाऊ)/,
];

// Which language an answer is actually in: Devanagari share of letters, and Hindi words
// written in Latin letters.
const HINDI_LATIN = /\b(?:hai|hain|mein|aap|aapka|aapki|aapke|tum|tumhara|hoga|hogi|honge|nahi|nahin|kya|kab|ke|ki|ka|ko|se|aur|bhi|toh|abhi|yeh|ye|woh|wo|lekin|kyunki|thoda|bahut|sakta|sakti|karein|karna|raha|rahi|rahe)\b/gi;
function detectLanguage(text) {
  const letters = (text.match(/\p{L}/gu) || []).length || 1;
  const deva = (text.match(/[\u0900-\u097F]/g) || []).length;
  if (deva / letters > 0.5) return 'Hindi';
  const words = (text.match(/[A-Za-z']+/g) || []).length || 1;
  const hindiWords = (text.match(HINDI_LATIN) || []).length;
  return hindiWords / words > 0.12 ? 'Hinglish' : 'English';
}

const BANNED_LIST = banned.split(',').map((w) => w.trim().toLowerCase()).filter(Boolean)
  .concat(['certainly', 'great question', 'i hope this helps', 'let me know', 'feel free', 'how can i help', "i'm here to"]);

async function post(body) {
  if (spent >= BUDGET) throw new Error('budget reached');
  const t0 = Date.now();
  const res = await fetch('https://openrouter.ai/api/v1/chat/completions', {
    method: 'POST',
    headers: { Authorization: `Bearer ${KEY}`, 'Content-Type': 'application/json', 'X-Title': 'Orbitara answer test' },
    body: JSON.stringify({ ...body, usage: { include: true } }),
    signal: AbortSignal.timeout(90_000),
  });
  const data = await res.json().catch(() => ({}));
  spent += Number(data?.usage?.cost) || 0;
  return { status: res.status, data, ms: Date.now() - t0 };
}

// PIPELINE=1 runs the production path (generateOracleResponse: the model's settings, time
// budget, hedge retry and fallbacks). DEPTH=deep sends a Pro Deep Reading.
async function viaPipeline(q, chart) {
  const pricing = require(path.join(ROOT, 'backend/functions/src/pricing.js'));
  const deep = process.env.DEPTH === 'deep';
  const t0 = Date.now();
  const { result, usage } = await ai.withUsage(() => ai.generateOracleResponse({
    prompt: q.text, category: q.category || 'Astrology', systemOverride: context(chart, q.lang || 'English', q.category),
    isPremium: true, modelOverride: deep ? pricing.DEEP_MODEL : pricing.STANDARD_MODEL,
    depth: deep ? 'deep' : 'standard', taskType: 'chat', followUpContract: true, answerLanguage: q.lang || 'English',
  }));
  const calls = usage.calls || [];
  const cost = calls.reduce((a, c) => a + pricing.estimateCallCost(c.modelId || usage.modelId, c.inputTokens || 0, c.outputTokens || 0), 0)
    || pricing.estimateCallCost(usage.modelId, usage.inputTokens, usage.outputTokens);
  spent += cost;
  return { status: 200, ms: Date.now() - t0, text: ai.normalizeAskFollowUps(result, q.text, []), models: calls.map((c) => c.modelId).filter(Boolean), cost };
}

async function ask(q) {
  const chart = q.chart === 'notime' ? CHART_NO_TIME : CHART;
  if (process.env.PIPELINE) {
    if (spent >= BUDGET) throw new Error('budget reached');
    const r = await viaPipeline(q, chart);
    return finish(q, r.status, r.ms, r.text, { models: r.models, costUsd: Number(r.cost.toFixed(5)) });
  }
  const { system, query } = ai.buildOracleSystemPrompt({
    prompt: q.text, category: q.category || 'Astrology', systemOverride: context(chart, q.lang || 'English', q.category),
    taskType: 'chat', depth: 'standard', followUpContract: true, answerLanguage: q.lang || 'English',
    // EARLIER="text": hand every question an earlier reading, to check the verdict holds.
    earlierReading: process.env.EARLIER ? { atMs: Date.now() - 3 * 86400000, text: process.env.EARLIER } : null,
  });
  const messages = [{ role: 'system', content: system }, { role: 'user', content: query }];
  // The production cap for this question's script (pricing.askMaxOutputTokens), unless overridden.
  const maxTokens = Number(process.env.MAX_TOKENS || pricingLib.askMaxOutputTokens('standard', ai.answerScript(q.lang || 'English', q.text)));
  let r = await post({ model: MODEL, messages, max_tokens: maxTokens, reasoning: { enabled: false } });
  if (r.status === 400) r = await post({ model: MODEL, messages, max_tokens: maxTokens });
  const text = r.data?.choices?.[0]?.message?.content || '';
  return finish(q, r.status, r.ms, text, { costUsd: Number((Number(r.data?.usage?.cost) || 0).toFixed(5)) });
}

function finish(q, status, ms, text, extra) {
  const [visible, metaRaw = ''] = text.split('[[ORBITARA_META]]');
  const answer = visible.replace(/\[\[NEXT\]\]/g, '\n').trim();
  let followUps = [];
  try { followUps = JSON.parse(metaRaw.trim().split('\n').pop()).followUps || []; } catch (_) { /* none */ }
  const plain = answer.replace(/[\u2018\u2019\u02BC]/g, "'");
  const hedges = HEDGES.filter((re) => re.test(plain)).map((re) => plain.match(re)[0]);
  const serverHedges = typeof ai.countHedges === 'function' ? ai.countHedges(answer) : null;
  const lower = answer.toLowerCase();
  const voice = guard.review(visible, { question: q.text, depth: process.env.DEPTH === 'deep' ? 'deep' : 'standard' });
  const want = q.lang || 'English';
  const got = detectLanguage(answer);
  const fuGot = followUps.length ? detectLanguage(followUps.join(' ')) : want;
  return {
    id: q.id, topic: q.topic, question: q.text, status, ms,
    language: { want, answer: got, followUps: fuGot, ok: got === want && fuGot === want },
    ...extra,
    words: voice.words, kind: voice.kind, wordLimit: voice.limit,
    refusals: voice.refusals, softWords: voice.softWords, hedgeStack: voice.hedgeStack, overLength: voice.overLength,
    verdictFirst: /^(?:yes|no|not yet|haan|nahi|abhi nahi|हाँ|नहीं|sí|oui|non|ja|nein|sim|não)\b|^[^.!?।]{1,40}[.!?।]/iu.test(answer),
    hedges, serverHedges, banned: BANNED_LIST.filter((w) => lower.includes(w)),
    followUps, answer,
  };
}

(async () => {
  if (process.env.DUMP) {
    const q = QUESTIONS.find((x) => x.id === process.env.DUMP);
    const built = ai.buildOracleSystemPrompt({ prompt: q.text, category: q.category || 'Astrology', systemOverride: context(q.chart === 'notime' ? CHART_NO_TIME : CHART, q.lang || 'English'), taskType: 'chat', depth: 'standard', followUpContract: true, answerLanguage: q.lang || 'English' });
    console.log(built.system + '\n\n--- USER ---\n' + built.query);
    return;
  }
  const results = [];
  const only = (process.env.ONLY || '').split(',').filter(Boolean);
  for (const q of QUESTIONS.filter((x) => !only.length || only.includes(x.id))) {
    try {
      results.push(await ask(q));
      process.stdout.write('.');
    } catch (e) {
      results.push({ id: q.id, error: e.message });
      process.stdout.write('x');
    }
  }
  // Authenticity checks: every degree an answer cites must be in the supplied chart, and the
  // answer should show the chart being read (an exact detail, a dated look back, a first person line).
  const chartDegrees = new Set([...(CHART + CHART_NO_TIME).matchAll(/(\d{1,2})°/g)].map((m) => m[1]));
  for (const r of results) {
    if (!r.answer) continue;
    const cited = [...r.answer.matchAll(/(\d{1,2})\s?°/g)].map((m) => m[1]);
    r.wrongDegrees = cited.filter((d) => !chartDegrees.has(d));
    r.exactDetail = cited.length > 0 || /Anuradha|Purva Bhadrapada|\b\d+(?:st|nd|rd|th) lord\b/i.test(r.answer);
    r.lookBack = /\b[Ss]ince (?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)\w* 20\d\d|20\d\d se\b/.test(r.answer);
    r.firstPerson = /\bI (?:went|would|looked|notice|see|read|checked)\b|\bI'd\b|\bWhat I\b|\bMujhe\b|\bMaine\b/.test(r.answer);
  }
  const hedged = results.filter((r) => r.hedges && r.hedges.length);
  const summary = {
    label: LABEL, model: MODEL, questions: results.length, spentUsd: Number(spent.toFixed(4)),
    hedgedAnswers: hedged.length, hedgedIds: hedged.map((r) => r.id),
    serverHedgedIds: results.filter((r) => r.serverHedges).map((r) => r.id),
    refusalIds: results.filter((r) => r.refusals && r.refusals.length).map((r) => r.id),
    hedgeStackIds: results.filter((r) => r.hedgeStack).map((r) => `${r.id}:${r.softWords.length}`),
    overLength: results.filter((r) => r.overLength).map((r) => `${r.id}:${r.words}/${r.wordLimit}`),
    noVerdictFirst: results.filter((r) => r.answer && !r.verdictFirst).map((r) => r.id),
    bannedWordAnswers: results.filter((r) => r.banned && r.banned.length).map((r) => `${r.id}:${r.banned.join('/')}`),
    followUpsNot4: results.filter((r) => r.followUps && r.followUps.length !== 4).map((r) => r.id),
    wrongLanguage: results.filter((r) => r.language && !r.language.ok).map((r) => `${r.id}:${r.language.want}->${r.language.answer}/${r.language.followUps}`),
    wrongDegrees: results.filter((r) => r.wrongDegrees && r.wrongDegrees.length).map((r) => `${r.id}:${r.wrongDegrees.join('/')}`),
    exactDetail: `${results.filter((r) => r.exactDetail).length}/${results.length}`,
    lookBack: `${results.filter((r) => r.lookBack).length}/${results.length}`,
    firstPerson: `${results.filter((r) => r.firstPerson).length}/${results.length}`,
    avgWords: Math.round(results.reduce((a, r) => a + (r.words || 0), 0) / Math.max(1, results.length)),
  };
  fs.writeFileSync(OUT, JSON.stringify({ summary, results }, null, 2));
  console.log('\n' + JSON.stringify(summary, null, 2));
})();
