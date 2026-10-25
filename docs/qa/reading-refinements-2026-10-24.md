# Reading and sharing refinements, 24 October 2026

## Scope

This pass implements the five screenshot requests without replacing the constellation identity or navigation.

- Palmistry uses a continuous page instead of an opaque inset panel. The application-wide 600 dp width cap was removed; system cutout insets and readable text gutters remain. Explore tools use the same full-screen canvas with quieter engraving.
- Palm chapters use the shared editorial heading/body type, paragraph spacing and Devanagari support. Decorative dots were removed from selectors and chapter headings. Separate photo-based theme values remain; the arbitrary overall average was removed.
- Palm writing now requests four connected paragraphs and approximately 170–220 words per clearly visible area. The server accepts bounded longer chapters, retains photo-coordinate validation, and keeps unclear observations short. The brief applies in the requested language. A rescan is needed for new prose; existing readings are not silently rewritten.
- Palm share text includes only accessible chapters, uses a reading passage rather than a photo-description opening when available, and has a palm-specific caption.
- Journal has 96 original prompts across eight selectable themes. Daily rotation, cycling, old dates, drafts and saved words remain covered. Decorative dot separators, ellipses and dot-menu icons were removed from the journal interface. Author-written punctuation is preserved.
- Journal reader and exported cards use the existing Cygnus/Orion engravings and real star patterns instead of an atom diagram and flower. Artwork was softened after visual review to keep the words legible.
- Compatibility chapters have numbered, tappable rows, clear serif titles, supporting descriptions and a direct route to the report. The interrupted invented anecdote was replaced with a complete introduction describing the report.
- Natal chart sharing checks the separate chart entitlement before preview and again at share/save time, including legacy share calls and document-picker callbacks. Pro membership alone does not unlock chart sharing. A chart unlock resumes the requested share without opening a second studio; revoked access removes the preview. Existing paid PDF checks remain.

## Research and editorial sources

All new wording is original. Sources informed topics and terminology, not copied report text.

- [Cheiro, Palmistry for All](https://www.gutenberg.org/cache/epub/20480/pg20480-images.html): classical names and locations of lines/mounts and the tradition's symbolic associations. Historical medical predictions, discriminatory stereotypes and claims that hand shape proves character are excluded.
- [UC Berkeley Greater Good in Action, Three Good Things](https://ggia.berkeley.edu/practice/three-good-things): noticing specific everyday events and reflecting on what contributed to them.
- [UC Berkeley Greater Good in Action, Self-Compassionate Letter](https://ggia.berkeley.edu/practice/self_compassionate_letter): a kinder perspective and reflection in the writer's own words. No therapeutic outcome is promised.

No new illustration pack, generated artwork or competitor asset was added. Existing art credits remain in `design_assets/CREDITS.md`.

## Verification

- Focused UI, sharing, journal and copy checks: 31 tests passed before the final art-opacity adjustment.
- Backend suite: 346 tests passed, including palm charging, refund, replay, bounded text and coordinate checks.
- Final combined Android test/build/lint verification succeeded: 428 tests, zero failures/errors/skips. Lint: zero errors, 494 warnings and 57 hints; existing warnings remain.
- Final renders visually reviewed: palmistry in light/dark at 360 dp and enlarged text, compatibility chapter hierarchy, journal reader and exported cards. Artwork intensity and placement were reduced after the first review so the text remains primary.
- Firebase API update succeeded for `astrocat-22bb8`, function `api`, region `us-central1`. Palm prompt revision: `palmistry@179379af`; Ask remains `ask@69f202b6`.
- Post-deployment `/health`, `/app-config`, `/question-packs`: HTTP 200; health returned `{"status":"ok"}`.
- No database migration, pricing change, entitlement grant, purchase, Play release or emulator work.
- Internal debug APK: `app/build/outputs/apk/debug/app-debug.apk`, 148,391,825 bytes. APK v2 signature verification passed; SHA-256 `eec73ca54efa50546b8ef10c7c0ecc7d5ca93f844b3aae349d135fa221215f2f`.
- After reconnecting, the user requested installation. The final APK installed successfully on the realme RMX3870 through ADB; the launch command completed and its process was confirmed running. This updated the existing debug build without uninstalling or clearing app data.

## Rollback

If new palm requests fail or become incomplete, restore the preceding palm prompt/output budget in `backend/functions/src/app.js` and the preceding character limit in `services/palmReading.js`, then deploy only `functions:api`. Keep unrelated Ask work intact. For an Android regression, reinstall the previous debug APK signed with the same key; do not uninstall or erase journal data.

## Subsequent UI build

The fixed chart actions and higher free match reading are documented in [pinned-reading-actions-2026-10-24.md](pinned-reading-actions-2026-10-24.md). Its APK supersedes the earlier package fingerprint recorded above.
