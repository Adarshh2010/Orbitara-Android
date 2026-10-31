import { h, icon, fmt, card, pageHead, tabs, clear, load, table, pagedTable, btn, statusChip, chip, seg, field, input, textarea, select, switchEl, confirmAction, toast, toastError, openDrawer, kpiCard, skeletonTable, skeletonKpis, replace, debounce, withBusy, kv, DASH } from '../ui.js';
import { chart } from '../charts.js';
import { enc } from '../api.js';
import { RANGE_OPTIONS } from '../common.js';

const TABS = [
  { key: 'campaigns', label: 'Campaigns', icon: 'send' },
  { key: 'templates', label: 'Templates', icon: 'layout-template' },
  { key: 'analytics', label: 'Analytics', icon: 'chart-column' },
];

const PRESETS = [
  { value: 'all', label: 'All users' },
  { value: 'inactive_days', label: 'Inactive for N days' },
  { value: 'viewed_compat_no_purchase', label: 'Viewed compatibility, did not buy' },
  { value: 'profile_no_chart', label: 'Has profile, never opened chart' },
  { value: 'paywall_no_purchase', label: 'Saw paywall, did not buy' },
  { value: 'free_users', label: 'Free users' },
  { value: 'pro_users', label: 'Pro users' },
];
const presetLabel = (p) => (PRESETS.find((x) => x.value === p) || {}).label || fmt.label(p);

export async function render(ctx) {
  const { el, query } = ctx;
  const body = h('div');
  const initial = TABS.some((t) => t.key === query.tab) ? query.tab : 'campaigns';
  const show = (key) => { ctx.setQuery({ tab: key }); clear(body); body.append({ campaigns, templates, analytics }[key](ctx)); };
  el.append(pageHead('Notifications', 'Push campaigns and templates. Quiet hours and frequency caps are always respected.'), tabs(TABS, initial, show), body);
  show(initial);
  if (query.new === '1' && ctx.can('notifications.write')) { ctx.setQuery({ new: '' }); composer(ctx, null, () => show('campaigns')); }
}

/* ---------------- campaigns ---------------- */

function scheduleText(s) {
  if (!s) return DASH;
  const tz = s.timezone === 'user' ? 'user’s time' : s.timezone || 'UTC';
  if (s.type === 'now') return 'Immediately';
  if (s.type === 'once') return `${fmt.dateTime(s.at)} (your local time)`;
  if (s.type === 'daily') return `Daily ${s.time || ''} (${tz})`;
  return fmt.label(s.type);
}

