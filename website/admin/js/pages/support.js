import { h, icon, fmt, card, pageHead, load, input, btn, table, emptyState, statusChip, skeletonLines, initials } from '../ui.js';
import { enc } from '../api.js';
import { timelineList } from './user.js';

const VERDICT = { ok: ['OK', 'ok', 'circle-check'], problem: ['Problem', 'bad', 'circle-x'], unknown: ['Unknown', 'neutral', 'circle-help'] };

export async function render(ctx) {
  const { el, api, params } = ctx;
  const uid = params.uid || '';

  const q = input({ type: 'search', placeholder: 'Email, name or user ID', 'aria-label': 'Find user', 'data-page-search': '' });
  const results = h('div');
  const find = () => {
    const term = q.value.trim();
    if (!term) return;
    load(results, () => api.get('/users', { q: term, field: 'any', limit: 8 }), (d) => table([
      { key: 'u', label: 'User', render: (u) => h('div', { class: 'row', style: { gap: '10px', flexWrap: 'nowrap' } }, h('span', { class: 'avatar' }, initials(u.name, u.email)), h('div', null, h('div', { class: 'cell-main' }, u.name || u.email || u.uid), h('div', { class: 'cell-sub' }, u.email || u.uid))) },
      { key: 'status', label: 'Status', render: (u) => statusChip(u.status) },
      { key: 'last', label: 'Last active', render: (u) => fmt.rel(u.lastActiveAt) },
      { key: 'go', label: '', render: () => h('span', { class: 'link-btn small' }, 'Diagnose →') },
    ], d.items || [], { onRowClick: (u) => ctx.navigate(`/support/${enc(u.uid)}`), rowLabel: (u) => `Diagnose ${u.email || u.uid}`, empty: { icon: 'search', title: 'No matching users' } }), { skeleton: () => skeletonLines(3) });
  };
  q.addEventListener('keydown', (e) => { if (e.key === 'Enter') find(); });

  el.append(pageHead('Support', 'Find a user, then see why something did or did not happen for them.'),
    card({ flush: true, body: h('div', null, h('div', { class: 'filters', role: 'search' }, h('div', { class: 'grow' }, q), btn('Find user', { kind: 'primary', icon: 'search', onClick: find })), results) }));

  if (!uid) {
    results.append(emptyState({ icon: 'stethoscope', title: 'Search for a user to start', text: 'The diagnosis checks Pro activation, report generation, paid report access, and campaign notification evidence.' }));
    if (window.matchMedia('(min-width: 900px)').matches) setTimeout(() => q.focus(), 50);
    return;
  }

  ctx.setTitle(`Diagnosis · ${uid.length > 16 ? `${uid.slice(0, 14)}…` : uid}`);
  const diag = h('div', { class: 'mt-3' });
  el.append(diag);
  load(diag, () => api.get(`/support/diagnose/${enc(uid)}`), (d) => {
    const checks = Array.isArray(d.checks) ? d.checks : [];
    const problems = checks.filter((c) => c.verdict === 'problem').length;
    const unknown = checks.filter((c) => c.verdict === 'unknown').length;
    return h('div', { class: 'grid split' },
      card({
        title: 'Diagnosis',
        meta: checks.length ? `${problems} problem${problems === 1 ? '' : 's'} · ${unknown} check${unknown === 1 ? '' : 's'} inconclusive` : null,
        tools: ctx.can('users.read') ? btn('Open user', { size: 'sm', icon: 'user', href: `#/users/${enc(uid)}` }) : null,
        flush: true,
        body: checks.length ? h('ul', { class: 'checklist' }, checks.map((c) => {
          const [label, tone, ic] = VERDICT[c.verdict] || VERDICT.unknown;
          return h('li', null,
            h('span', { class: `chip ${tone}`, style: { alignSelf: 'start' } }, icon(ic, 'sm'), label),
            h('div', { class: 'q' }, c.question),
            c.explanation ? h('div', { class: 'exp' }, c.explanation) : null,
            (c.evidence || []).length ? h('ul', { class: 'evidence' }, c.evidence.map((x) => h('li', null, x))) : null);
        })) : emptyState({ icon: 'stethoscope', title: 'No checks returned' }),
      }),
      card({ title: 'Timeline', meta: 'Up to 100 newest recorded events', body: timelineList(d.timeline || []) }));
  }, { skeleton: () => h('div', { class: 'grid split' }, skeletonLines(8), skeletonLines(8)) });
}

