import { h, icon, fmt, card, pageHead, load, btn, field, input, textarea, select, switchEl, confirmAction, toast, skeletonLines } from '../ui.js';

export async function render(ctx) {
  const { el, api } = ctx;
  const box = h('div');
  const reload = () => load(box, () => api.get('/config'), (c) => form(ctx, c, reload), { skeleton: () => skeletonLines(14) });
  el.append(pageHead('App configuration', 'Values the app reads at launch. Changes apply from each user’s next config fetch.'), box);
  reload();
}

function form(ctx, c, reload) {
  const ro = !ctx.can('config.write');
  const m = c.maintenance || {};
  const an = c.announcement || {};
  const nd = c.notificationDefaults || {};
  const minV = input({ type: 'number', min: '0', value: c.minSupportedVersionCode ?? '', readOnly: ro });
  const latest = input({ type: 'number', min: '0', value: c.latestVersionCode ?? '', readOnly: ro });
  const maintMsg = textarea({ rows: 2, readOnly: ro, placeholder: 'We are making Orbitara better. Back in a few minutes.' });
  maintMsg.value = m.message || '';
  let maintOn = !!m.enabled;
  const maintCard = h('section', { class: ['card', maintOn && 'maint-on'] });
  const maintSwitch = switchEl('Maintenance mode', maintOn, (v) => { maintOn = v; maintCard.classList.toggle('maint-on', v); warn.hidden = !v; }, { disabled: ro });
  const warn = h('div', { class: 'notice bad', hidden: !maintOn }, icon('triangle-alert'), h('div', null, h('strong', null, 'Maintenance blocks the whole app. '), 'Every user sees only the message below until you turn it off. Readings, purchases and notifications stop.'));
  maintCard.append(h('div', { class: 'card-head' }, h('h2', null, 'Maintenance')), h('div', { class: 'card-body stack' }, maintSwitch, warn, field('Message shown to users', maintMsg)));

  let annOn = !!an.enabled;
  const annSwitch = switchEl('Show announcement', annOn, (v) => { annOn = v; }, { disabled: ro });
  const annTitle = input({ value: an.title || '', readOnly: ro, maxlength: '80' });
  const annBody = textarea({ rows: 2, readOnly: ro, maxlength: '240' });
  annBody.value = an.body || '';
  const annLink = input({ value: an.link || '', readOnly: ro, placeholder: 'orbitara://… or https://…' });
  const annLevel = select([{ value: 'info', label: 'Info' }, { value: 'warning', label: 'Warning' }, { value: 'critical', label: 'Critical' }], an.level || 'info', { disabled: ro });

  const support = input({ type: 'email', value: c.supportEmail || '', readOnly: ro });
  const privacy = input({ type: 'url', value: c.privacyUrl || '', readOnly: ro });
  const terms = input({ type: 'url', value: c.termsUrl || '', readOnly: ro });

  const fd = { ...(c.featureDefaults || {}) };
  const fdRows = Object.keys(fd).length
    ? h('div', { class: 'stack', style: { gap: '10px' } }, Object.keys(fd).map((k) => (typeof fd[k] === 'boolean'
      ? switchEl(fmt.label(k), fd[k], (v) => { fd[k] = v; }, { disabled: ro })
      : field(fmt.label(k), (() => { const i = input({ value: String(fd[k]), readOnly: ro }); i.addEventListener('input', () => { fd[k] = typeof fd[k] === 'number' ? Number(i.value) : i.value; }); return i; })()))))
    : h('p', { class: 'muted small' }, 'No feature defaults set. Use Feature flags for gradual rollouts.');

  const morning = input({ type: 'time', value: nd.morningTime || '08:00', readOnly: ro });
  let eveningOn = nd.eveningEnabled !== false;
  const evening = switchEl('Evening reflection enabled by default', eveningOn, (v) => { eveningOn = v; }, { disabled: ro });
  const maxDay = input({ type: 'number', min: '0', max: '10', value: nd.maxPerDay ?? 2, readOnly: ro });

  const save = async () => {
    const minCode = minV.value === '' ? null : Number(minV.value);
    const latestCode = latest.value === '' ? null : Number(latest.value);
    const payload = {
      minSupportedVersionCode: minCode, latestVersionCode: latestCode,
      maintenance: { enabled: maintOn, message: maintMsg.value.trim() },
      announcement: { enabled: annOn, title: annTitle.value.trim(), body: annBody.value.trim(), link: annLink.value.trim(), level: annLevel.value },
      supportEmail: support.value.trim(), privacyUrl: privacy.value.trim(), termsUrl: terms.value.trim(),
      featureDefaults: fd, notificationDefaults: { morningTime: morning.value, eveningEnabled: eveningOn, maxPerDay: Number(maxDay.value) },
    };
    const turningOnMaint = maintOn && !m.enabled;
    const raisingMin = minCode != null && minCode > (c.minSupportedVersionCode || 0);
    const ok = await confirmAction({
      title: turningOnMaint ? 'Turn on maintenance mode?' : 'Save app configuration?',
      danger: turningOnMaint, iconName: turningOnMaint ? 'construction' : 'save', tone: turningOnMaint ? 'bad' : 'warn',
      message: h('div', { class: 'stack', style: { gap: '8px' } },
        turningOnMaint ? h('div', { class: 'notice bad' }, icon('triangle-alert'), h('div', null, 'All users will be locked out of the app until you turn it off.')) : null,
        raisingMin ? h('div', { class: 'notice warn' }, icon('triangle-alert'), h('div', null, `Users below version code ${minCode} will be forced to update.`)) : null,
        h('p', null, 'Changes apply from each user’s next config fetch.')),
      typed: turningOnMaint ? 'MAINTENANCE' : undefined,
      reason: true, confirmLabel: turningOnMaint ? 'Turn on maintenance' : 'Save',
      onConfirm: ({ reason }) => ctx.api.put('/config', { ...payload, reason }),
    });
    if (ok) { toast('Configuration saved'); reload(); }
  };

  return h('div', { class: 'stack lg' },
    m.enabled ? h('div', { class: 'notice bad' }, icon('construction'), h('div', null, h('strong', null, 'Maintenance mode is ON. '), 'The app is unavailable to users right now.')) : null,
    ro ? h('div', { class: 'notice' }, icon('lock'), h('div', null, 'Read only: your role cannot change app configuration.')) : null,
    h('div', { class: 'grid cols-2' },
      card({ title: 'Versions', body: h('div', { class: 'form-grid' },
        field('Minimum supported version code', minV, { help: 'Older builds must update.' }),
        field('Latest version code', latest, { help: 'Older builds see an optional update prompt.' })) }),
      maintCard),
    card({ title: 'Announcement', body: h('div', { class: 'stack' }, annSwitch, h('div', { class: 'form-grid' }, field('Title', annTitle), field('Level', annLevel), field('Body', annBody, { span2: true }), field('Link', annLink, { span2: true }))) }),
    h('div', { class: 'grid cols-2' },
      card({ title: 'Support & legal', body: h('div', { class: 'stack' }, field('Support email', support), field('Privacy policy URL', privacy), field('Terms URL', terms)) }),
      card({ title: 'Notification defaults', body: h('div', { class: 'stack' }, field('Morning reading time', morning, { help: 'User’s local time.' }), evening, field('Maximum per day', maxDay)) })),
    card({ title: 'Feature defaults', body: fdRows }),
    ro ? null : h('div', { class: 'row', style: { justifyContent: 'flex-end' } }, btn('Save configuration', { kind: 'primary', icon: 'save', onClick: save })));
}
