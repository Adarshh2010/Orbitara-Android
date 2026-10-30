/**
 * UI kit for the Control Center.
 *
 * Every node is built with h(); text always goes in as text nodes, so API-provided strings
 * can never become markup. There is no innerHTML anywhere in this file.
 */

import { ICONS } from '../vendor/lucide/icons.js';

const SVG_NS = 'http://www.w3.org/2000/svg';

/* ------------------------------------------------------------------ DOM builder */

export function h(tag, props, ...children) {
  const el = document.createElement(tag);
  if (props) applyProps(el, props);
  append(el, children);
  return el;
}

function applyProps(el, props) {
  for (const [k, v] of Object.entries(props)) {
    if (v == null || v === false) continue;
    if (k === 'class' || k === 'className') el.className = Array.isArray(v) ? v.filter(Boolean).join(' ') : v;
    else if (k === 'style' && typeof v === 'object') {
      for (const [sk, sv] of Object.entries(v)) {
        if (sv == null) continue;
        if (sk.startsWith('--')) el.style.setProperty(sk, sv); else el.style[sk] = sv;
      }
    }
    else if (k === 'dataset') Object.assign(el.dataset, v);
    else if (k === 'text') el.textContent = String(v);
    else if (k.startsWith('on') && typeof v === 'function') el.addEventListener(k.slice(2).toLowerCase(), v);
    else if (k === 'value' && 'value' in el) el.value = v;
    else if (k === 'checked' || k === 'disabled' || k === 'selected' || k === 'hidden' || k === 'required' || k === 'readOnly' || k === 'multiple') el[k] = !!v;
    else if (k === 'ref' && typeof v === 'function') v(el);
    else el.setAttribute(k, v === true ? '' : String(v));
  }
}

export function append(el, children) {
  for (const c of children.flat(Infinity)) {
    if (c == null || c === false || c === true) continue;
    el.appendChild(c instanceof Node ? c : document.createTextNode(String(c)));
  }
  return el;
}

export function clear(el) {
  while (el.firstChild) el.removeChild(el.firstChild);
  return el;
}

export function replace(el, ...children) {
  clear(el);
  return append(el, children);
}

export function icon(name, cls = '') {
  const svg = document.createElementNS(SVG_NS, 'svg');
  svg.setAttribute('viewBox', '0 0 24 24');
  svg.setAttribute('fill', 'none');
  svg.setAttribute('stroke', 'currentColor');
  svg.setAttribute('stroke-linecap', 'round');
  svg.setAttribute('stroke-linejoin', 'round');
  svg.setAttribute('aria-hidden', 'true');
  svg.setAttribute('class', `icon ${cls}`.trim());
  const nodes = ICONS[name] || ICONS.circle || [];
  for (const [tag, attrs] of nodes) {
    const child = document.createElementNS(SVG_NS, tag);
    for (const [a, val] of Object.entries(attrs)) child.setAttribute(a, val);
    svg.appendChild(child);
  }
  return svg;
}

export function brandMark(cls = 'brand-mark') {
  const svg = document.createElementNS(SVG_NS, 'svg');
  svg.setAttribute('viewBox', '0 0 108 108');
  svg.setAttribute('class', cls);
  svg.setAttribute('aria-hidden', 'true');
  const back = document.createElementNS(SVG_NS, 'path');
  back.setAttribute('d', 'M17.28,54 A36.72,11.41 0 0 1 90.72,54');
  const body = document.createElementNS(SVG_NS, 'circle');
  body.setAttribute('cx', '54'); body.setAttribute('cy', '54'); body.setAttribute('r', '25.43');
  const front = document.createElementNS(SVG_NS, 'path');
  front.setAttribute('d', 'M17.28,54 A36.72,11.41 0 0 0 90.72,54');
  svg.append(back, body, front);
  return svg;
}

/* ------------------------------------------------------------------ formatting */

const nf0 = new Intl.NumberFormat('en-US', { maximumFractionDigits: 0 });
const nf1 = new Intl.NumberFormat('en-US', { maximumFractionDigits: 1 });
const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', minimumFractionDigits: 2, maximumFractionDigits: 2 });
const usd0 = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 });
const compact = new Intl.NumberFormat('en-US', { notation: 'compact', maximumFractionDigits: 1 });

export const DASH = '—';
const isNum = (v) => typeof v === 'number' && Number.isFinite(v);

