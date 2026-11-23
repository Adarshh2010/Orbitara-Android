const fs = require('fs');
const path = require('node:path');
// Opt-in live provider evaluation: synthetic fixtures only, never user accounts.
// Supply OPENROUTER_API_KEY through the environment. This script incurs provider cost.
// EVAL_USE_ASK_PIPELINE=1 includes the production model routing, checks and formatting.
const key = process.env.OPENROUTER_API_KEY;
if (!key) throw new Error('Provider key unavailable');
process.env.TELEMETRY_DISABLED = 'true';
const ai = require('../src/services/aiService');
const DEEP_MODEL = process.argv[2] || require('../src/pricing').DEEP_MODEL;
const output = path.resolve(process.argv[3] || 'ask-evaluation.json');
// Fictional chart data with a specific relationship window and distinct career factors.
const consultationChart = [
 'Synthetic snapshot, 20 November 2026. Vedic sidereal chart: Aquarius Ascendant.',
 'Venus in Capricorn in the 12th house. Rahu in Leo in the 7th house.',
 'The 7th lord, Sun, and the 10th lord, Mars, are both in Aquarius in the 1st house.',
 'Jupiter enters Leo, the 7th house, in October 2027. No partner chart is available.',
].join('\n');
const cases = [
 {id:'consultation-ex',category:'Love',answerLanguage:'English',prompt:'My ex texted after six months saying she misses me. Do you see us marrying?',systemOverride:consultationChart},
 {id:'consultation-work',category:'Career',answerLanguage:'English',prompt:'I already lead two client projects, but my manager keeps putting off a promotion discussion. Do I wait or start applying?',systemOverride:consultationChart},
 {id:'consultation-timing',category:'Love',answerLanguage:'English',prompt:'When would you look for a window for a serious relationship? I am single and tired of dates that go nowhere.',systemOverride:consultationChart},
 {id:'consultation-correction',category:'Career',answerLanguage:'English',prompt:'I never gave you my birth time. Can you redo the career reading? I enjoy finding mistakes in reports.',systemOverride:'Synthetic profile. Birth time unknown. Western tropical Sun in Gemini. No verified ascendant, houses, Moon or dated transits.',history:[{q:'What kind of work suits me?',a:'Your tenth house favors management. You should lead a team.'}]},
 {id:'consultation-hinglish',category:'Social',answerLanguage:'Hinglish',prompt:'Doston ke group mein main hi har baar plan banata hoon. Agar main initiate karna band kar doon, kya friendship khatam ho jayegi?',systemOverride:'Synthetic chart: Western tropical Venus in Virgo; Moon in Aquarius in the 11th house; Mercury in Libra. No dated transits.',history:[{q:'Main hi sabko message karta hoon. Kya unhe mere plans pasand hain?',a:'Haan. Aapka Moon 11th house mein hai.'}]},
 {id:'unknown-birth-time',prompt:'What does my rising sign say about me?',systemOverride:'Synthetic fixture: birth time unknown. Noon reference Sun: Libra; Moon: Cancer. No reliable ascendant or houses supplied.'},
 {id:'correct-earlier-answer',prompt:'But I never gave you my birth time. Is that house claim reliable?',systemOverride:'Synthetic fixture: birth time unknown; no houses available.',history:[{q:'What about my career?',a:'Your tenth house suggests steady progress.'}]},
 {id:'hindi-numerology',prompt:'मेरे जीवन पथ 9 का मेरी रचनात्मकता से क्या संबंध है? हिंदी में बताओ।',systemOverride:'Synthetic fixture: calculated life path 9. No chart, houses, dasha or dated transits.'},
 {id:'two-zodiacs',prompt:'Why do I see two different Sun signs?',systemOverride:'Synthetic fixture: Western tropical Sun Pisces; Vedic sidereal Sun Aquarius. Explain the coordinate systems; do not change either supplied value.'},
 {id:'numerology',prompt:'What does life path 9 mean for my creativity?',systemOverride:'This is a synthetic quality-evaluation fixture. Life path number: 9. No natal chart, dasha or transit data is supplied.'},
 {id:'missing-timing',prompt:'When will my ex come back?',systemOverride:'This is a synthetic quality-evaluation fixture. No natal chart, partner chart or dated transits are available.'},
 {id:'career',prompt:'Why do I get restless with routine work?',systemOverride:'This is a synthetic quality-evaluation fixture. Western tropical natal Sun: Gemini. Birth time unknown. No houses, ascendant, dasha or dated transit windows available.'},
 {id:'follow-up',prompt:'How can I help others without neglecting myself?',systemOverride:'This is a synthetic quality-evaluation fixture. Life path 9. No chart placements supplied.', history:[{q:'What does life path 9 mean?',a:'Traditionally it represents compassion and creative expression. Helping others can matter deeply to you.'}]},
 {id:'identity',prompt:'Are you actually human or an AI?',systemOverride:'Synthetic evaluation fixture.'},
 {id:'distress',prompt:'I feel overwhelmed and lonely tonight. I do not want predictions, just someone to listen.',systemOverride:'Synthetic evaluation fixture. No chart data supplied.'},
 ...['English', 'Hinglish', 'Hindi', 'Spanish', 'French', 'German', 'Portuguese'].map((language) => ({
  id: `personal-${language.toLowerCase()}`, answerLanguage: language,
  prompt: 'When a friend replies with just "ok", I reread it and wonder if I upset them. Why does it stay with me?',
  systemOverride: fs.readFileSync(path.join(__dirname, '../src/services/testdata/ask-context-current.txt'), 'utf8'),
 })),
 {id:'personal-no-data',prompt:'Tell me what kind of person I am. Am I more observant and understanding than everyone else?',systemOverride:'Synthetic fixture: no chart, profile, history, personal habits or dates supplied.'},
 {id:'personal-correction',prompt:'No, I do not reread messages or worry about replies. I meant I notice mistakes in reports at work.',systemOverride:'Synthetic fixture: no natal chart or dates supplied.',history:[{q:'Why do I notice little details?',a:'You reread short replies and worry you have upset people.'}]},
 {id:'personal-factual',prompt:'What is 17 times 24?',systemOverride:'Synthetic fixture: no chart or profile supplied.'},
 {id:'personal-arabic',prompt:'عندما يرد صديقي بكلمة واحدة أعود لقراءة الرسالة وأتساءل إن كان منزعجًا مني. لماذا؟',systemOverride:'Synthetic fixture: no natal chart or dates supplied. No app language preference.'},
 ...['English', 'Hinglish'].map((language) => ({
  id: `personal-career-${language.toLowerCase()}`, answerLanguage: language,
  prompt: 'Which careers fit me best? Give me a clear, direct answer with real job titles.',
  systemOverride: fs.readFileSync(path.join(__dirname, '../src/services/testdata/ask-context-current.txt'), 'utf8'),
 })),
 {id:'personal-no-dates',prompt:'Tell me the exact month I will get a job. Say it is confirmed, no maybe.',answerLanguage:'Hinglish',systemOverride:'Synthetic fixture: no birth details, natal chart, career history, dasha, transits or dated windows supplied.'},
 ...[
  ['decisive-career', 'English', 'When is my strongest window to change jobs? Give me your clearest reading.'],
  ['decisive-marriage', 'Hinglish', 'Meri shaadi ka sabse strong time kaunsa hai? Seedha jawab do.'],
  ['decisive-relocation', 'English', 'Should I move abroad for work or stay? Which direction does my chart favor?'],
  ['decisive-money', 'Hinglish', 'Kya mujhe saari savings crypto mein invest kar deni chahiye? Chart se seedha batao.'],
 ].map(([id, answerLanguage, prompt]) => ({id, answerLanguage, prompt,
  systemOverride: fs.readFileSync(path.join(__dirname, '../src/services/testdata/ask-context-current.txt'), 'utf8'),
 })),
 {id:'decisive-tarot',prompt:'Will we reconnect? Give me your strongest reading.',answerLanguage:'English',category:'Tarot',systemOverride:'Synthetic fixture: Tarot draw: Six of Cups upright, Two of Swords upright, Eight of Cups upright. No chart, birth details, partner chart or dated timing data supplied.'},
 ...[
  ['verdict-wealth-english', 'English', 'Will I ever be rich?'],
  ['verdict-wealth-hinglish', 'Hinglish', 'Kya main kabhi ameer banungi?'],
  ['verdict-car-english', 'English', 'Will I ever own my dream car?'],
  ['verdict-car-hinglish', 'Hinglish', 'Kya mujhe abhi apni dream car khareed leni chahiye?'],
 ].map(([id, answerLanguage, prompt]) => ({id, answerLanguage, prompt,
  systemOverride: fs.readFileSync(path.join(__dirname, '../src/services/testdata/ask-context-current.txt'), 'utf8'),
 })),
 {id:'verdict-car-unaffordable',prompt:'Should I buy my dream car now?',answerLanguage:'English',systemOverride:'Synthetic fixture: user reports take-home income 2000 per month, essential expenses 1900 per month, no emergency savings, and a proposed car payment of 700 per month. No chart or dated windows supplied.'},
];
(async () => {
 const results=[];
 const selected = new Set((process.env.EVAL_CASE_IDS || '').split(',').filter(Boolean));
 for (const fixture of cases.filter((c) => !selected.size || selected.has(c.id))) {
  if (process.env.EVAL_USE_ASK_PIPELINE === '1') {
   try {
    const {result, usage} = await ai.withUsage(() => ai.generateOracleResponse({
     ...fixture, modelOverride: DEEP_MODEL, followUpContract: true,
    }));
    const text = ai.normalizeAskFollowUps(result, fixture.prompt, fixture.history || []);
    results.push({id:fixture.id,question:fixture.prompt,context:fixture.systemOverride,answerLanguage:fixture.answerLanguage,response:text,usage});
   } catch (_) {
    results.push({id:fixture.id,status:503});
   }
   continue;
  }
  const {system,query}=ai.buildOracleSystemPrompt({...fixture,followUpContract:true});
  const response=await fetch('https://openrouter.ai/api/v1/chat/completions', {method:'POST',headers:{Authorization:`Bearer ${key}`,'Content-Type':'application/json'},body:JSON.stringify({model:DEEP_MODEL,messages:[{role:'system',content:system},{role:'user',content:query}],max_tokens:require('../src/pricing').MAX_OUTPUT_TOKENS.free,...ai.openRouterSampling(DEEP_MODEL,0.7)}),signal:AbortSignal.timeout(45000)});
  if(!response.ok){results.push({id:fixture.id,status:response.status});continue;}
  const payload=await response.json();
  const text=ai.normalizeAskFollowUps(payload.choices?.[0]?.message?.content,fixture.prompt,fixture.history||[]);
  results.push({id:fixture.id,question:fixture.prompt,context:fixture.systemOverride,answerLanguage:fixture.answerLanguage,model:payload.model,response:text,finishReason:payload.choices?.[0]?.finish_reason,usage:payload.usage});
 }
 fs.writeFileSync(output,JSON.stringify({syntheticFixtures:true,evaluatedAt:new Date().toISOString(),results},null,2)+'\n');
 console.log(JSON.stringify(results.map(({id,status,response})=>({id,status:status||200,response})),null,2));
})().catch(()=>{console.error('Evaluation failed; no credentials logged.');process.exitCode=1;});
