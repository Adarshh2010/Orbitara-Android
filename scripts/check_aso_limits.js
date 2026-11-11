#!/usr/bin/env node
/**
 * Validates ASO_ASSETS.md against the Play Console limits and against the listing
 * rules the document sets for itself.
 *
 * Play Console silently truncates over-length fields — it does not warn, and a
 * truncated short description is invisible until someone notices the listing reads
 * badly in search results. Character counting by hand is exactly the kind of task
 * that is done correctly the first time and wrongly on every subsequent edit, so it
 * is checked here instead.
 *
 * Beyond the hard limits this also enforces four rules from the document itself:
 *   - Neither "AI" nor "oracle" appears in any user-readable field (ASO_ASSETS §2).
 *   - The non-human disclosure is still present in the full description, since
 *     dropping the word "AI" must not drop the duty to disclose along with it.
 *   - Every keyword in the §9 checklist appears at least once and at most three
 *     times across the indexed fields — absent means lost traffic, repeated means a
 *     keyword-stuffing policy risk.
 *   - No banned term (`best`, `#1`, `psychic`, `100% accurate`, …) appears in an
 *     indexed field.
 *
 * Usage:  node scripts/check_aso_limits.js
 * Exits non-zero on any violation, so it can gate a release.
 */

const fs = require('fs');
const path = require('path');

const DOC = path.join(__dirname, '..', 'ASO_ASSETS.md');

// Play Console and App Store Connect field limits, Nov 2026.
const LIMITS = [
  { match: /^3\. title/i, limit: 30, name: 'Title' },
  { match: /^4\. short description/i, limit: 80, name: 'Short description' },
  { match: /^5\. full description/i, limit: 4000, name: 'Full description' },
  { match: /app store name/i, limit: 30, name: 'App Store name' },
  { match: /app store subtitle/i, limit: 30, name: 'App Store subtitle' },
  { match: /app store keywords/i, limit: 100, name: 'App Store keywords' },
  { match: /app store promotional text/i, limit: 170, name: 'App Store promotional text' },
];

const CAPTION_LIMIT = 40;

const BANNED_IN_INDEXED_FIELDS = [
  'best astrology', '#1', 'number one', 'psychic', 'fortune teller',
  'pinpoint', 'guaranteed', '100% accurate',
  // Brand-banned reader-facing words (BannedWordsAuditTest holds the in-app list).
  'cosmic', 'celestial', 'universe', 'journey', 'energy', 'sacred', 'aura', 'unlock your',
];

