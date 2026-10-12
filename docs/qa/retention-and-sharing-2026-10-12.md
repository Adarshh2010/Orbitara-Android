# Orbitara: reading, journaling and return experience

12 October 2026. Local source changes only. No emulator, device, APK/AAB, production deployment, upload or push. Builds below compile source and run checks; they do not establish that every screen renders correctly on a phone.

## Changes

- **Journal starts with the user's day.** “Write about your day” replaces the Moon-derived empty prompt. “What stayed with you today?” and “Write a little” also appear above existing entries. The editor uses a concrete writing invitation, scrolls with the keyboard, and retains words when a save fails. Editing preserves the original entry date and no longer deletes the original before saving.
- **Readings have a deliberate home.** Ask has an explicit Save action. It stores the selected answer and its question in Journal, once per answer, rather than persisting the whole chat. Journal refreshes when a reading is saved. Chat still clears on a fresh process restart; tab switches retain that session's answer and follow-ups. Saved readings are labeled as readings rather than mistaken for the user's own diary text.
- **Long answers get quiet paper.** Ask's celestial illustration remains in its welcome state. Answer actions wrap at narrow widths and have 48 dp minimum targets. Save and purchase-independent reading actions remain separate.
- **Sharing has a real preview.** Home and Ask show the exact generated card, allow text edits and make the name opt-in. The share button is unavailable until a preview matching the current text/name settings is ready. Existing attributed app links and the established card design remain. Share exports use unique filenames and no longer delete another card immediately after it was shared; stale files are cleaned on subsequent shares.
- **Reminders earn permission.** Android 13+ users who have not been asked see an optional reminder invitation after a daily reading has loaded. Accepting selects the minimal daily frequency before the OS prompt; dismissing does not launch the OS permission dialog. Existing user choices are preserved.
- **Interpretation is distinguished from calculation.** Compatibility explains that its score is not a measured relationship-success probability. Natal information and printed charts explicitly label unknown-time charts as noon references; rising is unknown, and Moon/sign-boundary uncertainty is disclosed.
- **Ask adds detail without inventing certainty.** Prompts require evidence relevant to the selected tradition, correct earlier errors, avoid repeating previous answers and treat saved/previous readings as interpretations. Follow-up deduplication now handles Unicode, punctuation and whitespace variations. The new brief-answer limit applies only to Ask, preserving report and structured-output length contracts. Invalid history items and previous metadata are excluded. Hindi requests get explicit vocabulary/script guidance. The answer and suggestions still use the same generation call.
- **Provider accounting matches usage.** Gemini response extraction excludes thought summaries. Cost accounting includes reported thought tokens as well as visible candidate tokens and records the actual serving model. Missing or invalid counts are not recorded as measured zero usage. Removed misleading comments claiming that an unenforced budget establishes a profit floor; routing and subscription prices were not changed in this pass.

## Journal storage protection

The old encryption error handler could delete an encrypted preferences file and fall back to plaintext. That handler is removed. Encryption failures preserve the existing file, and Journal displays a retry state. Save failures retain the draft. Older fallback entries migrate into encrypted storage, preserving current versions of duplicate IDs; the old copy is cleared only after a successful encrypted commit.

Malformed stored entries now prevent a save or cloud export instead of being treated as an empty journal. Imports validate dates as well as JSON before replacing local data. Explicit logout removes both current and legacy journal preference files without trying to decrypt them. Regression tests cover damaged storage, invalid restores, failed commits and logout cleanup. Keystore failure/recovery and migration still require device testing; unit tests do not emulate Android's keystore.

## Evaluation evidence and limits

Four synthetic evaluation files accompany this note: the six-case initial pass, four edge cases, three targeted refinements and one Hindi recheck (14 billed calls total). No real profile or journal content was sent. The first six used a 900-token ceiling; the subsequent eight used the free-path 700-token ceiling. The script now defaults to that free-path ceiling and supports selecting fixture IDs. These are qualitative examples, not a controlled model benchmark or proof of universal quality.

