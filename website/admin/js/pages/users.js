import { h, fmt, card, pageHead, pagedTable, select, input, btn, statusChip, idCell, initials } from '../ui.js';
import { dateInput, subscriptionChip } from '../common.js';

export async function render(ctx) {
  const { el, api, query } = ctx;
  const f = {
    q: query.q || '', field: query.field || 'any', signupFrom: query.signupFrom || '', signupTo: query.signupTo || '',
    country: query.country || '', subscription: query.subscription || '', status: query.status || '',
    sort: query.sort || 'newest',
  };

  const fieldSel = select([{ value: 'any', label: 'Any field' }, { value: 'uid', label: 'User ID' }, { value: 'email', label: 'Email' }, { value: 'name', label: 'Name' }], f.field, { 'aria-label': 'Search field' });
  const q = input({ type: 'search', value: f.q, placeholder: 'Search users…  ( / )', 'aria-label': 'Search users', 'data-page-search': '' });
  const from = dateInput(f.signupFrom, { 'aria-label': 'Signed up from' });
  const to = dateInput(f.signupTo, { 'aria-label': 'Signed up to' });
  const country = input({ value: f.country, placeholder: 'Country (e.g. IN)', 'aria-label': 'Country code', maxlength: '2', style: { width: '130px', textTransform: 'uppercase' } });
  const sub = select([{ value: '', label: 'Any plan' }, { value: 'free', label: 'Free' }, { value: 'pro', label: 'Pro' }, { value: 'trial', label: 'Trial' }, { value: 'expired', label: 'Expired' }], f.subscription, { 'aria-label': 'Subscription' });
  const status = select([{ value: '', label: 'Any status' }, { value: 'active', label: 'Active' }, { value: 'blocked', label: 'Blocked' }, { value: 'deleted', label: 'Deleted' }], f.status, { 'aria-label': 'Status' });
  const sortSel = select([
    { value: 'newest', label: 'Sort: Newest first' },
    { value: 'oldest', label: 'Sort: Oldest first' },
    { value: 'last_active', label: 'Sort: Last opened' },
  ], f.sort, { 'aria-label': 'Sort order' });

  const read = () => ({
    q: q.value.trim(), field: fieldSel.value, signupFrom: from.value, signupTo: to.value,
    country: country.value.trim().toUpperCase(), subscription: sub.value, status: status.value,
    sort: sortSel.value,
  });

  const signupThText = h('span', null, `Signed up${f.sort === 'oldest' ? ' ↑' : f.sort === 'newest' ? ' ↓' : ''}`);
  const activeThText = h('span', null, `Last active${f.sort === 'last_active' ? ' ↓' : ''}`);

  const updateSortIndicators = () => {
    const s = sortSel.value;
    signupThText.textContent = `Signed up${s === 'newest' ? ' ↓' : s === 'oldest' ? ' ↑' : ''}`;
    activeThText.textContent = `Last active${s === 'last_active' ? ' ↓' : ''}`;
  };

  const signupSortBtn = h('button', {
    type: 'button',
    class: 'th-sort-btn',
    title: 'Sort by signup date (New to old / Old to new)',
    onClick: (e) => {
      e.stopPropagation();
      sortSel.value = sortSel.value === 'newest' ? 'oldest' : 'newest';
      apply();
    },
  }, signupThText);

  const activeSortBtn = h('button', {
    type: 'button',
    class: 'th-sort-btn',
    title: 'Sort by recently active / last opened',
    onClick: (e) => {
      e.stopPropagation();
      sortSel.value = 'last_active';
      apply();
    },
  }, activeThText);

  const cols = [
    { key: 'user', label: 'User', render: (u) => h('div', { class: 'row', style: { gap: '10px', flexWrap: 'nowrap' } },
      h('span', { class: 'avatar', 'aria-hidden': 'true' }, initials(u.name, u.email)),
      h('div', { style: { minWidth: 0 } }, h('div', { class: 'cell-main ellipsis', style: { maxWidth: '240px' } }, u.name || u.email || u.uid), h('div', { class: 'cell-sub ellipsis', style: { maxWidth: '240px' } }, u.email || ''))) },
    { key: 'uid', label: 'User ID', render: (u) => idCell(u.uid) },
    { key: 'country', label: 'Country', render: (u) => u.country || '—' },
    { key: 'platform', label: 'Platform', render: (u) => fmt.label(u.platform) || '—', sub: (u) => (u.appVersion ? `v${u.appVersion}` : null) },
    { key: 'signupAt', label: signupSortBtn, render: (u) => h('span', { class: 'nowrap' }, fmt.date(u.signupAt)) },
    { key: 'lastActiveAt', label: activeSortBtn, render: (u) => h('span', { class: 'nowrap', title: u.lastActiveAt || '' }, fmt.rel(u.lastActiveAt)) },
    { key: 'subscription', label: 'Plan', render: (u) => subscriptionChip(u.subscription) },
    { key: 'status', label: 'Status', render: (u) => statusChip(u.status) },
  ];

  let current = read();
  const paged = pagedTable(cols, (cursor) => api.get('/users', { ...current, cursor, limit: 50 }), {
    onRowClick: (u) => ctx.navigate(`/users/${encodeURIComponent(u.uid)}`),
    rowLabel: (u) => `Open ${u.email || u.uid}`,
    empty: { icon: 'users', title: 'No users found', text: 'Try another search or loosen the filters.' },
  });

  const apply = () => {
    current = read();
    ctx.setQuery(current);
    updateSortIndicators();
    paged.reload();
  };
  q.addEventListener('keydown', (e) => { if (e.key === 'Enter') apply(); });
  for (const c of [fieldSel, from, to, sub, status, sortSel]) c.addEventListener('change', apply);
  country.addEventListener('change', apply);

  const reset = btn('Reset', { kind: 'ghost', size: '', onClick: () => {
    q.value = ''; fieldSel.value = 'any'; from.value = ''; to.value = ''; country.value = ''; sub.value = ''; status.value = '';
    sortSel.value = 'newest';
    apply();
  } });

  el.append(
    pageHead('Users', 'Exact user ID or email; name prefix, ignoring letter case. Trial labels require app Pro access and an unexpired trial record. Birth details are never shown here.'),
    card({
      flush: true,
      body: h('div', null,
        h('div', { class: 'filters', role: 'search' },
          h('div', { class: 'search-combo' }, fieldSel, q),
          btn('Search', { kind: 'primary', icon: 'search', onClick: apply })),
        h('div', { class: 'filters', style: { paddingTop: '10px', paddingBottom: '10px' } },
          h('span', { class: 'small muted' }, 'Signed up'), from, h('span', { class: 'small muted' }, 'to'), to, country, sub, status, sortSel, reset),
        paged.el),
    }),
  );
  if (!f.q && window.matchMedia('(min-width: 900px)').matches) setTimeout(() => q.focus(), 50);
}
