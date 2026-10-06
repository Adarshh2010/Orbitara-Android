/** Helpers shared by several pages. */

import { h, fmt, statusChip, chip, DASH, idCell } from './ui.js';

export const RANGE_OPTIONS = [
  { value: 'today', label: 'Today' },
  { value: '7d', label: '7D' },
  { value: '30d', label: '30D' },
];

export function userCell(uid, email, name) {
  if (!uid && !email) return DASH;
  const label = name || email || uid;
  return h('div', { style: { minWidth: '0' } },
    uid ? h('a', { href: `#/users/${encodeURIComponent(uid)}`, class: 'cell-main', style: { textDecoration: 'none' } }, label) : h('span', { class: 'cell-main' }, label),
    name && email ? h('div', { class: 'cell-sub' }, email) : uid && label !== uid ? h('div', { class: 'cell-sub mono' }, uid.length > 14 ? `${uid.slice(0, 12)}…` : uid) : null);
}

export const STORE_LABEL = { app_store: 'App Store', play_store: 'Google Play', stripe: 'Stripe', promotional: 'Promotional', amazon: 'Amazon' };

export function purchaseColumns({ withUser = true } = {}) {
  return [
    { key: 'product', label: 'Product', render: (p) => p.productLabel || p.productId, sub: (p) => (p.productLabel ? p.productId : null) },
    withUser ? { key: 'user', label: 'User', render: (p) => userCell(p.uid, p.userEmail) } : null,
    { key: 'amount', label: 'Amount', num: true, render: (p) => fmt.money(p.amount, p.currency), sub: (p) => (p.currency && p.currency !== 'USD' && p.amountUsd != null ? fmt.usd(p.amountUsd) : null) },
    { key: 'currency', label: 'Currency', render: (p) => p.currency || DASH },
    { key: 'at', label: 'Date', render: (p) => h('span', { class: 'nowrap', title: p.at || '' }, fmt.dateTime(p.at)) },
    { key: 'store', label: 'Store', render: (p) => STORE_LABEL[p.store] || fmt.label(p.store) || DASH, sub: (p) => (p.environment && p.environment !== 'production' && p.environment !== 'PRODUCTION' ? fmt.label(p.environment) : null) },
    { key: 'status', label: 'Status', render: (p) => statusChip(p.status) },
    { key: 'tx', label: 'Transaction ID', render: (p) => idCell(p.transactionId, { len: 12 }) },
  ].filter(Boolean);
}

export const REPORT_STEPS = ['queued', 'generating', 'generated', 'delivered'];

export function reportFlow(status) {
  const idx = REPORT_STEPS.indexOf(status);
  const bad = status === 'failed' || status === 'cancelled';
  const parts = [];
  REPORT_STEPS.forEach((s, i) => {
    if (i) parts.push(h('span', { 'aria-hidden': 'true' }, '→'));
    const cls = idx > i ? 'done' : idx === i ? (s === 'delivered' ? 'done' : 'cur') : '';
    parts.push(h('span', { class: `stp ${cls}` }, fmt.label(s)));
  });
  if (bad) { parts.push(h('span', { 'aria-hidden': 'true' }, '·')); parts.push(h('span', { class: 'stp bad' }, fmt.label(status))); }
  return h('div', { class: 'status-flow', 'aria-label': `Status: ${status}` }, parts);
}

export const REPORT_TYPE_LABEL = { compatibility: 'Compatibility', natal: 'Natal chart', forecast2027: 'Forecast 2027', partner_change: 'Partner change' };
export function reportTypeLabel(t) { return REPORT_TYPE_LABEL[t] || fmt.label(t); }

export function subscriptionChip(s) {
  return statusChip(s, s === 'pro' ? 'Pro' : null);
}

export function dateInput(value, attrs = {}) {
  return h('input', { class: 'input', type: 'date', value: value || '', ...attrs });
}

export function todayIso(offsetDays = 0) {
  const d = new Date(Date.now() + offsetDays * 86400000);
  return d.toISOString().slice(0, 10);
}

/** Visible-only polling. Returns a stop function. */
export function poll(fn, ms) {
  let timer = null;
  let stopped = false;
  const tick = async () => {
    if (stopped) return;
    if (document.visibilityState === 'visible') { try { await fn(); } catch (_) {} }
    if (!stopped) timer = setTimeout(tick, ms);
  };
  const onVis = () => { if (document.visibilityState === 'visible' && !stopped) { clearTimeout(timer); tick(); } };
  document.addEventListener('visibilitychange', onVis);
  timer = setTimeout(tick, ms);
  return () => { stopped = true; clearTimeout(timer); document.removeEventListener('visibilitychange', onVis); };
}

export function sourceNote(text) {
  return h('p', { class: 'tiny muted mt-2' }, text);
}

export function pctBar(ratio, tone = 'accent') {
  const w = ratio == null ? 0 : Math.max(0, Math.min(1, ratio)) * 100;
  const col = tone === 'bad' ? 'var(--bad)' : tone === 'ok' ? 'var(--ok)' : tone === 'warn' ? 'var(--warn)' : 'var(--accent)';
  return h('div', { style: { height: '6px', background: 'var(--surface-2)', borderRadius: '4px', overflow: 'hidden', minWidth: '60px' }, 'aria-hidden': 'true' },
    h('div', { style: { width: `${w}%`, height: '100%', background: col, borderRadius: '4px' } }));
}

export { chip };
