const crypto = require('crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const pricing = require('../pricing');
const aiService = require('./aiService');

/**
 * Generation and storage for the paid 2027 Year Forecast.
 *
 * ## How it works
 *
 * The client sends the user's full natal chart data (sun, moon, ascendant, houses,
 * nakshatras, degrees). The server builds a structured prompt that references every
 * real placement, calls the report model, and stores the result permanently in
 * Firestore. Re-opens are free and return the exact same text.
 *
 * ## Why LLM instead of templates
 *
 * The previous implementation (`YearForecast2027Engine.kt`) used hardcoded string
 * templates with sign-name interpolation. Every Aries Sun user got the identical
 * 12 monthly forecasts with "$sunSign" swapped in. A user comparing their report
 * with a friend's would see identical sentences with one word changed.
 *
 * This generates genuinely unique prose for each natal chart, referencing the
 * specific house positions, planetary aspects, and nakshatra of the individual.
 *
 * ## Cost math
 *
 * Haiku 4.5: ~4K input tokens ($0.004) + ~8K output tokens ($0.040) = ~$0.044/report.
 * Revenue: $14.99. Margin: 99.7%. Even at Sonnet pricing ($0.44), margin is 97%.
 * After first generation, every re-open is $0.00 (cached in Firestore).
 *
 * ## Storage
 *
 * Reports are stored under `users/{uid}/yearForecasts/{reportId}`.
 * `reportId` is derived from the chart hash, so regenerating the same chart
 * returns the same document.
 */

const COLLECTION = 'yearForecasts';

/**
 * Stable document id for a user's year forecast.
 *
 * Derived from the natal chart positions so the same chart always maps to the
 * same document. A user who deletes and re-purchases gets the same text, and
 * two devices requesting simultaneously race to write the same doc.
 */
function reportIdFor(sunSign, moonSign, ascSign, birthDay, birthMonth, birthYear) {
  const normalized = [
    String(sunSign || '').toLowerCase(),
    String(moonSign || '').toLowerCase(),
    String(ascSign || '').toLowerCase(),
    String(birthDay || 0),
    String(birthMonth || 0),
    String(birthYear || 0),
    '2027',
  ].join('|');
  return crypto.createHash('sha256').update(normalized).digest('hex').slice(0, 24);
}

/**
 * Build the year forecast prompt.
 *
 * The prompt is structured to produce a JSON response with specific sections.
 * Each section references the user's actual natal chart positions.
 */
function buildForecastPrompt({
  name,
  sunSign,
  sunDegree,
  moonSign,
  moonDegree,
  ascSign,
  ascDegree,
  nakshatra,
  houses,
  personalYearNumber,
  birthDate,
}) {
  const housesBlock = (houses || [])
    .map((h) => `- ${h.planet} in ${h.sign} (House ${h.house}, ${h.degree})`)
    .join('\n');

  return [
    `You are writing a deeply personalised 2027 year-ahead forecast for ${name}.`,
    '',
    'NATAL CHART DATA — this is verified from their birth chart, reference it specifically:',
    `- Sun: ${sunSign} at ${sunDegree || 'unknown degree'}`,
    `- Moon: ${moonSign} at ${moonDegree || 'unknown degree'}`,
    `- Ascendant: ${ascSign} at ${ascDegree || 'unknown degree'}`,
    `- Birth Nakshatra: ${nakshatra || 'unknown'}`,
    `- Personal Year Number (2027): ${personalYearNumber || 'unknown'}`,
    `- Birth Date: ${birthDate || 'unknown'}`,
    housesBlock ? `\nPLANETARY POSITIONS:\n${housesBlock}` : '',
    '',
    'KEY 2027 TRANSITS (sidereal Lahiri frame):',
    '- Saturn enters sidereal Aries: approximately June 2027, retrogrades to Pisces October 2027',
    '- Jupiter transits Cancer then enters Leo: June-July 2027',
    '- Total Solar Eclipse: August 2, 2027 (totality 6m 23s) — the longest of our generation',
    '- Mercury retrogrades: approximately March, July, November 2027',
    '',
    'INSTRUCTIONS:',
    'Write a comprehensive, deeply personal year forecast. Respond in valid JSON with this exact structure:',
    '',
    '```json',
    '{',
    '  "executiveSummary": {',
    '    "theme": "one-line year theme",',
    '    "focus": "primary focus area",',
    '    "love": "relationship outlook",',
    '    "work": "career outlook",',
    '    "personal": "personal growth",',
    '    "watch": "key caution",',
    '    "remember": "anchor phrase",',
    '    "overviewProse": "3-4 paragraph overview of the whole year, referencing their specific chart"',
    '  },',
    '  "dharma": "3-4 paragraphs on career and calling, referencing 10th house planet and transits to their chart",',
    '  "dharmaAdvice": "1-2 sentences of specific actionable advice",',
    '  "love": "3-4 paragraphs on relationships, referencing 7th house, Moon sign, and Venus position if available",',
    '  "loveAdvice": "1-2 sentences of specific actionable advice",',
    '  "abundance": "3-4 paragraphs on finances and material growth, referencing 2nd and 11th houses",',
    '  "abundanceAdvice": "1-2 sentences of specific actionable advice",',
    '  "vitality": "3-4 paragraphs on health and energy, referencing 1st and 6th houses and nakshatra",',
    '  "vitalityAdvice": "1-2 sentences of specific actionable advice",',
    '  "months": [',
    '    {',
    '      "month": 1,',
    '      "themeTitle": "evocative month title",',
    '      "narrative": "2-3 paragraphs: specific to their chart positions, what transits activate which natal planets this month",',
    '      "feeling": "one line",',
    '      "goodFor": "one line",',
    '      "focus": "one line",',
    '      "relationships": "one line",',
    '      "workPurpose": "one line",',
    '      "personalLife": "one line",',
    '      "whatToWatch": "one line",',
    '      "whatToAvoid": "one line",',
    '      "practicalMove": "one line",',
    '      "reflectionQuestion": "one line",',
    '      "lineToRemember": "memorable closing line"',
    '    }',
    '  ],',
    '  "growingInto": {',
    '    "strengths": [["Strength Name", "Why, based on their chart"], ["...", "..."], ["...", "..."]],',
    '    "narrative": "2 paragraphs on their evolutionary arc in 2027",',
    '    "practicalMove": "one action to support this growth"',
    '  },',
    '  "leavingBehind": {',
    '    "patterns": [["Pattern Name", "Why it is time, based on their chart"], ["...", "..."], ["...", "..."]],',
    '    "narrative": "2 paragraphs on what to release",',
    '    "replacementAction": "one healthy replacement"',
    '  },',
    '  "biggestOpportunities": [',
    '    {"frontier": "name", "description": "why", "howToSeize": "action"}',
    '  ],',
    '  "pitfalls": [',
    '    {"trap": "name", "whatItLooksLike": "description", "remedy": "action"}',
    '  ],',
    '  "closingReflection": "A final reflective paragraph and memorable closing quote"',
    '}',
    '```',
    '',
    'CRITICAL RULES:',
    '- Generate ALL 12 months (month 1 through 12). Each month must be unique and specific.',
    '- Reference their actual natal chart positions throughout — name the house, the planet, the degree.',
    '- Cross-reference 2027 transits against their natal positions (e.g., "Saturn transiting your 5th house...",',
    '  "Jupiter crossing your natal Moon at 14 degrees...").',
    '- Write with authority, warmth, and emotional intelligence. Not vague or mystical.',
    '- No emojis. No bullet points in prose. No markdown in values.',
    '- Never invent placements not provided. If a position is unknown, focus on what you do know.',
    '- The months array must have exactly 12 entries.',
    '- Respond with ONLY the JSON object, no explanation or wrapping text.',
  ]
    .filter(Boolean)
    .join('\n');
}

/** Load a stored forecast, or null. */
async function loadForecast(uid, reportId) {
  const snap = await getFirestore()
    .collection('users').doc(uid)
    .collection(COLLECTION).doc(reportId)
    .get();
  return snap.exists ? snap.data() : null;
}

/**
 * Generate or return an already-generated year forecast.
 *
 * @returns {{ text: string, cached: boolean, reportId: string }}
 */
async function generateForecast({ uid, reportId, subject }) {
  const existing = await loadForecast(uid, reportId);
  if (existing && typeof existing.forecastJson === 'string' && existing.forecastJson.trim()) {
    return { text: existing.forecastJson, cached: true, reportId };
  }

  const prompt = buildForecastPrompt(subject);

  // Use report-grade model for quality; output ceiling is higher for reports
  const text = await aiService.generateOracleResponse({
    prompt,
    systemOverride: '',
    isPremium: false,
    taskType: 'report',
    depth: 'full',
    userProfile: {},
  });

  const clean = String(text || '').trim();
  if (!clean) throw new Error('Year forecast generation returned nothing');

  // Extract JSON from the response (strip markdown code fences if present)
  let jsonText = clean;
  const jsonMatch = clean.match(/```(?:json)?\s*([\s\S]*?)```/);
  if (jsonMatch) {
    jsonText = jsonMatch[1].trim();
  }

  // Validate it parses as JSON
  try {
    JSON.parse(jsonText);
  } catch (e) {
    console.error('[year-forecast] Generated text is not valid JSON, storing raw');
    // Store raw text anyway — client can attempt to parse or fall back
  }

  await getFirestore()
    .collection('users').doc(uid)
    .collection(COLLECTION).doc(reportId)
    .set({
      reportId,
      forecastJson: jsonText,
      sunSign: subject.sunSign || '',
      moonSign: subject.moonSign || '',
      ascSign: subject.ascSign || '',
      createdAt: FieldValue.serverTimestamp(),
    }, { merge: true });

  return { text: jsonText, cached: false, reportId };
}

/** Mark a forecast as paid for. */
async function markPaid(uid, reportId) {
  await getFirestore()
    .collection('users').doc(uid)
    .collection(COLLECTION).doc(reportId)
    .set({ paid: true, paidAt: FieldValue.serverTimestamp() }, { merge: true });
}

module.exports = {
  COLLECTION,
  reportIdFor,
  buildForecastPrompt,
  loadForecast,
  generateForecast,
  markPaid,
};
