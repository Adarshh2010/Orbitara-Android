#!/usr/bin/env node
/**
 * Fails the build if a banned word reaches a user-readable string.
 *
 * ## What this guards
 *
 * The product is the **Orbitara astrologer**. Two words are banned from every surface a
 * user can read: "AI" and "oracle". The scrub that removed them touched seventeen files,
 * and a scrub is worth roughly nothing without a guard — the words came from somewhere,
 * the habits that produced them are still in the team, and the next person to add a
 * paywall label has no way to know the rule exists unless something tells them.
 *
 * ## Why this is a Node script and not a JVM unit test
 *
 * A `src/test` case would be the idiomatic home, and it is also the version that cannot be
 * run without an Android SDK and JDK 17 present. This runs anywhere Node does, which means
 * it can gate a commit hook and a CI job on a machine that has no Android toolchain at all.
 * The trade is that it reasons about source text rather than about compiled constants, so
 * it is deliberately conservative: see the comment-stripping note below.
 *
 * ## Why comments are stripped rather than searched
 *
 * The great majority of surviving "AI" occurrences in this codebase are in comments, and
 * they are all load-bearing. `AstrologerPersona.kt` documents *why* the disclosure is worded
 * the way it is and cites EU AI Act Article 50 by name; `CalculationProvenance.kt` explains
 * which claims are safe to print. Deleting that reasoning to satisfy a grep would remove the
 * only record of why the rule exists, which is the reliable way to get the rule reverted by
 * someone who assumes it was arbitrary. Comments are not user-readable. They stay.
 *
 * ## Why there is an allowlist
 *
 * A handful of string literals must contain a banned word in order to do their job: the
 * model prompts that instruct the astrologer never to *say* "as an AI". Banning the word
 * from those would ban the prohibition, which is the opposite of the intent. Each entry
 * below names its file and its reason, and the script prints them on every run so an
 * exemption cannot quietly become a habit.
 *
 * Usage:  node scripts/check_user_facing_copy.js
 * Exits non-zero on any violation, so it can gate a release.
 */

const fs = require('fs');
const path = require('path');

const ROOT = path.join(__dirname, '..');
const KOTLIN_ROOT = path.join(ROOT, 'app', 'src', 'main', 'java');
const RES_ROOT = path.join(ROOT, 'app', 'src', 'main', 'res');

const BANNED = [
  {
    word: 'AI',
    // Word-boundary and case-sensitive: "AI" the acronym, not "said", "again" or "Cairo".
    pattern: /\bAI\b/g,
    replacement: 'name the thing plainly — "software", or nothing at all',
  },
  {
    word: 'oracle',
    pattern: /\boracles?\b/gi,
    replacement: '"astrologer", "reading", or the specific feature name',
  },
];

/**
 * Files where a banned word may legitimately appear inside a string literal.
 *
 * Keyed by path suffix. Every entry needs a reason that would survive being questioned.
 */
const ALLOWLIST = [
  {
    suffix: 'data/OrbitaraPrompt.kt',
    reason: 'Internal system-prompt instructions, never rendered as product copy; includes prohibited phrases for the model.',
  },
  {
    suffix: 'data/AstrologerPersona.kt',
    reason:
      'Contains the banned-phrase list handed to the model — "never say \'as an AI\'". ' +
      'The literal must contain the phrase in order to forbid it.',
  },
  {
    suffix: 'data/CosmicOracleManager.kt',
    reason:
      'Same: the system prompt instructs the astrologer never to sound like an AI. ' +
      'The word appears only inside that prohibition, never in output copy.',
  },
  // No entry for CelestialAudioOracle.kt, though its TTS utterance id is the literal
  // "oracle_speech". None is needed: `\boracles?\b` requires a word boundary after the "e",
  // and `_` is a word character, so a snake_case identifier never matches in the first place.
  // The entry was written before that was checked and removed once it was — an allowlist that
  // lists exemptions it is not actually granting is worse than a short one, because the script
  // prints the list on every run specifically so that a standing exemption stays visible.
];

function walk(dir, out = []) {
  if (!fs.existsSync(dir)) return out;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(full, out);
    else out.push(full);
  }
  return out;
}

