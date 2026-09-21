const crypto = require('crypto');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const pricing = require('../pricing');
const aiService = require('./aiService');

/**
 * LLM-personalised compatibility dossier generation.
 *
 * The 30-page dossier was previously generated entirely from templates in
 * `CompatibilityDossierBuilder.kt`. Every couple with the same sign pairing
 * got identical prose with names swapped in. This service generates unique,
 * deeply personalised dossier prose via LLM and caches it in Firestore.
 *
 * ## Cost math
 *
 * Haiku 4.5: ~3K input ($0.003) + ~6K output ($0.030) = ~$0.033/dossier.
 * Revenue: $9.99. Margin: 99.7%.
 * After first generation, every re-open is $0.00 (cached).
 *
 * ## Storage
 *
 * Stored under `users/{uid}/compatibilityDossiers/{dossierId}`.
 * `dossierId` is derived from both partners' data for stability.
 */

const COLLECTION = 'compatibilityDossiers';

function dossierIdFor(userName, partnerName, userSign, partnerSign) {
  const normalized = [
    String(userName || '').trim().toLowerCase(),
    String(partnerName || '').trim().toLowerCase(),
    String(userSign || '').trim().toLowerCase(),
    String(partnerSign || '').trim().toLowerCase(),
  ].join('|');
  return crypto.createHash('sha256').update(normalized).digest('hex').slice(0, 24);
}

/**
 * Build the dossier prompt.
 *
 * Asks the LLM for personalised prose for the key dossier sections that are
 * most impactful: the executive overview, emotional language, conflict patterns,
 * intimacy dynamics, long-term potential, and practical advice. The 30-page
 * template structure is preserved; the LLM upgrades the prose quality within it.
 */
function buildDossierPrompt({
  userName,
  partnerName,
  userSign,
  partnerSign,
  userElement,
  partnerElement,
  userMoon,
  partnerMoon,
  userVenus,
  partnerVenus,
  aspect,
  overall,
  verdict,
  facets,
}) {
  const facetLines = (facets || [])
    .map((f) => `- ${f.label}: ${f.score}/100 — ${f.note || ''}`.trim())
    .join('\n');

  return [
    `You are writing deeply personalised relationship dossier sections for ${userName} and ${partnerName}.`,
    '',
    'WHAT YOU KNOW:',
    `- ${userName}: ${userSign} Sun (${userElement}), ${userMoon || userSign} Moon, ${userVenus || userSign} Venus`,
    `- ${partnerName}: ${partnerSign} Sun (${partnerElement}), ${partnerMoon || partnerSign} Moon, ${partnerVenus || partnerSign} Venus`,
    `- Angle between signs: ${aspect}`,
    `- Overall resonance: ${overall}/100, verdict: "${verdict}"`,
    facetLines ? `\nFACET SCORES:\n${facetLines}` : '',
    '',
    'WHAT YOU DO NOT KNOW — never invent these:',
    '- Birth times, ascendants, houses, or any planet positions not listed above.',
    '',
    'INSTRUCTIONS:',
    'Write personalised prose sections for a 30-page compatibility dossier. Respond in valid JSON:',
    '',
    '```json',
    '{',
    '  "executiveOverview": "3 paragraphs: what this specific connection feels like from the inside, referencing their actual sign dynamics",',
    '  "emotionalLanguage": "3 paragraphs: how each person processes emotions based on their Moon signs, where they connect and where they miss each other",',
    '  "communicationStyle": "3 paragraphs: how they talk, argue, and make up, based on their Mercury/element dynamics",',
    '  "conflictPatterns": "3 paragraphs: their specific friction points, what triggers each of them, and how they can navigate it",',
    '  "intimacyDynamics": "3 paragraphs: their Venus and Mars dynamics, what makes each feel desired and loved",',
    '  "longTermPotential": "3 paragraphs: the arc of this relationship, what it asks of each of them, and what it can become",',
    '  "practicalAdvice": {',
    '    "holdOnto": "2 sentences: the specific strength this couple should never take for granted",',
    '    "watchFor": "2 sentences: the specific pattern that could erode trust if unaddressed",',
    '    "dailyPractice": "1 sentence: one concrete daily action that strengthens this bond"',
    '  },',
    '  "closingBlessing": "2 paragraphs: a warm, specific closing that speaks to their unique dynamic"',
    '}',
    '```',
    '',
    'VOICE:',
    '- Write to them, not about them. Use their names.',
    '- Warm, honest, specific. The register of someone who knows them both.',
    '- No emojis, no bullet points in prose, no markdown in values.',
    '- Never invent placements you were not given.',
    '- If the score is low in an area, be honest about it — trust is built on truth.',
    '- Respond with ONLY the JSON object.',
  ]
    .filter(Boolean)
    .join('\n');
}

async function loadDossier(uid, dossierId) {
  const snap = await getFirestore()
    .collection('users').doc(uid)
    .collection(COLLECTION).doc(dossierId)
    .get();
  return snap.exists ? snap.data() : null;
}

async function generateDossier({ uid, dossierId, subject }) {
  const existing = await loadDossier(uid, dossierId);
  if (existing && typeof existing.dossierJson === 'string' && existing.dossierJson.trim()) {
    return { text: existing.dossierJson, cached: true, dossierId };
  }

  const prompt = buildDossierPrompt(subject);

  const text = await aiService.generateOracleResponse({
    prompt,
    systemOverride: '',
    isPremium: false,
    taskType: 'report',
    depth: 'full',
    userProfile: {},
  });

  const clean = String(text || '').trim();
  if (!clean) throw new Error('Dossier generation returned nothing');

  let jsonText = clean;
  const jsonMatch = clean.match(/```(?:json)?\s*([\s\S]*?)```/);
  if (jsonMatch) {
    jsonText = jsonMatch[1].trim();
  }

  try { JSON.parse(jsonText); } catch (e) {
    console.error('[compatibility-dossier] Generated text is not valid JSON');
  }

  await getFirestore()
    .collection('users').doc(uid)
    .collection(COLLECTION).doc(dossierId)
    .set({
      dossierId,
      dossierJson: jsonText,
      userName: subject.userName || '',
      partnerName: subject.partnerName || '',
      createdAt: FieldValue.serverTimestamp(),
    }, { merge: true });

  return { text: jsonText, cached: false, dossierId };
}

module.exports = {
  COLLECTION,
  dossierIdFor,
  buildDossierPrompt,
  loadDossier,
  generateDossier,
};
