import { h, icon, fmt, card, pageHead, tabs, clear, load, table, pagedTable, btn, chip, statusChip, input, select, confirmAction, toast, kv, skeletonTable, skeletonLines, emptyState, initials, DASH } from '../ui.js';
import { enc } from '../api.js';
import { dateInput } from '../common.js';

const TABS = [
  { key: 'admins', label: 'Admins & roles', icon: 'users-round' },
  { key: 'audit', label: 'Audit log', icon: 'scroll-text' },
  { key: 'sessions', label: 'Sessions', icon: 'monitor-smartphone' },
  { key: 'keys', label: 'API keys', icon: 'key-round' },
  { key: 'settings', label: 'Settings', icon: 'settings' },
];

export async function render(ctx) {
  const { el, query } = ctx;
  const visible = TABS.filter((t) => t.key !== 'audit' || ctx.can('audit.read'));
  const body = h('div');
  const initial = visible.some((t) => t.key === query.tab) ? query.tab : 'admins';
  const show = (key) => { ctx.setQuery({ tab: key }); clear(body); body.append({ admins, audit, sessions, keys, settings }[key](ctx)); };
  el.append(pageHead('Security', 'Who can use the Control Center, what they did, and the state of secrets.'), tabs(visible, initial, show), body);
  show(initial);
}

/* ---------------- admins ---------------- */

function admins(ctx) {
  const box = h('div');
  const isOwner = ctx.me.role === 'owner';
  const manage = ctx.can('security.manage');
  const reload = () => load(box, () => ctx.api.get('/security/admins'), (d) => {
    const roles = d.roles || [];
    const perms = d.permissions || [...new Set(roles.flatMap((r) => r.permissions || []))];
    const list = table([
      { key: 'email', label: 'Admin', render: (a) => h('div', { class: 'row', style: { gap: '10px', flexWrap: 'nowrap' } }, h('span', { class: 'avatar' }, initials(null, a.email)), h('div', null, h('div', { class: 'cell-main' }, a.email), h('div', { class: 'cell-sub' }, a.addedBy ? `added by ${a.addedBy}` : ''))) },
      { key: 'role', label: 'Role', render: (a) => (a.role === 'owner' ? chip(a.roleLabel || 'Owner', 'accent') : chip(a.roleLabel || fmt.label(a.role))) },
      { key: 'active', label: 'Status', render: (a) => statusChip(a.active ? 'active' : 'archived', a.active ? 'Active' : 'Deactivated'),
        sub: (a) => !a.active && a.revocation && a.revocation.status !== 'complete' ? 'Device sign-out still needs attention' : null },
      { key: 'addedAt', label: 'Added', render: (a) => fmt.date(a.addedAt) },
      { key: 'lastLoginAt', label: 'Last sign-in', render: (a) => fmt.rel(a.lastLoginAt) },
      { key: 'act', label: '', render: (a) => (manage && a.role !== 'owner'
        ? btn(a.active ? 'Deactivate' : a.revocation?.status === 'complete' ? 'Sign out devices' : 'Retry sign-out', { size: 'sm', kind: 'danger', onClick: () => deactivate(ctx, a, reload) }) : '') },
    ], d.items || [], { empty: { icon: 'users-round', title: 'Only the owner so far' } });

    const matrix = h('div', { class: 'table-wrap tall' }, h('table', { class: 'tbl compact matrix' },
      h('thead', null, h('tr', null, h('th', null, 'Permission'), roles.map((r) => h('th', { class: 'c' }, r.label)))),
      h('tbody', null, perms.map((p) => h('tr', null, h('td', null, h('code', null, p)), roles.map((r) => h('td', { class: 'c' }, (r.permissions || []).includes(p) ? h('span', { class: 'dotc', role: 'img', 'aria-label': `${r.label} has ${p}` }) : h('span', { class: 'sr-only' }, 'no'))))))));

    return h('div', { class: 'stack lg' },
      card({ title: 'Admins', tools: isOwner && manage ? btn('Add admin', { kind: 'primary', size: 'sm', icon: 'user-plus', onClick: () => addAdmin(ctx, roles, reload) }) : null, flush: true, body: list }),
      card({ title: 'Permission matrix', meta: 'Roles can be narrowed per admin, never widened', flush: true, body: roles.length ? matrix : emptyState({ title: 'No roles returned' }) }));
  }, { skeleton: () => skeletonTable(5, 6) });
  reload();
  return box;
}

