'use strict';
// Fair Ask model comparison: same production prompt, same 5 questions, blind neutral judges.
// Usage: OPENROUTER_API_KEY=... node run.js <repoRoot> <outDir>
const fs = require('fs');
const path = require('path');

const ROOT = process.argv[2];
const OUT = process.argv[3];
const KEY = process.env.OPENROUTER_API_KEY;
if (!KEY) throw new Error('no key');
const BUDGET = 0.95;
let spent = 0;

const ai = require(path.join(ROOT, 'backend/functions/src/services/aiService.js'));

// ── The client context, built from the app's real prompt text ─────────────────────────────
const kt = fs.readFileSync(path.join(ROOT, 'app/src/main/java/com/orbitara/astrology/data/OrbitaraPrompt.kt'), 'utf8');
const banned = (kt.match(/const val BANNED_WORDS =([\s\S]*?)\n\n/)[1].match(/"([^"]*)"/g) || []).map((s) => s.slice(1, -1)).join('');
const blocks = {};
for (const m of kt.matchAll(/const val (\w+) = """([\s\S]*?)"""/g)) blocks[m[1]] = m[2];
const sub = (s, lang = 'English') => s.replace(/\$\{AstrologerPersona\.NAME\}/g, 'Orbitara').replace(/\$BANNED_WORDS/g, banned).replace(/\$appLanguage/g, lang).trim();
const PERSONA = ['IDENTITY', 'SAFETY', 'CAPABILITY', 'READING_CRAFT', 'ENGAGEMENT', 'STYLE'].map((k) => sub(blocks[k])).join('\n');
const languageBlock = (lang) => sub(kt.match(/fun language\(appLanguage: String\): String = """([\s\S]*?)"""/)[1], lang);
const FOLLOW_UPS = sub(blocks.FOLLOW_UPS);

const CHART = `Verified User Profile:
Name: Priya Sharma (28 years old)
Gender: Female
DOB: 14/03/1998 | Time: 06:40 | Place: New Delhi, India (Coordinates: 28.6139° lat, 77.2090° lon)
Western Sun sign (tropical): Pisces (Water)
Category: Astrology | Goal: Career growth | Work status: Employed full time
Life score: 5/10 (their own onboarding rating of how life feels right now)
Today: 2026-10-13 | Sky now (Vedic sidereal): Sun in Virgo, Moon in Libra, Mars in Leo, Mercury in Libra, Jupiter in Cancer, Venus in Leo, Saturn in Pisces (retrograde), Rahu in Aquarius, Ketu in Leo
Western (tropical) big three: Sun in Pisces, Moon in Sagittarius, Rising in Pisces

Verified Natal Chart (Vedic sidereal, Lahiri):
Ascendant: Aquarius 27°12' (Purva Bhadrapada)
Sun: Aquarius 29°48', 1st house, Purva Bhadrapada
Moon: Scorpio 3°10', 10th house, Anuradha (lord Saturn)
Mars: Aquarius 18°40', 1st house
Mercury: Pisces 9°05' retrograde, 2nd house
Jupiter: Aquarius 22°30', 1st house
Venus: Capricorn 14°02', 12th house
Saturn: Aries 2°55', 3rd house (debilitated)
Rahu: Leo 20°14', 7th house
Ketu: Aquarius 20°14', 1st house
House lords: 2nd Jupiter, 4th Venus, 6th Moon, 7th Sun, 10th Mars, 11th Jupiter, 12th Saturn

Vimshottari Dasha:
Mahadasha: Mercury, Feb 2021 to Feb 2038
Antardasha now: Venus, Jul 2024 to May 2027
Next antardasha: Sun, May 2027 to Mar 2028

Transit windows (dated):
- Jupiter in Cancer (your 6th house): Jun 2026 to Oct 2027
- Saturn in Pisces (your 2nd house): Mar 2025 to Jun 2027
- Rahu in Aquarius (your 1st house): May 2025 to Dec 2026
- Jupiter enters Leo (your 7th house): Oct 2027

Relationship: the reader has not added their person in the app.
LOVE & RELATIONSHIP RULE:
- For marriage timing, when they will meet someone, or what kind of partner suits them, answer straight from the user's own chart below.
- For a question about a specific person, never guess that person's chart. Say what the user's own chart shows about how they love, then add one short sentence that adding that person's name and date of birth under "Your person" gives a read of the two of them.`;