export const fmt = {
  num: (v) => (isNum(v) ? nf0.format(v) : DASH),
  num1: (v) => (isNum(v) ? nf1.format(v) : DASH),
  compact: (v) => (isNum(v) ? (Math.abs(v) >= 10000 ? compact.format(v) : nf0.format(v)) : DASH),
  usd: (v) => (isNum(v) ? usd.format(v) : DASH),
  usdShort: (v) => (isNum(v) ? (Math.abs(v) >= 10000 ? '$' + compact.format(v) : Math.abs(v) >= 1000 ? usd0.format(v) : usd.format(v)) : DASH),
  usdMicro: (v) => (isNum(v) ? (Math.abs(v) < 0.01 && v !== 0 ? '$' + v.toFixed(4) : usd.format(v)) : DASH),
  /** value already in percent (0..100) */
  pct: (v, digits = 1) => (isNum(v) ? `${v.toFixed(digits).replace(/\.0+$/, '')}%` : DASH),
  /** value is a ratio (0..1) */
  ratio: (v, digits = 1) => (isNum(v) ? `${(v * 100).toFixed(digits).replace(/\.0+$/, '')}%` : DASH),
  ms: (v) => (isNum(v) ? (v >= 10000 ? `${(v / 1000).toFixed(1)} s` : `${nf0.format(v)} ms`) : DASH),
  money: (amount, currency) => {
    if (!isNum(amount)) return DASH;
    try { return new Intl.NumberFormat('en-US', { style: 'currency', currency: currency || 'USD' }).format(amount); } catch (_) { return `${amount} ${currency || ''}`.trim(); }
  },
  date: (iso) => {
    const d = toDate(iso); if (!d) return DASH;
    return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
  },
  dateShort: (iso) => {
    const d = toDate(iso); if (!d) return DASH;
    return d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });
  },
  time: (iso) => {
    const d = toDate(iso); if (!d) return DASH;
    return d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' });
  },
  dateTime: (iso) => {
    const d = toDate(iso); if (!d) return DASH;
    return `${d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short' })} · ${d.toLocaleTimeString('en-GB', { hour: '2-digit', minute: '2-digit' })}`;
  },
  rel: (iso) => {
    const d = toDate(iso); if (!d) return DASH;
    const s = Math.round((Date.now() - d.getTime()) / 1000);
    const a = Math.abs(s);
    const fut = s < 0;
    let out;
    if (a < 45) out = 'just now';
    else if (a < 3600) out = `${Math.round(a / 60)} min`;
    else if (a < 86400) out = `${Math.round(a / 3600)} h`;
    else if (a < 86400 * 30) out = `${Math.round(a / 86400)} d`;
    else return fmt.date(iso);
    if (out === 'just now') return out;
    return fut ? `in ${out}` : `${out} ago`;
  },
  dur: (ms) => {
    if (!isNum(ms)) return DASH;
    if (ms < 1000) return `${Math.round(ms)} ms`;
    if (ms < 60000) return `${(ms / 1000).toFixed(1)} s`;
    return `${Math.floor(ms / 60000)} m ${Math.round((ms % 60000) / 1000)} s`;
  },
  label: (s) => String(s || '').replace(/[_-]+/g, ' ').replace(/^\w/, (c) => c.toUpperCase()),
};

export function toDate(v) {
  if (!v) return null;
  const d = v instanceof Date ? v : new Date(v);
  return Number.isNaN(d.getTime()) ? null : d;
}

export function formatBy(kind, v) {
  switch (kind) {
    case 'money': return fmt.usdShort(v);
    case 'usd': return fmt.usd(v);
    case 'usdMicro': return isNum(v) ? Math.abs(v) < .01 ? `$${v.toFixed(6)}` : fmt.usd(v) : DASH;
    case 'pct': return fmt.pct(v);
    case 'ratio': return fmt.ratio(v);
    case 'ms': return fmt.ms(v);
    case 'compact': return fmt.compact(v);
    default: return fmt.num(v);
  }
}

/** Normalises a Metric (or a bare number / null) into one shape. */
export function metric(m) {
  if (m == null) return { value: null, status: 'no_data' };
  if (typeof m === 'number') return { value: m };
  return m;
}

export function notConnectedText(m) {
  const mm = metric(m);
  if (mm.value != null) return '';
  const base = mm.status === 'not_connected' ? 'Not connected yet' : 'No data yet';
  return mm.hint ? `${base}: ${mm.hint}` : base;
}

/* ------------------------------------------------------------------ small components */

export function chip(text, tone = '', withDot = false) {
  return h('span', { class: `chip ${tone}` }, withDot ? h('span', { class: 'dot' }) : null, text);
}

