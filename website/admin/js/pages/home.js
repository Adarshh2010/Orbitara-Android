import { h, icon, fmt, kpiCard, metric, notConnectedText, card, pageHead, seg, load, replace, skeletonKpis, skeletonBlock, healthPill, emptyState, btn, DASH } from '../ui.js';
import { chart, legend } from '../charts.js';
import { RANGE_OPTIONS, poll } from '../common.js';

const KPIS = [
  { key: 'revenueUsd', label: 'Revenue', kind: 'money', icon: 'circle-dollar-sign', href: '#/revenue', hl: true },
  { key: 'activeUsers', label: 'Active users', kind: 'num', icon: 'user-check', href: '#/analytics' },
  { key: 'newUsers', label: 'New users', kind: 'num', icon: 'user-plus', href: '#/users' },
  { key: 'newPurchases', label: 'Purchases', kind: 'num', icon: 'shopping-bag', href: '#/payments' },
  { key: 'proSubscribers', label: 'Pro subscribers', kind: 'num', icon: 'crown', href: '#/payments?tab=subscriptions' },
  { key: 'reportsGenerated', label: 'Reports generated', kind: 'num', icon: 'file-check', href: '#/reports' },
  { key: 'questionsAsked', label: 'Questions asked', kind: 'num', icon: 'message-circle-question-mark', href: '#/ai' },
  { key: 'failedPayments', label: 'Failed payments', kind: 'num', icon: 'credit-card', href: '#/payments?tab=failed', invert: true },
  { key: 'failedReports', label: 'Failed reports', kind: 'num', icon: 'file-x', href: '#/reports?status=failed', invert: true },
  { key: 'notificationDelivery', label: 'Notification delivery', kind: 'pct', icon: 'bell-ring', href: '#/notifications?tab=analytics' },
];

const RT = [
  { key: 'usersOnline', label: 'Users online' },
  { key: 'reportsGenerating', label: 'Reports generating' },
  { key: 'aiRequestsLast5m', label: 'AI requests · 5 min' },
  { key: 'apiFailuresLast5m', label: 'API failures · 5 min', bad: true },
  { key: 'paymentFailuresLast24h', label: 'Payment failures · 24 h', bad: true },
  { key: 'backendLatencyMsP50', label: 'Latency p50', kind: 'ms' },
  { key: 'backendLatencyMsP95', label: 'Latency p95', kind: 'ms' },
];

export function realtimeStrip(data) {
  return h('div', { class: 'rt-strip', role: 'group', 'aria-label': 'Realtime' }, RT.map((r) => {
    const m = { ...metric(data ? data[r.key] : null), ...(data?.statuses?.[r.key] || {}) };
    const na = m.value == null;
    const text = na ? DASH : r.kind === 'ms' ? fmt.ms(m.value) : fmt.num(m.value);
    const hint = na ? notConnectedText(m) : '';
    return h('div', { class: 'rt-cell', title: hint || null },
      h('div', { class: 'rt-label' }, r.label),
      h('div', { class: ['rt-value', na && 'na', !na && r.bad && m.value > 0 && 'bad'] }, text),
      na ? h('div', { class: 'tiny muted ellipsis' }, hint) : null);
  }));
}

export async function render(ctx) {
  const { el, api, query } = ctx;
  let range = ['today', '7d', '30d'].includes(query.range) ? query.range : '7d';

  const updated = h('span', null, '');
  const head = pageHead('Control Center', updated, [
    seg(RANGE_OPTIONS, range, (v) => { range = v; ctx.setQuery({ range: v }); reload(); }, 'Date range'),
    btn('', { icon: 'rotate-cw', title: 'Refresh', onClick: () => { reload(); loadRt(); } }),
  ]);

  // Realtime strip
  const liveDot = h('span', { class: 'live-dot', 'aria-hidden': 'true' });
  const rtStamp = h('span', { class: 'tiny muted' }, 'Live · refreshes every 15 s');
  const rtBody = h('div', null, realtimeStrip(null));
  const loadRt = async () => {
    try {
      const data = await api.get('/realtime');
      replace(rtBody, realtimeStrip(data));
      liveDot.classList.remove('paused');
      replace(rtStamp, `Live · updated ${new Date().toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit', second: '2-digit' })}`);
    } catch (err) {
      liveDot.classList.add('paused');
      replace(rtStamp, `Realtime unavailable: ${err.message}`);
    }
  };
  const rtSection = h('section', { 'aria-label': 'Realtime' },
    h('div', { class: 'row between', style: { marginBottom: '8px' } },
      h('div', { class: 'row', style: { gap: '8px' } }, liveDot, h('a', { href: '#/realtime', class: 'small strong', style: { textDecoration: 'none' } }, 'Realtime')),
      rtStamp),
    rtBody);

  const body = h('div', { class: 'stack lg' });
  el.append(head, h('div', { class: 'stack lg' }, rtSection, body));

  loadRt();
  ctx.onCleanup(poll(loadRt, 15000));

  const reload = () => load(body, () => api.get('/overview', { range }), (d) => {
    replace(updated, d.generatedAt ? `Updated ${fmt.dateTime(d.generatedAt)} · ${range === 'today' ? 'today so far' : `last ${range.replace('d', ' days')}`}` : '');
    return renderOverview(d, ctx);
  }, { skeleton: () => h('div', { class: 'stack lg' }, skeletonKpis(10), skeletonBlock(150), h('div', { class: 'grid split' }, skeletonBlock(300), skeletonBlock(300))) });
  reload();
}

