import { h, icon, fmt, card, pageHead, tabs, clear, load, table, btn, statusChip, chip, field, input, textarea, select, switchEl, confirmAction, toast, openModal, skeletonLines, skeletonTable, replace, emptyState, DASH } from '../ui.js';
import { enc } from '../api.js';

const PLACEMENTS = ['pro', 'compatibility', 'natal', 'ask', 'forecast2027', 'tarot'];
const PLACEMENT_LABEL = { pro: 'Pro', compatibility: 'Compatibility', natal: 'Natal chart', ask: 'Ask', forecast2027: 'Forecast 2027', tarot: 'Tarot' };
const TABS = [{ key: 'placements', label: 'Placements', icon: 'panels-top-left' }, { key: 'experiments', label: 'Experiments', icon: 'split' }];

export async function render(ctx) {
  const { el, query } = ctx;
  const initial = TABS.some((t) => t.key === query.tab) ? query.tab : 'placements';
  el.append(pageHead('Paywalls', 'Copy, product order and experiments for each paywall in the app. Prices always come from the stores.'));
  const box = h('div');
  el.append(tabs(TABS, initial, (k) => show(k)), box);
  let data = null;
  const show = (key) => {
    ctx.setQuery({ tab: key });
    clear(box);
    const inner = h('div');
    box.append(inner);
    load(inner, async () => { if (!data) data = await ctx.api.get('/paywall'); return data; }, (d) => (key === 'placements' ? placements(ctx, d, () => { data = null; show('placements'); }) : experiments(ctx, d, () => { data = null; show('experiments'); })), { skeleton: () => skeletonLines(12) });
  };
  show(initial);
}

/* ---------------- placements ---------------- */

function placements(ctx, d, reload) {
  const all = d.placements || {};
  const keys = [...new Set([...PLACEMENTS.filter((k) => all[k]), ...Object.keys(all)])];
  if (!keys.length) return emptyState({ icon: 'panels-top-left', title: 'No placements configured', text: 'The backend returns placement defaults once /paywall is deployed.' });
  let current = keys.includes(ctx.query.placement) ? ctx.query.placement : keys[0];
  const wrap = h('div');
  const sel = select(keys.map((k) => ({ value: k, label: PLACEMENT_LABEL[k] || fmt.label(k) })), current, { 'aria-label': 'Placement', style: { width: '220px' } });
  sel.addEventListener('change', () => { current = sel.value; ctx.setQuery({ placement: current }); draw(); });
  const draw = () => { clear(wrap); wrap.append(placementEditor(ctx, current, { ...all[current] }, reload)); };
  draw();
  return h('div', null, h('div', { class: 'row', style: { marginBottom: '14px' } }, h('span', { class: 'small muted' }, 'Placement'), sel), wrap);
}

