package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import com.orbitara.astrology.ui.journal.CosmicMood
import com.orbitara.astrology.ui.journal.JournalEntry

object JournalManager {
    private val _revision = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val revision: kotlinx.coroutines.flow.StateFlow<Long> = _revision

    private const val PREF_NAME = "journal_prefs"
    private const val KEY_ENTRIES = "journal_entries"
    private const val KEY_DELETED_IDS = "deleted_entry_ids"
    private const val KEY_PENDING = "journal_pending_v1"
    private const val KEY_ACKS = "journal_acknowledged_v1"
    private const val KEY_MIGRATED = "journal_migrated_v1"
    private const val KEY_CHECKPOINT = "journal_checkpoint_v1"

    internal fun accountId(): String? = runCatching {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.takeUnless { it.isAnonymous }?.uid
    }.getOrNull()

    internal class EntryChanged : IllegalStateException("The saved entry changed")
    internal data class Session(val owner: String?, val epoch: Int)

    internal fun session() = Session(accountId(), AccountScopedData.epoch.intValue)
    internal fun isCurrent(session: Session): Boolean =
        AccountScopedData.epoch.intValue == session.epoch && accountId() == session.owner

    private fun requireSession(session: Session) {
        check(isCurrent(session)) { "Journal account changed" }
    }

    @Serializable
    data class Draft(
        val content: String,
        val moodName: String,
        val prompt: String,
        val originalFingerprint: String? = null,
    )

    private fun draftKey(entryId: String?) = "draft_${entryId ?: "new"}"

    internal fun entryFingerprint(entry: JournalEntry): String = JournalPayload.hash(encodeEntries(listOf(entry)))

    @Synchronized
    internal fun orphanedDraftIds(context: Context, existingIds: Set<String>, session: Session): List<String> {
        requireSession(session)
        return getPrefs(context, session.owner).all.keys.asSequence()
            .filter { it.startsWith("draft_") && it != draftKey(null) }
            .map { it.removePrefix("draft_") }
            .filter { it !in existingIds && !it.startsWith("ask:") }
            .sorted().toList()
    }

    @Synchronized
    internal fun getDraft(context: Context, entryId: String? = null, session: Session = session()): Draft? {
        requireSession(session)
        return getPrefs(context, session.owner).getString(draftKey(entryId), null)?.let { Json.decodeFromString<Draft>(it) }
    }

    @Synchronized
    internal fun saveDraft(context: Context, draft: Draft, entryId: String? = null, session: Session = session()) {
        requireSession(session)
        val edit = getPrefs(context, session.owner).edit()
        if (draft.content.isBlank()) edit.remove(draftKey(entryId))
        else edit.putString(draftKey(entryId), Json.encodeToString(draft))
        requireSession(session)
        check(edit.commit()) { "Draft could not be saved" }
    }

    @Serializable
    private data class SerializableJournalEntry(
        val id: String,
        val dateIso: String,
        val content: String,
        val moodName: String,
        val astrologicalContext: String
    )

    @Volatile
    private var cachedPrefs: SharedPreferences? = null
    private var cachedUid: String? = null

    @Synchronized
    private fun getPrefs(context: Context, uid: String? = accountId()): SharedPreferences =
        cachedPrefs?.takeIf { cachedUid == uid } ?: createPrefs(context, uid).also {
            cachedUid = uid
            cachedPrefs = it
        }

