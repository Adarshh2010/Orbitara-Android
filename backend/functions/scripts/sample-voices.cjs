// Writes sample Ask answers and a daily horoscope from each of the three models, using the real
// production prompts (aiService.buildOracleSystemPrompt, dailyHoroscope.buildPrompt), so the
// owner can read and compare them. Costs about $0.20. The key comes from the environment only:
//
//   cd backend/functions
//   OPENROUTER_API_KEY="$(firebase functions:secrets:access OPENROUTER_API_KEY)" node scripts/sample-voices.cjs
//
// Output: ~/Downloads/Orbitara samples.md
const fs = require('fs');
const os = require('os');
const path = require('path');
const ai = require('../src/services/aiService');
const pricing = require('../src/pricing');
const horo = require('../dailyHoroscope');

const KEY = process.env.OPENROUTER_API_KEY;
if (!KEY) { console.error('Set OPENROUTER_API_KEY first (see the top of this file).'); process.exit(1); }

const MODELS = [
  ['Claude Sonnet 5.5 (love, heartbreak, feelings, Deep Readings)', pricing.ASK_HEART_MODEL],
  ['Gemini 3.6 Flash (timing, career, money)', pricing.ASK_TIMING_MODEL],
  ['Gemini 3.5 Flash Lite (quick questions)', pricing.ASK_QUICK_MODEL],
];

// A fictional reader, in the shape the app sends as context.
const CHART = `Reader: Asha, 29, woman. Born 8 March 1996, 06:40, Mumbai.
Western (tropical): Sun Pisces, Moon Scorpio, Rising Pisces, Venus Aries, Mars Aquarius, Saturn Pisces in the 1st house.
Vedic (sidereal): Lagna Aquarius, Moon Libra in the 9th, Sun Aquarius in the 1st, Venus Pisces (exalted) in the 2nd, Jupiter Sagittarius in the 11th, Saturn Pisces in the 2nd.
Running period: Rahu mahadasha, Venus antardasha until September 2027, then Sun antardasha.
Sky now (November 2026): Saturn in Aries; Jupiter in Leo, her 6th (Western); Jupiter enters Virgo, her 7th, in July 2027.
Life rating: 4 of 10 ("Outgrown the life"). Main interest: Love.`;

const QUESTIONS = [
  ['Will my ex come back to me?', 'English'],
  ['When will I get a new job?', 'English'],
  ["What's my lucky colour today?", 'English'],
  ['Job chhodun ya abhi ruk jaun?', 'Hinglish'],
];

// Same sampling the backend sends (aiService.openRouterSampling).
const sampling = (m) => (/claude-sonnet|gemini-3\.6/.test(m) ? { reasoning: { effort: 'low', exclude: true } } : { temperature: 0.7 });

async function call(model, system, user, maxTokens) {
  const t0 = Date.now();
  const res = await fetch('https://openrouter.ai/api/v1/chat/completions', {
    method: 'POST',
    headers: { Authorization: `Bearer ${KEY}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ model, max_tokens: maxTokens, ...sampling(model), messages: [{ role: 'system', content: system }, { role: 'user', content: user }] }),
  });
  const j = await res.json().catch(() => ({}));
  if (!res.ok) return { text: `ERROR ${res.status}: ${JSON.stringify(j).slice(0, 300)}`, cost: 0, secs: 0 };
  const u = j.usage || {};
  return {
    text: (j.choices?.[0]?.message?.content || '').split('[[ORBITARA_META]]')[0].trim(),
    cost: pricing.estimateCallCost(model, u.prompt_tokens || 0, u.completion_tokens || 0),
    secs: (Date.now() - t0) / 1000,
  };
}

(async () => {
  let total = 0;
  const out = ['# Orbitara samples', '', `Written ${new Date().toISOString().slice(0, 16).replace('T', ' ')} UTC with the live prompts. Reader: a fictional 29-year-old Pisces.`, ''];
  out.push('## Ask', '');
  for (const [q, language] of QUESTIONS) {
    out.push(`### "${q}"`, '');
    const { system, query } = ai.buildOracleSystemPrompt({ prompt: q, systemOverride: CHART, answerLanguage: language, followUpContract: true });
    const routed = ai.routeAskModel(q, 'standard', false);
    for (const [name, model] of MODELS) {
      const r = await call(model, system, query, 2400);
      total += r.cost;
      out.push(`**${name}**${model === routed ? ' ← the app picks this one' : ''}  `, `_${r.secs.toFixed(1)} s, ${r.text.split(/\s+/).length} words, $${r.cost.toFixed(4)}_`, '', r.text, '');
      console.log(`ask  ${model}  ${q}`);
    }
  }
  const date = new Date().toISOString().slice(0, 10);
  const planets = horo.toWestern(horo.calculateSiderealPlanets(date), date);
  const { prompt, systemOverride } = horo.buildPrompt('libra', date, planets, '', null);
  const { system, query } = ai.buildOracleSystemPrompt({ prompt, systemOverride, taskType: 'horoscope' });
  out.push(`## Daily horoscope: Libra, ${date}`, '', 'The app now uses Sonnet 5.5 for this.', '');
  for (const [name, model] of MODELS) {
    const r = await call(model, system, query, pricing.MAX_OUTPUT_TOKENS.horoscope);
    total += r.cost;
    let body = r.text;
    try {
      const g = horo.parseGenerated(r.text);
      body = [`**${g.headline || ''}**`, '', g.text, '', `Why: ${g.why || ''}`, `Do today: ${g.todo || ''}`, `Keep close: ${(g.embrace || []).join(', ')} · Let go: ${(g.release || []).join(', ')}`].join('\n');
    } catch { /* show the raw reply */ }
    out.push(`**${name.split(' (')[0]}**  `, `_${r.secs.toFixed(1)} s, $${r.cost.toFixed(4)}_`, '', body, '');
    console.log(`horoscope  ${model}`);
  }
  out.push('', `Total cost: $${total.toFixed(3)}`);
  const file = path.join(os.homedir(), 'Downloads', 'Orbitara samples.md');
  fs.writeFileSync(file, out.join('\n'));
  console.log(`\nSaved to ${file}  (total $${total.toFixed(3)})`);
})();