const STATUS_TONES = {
  ok: 'ok', healthy: 'ok', active: 'ok', completed: 'ok', delivered: 'ok', generated: 'ok', published: 'ok', sent: 'ok', running: 'ok', pro: 'accent', passed: 'ok', configured: 'ok',
  warning: 'warn', pending: 'warn', queued: 'neutral', generating: 'info', scheduled: 'info', sending: 'info', trial: 'info', paused: 'warn', draft: 'neutral', billing_issue: 'warn', partial: 'warn',
  critical: 'bad', failed: 'bad', blocked: 'bad', refunded: 'warn', deleted: 'bad', problem: 'bad', missing: 'warn', expired: 'neutral', cancelled: 'neutral', archived: 'neutral', stopped: 'neutral', free: 'neutral',
  unknown: 'neutral', info: 'info', not_sent: 'warn',
};
export function statusChip(status, label) {
  const s = String(status || 'unknown');
  return chip(label || fmt.label(s), STATUS_TONES[s] || 'neutral', true);
}

export function deltaEl(deltaPct, { invert = false } = {}) {
  if (deltaPct == null || !Number.isFinite(deltaPct)) return null;
  const flat = Math.abs(deltaPct) < 0.05;
  const up = deltaPct > 0;
  const good = invert ? !up : up;
  const cls = flat ? 'flat' : good ? 'up' : 'down';
  const arrow = flat ? '' : up ? '↑' : '↓';
  const label = `${up ? '+' : ''}${deltaPct.toFixed(1)}%`;
  return h('span', { class: `delta ${cls}`, title: 'Change versus the previous period', 'aria-label': `${label} versus previous period` }, arrow, ` ${Math.abs(deltaPct).toFixed(1)}%`);
}

export function naLine(m) {
  const text = notConnectedText(m);
  if (!text) return null;
  return h('div', { class: 'na-line' }, icon('plug-zap', 'sm'), h('span', null, text));
}

/**
 * KPI card for a Metric.
 * opts: { label, metric, kind, icon, href, invert, hl, compact, big, sub }
 */
export function kpiCard(opts) {
  const m = metric(opts.metric);
  const na = m.value == null;
  const tag = opts.href ? 'a' : 'div';
  const hint = na ? notConnectedText(m) : m.hint || '';
  const valueText = formatBy(opts.kind, m.value);
  const card = h(tag, {
    class: ['card', 'kpi', opts.hl && 'hl', opts.compact && 'compact', opts.big && 'big'],
    href: opts.href || null,
    title: hint || null,
  },
    h('div', { class: 'kpi-label' }, opts.icon ? icon(opts.icon, 'sm') : null, opts.label),
    h('div', { class: ['kpi-value', na && 'na'], 'aria-label': na ? `${opts.label}: not available. ${hint}` : null }, valueText),
    na
      ? h('div', { class: 'kpi-hint' }, hint)
      : (m.deltaPct != null || opts.sub)
        ? h('div', { class: 'kpi-foot' }, deltaEl(m.deltaPct, { invert: opts.invert }), opts.sub ? h('span', null, opts.sub) : m.deltaPct != null ? h('span', null, 'vs previous') : null)
        : null,
    !na && m.hint ? h('div', { class: 'kpi-hint' }, m.hint) : null,
  );
  return card;
}

const HEALTH_LABEL = { healthy: 'Healthy', warning: 'Warning', critical: 'Critical', unknown: 'Unknown' };
export function healthLabel(state) { return HEALTH_LABEL[state] || 'Unknown'; }
export function healthDot(state) { return h('span', { class: `health-dot ${state || 'unknown'}`, 'aria-hidden': 'true' }); }
export function healthPill(name, health, href) {
  const state = (health && health.state) || 'unknown';
  return h(href ? 'a' : 'div', { class: 'health-pill', href: href || null, title: (health && health.detail) || null },
    healthDot(state),
    h('div', null,
      h('div', { class: 'hp-name' }, name),
      h('div', { class: `hp-state state-text ${state}` }, healthLabel(state))),
  );
}

export function btn(label, { icon: ic, kind = '', size = '', onClick, title, type = 'button', disabled, href, ariaLabel } = {}) {
  const cls = ['btn', kind, size, !label && 'icon-only'];
  const kids = [ic ? icon(ic) : null, label ? h('span', null, label) : null];
  if (href) return h('a', { class: cls, href, title, 'aria-label': ariaLabel || (!label ? title : null) }, kids);
  return h('button', { class: cls, type, onClick, title, disabled, 'aria-label': ariaLabel || (!label ? title : null) }, kids);
}

export async function withBusy(button, fn) {
  if (!button) return fn();
  const prev = [...button.childNodes];
  button.disabled = true;
  replace(button, h('span', { class: 'spinner', 'aria-hidden': 'true' }), h('span', null, 'Working…'));
  try { return await fn(); } finally {
    button.disabled = false;
    replace(button, prev);
  }
}

