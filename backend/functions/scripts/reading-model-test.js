'use strict';
// Which model writes the palm reading and the paid reports best? Blind test with the live prompts.
// Every reading goes to outside judges without model names. Costs real money: stops at BUDGET_USD.
//
//   OPENROUTER_API_KEY=... node scripts/reading-model-test.js OUT.json [--palm photo.jpg] [--facts year2027=facts.json]
//
// Compatibility always runs, on a made-up couple. A palm photo leaves this computer, so it is only
// sent when you pass one: use your own hand, or one you may share.
const fs = require('fs');
const path = require('path');
const compat = require('../src/services/compatibilityReportService');
const reports = require('../src/services/reportWritingService');
const { normalizePalmReading } = require('../src/services/palmReading');

const KEY = process.env.OPENROUTER_API_KEY;
const OUT = process.argv[2];
if (!KEY || !OUT) throw new Error('Set OPENROUTER_API_KEY and pass a path for the results.');
const BUDGET = Number(process.env.BUDGET_USD) || 2;
const flag = (n) => { const i = process.argv.indexOf(n); return i > 0 ? process.argv[i + 1] : null; };
let spent = 0;

const WRITERS = ['anthropic/claude-sonnet-5.5', 'openai/gpt-6.1-sol', 'anthropic/claude-opus-5.5', 'anthropic/claude-haiku-5.5', 'google/gemini-3.6-flash'];
const PALM = ['openai/gpt-6-luna', 'anthropic/claude-haiku-5.5', 'google/gemini-3.6-flash', 'anthropic/claude-sonnet-5.5', 'openai/gpt-5.4'];
const JUDGES = ['x-ai/grok-4.7', 'qwen/qwen3.8-max-0902', 'moonshotai/kimi-k3'];

