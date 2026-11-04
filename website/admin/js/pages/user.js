import { h, icon, fmt, card, load, replace, clear, kv, tabs, btn, statusChip, chip, table, emptyState, confirmAction, openModal, toast, toastError, initials, downloadJson, skeletonLines, select, input, idCell, DASH } from '../ui.js';
import { enc } from '../api.js';
import { purchaseColumns, reportTypeLabel } from '../common.js';
import { openLog } from './ask-logs.js';

const TABS = [
  { key: 'account', label: 'Account', icon: 'user' },
  { key: 'astrology', label: 'Astrology', icon: 'orbit' },
  { key: 'behavior', label: 'Behavior', icon: 'mouse-pointer-click' },
  { key: 'questions', label: 'Questions', icon: 'messages-square', perm: 'ai.logs.read' },
  { key: 'journal', label: 'Journal', icon: 'book-open' },
  { key: 'monetization', label: 'Monetization', icon: 'wallet' },
  { key: 'support', label: 'Support', icon: 'life-buoy' },
  { key: 'timeline', label: 'Timeline', icon: 'list' },
];

export async function render(ctx) {
  const { el, api, params } = ctx;
  const uid = params.uid;
  const wrap = h('div');
  el.append(wrap);
  const reload = () => load(wrap, () => api.get(`/users/${enc(uid)}`), (d) => view(ctx, uid, d, reload), {
    skeleton: () => h('div', { class: 'stack' }, h('div', { class: 'skel', style: { height: '48px', width: '320px' } }), skeletonLines(8)),
  });
  reload();
}

function view(ctx, uid, d, reload) {
  const a = d.account || {};
  ctx.setTitle(a.name || a.email || uid);
  const isOwnerish = ctx.me.role === 'owner' || ctx.me.role === 'super_admin';
  const actions = [];
  if (ctx.can('users.block')) {
    actions.push(a.status === 'blocked'
      ? btn('Unblock', { icon: 'lock-open', onClick: () => blockToggle(ctx, uid, false, reload) })
      : a.status !== 'deleted' ? btn('Block', { icon: 'ban', onClick: () => blockToggle(ctx, uid, true, reload) }) : null);
  }
  if (ctx.can('payments.manage')) {
    actions.push(btn('Verify entitlement', { icon: 'badge-check', onClick: (e) => verify(ctx, uid, e.currentTarget) }));
    actions.push(btn('Resync', { icon: 'refresh-cw', onClick: () => resync(ctx, uid, reload) }));
  }
  if (ctx.can('payments.grant') && isOwnerish) actions.push(btn('Manual grant', { icon: 'gift', onClick: () => grant(ctx, uid, reload) }));
  if (ctx.can('users.export')) actions.push(btn('Export data', { icon: 'download', onClick: () => exportData(ctx, uid) }));
  if (ctx.can('users.delete')) {
    actions.push(a.status === 'deleted'
      ? btn('Restore', { icon: 'undo-2', onClick: () => restore(ctx, uid, reload) })
      : btn('Soft delete', { icon: 'trash', kind: 'danger', onClick: () => softDelete(ctx, uid, reload) }));
  }
  if (ctx.can('support.read')) actions.push(btn('Diagnose', { icon: 'stethoscope', kind: 'ghost', href: `#/support/${enc(uid)}` }));

  const header = h('div', { class: 'page-head' },
    h('div', { class: 'user-head' },
      h('span', { class: 'avatar', 'aria-hidden': 'true' }, initials(a.name, a.email)),
      h('div', { style: { minWidth: 0 } },
        h('h1', { class: 'ellipsis' }, a.name || a.email || uid),
        h('div', { class: 'row', style: { gap: '8px', marginTop: '4px' } },
          a.email ? h('span', { class: 'small muted' }, a.email) : null,
          statusChip(a.status),
          d.monetization?.entitlements?.isPro ? chip('Pro', 'accent', true) : null,
          h('span', { class: 'small muted' }, 'UID'), idCell(uid, { len: 14 })))),
    h('div', { class: 'tools' }, actions.filter(Boolean)));

  const tabBody = h('div');
  const shown = TABS.filter((t) => !t.perm || ctx.can(t.perm));
  const initial = shown.some((t) => t.key === ctx.query.tab) ? ctx.query.tab : 'account';
  const show = (key) => {
    ctx.setQuery({ tab: key });
    clear(tabBody);
    const fn = { account, astrology, behavior, questions, journal, monetization, support, timeline }[key];
    const out = fn(ctx, uid, d);
    if (out) tabBody.append(out);
  };
  const t = tabs(shown, initial, show);
  const out = h('div', null,
    header,
    a.status === 'blocked' ? h('div', { class: 'notice bad', style: { marginBottom: '16px' } }, icon('ban'), h('div', null, h('strong', null, 'Blocked. '), a.blockedReason || 'No reason recorded.')) : null,
    a.status === 'deleted' ? h('div', { class: 'notice warn', style: { marginBottom: '16px' } }, icon('trash'), h('div', null, h('strong', null, 'Soft-deleted. '), 'The account will be permanently removed after its grace period unless restored.')) : null,
    t, tabBody);
  show(initial);
  return out;
}

