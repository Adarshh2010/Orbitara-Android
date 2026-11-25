const test = require('node:test');
const assert = require('node:assert');

const pricing = require('../pricing');
const aiService = require('./aiService');
const reportService = require('./compatibilityReportService');

/**
 * The paid report's routing, prompt and identity.
 *
 * Firestore is not stubbed here, so `generateReportText` and the storage helpers are out
 * of scope — those need the emulator. What is covered is everything that decided wrongly
 * before this service existed: which model a report resolves to, how many tokens it is
 * allowed, what the prompt is forbidden to claim, and whether a caller can choose the
 * document it writes into.
 */

const SUBJECT = {
  userName: 'Aria',
  partnerName: 'Julian',
  userSign: 'Scorpio',
  partnerSign: 'Cancer',
  userElement: 'Water',
  partnerElement: 'Water',
  aspect: 'Trine',
  overall: 91,
  verdict: 'Rare alignment',
  houseOverlay: 'fifth house of romance',
  facets: [
    { label: 'Passion', score: 94, note: 'magnetic from the first hour' },
    { label: 'Trust', score: 90, note: 'earned quickly, then assumed' },
    { label: 'Communication', score: 84, note: 'mostly unspoken, which cuts both ways' },
    { label: 'Longevity', score: 92, note: 'built to last if the weather is faced' },
  ],
};

// --- Routing ---------------------------------------------------------------

test('a report resolves to the paid-report model for everyone', () => {
  assert.strictEqual(aiService.resolveModel('report', false), pricing.REPORT_MODEL);
  assert.strictEqual(aiService.resolveModel('report', true), pricing.REPORT_MODEL);
  assert.equal(pricing.REPORT_MODEL, 'anthropic/claude-sonnet-5.5');
});

test('a paying free user is not capped at the free output ceiling', () => {
  const cls = aiService.resolveResponseClass({ isPremium: false, taskType: 'report', depth: 'full' });
  assert.strictEqual(cls, 'report');
  // The bug this replaces: falling through to 'free' capped a six-page purchased
  // document at roughly two pages, for exactly the buyers most likely to pay for it.
  // The free ceiling grew for longer Ask answers (Oct 2026); the report stays at twice it or more.
  assert.ok(
    pricing.MAX_OUTPUT_TOKENS.report >= pricing.MAX_OUTPUT_TOKENS.free * 2,
    'report ceiling must be materially larger than the free tier',
  );
});

test('preview mode is cheap and full mode is not', () => {
  assert.strictEqual(
    aiService.resolveResponseClass({ isPremium: false, taskType: 'report', depth: 'preview' }),
    'reportPreview',
  );
  assert.ok(pricing.MAX_OUTPUT_TOKENS.reportPreview < pricing.MAX_OUTPUT_TOKENS.report);
});

test('report routing does not disturb chat or horoscope routing', () => {
  assert.strictEqual(aiService.resolveModel('chat', true), pricing.STANDARD_MODEL);
  assert.strictEqual(aiService.resolveModel('chat', false), pricing.STANDARD_MODEL);
  // Shared per-sign horoscope: the horoscope writer for everyone (12 calls a day in total).
  assert.strictEqual(aiService.resolveModel('horoscope', false), pricing.HOROSCOPE_MODEL);
  assert.strictEqual(
    aiService.resolveResponseClass({ isPremium: true, taskType: 'chat', depth: 'deep' }),
    'deep',
  );
  assert.strictEqual(
    aiService.resolveResponseClass({ isPremium: false, taskType: 'chat', depth: 'standard' }),
    'free',
  );
});

// --- Identity --------------------------------------------------------------

test('the same couple always lands on the same document', () => {
  const a = reportService.reportIdFor('Julian', '15 Jul 1994');
  const b = reportService.reportIdFor('  julian  ', '15 Jul 1994');
  assert.strictEqual(a, b, 'name casing and padding must not fork the document');
  // This is what makes the preview and the purchase one artifact: the paragraphs read
  // before paying are the paragraphs kept after.
  assert.notStrictEqual(a, reportService.reportIdFor('Julian', '16 Jul 1994'));
  assert.notStrictEqual(a, reportService.reportIdFor('Julianne', '15 Jul 1994'));
});