async function post(model, messages, max_tokens) {
  if (spent >= BUDGET) throw new Error(`budget of $${BUDGET} reached`);
  const started = Date.now();
  const res = await fetch('https://openrouter.ai/api/v1/chat/completions', {
    method: 'POST',
    headers: { Authorization: `Bearer ${KEY}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({ model, messages, max_tokens, usage: { include: true } }),
    signal: AbortSignal.timeout(150_000),
  });
  const data = await res.json().catch(() => ({}));
  const cost = Number(data?.usage?.cost) || 0;
  spent += cost;
  if (!res.ok) throw new Error(`${model}: ${res.status} ${data?.error?.message || ''}`);
  return { text: data?.choices?.[0]?.message?.content || '', cost, ms: Date.now() - started };
}
const json = (t) => { const m = String(t).match(/\{[\s\S]*\}/); return m ? JSON.parse(m[0]) : null; };
const words = (v) => (typeof v === 'string' ? [v] : v && typeof v === 'object' ? Object.values(v).flatMap(words) : []);

/** The live palm rules, read from app.js so this test can never drift from what readers get. */
function palmSystem() {
  const src = fs.readFileSync(path.join(__dirname, '../src/app.js'), 'utf8');
  const from = src.indexOf("'You write thoughtful, personal palmistry readings");
  if (from < 0) throw new Error('The palm prompt moved in app.js.');
  const list = src.slice(from, src.indexOf('].filter(Boolean)', from));
  const lines = list.split('\n').map((l) => l.trim()).filter((l) => /^'(?:[^'\\]|\\.)*',?$/.test(l));
  if (lines.length < 15) throw new Error('The palm prompt could not be read whole.');
  return lines.map((l) => l.replace(/^'|',?$/g, '').replace(/\\'/g, "'")).join('\n');
}

function jobs() {
  const out = [{
    name: 'compatibility', models: WRITERS, max: 3500,
    messages: [{ role: 'user', content: compat.buildReportPrompt({
      userName: 'Maya', partnerName: 'Tom', userSign: 'Cancer', partnerSign: 'Aquarius', userElement: 'Water', partnerElement: 'Air',
      aspect: '150 degrees', overall: 64, verdict: 'A slow burn', preview: false,
      facets: [{ label: 'Feelings', score: 58, note: 'different speeds' }, { label: 'Talking', score: 71, note: 'curious about each other' }],
    }) }],
    read: (t) => t,
  }];
  const facts = flag('--facts');
  if (facts) {
    const [kind, file] = facts.split('=');
    const f = JSON.parse(fs.readFileSync(file, 'utf8'));
    const part = reports.partsFor(kind, f)[0];
    const p = reports.buildPrompt(kind, f, part);
    out.push({ name: kind, models: WRITERS, max: 5000, messages: [{ role: 'system', content: p.system }, { role: 'user', content: p.user }], read: (t) => words(json(t)).join('\n\n') });
  }
  const photo = flag('--palm');
  if (photo) {
    const image = { type: 'image_url', image_url: { url: `data:image/jpeg;base64,${fs.readFileSync(photo).toString('base64')}` } };
    out.push({
      name: 'palm', models: PALM, max: 2500, image,
      messages: [{ role: 'system', content: palmSystem() }, { role: 'user', content: [{ type: 'text', text: 'Please analyze this palm.' }, image] }],
      read: (t) => { const r = normalizePalmReading(json(t)); if (!r.isValidPalm) throw new Error('not read as a palm'); return [r.heartLine, r.headLine, r.lifeLine, r.mounts].join('\n\n'); },
    });
  }
  return out;
}

const ask = (job, list) => `Judge these ${job.name} readings from a paid astrology app. They are anonymous and in random order. The best one sounds like a warm, honest person talking to one reader, uses simple words and short sentences a 15-year-old follows on the first read, shows up in everyday life, repeats nothing, and invents nothing.

THE TASK THE WRITER WAS GIVEN (the only facts it may use):
${job.messages.map((m) => (typeof m.content === 'string' ? m.content : 'The attached palm photo.')).join('\n\n')}

${list.map(([l, r]) => `--- ${l} ---\n${r.text}`).join('\n\n')}

Score each 1 to 10, strictly: human, readable, true (3 or lower if it invents), reallife, overall. Return ONLY JSON: {"A":{"human":n,"readable":n,"true":n,"reallife":n,"overall":n,"note":"one short sentence"}}`;

(async () => {
  const report = {};
  for (const job of jobs()) {
    const rows = await Promise.all(job.models.map(async (model) => {
      try { const r = await post(model, job.messages, job.max); return { model, cost: r.cost, ms: r.ms, text: job.read(r.text) }; }
      catch (e) { return { model, error: e.message }; }
    }));
    const list = rows.filter((r) => r.text).sort(() => Math.random() - 0.5).map((r, i) => [String.fromCharCode(65 + i), r]);
    for (const j of JUDGES) {
      if (!list.length) break;
      try {
        const prompt = ask(job, list);
        const content = job.image ? [{ type: 'text', text: prompt }, job.image] : prompt;
        const scores = json((await post(j, [{ role: 'user', content }], 2000)).text) || {};
        for (const [l, r] of list) if (scores[l]) (r.scores ||= []).push({ judge: j, ...scores[l] });
      } catch (e) { console.log(`judge ${j}: ${e.message}`); }
    }
    for (const r of rows) {
      const avg = (k) => (r.scores ? +(r.scores.reduce((n, s) => n + (Number(s[k]) || 0), 0) / r.scores.length).toFixed(2) : null);
      Object.assign(r, { human: avg('human'), readable: avg('readable'), truthful: avg('true'), reallife: avg('reallife'), overall: avg('overall') });
    }
    rows.sort((a, b) => (b.overall || 0) - (a.overall || 0));
    report[job.name] = rows;
    console.log(`\n${job.name}`);
    console.table(rows.map(({ model, overall, human, readable, truthful, reallife, cost, ms, error }) => ({ model, overall, human, readable, truthful, reallife, cost, ms, error })));
    fs.writeFileSync(OUT, JSON.stringify(report, null, 2), { mode: 0o600 });
  }
  console.log(`spent $${spent.toFixed(3)}`);
})();
