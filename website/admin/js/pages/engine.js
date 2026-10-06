import { h, icon, fmt, card, pageHead, load, table, kv, btn, field, input, textarea, statusChip, chip, toast, toastError, withBusy, replace, emptyState, skeletonLines, DASH } from '../ui.js';

const BODIES = ['Sun', 'Moon', 'Mercury', 'Venus', 'Mars', 'Jupiter', 'Saturn', 'Rahu', 'Ketu', 'Ascendant'];

export async function render(ctx) {
  const { el, api } = ctx;
  const settingsBox = h('div');
  const testsBox = h('div');
  const resultBox = h('div');
  const canTest = ctx.can('engine.test');

  const date = input({ type: 'date', value: '1990-08-15' });
  const time = input({ type: 'time', value: '06:30', step: '60' });
  const lat = input({ type: 'number', step: '0.0001', value: '28.6139', placeholder: '28.6139' });
  const lon = input({ type: 'number', step: '0.0001', value: '77.2090', placeholder: '77.2090' });
  const tz = input({ type: 'number', step: '0.25', value: '5.5', placeholder: '5.5' });
  const expected = textarea({ rows: 4, code: true, placeholder: 'Sun: Cancer\nMoon: Taurus\nAscendant: Leo' });
  const name = input({ placeholder: 'e.g. Delhi 1990 reference chart' });

  const birth = () => ({ date: date.value, time: time.value, lat: Number(lat.value), lon: Number(lon.value), tzOffset: Number(tz.value) });
  const parseExpected = () => {
    const out = {};
    for (const line of expected.value.split('\n')) {
      const m = line.match(/^\s*([A-Za-z]+)\s*[:=]\s*([A-Za-z]+)\s*$/);
      if (m) out[m[1][0].toUpperCase() + m[1].slice(1).toLowerCase()] = m[2][0].toUpperCase() + m[2].slice(1).toLowerCase();
    }
    return out;
  };
  const validate = () => {
    const b = birth();
    if (!b.date || !b.time) throw new Error('Date and time are required.');
    if (!(b.lat >= -90 && b.lat <= 90) || !(b.lon >= -180 && b.lon <= 180)) throw new Error('Latitude must be −90…90 and longitude −180…180.');
    if (!(b.tzOffset >= -12 && b.tzOffset <= 14)) throw new Error('Timezone offset must be between −12 and +14 hours.');
    return b;
  };

  const run = async (b, exp) => {
    try {
      const r = await ctx.api.post('/engine/run', { birth: b, expected: exp && Object.keys(exp).length ? exp : undefined });
      replace(resultBox, resultView(r));
      resultBox.scrollIntoView({ behavior: 'smooth', block: 'start' });
    } catch (err) { toastError(err); }
  };

  const runBtn = btn('Run chart', { kind: 'primary', icon: 'play', disabled: !canTest, onClick: async (e) => {
    let b; try { b = validate(); } catch (err) { toast(err.message, 'bad'); return; }
    await withBusy(e.currentTarget, () => run(b, parseExpected()));
  } });
  const saveBtn = btn('Save as test chart', { icon: 'save', disabled: !canTest, onClick: async (e) => {
    let b; try { b = validate(); } catch (err) { toast(err.message, 'bad'); return; }
    if (!name.value.trim()) { toast('Name the test chart first.', 'bad'); return; }
    try { await withBusy(e.currentTarget, () => ctx.api.post('/engine/tests', { name: name.value.trim(), birth: b, expected: parseExpected() })); toast('Test chart saved'); loadTests(); } catch (err) { toastError(err); }
  } });

  const loadTests = () => load(testsBox, () => api.get('/engine/tests'), (d) => table([
    { key: 'name', label: 'Chart', render: (t) => t.name, sub: (t) => (t.birth ? `${t.birth.date} ${t.birth.time} · ${t.birth.lat}, ${t.birth.lon} · UTC${t.birth.tzOffset >= 0 ? '+' : ''}${t.birth.tzOffset}` : null) },
    { key: 'expected', label: 'Expected', render: (t) => Object.entries(t.expected || {}).map(([k, v]) => `${k} ${v}`).join(' · ') || DASH, cls: 'wrap' },
    { key: 'last', label: 'Last run', render: (t) => (t.lastRun ? h('div', null, t.lastRun.passed ? chip('Passed', 'ok', true) : chip('Failed', 'bad', true), h('div', { class: 'cell-sub' }, fmt.rel(t.lastRun.at))) : chip('Never run')) },
    { key: 'go', label: '', render: (t) => (canTest ? btn('Run', { size: 'sm', icon: 'play', onClick: (e) => withBusy(e.currentTarget, () => run(t.birth, t.expected)) }) : '') },
  ], d.items || [], {
    onRowClick: (t) => { if (!t.birth) return; date.value = t.birth.date; time.value = t.birth.time; lat.value = t.birth.lat; lon.value = t.birth.lon; tz.value = t.birth.tzOffset; expected.value = Object.entries(t.expected || {}).map(([k, v]) => `${k}: ${v}`).join('\n'); name.value = t.name; },
    rowLabel: (t) => `Load ${t.name} into the form`,
    empty: { icon: 'orbit', title: 'No test charts yet', text: 'Save reference charts with known placements to catch calculation regressions.' },
  }), { skeleton: () => skeletonLines(5) });

  el.append(
    pageHead('Astrology engine', 'Calculation settings and a test bench that compares the independent engine with the provider and with known placements.'),
    h('div', { class: 'stack lg' },
      h('div', { class: 'grid split' },
        card({ title: 'Run a chart', body: h('div', { class: 'stack' },
          h('div', { class: 'form-grid' },
            field('Birth date', date), field('Birth time (local)', time),
            field('Latitude', lat, { help: 'North positive' }), field('Longitude', lon, { help: 'East positive' }),
            field('Timezone offset (hours)', tz, { help: 'e.g. 5.5 for IST' }), field('Test name (to save)', name),
            field('Expected placements (optional)', expected, { span2: true, help: 'One per line, e.g. “Moon: Taurus”. Sidereal signs if the engine is sidereal.' })),
          h('div', { class: 'row' }, runBtn, saveBtn, canTest ? null : h('span', { class: 'small muted' }, 'Your role cannot run engine tests.'))) }),
        card({ title: 'Settings', body: settingsBox })),
      resultBox,
      card({ title: 'Test charts', meta: 'Click a row to load it into the form', flush: true, body: testsBox })));

  load(settingsBox, () => api.get('/engine'), (s) => h('div', null,
    kv([
      ['Zodiac', fmt.label(s.zodiac)], ['Ayanamsa', s.ayanamsa], ['House system', s.houseSystem], ['Ephemeris', s.ephemeris],
      ['Calculation version', s.calculationVersion ? h('code', null, s.calculationVersion) : null], ['Timezone database', s.timezoneDb], ['Provider', s.provider],
    ]),
    s.notes ? h('p', { class: 'small muted mt-2' }, s.notes) : null), { skeleton: () => skeletonLines(7) });
  loadTests();
}