export function seg(options, value, onChange, ariaLabel = 'Options') {
  const wrap = h('div', { class: 'seg', role: 'group', 'aria-label': ariaLabel });
  const render = (v) => {
    clear(wrap);
    for (const o of options) {
      const opt = typeof o === 'string' ? { value: o, label: o } : o;
      wrap.appendChild(h('button', {
        type: 'button', 'aria-pressed': String(opt.value === v),
        onClick: () => { if (opt.value !== v) { render(opt.value); onChange(opt.value); } },
      }, opt.label));
    }
  };
  render(value);
  return wrap;
}

export function tabs(items, current, onChange) {
  const bar = h('div', { class: 'tabs', role: 'tablist' });
  const render = (cur) => {
    clear(bar);
    for (const it of items) {
      bar.appendChild(h('button', {
        type: 'button', role: 'tab', 'aria-selected': String(it.key === cur),
        onClick: () => { render(it.key); onChange(it.key); },
      }, it.icon ? icon(it.icon, 'sm') : null, it.label, it.count != null ? h('span', { class: 'chip', style: { height: '18px', fontSize: '11px' } }, String(it.count)) : null));
    }
  };
  render(current);
  return bar;
}

export function card({ title, meta, tools, body, cls = '', flush = false, id } = {}) {
  const head = title || tools || meta
    ? h('div', { class: 'card-head' },
      h('div', null, title ? h('h2', null, title) : null, meta ? h('div', { class: 'meta' }, meta) : null),
      tools ? h('div', { class: 'row' }, tools) : null)
    : null;
  return h('section', { class: `card ${cls}`, id: id || null },
    head,
    body !== undefined ? h('div', { class: flush ? 'card-body flush' : 'card-body' }, body) : null);
}

export function pageHead(title, sub, tools) {
  return h('div', { class: 'page-head' },
    h('div', null, h('h1', null, title), sub ? h('p', { class: 'sub' }, sub) : null),
    tools ? h('div', { class: 'tools' }, tools) : null);
}

export function kv(pairs) {
  const el = h('div', { class: 'kv' });
  for (const [k, v] of pairs) {
    el.appendChild(h('div', null, k));
    el.appendChild(h('div', null, v == null || v === '' ? DASH : v));
  }
  return el;
}

/* ------------------------------------------------------------------ states */

export function skeletonLines(n = 4) {
  return h('div', { 'aria-hidden': 'true' }, Array.from({ length: n }, (_, i) => h('div', { class: 'skel line', style: { width: `${90 - (i % 3) * 18}%` } })));
}
export function skeletonKpis(n = 4) {
  return h('div', { class: 'grid kpis', 'aria-busy': 'true', 'aria-label': 'Loading' }, Array.from({ length: n }, () =>
    h('div', { class: 'card kpi' }, h('div', { class: 'skel line', style: { width: '45%' } }), h('div', { class: 'skel', style: { height: '26px', width: '60%', marginTop: '6px' } }), h('div', { class: 'skel line', style: { width: '35%' } }))));
}
export function skeletonBlock(height = 240) {
  return h('div', { class: 'skel block', style: { height: `${height}px` }, 'aria-hidden': 'true' });
}
export function skeletonTable(rows = 6, cols = 5) {
  return h('div', { class: 'table-wrap', 'aria-busy': 'true', 'aria-label': 'Loading' },
    h('table', { class: 'tbl' },
      h('thead', null, h('tr', null, Array.from({ length: cols }, () => h('th', null, h('div', { class: 'skel', style: { height: '10px', width: '60px' } }))))),
      h('tbody', null, Array.from({ length: rows }, () => h('tr', null, Array.from({ length: cols }, (_, i) => h('td', null, h('div', { class: 'skel', style: { height: '11px', width: `${50 + ((i * 17) % 40)}%` } }))))))));
}

export function emptyState({ icon: ic = 'inbox', title = 'Nothing here yet', text = '', action = null } = {}) {
  return h('div', { class: 'empty' }, h('div', { class: 'ico' }, icon(ic, 'lg')), h('h3', null, title), text ? h('p', null, text) : null, action);
}

