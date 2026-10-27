# Journal durability

The Android Journal screens, writing prompts, sharing flow and navigation are unchanged.
The admin user page gains a Journal tab through its existing `users.read` permission.
There is no additional role, reason prompt or birth-data reveal gate for journals.
Every admin journal request is audited without copying journal text into the audit log.

## Storage and recovery

- A successful local save commits its entry and upload operation together into an encrypted,
  account-scoped preferences file. Failed disk commits do not report success.
- WorkManager persists network-constrained uploads, retries failures with exponential
  backoff, and checks periodically while signed in. Returning to the same account retains
  its pending work; another account opens a different encrypted store.
- Firebase stores `users/{uid}/journal/{sha256(entryId)}` as a small head document. Immutable
  `versions/{revisionId}` contain metadata, and `chunks/{index}` contain the serialized entry.
  Text is split at safe Unicode boundaries and integrity checked with SHA-256 on recovery.
- Successful uploads are acknowledged by their exact operation ID. Acknowledging an older
  operation cannot discard a later edit. Pending local edits take precedence during download.
- Explicit deletions publish tombstones. Previous versions remain available for recovery;
  account deletion erases the entire journal subtree and the encrypted account vault.
- Legacy snapshots remain readable. A Firestore trigger also preserves snapshots from older
  Android/iOS builds. Omitted IDs in these snapshots are never interpreted as deletions:
  those builds trim snapshots to 700 KB. Duplicate/out-of-order trigger deliveries do not
  roll back a newer head, and app-created heads take priority over legacy snapshots.
  A device's migrated edits and deletions can supersede a legacy-only head so an old backup
  cannot restore an entry the user already deleted locally.
- Admin lists are paginated, long text is loaded in chunks, and content is rendered as text,
  never HTML. An entry is pinned to one revision across all chunk requests. The user export
  includes current journal contents rather than just manifest metadata.

## Limits

This improves durability; it is not an absolute guarantee against every possible data loss.
An offline entry must upload before uninstalling, clearing app data or losing the device.
Drafts remain local. Old entries that never reached any backup and whose local copy is already
gone cannot be recovered. The new Android build is needed for the per-entry persistent outbox;
the legacy trigger cannot recover text omitted before it was deployed. The separate iOS
client has not been changed in this task.

Saved version retention and administrator access are described in the website privacy policy.
Do not log entry text or include it in analytics. Firestore owner checks and normal admin
authentication remain in force.

## Checks

- Backend integration tests cover oversized entries, Unicode, pagination, duplicate triggers,
  reordered triggers, reverting an edit, old snapshot truncation, deletion, account erasure,
  malformed backups, missing chunks, normal admin access and text-free audit records.
- Firestore rules tests cover owner isolation, immutable history, idempotent chunk retries,
  matching head/version publication, invalid metadata and erased accounts.
- Android tests cover atomic local/outbox commits, later edits surviving acknowledgement,
  recovery precedence, migration beyond the old limit and Unicode chunk integrity.

### Delivery verification

- 392 backend tests and 14 real Firestore rules tests passed.
- 28 targeted Android tests passed, including the numerology screen check; the debug APK
  assembled successfully and its signature verified.
- A Chrome browser check exercised the admin entry list, reading dialog and saved-version
  dialog. Text containing script markup remained literal text. The check found and fixed
  a backdrop stacking issue that otherwise blocked clicks inside admin dialogs.
- Deployed the API, Firestore rules, `preserveJournalBackup` trigger and hosting. The new
  Eventarc service agent needed an initial deployment retry; its existing service-agent
  permission was verified, and the function is now ACTIVE with retries enabled.
- A temporary live account received an old-format journal backup. The deployed trigger
  produced the versioned manifest and the complete entry text was read back and compared.
  The temporary account and all of its documents were removed after the check.
- No Android emulator or physical-device installation was used. The APK is prepared for
  the manual installation the user selected.

## Rollback

If the new trigger fails on valid snapshots, disable that trigger while preserving existing
documents and local outboxes. If an upload fails, retain and retry its operation; never clear
the queue or replace a journal with an empty recovery result. Reverting the UI or API must not
delete versioned journal documents. Restoring the old rules would stop new uploads, so ship
rules and app compatibility together when rolling back.