/**
 * Remove comments so only executable source remains.
 *
 * Order matters: block comments first, because a `//` inside a KDoc block is not a line
 * comment and stripping lines first would leave the block's delimiters stranded. Newlines
 * are preserved so reported line numbers still point at the right source line.
 */
function stripComments(source) {
  return source
    .replace(/\/\*[\s\S]*?\*\//g, (match) => match.replace(/[^\n]/g, ' '))
    .replace(/\/\/[^\n]*/g, '');
}

/** String literals in Kotlin source: raw triple-quoted blocks and ordinary quoted spans. */
function stringLiterals(source) {
  const found = [];
  const raw = /"""[\s\S]*?"""/g;
  let match;
  while ((match = raw.exec(source)) !== null) {
    found.push({ text: match[0], index: match.index });
  }
  const withoutRaw = source.replace(raw, (m) => m.replace(/[^\n]/g, ' '));
  const single = /"(?:\\.|[^"\\\n])*"/g;
  while ((match = single.exec(withoutRaw)) !== null) {
    found.push({ text: match[0], index: match.index });
  }
  return found;
}

function lineOf(source, index) {
  return source.slice(0, index).split('\n').length;
}

function allowlistFor(file) {
  const normalised = file.split(path.sep).join('/');
  return ALLOWLIST.find((entry) => normalised.endsWith(entry.suffix)) || null;
}

function checkKotlin(failures, exempted) {
  const files = walk(KOTLIN_ROOT).filter((f) => f.endsWith('.kt'));

  for (const file of files) {
    const source = fs.readFileSync(file, 'utf8');
    const code = stripComments(source);
    const exemption = allowlistFor(file);

    for (const literal of stringLiterals(code)) {
      for (const { word, pattern, replacement } of BANNED) {
        pattern.lastIndex = 0;
        if (!pattern.test(literal.text)) continue;

        const rel = path.relative(ROOT, file);
        const line = lineOf(code, literal.index);
        if (exemption) {
          exempted.push(`${rel}:${line} — "${word}" (${exemption.reason})`);
        } else {
          failures.push(
            `${rel}:${line} — user-readable string contains "${word}". ` +
            `Use ${replacement}.\n      ${literal.text.slice(0, 90).replace(/\n/g, ' ')}`
          );
        }
      }
    }
  }
  return files.length;
}

function checkResources(failures) {
  const files = walk(RES_ROOT).filter((f) => f.endsWith('.xml'));

  for (const file of files) {
    const source = fs.readFileSync(file, 'utf8');
    // Only the text content of <string>/<item> elements is user-readable; a `name`
    // attribute is a lookup key and may legitimately contain anything.
    const element = /<(string|item)\b[^>]*>([\s\S]*?)<\/\1>/g;
    let match;
    while ((match = element.exec(source)) !== null) {
      const body = match[2];
      for (const { word, pattern, replacement } of BANNED) {
        pattern.lastIndex = 0;
        if (!pattern.test(body)) continue;
        failures.push(
          `${path.relative(ROOT, file)}:${lineOf(source, match.index)} — ` +
          `string resource contains "${word}". Use ${replacement}.\n      ${body.trim().slice(0, 90)}`
        );
      }
    }
  }
  return files.length;
}

function main() {
  const failures = [];
  const exempted = [];

  const ktCount = checkKotlin(failures, exempted);
  const xmlCount = checkResources(failures);

  console.log(`Scanned ${ktCount} Kotlin files and ${xmlCount} resource files.`);
  console.log(`Banned in user-readable strings: ${BANNED.map((b) => `"${b.word}"`).join(', ')}`);

  if (exempted.length > 0) {
    console.log(`\n${exempted.length} allowlisted occurrence(s) — each is a prohibition or an internal key:`);
    for (const item of exempted) console.log(`  · ${item}`);
  }

  if (failures.length > 0) {
    console.error(`\n${failures.length} violation(s):`);
    for (const failure of failures) console.error(`  - ${failure}`);
    console.error(
      '\nThe product is the Orbitara astrologer. If one of these is genuinely internal ' +
      'and never displayed, add it to ALLOWLIST in this file with a reason.'
    );
    process.exit(1);
  }

  console.log('\nNo user-readable string contains a banned word.');
}

main();