function placementEditor(ctx, key, p, reload) {
  const ro = !ctx.can('paywall.write');
  const st = {
    headline: p.headline || '', subtitle: p.subtitle || '', benefits: [...(p.benefits || [])], cta: p.cta || '',
    productOrder: [...(p.productOrder || [])], priceDisplay: p.priceDisplay || 'total', trialMessaging: p.trialMessaging || '', enabled: p.enabled !== false,
  };
  const preview = h('div');
  const redraw = () => replace(preview, phone(st, key));

  const headline = input({ value: st.headline, readOnly: ro, maxlength: '90' });
  const subtitle = input({ value: st.subtitle, readOnly: ro, maxlength: '160' });
  const cta = input({ value: st.cta, readOnly: ro, maxlength: '40' });
  const trial = input({ value: st.trialMessaging, readOnly: ro, placeholder: 'e.g. 3 days free, then billed weekly. Cancel anytime.' });
  const price = select([{ value: 'total', label: 'Total price' }, { value: 'per_week', label: 'Per week' }, { value: 'per_month', label: 'Per month' }], st.priceDisplay, { disabled: ro });
  const bind = (inp, k) => inp.addEventListener('input', () => { st[k] = inp.value; redraw(); });
  bind(headline, 'headline'); bind(subtitle, 'subtitle'); bind(cta, 'cta'); bind(trial, 'trialMessaging');
  price.addEventListener('change', () => { st.priceDisplay = price.value; redraw(); });
  const enabled = switchEl('Paywall enabled', st.enabled, (v) => { st.enabled = v; redraw(); }, { disabled: ro });

  const benefits = listEditor(st.benefits, { ro, placeholder: 'Benefit', onChange: redraw, addLabel: 'Add benefit' });
  const products = listEditor(st.productOrder, { ro, placeholder: 'Store product ID', onChange: redraw, addLabel: 'Add product', mono: true });

  const save = async () => {
    const ok = await confirmAction({
      title: `Publish ${PLACEMENT_LABEL[key] || key} paywall changes?`, iconName: 'panels-top-left', tone: 'warn',
      message: 'Users see the new copy and order the next time the app fetches its configuration.', reason: true, confirmLabel: 'Save & publish',
      onConfirm: ({ reason }) => ctx.api.put(`/paywall/placements/${enc(key)}`, { ...st, benefits: st.benefits.filter(Boolean), productOrder: st.productOrder.filter(Boolean), reason }),
    });
    if (ok) { toast('Paywall saved'); reload(); }
  };

  redraw();
  return h('div', { class: 'grid split' },
    card({ title: `${PLACEMENT_LABEL[key] || fmt.label(key)} paywall`, tools: ro ? chip('Read only') : btn('Save', { kind: 'primary', icon: 'save', size: 'sm', onClick: save }), body: h('div', { class: 'stack lg' },
      enabled,
      h('div', { class: 'form-grid' },
        field('Headline', headline, { span2: true }), field('Subtitle', subtitle, { span2: true }),
        field('Call to action', cta), field('Price display', price),
        field('Trial messaging', trial, { span2: true, help: 'Must match the store offer exactly. Leave empty when there is no trial.' })),
      h('div', null, h('div', { class: 'field-label', style: { marginBottom: '6px' } }, 'Benefits'), benefits),
      h('div', null, h('div', { class: 'field-label', style: { marginBottom: '6px' } }, 'Product order'), h('p', { class: 'small muted', style: { marginBottom: '8px' } }, 'Drag or use the arrows. The first product is pre-selected.'), products)) }),
    h('div', null, h('div', { class: 'small muted', style: { textAlign: 'center', marginBottom: '10px' } }, 'Live preview'), preview));
}

function listEditor(arr, { ro, placeholder, onChange, addLabel, mono }) {
  const root = h('div', { class: 'list-editor' });
  let dragFrom = null;
  const draw = () => {
    clear(root);
    arr.forEach((val, i) => {
      const inp = h('input', { class: ['input', mono && 'mono'], value: val, placeholder, readOnly: ro, 'aria-label': `${placeholder} ${i + 1}` });
      inp.addEventListener('input', () => { arr[i] = inp.value; onChange(); });
      const row = h('div', { class: 'le-row', draggable: ro ? 'false' : 'true' },
        h('span', { class: 'grip', 'aria-hidden': 'true' }, icon('grip-vertical', 'sm')), inp,
        ro ? null : btn('', { size: 'sm', icon: 'arrow-up', title: 'Move up', disabled: i === 0, onClick: () => { [arr[i - 1], arr[i]] = [arr[i], arr[i - 1]]; draw(); onChange(); } }),
        ro ? null : btn('', { size: 'sm', icon: 'arrow-down', title: 'Move down', disabled: i === arr.length - 1, onClick: () => { [arr[i + 1], arr[i]] = [arr[i], arr[i + 1]]; draw(); onChange(); } }),
        ro ? null : btn('', { size: 'sm', icon: 'x', title: 'Remove', onClick: () => { arr.splice(i, 1); draw(); onChange(); } }));
      row.addEventListener('dragstart', () => { dragFrom = i; row.classList.add('dragging'); });
      row.addEventListener('dragend', () => { row.classList.remove('dragging'); root.querySelectorAll('.over').forEach((n) => n.classList.remove('over')); });
      row.addEventListener('dragover', (e) => { e.preventDefault(); row.classList.add('over'); });
      row.addEventListener('dragleave', () => row.classList.remove('over'));
      row.addEventListener('drop', (e) => {
        e.preventDefault();
        if (dragFrom == null || dragFrom === i) return;
        const [m] = arr.splice(dragFrom, 1);
        arr.splice(i, 0, m);
        dragFrom = null; draw(); onChange();
      });
      root.append(row);
    });
    if (!ro) root.append(h('div', null, btn(addLabel, { size: 'sm', kind: 'ghost', icon: 'plus', onClick: () => { arr.push(''); draw(); onChange(); const ins = root.querySelectorAll('input'); if (ins.length) ins[ins.length - 1].focus(); } })));
  };
  draw();
  return root;
}