function renderOverview(d, ctx) {
  const k = d.kpis || {};
  const kpis = h('div', { class: 'grid kpis' }, KPIS.map((c) => kpiCard({ ...c, metric: k[c.key] })));

  // Funnel
  const steps = Array.isArray(d.funnel) ? d.funnel : [];
  const max = Math.max(1, ...steps.map((s) => (typeof s.value === 'number' ? s.value : 0)));
  const funnel = steps.length
    ? h('div', { class: 'funnel', style: { '--n': String(steps.length) } }, steps.map((s, i) => {
      const prev = i > 0 ? steps[i - 1].value : null;
      const conv = typeof s.value === 'number' && typeof prev === 'number' && prev > 0 ? (s.value / prev) * 100 : null;
      return h('div', { class: 'funnel-step' },
      h('div', { class: 'f-label', title: s.hint || null }, s.step),
        h('div', { class: 'f-value' }, fmt.num(s.value)),
        h('div', { class: 'funnel-bar', role: 'img', 'aria-label': `${s.step}: ${fmt.num(s.value)}` }, h('i', { style: { width: `${typeof s.value === 'number' ? Math.max(1.5, (s.value / max) * 100) : 0}%` } })),
        h('div', { class: 'tiny muted' }, s.hint || ''),
        h('div', { class: 'f-conv' }, i === 0 ? 'First recorded step' : conv == null ? 'Step ratio —' : h('span', null, h('b', null, fmt.pct(conv)), ' relative to ', steps[i - 1].step)));
    }))
    : emptyState({ icon: 'funnel', title: 'No funnel data yet', text: 'Funnel steps appear once the app sends install and activation events.' });

  // Revenue chart
  const rev = Array.isArray(d.revenueSeries) ? d.revenueSeries : [];
  const revChart = rev.length
    ? chart({ type: 'line', labels: rev.map((r) => fmt.dateShort(r.date)), series: [{ label: 'Revenue', data: rev.map((r) => r.amountUsd ?? null), color: 'c1', fill: true }], yFormat: (v) => fmt.usdShort(v), ariaLabel: 'Revenue, last 30 days' })
    : emptyState({ icon: 'chart-line', title: 'No revenue recorded yet', text: notConnectedText(k.revenueUsd) || 'Revenue appears when the RevenueCat webhook delivers events.' });
  const revTotal = rev.reduce((a, r) => a + (r.amountUsd || 0), 0);

  // DAU chart
  const act = Array.isArray(d.activeSeries) ? d.activeSeries : [];
  const dauChart = act.length
    ? chart({ type: 'bar', labels: act.map((r) => fmt.dateShort(r.date)), series: [{ label: 'Daily active users', data: act.map((r) => r.dau ?? null), color: 'c2' }], yFormat: (v) => fmt.compact(v), ariaLabel: 'Daily active users, last 30 days' })
    : emptyState({ icon: 'chart-column', title: 'No activity data yet', text: 'Daily active users appear once the app sends events to /events.' });

  // Health
  const hl = d.health || {};
  const health = h('div', { class: 'health-pills' },
    healthPill('API', hl.api, '#/system'),
    healthPill('AI', hl.ai, '#/ai'),
    healthPill('Reports', hl.reports, '#/reports/health'),
    healthPill('Payments', hl.payments, '#/payments?tab=failed'),
    healthPill('FCM', hl.fcm, '#/notifications?tab=analytics'));

  // Alerts
  const alerts = Array.isArray(d.alerts) ? d.alerts : [];
  const alertList = alerts.length
    ? h('ul', { class: 'list' }, alerts.map((a) => h('li', null, h('a', { class: 'li-link', href: a.link && a.link.startsWith('#') ? a.link : `#${a.link || '/home'}` },
      h('span', { class: `sev ${a.severity}`, 'aria-label': a.severity }),
      h('div', { style: { minWidth: 0 } }, h('div', { class: 'li-title' }, a.title), a.detail ? h('div', { class: 'li-sub' }, a.detail) : null)))))
    : emptyState({ icon: 'circle-check', title: 'No alerts', text: 'Nothing needs attention right now.' });

  // Quick actions
  const qa = [
    ctx.can('notifications.write') && ['#/notifications?tab=campaigns&new=1', 'send', 'Send notification'],
    ctx.can('content.write') && ['#/content/new', 'square-pen', 'Create content'],
    ctx.can('reports.read') && ['#/reports?status=failed', 'file-x', 'View failed reports'],
    ctx.can('users.read') && ['#/users', 'search', 'Search user'],
  ].filter(Boolean);

  return h('div', { class: 'stack lg' },
    kpis,
    card({ title: 'Funnel', meta: 'Installs to Pro, selected range', body: funnel }),
    h('div', { class: 'grid split' },
      card({ title: 'Revenue', meta: rev.length ? `Last 30 days · ${fmt.usd(revTotal)}` : 'Last 30 days', tools: legend([['Gross revenue (USD)', 'c1']]), body: revChart }),
      card({ title: 'System status', tools: h('a', { href: '#/system', class: 'link-btn small' }, 'Details'), body: health })),
    h('div', { class: 'grid split' },
      card({ title: 'Daily active users', meta: 'Last 30 days', body: dauChart }),
      h('div', { class: 'stack' },
        card({ title: 'Alerts', meta: alerts.length ? `${alerts.length} open` : null, flush: true, body: alertList }),
        qa.length ? card({ title: 'Quick actions', flush: true, body: h('div', { class: 'quick-actions' }, qa.map(([href, ic, label]) => h('a', { class: 'qa', href }, icon(ic), label))) }) : null)),
  );
}