/* ---------------- tabs ---------------- */

function account(ctx, uid, d) {
  const a = d.account || {};
  return h('div', { class: 'grid cols-2' },
    card({ title: 'Account', body: kv([
      ['Name', a.name], ['Email', a.email], ['User ID', h('code', null, uid)], ['Status', statusChip(a.status)],
      ['Signed up', fmt.dateTime(a.signupAt)], ['Last active', a.lastActiveAt ? `${fmt.dateTime(a.lastActiveAt)} (${fmt.rel(a.lastActiveAt)})` : null],
    ]) }),
    card({ title: 'Device', body: kv([
      ['Device', a.device], ['Platform', fmt.label(a.platform)], ['App version', a.appVersion], ['Country', a.country],
    ]) }));
}

function astrology(ctx, uid, d) {
  const s = d.astrology || {};
  const revealArea = h('div');
  const hiddenBox = () => h('div', { class: 'reveal-box' },
    h('div', { class: 'row', style: { gap: '12px', flexWrap: 'nowrap' } },
      h('div', { class: 'ico', style: { width: '36px', height: '36px', borderRadius: '10px', display: 'grid', placeItems: 'center', background: 'var(--surface-2)' } }, icon('eye-off')),
      h('div', null, h('div', { class: 'strong' }, 'Birth date, time and place are hidden'), h('div', { class: 'small muted' }, 'Revealing them needs a reason and is recorded in the audit log.'))),
    ctx.can('users.pii')
      ? btn('Reveal birth details', { icon: 'eye', onClick: () => reveal() })
      : h('span', { class: 'small muted' }, 'Your role cannot reveal birth details.'));
  const reveal = async () => {
    const res = await confirmAction({
      title: 'Reveal birth details?',
      iconName: 'eye',
      tone: 'warn',
      message: h('div', { class: 'notice warn' }, icon('shield-alert'), h('div', null, 'This access is ', h('strong', null, 'logged'), ' with your account, the reason, your IP and device. Only reveal when you need it to help this user.')),
      reason: {
        label: 'Reason',
        placeholder: 'e.g. User reported a wrong ascendant in ticket #123',
        quick: ['User support inquiry', 'Chart data verification', 'Ascendant check'],
      },
      confirmLabel: 'Reveal',
      onConfirm: ({ reason }) => ctx.api.post(`/users/${enc(uid)}/reveal`, { reason }),
    });
    if (!res || res === true) return;
    replace(revealArea, h('div', { class: 'reveal-box', style: { borderStyle: 'solid' } },
      kv([
        ['Birth date', res.birthDate || 'Not specified'],
        ['Birth time', res.birthTime || 'Not specified'],
        ['Birth place', res.birthPlace || 'Not specified'],
      ]),
      btn('Hide', { icon: 'eye-off', onClick: () => replace(revealArea, hiddenBox()) })));
    const t = setTimeout(() => { if (revealArea.isConnected) replace(revealArea, hiddenBox()); }, 120000);
    ctx.onCleanup(() => clearTimeout(t));
  };
  revealArea.append(hiddenBox());
  return h('div', { class: 'stack' },
    card({ title: 'Chart', body: kv([
      ['Birth profile', s.hasBirthProfile ? chip('Saved', 'ok', true) : chip('Not created', 'warn', true)],
      ['Chart status', statusChip(s.chartStatus)],
      ['Sun sign', s.zodiacSign],
    ]) }),
    card({ title: 'Birth details', meta: 'Personal data', body: revealArea }));
}