const PRICE_NOTE = { total: 'Store price', per_week: 'Store price / week', per_month: 'Store price / month' };

function phone(st, key) {
  const prods = st.productOrder.filter(Boolean);
  return h('div', { class: 'phone', role: 'img', 'aria-label': 'Paywall preview' },
    h('div', { class: 'phone-screen' },
      h('div', { class: 'pw-eyebrow' }, `Orbitara · ${PLACEMENT_LABEL[key] || key}`),
      h('div', { class: 'pw-headline' }, st.headline || 'Headline'),
      h('div', { class: 'pw-sub' }, st.subtitle || ''),
      h('ul', { class: 'pw-benefits' }, st.benefits.filter(Boolean).map((b) => h('li', null, icon('check', 'sm'), h('span', null, b)))),
      h('div', { class: 'pw-products' }, prods.length ? prods.map((p, i) => h('div', { class: ['pw-product', i === 0 && 'sel'] },
        h('div', null, h('div', null, fmt.label(p.replace(/^orbitara[._]/, '').replace(/[._]/g, ' '))), h('div', { class: 'p-sub mono' }, p)),
        h('div', { style: { textAlign: 'right' } }, h('div', { class: 'p-sub' }, PRICE_NOTE[st.priceDisplay] || 'Store price')))) : h('div', { class: 'pw-trial' }, 'No products in order')),
      h('div', { class: 'pw-cta' }, st.cta || 'Continue'),
      st.trialMessaging ? h('div', { class: 'pw-trial' }, st.trialMessaging) : null,
      st.enabled ? null : h('div', { class: 'pw-disabled' }, 'Paywall disabled — the app will not show it.')));
}

/* ---------------- experiments ---------------- */

function experiments(ctx, d, reload) {
  const exps = Array.isArray(d.experiments) ? d.experiments : [];
  const canWrite = ctx.can('paywall.write');
  const tbl = table([
    { key: 'name', label: 'Experiment', render: (e) => e.name },
    { key: 'placement', label: 'Placement', render: (e) => PLACEMENT_LABEL[e.placement] || fmt.label(e.placement) },
    { key: 'status', label: 'Status', render: (e) => statusChip(e.status) },
    { key: 'variants', label: 'Variants', render: (e) => {
      const total = (e.variants || []).reduce((sum, v) => sum + Number(v.weight || 0), 0);
      return (e.variants || []).map((v) => `${v.id} ${total ? fmt.ratio(v.weight / total) : DASH}`).join(' · ');
    } },
    { key: 'started', label: 'Started', render: (e) => (e.startedAt ? fmt.date(e.startedAt) : DASH), sub: (e) => (e.stoppedAt ? `stopped ${fmt.date(e.stoppedAt)}` : null) },
    { key: 'act', label: '', render: (e) => h('div', { class: 'row', style: { gap: '4px', flexWrap: 'nowrap', justifyContent: 'flex-end' } },
      btn('Results', { size: 'sm', icon: 'chart-column', onClick: () => results(ctx, e) }),
      canWrite && e.status === 'draft' ? btn('Start', { size: 'sm', icon: 'play', onClick: () => startStop(ctx, e, 'start', reload) }) : null,
      canWrite && e.status === 'running' ? btn('Stop', { size: 'sm', icon: 'square', onClick: () => startStop(ctx, e, 'stop', reload) }) : null) },
  ], exps, { empty: { icon: 'split', title: 'No experiments yet', text: 'Test copy or product order against the current paywall.' } });
  return card({ title: 'Experiments', tools: canWrite ? btn('New experiment', { kind: 'primary', size: 'sm', icon: 'plus', onClick: () => createExperiment(ctx, reload) }) : null, flush: true, body: tbl });
}