The examples exercised numerology, missing timing data, career, a conversational follow-up, AI identity, distress, unknown birth time, correction of a previous answer, Hindi and Western/sidereal differences. The unknown-time refinement explicitly acknowledged Moon uncertainty and refused to invent a rising sign. Responses to sensitive/identity questions did not force a continuation funnel. Refined standard responses were shorter. Hindi improved but still used English “healing”; numerology retained some overconfident phrasing. Native-language and astrologer review remain necessary. Prompt rules are instructions to a probabilistic model, not a guarantee of factual or stylistic compliance.

## Validation

- Android compilation, unit tests and lint: **BUILD SUCCESSFUL**, final run 3m 24s.
- Android: **309 tests passed**, zero failures/errors/skips, including eight new saved-reading/storage tests.
- Backend: **308 tests passed**, zero failures/skips, including provider accounting, follow-up normalization and report-length regression tests.
- Lint: **zero errors/fatals**; 444 warnings and 44 hints remain. This is not a warning-free codebase.
- `git diff --check`: clean.

The first check could not locate Java until the installed Android Studio runtime was selected. An intermediate lint report contained stale source-position findings while source was being edited; the completed final run on stable source reports zero errors. Device rendering, keyboard/rotation behavior, OS permission prompts, native sharing, checkout and production configuration remain manual gates.

## Focused manual acceptance pass

1. Journal in both themes, at large font size and with the keyboard: empty, populated, edit, delete, failed save and rotation. Confirm existing entries survive an upgrade and cloud restore.
2. Save an Ask answer twice, switch tabs, edit its Journal entry, delete it, then save it again. Confirm no duplicate while saved and that a fresh app process clears chat while retaining deliberately saved entries.
3. Share from Home and Ask; edit text, toggle name rapidly and verify the exported image matches the displayed preview. Share two cards to different targets; confirm both receivers can still read their files. Review whether long text needs trimming in the preview.
4. Fresh Android 13+ notification state: view a reading, decline the inline invitation, reopen, enable in Profile. Separately accept the invitation and grant/deny the OS prompt. Verify the minimal frequency produces no more than one daily reminder.
5. Unknown-time natal chart and print: rising is unknown, noon reference is visible, and the disclosure explains Moon uncertainty. Confirm known-time charts retain their normal labels.
6. Encrypted journal migration on a test account: populated legacy/current files, duplicate IDs, failed commit, locked or invalidated keystore, retry, logout and account switch. Do not clear a real user's data to manufacture this test.
7. Ask: follow-ups remain stable across tab switches, never expose metadata, do not repeat the question with punctuation differences, and do not turn unknown data into a confident prediction. Review Hindi with a fluent speaker.

## First organic-growth experiment

Use the existing product instead of adding a rewards loop or artificial urgency. Test a daily-reading share and a relationship-oriented creative with a small consenting launch cohort. A useful answer → optional saved reflection → a later return is the journey this pass strengthens.

Track aggregate first useful answer, deliberate journal saves (`ask_save_to_journal`), journal creation, share-sheet starts, attributable installs, day-1/day-7 returns, paid activation and refunds. A share-sheet start is not a completed share. Do not send journal text, private questions or other intimate content to analytics. Verify consent and event delivery before interpreting counts. Compare channels/cohorts rather than promising that a visual redesign will produce thousands of users.

Keep the existing prices while collecting actual local checkout and renewal evidence. The [59-product market review](../research/orbitara-market-assessment-2026-10-11.md) remains the positioning reference. These changes implement its reading comfort, interpretation transparency, deliberate saving, contextual reminder and sharing recommendations. They do not prove product-market fit or the profit target.

## References

- [Android notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission): request in context and allow users to decline.
- [Android Sharesheet](https://developer.android.com/training/sharing/send): platform sharing, content URIs and previews.
- [Gemini thinking](https://ai.google.dev/gemini-api/docs/generate-content/thinking): thought-token accounting and separation from visible answer text.
- [OpenAI evaluation best practices](https://developers.openai.com/api/docs/guides/evaluation-best-practices): representative, task-specific cases and human review.

No new decorative assets were needed; the established Orbitara typography, colors and celestial artwork remain the visual source.