export function errorState(err, retry) {
  const status = err && err.status;
  let title = 'Could not load this';
  let text = (err && err.message) || 'Something went wrong.';
  if (status === 403) { title = 'No permission'; }
  else if (status === 404) { title = 'Not available yet'; text = 'This endpoint is not deployed yet, or the item does not exist.'; }
  else if (status === 0) { title = 'Network problem'; }
  return h('div', { class: 'error-state', role: 'alert' },
    h('div', { class: 'ico' }, icon(status === 403 ? 'lock' : 'triangle-alert', 'lg')),
    h('h3', null, title), h('p', null, text),
    retry && status !== 403 ? btn('Try again', { icon: 'rotate-cw', size: 'sm', onClick: retry }) : null);
}

/**
 * Loads data into a container with a skeleton, an error state with retry, and a render step.
 * Returns a function that reloads.
 */
const loadTokens = new WeakMap();
export function load(container, fetcher, render, { skeleton } = {}) {
  const run = async () => {
    const my = (loadTokens.get(container) || 0) + 1;
    loadTokens.set(container, my);
    replace(container, skeleton ? skeleton() : skeletonLines(5));
    container.setAttribute('aria-busy', 'true');
    try {
      const data = await fetcher();
      if (my !== loadTokens.get(container) || !container.isConnected) return;
      container.removeAttribute('aria-busy');
      clear(container);
      const out = render(data);
      if (out) append(container, [out]);
    } catch (err) {
      if (my !== loadTokens.get(container) || !container.isConnected) return;
      container.removeAttribute('aria-busy');
      if (err && err.silent) return;
      console.warn(err);
      replace(container, errorState(err, run));
    }
  };
  run();
  return run;
}

/* ------------------------------------------------------------------ tables */

/**
 * columns: [{ key, label, num, render(row) -> Node|string, cls, sub(row) }]
 * opts: { onRowClick(row), rowLabel(row), empty: {title, text, icon}, compact, cls }
 */
export function table(columns, rows, opts = {}) {
  if (!rows || !rows.length) return emptyState(opts.empty || { title: 'No rows', text: 'Nothing matches yet.' });
  const thead = h('thead', null, h('tr', null, columns.map((c) => h('th', { class: [c.num && 'num', c.cls], scope: 'col', style: c.width ? { width: c.width } : null }, c.label))));
  const tbody = h('tbody');
  for (const row of rows) {
    const tr = h('tr', null, columns.map((c) => {
      let v = c.render ? c.render(row) : row[c.key];
      if (v == null || v === '') v = DASH;
      const sub = c.sub ? c.sub(row) : null;
      return h('td', { class: [c.num && 'num', c.cls] }, sub ? [h('div', { class: 'cell-main' }, v), h('div', { class: 'cell-sub' }, sub)] : v);
    }));
    if (opts.onRowClick) {
      tr.classList.add('clickable');
      tr.tabIndex = 0;
      tr.setAttribute('role', 'link');
      if (opts.rowLabel) tr.setAttribute('aria-label', opts.rowLabel(row));
      tr.addEventListener('click', (e) => { if (e.target.closest('button, a, input, select')) return; opts.onRowClick(row); });
      tr.addEventListener('keydown', (e) => { if (e.key === 'Enter') opts.onRowClick(row); });
    }
    tbody.appendChild(tr);
  }
  return h('div', { class: ['table-wrap', opts.tall && 'tall'] }, h('table', { class: ['tbl', opts.compact && 'compact', opts.cls] }, thead, tbody));
}

/**
 * Cursor-paginated table. fetchPage(cursor) -> { items, nextCursor, total }.
 * Returns { el, reload }.
 */
export function pagedTable(columns, fetchPage, opts = {}) {
  const el = h('div');
  const stack = [null];
  let idx = 0;
  const go = () => load(el, () => fetchPage(stack[idx]), (data) => {
    const items = (data && data.items) || [];
    const frag = h('div');
    frag.appendChild(table(columns, items, opts));
    if (items.length || idx > 0) {
      const next = data.nextCursor || null;
      if (next && stack.length === idx + 1) stack.push(next);
      frag.appendChild(h('div', { class: 'table-foot' },
        h('span', { class: 'tabular' }, data.total != null ? `${fmt.num(data.total)} total` : `${items.length} shown`, idx > 0 ? ` · page ${idx + 1}` : ''),
        h('div', { class: 'row' },
          btn('Previous', { size: 'sm', icon: 'chevron-left', disabled: idx === 0, onClick: () => { idx -= 1; go(); } }),
          btn('Next', { size: 'sm', disabled: !next, onClick: () => { idx += 1; go(); } }))));
    }
    if (opts.onData) opts.onData(data);
    return frag;
  }, { skeleton: () => skeletonTable(opts.skeletonRows || 8, columns.length) });
  go();
  return { el, reload: () => { stack.length = 1; idx = 0; go(); } };
}

/* ------------------------------------------------------------------ forms */

