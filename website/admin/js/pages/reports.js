import { h, icon, fmt, card, pageHead, pagedTable, select, statusChip, chip, openDrawer, kv, load, btn, confirmAction, toast, openModal, emptyState, skeletonLines, idCell, DASH } from '../ui.js';
import { enc } from '../api.js';
import { userCell, reportFlow, reportTypeLabel, dateInput } from '../common.js';

export function reportsTabs(active) {
  return h('div', { class: 'tabs', role: 'tablist' },
    h('a', { href: '#/reports', role: 'tab', 'aria-selected': String(active === 'jobs') }, icon('list', 'sm'), 'Jobs'),
    h('a', { href: '#/reports/health', role: 'tab', 'aria-selected': String(active === 'health') }, icon('heart-pulse', 'sm'), 'Health'));
}

const DELIVERY_TONE = { delivered: 'ok', pending: 'warn', failed: 'bad', cancelled: 'neutral' };

export async function render(ctx) {
  const { el, api, query } = ctx;
  const type = select([{ value: '', label: 'All reports' }, { value: 'compatibility', label: 'Compatibility' }, { value: 'natal', label: 'Natal chart' }, { value: 'forecast2027', label: 'Forecast 2027' }, { value: 'partner_change', label: 'Partner change' }], query.type || '', { 'aria-label': 'Report type' });
  const status = select([{ value: '', label: 'Any status' }, ...['queued', 'generating', 'generated', 'delivered', 'failed', 'cancelled', 'stuck'].map((s) => ({ value: s, label: fmt.label(s) }))], query.status || '', { 'aria-label': 'Status' });
  const from = dateInput(query.from, { 'aria-label': 'From date' });
  const to = dateInput(query.to, { 'aria-label': 'To date' });
  const read = () => ({ type: type.value, status: status.value, from: from.value, to: to.value });
  let f = read();

  const cols = [
    { key: 'user', label: 'User', render: (j) => userCell(j.uid, j.userEmail) },
    { key: 'type', label: 'Report', render: (j) => reportTypeLabel(j.type), sub: (j) => (j.attempts > 1 ? `${j.attempts} attempts` : null) },
    { key: 'status', label: 'Status', render: (j) => statusChip(j.status) },
    { key: 'createdAt', label: 'Created', render: (j) => h('span', { class: 'nowrap', title: j.createdAt || '' }, fmt.dateTime(j.createdAt)) },
    { key: 'paid', label: 'Paid', render: (j) => (j.paid ? chip('Paid', 'accent') : chip('Free')) },
    { key: 'generationMs', label: 'Generation', num: true, render: (j) => fmt.dur(j.generationMs) },
    { key: 'delivery', label: 'Delivery', render: (j) => chip(fmt.label(j.delivery || 'pending'), DELIVERY_TONE[j.delivery] || '', true) },
  ];
  const paged = pagedTable(cols, (cursor) => api.get('/reports', { ...f, cursor, limit: 50 }), {
    onRowClick: (j) => openJob(ctx, j.id, () => paged.reload()),
    rowLabel: (j) => `Open ${reportTypeLabel(j.type)} report for ${j.userEmail || j.uid}`,
    empty: { icon: 'file-text', title: 'No report jobs match', text: 'Change the filters, or wait for users to buy reports.' },
  });
  const apply = () => { f = read(); ctx.setQuery(f); paged.reload(); };
  [type, status, from, to].forEach((c) => c.addEventListener('change', apply));

  el.append(
    pageHead('Reports', 'Paid and free report jobs: Queued → Generating → Generated → Delivered.'),
    reportsTabs('jobs'),
    card({ flush: true, body: h('div', null, h('div', { class: 'filters' }, type, status, h('span', { class: 'small muted' }, 'From'), from, h('span', { class: 'small muted' }, 'to'), to), paged.el) }));

  if (query.job) openJob(ctx, query.job, () => paged.reload());
}