    private fun createPrefs(context: Context, uid: String?): SharedPreferences {
        // A keystore failure must never delete the journal or downgrade its privacy.
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        val encrypted = EncryptedSharedPreferences.create(
            context, JournalPayload.storeName(uid), masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        // Adopt the old encrypted journal once, then remove the unscoped copy. Each account
        // retains its own encrypted outbox across sign-out, without exposing it to another login.
        if (uid != null && context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).all.isNotEmpty()) {
            val old = EncryptedSharedPreferences.create(context, PREF_NAME, masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
            val edit = encrypted.edit()
            old.all.forEach { (key, value) ->
                if (!encrypted.contains(key)) when (value) {
                    is String -> edit.putString(key, value)
                    is Set<*> -> edit.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
            check(edit.commit()) { "Journal account migration could not be saved" }
            context.deleteSharedPreferences(PREF_NAME)
        }
        val legacy = context.getSharedPreferences("${PREF_NAME}_fallback", Context.MODE_PRIVATE)
        val legacyJson = legacy.getString(KEY_ENTRIES, null)
        if (legacyJson != null) {
            val oldEntries = decodeEntries(legacyJson)
            val current = encrypted.getString(KEY_ENTRIES, null)?.let(::decodeEntries).orEmpty()
            val merged = (current + oldEntries).distinctBy { it.id }.sortedByDescending { it.date }
            check(encrypted.edit().putString(KEY_ENTRIES, encodeEntries(merged)).commit()) {
                "Journal migration could not be saved"
            }
            // Remove the legacy copy only after the encrypted commit succeeds.
            check(legacy.edit().clear().commit()) { "Journal migration could not be completed" }
        }
        return encrypted
    }

    @Synchronized
    fun saveEntry(context: Context, entry: JournalEntry) {
        val session = session()
        val prefs = getPrefs(context, session.owner)
        val deleted = prefs.getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty() - entry.id
        saveAll(prefs, upsertJournalEntry(readEntries(prefs), entry), deleted,
            mutation = JournalMutation(entryId = entry.id, payload = encodeEntries(listOf(entry))), session = session)
        if (isCurrent(session)) JournalCloudSync.request(context)
    }

    /** The entry and removal of its draft commit together; a failed save keeps the draft. */
    @Synchronized
    internal fun saveWrittenEntry(
        context: Context,
        entry: JournalEntry,
        originalId: String?,
        expectedOriginal: JournalEntry? = null,
        session: Session = session(),
        asCopy: Boolean = false,
    ) {
        requireSession(session)
        val prefs = getPrefs(context, session.owner)
        val before = readEntries(prefs)
        if (asCopy) {
            check(originalId != null && !originalId.startsWith("ask:") && entry.id != originalId &&
                before.none { it.id == entry.id }) { "Could not write a separate journal copy" }
        } else if (originalId != null) {
            val current = before.firstOrNull { it.id == originalId }
            if (current == null || current.isSavedReading || entry.id != originalId ||
                (expectedOriginal != null && current != expectedOriginal)
            ) throw EntryChanged()
        }
        val deleted = prefs.getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty() - entry.id
        saveAll(prefs, upsertJournalEntry(before, entry), deleted, draftKey(originalId),
            JournalMutation(entryId = entry.id, payload = encodeEntries(listOf(entry))), session = session)
        // A cloud scheduling failure must not turn a committed local entry into a failed save.
        if (isCurrent(session)) runCatching { JournalCloudSync.request(context) }
    }

    @Synchronized
    internal fun deleteEntry(context: Context, entryId: String, session: Session = session()) {
        requireSession(session)
        val prefs = getPrefs(context, session.owner)
        val before = readEntries(prefs)
        val entries = before.filter { it.id != entryId }
        if (entries.size == before.size) return
        val deleted = prefs.getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty() + entryId
        saveAll(prefs, entries, deleted, draftKey(entryId),
            JournalMutation(entryId = entryId, payload = encodeEntries(before.filter { it.id == entryId }), deleted = true), session)
        if (isCurrent(session)) runCatching { JournalCloudSync.request(context) }
    }

    // Used by other surfaces that read the current account as part of an immediate action.
    @Synchronized
    fun getEntries(context: Context): List<JournalEntry> = getEntries(context, session())

    @Synchronized
    internal fun getEntries(context: Context, session: Session): List<JournalEntry> {
        requireSession(session)
        return readEntries(getPrefs(context, session.owner))
    }

    private fun readEntries(prefs: SharedPreferences): List<JournalEntry> =
        prefs.getString(KEY_ENTRIES, null)?.let(::decodeEntries).orEmpty()

    internal fun decodeEntries(json: String): List<JournalEntry> =
        Json.decodeFromString<List<SerializableJournalEntry>>(json).map { s ->
            JournalEntry(
                id = s.id,
                date = LocalDateTime.parse(s.dateIso, DateTimeFormatter.ISO_DATE_TIME),
                content = s.content,
                mood = CosmicMood.entries.firstOrNull { it.name == s.moodName } ?: CosmicMood.CALM,
                astrologicalContext = s.astrologicalContext
            )
        }

    private fun encodeEntries(entries: List<JournalEntry>): String = Json.encodeToString(entries.map { e ->
        SerializableJournalEntry(e.id, e.date.format(DateTimeFormatter.ISO_DATE_TIME),
            e.content, e.mood.name, e.astrologicalContext)
    })

    private fun saveAll(
        prefs: SharedPreferences,
        entries: List<JournalEntry>,
        deletedIds: Set<String>? = null,
        draftKeyToClear: String? = null,
        mutation: JournalMutation? = null,
        session: Session? = null,
    ) {
        val jsonStr = encodeEntries(entries)
        val edit = prefs.edit().putString(KEY_ENTRIES, jsonStr)
        if (deletedIds != null) edit.putStringSet(KEY_DELETED_IDS, deletedIds)
        if (draftKeyToClear != null) edit.remove(draftKeyToClear)
        if (mutation != null) edit.putString(KEY_PENDING, Json.encodeToString(pending(prefs) + mutation))
        if (session != null) requireSession(session)
        check(edit.commit()) { "Journal could not be saved" }
        _revision.value += 1
    }

    /**
     * Detach the current account. Account-scoped encrypted entries/outbox remain available
     * only when that same account returns; a different account opens a different store.
     * The legacy unscoped files must still be removed to prevent cross-account leakage.
     */
    @Synchronized
    fun clear(context: Context) {
        cachedPrefs = null
        cachedUid = null
        context.deleteSharedPreferences(PREF_NAME)
        context.deleteSharedPreferences("${PREF_NAME}_fallback")
        _revision.value += 1
    }

    /**
     * The raw serialized entry list, for [CloudBackupManager]. Returns null when
     * there is nothing to back up so callers can skip writing an empty field and
     * accidentally erasing a good cloud copy.
     */
    @Synchronized
    fun exportJson(context: Context): String? =
        getPrefs(context).getString(KEY_ENTRIES, null)?.takeIf { it.isNotBlank() }?.also { decodeEntries(it) }

    /**
     * Like [exportJson], but guaranteed to serialize to at most [maxBytes] of UTF-8.
     *
     * The backup document has a hard size ceiling, and a payload over it fails the
     * entire write rather than just this field. Dropping the oldest entries keeps the
     * backup succeeding and preserves what the user is most likely to want back.
     * Entries are stored newest-first, so this keeps the head of the list.
     *
     * Returns null when there is nothing to back up.
     */
    fun exportJsonWithin(context: Context, maxBytes: Int): String? {
        val full = exportJson(context) ?: return null
        if (full.toByteArray(Charsets.UTF_8).size <= maxBytes) return full

        val entries = try {
            Json.decodeFromString<List<SerializableJournalEntry>>(full)
        } catch (e: Exception) {
            return null
        }

        var kept = entries.sortedByDescending { it.dateIso }
        while (kept.isNotEmpty()) {
            val candidate = Json.encodeToString(kept)
            if (candidate.toByteArray(Charsets.UTF_8).size <= maxBytes) return candidate
            kept = kept.dropLast(1)
        }
        return null
    }

    /** A recovery retry preserves entries and edits created on this device in the meantime. */
    @Synchronized
    fun mergeRestoredJson(context: Context, json: String) {
        val prefs = getPrefs(context)
        val deleted = prefs.getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty()
        val restored = decodeEntries(json).filterNot { it.id in deleted }
        val local = readEntries(prefs)
        saveAll(prefs, (local + restored).distinctBy { it.id }.sortedByDescending { it.date })
    }

    /**
     * Replaces local entries with a payload produced by [exportJson]. Malformed
     * input is ignored rather than wiping what is already on the device.
     */
    @Synchronized
    fun importJson(context: Context, json: String) {
        if (json.isBlank()) return
        try {
            decodeEntries(json)
        } catch (e: Exception) {
            return
        }
        check(getPrefs(context).edit().putString(KEY_ENTRIES, json).commit()) { "Journal restore could not be saved" }
        _revision.value += 1
    }
    @Synchronized
    internal fun pending(context: Context): List<JournalMutation> = pending(getPrefs(context))

    private fun pending(prefs: SharedPreferences): List<JournalMutation> =
        prefs.getString(KEY_PENDING, null)?.let { Json.decodeFromString<List<JournalMutation>>(it) }.orEmpty()

    @Synchronized
    internal fun prepareMigration(context: Context) {
        val prefs = getPrefs(context)
        if (prefs.getBoolean(KEY_MIGRATED, false)) return
        val existing = pending(prefs)
        val queued = existing.map { it.entryId }.toSet()
        val migrations = readEntries(prefs).filterNot { it.id in queued }.map {
            JournalMutation(entryId = it.id, payload = encodeEntries(listOf(it)), migration = true)
        }
        val deletions = prefs.getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty().filterNot { it in queued }.map {
            JournalMutation(entryId = it, payload = "[]", deleted = true, migration = true)
        }
        check(prefs.edit().putString(KEY_PENDING, Json.encodeToString(existing + migrations + deletions))
            .putBoolean(KEY_MIGRATED, true).commit()) { "Journal sync queue could not be saved" }
    }

    @Synchronized
    internal fun acknowledge(context: Context, mutation: JournalMutation, headRevision: String) {
        val prefs = getPrefs(context)
        val acks = prefs.getString(KEY_ACKS, null)?.let { Json.decodeFromString<Map<String, String>>(it) }.orEmpty()
        check(prefs.edit().putString(KEY_PENDING, Json.encodeToString(pending(prefs).filterNot { it.revisionId == mutation.revisionId }))
            .putString(KEY_ACKS, Json.encodeToString(acks + (mutation.entryId to headRevision))).commit()) {
            "Journal cloud acknowledgement could not be saved"
        }
    }

    @Synchronized
    internal fun applyCloud(context: Context, id: String, revision: String, entry: JournalEntry?) {
        val prefs = getPrefs(context)
        if (pending(prefs).any { it.entryId == id }) return // A newer local save is still queued.
        val current = readEntries(prefs)
        val entries = if (entry == null) current.filterNot { it.id == id } else upsertJournalEntry(current, entry)
        val deleted = prefs.getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty().let { if (entry == null) it + id else it - id }
        val acks = prefs.getString(KEY_ACKS, null)?.let { Json.decodeFromString<Map<String, String>>(it) }.orEmpty()
        check(prefs.edit().putString(KEY_ENTRIES, encodeEntries(entries)).putStringSet(KEY_DELETED_IDS, deleted)
            .putString(KEY_ACKS, Json.encodeToString(acks + (id to revision))).commit()) { "Recovered journal could not be saved" }
        _revision.value += 1
    }

    internal fun checkpoint(context: Context): String? = getPrefs(context).getString(KEY_CHECKPOINT, null)
    internal fun checkpoint(context: Context, value: String) {
        check(getPrefs(context).edit().putString(KEY_CHECKPOINT, value).commit()) { "Journal checkpoint could not be saved" }
    }

    @Synchronized
    internal fun eraseAccount(context: Context, uid: String) {
        cachedPrefs = null
        cachedUid = null
        context.deleteSharedPreferences(JournalPayload.storeName(uid))
        context.deleteSharedPreferences(PREF_NAME)
        context.deleteSharedPreferences("${PREF_NAME}_fallback")
        _revision.value += 1
    }

}