function resultView(r) {
  const comp = Array.isArray(r.comparison) ? r.comparison : [];
  const places = Array.isArray(r.placements) ? r.placements : [];
  const order = (b) => { const i = BODIES.indexOf(b); return i === -1 ? 99 : i; };
  const mark = (ok) => (ok == null ? DASH : ok ? h('span', { class: 'tick', 'aria-label': 'match' }, icon('check')) : h('span', { class: 'cross', 'aria-label': 'mismatch' }, icon('x')));
  const passed = comp.filter((c) => c.match).length;
  return card({
    title: 'Result',
    tools: r.passed == null ? null : r.passed ? chip(`Passed · ${passed}/${comp.length}`, 'ok', true) : chip(`Failed · ${passed}/${comp.length} match`, 'bad', true),
    flush: true,
    body: h('div', null,
      comp.length ? table([
        { key: 'body', label: 'Body', render: (c) => h('strong', null, c.body) },
        { key: 'expected', label: 'Expected', render: (c) => c.expected || DASH },
        { key: 'independent', label: 'Independent engine', render: (c) => c.independent || DASH },
        { key: 'provider', label: 'Provider', render: (c) => c.provider || DASH },
        { key: 'match', label: 'Match', render: (c) => mark(c.match) },
      ], [...comp].sort((a, b) => order(a.body) - order(b.body)), { compact: true }) : null,
      places.length ? h('div', null, h('div', { class: 'section-title', style: { margin: '18px 18px 8px' } }, 'All placements'), table([
        { key: 'body', label: 'Body' },
        { key: 'sign', label: 'Sign' },
        { key: 'degree', label: 'Degree', num: true, render: (p) => (typeof p.degree === 'number' ? `${p.degree.toFixed(2)}°` : DASH) },
        { key: 'house', label: 'House', num: true, render: (p) => (p.house != null ? String(p.house) : DASH) },
        { key: 'nakshatra', label: 'Nakshatra', render: (p) => p.nakshatra || DASH },
        { key: 'source', label: 'Source', render: (p) => statusChip(p.source === 'independent' ? 'info' : 'unknown', fmt.label(p.source)) },
      ], [...places].sort((a, b) => order(a.body) - order(b.body) || String(a.source).localeCompare(String(b.source))), { compact: true })) : null,
      !comp.length && !places.length ? emptyState({ icon: 'orbit', title: 'The engine returned no placements' }) : null,
      r.ascendant ? h('p', { class: 'small muted', style: { padding: '12px 18px' } }, 'Ascendant: ', typeof r.ascendant === 'string' ? r.ascendant : `${r.ascendant.sign || ''} ${typeof r.ascendant.degree === 'number' ? `${r.ascendant.degree.toFixed(2)}°` : ''}`) : null),
  });
}
