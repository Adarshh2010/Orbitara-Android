import { h, fmt, pageHead, card, load, pagedTable, table, btn, seg, kpiCard, openDrawer, kv, statusChip, emptyState, replace, skeletonLines, DASH } from '../ui.js';
import { enc } from '../api.js';
import { RANGE_OPTIONS, poll, userCell } from '../common.js';

const cost = (n) => typeof n === 'number' && Number.isFinite(n) ? n < .01 ? `$${n.toFixed(6)}` : fmt.usd(n) : DASH;
const source = (s) => ({ openrouter: 'OpenRouter charge', estimate: 'Budget estimate', unknown: 'Cost unavailable' }[s] || 'Cost unavailable');

export function render(ctx) {
  let range = RANGE_OPTIONS.some((r) => r.value === ctx.query.range) ? ctx.query.range : '7d';
  const totals = h('div');
  const prices = h('div');
  const stamp = h('span', null, 'Latest requests appear first.');
  let firstPage = true;
  const columns = [
    { key: 'at', label: 'Time', render: (r) => fmt.dateTime(r.at), sub: (r) => fmt.rel(r.at) },
    { key: 'uid', label: 'Reader', render: (r) => userCell(r.uid, r.userEmail, r.userName) },
    { key: 'question', label: 'Question', cls: 'wrap', render: (r) => r.question, sub: (r) => `${fmt.label(r.plan)} · ${r.language} · ${r.depth}` },
    { key: 'status', label: 'Status', render: (r) => statusChip(r.status) },
    { key: 'model', label: 'Model', render: (r) => [...new Set((r.calls || []).map((c) => c.model).filter(Boolean))].join(', ') || DASH,
      sub: (r) => r.calls?.length > 1 ? `${r.calls.length} measured calls (includes retries)` : null },
    { key: 'costUsd', label: 'AI cost', num: true, render: (r) => cost(r.costUsd), sub: (r) => source(r.costSource) },
    { key: 'latencyMs', label: 'Time taken', num: true, render: (r) => fmt.ms(r.latencyMs) },
  ];
  const list = pagedTable(columns, async (cursor) => {
    firstPage = !cursor;
    const result = await ctx.api.get('/ai/logs', { range, cursor, limit: 25 });
    replace(stamp, `Updated ${new Date().toLocaleTimeString()} · latest first · UTC date ranges`);
    return result;
  }, { empty: { icon: 'messages-square', title: 'No Ask requests in these dates',
    text: 'This history begins after the logging backend is deployed. Earlier questions cannot be reconstructed from usage totals.' },
    onRowClick: (r) => openLog(ctx, r.id), rowLabel: (r) => `Read question and answer: ${r.question}` });

  const refreshTotals = () => load(totals, () => ctx.api.get('/ai/logs/summary', { range }), (d) => {
    const t = d.totals || {};
    if (d.status === 'no_data') return emptyState({ title: 'No captured Ask activity yet', text: d.note });
    return h('div', { class: 'stack' }, h('div', { class: 'grid kpis' },
      kpiCard({ label: 'Questions attempted', metric: t.questions }),
      kpiCard({ label: 'Answers completed', metric: t.completed }),
      kpiCard({ label: 'Failed readings', metric: t.failed, invert: true }),
      kpiCard({ label: 'OpenRouter charges', metric: t.reportedCostUsd, kind: 'usdMicro', sub: 'provider-reported amounts' }),
      kpiCard({ label: 'Cost per billed answer', metric: d.costPerBilledAnswerUsd, kind: 'usdMicro', sub: `${t.fullyBilledAnswers || 0} completed answers with full charges` }),
      kpiCard({ label: 'Estimated charges', metric: t.estimatedCostUsd, kind: 'usdMicro', sub: 'separate from confirmed charges' }),
      kpiCard({ label: 'Unknown costs', metric: t.unknownCosts, sub: 'excluded from cost totals' }),
      kpiCard({ label: 'Input tokens', metric: t.inputTokens }),
      kpiCard({ label: 'Output tokens', metric: t.outputTokens }),
      kpiCard({ label: 'Cache tokens read', metric: t.callsWithCacheReadsReported ? t.cacheReadTokens : null, sub: t.callsWithCacheReadsReported ? `${t.cacheHitCalls} hits across ${t.callsWithCacheReadsReported} calls with metadata` : 'No provider metadata' }),
      kpiCard({ label: 'Cache tokens written', metric: t.callsWithCacheWritesReported ? t.cacheWriteTokens : null, sub: t.callsWithCacheWritesReported ? `${t.cacheWriteCalls} writes across ${t.callsWithCacheWritesReported} calls with metadata` : 'No provider metadata' }),
      kpiCard({ label: 'Missing token usage', metric: t.unknownTokenUsage, sub: 'requests excluded from token totals' })),
      h('p', { class: 'small muted' }, d.note));
  });
  const refresh = () => { list.reload(); refreshTotals(); };
  const auto = h('input', { type: 'checkbox', checked: true, 'aria-label': 'Refresh latest requests automatically' });
  ctx.onCleanup(poll(() => { if (auto.checked && firstPage) refresh(); }, 20000));
  ctx.el.append(
    pageHead('Ask logs & costs', 'Actual Ask questions, the answer returned by Orbitara, and the OpenRouter calls behind it.', [
      seg(RANGE_OPTIONS, range, (v) => { range = v; ctx.setQuery({ range }); refresh(); }, 'Date range'),
      btn('Refresh', { icon: 'rotate-cw', onClick: refresh })]),
    h('div', { class: 'stack lg' },
      h('div', { class: 'notice' }, h('div', null, 'Private reader content · access is audited · questions and answers are retained for 30 days. System prompts, chart context and conversation history are excluded.')),
      totals,
      card({ title: 'Latest questions', meta: stamp, tools: h('label', { class: 'row small', style: { gap: '6px' } }, auto, 'Auto-refresh latest page'), flush: true, body: list.el }),
      card({ title: 'Prices used by the backend', meta: 'USD reference prices and estimated model rates', body: prices })));
  refreshTotals();
  load(prices, () => ctx.api.get('/ai/logs/pricing'), (d) => h('div', { class: 'stack' },
    h('p', { class: 'small muted' }, d.note),
    h('h3', null, 'Pro plans'), table([
      { key: 'label', label: 'Plan' }, { key: 'priceUsd', label: 'Reference price', num: true, render: (p) => fmt.usd(p.priceUsd) },
      { key: 'productId', label: 'Store product ID' },
    ], d.plans),
    h('h3', null, 'Question packs'), table([
      { key: 'label', label: 'Pack' }, { key: 'questions', label: 'Questions', num: true },
      { key: 'priceUsd', label: 'Reference price', num: true, render: (p) => fmt.usd(p.priceUsd) },
    ], d.questionPacks),
    h('h3', null, 'Model budget rates'), table([
      { key: 'model', label: 'Model' }, { key: 'inputPerM', label: 'Input / 1M tokens', num: true, render: (p) => fmt.usd(p.inputPerM) },
      { key: 'outputPerM', label: 'Output / 1M tokens', num: true, render: (p) => fmt.usd(p.outputPerM) },
    ], d.models)));
}

