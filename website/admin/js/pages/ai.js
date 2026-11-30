import { h, fmt, card, pageHead, seg, load, table, kpiCard, skeletonKpis, skeletonBlock, emptyState, btn } from '../ui.js';
import { chart, legend } from '../charts.js';
import { RANGE_OPTIONS } from '../common.js';

export async function render(ctx) {
  const { el, api, query } = ctx;
  let range = ['today', '7d', '30d'].includes(query.range) ? query.range : 'today';
  const box = h('div');
  const reload = () => load(box, () => api.get('/ai', { range }), (d) => view(d, range), { skeleton: () => h('div', { class: 'stack lg' }, skeletonKpis(8), skeletonBlock(260)) });
  el.append(pageHead('AI monitoring', 'Every model call: volume, failures, latency, cost and prompt versions.', [
    seg(RANGE_OPTIONS, range, (v) => { range = v; ctx.setQuery({ range: v }); reload(); }, 'Range'),
    btn('', { icon: 'rotate-cw', title: 'Refresh', onClick: () => reload() })]), box);
  reload();
}

function view(d, range) {
  const t = d.totals || {};
  const failRate = typeof t.requests === 'number' && t.requests > 0 && typeof t.failures === 'number' ? (t.failures / t.requests) * 100 : null;
  const s = Array.isArray(d.series) ? d.series : [];
  const hourLabel = (x) => (range === 'today' ? fmt.time(x.length === 13 ? `${x}:00:00Z` : x) : `${fmt.dateShort(x.length === 13 ? `${x}:00:00Z` : x)} ${fmt.time(x.length === 13 ? `${x}:00:00Z` : x)}`);
  const pv = [...(d.promptVersions || [])].sort((a, b) => String(b.firstSeenAt).localeCompare(String(a.firstSeenAt)));
  return h('div', { class: 'stack lg' },
    h('div', { class: 'grid kpis' },
      kpiCard({ label: 'Requests', metric: t.requests, hl: true }),
      kpiCard({ label: 'Failures', metric: t.failures, sub: failRate != null ? `${fmt.pct(failRate)} of requests` : null }),
      kpiCard({ label: 'Average latency', metric: t.avgLatencyMs, kind: 'ms' }),
      kpiCard({ label: 'Recorded AI cost', metric: t.totalCostUsd, kind: 'usdMicro', sub: 'provider charges or budget estimates' }),
      kpiCard({ label: 'Average cost / call', metric: t.avgCostUsd, kind: 'usdMicro', sub: 'Ask logs separates confirmed and estimated costs' }),
      kpiCard({ label: 'Tokens in', metric: t.tokensIn, kind: 'compact' }),
      kpiCard({ label: 'Tokens out', metric: t.tokensOut, kind: 'compact' }),
      kpiCard({ label: 'Fallback rate', metric: t.fallbackRate, kind: 'ratio', sub: 'served by backup model' })),
    s.length ? h('div', { class: 'grid cols-2' },
      card({ title: 'Requests per hour', tools: legend([['Requests', 'c2'], ['Failures', 'bad']]), body: chart({ type: 'bar', stacked: false, labels: s.map((x) => hourLabel(x.hour)), series: [{ label: 'Requests', data: s.map((x) => x.requests ?? null), color: 'c2', alpha: 0.6 }, { label: 'Failures', data: s.map((x) => x.failures ?? null), color: 'bad' }], ariaLabel: 'AI requests per hour' }) }),
      card({ title: 'Latency and cost per hour', tools: legend([['Avg latency', 'c1'], ['Cost (USD)', 'c3']]), body: chart({ type: 'line', labels: s.map((x) => hourLabel(x.hour)), series: [{ label: 'Avg latency', data: s.map((x) => x.avgLatencyMs ?? null), color: 'c1' }, { label: 'Cost', data: s.map((x) => x.costUsd ?? null), color: 'c3', axis: 'y2', dashed: true }], yFormat: (v) => `${Math.round(v)} ms`, y2Format: (v) => `$${Number(v).toFixed(2)}`, ariaLabel: 'AI latency and cost per hour' }) }))
      : card({ body: emptyState({ icon: 'cpu', title: 'No AI calls recorded in this range', text: 'Calls are logged by the backend AI client as they happen.' }) }),
    h('div', { class: 'grid cols-2' },
      card({ title: 'By model', flush: true, body: table([
        { key: 'model', label: 'Model', render: (m) => h('code', null, m.model) },
        { key: 'requests', label: 'Requests', num: true, render: (m) => fmt.num(m.requests) },
        { key: 'failures', label: 'Failures', num: true, render: (m) => fmt.num(m.failures) },
        { key: 'avgLatencyMs', label: 'Latency', num: true, render: (m) => fmt.ms(m.avgLatencyMs) },
        { key: 'costUsd', label: 'Cost', num: true, render: (m) => fmt.usd(m.costUsd) },
      ], d.byModel || [], { empty: { icon: 'cpu', title: 'No model data' } }) }),
      card({ title: 'By feature', flush: true, body: table([
        { key: 'feature', label: 'Feature', render: (m) => fmt.label(m.feature) },
        { key: 'requests', label: 'Requests', num: true, render: (m) => fmt.num(m.requests) },
        { key: 'failures', label: 'Failures', num: true, render: (m) => fmt.num(m.failures) },
        { key: 'costUsd', label: 'Cost', num: true, render: (m) => fmt.usd(m.costUsd) },
      ], d.byFeature || [], { empty: { icon: 'layers', title: 'No feature data' } }) })),
    card({ title: 'Ask cost and prompt caching', meta: `Provider-reported tokens and charges per call. Baseline before caching: ${fmt.usd(d.askCostBaselineUsd ?? 0.04)} a question`, flush: true, body: table([
      { key: 'model', label: 'Model', render: (m) => h('code', null, m.model), sub: (m) => (m.period === 'after' ? 'with caching' : 'before caching') },
      { key: 'calls', label: 'Calls', num: true, render: (m) => fmt.num(m.calls) },
      { key: 'hitRate', label: 'Cache hits', num: true, render: (m) => (m.hitRate == null ? '—' : fmt.pct(m.hitRate * 100)) },
      { key: 'avgInputTokens', label: 'Input', num: true, render: (m) => fmt.num(m.avgInputTokens) },
      { key: 'avgCachedTokens', label: 'Read from cache', num: true, render: (m) => (m.avgCachedTokens == null ? '—' : fmt.num(m.avgCachedTokens)) },
      { key: 'avgCacheWriteTokens', label: 'Written to cache', num: true, render: (m) => (m.avgCacheWriteTokens == null ? '—' : fmt.num(m.avgCacheWriteTokens)) },
      { key: 'avgOutputTokens', label: 'Output', num: true, render: (m) => fmt.num(m.avgOutputTokens) },
      { key: 'avgCostUsd', label: 'Cost / call', num: true, render: (m) => (m.avgCostUsd == null ? '—' : `$${m.avgCostUsd.toFixed(4)}`) },
    ], d.askCaching || [], { empty: { icon: 'cpu', title: 'No Ask calls in this range' } }) }),
    h('div', { class: 'grid cols-2' },
      card({ title: 'Prompt versions', meta: 'When each prompt version was first used', flush: true, body: pv.length
        ? h('ul', { class: 'list' }, pv.map((p) => h('li', null, h('span', { class: 'sev info', style: { background: 'var(--accent)' } }), h('div', null, h('div', { class: 'li-title' }, h('code', null, `${p.feature}@${p.version}`)), h('div', { class: 'li-sub' }, `first seen ${fmt.dateTime(p.firstSeenAt)}`)))))
        : emptyState({ icon: 'git-commit-horizontal', title: 'No prompt versions recorded' }) }),
      card({ title: 'Latest 25 failures in this range', flush: true, body: table([
        { key: 'at', label: 'When', render: (f) => h('span', { class: 'nowrap' }, fmt.dateTime(f.at)) },
        { key: 'feature', label: 'Feature', render: (f) => fmt.label(f.feature), sub: (f) => f.model },
        { key: 'error', label: 'Error', cls: 'wrap' },
      ], d.recentFailures || [], { empty: { icon: 'circle-check', title: 'No failures recorded in this range' }, compact: true }) })));
}
