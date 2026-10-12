# Recovery and report delivery review

12 October 2026. Local source changes only; no emulator, device, app package, deployment, live-account mutation or purchase.

## Fixed paths

**Journal recovery:** a retry previously replaced the entire local journal with the downloaded list. It now merges entries, preserving local versions of duplicate IDs and newer locally created entries. Local deletion IDs prevent an older backup from resurrecting entries deleted while recovery was blocked. An intentional save of the same ID removes that local deletion marker. Invalid cloud journal data fails validation before any part of the restore is applied. Oversized journal exports select entries by date, rather than treating a recently edited old entry as the newest one.

**Cloud backup:** uploads and restores now share one serialized queue. A session ticket is invalidated at logout, including logout followed by signing into the same UID. Restore applies local changes only while that ticket and the current account agree. Uploads check the ticket before writing. Logout pauses uploads for the departing account before clearing local data, preventing late callbacks from backing up a half-cleared journal. It also clears the observable profile state. A successful later account restore releases the pause. An existing local profile is retained during a recovery retry.

Cloud reads used to decide whether a backup exists now explicitly require a server result. A missing/offline fallback profile read cannot silently become “new account.” Cancellation propagates and leaves uploads blocked for that account until recovery succeeds. Backups merge fields: an omitted journal/profile field no longer deletes the cloud field, while an explicitly stored empty journal still uploads as empty. These protections do not turn the existing account backup into a full multi-device conflict-resolution system; concurrent edits on separate devices still need a dedicated synchronization design.

**Device backup rules:** added journal and legacy-journal exclusions to both Android backup rule formats, including device transfer. The manifest already disables automatic backup; the explicit exclusions also document and protect the device-bound encryption files on transfer paths. Account cloud restore remains the recovery path. A permanently invalidated keystore is not silently reset or downgraded to plaintext.

**Compatibility report:** the UI waits for chart preparation before handling a successful purchase. It retains that result until unlock succeeds. While delivery is pending, “Check my purchase” reconciles the receipt and retries opening the report without opening another checkout. A cold process restart still relies on the existing receipt/account reconciliation; native billing tests remain required. Profile/partner changes recreate the report screen state and its asynchronous jobs, so the old couple's prose and previews cannot be reused in the new screen.

**Journal writing invitation:** the journal opens with "Write about your day" and a question of the day that rotates daily (14 short prompts, stable within a day). The composer shows the question with an "Another question" link, and a mood row (Radiant, Calm, Anxious, Low, Reflective) so the stored mood is now chosen by the writer, not always "Reflective". A new entry keeps the question it answered and shows it above the words. Once something is written today the invitation becomes "Anything else from today?" / "Add to today", and a quiet line counts the days written in the last seven.

**Journal look:** the journal opens on one hero card in the Today style: date, tonight's real Moon phase with the engraved moon disc, the question in light serif, a row of seven small stars (lit gold on days written), and one "Write about your day" action. Moods are picked as serif words with a short gold rule, not coloured chips, and show on entries as a gold eyebrow. The writing area is an open page with no box around it.

**On record (Today):** under today's reading, a strip of dated stamps opens earlier days' readings exactly as shown: long date, headline and text only. No scores, colours or lucky numbers. Swipe between days. Kept on the device for up to 120 days (`ReadingRecord`), wiped on sign-out with the other per-account data. The general fallback reading is never recorded as a day's reading. The strip appears from the second day of use.

**Info sheets ("i"):** the "How this is made" sheets use Newsreader (SIL OFL, Google Fonts) instead of Cormorant Garamond, so notes about method no longer look like the reading itself. Added to `THIRD_PARTY_NOTICES.md`.

## Verification

Debug compile and the full JVM unit suite pass (320 tests, 0 failures), including the new `BackupSessionFenceTest`, the journal merge/deletion tests and `JournalPromptsTest`. These checks do not exercise Google Play checkout, Firestore production rules, Android Keystore or real device transfer.

## Manual test cases

- Begin a restore on a slow connection; log out, then sign into another account. Repeat with the same account. The old restore must not populate the new session or change its recovery block.
- Fail a restore, write/edit/delete journal entries locally, reconnect and retry. New words and local edits must survive, deleted entries must remain deleted, and cloud-only entries should return.
- Restore a malformed journal on a disposable test account. Local data must remain intact and uploads blocked. Test timeout and missing fallback-profile reads too.
- Upgrade with a populated encrypted journal; verify reading/editing. Test migration from the older fallback file separately. Verify rules with the later signed device-transfer test; don't delete real entries to simulate a fault.
- Complete a test report purchase while charts are still loading. On delayed server confirmation, use “Check my purchase”; verify no second checkout or credit charge. Close/reopen and rotate while waiting.
- Change partner/profile while a report is loading. Verify title, prose, preview and export belong to the selected pair. Repeat cancellation, network failure and an already-unlocked report.

- On record: use the app on two days; on day two tap yesterday's stamp. Check the date, headline and words match what was shown, then sign out and confirm the strip is empty for the next account.
- Info sheets: open any "i" on Today and in Explore; check the Newsreader title and body in light and dark themes.
- Journal: open with no entries, write one with a non-default mood, confirm the question and mood show on the entry. Write again the same day and check the "Add to today" wording. Edit an old entry and confirm its question and mood are kept.

## Official references checked

- [Firestore merge writes](https://firebase.google.com/docs/firestore/manage-data/add-data): preserve fields absent from the write payload.
- [Firestore Source.SERVER](https://firebase.google.com/docs/reference/android/com/google/firebase/firestore/Source): fail on an unreachable server rather than treating cached state as the recovery source; pending local writes may still affect returned snapshots.
- [Android encrypted preferences guidance](https://developer.android.com/reference/androidx/security/crypto/EncryptedSharedPreferences): encrypted preference files must be excluded from automatic backup because restored devices may lack the original key.
