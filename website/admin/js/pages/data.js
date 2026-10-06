import { h, icon, fmt, card, pageHead, load, table, btn, confirmAction, toast, skeletonTable, emptyState, replace, DASH } from '../ui.js';
import { enc } from '../api.js';

export async function render(ctx) {
  const { el, api, query } = ctx;
  const listBox = h('div');
  const browseBox = h('div');
  const isOwner = ctx.me.role === 'owner';

  const browse = (c) => {
    ctx.setQuery({ collection: c.key });
    const box = h('div');
    replace(browseBox, card({ title: `Browse · ${c.label}`, meta: 'Safe summaries only: no birth data, no secrets', tools: btn('Close', { size: 'sm', kind: 'ghost', icon: 'x', onClick: () => { replace(browseBox); ctx.setQuery({ collection: '' }); } }), flush: true, body: box }));
    let stack = [null]; let idx = 0;
    const go = () => load(box, () => api.get(`/data/${enc(c.key)}`, { cursor: stack[idx], limit: 50 }), (d) => {
      const items = d.items || [];
      if (!items.length) return emptyState({ icon: 'database', title: 'This collection is empty' });
      const keys = [...new Set(items.flatMap((it) => Object.keys(it)))].slice(0, 8);
      if (d.nextCursor && stack.length === idx + 1) stack.push(d.nextCursor);
      return h('div', null,
        table(keys.map((k) => ({ key: k, label: k, render: (row) => cellValue(row[k]) })), items, { compact: true }),
        h('div', { class: 'table-foot' }, h('span', null, `${items.length} shown${idx ? ` · page ${idx + 1}` : ''}`), h('div', { class: 'row' },
          btn('Previous', { size: 'sm', disabled: idx === 0, onClick: () => { idx -= 1; go(); } }),
          btn('Next', { size: 'sm', disabled: !d.nextCursor, onClick: () => { idx += 1; go(); } }))));
    }, { skeleton: () => skeletonTable(8, 6) });
    stack = [null]; idx = 0; go();
    browseBox.scrollIntoView({ behavior: 'smooth', block: 'start' });
  };

  load(listBox, () => api.get('/data/collections'), (d) => {
    const items = d.items || [];
    const pre = items.find((c) => c.key === query.collection);
    if (pre) setTimeout(() => browse(pre), 0);
    return table([
      { key: 'label', label: 'Collection', render: (c) => c.label, sub: (c) => c.key },
      { key: 'count', label: 'Documents', num: true, render: (c) => (c.count == null ? h('span', { class: 'muted', title: 'Count not available' }, DASH) : fmt.num(c.count)) },
      { key: 'go', label: '', render: (c) => btn('Browse', { size: 'sm', icon: 'eye', onClick: () => browse(c) }) },
    ], items, { empty: { icon: 'database', title: 'No collections reported' } });
  }, { skeleton: () => skeletonTable(8, 3) });

  const purge = async () => {
    const res = await confirmAction({
      title: 'Purge soft-deleted users?', danger: true, iconName: 'trash',
      message: h('div', { class: 'stack', style: { gap: '8px' } },
        h('p', null, 'Permanently deletes every soft-deleted account whose grace period has ended: profile, birth data, reports, journal and auth record.'),
        h('div', { class: 'notice bad' }, icon('triangle-alert'), h('div', null, h('strong', null, 'This cannot be undone. '), 'Purchases records required for tax and refunds are kept in anonymised form.'))),
      typed: 'PURGE', reason: true, confirmLabel: 'Purge permanently',
      onConfirm: ({ reason }) => api.post('/data/purge-deleted-users', { reason, confirm: 'PURGE' }),
    });
    if (res) toast(res.purged != null ? `Purged ${fmt.num(res.purged)} accounts` : 'Purge complete');
  };

  el.append(
    pageHead('Data management', 'Controlled, read-only browsing of server collections and the deletion pipeline.'),
    h('div', { class: 'stack lg' },
      card({ title: 'Collections', flush: true, body: listBox }),
      browseBox,
      card({ title: 'Danger zone', cls: 'danger-zone', body: h('div', { class: 'row between' },
        h('div', null, h('div', { class: 'strong' }, 'Purge soft-deleted users'), h('div', { class: 'small muted' }, isOwner ? 'Owner only. Needs a recent sign-in, a reason and typed confirmation.' : 'Only the owner can purge.')),
        btn('Purge…', { kind: 'danger', icon: 'trash', disabled: !isOwner, onClick: purge })) })));
}

function cellValue(v) {
  if (v == null) return DASH;
  if (typeof v === 'boolean') return v ? 'true' : 'false';
  if (typeof v === 'number') return fmt.num1(v);
  if (typeof v === 'string') {
    if (/^\d{4}-\d{2}-\d{2}T/.test(v)) return fmt.dateTime(v);
    return v.length > 48 ? `${v.slice(0, 46)}…` : v;
  }
  const s = JSON.stringify(v);
  return h('code', { class: 'tiny', title: s.slice(0, 500) }, s.length > 40 ? `${s.slice(0, 38)}…` : s);
}