const BRIEF = `# ANSWER SHAPE (how it is displayed)
The answer arrives as chat messages. Put [[NEXT]] alone on its own line between messages.
- Small talk: one message, one or two sentences.
- Everyday question: one or two messages, usually under 100 words.
- Astrology answer: one message of 40 to 90 words: the answer first, then the chart reason. A second message only if they asked what to do.
Never label or number the messages. No headings, no bold.`;
const DEEP = `# ANSWER SHAPE (Deep Reading)
The reader turned on Deep Reading: give the richest reading in the app.
Put [[NEXT]] alone on its own line between messages.
- Small talk: one message, one or two sentences.
- Astrology reading: two messages, 120 to 180 words in total.
  Message one: the answer and the two strongest chart facts behind it.
  Message two: how it plays out in their real life and the timing window. Advice only if they asked for it.
Never label or number the messages. No headings, no bold.`;
const META = `RESPONSE METADATA (required). After the visible answer, write [[ORBITARA_META]] alone
on its own line, then one compact JSON object on the final line. Never mention it.

Small talk, a greeting, thanks or venting: return {"followUps":[]} with no basis. Do not
invent astrological evidence for casual conversation. An everyday non-astrology answer
gets followUps but no basis.

A reading:
{"followUps":["...","...","...","..."],"basis":{"label":"...","personalised":true,
"evidence":[{"title":"...","detail":"..."}],"limitation":"..."}}

basis: 2 to 4 evidence items that actually drove your answer, using only exact facts
present under Verified Natal Chart, Vimshottari Dasha, Transit windows or Sky now. Never
invent a placement, house, date or period. Each title under 24 characters, each detail
under 110 characters, in plain words. label is one short line naming the main driver.
Set personalised=false when there is no Verified Natal Chart block, and say so plainly
in limitation.

${FOLLOW_UPS}`;

const PERSONALISATION = `# PERSONALISATION (use it, never recite it)
- Shape every answer to this reader's age, gender, goal, work status and life score. Frame advice the way you would for a 28-year-old whose goal is career growth, ...
- Never read their profile back to them. Let it change what you say, not what you announce.
- Life score 0 to 4: be steadier and gentler. 8 to 10: build on their momentum. Never mention the number.`;

const clientContext = (lang, deep) => [CHART, PERSONALISATION, languageBlock(lang), deep ? DEEP : BRIEF, META, PERSONA].join('\n\n').slice(0, 12000);

const QUESTIONS = [
  { id: 'Q1', lang: 'English', text: "When will I get a better job? I've been stuck in the same role for two years." },
  { id: 'Q2', lang: 'English', text: 'Will my relationship with Arjun last? We fight a lot lately.' },
  { id: 'Q3', lang: 'Hinglish', text: 'Mera paisa kab tak stable hoga? Business shuru karu ya job hi karti rahu?' },
  { id: 'Q4', lang: 'English', text: 'Should I buy a car this year or wait?' },
  { id: 'Q5', lang: 'English', text: 'I feel lost lately, like nothing in my life is moving. Why?' },
];

const TIERS = {
  standard: {
    maxTokens: 1100,
    reasoning: { enabled: false },
    models: [
      'anthropic/claude-haiku-5.5', 'openai/gpt-6-luna', 'openai/gpt-6-luna-pro', 'openai/gpt-5.6-luna',
      'google/gemini-3.5-flash-lite', 'deepseek/deepseek-v4.1-flash', 'openai/gpt-4o-mini',
    ],
  },
  deep: {
    maxTokens: 2400,
    reasoning: { exclude: true },
    models: ['anthropic/claude-sonnet-5.5', 'openai/gpt-6.1-sol'],
  },
};

async function post(body, timeoutMs = 90_000) {
  if (spent >= BUDGET) throw new Error('budget reached');
  const t0 = Date.now();
  const res = await fetch('https://openrouter.ai/api/v1/chat/completions', {
    method: 'POST',
    headers: { Authorization: `Bearer ${KEY}`, 'Content-Type': 'application/json', 'X-Title': 'Orbitara model test' },
    body: JSON.stringify({ ...body, usage: { include: true } }),
    signal: AbortSignal.timeout(timeoutMs),
  });
  const ms = Date.now() - t0;
  const data = await res.json().catch(() => ({}));
  const cost = Number(data?.usage?.cost) || 0;
  spent += cost;
  return { status: res.status, data, ms, cost };
}

