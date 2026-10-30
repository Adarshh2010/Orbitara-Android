import { h, fmt, card, pageHead, load, kv, btn, healthDot, healthLabel, skeletonLines, DASH } from '../ui.js';

const SECTIONS = [
  ['backend', 'Backend', 'server', (s) => [['Successful API requests · 24 h', fmt.pct(s.uptimePct, 2)], ['Error rate', fmt.pct(s.errorRatePct, 2)], ['Latency p50', fmt.ms(s.latencyP50Ms)], ['Latency p95', fmt.ms(s.latencyP95Ms)]], '#/realtime'],
  ['database', 'Database', 'database', (s) => [['Read latency', fmt.ms(s.readLatencyMs)]], null],
  ['ai', 'AI', 'cpu', (s) => [['Error rate', fmt.pct(s.errorRatePct, 2)], ['Cost today', fmt.usd(s.costTodayUsd)], ...((s.providers || []).map((p) => [p.name, h('span', { class: 'row', style: { gap: '6px' } }, healthDot(p.health && p.health.state), healthLabel(p.health && p.health.state))]))], '#/ai'],
  ['payments', 'Payments', 'credit-card', (s) => [['RevenueCat', stateText(s.revenuecat)], ['Stores', stateText(s.store)], ['Failed, 24 h', fmt.num(s.failedLast24h)]], '#/payments?tab=failed'],
  ['reports', 'Reports', 'file-text', (s) => [['Queue length', fmt.num(s.queueLength)], ['Failed, 24 h', fmt.num(s.failedLast24h)], ['Stuck', fmt.num(s.stuck)]], '#/reports/health'],
  ['notifications', 'Notifications', 'bell', (s) => [['FCM', stateText(s.fcm)], ['Delivery failures, 24 h', fmt.num(s.deliveryFailuresLast24h)]], '#/notifications?tab=analytics'],
];

function stateText(hh) {
  if (!hh) return DASH;
  return h('span', { title: hh.detail || null, class: 'row', style: { gap: '6px' } }, healthDot(hh.state), healthLabel(hh.state), hh.detail ? h('span', { class: 'muted small' }, `· ${hh.detail}`) : null);
}

export async function render(ctx) {
  const { el, api } = ctx;
  const box = h('div');
  const reload = () => load(box, () => api.get('/system'), (d) => {
    const s = d.sections || {};
    const o = d.overall || {};
    return h('div', { class: 'stack lg' },
      h('div', { class: 'card pad row', style: { gap: '14px' } },
        h('span', { class: `health-dot ${o.state || 'unknown'}`, style: { width: '14px', height: '14px' } }),
        h('div', null, h('div', { class: `strong state-text ${o.state || 'unknown'}`, style: { fontSize: '17px' } }, `Overall: ${healthLabel(o.state)}`), h('div', { class: 'small muted' }, o.detail || '', d.checkedAt ? ` · checked ${fmt.dateTime(d.checkedAt)}` : ''))),
      h('div', { class: 'grid cols-3' }, SECTIONS.map(([key, title, , rows, href]) => {
        const sec = s[key] || {};
        const hh = sec.health || {};
        return card({
          title: h('span', { class: 'row', style: { gap: '8px' } }, healthDot(hh.state), title),
          tools: h('span', { class: `small strong state-text ${hh.state || 'unknown'}` }, healthLabel(hh.state)),
          body: h('div', null, hh.detail ? h('p', { class: 'small muted', style: { marginBottom: '8px' } }, hh.detail) : null, kv(rows(sec)), href ? h('a', { href, class: 'link-btn small', style: { display: 'inline-block', marginTop: '10px' } }, 'Open →') : null),
        });
      })));
  }, { skeleton: () => skeletonLines(12) });
  el.append(pageHead('System health', 'Observed health for each service. Unknown means there is not enough verified data. API success rate does not measure downtime.', btn('Check again', { icon: 'rotate-cw', onClick: () => reload() })), box);
  reload();
}
