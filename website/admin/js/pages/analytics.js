import { h, fmt, card, pageHead, load, table, select, btn, kpiCard, skeletonKpis, skeletonTable, skeletonBlock, emptyState, heatColor, DASH } from '../ui.js';
import { chart } from '../charts.js';
import { dateInput, todayIso, pctBar } from '../common.js';

const DIMENSIONS = [{ value: 'country', label: 'Country' }, { value: 'appVersion', label: 'App version' }, { value: 'source', label: 'Source' }, { value: 'platform', label: 'Platform' }];
const METRICS = [{ value: 'installs', label: 'Installs' }, { value: 'activated', label: 'Activated' }, { value: 'paywall_viewed', label: 'Paywall viewed' }, { value: 'purchase', label: 'Purchases' }, { value: 'revenue', label: 'Revenue' }];

function annotated(data, body) {
  const notes = [...(data.notes || []), ...(data.hint ? [data.hint] : []), ...(data.sampled ? ['This result is a bounded sample, not a complete total.'] : [])];
  return h('div', { class: 'stack' }, notes.length ? h('div', { class: 'notice', style: { margin: '12px 18px' } }, notes.join(' ')) : null, body);
}

export async function render(ctx) {
  const { el, api, query } = ctx;
  const choices = (label, value) => [{ value: '', label }, ...(value ? [{ value, label: value }] : [])];
  const country = select(choices('All countries', query.country), query.country || '', { 'aria-label': 'Country' });
  const appVersion = select(choices('All versions', query.appVersion), query.appVersion || '', { 'aria-label': 'App version' });
  const source = select(choices('All sources', query.source), query.source || '', { 'aria-label': 'Source' });
  const platform = select(choices('All platforms', query.platform), query.platform || '', { 'aria-label': 'Platform' });
  const from = dateInput(query.from || todayIso(-29), { 'aria-label': 'From date' });
  const to = dateInput(query.to || todayIso(0), { 'aria-label': 'To date' });
  const optionsError = h('p', { class: 'notice warn', hidden: true }, 'Filter choices could not be loaded. Your current selections are kept. Reload to try again.');

  api.get('/analytics/dimensions').then((d) => {
    const fill = (sel, values) => {
      const current = sel.value;
      for (const v of values || []) if (![...sel.options].some((o) => o.value === v)) sel.append(h('option', { value: v }, v));
      sel.value = current;
    };
    fill(country, d.countries, query.country); fill(appVersion, d.appVersions, query.appVersion); fill(source, d.sources, query.source); fill(platform, d.platforms, query.platform);
  }).catch(() => { optionsError.hidden = false; });

  const filters = () => ({ country: country.value, appVersion: appVersion.value, source: source.value, platform: platform.value, from: from.value, to: to.value });

  const funnelBox = h('div');
  const readingsBox = h('div');
  const retentionBox = h('div');
  const revenueBox = h('div');
  const dim = select(DIMENSIONS, query.dimension || 'country', { 'aria-label': 'Breakdown dimension' });
  const met = select(METRICS, query.metric || 'installs', { 'aria-label': 'Breakdown metric' });
  const breakdownBox = h('div');

  const loadBreakdown = (f) => load(breakdownBox, () => api.get('/analytics/breakdown', { ...f, dimension: dim.value, metric: met.value }), (d) => {
    const rows = [...(d.rows || [])].sort((a, b) => (b.value || 0) - (a.value || 0));
    if (!rows.length) return annotated(d, emptyState({ icon: 'chart-bar', title: 'No recorded data for this breakdown' }));
    const isMoney = met.value === 'revenue';
    const total = rows.every((r) => typeof r.value === 'number') ? rows.reduce((a, r) => a + r.value, 0) : null;
    const top = rows.slice(0, 12);
    return annotated(d, h('div', { class: 'grid cols-2', style: { padding: '0 18px 18px' } },
      chart({ type: 'bar', horizontal: true, labels: top.map((r) => r.key || '(unknown)'), series: [{ label: METRICS.find((m) => m.value === met.value).label, data: top.map((r) => r.value ?? null), color: 'c2' }], yFormat: undefined, size: 'lg', ariaLabel: 'Breakdown chart' }),
      table([
        { key: 'key', label: DIMENSIONS.find((x) => x.value === dim.value).label, render: (r) => r.key || '(unknown)' },
        { key: 'value', label: METRICS.find((m) => m.value === met.value).label, num: true, render: (r) => (isMoney ? fmt.usd(r.value) : fmt.num(r.value)) },
        { key: 'share', label: 'Share', render: (r) => h('div', { class: 'row', style: { gap: '8px', flexWrap: 'nowrap' } }, h('span', { class: 'tabular small', style: { width: '44px' } }, total ? fmt.ratio(r.value / total) : DASH), pctBar(total ? r.value / total : 0)) },
      ], rows, { compact: true, tall: true })));
  }, { skeleton: () => skeletonBlock(260) });

  const apply = () => {
    const f = filters();
    load(readingsBox, () => api.get('/analytics/readings', f), (d) => {
      if (d.status !== 'ok') return annotated(d, emptyState({ icon: 'book-open', title: 'No reading events recorded for this selection' }));
      return annotated(d, h('div', { class: 'stack' }, table([
        { key: 'kind', label: 'Reading', render: (r) => fmt.label(r.kind) },
        { key: 'started', label: 'Openings', num: true, render: (r) => fmt.num(r.started) },
        { key: 'completed', label: 'Reached end', num: true, render: (r) => r.kind === 'ask' ? '—' : fmt.num(r.completed) },
        { key: 'votes', label: 'Feedback votes', num: true, render: (r) => fmt.num(r.votes) },
        { key: 'helpfulRate', label: 'Found useful', num: true, render: (r) => r.helpfulRate == null ? '—' : fmt.pct(r.helpfulRate * 100) },
      ], d.rows || []), h('p', { class: 'small muted', style: { padding: '0 18px' } }, d.note)));
    }, { skeleton: () => skeletonTable() });
    ctx.setQuery({ ...f, dimension: dim.value, metric: met.value });
    load(funnelBox, () => api.get('/analytics/funnel', f), (d) => annotated(d, funnelView(d)), { skeleton: () => skeletonTable(6, 4) });
    load(retentionBox, () => api.get('/analytics/retention', f), (d) => annotated(d, retentionView(d)), { skeleton: () => skeletonTable(8, 6) });
    load(revenueBox, () => api.get('/analytics/revenue', f), (d) => annotated(d, h('div', { class: 'grid kpis' },
      kpiCard({ label: 'Revenue per install', metric: d.revenuePerInstall, kind: 'usd' }),
      kpiCard({ label: 'Revenue per activated user', metric: d.revenuePerActivated, kind: 'usd' }),
      kpiCard({ label: 'Revenue per payer', metric: d.revenuePerPayer, kind: 'usd' }),
      kpiCard({ label: 'Subscription purchasers / activations', metric: d.subscriptionConversion, kind: 'ratio' }),
      kpiCard({ label: 'Report purchasers / activations', metric: d.reportPurchaseConversion, kind: 'ratio' }))), { skeleton: () => skeletonKpis(5) });
    loadBreakdown(f);
  };
  [country, appVersion, source, platform, from, to].forEach((c) => c.addEventListener('change', apply));
  [dim, met].forEach((c) => c.addEventListener('change', () => { ctx.setQuery({ dimension: dim.value, metric: met.value }); loadBreakdown(filters()); }));

  el.append(
    pageHead('Analytics', 'Date ranges use UTC. Audience filters combine; each panel identifies its recorded history and attribute source.'),
    h('div', { class: 'card', style: { marginBottom: '20px' } }, h('div', { class: 'filters', style: { borderBottom: 0 } }, country, appVersion, source, platform, h('span', { class: 'small muted' }, 'From'), from, h('span', { class: 'small muted' }, 'to'), to,
      btn('Reset', { kind: 'ghost', onClick: () => { country.value = ''; appVersion.value = ''; source.value = ''; platform.value = ''; from.value = todayIso(-29); to.value = todayIso(0); apply(); } })), optionsError),
    h('div', { class: 'stack lg' },
      card({ title: 'Reading experience', meta: 'Recorded activity for the selected audience and dates', flush: true, body: readingsBox }),
      card({ title: 'First-time feature use', meta: 'First completions in these dates; step ratios are not cohort conversion rates.', flush: true, body: funnelBox }),
      h('div', null, h('div', { class: 'section-title', style: { marginTop: 0 } }, 'Revenue efficiency'), revenueBox),
      card({ title: 'Retention cohorts', meta: 'Recorded signup or first-seen cohorts · observed return activity', flush: true, body: retentionBox }),
      card({ title: 'Breakdown', meta: 'Selected audience and dates', tools: [dim, met], flush: true, body: breakdownBox })));
  apply();
}