function behavior(ctx, uid, d) {
  const b = d.behavior || {};
  const n = b.notificationInteractions || {};
  const feats = Array.isArray(b.featuresUsed) ? b.featuresUsed : [];
  return h('div', { class: 'stack' },
    h('div', { class: 'grid kpis' },
      mini('Last session', b.lastSessionAt ? fmt.rel(b.lastSessionAt) : DASH),
      mini('Questions asked', fmt.num(b.questionsAsked)),
      mini('Reports generated', fmt.num(b.reportsGenerated)),
      mini('Notifications opened', n.received != null ? `${fmt.num(n.opened)} / ${fmt.num(n.received)}` : DASH)),
    card({ title: 'Features used', flush: true, body: table([
      { key: 'feature', label: 'Feature', render: (f) => fmt.label(f.feature) },
      { key: 'count', label: 'Uses', num: true, render: (f) => fmt.num(f.count) },
      { key: 'lastAt', label: 'Last used', render: (f) => fmt.rel(f.lastAt) },
    ], [...feats].sort((x, y) => (y.count || 0) - (x.count || 0)), { empty: { icon: 'mouse-pointer-click', title: 'No feature usage recorded yet' } }) }));
}

function mini(label, value) {
  return h('div', { class: 'card kpi compact' }, h('div', { class: 'kpi-label' }, label), h('div', { class: 'kpi-value' }, value));
}

function questions(ctx, uid) {
  const body = h('div');
  load(body, () => ctx.api.get('/ai/logs', { uid, range: '30d' }), (d) => table([
    { key: 'at', label: 'Time', render: (r) => fmt.dateTime(r.at), sub: (r) => fmt.rel(r.at) },
    { key: 'question', label: 'Question', cls: 'wrap', render: (r) => r.question, sub: (r) => [fmt.label(r.plan), r.language, r.depth].filter(Boolean).join(' · ') },
    { key: 'status', label: 'Status', render: (r) => statusChip(r.status) },
  ], d.items || [], { empty: { icon: 'messages-square', title: 'No questions in the last 30 days', text: 'Ask questions are kept for 30 days.' },
    onRowClick: (r) => openLog(ctx, r.id), rowLabel: (r) => `Read question and answer: ${r.question}` }));
  return card({ title: 'Questions asked', meta: 'Last 30 days · tap a question to read the answer · access is audited', flush: true, body });
}