function parse(md) {
  const lines = md.split('\n');
  const blocks = [];
  const captions = [];

  let heading = '';
  let label = '';
  let inFence = false;
  let fenceLang = '';
  let buffer = [];
  let inCaptionSection = false;

  for (const line of lines) {
    const fence = line.match(/^```(\w*)\s*$/);
    if (fence) {
      if (!inFence) {
        inFence = true;
        fenceLang = fence[1];
        buffer = [];
      } else {
        inFence = false;
        // Skip fenced blocks that are code samples rather than listing copy.
        if (!fenceLang) blocks.push({ heading, label, text: buffer.join('\n').trim() });
        label = '';
      }
      continue;
    }
    if (inFence) {
      buffer.push(line);
      continue;
    }

    const h2 = line.match(/^##\s+(.*)$/);
    if (h2) {
      heading = h2[1].trim();
      label = '';
      inCaptionSection = /screenshot captions/i.test(heading);
      continue;
    }

    const bold = line.match(/^\*\*(.+?)\*\*/);
    if (bold) label = bold[1].trim();

    if (inCaptionSection) {
      const caption = line.match(/^\d+\.\s+\*\*(.+?)\*\*/);
      if (caption) captions.push(caption[1].trim());
    }
  }

  return { blocks, captions };
}

function limitFor(block) {
  for (const entry of LIMITS) {
    if (entry.match.test(block.heading)) return entry;
  }
  // Locale sections reuse the same fields, identified by their bold label.
  if (/short description/i.test(block.label)) return { limit: 80, name: 'Short description (locale)' };
  if (/lead paragraph/i.test(block.label)) return { limit: 4000, name: 'Lead paragraph (locale)' };
  return null;
}

function main() {
  const md = fs.readFileSync(DOC, 'utf8');
  const { blocks, captions } = parse(md);
  const failures = [];
  const checked = [];

  // Longest candidate per field, since the document offers alternates.
  const byField = new Map();

  for (const block of blocks) {
    const entry = limitFor(block);
    if (!entry) continue;

    const length = block.text.length;
    checked.push({ name: entry.name, length, limit: entry.limit, text: block.text });

    if (length > entry.limit) {
      failures.push(
        `${entry.name}: ${length} chars exceeds the ${entry.limit}-char limit by ` +
        `${length - entry.limit}\n      "${block.text.slice(0, 60)}…"`
      );
    }
    if (!byField.has(entry.name)) byField.set(entry.name, []);
    byField.get(entry.name).push(block.text);
  }

  // Every documented field must actually be present.
  for (const entry of LIMITS) {
    if (!byField.has(entry.name)) {
      failures.push(`${entry.name}: no copy block found — section missing or malformed`);
    }
  }

  for (const caption of captions) {
    if (caption.length > CAPTION_LIMIT) {
      failures.push(
        `Screenshot caption: ${caption.length} chars exceeds ${CAPTION_LIMIT} — "${caption}"`
      );
    }
  }

  const titles = byField.get('Title') || [];
  const shorts = [
    ...(byField.get('Short description') || []),
    ...(byField.get('Short description (locale)') || []),
  ];
  const fulls = byField.get('Full description') || [];

  // ── §2: the banned-vocabulary rule ───────────────────────────────────────────
  //
  // "AI" and "oracle" must appear in NO user-readable field. The product is the
  // Orbitara astrologer; see ASO_ASSETS §2 for what this forfeits in search traffic
  // and why it is still the right trade.
  //
  // This check previously required "AI" *exactly once* in the full description, as a
  // legal disclosure. That was inverted deliberately, and the disclosure did not go
  // away with the word — the EU AI Act Art. 50 / SB 1001 duty is to inform the
  // reader, not to print an acronym, and the full description now discharges it with
  // "written by software … there is no human astrologer on the other side".
  //
  // Which is why the two assertions below are paired. Dropping the word without
  // keeping the disclosure would trade a naming preference for a compliance gap, so
  // the checker refuses to let one happen without the other.
  const BANNED_VOCABULARY = [
    { word: 'AI', pattern: /\bAI\b/g },
    { word: 'oracle', pattern: /\boracles?\b/gi },
  ];

  const appStore = ['App Store name', 'App Store subtitle', 'App Store keywords', 'App Store promotional text']
    .map((name) => [name, byField.get(name) || []]);
  const allCopy = [
    ['Title', titles],
    ['Short description', shorts],
    ['Full description', fulls],
    ...appStore,
  ];

  // Apple's keyword field: commas with no spaces, and no word repeated from the name or
  // subtitle (Apple already indexes those, so a repeat wastes characters).
  for (const keywords of byField.get('App Store keywords') || []) {
    if (/,\s|\s,/.test(keywords)) failures.push('App Store keywords: use commas with no spaces');
    const named = [...(byField.get('App Store name') || []), ...(byField.get('App Store subtitle') || [])]
      .join(' ').toLowerCase().split(/[^a-z0-9]+/).filter(Boolean);
    for (const word of keywords.toLowerCase().split(',')) {
      if (named.includes(word)) failures.push(`App Store keywords: "${word}" is already in the name or subtitle`);
    }
  }

  for (const { word, pattern } of BANNED_VOCABULARY) {
    for (const [fieldName, values] of allCopy) {
      for (const value of values) {
        const hits = value.match(pattern);
        if (hits) {
          failures.push(
            `${fieldName} contains "${hits[0]}" ${hits.length} time(s) — ASO_ASSETS §2 ` +
            `bans "${word}" in every user-readable field`
          );
        }
      }
    }
  }

  for (const caption of captions) {
    for (const { word, pattern } of BANNED_VOCABULARY) {
      if (pattern.test(caption)) {
        failures.push(`Screenshot caption contains "${word}" — §2 bans it — "${caption}"`);
      }
      pattern.lastIndex = 0;
    }
  }

  // The non-human disclosure must survive the scrub. Checked by meaning rather than
  // by exact string so the sentence can be reworded, but it has to still be there.
  for (const full of fulls) {
    const disclosesSoftware = /written by software/i.test(full);
    const disclosesNoHuman = /no human astrologer|not a human/i.test(full);
    if (!disclosesSoftware || !disclosesNoHuman) {
      failures.push(
        'Full description is missing the non-human disclosure. It must state both that the ' +
        'interpretation is written by software and that there is no human astrologer — ' +
        'required by EU AI Act Art. 50, California SB 1001 and Play policy (ASO_ASSETS §2)'
      );
    }
  }

  // ── §9: keyword coverage ─────────────────────────────────────────────────────
  //
  // Counted against the *shipping* copy only — the first block in each section is
  // the recommended variant, and the rest are alternates that will never be live at
  // the same time. Counting alternates would inflate every keyword by the number of
  // options offered and make the stuffing check fire on a listing that is fine.
  // English-speaking markets lead (Nov 2026), so Western search terms come first.
  const KEYWORDS = [
    'birth chart', 'natal chart', 'horoscope', 'astrology', 'transit', 'compatibility',
    'synastry', 'tarot', 'palm reading', 'numerology', 'vedic', 'rising sign', 'retrograde',
    '2027',
  ];
  const shipping = [titles[0], shorts[0], fulls[0]].filter(Boolean).join('\n').toLowerCase();
  // Coverage may be satisfied by any variant, including a locale-specific one: a
  // keyword that only appears in the en-IN copy is still indexed, in that locale.
  const anyVariant = [...titles, ...shorts, ...fulls, ...appStore.flatMap(([, v]) => v)].join('\n').toLowerCase();

  for (const keyword of KEYWORDS) {
    const covered = anyVariant.includes(keyword);
    if (!covered) failures.push(`Keyword "${keyword}" appears in no variant of any indexed field`);

    const hits = shipping.split(keyword).length - 1;
    if (hits > 3) {
      failures.push(
        `Keyword "${keyword}" appears ${hits} times in the shipping copy — keyword-stuffing risk`
      );
    }
  }

  const indexed = anyVariant;

  for (const banned of BANNED_IN_INDEXED_FIELDS) {
    if (indexed.includes(banned)) {
      failures.push(`Banned term "${banned}" appears in an indexed field — Play policy risk`);
    }
  }

  // ── Report ───────────────────────────────────────────────────────────────────
  for (const item of checked) {
    const headroom = item.limit - item.length;
    const status = headroom >= 0 ? 'ok  ' : 'FAIL';
    console.log(
      `${status} ${item.name.padEnd(28)} ${String(item.length).padStart(5)} / ${item.limit}` +
      `  (${headroom >= 0 ? headroom + ' spare' : Math.abs(headroom) + ' over'})`
    );
  }
  console.log(`ok   ${'Screenshot captions'.padEnd(28)} ${captions.length} checked, limit ${CAPTION_LIMIT}`);

  if (failures.length > 0) {
    console.error(`\n${failures.length} problem(s):`);
    for (const failure of failures) console.error(`  - ${failure}`);
    process.exit(1);
  }
  console.log('\nASO copy is within every Play Console limit and passes the listing rules.');
}

main();