test('the document id carries no personal data and is path-safe', () => {
  const id = reportService.reportIdFor("Ana-María O'Brien", '1 Jan 2000');
  assert.match(id, /^[0-9a-f]{24}$/);
  assert.ok(!id.toLowerCase().includes('ana'));
});

// --- The prompt ------------------------------------------------------------

test('the prompt forbids inventing placements it does not have', () => {
  const prompt = reportService.buildReportPrompt({ ...SUBJECT, preview: false });
  for (const banned of ['ascendant', 'rising', 'houses', 'Moon', 'Venus', 'Mars', 'degrees', 'transits']) {
    assert.ok(prompt.includes(banned), `the prohibition must name ${banned} explicitly`);
  }
  assert.ok(/NEVER WRITE AS IF YOU DID/.test(prompt));
});

test('the prompt hands over every fact the engine actually has', () => {
  const prompt = reportService.buildReportPrompt({ ...SUBJECT, preview: false });
  assert.ok(prompt.includes('Scorpio') && prompt.includes('Cancer'));
  assert.ok(prompt.includes('Trine'));
  assert.ok(prompt.includes('91 of 100'));
  assert.ok(prompt.includes('Rare alignment'));
  for (const f of SUBJECT.facets) {
    assert.ok(prompt.includes(`${f.label}: ${f.score}`), `${f.label} score must reach the model`);
    // The note is the only per-facet sentence the engine writes. Sending the tone label
    // instead — a single word derived from the facet's own name — would hand the model
    // nothing it could not already infer from the label.
    assert.ok(prompt.includes(f.note), `${f.label} note must reach the model`);
  }
  assert.ok(prompt.includes('fifth house of romance'));
});

test('the prompt bans the formatting the PDF renderer cannot draw', () => {
  const prompt = reportService.buildReportPrompt({ ...SUBJECT, preview: false });
  assert.ok(prompt.includes('No emojis'));
  assert.ok(prompt.includes('No bullet points'));
  assert.ok(prompt.includes('No markdown'));
});

test('the preview asks for one chapter and the full report for six', () => {
  const preview = reportService.buildReportPrompt({ ...SUBJECT, preview: true });
  const full = reportService.buildReportPrompt({ ...SUBJECT, preview: false });

  assert.ok(preview.includes('ONLY the opening chapter'));
  assert.ok(preview.includes('Where You Meet'));
  assert.ok(!preview.includes('Keep This'), 'the preview must not spend tokens on the close');
  // It has to stop somewhere a reader wants to keep going — that is the whole job of a
  // sample that is trying to convert.
  assert.ok(/page turn/.test(preview));

  assert.ok(full.includes('Keep This'));
  assert.ok(full.includes('The Weather Between You'));
  assert.ok(full.length > preview.length);
});

test('both people are named in the report the buyer keeps', () => {
  const full = reportService.buildReportPrompt({ ...SUBJECT, preview: false });
  assert.ok(full.includes('Aria, In Their Eyes'));
  assert.ok(full.includes('Julian, In Yours'));
});

test('the prompt survives a reading with no facets or overlay', () => {
  const prompt = reportService.buildReportPrompt({
    ...SUBJECT, facets: [], houseOverlay: '', preview: false,
  });
  assert.ok(prompt.includes('Scorpio'));
  assert.ok(!prompt.includes('undefined'));
  assert.ok(!prompt.includes('null'));
  assert.ok(!/\n\n\n/.test(prompt), 'empty fields must not leave holes in the prompt');
});

// --- Economics -------------------------------------------------------------

test('generation is priced from the report model, not a chat tier', () => {
  const cost = pricing.estimateCallCost(
    pricing.REPORT_MODEL,
    pricing.REPORT_INPUT_TOKENS,
    pricing.MAX_OUTPUT_TOKENS.report,
  );
  assert.ok(cost > 0, 'REPORT_MODEL must have a price in MODEL_COSTS');
  assert.ok(cost < pricing.netRevenue(pricing.COMPATIBILITY_REPORT_PRICE_USD));
});

test('a free preview stays affordable enough to leave ungated', () => {
  assert.ok(
    pricing.previewsFundedPerSale() >= 100,
    'if one sale cannot fund 100 previews the sample needs a gate',
  );
});
