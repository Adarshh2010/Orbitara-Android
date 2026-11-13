// Single-process throughput of the real Express app on the in-memory Firestore, 80 concurrent
// connections for 8 s. Node runs on one core, so this approximates one 1-vCPU Cloud Run instance
// (Mac cores are faster). Local only: no emulator, no network. Usage: node scripts/route-throughput.cjs horoscope|events
const FN = require('node:path').resolve(__dirname, '..');
process.env.K_SERVICE = 'bench'; process.env.COUNTER_FLUSH_MS = process.argv[3] || '10000';
const { bootApp, installFetch } = require(`${FN}/src/telemetry/testKit`);
installFetch({});
const today = new Date().toISOString().slice(0, 10);
const signs = ['aries','taurus','gemini','cancer','leo','virgo','libra','scorpio','sagittarius','capricorn','aquarius','pisces'];
const seed = Object.fromEntries(signs.map((s) => [`dailyHoroscopes/${today}_${s}`, { sign: s, dateId: today, status: 'ready', headline: 'A steady day', text: 'A steady day for close friends and honest talk.' }]));
(async () => {
  const app = await bootApp(seed);
  const route = process.argv[2];
  let n = 0, ok = 0, other = {};
  const one = (i) => app.call(route === 'events' ? 'POST' : 'GET',
    route === 'events' ? '/events' : `/horoscope/daily?sign=${signs[i % 12]}&date=${today}`,
    { token: `uid:u${i}`, body: route === 'events' ? { events: [{ name: 'session_start' }, { name: 'reading_started', props: { reading_kind: 'daily' } }, { name: 'reading_completed', props: { reading_kind: 'daily' } }] } : undefined });
  // warm up
  for (let i = 0; i < 200; i++) await one(1e6 + i);
  const t0 = process.hrtime.bigint(); const DURATION = 8e9;
  async function worker() {
    while (process.hrtime.bigint() - t0 < DURATION) {
      const r = await one(n++);
      if (r.status === 200) ok++; else other[r.status] = (other[r.status] || 0) + 1;
    }
  }
  await Promise.all(Array.from({ length: 80 }, () => worker()));
  const s = Number(process.hrtime.bigint() - t0) / 1e9;
  console.log(JSON.stringify({ route, seconds: s.toFixed(1), requests: n, ok, other, rps: Math.round(n / s), okRps: Math.round(ok / s) }));
  await app.close(); process.exit(0);
})().catch((e) => { console.error(e); process.exit(1); });
