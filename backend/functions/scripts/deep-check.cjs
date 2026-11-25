// Runs Deep Readings through the real Ask pipeline (aiService.generateOracleResponse: routing,
// the backup timer, the answer guard and the length fit) and shows which model answered, how
// long it took and the text. Firestore-backed telemetry is stubbed out. About $0.15.
//
//   cd backend/functions
//   OPENROUTER_API_KEY="$(firebase functions:secrets:access OPENROUTER_API_KEY)" node scripts/deep-check.cjs
//
// Output: ~/Downloads/Orbitara deep check.md
const fs = require('fs');
const os = require('os');
const path = require('path');
require('../src/telemetry/aiRecorder').recordAiCall = () => {};
require('../src/services/reportJobService').checkControl = async () => {};
const ai = require('../src/services/aiService');

if (!process.env.OPENROUTER_API_KEY) { console.error('Set OPENROUTER_API_KEY first (see the top of this file).'); process.exit(1); }

const CHART = `Reader: Asha, 29, woman. Born 8 March 1996, 06:40, Mumbai.
Western (tropical): Sun Pisces, Moon Scorpio, Rising Pisces, Venus Aries, Mars Aquarius, Saturn Pisces in the 1st house.
Vedic (sidereal): Lagna Aquarius, Moon Libra in the 9th, Sun Aquarius in the 1st, Venus Pisces (exalted) in the 2nd, Jupiter Sagittarius in the 11th, Saturn Pisces in the 2nd.
Running period: Rahu mahadasha, Venus antardasha until September 2027, then Sun antardasha.
Sky now (November 2026): Saturn in Aries; Jupiter in Leo, her 6th (Western); Jupiter enters Virgo, her 7th, in July 2027.
Life rating: 4 of 10. Main interest: Love.`;

const CASES = [
  ['Bought question', false, 'Will I get married in the next two years?', 'English'],
  ['Bought question', false, 'Mera career kis direction mein jaayega?', 'Hinglish'],
  ['Pro', true, 'Will I get married in the next two years?', 'English'],
  ['Pro', true, 'Mera career kis direction mein jaayega?', 'Hinglish'],
];

// Log every model request and when its reply arrived, without touching the pipeline.
const realFetch = global.fetch;
let log = [];
global.fetch = async (url, init) => {
  const t0 = Date.now();
  let model = '?';
  try { model = JSON.parse(init.body).model; } catch { /* not a model call */ }
  log.push({ model, event: 'asked', at: t0 });
  const res = await realFetch(url, init);
  log.push({ model, event: `replied ${res.status}`, at: Date.now() });
  return res;
};

(async () => {
  const out = ['# Deep Reading check', '', `Run ${new Date().toISOString().slice(0, 16).replace('T', ' ')} UTC through generateOracleResponse.`, ''];
  for (const [who, isPremium, q, language] of CASES) {
    log = [];
    const t0 = Date.now();
    let text;
    try {
      text = await ai.generateOracleResponse({ prompt: q, isPremium, taskType: 'chat', depth: 'deep', systemOverride: CHART, answerLanguage: language, followUpContract: true });
    } catch (e) { text = `FAILED: ${e.message}`; }
    const secs = ((Date.now() - t0) / 1000).toFixed(1);
    const visible = String(text).split('[[ORBITARA_META]]')[0].trim();
    const timeline = log.map((l) => `${((l.at - t0) / 1000).toFixed(1)} s ${l.model} ${l.event}`).join('; ');
    out.push(`## ${who}: "${q}"`, '', `_${secs} s total, ${visible.split(/\s+/).length} words_  `, `_${timeline}_`, '', visible, '');
    console.log(`${who} | ${q} | ${secs}s | ${timeline}`);
  }
  const file = path.join(os.homedir(), 'Downloads', 'Orbitara deep check.md');
  fs.writeFileSync(file, out.join('\n'));
  console.log(`\nSaved to ${file}`);
  process.exit(0);
})();
