import { h, fmt, card, pageHead, tabs, clear, pagedTable, load, table, statusChip, select, kpiCard, skeletonKpis, skeletonTable } from '../ui.js';
import { purchaseColumns, userCell, dateInput } from '../common.js';

const TABS = [
  { key: 'purchases', label: 'Purchases', icon: 'receipt' },
  { key: 'subscriptions', label: 'Subscriptions', icon: 'repeat' },
  { key: 'products', label: 'Products', icon: 'package' },
  { key: 'refunds', label: 'Refunds', icon: 'undo-2' },
  { key: 'failed', label: 'Failed', icon: 'circle-x' },
];

export async function render(ctx) {
  const { el, query } = ctx;
  const body = h('div');
  const initial = TABS.some((t) => t.key === query.tab) ? query.tab : 'purchases';
  const show = (key) => {
    ctx.setQuery({ tab: key });
    clear(body);
    body.append({ purchases, subscriptions, products, refunds, failed }[key](ctx));
  };
  el.append(pageHead('Payments', 'Store purchases and subscriptions as reported by RevenueCat. Refunds happen in the stores; open a user to find their RevenueCat page.'), tabs(TABS, initial, show), body);
  show(initial);
}

function purchases(ctx) {
  const { api, query } = ctx;
  const status = select([{ value: '', label: 'Any status' }, 'completed', 'pending', 'refunded', 'failed', 'cancelled'].map((o) => (typeof o === 'string' ? { value: o, label: fmt.label(o) } : o)), query.status || '', { 'aria-label': 'Status' });
  const product = h('input', { class: 'input', placeholder: 'Product ID', 'aria-label': 'Product ID', value: query.productId || '' });
  const from = dateInput(query.from, { 'aria-label': 'From date' });
  const to = dateInput(query.to, { 'aria-label': 'To date' });
  const read = () => ({ status: status.value, productId: product.value.trim(), from: from.value, to: to.value });
  let f = read();
  const paged = pagedTable(purchaseColumns(), (cursor) => api.get('/payments/purchases', { ...f, cursor, limit: 50 }), { empty: { icon: 'receipt', title: 'No purchases match', text: 'Purchases appear when the RevenueCat webhook delivers events.' } });
  const apply = () => { f = read(); ctx.setQuery(f); paged.reload(); };
  [status, from, to].forEach((c) => c.addEventListener('change', apply));
  product.addEventListener('change', apply);
  return card({ flush: true, body: h('div', null, h('div', { class: 'filters' }, status, product, h('span', { class: 'small muted' }, 'From'), from, h('span', { class: 'small muted' }, 'to'), to), paged.el) });
}

function subscriptions(ctx) {
  const box = h('div');
  load(box, () => ctx.api.get('/payments/subscriptions'), (d) => {
    const c = d.counts || {};
    return h('div', { class: 'stack lg' },
      h('div', { class: 'grid kpis' },
        kpiCard({ label: 'Active', metric: c.active, hl: true, compact: true }),
        kpiCard({ label: 'Trial', metric: c.trial, compact: true }),
        kpiCard({ label: 'Weekly', metric: c.weekly, compact: true }),
        kpiCard({ label: 'Monthly', metric: c.monthly, compact: true }),
        kpiCard({ label: 'Yearly', metric: c.yearly, compact: true }),
        kpiCard({ label: 'Cancelled', metric: c.cancelled, compact: true }),
        kpiCard({ label: 'Expired', metric: c.expired, compact: true })),
      card({ title: 'Subscriptions', flush: true, body: table([
        { key: 'user', label: 'User', render: (s) => userCell(s.uid, s.userEmail) },
        { key: 'productId', label: 'Product', render: (s) => h('code', null, s.productId || '—') },
        { key: 'period', label: 'Period', render: (s) => fmt.label(s.period) },
        { key: 'status', label: 'Status', render: (s) => statusChip(s.status) },
        { key: 'startedAt', label: 'Started', render: (s) => fmt.date(s.startedAt) },
        { key: 'expiresAt', label: 'Expires', render: (s) => fmt.date(s.expiresAt) },
        { key: 'willRenew', label: 'Renews', render: (s) => (typeof s.willRenew === 'boolean' ? s.willRenew ? 'Yes' : 'No' : 'Unknown') },
      ], d.items || [], { empty: { icon: 'repeat', title: 'No subscriptions yet' } }) }));
  }, { skeleton: () => h('div', { class: 'stack lg' }, skeletonKpis(7), skeletonTable()) });
  return box;
}

function products(ctx) {
  const box = h('div');
  load(box, () => ctx.api.get('/payments/products'), (d) => h('div', { class: 'stack' },
    ...(d.notes || []).map((note) => h('p', { class: 'small muted' }, note)),
    card({ flush: true, body: table([
    { key: 'label', label: 'Product', render: (p) => p.label || p.productId, sub: (p) => p.productId },
    { key: 'type', label: 'Type', render: (p) => fmt.label(p.type) },
    { key: 'purchases', label: 'Purchases', num: true, render: (p) => fmt.num(p.purchases) },
    { key: 'revenueUsd', label: 'Recorded gross (USD)', num: true, render: (p) => fmt.usd(p.revenueUsd),
      sub: (p) => p.revenueUsd == null ? `${p.unknownGrossPrices || 0} missing price(s), ${p.unclassifiedEvents || 0} unclassified event(s). Known subtotal: ${fmt.usd(p.knownGrossUsd)}` : null },
    { key: 'refunds', label: 'Refunds', num: true, render: (p) => fmt.num(p.refunds) },
    { key: 'refundsUsd', label: 'Recorded refunds (USD)', num: true, render: (p) => fmt.usd(p.refundsUsd),
      sub: (p) => p.refundsUsd == null ? `${p.unknownRefundPrices} missing refund price(s). Known subtotal: ${fmt.usd(p.knownRefundsUsd)}` : null },
    { key: 'netUsd', label: 'Gross less refunds (USD)', num: true, render: (p) => fmt.usd(p.netUsd) },
  ], d.items || [], { empty: { icon: 'package', title: 'No products seen yet' } }) })), { skeleton: () => skeletonTable(6, 5) });
  return box;
}

function simpleList(ctx, path, empty) {
  const paged = pagedTable(purchaseColumns(), (cursor) => ctx.api.get(path, { cursor, limit: 50 }), { empty });
  return card({ flush: true, body: paged.el });
}
function refunds(ctx) { return simpleList(ctx, '/payments/refunds', { icon: 'undo-2', title: 'No refunds', text: 'Refunds reported by the stores will appear here.' }); }
function failed(ctx) { return simpleList(ctx, '/payments/failed', { icon: 'circle-check', title: 'No failed payments', text: 'Billing issues and failed renewals will appear here.' }); }