function journal(ctx, uid) {
  const base = `/users/${enc(uid)}/journal`;
  const body = h('div', { class: 'stack' });
  const count = h('span', { class: 'small muted', role: 'status' });
  let items = [];
  let cursor = null;
  let alive = true;
  let migrationWarning;
  ctx.onCleanup(() => { alive = false; });
  const more = btn('Load more entries', { icon: 'chevron-down', onClick: () => fetchPage(false) });
  const readEntry = async (entry, revisionId) => {
    revisionId ||= entry.revisionId; // Keep all pages on one version if another device edits.
    const reading = h('div', { class: 'stack' }, skeletonLines(5));
    const modal = openModal({ title: 'Journal entry', iconName: 'book-open', body: reading, wide: true });
    try {
      let payload = '';
      let chunk = 0;
      let result;
      do {
        result = await ctx.api.get(`${base}/${enc(entry.key)}`, { revisionId, chunk });
        payload += result.payload;
        chunk = result.nextChunk;
      } while (chunk != null && reading.isConnected);
      if (!reading.isConnected || chunk != null) return;
      if (result.deleted) {
        replace(reading, h('p', { class: 'muted' }, 'This saved version records the deletion of this entry.'));
      } else {
        const digest = Array.from(new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(payload))))
          .map((n) => n.toString(16).padStart(2, '0')).join('');
        if (digest !== result.payloadHash) throw new Error('The journal could not be fully loaded. Please retry.');
        const [saved] = JSON.parse(payload);
        replace(reading,
          kv([['Written', saved.dateIso?.replace('T', ' ')], ['Mood', fmt.label(saved.moodName)], ['Synced', fmt.dateTime(entry.updatedAt)]]),
          saved.astrologicalContext ? h('p', { class: 'small muted', style: { whiteSpace: 'pre-wrap' } }, saved.astrologicalContext) : null,
          h('div', { style: { whiteSpace: 'pre-wrap', overflowWrap: 'anywhere', lineHeight: '1.8', fontSize: '16px' } }, saved.content));
      }
      const history = h('div');
      reading.append(btn('Saved versions', { kind: 'ghost', icon: 'history', onClick: () => {
        load(history, () => ctx.api.get(`${base}/${enc(entry.key)}/versions`), (data) => table([
          { key: 'updatedAt', label: 'Saved', render: (v) => fmt.dateTime(v.updatedAt) },
          { key: 'source', label: 'Source', render: (v) => v.deleted ? 'Deleted' : fmt.label(v.source) },
          { key: 'read', label: '', render: (v) => btn('Read version', { size: 'sm', onClick: () => readEntry(entry, v.revisionId) }) },
        ], data.items || []));
      } }), history);
    } catch (error) {
      replace(reading, emptyState({ icon: 'triangle-alert', title: 'Journal could not load', text: error.message }),
        btn('Retry', { onClick: () => { modal.close(); readEntry(entry, revisionId); } }));
    }
  };
  const paint = () => {
    count.textContent = `${items.length} saved ${items.length === 1 ? 'entry' : 'entries'} loaded`;
    replace(body, migrationWarning ? h('p', { class: 'small muted', role: 'status' }, migrationWarning) : null, table([
      { key: 'dateIso', label: 'Written', render: (e) => e.dateIso ? e.dateIso.replace('T', ' ') : DASH },
      { key: 'moodName', label: 'Mood', render: (e) => fmt.label(e.moodName) },
      { key: 'excerpt', label: 'Words', cls: 'wrap', render: (e) => e.deleted ? chip('Deleted', 'warn') : e.excerpt || DASH },
      { key: 'updatedAt', label: 'Last synced', render: (e) => fmt.dateTime(e.updatedAt) },
      { key: 'read', label: '', render: (e) => btn('Read entry', { icon: 'book-open', size: 'sm', onClick: () => readEntry(e) }) },
    ], [...items].sort((a, b) => (b.dateIso || '').localeCompare(a.dateIso || '')), {
      empty: { icon: 'book-open', title: 'No journal entries backed up yet', text: 'Saved entries appear here after the user’s device syncs with Firebase.' },
    }), cursor ? more : null);
  };
  const fetchPage = async (reset) => {
    more.disabled = true;
    try {
      const data = await ctx.api.get(base, { cursor: reset ? null : cursor, limit: 20 });
      if (!alive) return;
      items = reset ? data.items : [...items, ...data.items];
      cursor = data.nextCursor;
      migrationWarning = data.migrationWarning;
      paint();
    } catch (error) { if (alive) replace(body, emptyState({ icon: 'triangle-alert', title: 'Journal backup unavailable', text: error.message }), btn('Retry', { onClick: () => fetchPage(true) })); }
    finally { more.disabled = false; }
  };
  body.append(skeletonLines(5));
  fetchPage(true);
  return card({ title: 'Journal', meta: count, tools: btn('Refresh', { icon: 'refresh-cw', onClick: () => fetchPage(true) }), body });
}