function funnelView(d) {
  const stages = Array.isArray(d.stages) ? d.stages : [];
  if (!stages.length) return emptyState({ icon: 'funnel', title: 'No funnel data', text: 'Funnel steps appear when the app sends events.' });
  const first = stages[0] && stages[0].steps && stages[0].steps[0] ? stages[0].steps[0].users : null;
  const rows = [];
  for (const st of stages) {
    rows.push(h('tr', null, h('td', { colspan: '4', style: { background: 'var(--surface-2)', fontWeight: 600, fontSize: '12px', color: 'var(--text-2)', padding: '7px 14px' } }, st.group)));
    for (const s of st.steps || []) {
      const ofTop = !st.independent && typeof s.users === 'number' && first ? s.users / first : null;
      rows.push(h('tr', null,
        h('td', null, s.label || fmt.label(s.key), s.hint ? h('div', { class: 'cell-sub' }, s.hint) : null),
        h('td', { class: 'num' }, fmt.num(s.users)),
        h('td', { class: 'num' }, s.conversionFromPrev == null ? DASH : fmt.ratio(s.conversionFromPrev)),
        h('td', { style: { width: '34%' } }, st.independent ? DASH : h('div', { class: 'row', style: { gap: '8px', flexWrap: 'nowrap' } }, pctBar(ofTop), h('span', { class: 'tiny muted tabular', style: { width: '48px' } }, fmt.ratio(ofTop))))));
    }
  }
  return h('div', { class: 'table-wrap' }, h('table', { class: 'tbl' },
    h('thead', null, h('tr', null, h('th', null, 'Step'), h('th', { class: 'num' }, 'Recorded users'), h('th', { class: 'num' }, 'Step ratio'), h('th', null, 'Relative to first step'))),
    h('tbody', null, rows)));
}