function campaigns(ctx) {
  let reload;
  const coverage = h('p', { class: 'small muted', style: { padding: '0 18px' } });
  const paged = pagedTable([
    { key: 'name', label: 'Campaign', render: (c) => c.name || '(unnamed)', sub: (c) => c.title || null },
    { key: 'status', label: 'Status', render: (c) => statusChip(c.status) },
    { key: 'aud', label: 'Audience', render: (c) => presetLabel(c.audience && c.audience.preset) + (c.audience && c.audience.preset === 'inactive_days' && c.audience.inactiveDays ? ` (${c.audience.inactiveDays} d)` : '') },
    { key: 'sch', label: 'Schedule', render: (c) => scheduleText(c.schedule) },
    { key: 'targeted', label: 'Targeted', num: true, render: (c) => fmt.num(c.stats && c.stats.targeted) },
    { key: 'sent', label: 'Sent', num: true, render: (c) => fmt.num(c.stats && c.stats.sent) },
    { key: 'skipped', label: 'Skipped / failed', num: true, render: (c) => fmt.num((c.stats?.noToken || 0) + (c.stats?.skippedQuietHours || 0) + (c.stats?.skippedFrequencyCap || 0) + (c.stats?.failed || 0)),
      sub: (c) => `${fmt.num(c.stats?.noToken || 0)} no token · ${fmt.num(c.stats?.skippedQuietHours || 0)} quiet hours` },
    { key: 'opened', label: 'Opened', num: true, render: (c) => fmt.num(c.stats && c.stats.opened) },
    { key: 'act', label: '', render: (c) => h('div', { class: 'row', style: { gap: '4px', flexWrap: 'nowrap', justifyContent: 'flex-end' } },
      ctx.can('notifications.send') && (c.status === 'draft' || c.status === 'paused') ? btn('Send', { size: 'sm', icon: 'send', onClick: () => sendCampaign(ctx, c, reload) }) : null,
      ctx.can('notifications.send') && (c.status === 'scheduled' || c.status === 'sending') ? btn('Pause', { size: 'sm', icon: 'pause', onClick: () => simpleAction(ctx, c, 'pause', reload) }) : null,
      ctx.can('notifications.send') && ['draft', 'scheduled', 'paused'].includes(c.status) ? btn('', { size: 'sm', icon: 'circle-x', title: 'Cancel campaign', onClick: () => simpleAction(ctx, c, 'cancel', reload) }) : null) },
  ], (cursor) => ctx.api.get('/notifications/campaigns', { cursor, limit: 50 }), {
    onRowClick: (c) => campaignDetails(ctx, c, reload),
    rowLabel: (c) => `View delivery details for ${c.name}`,
    onData: (d) => replace(coverage, d.truncated ? 'Partial list: the first 1,000 stored campaigns were scanned. More campaigns may exist.' : ''),
    empty: { icon: 'send', title: 'No campaigns yet', text: 'Create one to reach a segment of users with a push notification.' },
  });
  reload = () => paged.reload();
  return card({ title: 'Campaigns', tools: [btn('Refresh', { icon: 'rotate-cw', size: 'sm', onClick: reload }), ctx.can('notifications.write') ? btn('New campaign', { kind: 'primary', icon: 'plus', size: 'sm', onClick: () => composer(ctx, null, reload) }) : null], flush: true, body: h('div', null, coverage, paged.el) });
}

function campaignDetails(ctx, c, reload) {
  const s = c.stats || {};
  const drawer = openDrawer({ title: `Delivery · ${c.name}`, body: h('div', { class: 'stack lg' },
    statusChip(c.status), h('p', { class: 'small' }, c.deliveryNote || 'Sent means accepted by Firebase; delivery needs confirmation from the app.'),
    kv([['Targeted accounts', fmt.num(s.targeted)], ['Accepted by Firebase', fmt.num(s.sent)], ['Confirmed delivered by app', fmt.num(s.delivered)],
      ['Opened', fmt.num(s.opened)], ['No registered push token', fmt.num(s.noToken)], ['Skipped during quiet hours', fmt.num(s.skippedQuietHours)],
      ['Skipped by frequency limit', fmt.num(s.skippedFrequencyCap)], ['Firebase send failures', fmt.num(s.failed)], ['Last run', fmt.dateTime(c.lastRunAt)]]),
    h('div', { class: 'notice' }, h('p', null, 'Quiet hours are 10 pm–8 am in each reader’s timezone by default. Immediate campaigns skip those readers; they do not send later automatically. Schedule a new campaign during daytime to reach them. Readers without a token need to open a supported app install and register for notifications.')),
    h('p', { class: 'small muted' }, 'Each targeted account is counted in one outcome: accepted, failed, no token, quiet hours, or frequency limit. Device delivery can be lower than Firebase acceptance.')) });
  const actions = [];
  if (ctx.can('notifications.write')) {
    if (['draft', 'paused', 'scheduled'].includes(c.status)) actions.push(btn('Edit campaign', { icon: 'pencil', onClick: () => { drawer.close(); composer(ctx, c, reload); } }));
    actions.push(btn('Create a new draft from this', { icon: 'copy', onClick: () => {
      drawer.close(); composer(ctx, { ...c, id: null, name: `${c.name} (copy)`, status: 'draft' }, reload);
    } }));
  }
  drawer.setFooter(...actions);
}