function monetization(ctx, uid, d) {
  const m = d.monetization || {};
  const s = m.activeSubscription;
  const rcBtn = btn('Open in RevenueCat', { icon: 'external-link', size: 'sm', onClick: async (e) => {
    const b = e.currentTarget;
    b.disabled = true;
    try {
      const { url } = await ctx.api.get(`/payments/revenuecat-link/${enc(uid)}`);
      if (url && /^https:\/\//.test(url)) window.open(url, '_blank', 'noopener,noreferrer');
      else toast('No RevenueCat link available.', 'bad');
    } catch (err) { toastError(err); } finally { b.disabled = false; }
  } });
  return h('div', { class: 'stack' },
    h('div', { class: 'grid cols-2' },
      card({ title: 'Subscription record', tools: ctx.can('payments.read') ? rcBtn : null, body: h('div', null, s
        ? kv([['Product', s.productId], ['Period', fmt.label(s.period)], ['Status', fmt.label(s.status)], ['Expires', fmt.dateTime(s.expiresAt)], ['Renews', typeof s.willRenew === 'boolean' ? (s.willRenew ? 'Yes' : 'No — will not renew') : 'Unknown']])
        : h('p', { class: 'muted' }, 'No active subscription recorded.'), m.subscriptionHint ? h('p', { class: 'small muted mt-1' }, m.subscriptionHint) : null) }),
      card({ title: 'Totals', body: h('div', null, kv([['Recorded lifetime net revenue', fmt.usd(m.revenueUsd)], ['Production purchases', fmt.num(m.purchaseCount)], ['Production refunds', fmt.num(m.refundCount)], ['Question balance', fmt.num(m.questionBalance)]]), m.revenueHint ? h('p', { class: 'small muted mt-1' }, m.revenueHint) : null) })),
    card({ title: 'Payment events', flush: true, body: table(purchaseColumns({ withUser: false }), m.purchases || [], { empty: { icon: 'receipt', title: 'No payment events' } }) }),
    (m.refunds || []).length ? card({ title: 'Refunds', flush: true, body: table(purchaseColumns({ withUser: false }), m.refunds) }) : null);
}

function support(ctx, uid, d) {
  const s = d.support || {};
  const tickets = Array.isArray(s.tickets) ? s.tickets : [];
  const fails = Array.isArray(s.reportFailures) ? s.reportFailures : [];
  return h('div', { class: 'stack' },
    card({ title: 'Account status', tools: ctx.can('support.read') ? btn('Run diagnosis', { icon: 'stethoscope', size: 'sm', href: `#/support/${enc(uid)}` }) : null, body: h('p', null, typeof s.accountStatus === 'string' ? fmt.label(s.accountStatus) : DASH) }),
    card({ title: 'Report failures', flush: true, body: table([
      { key: 'type', label: 'Report', render: (r) => reportTypeLabel(r.type) },
      { key: 'at', label: 'When', render: (r) => fmt.dateTime(r.at) },
      { key: 'error', label: 'Error', cls: 'wrap' },
      { key: 'jobId', label: '', render: (r) => (ctx.can('reports.read') ? h('a', { class: 'link-btn small', href: `#/reports?job=${enc(r.jobId)}` }, 'Open job') : '') },
    ], fails, { empty: { icon: 'circle-check', title: 'No failed reports' } }) }),
    card({ title: 'Tickets', flush: true, body: tickets.length
      ? table([{ key: 'subject', label: 'Subject', render: (t) => t.subject || t.title || DASH }, { key: 'status', label: 'Status', render: (t) => statusChip(t.status) }, { key: 'at', label: 'Opened', render: (t) => fmt.dateTime(t.at || t.createdAt) }], tickets)
      : emptyState({ icon: 'inbox', title: 'No tickets', text: 'Support tickets are not connected to the Control Center yet.' }) }));
}

const KIND_TONE = { purchase: 'ok', revenuecat: 'ok', report_generated: 'ok', report_delivered: 'ok', report_failed: 'bad', error: 'bad', admin_action: 'accent', paywall: 'info', signup: 'accent' };
const KIND_ICON = { signup: 'user-plus', birth_profile: 'calendar', chart: 'orbit', paywall: 'panels-top-left', purchase: 'credit-card', revenuecat: 'receipt', report_started: 'file-clock', report_generated: 'file-check', report_delivered: 'send', report_failed: 'file-x', notification: 'bell', question: 'message-circle-question-mark', admin_action: 'shield', error: 'triangle-alert' };

export function timelineList(events) {
  if (!events || !events.length) return emptyState({ icon: 'list', title: 'No events yet' });
  return h('ol', { class: 'timeline' }, events.map((e) => h('li', null,
    h('span', { class: `t-dot ${KIND_TONE[e.kind] || ''}`, 'aria-hidden': 'true' }),
    h('div', { class: 'row', style: { gap: '8px' } }, icon(KIND_ICON[e.kind] || 'dot', 'sm'), h('span', { class: 't-title' }, e.title || fmt.label(e.kind))),
    h('div', { class: 't-meta' }, fmt.dateTime(e.at), ' · ', fmt.label(e.kind)),
    e.detail ? h('div', { class: 't-detail' }, e.detail) : null)));
}

function timeline(ctx, uid) {
  if (!ctx.can('support.read')) return emptyState({ icon: 'lock', title: 'Timeline needs support access', text: 'Your role does not include support.read.' });
  const box = h('div');
  load(box, () => ctx.api.get(`/users/${enc(uid)}/timeline`), (d) => timelineList(d.events || []));
  return card({ title: 'Timeline', meta: 'Up to 200 newest recorded events', body: box });
}

/* ---------------- actions ---------------- */

async function blockToggle(ctx, uid, block, reload) {
  const ok = await confirmAction({
    title: block ? 'Block this user?' : 'Unblock this user?',
    message: block ? 'They will be signed out of the app and cannot use it until unblocked.' : 'They will be able to use the app again.',
    danger: block, iconName: block ? 'ban' : 'lock-open', confirmLabel: block ? 'Block user' : 'Unblock',
    reason: true,
    onConfirm: ({ reason }) => ctx.api.post(`/users/${enc(uid)}/${block ? 'block' : 'unblock'}`, { reason }),
  });
  if (ok) { toast(block ? 'User blocked' : 'User unblocked'); reload(); }
}

async function softDelete(ctx, uid, reload) {
  const res = await confirmAction({
    title: 'Soft delete this account?',
    message: h('div', { class: 'stack', style: { gap: '8px' } },
      h('p', null, 'The account is disabled immediately and permanently deleted after the grace period. It can be restored until then.'),
      h('div', { class: 'notice bad' }, icon('triangle-alert'), h('div', null, 'This needs a recent sign-in and is recorded in the audit log.'))),
    danger: true, iconName: 'trash', confirmLabel: 'Soft delete',
    typed: uid, reason: true,
    onConfirm: ({ reason }) => ctx.api.post(`/users/${enc(uid)}/delete`, { reason, confirm: uid }),
  });
  if (res) { toast(res.hardDeleteAfter ? `Deleted. Permanent removal after ${fmt.date(res.hardDeleteAfter)}.` : 'User soft-deleted'); reload(); }
}

async function restore(ctx, uid, reload) {
  const ok = await confirmAction({ title: 'Restore this account?', iconName: 'undo-2', confirmLabel: 'Restore', reason: true, onConfirm: ({ reason }) => ctx.api.post(`/users/${enc(uid)}/restore`, { reason }) });
  if (ok) { toast('Account restored'); reload(); }
}

async function exportData(ctx, uid) {
  const birth = h('input', { type: 'checkbox', checked: ctx.can('users.pii'), disabled: !ctx.can('users.pii') });
  const ask = h('input', { type: 'checkbox', checked: ctx.can('ai.logs.read'), disabled: !ctx.can('ai.logs.read') });
  const progress = h('p', { class: 'small muted', role: 'status' });
  const res = await confirmAction({
    title: 'Export this user’s data?',
    message: h('div', null, h('p', null, 'Downloads account records, nested journal versions, purchases, reports, and operational records in pages. The manifest lists the selected scope. Records are read over the download interval; closing this dialog stops further pages. Each page is audited.'), progress),
    fields: [
      { name: 'birth', label: 'Include structured birth details and retained report inputs', control: birth, get: () => birth.checked },
      { name: 'ask', label: 'Include private Ask questions and answers', control: ask, get: () => ask.checked },
    ],
    iconName: 'download', confirmLabel: 'Export', reason: { placeholder: 'e.g. Data access request received by email on 3 Oct' },
    onConfirm: async ({ reason, values }) => {
      const data = { uid, format: 'orbitara-account-export-v2', records: [] };
      const seen = new Set();
      let cursor;
      do {
        if (!progress.isConnected) return null;
        const page = await ctx.api.post(`/users/${enc(uid)}/export`, { reason, paged: true, includeBirthData: values.birth, includeAskData: values.ask, ...(cursor ? { cursor } : {}) });
        if (!progress.isConnected) return null;
        if (!Array.isArray(page.records) || page.uid !== uid || (!page.nextCursor && page.complete !== true)) throw new Error('The export is incomplete. No file was downloaded; please retry.');
        data.records.push(...page.records);
        if (page.auth) data.auth = page.auth;
        data.scope = page.scope; data.notes = page.notes; data.startedAt = page.startedAt; data.finishedAt = page.observedAt;
        replace(progress, `${fmt.num(data.records.length)} records read…`);
        cursor = page.nextCursor;
        if (cursor && seen.has(cursor)) throw new Error('Export pagination repeated. No incomplete file was downloaded.');
        if (cursor) seen.add(cursor);
      } while (cursor);
      return { data: { ...data, complete: true } };
    },
  });
  if (res && res !== true) {
    try { downloadJson(`orbitara-user-${uid}.json`, res.data || res); toast('Export downloaded'); }
    catch (error) { toastError(error); }
  }
}

async function verify(ctx, uid, button) {
  button.disabled = true;
  try {
    const r = await ctx.api.post(`/payments/users/${enc(uid)}/verify`, {});
    const rc = r.revenuecat || {};
    const app = r.app || {};
    const m = openModal({
      title: 'Entitlement check', iconName: r.consistent ? 'badge-check' : 'triangle-alert', tone: r.consistent ? 'accent' : 'warn', wide: true,
      body: [
        r.consistent
          ? h('div', { class: 'notice' }, icon('circle-check'), h('div', null, 'RevenueCat and the app agree.'))
          : h('div', { class: 'notice warn' }, icon('triangle-alert'), h('div', null, h('strong', null, 'Mismatch found. '), 'Use Resync to copy RevenueCat’s state into the app.')),
        (r.differences || []).length ? h('ul', { style: { margin: 0, paddingLeft: '18px' } }, r.differences.map((x) => h('li', null, x))) : null,
        h('div', { class: 'grid cols-2' },
          h('div', null, h('div', { class: 'field-label', style: { marginBottom: '6px' } }, 'RevenueCat'), kv([
            ['Entitlements', (rc.entitlements || []).map((e) => (typeof e === 'string' ? e : e.id || e.identifier || JSON.stringify(e))).join(', ') || 'None'],
            ['Subscriptions', (rc.activeSubscriptions || []).join(', ') || 'None'],
            ['One-time', (rc.nonSubscriptions || []).map((e) => (typeof e === 'string' ? e : e.productId || e.id || '')).join(', ') || 'None'],
          ])),
          h('div', null, h('div', { class: 'field-label', style: { marginBottom: '6px' } }, 'App'), kv(Object.entries(app).map(([k, v]) => [fmt.label(k), typeof v === 'boolean' ? (v ? 'Yes' : 'No') : String(v)])))),
      ],
      footer: [btn('Close', { onClick: () => m.close() })],
    });
  } catch (err) { toastError(err); } finally { button.disabled = false; }
}

async function resync(ctx, uid, reload) {
  const res = await confirmAction({
    title: 'Resync from RevenueCat?', iconName: 'refresh-cw', confirmLabel: 'Resync',
    message: 'Replaces the app’s entitlement flags for this user with what RevenueCat reports now.',
    reason: true,
    onConfirm: ({ reason }) => ctx.api.post(`/payments/users/${enc(uid)}/resync`, { reason }),
  });
  if (!res || res === true) return;
  const keys = [...new Set([...Object.keys(res.before || {}), ...Object.keys(res.after || {})])];
  openModal({
    title: 'Resync complete', iconName: 'circle-check', tone: 'accent',
    body: table([
      { key: 'k', label: 'Field', render: (k) => fmt.label(k) },
      { key: 'b', label: 'Before', render: (k) => String((res.before || {})[k] ?? '—') },
      { key: 'a', label: 'After', render: (k) => { const changed = JSON.stringify((res.before || {})[k]) !== JSON.stringify((res.after || {})[k]); return h('span', { class: changed ? 'strong' : '' }, String((res.after || {})[k] ?? '—')); } },
    ], keys, { compact: true, empty: { title: 'No fields changed' } }),
  });
  reload();
}

async function grant(ctx, uid, reload) {
  const type = select([{ value: 'pro', label: 'Pro' }, { value: 'natal', label: 'Natal chart report' }, { value: 'forecast2027', label: 'Forecast 2027' }, { value: 'compatibility', label: 'Compatibility report' }], 'pro');
  const exp = input({ type: 'datetime-local' });
  const confirmBox = h('input', { type: 'checkbox', id: 'grant-confirm' });
  const res = await confirmAction({
    title: 'Manual grant', iconName: 'gift', tone: 'warn',
    message: h('div', { class: 'notice warn' }, icon('shield-alert'), h('div', null, 'Grants unlock paid features without a store purchase. They are stored with your identity and expiry, and audited.')),
    fields: [
      { name: 'grant', label: 'Grant', control: type },
      { name: 'expiresAt', label: 'Expires (optional, your local time)', control: exp, help: 'Leave empty for no expiry.' },
      { name: 'ack', label: 'Confirmation', control: h('label', { class: 'row', style: { gap: '8px', fontWeight: 400 } }, confirmBox, 'I understand this gives paid access for free.'), get: () => confirmBox.checked },
    ],
    reason: true, confirmLabel: 'Grant access',
    onConfirm: ({ reason, values }) => {
      if (!values.ack) throw new Error('Tick the confirmation box first.');
      const body = { reason, grant: values.grant };
      if (values.expiresAt) body.expiresAt = new Date(values.expiresAt).toISOString();
      return ctx.api.post(`/payments/users/${enc(uid)}/grant`, body);
    },
  });
  if (res) { toast('Access granted'); reload(); }
}

