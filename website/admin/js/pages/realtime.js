import { h, fmt, card, pageHead, replace, table, emptyState, skeletonBlock, errorState } from '../ui.js';
import { chart, legend } from '../charts.js';
import { poll } from '../common.js';
import { realtimeStrip } from './home.js';

export async function render(ctx) {
  const { el, api } = ctx;
  const stamp = h('span', null, 'Refreshes every 15 seconds while this tab is visible.');
  const strip = h('div', null, realtimeStrip(null));
  const chartsBox = h('div', null, skeletonBlock(280));
  const errorsBox = h('div', null, skeletonBlock(160));
  el.append(
    pageHead('Realtime', stamp),
    h('div', { class: 'stack lg' },
      strip,
      card({ title: 'Last 60 minutes', tools: legend([['Requests', 'c2'], ['Errors', 'bad'], ['Latency p50', 'c1']]), body: chartsBox }),
      card({ title: 'Error alerts', meta: 'Grouped by route and message', flush: true, body: errorsBox })),
  );

  let first = true;
  const tick = async () => {
    try {
      const d = await api.get('/realtime');
      replace(strip, realtimeStrip(d));
      replace(stamp, `Live · updated ${new Date().toLocaleTimeString('en-GB')} · refreshes every 15 s`);
      const s = Array.isArray(d.series) ? d.series : [];
      replace(chartsBox, s.length
        ? chart({
          type: 'bar', labels: s.map((r) => fmt.time(r.minute)), xMaxTicks: 12, size: 'lg',
          series: [
            { label: 'Requests', data: s.map((r) => r.requests ?? null), color: 'c2', alpha: 0.55 },
            { label: 'Errors', data: s.map((r) => r.errors ?? null), color: 'bad' },
            { label: 'Latency p50', type: 'line', data: s.map((r) => r.p50 ?? null), color: 'c1', axis: 'y2' },
          ],
          y2Format: (v) => `${v} ms`, ariaLabel: 'Requests, errors and latency per minute',
        })
        : emptyState({ icon: 'activity', title: 'No traffic recorded in the last hour', text: 'Per-minute telemetry is written by the API as requests arrive.' }));
      const errs = Array.isArray(d.errorAlerts) ? d.errorAlerts : [];
      replace(errorsBox, table([
        { key: 'at', label: 'Last seen', render: (e) => h('span', { class: 'nowrap' }, fmt.time(e.at)), sub: (e) => fmt.rel(e.at) },
        { key: 'route', label: 'Route', render: (e) => h('code', null, e.route || '—') },
        { key: 'message', label: 'Message', cls: 'wrap' },
        { key: 'count', label: 'Count', num: true, render: (e) => fmt.num(e.count) },
      ], errs, { empty: { icon: 'circle-check', title: 'No errors in the last hour' } }));
      first = false;
    } catch (err) {
      if (first) { replace(chartsBox, errorState(err, tick)); replace(errorsBox, ''); }
      replace(stamp, `Could not refresh: ${err.message}`);
    }
  };
  tick();
  ctx.onCleanup(poll(tick, 15000));
}
