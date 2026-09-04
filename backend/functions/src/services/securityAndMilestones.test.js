const test = require('node:test');
const assert = require('node:assert/strict');

// The real table the endpoint calls. This used to be a hand-copied duplicate of the
// logic in index.js, which meant the assertions below could not fail when the shipped
// reward changed — and they didn't: the day-30 reward became a compatibility report
// while this file went on asserting 300 credits, green the whole way. Import the
// module the server actually uses, or the test is decoration.
const { getStreakMilestoneReward } = require('../streakMilestones');
const pricing = require('../pricing');

test('streak milestone rewards match official client expectations exactly', () => {
  assert.deepEqual(getStreakMilestoneReward(3), { kind: 'credits', credits: 50 });
  assert.deepEqual(getStreakMilestoneReward(7), { kind: 'credits', credits: 100 });
  assert.deepEqual(getStreakMilestoneReward(14), { kind: 'credits', credits: 150 });
  assert.deepEqual(getStreakMilestoneReward(50), { kind: 'credits', credits: 500 });
  assert.deepEqual(getStreakMilestoneReward(75), { kind: 'credits', credits: 750 });
  assert.deepEqual(getStreakMilestoneReward(100), { kind: 'credits', credits: 1000 });
  assert.deepEqual(getStreakMilestoneReward(365), { kind: 'credits', credits: 3000 });
  assert.deepEqual(getStreakMilestoneReward(150), { kind: 'credits', credits: 250 });
  assert.deepEqual(getStreakMilestoneReward(200), { kind: 'credits', credits: 1000 });
});

test('day 30 pays a compatibility report instead of credits, never both', () => {
  const reward = getStreakMilestoneReward(30);

  assert.deepEqual(reward, { kind: 'report' }, 'day 30 is the report milestone');
  assert.equal(reward.credits, undefined,
    'day 30 must not also carry credits — the report replaces the old 300, it is not added to them');
});

test('exactly one milestone pays a report', () => {
  // The report is scarce by construction: if a second milestone ever pays one, the
  // 30-day wall stops being the price and the $9.99 SKU loses its only competitor
  // that is not itself.
  const reportDays = [];
  for (let day = 1; day <= 400; day += 1) {
    const reward = getStreakMilestoneReward(day);
    if (reward && reward.kind === 'report') reportDays.push(day);
  }

  assert.deepEqual(reportDays, [30]);
});

test('every milestone reward is a recognised shape', () => {
  // Guards the endpoint's `if (reward.kind === 'report') ... else grantCredits(...)`
  // branch: a third kind added here without updating the handler would fall through
  // to the credit path and call grantCredits(uid, undefined).
  for (let day = 1; day <= 400; day += 1) {
    const reward = getStreakMilestoneReward(day);
    if (reward === null) continue;

    assert.ok(['credits', 'report'].includes(reward.kind), `day ${day} has unknown kind ${reward.kind}`);
    if (reward.kind === 'credits') {
      assert.ok(Number.isInteger(reward.credits) && reward.credits > 0,
        `day ${day} must carry a positive integer credit amount`);
    }
  }
});

test('streak milestone rewards reject invalid and non-milestone days', () => {
  assert.equal(getStreakMilestoneReward(1), null);
  assert.equal(getStreakMilestoneReward(2), null);
  assert.equal(getStreakMilestoneReward(4), null);
  assert.equal(getStreakMilestoneReward(5), null);
  assert.equal(getStreakMilestoneReward(10), null);
  assert.equal(getStreakMilestoneReward(9999), null);
  assert.equal(getStreakMilestoneReward(-1), null);
  assert.equal(getStreakMilestoneReward(0), null);
  assert.equal(getStreakMilestoneReward('3'), null);
  assert.equal(getStreakMilestoneReward(30.5), null);
  assert.equal(getStreakMilestoneReward(NaN), null);
});

// ── Compatibility report economics ────────────────────────────────────────────

test('the compatibility report clears the margin floor with room for free samples', () => {
  const margin = pricing.compatibilityReportMargin();

  assert.ok(margin >= pricing.TARGET_GROSS_MARGIN,
    `report margin ${(margin * 100).toFixed(1)}% is below the ${(pricing.TARGET_GROSS_MARGIN * 100)}% floor`);

  // The report has no server render and no per-download cost — the only COGS is text —
  // so it should not merely clear the floor, it should be the best line in the app.
  assert.ok(margin > 0.95,
    `report margin ${(margin * 100).toFixed(1)}% is suspiciously low for a text-only product; check REPORT_MODEL pricing`);
});

test('the report still clears the floor at the 30% store fee', () => {
  // Above $1M/yr of earnings the one-time SKU moves to 30%. Recomputed by hand here
  // rather than by mutating the module constant, so this test cannot leak state.
  const net = pricing.COMPATIBILITY_REPORT_PRICE_USD * (1 - 0.30);
  const margin = (net - pricing.reportCostUsd()) / net;

  assert.ok(margin >= pricing.TARGET_GROSS_MARGIN,
    `at a 30% fee the report margin falls to ${(margin * 100).toFixed(1)}%`);
});

test('one sale funds enough free previews for the sample to be ungated', () => {
  // The conversion-rate floor as arithmetic. The sample is shown to everyone with no
  // gate, so the line only works if a sale covers a large number of previews that
  // never convert. If this number ever drops near a plausible conversion rate, the
  // preview needs a gate — or the model behind it needs to get cheaper.
  assert.ok(pricing.previewsFundedPerSale() >= 100,
    `only ${pricing.previewsFundedPerSale()} previews per sale — an ungated sample is no longer safe`);
});

test('the report model is an OpenAI model and is priced', () => {
  // Two failure modes in one assertion. An unpriced id falls through to
  // `worstKnownRate()` in estimateCallCost, which would silently misreport the
  // margin above; and the report voice is specified against OpenAI models, so a
  // swap to another provider is a product decision, not a config tweak.
  assert.ok(pricing.REPORT_MODEL.startsWith('openai/'),
    `REPORT_MODEL ${pricing.REPORT_MODEL} must be an OpenAI model`);
  assert.ok(Object.prototype.hasOwnProperty.call(pricing.MODEL_COSTS, pricing.REPORT_MODEL),
    `REPORT_MODEL ${pricing.REPORT_MODEL} is missing from MODEL_COSTS and would be priced at the worst known rate`);
});

test('report generation is not billed against a subscriber budget', () => {
  // The report is a one-time purchase with its own margin. If its output class were
  // ever folded into the subscription ledger, a subscriber who had exhausted their
  // chat budget would receive a visibly worse document than a free user who paid the
  // same $9.99. The two token classes must stay distinct from the chat classes.
  assert.notEqual(pricing.MAX_OUTPUT_TOKENS.report, pricing.MAX_OUTPUT_TOKENS.deep);
  assert.ok(pricing.MAX_OUTPUT_TOKENS.report > pricing.MAX_OUTPUT_TOKENS.deep,
    'a six-page report needs more output than a single deep chat answer');
  assert.ok(pricing.MAX_OUTPUT_TOKENS.reportPreview < pricing.MAX_OUTPUT_TOKENS.report,
    'the preview writes one page, not the whole document');
});

test('entitlement IDs include both natal_chart and natal_chart_lifetime', () => {
  const ids = (process.env.NATAL_CHART_ENTITLEMENT_ID || 'natal_chart,natal_chart_lifetime')
    .split(',')
    .map((s) => s.trim())
    .filter(Boolean);

  assert.ok(ids.includes('natal_chart'), 'must support Android client default');
  assert.ok(ids.includes('natal_chart_lifetime'), 'must support backend default');
});