async function startStop(ctx, e, kind, reload) {
  const ok = await confirmAction({
    title: kind === 'start' ? `Start “${e.name}”?` : `Stop “${e.name}”?`,
    message: kind === 'start' ? 'Users are assigned to variants by weight from their next config fetch.' : 'Everyone returns to the base paywall. Results are kept.',
    iconName: kind === 'start' ? 'play' : 'square', confirmLabel: kind === 'start' ? 'Start' : 'Stop', reason: true, danger: kind === 'stop',
    onConfirm: ({ reason }) => ctx.api.post(`/paywall/experiments/${enc(e.id)}/${kind}`, { reason }),
  });
  if (ok) { toast(kind === 'start' ? 'Experiment started' : 'Experiment stopped'); reload(); }
}

async function createExperiment(ctx, reload) {
  const name = input({ placeholder: 'e.g. Pro headline test' });
  const placement = select(PLACEMENTS.map((k) => ({ value: k, label: PLACEMENT_LABEL[k] })), 'pro');
  const variants = [{ id: 'A', weight: 50, overrides: '{}' }, { id: 'B', weight: 50, overrides: '{\n  "headline": ""\n}' }];
  const vBox = h('div', { class: 'stack' });
  const sumEl = h('span', { class: 'small' });
  const drawV = () => {
    clear(vBox);
    variants.forEach((v, i) => {
      const w = h('input', { class: 'input', type: 'number', min: '1', max: '100', value: v.weight, style: { width: '90px' }, 'aria-label': `Variant ${v.id} weight` });
      w.addEventListener('input', () => { v.weight = Number(w.value) || 0; sum(); });
      const o = textarea({ rows: 3, code: true, 'aria-label': `Variant ${v.id} overrides (JSON)` });
      o.value = v.overrides;
      o.addEventListener('input', () => { v.overrides = o.value; });
      vBox.append(h('div', { class: 'card pad', style: { padding: '12px' } },
        h('div', { class: 'row between' }, h('strong', null, `Variant ${v.id}`), h('div', { class: 'row', style: { gap: '6px' } }, h('span', { class: 'small muted' }, 'Weight %'), w, variants.length > 2 ? btn('', { size: 'sm', icon: 'x', title: 'Remove variant', onClick: () => { variants.splice(i, 1); drawV(); } }) : null)),
        h('div', { class: 'tiny muted mt-1' }, i === 0 ? 'Usually the control: leave overrides empty.' : 'Placement fields to override, as JSON.'), o));
    });
    sum();
  };
  const sum = () => { const s = variants.reduce((a, v) => a + v.weight, 0); replace(sumEl, `Weights total ${s}%`); sumEl.style.color = s === 100 ? 'var(--ok)' : 'var(--bad)'; };
  drawV();
  const addV = btn('Add variant', { size: 'sm', kind: 'ghost', icon: 'plus', onClick: () => {
    if (variants.length >= 5) { toast('An experiment supports up to five variants.'); return; }
    const id = ['A', 'B', 'C', 'D', 'E'].find((candidate) => !variants.some((v) => v.id === candidate));
    variants.push({ id, weight: 1, overrides: '{}' }); drawV();
  } });
  const res = await confirmAction({
    title: 'New experiment', iconName: 'split', wide: true, confirmLabel: 'Create (draft)',
    fields: [
      { name: 'name', label: 'Name', control: name },
      { name: 'placement', label: 'Placement', control: placement },
      { name: 'variants', label: 'Variants', control: h('div', { class: 'stack' }, vBox, h('div', { class: 'row between' }, addV, sumEl)), get: () => null },
    ],
    reason: true,
    onConfirm: ({ reason, values }) => {
      if (!values.name.trim()) throw new Error('Name the experiment.');
      if (variants.some((v) => !Number.isInteger(v.weight) || v.weight < 1)) throw new Error('Each variant needs a positive whole-number weight.');
      if (variants.reduce((a, v) => a + v.weight, 0) !== 100) throw new Error('Variant weights must add up to 100.');
      const vs = variants.map((v) => {
        let overrides;
        try { overrides = JSON.parse(v.overrides || '{}'); } catch (e) { throw new Error(`Variant ${v.id}: overrides are not valid JSON.`); }
        for (const k of Object.keys(overrides)) if (overrides[k] === '') delete overrides[k];
        return { id: v.id, weight: v.weight, overrides };
      });
      return ctx.api.post('/paywall/experiments', { name: values.name.trim(), placement: values.placement, variants: vs, reason });
    },
  });
  if (res) { toast('Experiment created as draft'); reload(); }
}