async function addAdmin(ctx, roles, reload) {
  const email = input({ type: 'email', placeholder: 'name@gmail.com', autocomplete: 'off' });
  const role = select(roles.filter((r) => r.key !== 'owner').map((r) => ({ value: r.key, label: r.label })), 'support');
  const ok = await confirmAction({
    title: 'Add admin', iconName: 'user-plus', tone: 'warn', confirmLabel: 'Add admin',
    message: 'They sign in with this Google account. Access starts at their next sign-in.',
    fields: [{ name: 'email', label: 'Google account email', control: email }, { name: 'role', label: 'Role', control: role }],
    reason: true,
    onConfirm: ({ reason, values }) => {
      const e = values.email.trim().toLowerCase();
      if (!/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(e)) throw new Error('Enter a valid email address.');
      return ctx.api.post('/security/admins', { email: e, role: values.role, reason });
    },
  });
  if (ok) { toast('Admin added'); reload(); }
}

async function deactivate(ctx, a, reload) {
  const ok = await confirmAction({
    title: a.active ? `Deactivate ${a.email}?` : `Retry sign-out for ${a.email}?`, danger: true, iconName: 'user-x', confirmLabel: a.active ? 'Deactivate' : 'Retry sign-out',
    message: 'Dashboard access is disabled within 30 seconds as cached roles expire. Firebase account-wide sign-out also affects the app on their other devices.',
    reason: true,
    onConfirm: ({ reason }) => ctx.api.post(`/security/admins/${enc(a.email)}/deactivate`, { reason }),
  });
  if (ok) { toast(ok.status === 'complete' ? `Admin deactivated. ${ok.hint}` : `Admin access is disabled. ${ok.hint}`, ok.status === 'complete' ? 'ok' : 'bad', 9000); reload(); }
}

/* ---------------- audit ---------------- */

const ACTION_TEXT = {
  'users.block': 'blocked', 'users.unblock': 'unblocked', 'users.delete': 'soft-deleted', 'users.restore': 'restored', 'users.export': 'exported data of', 'users.reveal': 'revealed birth details of',
  'payments.grant': 'granted access to', 'payments.revoke': 'revoked a grant on', 'payments.resync': 'resynced entitlements of',
  'reports.retry': 'retried', 'reports.regenerate': 'regenerated', 'reports.cancel': 'cancelled',
  'paywall.update': 'changed', 'paywall.experiment.create': 'created experiment', 'paywall.experiment.start': 'started experiment', 'paywall.experiment.stop': 'stopped experiment',
  'flags.update': 'changed flag', 'flags.create': 'added flag', 'config.update': 'changed app configuration', 'content.publish': 'published', 'content.update': 'edited', 'content.create': 'created', 'content.archive': 'archived', 'content.schedule': 'scheduled',
  'notifications.send': 'sent campaign', 'notifications.test': 'sent a test notification', 'notifications.campaign.create': 'created campaign',
  'security.admin.add': 'added admin', 'security.admin.deactivate': 'deactivated admin', 'security.session.revoke': 'revoked sessions of', 'security.key.rotated': 'recorded rotation of',
  'data.purge': 'purged soft-deleted users',
};

function targetText(t) {
  if (!t) return '';
  const [kind, ...rest] = String(t).split(':');
  const id = rest.join(':');
  if (kind === 'paywall') return `the ${fmt.label(id)} paywall`;
  if (kind === 'user') return `user ${id.length > 14 ? `${id.slice(0, 12)}…` : id}`;
  if (kind === 'flag') return `“${id}”`;
  if (kind === 'report') return `report ${id.slice(0, 10)}`;
  return id || kind;
}

export function auditSentence(e) {
  const who = (e.actorEmail || 'someone').split('@')[0];
  const requested = { 'security.admin_deactivate': 'requested deactivation of', 'security.session_revoke': 'requested account-wide sign-out of' };
  const completed = { 'security.admin_deactivate.result': 'administrator deactivation', 'security.session_revoke.result': 'account-wide sign-out' };
  const verb = e.meta?.phase === 'requested' && requested[e.action] ? requested[e.action]
    : completed[e.action] ? `${e.meta?.status === 'complete' ? 'completed' : 'partially completed'} ${completed[e.action]} for`
    : ACTION_TEXT[e.action] || `did ${e.action}`;
  const target = targetText(e.target);
  return `${who} ${verb}${target && !/configuration|purged|test notification/.test(verb) ? ` ${target}` : ''}`;
}

