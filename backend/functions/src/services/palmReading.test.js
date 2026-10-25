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
test('palm metrics keep only bounded, observed numbers', () => {
  const r = normalizePalmReading({ ...reading, metrics: {
    life: { clarity: 82.4, strength: 71, length: 'long' },
    heart: { clarity: 12, strength: 90 },
    head: { clarity: 140, strength: 50 },
    mounts: { strength: 60 },
    bogus: { clarity: 50, strength: 50 },
  } });
  assert.deepEqual(r.metrics, { life: { clarity: 82, strength: 71, length: 'long' }, heart: { clarity: 12 } });
  assert.deepEqual(normalizePalmReading(reading).metrics, {});
});

test('book-length palm paragraphs survive normalization without losing breaks or accepting oversized text', () => {
  const chapter = 'A visible detail. '.repeat(28).trim() + '\n\n' +
    'An everyday possibility. '.repeat(24).trim() + '\n\n' + 'One practical thought. '.repeat(16).trim() + '\n\n' + 'A question to reflect on. '.repeat(16).trim();
  const result = normalizePalmReading({ ...reading, heartLine: chapter });
  assert.equal(result.heartLine, chapter);
  assert.equal(result.heartLine.split('\n\n').length, 4);
  assert.throws(() => normalizePalmReading({ ...reading, heartLine: 'x'.repeat(2801) }));
});
