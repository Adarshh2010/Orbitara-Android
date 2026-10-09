/**
 * Prompt versions per AI feature, derived automatically from the prompt text itself.
 *
 * A version is `<feature>@<first 8 hex of sha256(prompt text)>`. The prompt text is the
 * constant part of the feature's prompt: either the system prompt rendered with empty,
 * fixed inputs (no user data ever enters the hash), or the source of the function that
 * builds the prompt when the prompt cannot be rendered without real inputs. So editing a
 * prompt changes its version on the next deploy, with no constant to remember to bump, and
 * `prompt_versions/{feature}__{version}.firstSeenAt` becomes the deployment timeline the
 * AI page shows.
 *
 * Computed lazily, once per instance per feature, and never throws: a source that cannot
 * be read yields `<feature>@unknown`.
 */

const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.resolve(__dirname, '..', '..'); // backend/functions

function sha8(text) {
  return crypto.createHash('sha256').update(String(text)).digest('hex').slice(0, 8);
}

const fileCache = new Map();
function readSource(rel) {
  if (!fileCache.has(rel)) {
    try {
      fileCache.set(rel, fs.readFileSync(path.join(ROOT, rel), 'utf8'));
    } catch (_) {
      fileCache.set(rel, '');
    }
  }
  return fileCache.get(rel);
}

/** The text between `start` and `end` (exclusive) in a source file; '' when not found. */
function sourceSection(rel, start, end) {
  const text = readSource(rel);
  const i = text.indexOf(start);
  if (i < 0) return '';
  const j = end ? text.indexOf(end, i + start.length) : -1;
  return text.slice(i, j > i ? j : undefined);
}

/** The oracle system prompt rendered with no user data, for the given call shape. */
function renderOracle(args) {
  // eslint-disable-next-line global-require
  const aiService = require('../services/aiService');
  return aiService.buildOracleSystemPrompt({
    prompt: '', category: '', systemOverride: '', userProfile: {}, history: [], ...args,
  }).system;
}

/** feature -> function returning the constant prompt text that defines its version. */
const SOURCES = {
  ask: () => renderOracle({ taskType: 'chat', answerContract: true, followUpContract: true }),
  'ask-followups': () => sourceSection('src/services/aiService.js', 'const ASK_FOLLOW_UP_RULES', 'const META'),
  palmistry: () => {
    const handler = sourceSection('src/app.js', "app.post('/palmistry'", "app.post('/streak/");
    const i = handler.indexOf('const systemOverride = [');
    const j = i >= 0 ? handler.indexOf('].join(', i) : -1;
    const prompt = i >= 0 && j > i ? handler.slice(i, j) : handler;
    return prompt
      + sourceSection('src/services/aiService.js', 'function buildPalmReaderLine', 'async function generateOracleResponse')
      + renderOracle({ taskType: 'chat', answerContract: false });
  },
  'daily-horoscope': () => sourceSection('dailyHoroscope.js', 'function buildPrompt(', 'async function generateReading')
    + renderOracle({ taskType: 'horoscope' }),
  compatibility: () => sourceSection('src/services/compatibilityReportService.js', 'function buildReportPrompt(', 'async function loadReport')
    + renderOracle({ taskType: 'report' }),
  'report-writing': () => sourceSection('src/services/reportWritingService.js', '// Prompts\n', '// Prose safety'),
  other: () => renderOracle({ taskType: 'chat', answerContract: false }),
};

const FEATURES = Object.freeze(Object.keys(SOURCES));
const versions = new Map();

/** `<feature>@<sha8>` for a known feature; unknown features share the `other` prompt. */
function versionFor(feature) {
  const key = Object.prototype.hasOwnProperty.call(SOURCES, feature) ? feature : 'other';
  if (versions.has(key)) return versions.get(key);
  let version;
  try {
    const text = SOURCES[key]();
    version = text ? `${key}@${sha8(text)}` : `${key}@unknown`;
  } catch (_) {
    version = `${key}@unknown`;
  }
  versions.set(key, version);
  return version;
}

/** Every feature's current version (for the AI page and tests). */
function allVersions() {
  return Object.fromEntries(FEATURES.map((f) => [f, versionFor(f)]));
}

/** Tests only. */
function _reset() {
  versions.clear();
  fileCache.clear();
}

module.exports = { versionFor, allVersions, FEATURES, sha8, sourceSection, _reset };
