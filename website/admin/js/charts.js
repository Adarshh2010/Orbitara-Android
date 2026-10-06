/**
 * Chart.js wrapper themed from CSS variables. Charts re-theme when the theme toggles and are
 * destroyed by the router when a page unmounts.
 */

import { h, fmt } from './ui.js';

const live = new Set();

function css(name) {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim();
}

export function palette() {
  return {
    c1: css('--chart-1'), c2: css('--chart-2'), c3: css('--chart-3'), bad: css('--chart-bad'),
    ok: css('--ok'), warn: css('--warn'),
    grid: css('--grid'), text: css('--text-3'), strong: css('--text'), surface: css('--surface'), border: css('--border-strong'),
  };
}

function alpha(color, a) {
  if (color.startsWith('#') && color.length === 7) {
    const n = parseInt(color.slice(1), 16);
    return `rgba(${(n >> 16) & 255}, ${(n >> 8) & 255}, ${n & 255}, ${a})`;
  }
  return color;
}

function baseOptions(p, { yFormat, stacked, legend = false, xMaxTicks = 8, yBeginAtZero = true }) {
  return {
    responsive: true,
    maintainAspectRatio: false,
    animation: { duration: 250 },
    interaction: { mode: 'index', intersect: false },
    plugins: {
      legend: legend ? { display: true, position: 'bottom', align: 'start', labels: { color: p.text, boxWidth: 10, boxHeight: 3, font: { family: 'Geist, system-ui', size: 12 } } } : { display: false },
      tooltip: {
        backgroundColor: p.surface, titleColor: p.strong, bodyColor: p.strong, borderColor: p.border, borderWidth: 1,
        padding: 10, cornerRadius: 8, boxPadding: 4, usePointStyle: true,
        titleFont: { family: 'Geist, system-ui', weight: '600', size: 12 }, bodyFont: { family: 'Geist, system-ui', size: 12 },
        callbacks: yFormat ? { label: (ctx) => ` ${ctx.dataset.label}: ${yFormat(ctx.parsed.y)}` } : {},
      },
    },
    scales: {
      x: {
        stacked, grid: { display: false }, border: { color: p.grid },
        ticks: { color: p.text, maxTicksLimit: xMaxTicks, autoSkip: true, maxRotation: 0, font: { family: 'Geist, system-ui', size: 11 } },
      },
      y: {
        stacked, beginAtZero: yBeginAtZero, grid: { color: p.grid }, border: { display: false },
        ticks: { color: p.text, maxTicksLimit: 5, font: { family: 'Geist, system-ui', size: 11 }, callback: yFormat ? (v) => yFormat(v) : undefined },
      },
    },
  };
}

/**
 * spec: { type: 'line'|'bar', labels, series: [{ label, data, color: 'c1'|'c2'|'c3'|'bad', fill, dashed }],
 *         yFormat, stacked, legend, height }
 */
export function chart(spec) {
  // Charts replaced in place (polling pages) leave detached canvases behind; free them.
  requestAnimationFrame(() => destroyDetachedCharts());
  const canvas = h('canvas', { role: 'img', 'aria-label': spec.ariaLabel || 'Chart' });
  const box = h('div', { class: ['chart-box', spec.size] }, canvas);
  if (!window.Chart) {
    box.textContent = 'Charts unavailable (vendor/chartjs failed to load).';
    return box;
  }
  const build = () => {
    const p = palette();
    const datasets = spec.series.map((s) => {
      const col = p[s.color || 'c1'] || s.color;
      const isLine = (s.type || spec.type) === 'line';
      return {
        type: s.type || spec.type,
        label: s.label,
        data: s.data,
        borderColor: col,
        backgroundColor: isLine ? (s.fill ? alpha(col, 0.12) : col) : alpha(col, s.alpha ?? 0.85),
        fill: !!s.fill,
        borderWidth: isLine ? 2 : 0,
        borderDash: s.dashed ? [4, 4] : undefined,
        pointRadius: 0,
        pointHoverRadius: 4,
        pointBackgroundColor: col,
        tension: 0.3,
        borderRadius: isLine ? 0 : 3,
        maxBarThickness: 22,
        spanGaps: false,
        yAxisID: s.axis || 'y',
      };
    });
    const options = baseOptions(p, spec);
    if (spec.series.some((s) => s.axis === 'y2')) {
      options.scales.y2 = { position: 'right', beginAtZero: true, grid: { display: false }, border: { display: false }, ticks: { color: p.text, maxTicksLimit: 5, font: { size: 11 }, callback: spec.y2Format ? (v) => spec.y2Format(v) : undefined } };
    }
    if (spec.horizontal) { options.indexAxis = 'y'; options.scales.x.grid = { color: p.grid }; options.scales.y.grid = { display: false }; }
    return { type: spec.type, data: { labels: spec.labels, datasets }, options };
  };
  let instance = null;
  const mount = () => {
    if (instance) instance.destroy();
    instance = new window.Chart(canvas, build());
  };
  // Mount once the canvas is in the document.
  requestAnimationFrame(() => { if (canvas.isConnected) mount(); else setTimeout(() => canvas.isConnected && mount(), 60); });
  const entry = { rebuild: mount, destroy: () => instance && instance.destroy(), canvas };
  live.add(entry);
  return box;
}

export function rethemeCharts() {
  for (const c of live) {
    if (!c.canvas.isConnected) { c.destroy(); live.delete(c); continue; }
    c.rebuild();
  }
}

export function destroyDetachedCharts() {
  for (const c of live) {
    if (!c.canvas.isConnected) { c.destroy(); live.delete(c); }
  }
}

export function dayLabel(iso) {
  return fmt.dateShort(iso);
}

export function legend(items) {
  const p = palette();
  return h('div', { class: 'legend' }, items.map(([label, color]) => h('span', null, h('i', { style: { background: p[color] || color } }), label)));
}
