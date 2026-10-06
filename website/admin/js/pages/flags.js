import { h, fmt, card, pageHead, load, btn, switchEl, confirmAction, toast, input, textarea, skeletonLines, emptyState, replace } from '../ui.js';
import { enc } from '../api.js';

export async function render(ctx) {
  const { el, api } = ctx;
  const box = h('div');
  const canWrite = ctx.can('flags.write');
  const reload = () => load(box, () => api.get('/flags'), (d) => {
    const items = d.items || d.flags || (Array.isArray(d) ? d : []);
    if (!items.length) return card({ body: emptyState({ icon: 'toggle-right', title: 'No flags yet' }) });
    return card({ flush: true, body: h('div', null, items.map((f) => flagRow(ctx, f, canWrite, reload))) });
  }, { skeleton: () => skeletonLines(10) });
  el.append(pageHead('Feature flags', 'Turn features on and roll them out gradually. Users are bucketed by a stable hash, so the same people stay in as the percentage grows.',
    canWrite ? btn('Add flag', { icon: 'plus', onClick: () => addFlag(ctx, reload) }) : null), box);
  reload();
}

function flagRow(ctx, f, canWrite, reload) {
  let rollout = Number.isFinite(f.rollout) ? f.rollout : 100;
  const val = h('span', { class: 'rollout-val' }, `${rollout}%`);
  const slider = h('input', { type: 'range', min: '0', max: '100', step: '1', value: rollout, disabled: !canWrite || !f.enabled, 'aria-label': `${f.label || f.key} rollout percentage` });
  slider.addEventListener('input', () => replace(val, `${slider.value}%`));
  const commit = async (next) => {
    const ok = await change(ctx, f, { enabled: f.enabled, rollout: next });
    if (!ok) { slider.value = rollout; replace(val, `${rollout}%`); } else reload();
  };
  slider.addEventListener('change', () => commit(Number(slider.value)));
  const steps = h('div', { class: 'steps' }, [10, 25, 50, 100].map((n) => btn(`${n}%`, { size: 'sm', kind: n === rollout ? '' : 'ghost', disabled: !canWrite || !f.enabled || n === rollout, onClick: () => { slider.value = n; replace(val, `${n}%`); commit(n); } })));
  const toggle = switchEl(f.enabled ? 'On' : 'Off', !!f.enabled, async (v, inp) => {
    const ok = await change(ctx, f, { enabled: v, rollout });
    if (!ok) inp.checked = !v; else reload();
  }, { disabled: !canWrite });
  return h('div', { class: 'flag-row' },
    h('div', { style: { minWidth: 0 } },
      h('div', { class: 'row', style: { gap: '8px' } }, h('span', { class: 'strong' }, f.label || fmt.label(f.key)), h('code', { class: 'tiny muted' }, f.key)),
      f.description ? h('div', { class: 'small muted' }, f.description) : null,
      h('div', { class: 'tiny muted mt-1' }, f.updatedAt ? `Changed ${fmt.rel(f.updatedAt)}${f.updatedBy ? ` by ${f.updatedBy}` : ''}` : 'Never changed')),
    toggle,
    h('div', { class: 'flag-rollout' }, h('div', { class: 'row', style: { gap: '10px', flexWrap: 'nowrap' } }, slider, val), steps),
    h('div'));
}

async function change(ctx, f, next) {
  const verb = next.enabled !== f.enabled ? (next.enabled ? `Turn on “${f.label || f.key}”` : `Turn off “${f.label || f.key}”`) : `Roll “${f.label || f.key}” out to ${next.rollout}%`;
  return confirmAction({
    title: `${verb}?`, iconName: 'toggle-right', tone: 'warn', confirmLabel: 'Apply',
    message: next.enabled ? `${next.rollout}% of users will have this feature from their next config fetch.` : 'Nobody will see this feature from their next config fetch.',
    reason: true,
    onConfirm: ({ reason }) => ctx.api.put(`/flags/${enc(f.key)}`, { enabled: next.enabled, rollout: next.rollout, reason }),
  }).then((r) => { if (r) toast('Flag updated'); return !!r; });
}

async function addFlag(ctx, reload) {
  const key = input({ placeholder: 'snake_case_key', pattern: '[a-z0-9_]+' });
  const label = input({ placeholder: 'Shown in this dashboard' });
  const desc = textarea({ rows: 2 });
  const ok = await confirmAction({
    title: 'Add feature flag', iconName: 'plus', confirmLabel: 'Add flag',
    message: 'New flags start off at 0%. The app must already know the key to use it.',
    fields: [{ name: 'key', label: 'Key', control: key }, { name: 'label', label: 'Label', control: label }, { name: 'description', label: 'Description', control: desc }],
    reason: true,
    onConfirm: ({ reason, values }) => {
      if (!/^[a-z0-9_]{2,40}$/.test(values.key.trim())) throw new Error('Key must be 2–40 lowercase letters, numbers or underscores.');
      return ctx.api.post('/flags', { key: values.key.trim(), label: values.label.trim() || values.key.trim(), description: values.description.trim(), enabled: false, rollout: 0, reason });
    },
  });
  if (ok) { toast('Flag added'); reload(); }
}