export function openLog(ctx, id) {
  const drawer = openDrawer({ title: 'Ask question & answer', body: skeletonLines(8) });
  load(drawer.el.querySelector('.drawer-body'), () => ctx.api.get(`/ai/logs/${enc(id)}`), (r) => {
    const provider = h('div');
    return h('div', { class: 'stack lg' },
      statusChip(r.status),
      h('section', null, h('h3', null, 'Question'), h('p', { style: { whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' } }, r.question)),
      h('section', null, h('h3', null, 'Answer returned to the app'), h('p', { style: { whiteSpace: 'pre-wrap', overflowWrap: 'anywhere' } }, visibleAnswer(r.answer) || r.error || 'No answer was recorded.')),
      kv([['Reader', userCell(r.uid, r.userEmail, r.userName)], ['Time', fmt.dateTime(r.at)], ['Language', r.language], ['Plan', fmt.label(r.plan)],
        ['Total AI cost', cost(r.costUsd)], ['Cost source', source(r.costSource)], ['Time taken', fmt.ms(r.latencyMs)],
        ['Questions charged', fmt.num(r.chargedQuestions)], ['Questions refunded', r.refundedQuestions == null ? 'Refund not confirmed; check the reader’s ledger.' : fmt.num(r.refundedQuestions)],
        ['Input tokens', fmt.num(r.inputTokens)], ['Output tokens', fmt.num(r.outputTokens)]]),
      r.pendingModelCalls ? h('p', { class: 'small muted' }, `Provider usage is pending or unavailable for ${r.pendingModelCalls} model call(s).`) : null,
      h('h3', null, 'Model calls'), table([
        { key: 'model', label: 'Model' }, { key: 'generationId', label: 'OpenRouter ID' },
        { key: 'inputTokens', label: 'Input', num: true }, { key: 'outputTokens', label: 'Output', num: true },
        { key: 'cacheReadTokens', label: 'Cache read', num: true, render: (c) => fmt.num(c.cacheReadTokens) },
        { key: 'cacheWriteTokens', label: 'Cache write', num: true, render: (c) => fmt.num(c.cacheWriteTokens) },
        { key: 'costUsd', label: 'Cost', num: true, render: (c) => cost(c.costUsd), sub: (c) => source(c.costSource) },
      ], r.calls || [], { empty: { title: 'No measured model calls', text: 'The request may have failed before OpenRouter reported usage. No zero-cost assumption is made.' } }),
      btn('Check OpenRouter records', { icon: 'refresh-cw', onClick: () => load(provider, () => ctx.api.get(`/ai/logs/${enc(id)}/openrouter`), (d) => {
        if (!d.items?.length) return emptyState({ title: 'No provider records available', text: d.hint });
        return h('div', { class: 'stack' }, d.items.map((item) => item.status !== 'ok'
          ? h('p', { class: 'small muted' }, `${item.id}: ${item.hint}`)
          : card({ title: item.id, body: kv([['Model', item.model], ['Provider', item.provider_name], ['Provider charge (USD)', cost(item.total_cost)],
            ['Input tokens', fmt.num(item.native_tokens_prompt ?? item.tokens_prompt)], ['Output tokens', fmt.num(item.native_tokens_completion ?? item.tokens_completion)],
            ['Cached tokens', fmt.num(item.native_tokens_cached)], ['Cache discount', cost(item.cache_discount)],
            ['Provider latency', fmt.ms(item.latency)], ['Finish reason', item.finish_reason]]) })));
      }) }), provider,
      h('p', { class: 'small muted' }, 'Provider records are fetched by the backend with its existing OpenRouter key. A missing or delayed record is shown as unavailable. Raw prompts and hidden reasoning are not retrieved.'));
  });
}

/**
 * The answer as the reader saw it: everything before the hidden data marker, without stray data
 * fragments an older reply let through (`, "…?"]`). Mirrors aiService.separateLeakedMeta.
 */
function visibleAnswer(answer) {
  if (!answer) return '';
  let body = String(answer).replace(/\[{1,2}\s*ORBITARA[\s_-]*META\s*\]{1,2}/gi, '[[ORBITARA_META]]').split('[[ORBITARA_META]]')[0];
  const json = body.search(/\n?[ \t]*(?:```(?:json)?\s*)?\{\s*"?(?:followUps|basis|follow_ups)"?\s*:/i);
  if (json >= 0) body = body.slice(0, json);
  const lines = body.trimEnd().split('\n');
  const fragment = (l) => { const t = l.trim(); return t && (/^[\[\]{},"'\s:]+$/.test(t) || /"?(followUps|basis|evidence)"?\s*:/i.test(t) || (/^[,\[\s]*"[^"]{2,240}"[\s,\]}]*$/.test(t) && /[\],]|^,/.test(t))); };
  while (lines.length && fragment(lines[lines.length - 1])) lines.pop();
  return lines.join('\n').trim();
}