function audit(ctx) {
  const actor = input({ placeholder: 'Admin email', 'aria-label': 'Actor' });
  const action = input({ placeholder: 'Action, e.g. users.block', 'aria-label': 'Action' });
  const target = input({ placeholder: 'Target, e.g. user:abc', 'aria-label': 'Target' });
  const from = dateInput('', { 'aria-label': 'From date' });
  const to = dateInput('', { 'aria-label': 'To date' });
  const read = () => ({ actor: actor.value.trim(), action: action.value.trim(), target: target.value.trim(), from: from.value, to: to.value });
  let f = read();
  const paged = pagedTable([
    { key: 'sentence', label: 'What happened', render: (e) => h('div', null, h('div', { class: 'cell-main' }, auditSentence(e), h('span', { class: 'muted' }, ` · ${fmt.time(e.at)}`)), e.reason ? h('div', { class: 'cell-sub' }, `“${e.reason}”`) : null), cls: 'wrap' },
    { key: 'at', label: 'When', render: (e) => h('span', { class: 'nowrap', title: e.at }, fmt.dateTime(e.at)) },
    { key: 'actor', label: 'Admin', render: (e) => e.actorEmail, sub: (e) => fmt.label(e.actorRole) },
    { key: 'action', label: 'Action', render: (e) => h('code', null, e.action) },
    { key: 'ip', label: 'IP / device', render: (e) => e.ip || DASH, sub: (e) => shortUa(e.userAgent) },
  ], (cursor) => ctx.api.get('/security/audit', { ...f, cursor, limit: 50 }), { empty: { icon: 'scroll-text', title: 'No audit entries match' } });
  const apply = () => { f = read(); paged.reload(); };
  [actor, action, target].forEach((c) => c.addEventListener('keydown', (e) => { if (e.key === 'Enter') apply(); }));
  [from, to].forEach((c) => c.addEventListener('change', apply));
  return card({ flush: true, body: h('div', null, h('div', { class: 'filters' }, actor, action, target, from, to, btn('Filter', { icon: 'funnel', onClick: apply })), paged.el) });
}

function shortUa(ua) {
  if (!ua) return null;
  const browser = /Edg\//.test(ua) ? 'Edge' : /Chrome\//.test(ua) ? 'Chrome' : /Firefox\//.test(ua) ? 'Firefox' : /Safari\//.test(ua) ? 'Safari' : 'Browser';
  const os = /Windows/.test(ua) ? 'Windows' : /Mac OS X/.test(ua) ? 'macOS' : /Android/.test(ua) ? 'Android' : /iPhone|iPad/.test(ua) ? 'iOS' : /Linux/.test(ua) ? 'Linux' : '';
  return `${browser}${os ? ` on ${os}` : ''}`;
}

/* ---------------- sessions ---------------- */

function sessions(ctx) {
  const box = h('div');
  const manage = ctx.can('security.manage');
  const reload = () => load(box, () => ctx.api.get('/security/sessions'), (d) => table([
    { key: 'email', label: 'Admin', render: (s) => h('div', null, h('div', { class: 'cell-main' }, s.email, s.current ? h('span', { class: 'chip accent', style: { marginLeft: '8px' } }, 'This session') : null)) },
    { key: 'device', label: 'Device', render: (s) => shortUa(s.userAgent) || DASH, sub: (s) => s.ip },
    { key: 'startedAt', label: 'Started', render: (s) => fmt.dateTime(s.startedAt) },
    { key: 'lastSeenAt', label: 'Last seen', render: (s) => fmt.rel(s.lastSeenAt) },
    { key: 'revokedAt', label: 'Last sign-out recorded', render: (s) => fmt.dateTime(s.revokedAt) },
    { key: 'act', label: '', render: (s) => (manage && !s.current && s.uid ? btn('Revoke', { size: 'sm', kind: 'danger', onClick: () => revoke(ctx, s, reload) }) : '') },
  ], d.items || [], { empty: { icon: 'monitor-smartphone', title: 'No sessions recorded' } }), { skeleton: () => skeletonTable(4, 5) });
  reload();
  return card({ title: 'Recorded sessions', meta: 'Observed dashboard visits, not a live list of valid tokens. Revoking signs the Firebase account out across devices.', flush: true, body: box });
}