let fieldSeq = 0;
export function field(label, control, { help, span2 = false, error } = {}) {
  const id = control.id || `f${++fieldSeq}`;
  const target = control.matches && control.matches('input, select, textarea') ? control : control.querySelector && control.querySelector('input, select, textarea');
  if (target && !target.id) target.id = id;
  const helpId = help ? `${target ? target.id : id}-help` : null;
  if (target && helpId) target.setAttribute('aria-describedby', helpId);
  return h('div', { class: ['field', span2 && 'span-2'] },
    h('label', { for: target ? target.id : null }, label),
    control,
    help ? h('div', { class: 'help', id: helpId }, help) : null,
    error ? h('div', { class: 'err' }, error) : null);
}

export function input(attrs = {}) { return h('input', { class: 'input', type: 'text', ...attrs }); }
export function textarea(attrs = {}) { return h('textarea', { class: ['input', attrs.code && 'code'], ...{ ...attrs, code: null } }); }
export function select(options, value, attrs = {}) {
  const s = h('select', { class: 'input', ...attrs });
  for (const o of options) {
    const opt = typeof o === 'string' ? { value: o, label: o } : o;
    s.appendChild(h('option', { value: opt.value, selected: String(opt.value) === String(value ?? '') }, opt.label));
  }
  return s;
}
export function switchEl(label, checked, onChange, { disabled, hideLabel } = {}) {
  const inp = h('input', { type: 'checkbox', role: 'switch', checked, disabled, 'aria-label': hideLabel ? label : null });
  if (onChange) inp.addEventListener('change', () => onChange(inp.checked, inp));
  return h('label', { class: 'switch' }, inp, h('span', { class: 'track', 'aria-hidden': 'true' }), hideLabel ? null : h('span', null, label));
}

/* ------------------------------------------------------------------ toasts */

export function toast(message, tone = 'ok', ms = 4200) {
  const host = document.getElementById('toasts');
  if (!host) return;
  const t = h('div', { class: `toast ${tone}`, role: tone === 'bad' ? 'alert' : 'status' },
    icon(tone === 'bad' ? 'circle-alert' : tone === 'ok' ? 'circle-check' : 'info'),
    h('div', { class: 't-msg' }, message),
    h('button', { type: 'button', 'aria-label': 'Dismiss', onClick: () => t.remove() }, icon('x', 'sm')));
  host.appendChild(t);
  setTimeout(() => t.remove(), ms);
}

export function toastError(err) {
  const missing = err && err.missing && err.missing.length ? ` (missing: ${err.missing.join(', ')})` : '';
  toast(`${(err && err.message) || 'Something went wrong'}${missing}`, 'bad', 6500);
}

/* ------------------------------------------------------------------ modal */

const focusable = 'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

export function openModal({ title, iconName, tone = '', body, footer, wide = false, onClose, labelledBy } = {}) {
  const prevFocus = document.activeElement;
  const titleId = labelledBy || `m${++fieldSeq}`;
  const layer = h('div', { class: 'modal-layer' });
  const scrim = h('div', { class: 'scrim open' });
  const dialog = h('div', { class: ['modal', wide && 'wide'], role: 'dialog', 'aria-modal': 'true', 'aria-labelledby': titleId },
    h('div', { class: 'modal-head' },
      iconName ? h('div', { class: `ico ${tone}` }, icon(iconName)) : null,
      h('div', { style: { flex: '1', minWidth: '0' } }, h('h2', { id: titleId }, title)),
      h('button', { class: 'btn ghost sm icon-only', type: 'button', 'aria-label': 'Close', onClick: () => close() }, icon('x'))),
    h('div', { class: 'modal-body' }, body),
    footer ? h('div', { class: 'modal-foot' }, footer) : null);
  layer.append(scrim, dialog);
  let closed = false;
  function close(result) {
    if (closed) return;
    closed = true;
    document.removeEventListener('keydown', onKey, true);
    layer.remove();
    if (prevFocus && prevFocus.focus) prevFocus.focus();
    if (onClose) onClose(result);
  }
  function onKey(e) {
    if (e.key === 'Escape') { e.stopPropagation(); close(); }
    if (e.key === 'Tab') {
      const f = [...dialog.querySelectorAll(focusable)];
      if (!f.length) return;
      const first = f[0]; const last = f[f.length - 1];
      if (e.shiftKey && document.activeElement === first) { e.preventDefault(); last.focus(); }
      else if (!e.shiftKey && document.activeElement === last) { e.preventDefault(); first.focus(); }
    }
  }
  scrim.addEventListener('click', () => close());
  document.addEventListener('keydown', onKey, true);
  document.body.appendChild(layer);
  const auto = dialog.querySelector('[autofocus]') || dialog.querySelector('.modal-body input, .modal-body textarea, .modal-body select') || dialog.querySelector('.modal-foot .btn');
  setTimeout(() => auto && auto.focus(), 20);
  return { close, dialog };
}

