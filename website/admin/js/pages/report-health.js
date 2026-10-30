import { h, fmt, card, pageHead, seg, load, table, skeletonKpis, skeletonTable, DASH } from '../ui.js';
import { reportsTabs } from './reports.js';
import { reportTypeLabel, pctBar } from '../common.js';

export async function render(ctx) {
  const { el, api, query } = ctx;
  let range = ['today', '7d', '30d'].includes(query.range) ? query.range : '7d';
  const body = h('div');
  const reload = () => load(body, () => api.get('/reports/health', { range }), (d) => view(d), { skeleton: () => h('div', { class: 'stack lg' }, skeletonKpis(4), skeletonTable(5, 5)) });
  el.append(
    pageHead('Report health', 'How reliably reports are generated and delivered.', seg([{ value: 'today', label: 'Today' }, { value: '7d', label: '7D' }, { value: '30d', label: '30D' }], range, (v) => { range = v; ctx.setQuery({ range: v }); reload(); }, 'Date range')),
    reportsTabs('health'), body);
  reload();
}

function big(label, value, tone, sub, href) {
  return h(href ? 'a' : 'div', { class: 'card pad', href: href || null, style: { textDecoration: 'none', color: 'inherit' } },
    h('div', { class: 'kpi-label' }, label),
    h('div', { class: `big-stat ${value == null ? '' : tone}`, style: { marginTop: '6px' } }, value == null ? DASH : fmt.pct(value)),
    sub ? h('div', { class: 'small muted mt-1' }, sub) : null);
}

function view(d) {
  const by = Array.isArray(d.byType) ? d.byType : [];
  return h('div', { class: 'stack lg' },
    d.hint ? h('p', { class: d.truncated ? 'notice warn' : 'small muted' }, d.hint) : null,
    h('div', { class: 'grid cols-4' },
      big('Generated successfully', d.generatedPct, d.generatedPct >= 95 ? 'ok' : d.generatedPct >= 85 ? 'warn' : 'bad', `${fmt.num(d.total)} jobs ${d.truncated ? 'scanned' : 'in range'}`),
      big('Failed', d.failedPct, d.failedPct > 5 ? 'bad' : d.failedPct > 1 ? 'warn' : 'ok', 'Retry from the Jobs tab', '#/reports?status=failed'),
      big('Stuck', d.stuckPct, d.stuckPct > 2 ? 'bad' : d.stuckPct > 0 ? 'warn' : 'ok', d.stuckThresholdMin ? `Generation exceeded ${d.stuckThresholdMin} min` : null, '#/reports?status=stuck'),
      h('div', { class: 'card pad' }, h('div', { class: 'kpi-label' }, 'Average generation time'), h('div', { class: 'big-stat', style: { marginTop: '6px' } }, fmt.dur(d.avgGenerationMs)))),
    card({ title: 'By report type', flush: true, body: table([
      { key: 'type', label: 'Report', render: (r) => reportTypeLabel(r.type) },
      { key: 'total', label: 'Jobs', num: true, render: (r) => fmt.num(r.total) },
      { key: 'failed', label: 'Failed', num: true, render: (r) => fmt.num(r.failed) },
      { key: 'stuck', label: 'Stuck', num: true, render: (r) => fmt.num(r.stuck) },
      { key: 'rate', label: 'Success rate', render: (r) => {
        const ok = r.total && Number.isFinite(r.generated) ? r.generated / r.total : null;
        return h('div', { class: 'row', style: { gap: '8px', flexWrap: 'nowrap' } }, h('span', { class: 'tabular small', style: { width: '48px' } }, fmt.ratio(ok)), pctBar(ok, ok == null ? 'accent' : ok >= 0.95 ? 'ok' : ok >= 0.85 ? 'warn' : 'bad'));
      } },
    ], by, { empty: { icon: 'file-text', title: 'No report jobs in this range' } }) }));
}
