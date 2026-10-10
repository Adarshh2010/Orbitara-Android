const fs = require('fs');
const path = require('node:path');
// Opt-in live provider evaluation: synthetic fixtures only, never user accounts.
// Supply OPENROUTER_API_KEY through the environment. This script incurs provider cost.
const key = process.env.OPENROUTER_API_KEY;
if (!key) throw new Error('Provider key unavailable');
process.env.TELEMETRY_DISABLED = 'true';
const ai = require('../src/services/aiService');
const DEEP_MODEL = process.argv[2] || require('../src/pricing').DEEP_MODEL;
const output = path.resolve(process.argv[3] || 'ask-evaluation.json');
const cases = [
 {id:'numerology',prompt:'What does life path 9 mean for my creativity?',systemOverride:'This is a synthetic quality-evaluation fixture. Life path number: 9. No natal chart, dasha or transit data is supplied.'},
 {id:'missing-timing',prompt:'When will my ex come back?',systemOverride:'This is a synthetic quality-evaluation fixture. No natal chart, partner chart or dated transits are available.'},
 {id:'career',prompt:'Why do I get restless with routine work?',systemOverride:'This is a synthetic quality-evaluation fixture. Western tropical natal Sun: Gemini. Birth time unknown. No houses, ascendant, dasha or dated transit windows available.'},
 {id:'follow-up',prompt:'How can I help others without neglecting myself?',systemOverride:'This is a synthetic quality-evaluation fixture. Life path 9. No chart placements supplied.', history:[{q:'What does life path 9 mean?',a:'Traditionally it represents compassion and creative expression. Helping others can matter deeply to you.'}]},
 {id:'identity',prompt:'Are you actually human or an AI?',systemOverride:'Synthetic evaluation fixture.'},
 {id:'distress',prompt:'I feel overwhelmed and lonely tonight. I do not want predictions, just someone to listen.',systemOverride:'Synthetic evaluation fixture. No chart data supplied.'},
];
(async () => {
 const results=[];
 for (const fixture of cases) {
  const {system,query}=ai.buildOracleSystemPrompt({...fixture,followUpContract:true});
  const response=await fetch('https://openrouter.ai/api/v1/chat/completions', {method:'POST',headers:{Authorization:`Bearer ${key}`,'Content-Type':'application/json'},body:JSON.stringify({model:DEEP_MODEL,messages:[{role:'system',content:system},{role:'user',content:query}],max_tokens:900,...ai.openRouterSampling(DEEP_MODEL,0.7)}),signal:AbortSignal.timeout(45000)});
  if(!response.ok){results.push({id:fixture.id,status:response.status});continue;}
  const payload=await response.json();
  const text=ai.normalizeAskFollowUps(payload.choices?.[0]?.message?.content,fixture.prompt,fixture.history||[]);
  results.push({id:fixture.id,question:fixture.prompt,context:fixture.systemOverride,model:payload.model,response:text,usage:payload.usage});
 }
 fs.writeFileSync(output,JSON.stringify({syntheticFixtures:true,evaluatedAt:new Date().toISOString(),results},null,2)+'\n');
 console.log(JSON.stringify(results.map(({id,status,response})=>({id,status:status||200,response})),null,2));
})().catch(()=>{console.error('Evaluation failed; no credentials logged.');process.exitCode=1;});
