import { h, fmt, kpiCard, card, pageHead, load, skeletonKpis, skeletonBlock, table, emptyState, btn } from '../ui.js';
import { chart, legend } from '../charts.js';
import { sourceNote, pctBar } from '../common.js';

export async function render(ctx) {
  const { el, api } = ctx;
  const body = h('div');
  const reload = () => load(body, () => api.get('/revenue'), (d) => view(d), {
    skeleton: () => h('div', { class: 'stack lg' }, skeletonKpis(10), skeletonBlock(300)),
  });
  el.append(pageHead('Revenue', 'Gross store revenue in USD, after store currency conversion. Refunds are shown separately.', [btn('', { icon: 'rotate-cw', title: 'Refresh', onClick: () => reload() })]), body);
  reload();
}

function view(d) {
  const tiles = h('div', { class: 'grid kpis' },
    kpiCard({ label: 'Today', metric: d.today, kind: 'money', hl: true }),
    kpiCard({ label: 'Last 7 days', metric: d.d7, kind: 'money' }),
    kpiCard({ label: 'Last 30 days', metric: d.d30, kind: 'money' }),
    kpiCard({ label: 'Lifetime', metric: d.lifetime, kind: 'money' }),
    kpiCard({ label: 'MRR', metric: d.mrr, kind: 'money', sub: 'monthly recurring' }),
    kpiCard({ label: 'ARPU', metric: d.arpu, kind: 'usd', sub: 'per active user' }),
    kpiCard({ label: 'ARPPU', metric: d.arppu, kind: 'usd', sub: 'per paying user' }),
    kpiCard({ label: 'New-user conversion', metric: d.conversionRate, kind: 'ratio', sub: 'joined signup and payment dates' }),
    kpiCard({ label: 'Refunds', metric: d.refunds, kind: 'money', invert: true }),
    kpiCard({ label: 'Renewals', metric: d.renewals, kind: 'number', sub: 'observed subscription renewals' }));

  const s = Array.isArray(d.series) ? d.series : [];
  const chartEl = s.length
    ? chart({
      type: 'bar', stacked: true, labels: s.map((r) => fmt.dateShort(r.date)),
      series: [
        { label: 'After refunds', data: s.map((r) => (r.grossUsd == null ? null : r.grossUsd - (r.refundsUsd || 0))), color: 'c1' },
        { label: 'Refunds', data: s.map((r) => r.refundsUsd ?? null), color: 'bad', alpha: 0.75 },
      ],
      yFormat: (v) => fmt.usdShort(v), size: 'lg', ariaLabel: 'Daily gross revenue split into net and refunds',
    })
    : emptyState({ icon: 'chart-column', title: 'No revenue series yet', text: 'Daily totals appear once RevenueCat events arrive.' });

  const products = Array.isArray(d.byProduct) ? d.byProduct : [];
  const total = products.reduce((a, p) => a + (p.amountUsd || 0), 0);
  const prodTable = table([
    { key: 'label', label: 'Product', render: (p) => p.label || p.productId, sub: (p) => (p.label ? p.productId : null) },
    { key: 'count', label: 'Purchases', num: true, render: (p) => fmt.num(p.count) },
    { key: 'amountUsd', label: 'Revenue', num: true, render: (p) => fmt.usd(p.amountUsd) },
    { key: 'share', label: 'Share', render: (p) => h('div', { class: 'row', style: { gap: '8px', flexWrap: 'nowrap' } }, h('span', { class: 'tabular small', style: { width: '44px' } }, total ? fmt.pct((p.amountUsd / total) * 100) : '—'), pctBar(total ? p.amountUsd / total : 0)) },
  ], [...products].sort((a, b) => (b.amountUsd || 0) - (a.amountUsd || 0)), { empty: { icon: 'package', title: 'No product revenue yet' } });

  return h('div', { class: 'stack lg' },
    tiles,
    card({ title: 'Gross vs refunds', meta: s.length ? `${s.length} days` : null, tools: legend([['After refunds', 'c1'], ['Refunds', 'bad']]), body: chartEl }),
    card({ title: 'By product', meta: 'Last 30 days', flush: true, body: prodTable }),
    sourceNote(`Source: ${d.source === 'revenuecat_api' ? 'RevenueCat API' : 'RevenueCat webhook events'}. Amounts are before platform fees, generation costs and acquisition spend. Revenue after refunds is not profit.`));
}
