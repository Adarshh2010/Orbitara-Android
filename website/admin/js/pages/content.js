import { h, fmt, card, pageHead, load, table, select, input, btn, statusChip, skeletonTable, debounce } from '../ui.js';

export const CONTENT_TYPES = ['daily_card', 'daily_horoscope', 'cosmic_climate', 'celestial_event', 'article', 'guidance', 'tarot_meaning', 'numerology', 'zodiac', 'home_section', 'explore_section', 'banner', 'paywall_copy'];

export async function render(ctx) {
  const { el, api, query } = ctx;
  const type = select([{ value: '', label: 'All types' }, ...CONTENT_TYPES.map((t) => ({ value: t, label: fmt.label(t) }))], query.type || '', { 'aria-label': 'Type' });
  const status = select([{ value: '', label: 'Any status' }, ...['draft', 'scheduled', 'published', 'archived'].map((s) => ({ value: s, label: fmt.label(s) }))], query.status || '', { 'aria-label': 'Status' });
  const q = input({ type: 'search', placeholder: 'Search titles…', value: query.q || '', 'aria-label': 'Search content', 'data-page-search': '' });
  const box = h('div');
  const reload = () => {
    const f = { type: type.value, status: status.value, q: q.value.trim() };
    ctx.setQuery(f);
    load(box, () => api.get('/content', f), (d) => table([
      { key: 'title', label: 'Title', render: (c) => c.title || '(untitled)', sub: (c) => (c.tags && c.tags.length ? c.tags.join(', ') : null) },
      { key: 'type', label: 'Type', render: (c) => fmt.label(c.type) },
      { key: 'status', label: 'Status', render: (c) => statusChip(c.status), sub: (c) => (c.status === 'scheduled' && c.publishAt ? fmt.dateTime(c.publishAt) : null) },
      { key: 'locale', label: 'Locale', render: (c) => c.locale || '—' },
      { key: 'updatedAt', label: 'Updated', render: (c) => fmt.rel(c.updatedAt), sub: (c) => c.updatedBy || null },
      { key: 'version', label: 'Version', num: true, render: (c) => (c.version != null ? `v${c.version}` : '—') },
    ], d.items || [], {
      onRowClick: (c) => ctx.navigate(`/content/${encodeURIComponent(c.id)}`),
      rowLabel: (c) => `Edit ${c.title || c.id}`,
      empty: { icon: 'library', title: 'No content found', text: ctx.can('content.write') ? 'Create the first item with “New content”.' : 'Nothing matches these filters.' },
    }), { skeleton: () => skeletonTable(8, 6) });
  };
  [type, status].forEach((c) => c.addEventListener('change', reload));
  q.addEventListener('input', debounce(reload, 350));
  el.append(
    pageHead('Content', 'Daily cards, horoscopes, articles, banners and paywall copy shown in the app.', ctx.can('content.write') ? btn('New content', { kind: 'primary', icon: 'plus', href: '#/content/new' }) : null),
    card({ flush: true, body: h('div', null, h('div', { class: 'filters' }, h('div', { class: 'grow' }, q), type, status), box) }));
  reload();
}
