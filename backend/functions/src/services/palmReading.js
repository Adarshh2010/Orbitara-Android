'use strict';

const LINE_IDS = new Set(['life', 'heart', 'head']);
const METRIC_IDS = ['life', 'heart', 'head', 'mounts'];
const LENGTHS = new Set(['short', 'medium', 'long']);

/**
 * Per-area metrics. `clarity` is how plainly the feature shows in this photo; `strength`
 * is how strongly its visible traits express the area's traditional theme. Both are
 * dropped (never defaulted) when missing, so the app shows no number instead of a made-up
 * one. An area the model could not see has no strength: an unseen line cannot score.
 */
function normalizePalmMetrics(value) {
  if (!value || typeof value !== 'object') return {};
  const out = {};
  const pct = n => (typeof n === 'number' && Number.isFinite(n) && n >= 0 && n <= 100 ? Math.round(n) : null);
  for (const id of METRIC_IDS) {
    const m = value[id];
    if (!m || typeof m !== 'object') continue;
    const clarity = pct(m.clarity);
    if (clarity === null) continue;
    const strength = clarity >= 25 ? pct(m.strength) : null;
    const entry = { clarity };
    if (strength !== null) entry.strength = strength;
    if (LENGTHS.has(m.length)) entry.length = m.length;
    out[id] = entry;
  }
  return out;
}

/** Model output is untrusted. Never turn a malformed reply into a successful paid reading. */
function normalizePalmReading(value) {
  if (!value || typeof value !== 'object' || typeof value.isValidPalm !== 'boolean') {
    throw new Error('Invalid palm response');
  }
  if (!value.isValidPalm) return { isValidPalm: false, lifeLine: '', heartLine: '', headLine: '', mounts: '', traces: [], metrics: {} };
  const result = { isValidPalm: true };
  for (const key of ['lifeLine', 'heartLine', 'headLine', 'mounts']) {
    if (typeof value[key] !== 'string' || !value[key].trim() || value[key].length > 2800) {
      throw new Error('Incomplete palm response');
    }
    result[key] = value[key].trim();
  }
  const seen = new Set();
  result.traces = (Array.isArray(value.traces) ? value.traces : []).filter(trace => {
    if (!trace || !LINE_IDS.has(trace.id) || seen.has(trace.id) || !Array.isArray(trace.points)) return false;
    if (trace.points.length < 3 || trace.points.length > 24) return false;
    if (!trace.points.every(p => Array.isArray(p) && p.length === 2 &&
      p.every(n => typeof n === 'number' && Number.isFinite(n) && n >= 0 && n <= 1))) return false;
    // Reject a collapsed path; do not repair guesses into a plausible-looking line.
    const length = trace.points.slice(1).reduce((sum, p, i) => sum + Math.hypot(p[0] - trace.points[i][0], p[1] - trace.points[i][1]), 0);
    if (length < 0.025 || length > 2) return false;
    seen.add(trace.id);
    return true;
  }).map(({ id, points }) => ({ id, points }));
  result.metrics = normalizePalmMetrics(value.metrics);
  return result;
}

module.exports = { normalizePalmReading, normalizePalmMetrics };