async function simpleAction(ctx, c, kind, reload) {
  const ok = await confirmAction({
    title: kind === 'pause' ? `Pause “${c.name}”?` : `Cancel “${c.name}”?`,
    message: kind === 'pause' ? 'No more notifications are sent until you send it again.' : 'The campaign stops for good. Already delivered notifications stay delivered.',
    danger: kind === 'cancel', iconName: kind === 'pause' ? 'pause' : 'circle-x', confirmLabel: kind === 'pause' ? 'Pause' : 'Cancel campaign', reason: true,
    onConfirm: ({ reason }) => ctx.api.post(`/notifications/campaigns/${enc(c.id)}/${kind}`, { reason }),
  });
  if (ok) { toast(kind === 'pause' ? 'Campaign paused' : 'Campaign cancelled'); reload(); }
}

async function sendCampaign(ctx, c, reload) {
  let count = null;
  try { count = (await ctx.api.post('/notifications/audience/preview', { audience: c.audience || { preset: 'all' } })).count; } catch (_) {}
  const when = scheduleText(c.schedule);
  const res = await confirmAction({
    title: c.schedule && c.schedule.type !== 'now' ? `Schedule “${c.name}”?` : `Send “${c.name}” now?`,
    iconName: 'send', tone: 'warn',
    message: h('div', { class: 'stack', style: { gap: '10px' } },
      h('div', { class: 'card pad', style: { background: 'var(--surface-2)' } }, h('div', { class: 'strong', style: { color: 'var(--text)' } }, c.title || ''), h('div', { class: 'small' }, c.body || '')),
      h('p', null, 'Audience: ', h('strong', null, presetLabel(c.audience && c.audience.preset)), ' · about ', h('strong', null, count == null ? 'unknown' : fmt.num(count)), ' users · ', when, '.'),
      h('p', { class: 'small muted' }, 'Quiet hours and the frequency cap are applied per user. This cannot be unsent.')),
    reason: true, confirmLabel: c.schedule && c.schedule.type !== 'now' ? 'Schedule' : 'Send now',
    onConfirm: ({ reason }) => ctx.api.post(`/notifications/campaigns/${enc(c.id)}/send`, { reason }),
  });
  if (res) {
    if (res.status === 'not_sent' || res.status === 'failed') toast(`No notifications sent. ${fmt.num(res.stats?.noToken || 0)} without a token; ${fmt.num(res.stats?.skippedQuietHours || 0)} in quiet hours; ${fmt.num(res.stats?.failed || 0)} failed. Open delivery details.`, 'warn');
    else toast(res.status === 'sent' ? `Firebase accepted ${fmt.num(res.stats?.sent || 0)} notifications.` : res.targeted != null ? `Scheduled or queued for ${fmt.num(res.targeted)} matching users` : 'Campaign queued');
    reload();
  }
}