/**
 * Confirmation for every mutation.
 * opts: { title, message, tone: 'bad'|'warn'|'accent', iconName, confirmLabel, danger,
 *         reason: bool | { min, label, placeholder }, typed: string (text the user must type),
 *         fields: [{ name, label, control: Node, get?: () => value, help }],
 *         onConfirm: async ({ reason, values }) => any }  -> resolves with onConfirm's result or null
 */
export function confirmAction(opts) {
  return new Promise((resolve) => {
    const reasonCfg = opts.reason ? { min: 8, label: 'Reason (recorded in the audit log)', placeholder: 'Why are you doing this?', ...(typeof opts.reason === 'object' ? opts.reason : {}) } : null;
    const reasonEl = reasonCfg ? textarea({ rows: 3, placeholder: reasonCfg.placeholder, 'aria-required': 'true', style: { minHeight: '70px' } }) : null;
    const typedEl = opts.typed ? input({ autocomplete: 'off', spellcheck: 'false', placeholder: opts.typed, 'aria-required': 'true' }) : null;
    const errEl = h('div', { class: 'notice bad', hidden: true, role: 'alert' });
    const confirmBtn = h('button', { class: ['btn', opts.danger ? 'danger solid' : 'primary'], type: 'button' }, opts.confirmLabel || 'Confirm');
    const fields = opts.fields || [];

    let counterEl = null;
    let quickRow = null;
    if (reasonCfg) {
      counterEl = h('span', { class: 'small muted', style: { marginLeft: '8px', fontWeight: '400' } }, `(0/${reasonCfg.min} chars)`);
      if (Array.isArray(reasonCfg.quick) && reasonCfg.quick.length) {
        quickRow = h('div', { class: 'quick-reasons' },
          h('span', { class: 'small muted', style: { marginRight: '2px' } }, 'Quick reason:'),
          ...reasonCfg.quick.map((q) => {
            const chip = h('button', { type: 'button', class: 'quick-chip' }, q);
            chip.addEventListener('click', () => {
              if (reasonEl) {
                reasonEl.value = q;
                validate();
                reasonEl.focus();
              }
            });
            return chip;
          }));
      }
    }

    const validate = () => {
      let ok = true;
      if (reasonEl) {
        const len = reasonEl.value.trim().length;
        if (len < reasonCfg.min) {
          ok = false;
          if (counterEl) {
            counterEl.textContent = `(${len}/${reasonCfg.min} chars required)`;
            counterEl.style.color = 'var(--text-3)';
          }
        } else {
          if (counterEl) {
            counterEl.textContent = `(${len} chars ✓)`;
            counterEl.style.color = 'var(--ok)';
          }
        }
      }
      if (typedEl && typedEl.value.trim() !== opts.typed) ok = false;
      confirmBtn.disabled = !ok;
    };
    if (reasonEl) reasonEl.addEventListener('input', validate);
    if (typedEl) typedEl.addEventListener('input', validate);
    validate();

    const bodyParts = [
      opts.message ? (typeof opts.message === 'string' ? h('p', null, opts.message) : opts.message) : null,
      ...fields.map((f) => field(f.label, f.control, { help: f.help })),
      reasonEl ? field(h('span', null, reasonCfg.label, counterEl), h('div', null, reasonEl, quickRow), { help: `At least ${reasonCfg.min} characters required to enable ${opts.confirmLabel || 'confirmation'}.` }) : null,
      typedEl ? field(h('span', null, 'Type ', h('code', null, opts.typed), ' to confirm'), typedEl) : null,
      errEl,
    ];
    let result = null;
    const m = openModal({
      title: opts.title,
      iconName: opts.iconName || (opts.danger ? 'triangle-alert' : 'circle-help'),
      tone: opts.tone || (opts.danger ? 'bad' : 'accent'),
      body: bodyParts,
      footer: [h('button', { class: 'btn', type: 'button', onClick: () => m.close() }, 'Cancel'), confirmBtn],
      wide: opts.wide,
      onClose: () => resolve(result),
    });
    confirmBtn.addEventListener('click', async () => {
      errEl.hidden = true;
      const values = {};
      for (const f of fields) values[f.name] = f.get ? f.get() : (f.control.type === 'checkbox' ? f.control.checked : f.control.value);
      try {
        result = await withBusy(confirmBtn, () => opts.onConfirm({ reason: reasonEl ? reasonEl.value.trim() : undefined, values }));
        if (result === undefined) result = true;
        m.close();
      } catch (err) {
        if (err && err.silent) { m.close(); return; }
        replace(errEl, icon('circle-alert'), h('div', null, (err && err.message) || 'Failed', err && err.missing ? ` (missing: ${err.missing.join(', ')})` : ''));
        errEl.hidden = false;
        validate();
      }
    });
  });
}