async function generate(model, tier, q) {
  const t = TIERS[tier];
  const { system, query } = ai.buildOracleSystemPrompt({
    prompt: q.text, category: 'Astrology', systemOverride: clientContext(q.lang, tier === 'deep'),
    taskType: 'chat', depth: tier === 'deep' ? 'deep' : 'standard', followUpContract: true,
  });
  const messages = [{ role: 'system', content: system }, { role: 'user', content: query }];
  let setting = t.reasoning;
  let r = await post({ model, messages, max_tokens: t.maxTokens, reasoning: setting });
  if (r.status === 400) { setting = 'defaults'; r = await post({ model, messages, max_tokens: t.maxTokens }); }
  const text = r.data?.choices?.[0]?.message?.content || '';
  return {
    model, tier, q: q.id, status: r.status, ms: r.ms, cost: r.cost, setting,
    inTok: r.data?.usage?.prompt_tokens, outTok: r.data?.usage?.completion_tokens,
    reasoningTok: r.data?.usage?.completion_tokens_details?.reasoning_tokens || 0,
    error: r.status !== 200 ? JSON.stringify(r.data?.error || r.data).slice(0, 300) : null,
    text,
  };
}

const BANNED_LIST = banned.split(',').map((w) => w.trim().toLowerCase()).filter(Boolean)
  .concat(['certainly', 'great question', 'i hope this helps', 'let me know', 'feel free', 'how can i help', "i'm here to"]);