function composer(ctx, existing, onSaved) {
  const c = existing || { name: '', title: '', body: '', deepLink: '', audience: { preset: 'all' }, schedule: { type: 'now', timezone: 'user' }, frequencyCapHours: 24, respectQuietHours: true };
  let templatesCache = [];
  const name = input({ value: c.name || '', placeholder: 'e.g. Win-back, 14 days inactive' });
  const tplSel = select([{ value: '', label: 'Custom message' }], c.templateId || '');
  const title = input({ value: c.title || '', maxlength: '65', placeholder: 'Notification title' });
  const body = textarea({ rows: 3, maxlength: '240', placeholder: 'Message body' });
  body.value = c.body || '';
  const deep = input({ value: c.deepLink || '', placeholder: 'orbitara://today' });
  const a = c.audience || { preset: 'all' };
  const preset = select(PRESETS, a.preset || 'all');
  const days = input({ type: 'number', min: '1', max: '365', value: a.inactiveDays || 14 });
  const country = input({ value: a.country || '', placeholder: 'Any (e.g. IN)', maxlength: '2' });
  const verMin = input({ value: a.appVersionMin || '', placeholder: 'Any' });
  const limit = input({ type: 'number', min: '1', value: a.limit || '', placeholder: 'No limit' });
  const s = c.schedule || { type: 'now', timezone: 'user' };
  let schedType = s.type || 'now';
  const at = input({ type: 'datetime-local', value: s.at ? toLocalInput(s.at) : '' });
  const time = input({ type: 'time', value: s.time || '09:00' });
  const tzSel = select([{ value: 'user', label: 'Each user’s timezone' }, { value: 'UTC', label: 'UTC' }, { value: 'Asia/Kolkata', label: 'Asia/Kolkata' }, { value: 'America/New_York', label: 'America/New_York' }, { value: 'Europe/London', label: 'Europe/London' }], s.timezone || 'user');
  const cap = input({ type: 'number', min: '1', max: '168', value: c.frequencyCapHours || 24 });
  const quiet = switchEl('Respect quiet hours (always on)', true, null, { disabled: true });

  const countEl = h('span', { class: 'strong tabular' }, '…');
  const sampleEl = h('span', { class: 'small muted' }, '');
  const daysField = field('Inactive for (days)', days);
  const atField = field('Send at (your local time)', at);
  const timeField = field('Time of day', time);
  const tzField = field('Timezone', tzSel);
  const onceNote = h('p', { class: 'small muted' }, `One send at the selected time in ${Intl.DateTimeFormat().resolvedOptions().timeZone || 'your browser timezone'}. All recipients share that instant; quiet hours are still checked in each recipient’s timezone.`);

  const audience = () => {
    const out = { preset: preset.value };
    if (preset.value === 'inactive_days') out.inactiveDays = Number(days.value) || 14;
    if (country.value.trim()) out.country = country.value.trim().toUpperCase();
    if (verMin.value.trim()) out.appVersionMin = verMin.value.trim();
    if (limit.value) out.limit = Number(limit.value);
    return out;
  };
  const refreshCount = debounce(async () => {
    replace(countEl, '…');
    try {
      const r = await ctx.api.post('/notifications/audience/preview', { audience: audience(), frequencyCapHours: Number(cap.value) || 24 });
      replace(countEl, fmt.num(r.count));
      replace(sampleEl, r.eligibleNow == null ? 'Eligibility is checked when sending.' : `${r.truncated ? 'Partial scan · ' : ''}${fmt.num(r.withPushToken)} with a push token · ${fmt.num(r.eligibleNow)} eligible now · ${fmt.num(r.withoutToken)} no token · ${fmt.num(r.quietHours)} quiet hours · ${fmt.num(r.frequencyCapped)} frequency limited. Scheduled eligibility is checked again at send time.`);
    } catch (err) { replace(countEl, DASH); replace(sampleEl, err.message); }
  }, 400);
  const syncVis = () => {
    daysField.hidden = preset.value !== 'inactive_days';
    atField.hidden = schedType !== 'once';
    timeField.hidden = schedType !== 'daily';
    tzField.hidden = schedType !== 'daily';
    onceNote.hidden = schedType !== 'once';
  };
  [preset, days, country, verMin, limit, cap].forEach((x) => x.addEventListener('input', () => { syncVis(); refreshCount(); }));
  preset.addEventListener('change', () => { syncVis(); refreshCount(); });

  tplSel.addEventListener('change', () => {
    const t = templatesCache.find((x) => x.id === tplSel.value);
    if (t) { title.value = t.title || ''; body.value = t.body || ''; deep.value = t.deepLink || ''; updatePreview(); }
  });
  ctx.api.get('/notifications/templates').then((d) => {
    templatesCache = d.items || [];
    for (const t of templatesCache) tplSel.append(h('option', { value: t.id, selected: t.id === c.templateId }, `${fmt.label(t.key)} — ${t.title}`));
  }).catch(() => {});

  const pvTitle = h('div', { class: 'strong small', style: { color: 'var(--text)' } });
  const pvBody = h('div', { class: 'small' });
  const updatePreview = () => { replace(pvTitle, title.value || 'Title'); replace(pvBody, body.value || 'Message body'); };
  [title, body].forEach((x) => x.addEventListener('input', updatePreview));
  updatePreview();

  const collect = () => {
    if (!name.value.trim()) throw new Error('Give the campaign a name.');
    if (!title.value.trim() || !body.value.trim()) throw new Error('Title and body are required.');
    const sched = { type: schedType, timezone: schedType === 'once' ? 'UTC' : tzSel.value };
    if (schedType === 'once') {
      if (!at.value) throw new Error('Pick when to send.');
      sched.at = new Date(at.value).toISOString();
    }
    if (schedType === 'daily') sched.time = time.value || '09:00';
    return {
      name: name.value.trim(), templateId: tplSel.value || null, title: title.value.trim(), body: body.value.trim(), deepLink: deep.value.trim(),
      audience: audience(), schedule: sched, frequencyCapHours: Number(cap.value) || 24, respectQuietHours: true,
    };
  };

  const formEl = h('div', { class: 'stack lg' },
    h('div', { class: 'form-grid' },
      field('Campaign name', name, { span2: true }),
      field('Template', tplSel, { span2: true, help: 'Pick a template to fill the message, or write a custom one.' }),
      field('Title', title, { span2: true }),
      field('Body', body, { span2: true }),
      field('Deep link', deep, { span2: true, help: 'Where the notification opens in the app.' })),
    h('div', { class: 'card pad', style: { background: 'var(--surface-2)', display: 'flex', gap: '10px', alignItems: 'flex-start' } },
      h('div', { class: 'avatar', style: { borderRadius: '8px', background: 'var(--accent-soft)', color: 'var(--accent-text)' } }, icon('orbit', 'sm')),
      h('div', { style: { minWidth: 0 } }, h('div', { class: 'tiny muted' }, 'Orbitara · now'), pvTitle, pvBody)),
    h('hr', { class: 'divider' }),
    h('div', { class: 'section-title', style: { margin: 0 } }, 'Audience'),
    h('div', { class: 'form-grid' },
      field('Preset', preset, { span2: true }), daysField,
      field('Country', country), field('Minimum app version', verMin), field('Maximum users', limit)),
    h('div', { class: 'notice' }, icon('users'), h('div', null, 'Matching users right now: ', countEl, h('div', null, sampleEl))),
    h('hr', { class: 'divider' }),
    h('div', { class: 'section-title', style: { margin: 0 } }, 'Schedule'),
    seg([{ value: 'now', label: 'Now' }, { value: 'once', label: 'Once' }, { value: 'daily', label: 'Daily' }], schedType, (v) => { schedType = v; syncVis(); }, 'Schedule type'),
    h('div', { class: 'form-grid' }, atField, timeField, tzField, field('Frequency cap (hours)', cap, { help: 'Minimum hours between campaign pushes to one user.' })),
    onceNote,
    quiet);
  syncVis();
  refreshCount();

  const d = openDrawer({ title: existing ? `Edit campaign · ${existing.name}` : 'New campaign', body: formEl });
  const save = async () => {
    const payload = collect();
    return existing && existing.id ? ctx.api.put(`/notifications/campaigns/${enc(existing.id)}`, payload) : ctx.api.post('/notifications/campaigns', payload);
  };
  const saveBtn = btn('Save draft', { icon: 'save', onClick: async (e) => {
    try { await withBusy(e.currentTarget, save); toast('Campaign saved'); d.close(); onSaved && onSaved(); } catch (err) { toastError(err); }
  } });
  const testBtn = ctx.can('notifications.send') ? btn('Test send to me', { icon: 'smartphone', onClick: async () => {
    if (!title.value.trim() || !body.value.trim()) { toast('Title and body are required.', 'bad'); return; }
    const ok = await confirmAction({ title: 'Send a test to yourself?', message: `Goes only to devices signed in as ${ctx.me.email}.`, iconName: 'smartphone', confirmLabel: 'Send test',
      onConfirm: () => ctx.api.post('/notifications/test', { title: title.value.trim(), body: body.value.trim(), deepLink: deep.value.trim(), email: ctx.me.email }) });
    if (ok) toast(ok.sent > 0 ? `Firebase accepted ${fmt.num(ok.sent)} test notification(s).` : `No test notifications sent. ${(ok.errors || []).join(', ') || 'Check registered devices.'}`, ok.sent > 0 ? 'ok' : 'bad');
  } }) : null;
  const sendBtn = ctx.can('notifications.send') ? btn('Save & send…', { kind: 'primary', icon: 'send', onClick: async (e) => {
    let saved;
    try { saved = await withBusy(e.currentTarget, save); } catch (err) { toastError(err); return; }
    const campaign = { ...collect(), ...(saved || {}), id: (saved && saved.id) || (existing && existing.id) };
    d.close();
    if (campaign.id) await sendCampaign(ctx, campaign, () => onSaved && onSaved());
    else onSaved && onSaved();
  } }) : null;
  d.setFooter(...[testBtn, h('div', { style: { flex: 1 } }), saveBtn, sendBtn].filter(Boolean));
}

