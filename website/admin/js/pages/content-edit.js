import { h, icon, fmt, card, load, field, input, textarea, select, btn, statusChip, confirmAction, toast, toastError, openModal, skeletonLines, emptyState, withBusy } from '../ui.js';
import { enc } from '../api.js';
import { CONTENT_TYPES } from './content.js';

const FLOW = ['draft', 'preview', 'published', 'scheduled', 'archived'];

export async function render(ctx) {
  const { el, api, params } = ctx;
  const isNew = params.id === 'new';
  if (isNew) {
    if (!ctx.can('content.write')) { el.append(emptyState({ icon: 'lock', title: 'Your role cannot create content' })); return; }
    ctx.setTitle('New content');
    el.append(editor(ctx, { type: ctx.query.type || 'article', status: 'draft', locale: 'en', tags: [], data: {}, title: '', body: '' }, true));
    return;
  }
  const box = h('div');
  el.append(box);
  const reload = () => load(box, () => api.get(`/content/${enc(params.id)}`), (item) => {
    ctx.setTitle(item.title || 'Untitled');
    return editor(ctx, item, false, reload);
  }, { skeleton: () => skeletonLines(12) });
  reload();
}

function editor(ctx, item, isNew, reload) {
  const canWrite = ctx.can('content.write');
  const canPublish = ctx.can('content.publish');
  const ro = !canWrite || (item.status === 'published' && !canPublish);

  const title = input({ value: item.title || '', placeholder: 'Title shown in the app', readOnly: ro, maxlength: '200' });
  const type = select(CONTENT_TYPES.map((t) => ({ value: t, label: fmt.label(t) })), item.type, { disabled: ro });
  const locale = input({ value: item.locale || 'en', placeholder: 'en', readOnly: ro, maxlength: '10' });
  const tags = input({ value: (item.tags || []).join(', '), placeholder: 'comma, separated', readOnly: ro });
  const body = textarea({ rows: 10, readOnly: ro, placeholder: 'Body text (Markdown supported in the app)' });
  body.value = item.body || '';
  const data = textarea({ rows: 8, code: true, readOnly: ro, spellcheck: 'false' });
  data.value = JSON.stringify(item.data || {}, null, 2);
  const dataErr = h('div', { class: 'err', role: 'alert' });
  data.addEventListener('input', () => {
    try { JSON.parse(data.value || '{}'); dataErr.textContent = ''; data.removeAttribute('aria-invalid'); } catch (e) { dataErr.textContent = `Invalid JSON: ${e.message}`; data.setAttribute('aria-invalid', 'true'); }
  });

  const collect = () => {
    let parsed;
    try { parsed = JSON.parse(data.value || '{}'); } catch (e) { throw new Error('The JSON data is not valid.'); }
    if (!title.value.trim()) throw new Error('Add a title first.');
    return {
      title: title.value.trim(), type: type.value, locale: locale.value.trim() || 'en',
      tags: tags.value.split(',').map((t) => t.trim()).filter(Boolean), body: body.value, data: parsed,
    };
  };

  const save = async (button) => {
    let payload;
    try { payload = collect(); } catch (e) { toast(e.message, 'bad'); return null; }
    try {
      const saved = await withBusy(button, () => (isNew ? ctx.api.post('/content', payload) : ctx.api.put(`/content/${enc(item.id)}`, payload)));
      toast(saved.status === 'published' ? 'Published content updated' : isNew ? 'Saved as draft' : 'Changes saved');
      if (isNew && saved && saved.id) ctx.navigate(`/content/${encodeURIComponent(saved.id)}`);
      else if (reload) reload();
      return saved;
    } catch (err) { toastError(err); return null; }
  };

  const preview = async () => {
    const box = h('div');
    openModal({ title: 'Preview', iconName: 'eye', wide: true, body: box });
    if (isNew) {
      let p; try { p = collect(); } catch (e) { box.append(h('p', null, e.message)); return; }
      box.append(renderPreview({ title: p.title, body: p.body, data: p.data }, true));
      return;
    }
    load(box, () => ctx.api.get(`/content/${enc(item.id)}/preview`), (r) => renderPreview(r.rendered || {}, false), { skeleton: () => skeletonLines(6) });
  };

  const transition = async (kind) => {
    const dt = input({ type: 'datetime-local' });
    const cfg = {
      publish: { title: 'Publish now?', message: 'It becomes available on the app’s next content refresh. Cached copies can take up to five minutes to refresh.', label: 'Publish', ic: 'send' },
      schedule: { title: 'Schedule publishing', message: 'Choose when this goes live. Times are in your local timezone and stored in UTC.', label: 'Schedule', ic: 'calendar-clock', fields: [{ name: 'publishAt', label: 'Publish at', control: dt }] },
      archive: { title: 'Archive this item?', message: 'It is removed from the app. You can publish it again later.', label: 'Archive', ic: 'archive', danger: true },
      unpublish: { title: 'Unpublish?', message: 'It goes back to draft and disappears from the app.', label: 'Unpublish', ic: 'eye-off' },
    }[kind];
    const res = await confirmAction({
      title: cfg.title, message: cfg.message, iconName: cfg.ic, danger: cfg.danger, confirmLabel: cfg.label, fields: cfg.fields,
      onConfirm: ({ values }) => {
        const bodyObj = {};
        if (kind === 'schedule') {
          if (!values.publishAt) throw new Error('Pick a date and time.');
          const at = new Date(values.publishAt);
          if (at.getTime() < Date.now()) throw new Error('Pick a time in the future.');
          bodyObj.publishAt = at.toISOString();
        }
        return ctx.api.post(`/content/${enc(item.id)}/${kind}`, bodyObj);
      },
    });
    const done = { publish: 'Published', schedule: 'Scheduled', archive: 'Archived', unpublish: 'Moved back to draft' };
    if (res) { toast(done[kind]); if (reload) reload(); }
  };

  const saveBtn = !ro ? btn(isNew ? 'Create draft' : item.status === 'published' ? 'Update published content' : 'Save changes', { icon: 'save', onClick: (e) => save(e.currentTarget) }) : null;
  const actions = [
    btn('Preview', { icon: 'eye', onClick: preview }),
    saveBtn,
    !isNew && canPublish && item.status !== 'published' ? btn('Schedule', { icon: 'calendar-clock', onClick: () => transition('schedule') }) : null,
    !isNew && canPublish && item.status !== 'published' ? btn('Publish', { icon: 'send', kind: 'primary', onClick: () => transition('publish') }) : null,
    !isNew && canPublish && (item.status === 'published' || item.status === 'scheduled') ? btn('Unpublish', { icon: 'eye-off', onClick: () => transition('unpublish') }) : null,
    !isNew && canPublish && item.status !== 'archived' ? btn('Archive', { icon: 'archive', kind: 'danger', onClick: () => transition('archive') }) : null,
  ].filter(Boolean);

  const status = item.status || 'draft';
  const flow = h('div', { class: 'status-flow', 'aria-label': `Status: ${status}` }, FLOW.map((s, i) => [
    i ? h('span', { 'aria-hidden': 'true' }, '→') : null,
    h('span', { class: `stp ${s === status ? 'cur' : ''}` }, fmt.label(s)),
  ]));

  const versions = Array.isArray(item.versions) ? item.versions : [];
  return h('div', null,
    h('div', { class: 'page-head' },
      h('div', null,
        h('h1', null, isNew ? 'New content' : item.title || 'Untitled'),
        h('div', { class: 'row mt-1', style: { gap: '10px' } }, statusChip(status), item.status === 'scheduled' && item.publishAt ? h('span', { class: 'small muted' }, `Goes live ${fmt.dateTime(item.publishAt)}`) : null, !isNew && item.version != null ? h('span', { class: 'small muted' }, `v${item.version} · updated ${fmt.rel(item.updatedAt)}${item.updatedBy ? ` by ${item.updatedBy}` : ''}`) : null)),
      h('div', { class: 'tools' }, actions)),
    ro ? h('div', { class: 'notice', style: { marginBottom: '14px' } }, icon('lock'), h('div', null,
      canWrite ? 'Read only: editing published content requires publish permission.' : 'Read only: your role cannot edit content.')) : null,
    h('div', { class: 'grid split' },
      card({ title: 'Content', tools: flow, body: h('div', { class: 'form-grid' },
        field('Title', title, { span2: true }),
        field('Type', type),
        field('Locale', locale, { help: 'Language code, e.g. en, hi' }),
        field('Tags', tags, { span2: true }),
        field('Body', body, { span2: true }),
        h('div', { class: 'field span-2' }, h('label', { for: data.id || (data.id = 'content-json') }, 'Data (JSON)'), data, h('div', { class: 'help' }, 'Structured fields the app reads for this type, e.g. card, sign, date.'), dataErr)) }),
      card({ title: 'Version history', flush: true, body: versions.length
        ? h('ul', { class: 'list' }, versions.map((v) => h('li', null, icon('git-commit-horizontal', 'sm'), h('div', null, h('div', { class: 'li-title' }, `Version ${v.version}`), h('div', { class: 'li-sub' }, `${fmt.dateTime(v.at)} · ${v.by || 'unknown'}`)))))
        : emptyState({ icon: 'rotate-ccw-clock', title: isNew ? 'Not saved yet' : 'No earlier versions' }) })));
}

function renderPreview(r, local) {
  return h('div', { class: 'stack' },
    local ? h('div', { class: 'notice' }, icon('info'), h('div', null, 'Local preview of unsaved changes.')) : null,
    h('div', { class: 'card pad', style: { background: 'var(--surface-2)' } },
      h('h3', { style: { fontSize: '18px', color: 'var(--text)', marginBottom: '8px' } }, r.title || '(untitled)'),
      h('p', { style: { whiteSpace: 'pre-wrap', color: 'var(--text)' } }, r.body || '')),
    r.data && Object.keys(r.data).length ? h('pre', { class: 'json' }, JSON.stringify(r.data, null, 2)) : null);
}