/** Asks only for a reason; resolves with the reason string or null. */
export function askReason({ title, message, confirmLabel = 'Continue', min = 8, danger = false, iconName }) {
  return new Promise((resolve) => {
    let got = null;
    confirmAction({ title, message, confirmLabel, danger, iconName, reason: { min }, onConfirm: async ({ reason }) => { got = reason; return true; } })
      .then(() => resolve(got));
  });
}

/* ------------------------------------------------------------------ drawer */

export function openDrawer({ title, body, footer, onClose }) {
  const prevFocus = document.activeElement;
  const scrim = h('div', { class: 'scrim' });
  const titleId = `d${++fieldSeq}`;
  const bodyEl = h('div', { class: 'drawer-body' }, body);
  const footEl = h('div', { class: 'drawer-foot' }, footer);
  if (!footer) footEl.hidden = true;
  const titleEl = h('h2', { id: titleId, class: 'ellipsis' }, title);
  const drawer = h('aside', { class: 'drawer', role: 'dialog', 'aria-modal': 'true', 'aria-labelledby': titleId },
    h('div', { class: 'drawer-head' }, titleEl, h('button', { class: 'btn ghost sm icon-only', type: 'button', 'aria-label': 'Close', onClick: () => close() }, icon('x'))),
    bodyEl, footEl);
  document.body.append(scrim, drawer);
  requestAnimationFrame(() => { scrim.classList.add('open'); drawer.classList.add('open'); });
  const onKey = (e) => { if (e.key === 'Escape' && !document.querySelector('.modal-layer')) close(); };
  document.addEventListener('keydown', onKey);
  scrim.addEventListener('click', () => close());
  setTimeout(() => { const f = drawer.querySelector('.drawer-head button'); if (f) f.focus(); }, 30);
  let closed = false;
  function close() {
    if (closed) return;
    closed = true;
    document.removeEventListener('keydown', onKey);
    scrim.classList.remove('open'); drawer.classList.remove('open');
    setTimeout(() => { scrim.remove(); drawer.remove(); }, 230);
    if (prevFocus && prevFocus.focus) prevFocus.focus();
    if (onClose) onClose();
  }
  return {
    close,
    setBody: (...n) => replace(bodyEl, ...n),
    setFooter: (...n) => { replace(footEl, ...n); footEl.hidden = !n.length; },
    setTitle: (t) => replace(titleEl, t),
    el: drawer,
  };
}

/* ------------------------------------------------------------------ misc */

export function initials(name, email) {
  const src = String(name || email || '?').trim();
  const parts = src.split(/[\s@._-]+/).filter(Boolean);
  return ((parts[0] || '?')[0] + ((parts[1] || '')[0] || '')).toUpperCase();
}

export function copyText(text) {
  try { navigator.clipboard.writeText(String(text)); toast('Copied'); } catch (_) { toast('Copy failed', 'bad'); }
}

export function idCell(id, { len = 10, copy = true } = {}) {
  const s = String(id || '');
  if (!s) return DASH;
  const short = s.length > len + 2 ? `${s.slice(0, len)}…` : s;
  return h('span', { class: 'row', style: { gap: '4px', flexWrap: 'nowrap' } },
    h('code', { title: s }, short),
    copy ? h('button', { class: 'btn ghost sm icon-only', type: 'button', title: 'Copy', 'aria-label': `Copy ${s}`, style: { width: '22px', height: '22px' }, onClick: (e) => { e.stopPropagation(); copyText(s); } }, icon('copy', 'sm')) : null);
}

export function downloadJson(filename, data) {
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
  const url = URL.createObjectURL(blob);
  const a = h('a', { href: url, download: filename });
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 2000);
}

export function debounce(fn, ms = 300) {
  let t;
  return (...a) => { clearTimeout(t); t = setTimeout(() => fn(...a), ms); };
}

export function heatColor(ratio) {
  if (ratio == null || !Number.isFinite(ratio)) return null;
  const a = Math.max(0.04, Math.min(0.85, ratio * 1.6));
  return `color-mix(in srgb, var(--accent) ${Math.round(a * 100)}%, transparent)`;
}
