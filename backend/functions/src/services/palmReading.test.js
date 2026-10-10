const test = require('node:test');
const assert = require('node:assert/strict');
const { normalizePalmReading } = require('./palmReading');
const reading = { isValidPalm: true, lifeLine: 'A visible curve.', heartLine: 'A shallow crease.', headLine: 'Not clear in this photo.', mounts: 'The base of the thumb is visible.' };
test('palm responses require genuine complete text and strict booleans', () => {
  for (const bad of [null, {}, { ...reading, isValidPalm: 'false' }, { ...reading, heartLine: '' }]) {
    assert.throws(() => normalizePalmReading(bad));
  }
  assert.deepEqual(normalizePalmReading({ isValidPalm: false }).traces, []);
});
test('palm geometry rejects invalid, duplicate, collapsed, and out-of-frame paths', () => {
  const trace = { id: 'life', points: [[0.2, 0.3], [0.3, 0.4], [0.4, 0.5]] };
  const r = normalizePalmReading({ ...reading, healthScore: 98, traces: [trace, trace,
    { id: 'head', points: [[0, 0], [2, 0], [1, 1]] },
    { id: 'heart', points: [[0, 0], [0, 0], [0, 0]] }] });
  assert.deepEqual(r.traces, [trace]);
  assert.equal(r.healthScore, undefined);
});