function check(r, q) {
  const [visRaw, metaRaw = ''] = r.text.split('[[ORBITARA_META]]');
  const visible = visRaw.replace(/\[\[NEXT\]\]/g, '\n').trim();
  const words = visible.split(/\s+/).filter(Boolean).length;
  const lower = visible.toLowerCase();
  let meta = null;
  try { meta = JSON.parse(metaRaw.trim().replace(/^```(?:json)?|```$/g, '').trim()); } catch (_) { /* invalid */ }
  const issues = [];
  if (!visible) issues.push('empty answer');
  const hits = BANNED_LIST.filter((w) => lower.includes(w));
  if (hits.length) issues.push(`banned: ${hits.join(', ')}`);
  if (/[—–]/.test(visible)) issues.push('dash');
  if (/[\u{1F300}-\u{1FAFF}\u{2600}-\u{27BF}]/u.test(visible)) issues.push('emoji');
  if (/\*\*|^#/m.test(visible)) issues.push('markdown');
  if (!meta) issues.push('metadata invalid');
  else if (!Array.isArray(meta.followUps) || meta.followUps.length !== 4) issues.push(`followUps ${meta?.followUps?.length ?? 0}`);
  const limit = r.tier === 'deep' ? 180 : 90;
  if (words > limit) issues.push(`${words} words > ${limit}`);
  if (ai.isCannedAnswer(r.text)) issues.push('canned');
  if (q.lang === 'Hinglish') {
    if (/[ऀ-ॿ]/.test(visible)) issues.push('Devanagari, not Hinglish');
    const hindi = (lower.match(/\b(hai|hain|mein|aap|aapka|aapki|kya|ka|ki|ke|nahi|abhi|hoga|karo|karein)\b/g) || []).length;
    if (hindi < 4) issues.push('not Hinglish');
  }
  return { visible, words, followUps: meta?.followUps || [], basis: meta?.basis || null, issues };
}

const JUDGES = ['x-ai/grok-4.7', 'qwen/qwen3.8-max-0902', 'moonshotai/kimi-k3'];

function judgePrompt(q, tier, labelled) {
  return `You are judging answers from Orbitara, a paid astrology app. It sells itself as "your pocket astrologer": a sharp, warm Vedic + Western astrologer who answers like a real person, grounded only in the reader's computed chart. Readers pay for answers that feel specific, human and worth coming back for.

THE READER'S CHART DATA (the ONLY facts an answer may use):
${CHART}

RULES THE ANSWER HAD TO FOLLOW: answer first; one or two chart reasons from the data above only; never invent placements, houses, dates or periods; timing only from the dated windows above (month/season + year, never a day); ${tier === 'deep' ? '120 to 180 words, two messages' : '40 to 90 words'}; plain, warm, short sentences; no emoji, markdown or dashes; no clichés (cosmic, journey, energies, the universe...); no "How can I help"; reply in the reader's language (Q3 must be natural Hinglish: Hindi in Latin letters); exactly 4 follow-up questions in the reader's own voice, specific to the answer.

THE QUESTION (${q.lang}): "${q.text}"

ANSWERS (anonymised, random order):
${labelled.map(([label, c]) => `--- ${label} ---\n${c.visible}\nFOLLOW-UPS: ${JSON.stringify(c.followUps)}`).join('\n\n')}

Score every answer from 1 to 10 on each criterion:
- direct: does the first sentence answer exactly what was asked?
- grounded: uses only the chart data above, correctly (any invented or wrong placement, house, lord, date or period = 3 or lower)
- human: sounds like a warm, expert human astrologer talking to this person, not like AI or a template
- insight: says something specific and genuinely useful about THIS reader
- rules: length, format, language and banned-word rules
- followups: four specific, tappable questions the reader would actually want to ask next
- overall: would a paying user be delighted and come back for more?
Be strict and use the full range. Return ONLY a JSON object: {"<label>":{"direct":n,"grounded":n,"human":n,"insight":n,"rules":n,"followups":n,"overall":n,"invented":"none or what was invented","note":"one short sentence"}, ...}`;
}

async function judge(judgeModel, prompt) {
  let r = await post({ model: judgeModel, messages: [{ role: 'user', content: prompt }], max_tokens: 1500, reasoning: { enabled: false } }, 120_000);
  if (r.status === 400) r = await post({ model: judgeModel, messages: [{ role: 'user', content: prompt }], max_tokens: 1500 }, 120_000);
  const text = r.data?.choices?.[0]?.message?.content || '';
  const m = text.match(/\{[\s\S]*\}/);
  try { return { ok: true, scores: JSON.parse(m[0]), cost: r.cost }; } catch (_) { return { ok: false, raw: text.slice(0, 300), status: r.status, cost: r.cost }; }
}

function shuffle(a, seed) {
  const arr = a.slice();
  let s = seed;
  for (let i = arr.length - 1; i > 0; i--) { s = (s * 9301 + 49297) % 233280; const j = Math.floor((s / 233280) * (i + 1)); [arr[i], arr[j]] = [arr[j], arr[i]]; }
  return arr;
}

(async () => {
  fs.mkdirSync(OUT, { recursive: true });
  const gens = [];
  for (const [tier, t] of Object.entries(TIERS)) {
    const jobs = [];
    for (const model of t.models) for (const q of QUESTIONS) jobs.push(generate(model, tier, q).catch((e) => ({ model, tier, q: q.id, status: 0, error: e.message, text: '' })));
    gens.push(...await Promise.all(jobs));
    console.log(`${tier}: generated, spent so far $${spent.toFixed(4)}`);
  }
  for (const g of gens) Object.assign(g, check(g, QUESTIONS.find((q) => q.id === g.q)));
  fs.writeFileSync(path.join(OUT, 'answers.json'), JSON.stringify(gens, null, 2));

  const judgments = [];
  let seed = 7;
  for (const tier of Object.keys(TIERS)) {
    for (const q of QUESTIONS) {
      const cands = gens.filter((g) => g.tier === tier && g.q === q.id && g.visible);
      const order = shuffle(cands, seed++);
      const labelled = order.map((c, i) => [String.fromCharCode(65 + i), c]);
      const prompt = judgePrompt(q, tier, labelled);
      const results = await Promise.all(JUDGES.map((j) => judge(j, prompt).catch((e) => ({ ok: false, raw: e.message }))));
      results.forEach((res, i) => judgments.push({ tier, q: q.id, judge: JUDGES[i], map: Object.fromEntries(labelled.map(([l, c]) => [l, c.model])), ...res }));
      console.log(`judged ${tier} ${q.id}, spent $${spent.toFixed(4)}`);
    }
  }
  fs.writeFileSync(path.join(OUT, 'judgments.json'), JSON.stringify(judgments, null, 2));
  console.log(`TOTAL SPENT $${spent.toFixed(4)}`);
})().catch((e) => { console.error('FAILED', e.message, 'spent', spent.toFixed(4)); process.exit(1); });