function retentionView(d) {
  const cohorts = Array.isArray(d.cohorts) ? d.cohorts : [];
  if (!cohorts.length) return emptyState({ icon: 'grid-3x3', title: 'No cohorts yet', text: 'Cohorts are computed daily from users’ active days.' });
  const cell = (v) => h('td', { class: 'heat', style: { background: heatColor(v) || 'transparent' }, title: v == null ? 'Not enough time has passed yet' : null }, v == null ? DASH : fmt.ratio(v, 0));
  const avg = d.average || {};
  return h('div', { class: 'table-wrap tall' }, h('table', { class: 'tbl compact' },
    h('thead', null, h('tr', null, ['Cohort', 'Users', 'Day 1', 'Day 3', 'Day 7', 'Day 30'].map((t, i) => h('th', { class: i === 1 ? 'num' : i > 1 ? 'heat' : null }, t)))),
    h('tbody', null,
      h('tr', null, h('td', { class: 'strong' }, 'Average'), h('td', { class: 'num' }, DASH), cell(avg.d1), cell(avg.d3), cell(avg.d7), cell(avg.d30)),
      cohorts.map((c) => h('tr', null, h('td', { class: 'nowrap' }, fmt.date(c.cohortDate)), h('td', { class: 'num' }, fmt.num(c.size)), cell(c.d1), cell(c.d3), cell(c.d7), cell(c.d30))))));
}