function results(ctx, e) {
  const body = h('div');
  openModal({ title: `Results · ${e.name}`, iconName: 'chart-column', wide: true, body });
  load(body, () => ctx.api.get(`/paywall/experiments/${enc(e.id)}/results`), (r) => {
    const vs = r.variants || [];
    return h('div', { class: 'stack' },
      h('div', { class: 'notice' }, icon('info'), h('div', null,
        r.leadingVariant ? `Variant ${r.leadingVariant} has the highest recorded completion rate. This is an observation, not a confirmed winner.`
          : r.hint || 'App-reported completion rates are shown below. There is no confirmed winner.')),
      ...(r.notes || []).map((note) => h('p', { class: 'small muted' }, note)),
      r.measurementStartedAtMs ? h('p', { class: 'small muted' }, `Assignment checks started ${fmt.date(r.measurementStartedAtMs)}. Earlier counters are separate.`) : null,
      table([
        { key: 'id', label: 'Variant', render: (v) => h('strong', null, v.id) },
        { key: 'views', label: 'Unique reported viewers', num: true, render: (v) => fmt.num(v.views) },
        { key: 'purchases', label: 'Reported purchasers', num: true, render: (v) => fmt.num(v.purchases) },
        { key: 'conversion', label: 'Reported completion rate', num: true, render: (v) => fmt.ratio(v.conversion, 2) },
        { key: 'comparison', label: 'Comparison with control', render: (v) => v.id === vs[0]?.id ? 'Control' : v.vsControl
          ? `Adjusted p = ${v.vsControl.adjustedPValue.toFixed(6)}${v.vsControl.significant ? ' · difference detected' : ' · inconclusive'}`
          : 'More observations needed' },
        { key: 'revenueUsd', label: 'Verified revenue', num: true, render: () => 'Unavailable' },
      ], vs, { empty: { title: 'No views recorded yet' } }),
      vs.some((v) => v.legacy?.views || v.legacy?.appReportedPurchases || v.legacy?.appReportedAmountUsd != null)
        ? card({ title: 'Earlier unvalidated app events', body: table([
          { key: 'id', label: 'Variant' },
          { key: 'views', label: 'Reported viewers', render: (v) => fmt.num(v.legacy.views), num: true },
          { key: 'purchases', label: 'Reported purchasers', render: (v) => fmt.num(v.legacy.appReportedPurchases), num: true },
          { key: 'amount', label: 'Unverified app amount (USD)', render: (v) => fmt.usd(v.legacy.appReportedAmountUsd), num: true },
        ], vs) }) : null);
  }, { skeleton: () => skeletonTable(3, 5) });
}