function openJob(ctx, id, onChange) {
  ctx.setQuery({ job: id });
  const d = openDrawer({ title: 'Report job', body: skeletonLines(10), onClose: () => ctx.setQuery({ job: '' }) });
  const reload = () => load(d.el.querySelector('.drawer-body'), () => ctx.api.get(`/reports/${enc(id)}`), (j) => {
    d.setTitle(`${reportTypeLabel(j.type)} · ${j.userEmail || j.uid || ''}`);
    const acts = [];
    if (ctx.can('reports.manage')) {
      if (j.capabilities?.serverRetry && (j.status === 'failed' || j.status === 'cancelled')) acts.push(btn('Retry', { icon: 'rotate-cw', kind: 'primary', onClick: () => act('retry') }));
      if (j.capabilities?.serverRetry && ['generated', 'delivered', 'failed'].includes(j.status)) acts.push(btn('Regenerate', { icon: 'refresh-cw', onClick: () => act('regenerate') }));
      if (j.status === 'queued' || j.status === 'generating') acts.push(btn('Cancel job', { icon: 'circle-x', kind: 'danger', onClick: () => act('cancel') }));
    }
    acts.push(btn('View content', { icon: 'file-text', onClick: () => viewContent(ctx, id) }));
    d.setFooter(...acts);
    const logs = Array.isArray(j.logs) ? j.logs : [];
    return h('div', { class: 'stack lg' },
      reportFlow(j.status),
      j.capabilities?.sourceNote ? h('p', { class: 'notice' }, j.capabilities.sourceNote) : null,
      j.error ? h('div', { class: 'notice bad' }, icon('circle-alert'), h('div', null, h('strong', null, 'Error: '), j.error)) : null,
      kv([
        ['Job ID', idCell(j.id, { len: 18 })],
        ['User', j.uid ? h('a', { href: `#/users/${enc(j.uid)}`, class: 'link-btn' }, j.userEmail || j.uid) : DASH],
        ['Paid', j.paid ? 'Yes' : 'No'],
        ['Created', fmt.dateTime(j.createdAt)],
        ['Updated', fmt.dateTime(j.updatedAt)],
        ['Generation time', fmt.dur(j.generationMs)],
        ['Delivery', fmt.label(j.delivery)],
        ['Attempts', fmt.num(j.attempts)],
        ['Model', j.model ? h('code', null, j.model) : null],
        ['Prompt version', j.promptVersion ? h('code', null, j.promptVersion) : null],
        ['Engine version', j.engineVersion ? h('code', null, j.engineVersion) : null],
        ['Recorded model cost estimate', fmt.usdMicro(j.costUsd)],
        ['Retry inputs available until', fmt.dateTime(j.capabilities?.sourceExpiresAt)],
      ]),
      h('div', null, h('div', { class: 'field-label', style: { marginBottom: '6px' } }, 'Input summary'),
        j.input ? h('pre', { class: 'json' }, JSON.stringify(j.input, null, 2)) : h('p', { class: 'muted small' }, 'No input summary stored.')),
      h('div', null, h('div', { class: 'field-label', style: { marginBottom: '6px' } }, `Logs (${logs.length})`),
        logs.length ? h('div', { class: 'logs', role: 'log' }, logs.map((l) => h('div', { class: `lv-${l.level}` }, h('time', null, fmt.time(l.at)), `[${l.level}] `, l.message))) : h('p', { class: 'muted small' }, 'No logs.')));
  }, { skeleton: () => skeletonLines(10) });

  const act = async (kind) => {
    const labels = { retry: ['Retry this report?', 'Runs generation now with the original inputs, reusing completed parts. No additional purchase is taken.'], regenerate: ['Regenerate this report?', 'Writes a fresh version now. The previous saved report is kept if generation fails. Updated app versions refresh on the next online open; exported PDFs stay unchanged.'], cancel: ['Cancel this job?', 'Stops further generation and publication. An in-flight provider call can take a few seconds to stop and may already have incurred a charge. Any previously completed report stays available.'] };
    const res = await confirmAction({
      title: labels[kind][0], message: labels[kind][1], reason: true, danger: kind === 'cancel',
      iconName: kind === 'cancel' ? 'circle-x' : 'rotate-cw', confirmLabel: fmt.label(kind),
      onConfirm: ({ reason }) => ctx.api.post(`/reports/${enc(id)}/${kind}`, { reason }),
    });
    if (res) { toast(res.message || (kind === 'cancel' ? 'Report cancelled' : 'Report generated')); reload(); onChange(); }
  };
  reload();
}

async function viewContent(ctx, id) {
  const body = h('div');
  openModal({ title: 'Report content', iconName: 'file-text', wide: true, body });
  load(body, () => ctx.api.get(`/reports/${enc(id)}/content`), (c) => {
    if (c.status === 'not_stored' || !Array.isArray(c.sections)) return emptyState({ icon: 'file-question-mark', title: 'Content not stored', text: 'This report’s text was not kept on the server.' });
    return h('div', { class: 'stack' }, c.sections.map((s) => h('section', null,
      h('h3', { style: { fontSize: '14px', color: 'var(--text)' } }, s.title || s.heading || ''),
      h('p', { style: { whiteSpace: 'pre-wrap', marginTop: '4px' } }, typeof s === 'string' ? s : s.body || s.text || JSON.stringify(s)))));
  }, { skeleton: () => skeletonLines(8) });
}