async function revoke(ctx, s, reload) {
  const ok = await confirmAction({
    title: `Revoke sessions for ${s.email}?`, danger: true, iconName: 'log-out', confirmLabel: 'Revoke',
    message: 'This signs the Firebase account out across app and dashboard devices. Every device must sign in again.', reason: true,
    onConfirm: ({ reason }) => ctx.api.post(`/security/sessions/${enc(s.uid)}/revoke`, { reason }),
  });
  if (ok) { toast(ok.hint || 'Sign-out result recorded', ok.status === 'complete' ? 'ok' : 'bad', 9000); reload(); }
}

/* ---------------- keys ---------------- */

function keys(ctx) {
  const box = h('div');
  const manage = ctx.can('security.manage');
  const reload = () => load(box, () => ctx.api.get('/security/keys'), (d) => table([
    { key: 'name', label: 'Secret', render: (k) => h('code', null, k.name), sub: (k) => k.purpose },
    { key: 'configured', label: 'Status', render: (k) => (k.configured ? chip('Configured', 'ok', true) : chip('Missing', 'bad', true)) },
    { key: 'lastRotatedAt', label: 'Last rotated', render: (k) => (k.lastRotatedAt ? fmt.date(k.lastRotatedAt) : 'Never recorded') },
    { key: 'due', label: 'Rotation due', render: (k) => {
      if (!k.rotationDueAt) return DASH;
      const overdue = new Date(k.rotationDueAt).getTime() < Date.now();
      return overdue ? chip(`Overdue · ${fmt.date(k.rotationDueAt)}`, 'warn', true) : fmt.date(k.rotationDueAt);
    } },
    { key: 'act', label: '', render: (k) => (manage ? btn('Mark rotated', { size: 'sm', icon: 'rotate-cw', onClick: () => markRotated(ctx, k, reload) }) : '') },
  ], d.items || [], { empty: { icon: 'key-round', title: 'No secrets listed' } }), { skeleton: () => skeletonTable(5, 5) });
  reload();
  return h('div', { class: 'stack' },
    h('div', { class: 'notice' }, icon('lock'), h('div', null, 'Secret values are never shown here. Rotate with ', h('code', null, 'firebase functions:secrets:set NAME'), ', redeploy functions, then record it below.')),
    card({ flush: true, body: box }));
}

async function markRotated(ctx, k, reload) {
  const ok = await confirmAction({
    title: `Record rotation of ${k.name}?`, iconName: 'key-round', confirmLabel: 'Record rotation',
    message: 'Only record this after the new value is set and functions are redeployed.', reason: true,
    onConfirm: ({ reason }) => ctx.api.post(`/security/keys/${enc(k.name)}/rotated`, { reason }),
  });
  if (ok) { toast('Rotation recorded'); reload(); }
}

/* ---------------- settings ---------------- */

function settings(ctx) {
  const box = h('div');
  load(box, () => ctx.api.get('/security/settings'), (s) => h('div', { class: 'grid cols-2' },
    card({ title: 'Sign-in policy', body: h('div', null,
      kv([
        ['Two-step verification', s.mfaRequired ? chip('Required', 'ok', true) : chip('Not required', 'warn', true)],
        ['Session length', s.sessionHours != null ? `${s.sessionHours} hours` : DASH],
        ['Sensitive actions', 'Need a sign-in within the last 15 minutes'],
      ]),
      h('p', { class: 'small muted mt-2' }, 'Set with the ', h('code', null, 'ADMIN_REQUIRE_MFA'), ' and ', h('code', null, 'ADMIN_SESSION_HOURS'), ' function environment variables, then redeploy. They cannot be changed from the browser on purpose.')) }),
    card({ title: 'Rate limits', body: s.rateLimits && typeof s.rateLimits === 'object' && Object.keys(s.rateLimits).length
      ? kv(Object.entries(s.rateLimits).map(([k, v]) => [fmt.label(k), typeof v === 'object' ? JSON.stringify(v) : String(v)]))
      : h('p', { class: 'muted' }, 'No rate limits reported.') })), { skeleton: () => skeletonLines(6) });
  return box;
}