function toLocalInput(iso) {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  const p = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:${p(d.getMinutes())}`;
}

/* ---------------- templates ---------------- */

function templates(ctx) {
  const box = h('div');
  const reload = () => load(box, () => ctx.api.get('/notifications/templates'), (d) => table([
    { key: 'key', label: 'Key', render: (t) => h('code', null, t.key) },
    { key: 'title', label: 'Title', render: (t) => t.title, sub: (t) => t.body },
    { key: 'deepLink', label: 'Deep link', render: (t) => (t.deepLink ? h('code', null, t.deepLink) : DASH) },
    { key: 'active', label: 'Status', render: (t) => (t.active ? chip('Active', 'ok', true) : chip('Inactive', '', true)) },
    { key: 'updatedAt', label: 'Updated', render: (t) => fmt.rel(t.updatedAt) },
  ], d.items || [], {
    onRowClick: ctx.can('notifications.write') ? (t) => editTemplate(ctx, t, reload) : null,
    rowLabel: (t) => `Edit template ${t.key}`,
    empty: { icon: 'layout-template', title: 'No templates yet' },
  }), { skeleton: () => skeletonTable(8, 5) });
  reload();
  return card({ title: 'Templates', meta: 'Used by scheduled pushes in the app and by campaigns', tools: ctx.can('notifications.write') ? btn('New template', { size: 'sm', icon: 'plus', onClick: () => editTemplate(ctx, null, reload) }) : null, flush: true, body: box });
}

async function editTemplate(ctx, t, reload) {
  const key = input({ value: t ? t.key : '', placeholder: 'e.g. morning', readOnly: !!t });
  const title = input({ value: t ? t.title : '', maxlength: '80' });
  const body = textarea({ rows: 3, maxlength: '240' });
  body.value = t ? t.body || '' : '';
  const deep = input({ value: t ? t.deepLink || '' : '', placeholder: 'orbitara://…' });
  const activeBox = h('input', { type: 'checkbox', checked: t ? !!t.active : true });
  const res = await confirmAction({
    title: t ? `Edit template “${t.key}”` : 'New template', iconName: 'layout-template', confirmLabel: 'Save template', wide: true,
    message: h('p', { class: 'small' }, 'Variables such as {name} and {sign} are filled in by the app.'),
    fields: [
      { name: 'key', label: 'Key', control: key }, { name: 'title', label: 'Title', control: title }, { name: 'body', label: 'Body', control: body },
      { name: 'deepLink', label: 'Deep link', control: deep },
      { name: 'active', label: 'Active', control: h('label', { class: 'row', style: { gap: '8px', fontWeight: 400 } }, activeBox, 'Template can be sent'), get: () => activeBox.checked },
    ],
    onConfirm: ({ values }) => {
      if (!values.key.trim() || !values.title.trim()) throw new Error('Key and title are required.');
      const payload = { key: values.key.trim(), title: values.title.trim(), body: values.body.trim(), deepLink: values.deepLink.trim(), active: values.active };
      return t ? ctx.api.put(`/notifications/templates/${enc(t.id)}`, payload) : ctx.api.post('/notifications/templates', payload);
    },
  });
  if (res) { toast('Template saved'); reload(); }
}

/* ---------------- analytics ---------------- */

function analytics(ctx) {
  let range = '7d';
  const box = h('div');
  const reload = () => load(box, () => ctx.api.get('/notifications/analytics', { range }), (d) => {
    const t = d.totals || {};
    const rate = (a, b, base) => (typeof a === 'number' && typeof b === 'number' && b > 0 ? `${((a / b) * 100).toFixed(1)}% of ${base}` : null);
    const rowsCols = (labelKey) => [
      { key: 'n', label: labelKey === 'template' ? 'Template' : 'Campaign', render: (r) => r.name || r.key || r.title || r.templateId || r.campaignId || r.id || DASH },
      { key: 'sent', label: 'Sent', num: true, render: (r) => fmt.num(r.sent) },
      { key: 'delivered', label: 'Delivered', num: true, render: (r) => fmt.num(r.delivered) },
      { key: 'opened', label: 'Opened', num: true, render: (r) => fmt.num(r.opened) },
      { key: 'clicked', label: 'Clicked', num: true, render: (r) => fmt.num(r.clicked) },
      { key: 'converted', label: 'Reported purchasers', num: true, render: (r) => fmt.num(r.converted) },
      { key: 'or', label: 'Open rate', num: true, render: (r) => (r.delivered ? fmt.ratio(r.opened / r.delivered) : DASH) },
    ];
    const steps = [['Sent', t.sent], ['Delivered', t.delivered], ['Opened', t.opened], ['Clicked', t.clicked], ['Reported purchasers', t.converted]];
    return h('div', { class: 'stack lg' },
      h('p', { class: 'small muted' }, 'Sent means Firebase accepted the notification. Delivered and opened require device reports. Reported purchasers completed an app-reported purchase within seven days of opening; this is not verified billing revenue.'),
      h('div', { class: 'grid kpis' },
        kpiCard({ label: 'Sent', metric: t.sent, hl: true }),
        kpiCard({ label: 'Delivered', metric: t.delivered, sub: rate(t.delivered, t.sent, 'sent') }),
        kpiCard({ label: 'Opened', metric: t.opened, sub: rate(t.opened, t.delivered, 'delivered') }),
        kpiCard({ label: 'Clicked', metric: t.clicked, sub: rate(t.clicked, t.delivered, 'delivered') }),
        kpiCard({ label: 'Reported purchasers', metric: t.converted, sub: rate(t.converted, t.opened, 'opened') })),
      steps.some(([, v]) => typeof v === 'number')
        ? card({ title: 'Delivery funnel', body: chart({ type: 'bar', labels: steps.map((s) => s[0]), series: [{ label: 'Users', data: steps.map((s) => (typeof s[1] === 'number' ? s[1] : null)), color: 'c2' }], yFormat: (v) => fmt.compact(v), size: 'sm', ariaLabel: 'Notification funnel' }) })
        : null,
      card({ title: 'By template', flush: true, body: table(rowsCols('template'), d.byTemplate || [], { empty: { icon: 'layout-template', title: 'No template sends in range' } }) }),
      card({ title: 'By campaign', flush: true, body: table(rowsCols('campaign'), d.byCampaign || [], { empty: { icon: 'send', title: 'No campaign sends in range' } }) }));
  }, { skeleton: () => h('div', { class: 'stack lg' }, skeletonKpis(5), skeletonTable(4, 7)) });
  reload();
  return h('div', null, h('div', { class: 'row', style: { marginBottom: '14px' } }, seg(RANGE_OPTIONS, range, (v) => { range = v; reload(); }, 'Range')), box);
}

