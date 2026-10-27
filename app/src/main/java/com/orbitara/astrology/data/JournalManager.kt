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

    @Serializable
    data class Draft(val content: String, val moodName: String, val prompt: String)

    private fun draftKey(entryId: String?) = "draft_${entryId ?: "new"}"

    @Synchronized
    fun getDraft(context: Context, entryId: String? = null): Draft? =
        getPrefs(context).getString(draftKey(entryId), null)?.let { Json.decodeFromString<Draft>(it) }

    @Synchronized
    fun saveDraft(context: Context, draft: Draft, entryId: String? = null) {
        val edit = getPrefs(context).edit()
        if (draft.content.isBlank()) edit.remove(draftKey(entryId))
        else edit.putString(draftKey(entryId), Json.encodeToString(draft))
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

    private fun getPrefs(context: Context): SharedPreferences {
        val uid = accountId()
        cachedPrefs?.takeIf { cachedUid == uid }?.let { return it }
        return synchronized(this) {
            cachedPrefs?.takeIf { cachedUid == uid } ?: createPrefs(context, uid).also {
                cachedUid = uid
                cachedPrefs = it
            }
        }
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
        val deleted = getPrefs(context).getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty() - entry.id
        saveAll(context, upsertJournalEntry(getEntries(context), entry), deleted, mutation = JournalMutation(entryId = entry.id, payload = encodeEntries(listOf(entry))))
        JournalCloudSync.request(context)
    }

    /** The entry and removal of its draft commit together; a failed save keeps the draft. */
    @Synchronized
    fun saveWrittenEntry(context: Context, entry: JournalEntry, originalId: String?) {
        val deleted = getPrefs(context).getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty() - entry.id
        saveAll(context, upsertJournalEntry(getEntries(context), entry), deleted, draftKey(originalId), JournalMutation(entryId = entry.id, payload = encodeEntries(listOf(entry))))
        // A cloud scheduling failure must not turn a committed local entry into a failed save.
        runCatching { JournalCloudSync.request(context) }
    }

    @Synchronized
    fun deleteEntry(context: Context, entryId: String) {
        val before = getEntries(context)
        val entries = before.filter { it.id != entryId }
        val deleted = getPrefs(context).getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty() + entryId
        saveAll(context, entries, deleted, draftKey(entryId), JournalMutation(entryId = entryId, payload = encodeEntries(before.filter { it.id == entryId }), deleted = true))
        JournalCloudSync.request(context)
    }

    @Synchronized
    fun getEntries(context: Context): List<JournalEntry> {
        val prefs = getPrefs(context)
        val jsonStr = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return decodeEntries(jsonStr)
    }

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

    private fun saveAll(context: Context, entries: List<JournalEntry>, deletedIds: Set<String>? = null, draftKeyToClear: String? = null, mutation: JournalMutation? = null) {
        val jsonStr = encodeEntries(entries)
        val edit = getPrefs(context).edit().putString(KEY_ENTRIES, jsonStr)
        if (deletedIds != null) edit.putStringSet(KEY_DELETED_IDS, deletedIds)
        if (draftKeyToClear != null) edit.remove(draftKeyToClear)
        if (mutation != null) edit.putString(KEY_PENDING, Json.encodeToString(pending(context) + mutation))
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
        val deleted = getPrefs(context).getStringSet(KEY_DELETED_IDS, emptySet()).orEmpty()
        val restored = decodeEntries(json).filterNot { it.id in deleted }
        val local = getEntries(context)
        saveAll(context, (local + restored).distinctBy { it.id }.sortedByDescending { it.date })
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
    internal fun pending(context: Context): List<JournalMutation> =
        getPrefs(context).getString(KEY_PENDING, null)?.let { Json.decodeFromString<List<JournalMutation>>(it) }.orEmpty()

    @Synchronized
    internal fun prepareMigration(context: Context) {
        val prefs = getPrefs(context)
        if (prefs.getBoolean(KEY_MIGRATED, false)) return
        val existing = pending(context)
        val queued = existing.map { it.entryId }.toSet()
        val migrations = getEntries(context).filterNot { it.id in queued }.map {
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
        check(prefs.edit().putString(KEY_PENDING, Json.encodeToString(pending(context).filterNot { it.revisionId == mutation.revisionId }))
            .putString(KEY_ACKS, Json.encodeToString(acks + (mutation.entryId to headRevision))).commit()) {
            "Journal cloud acknowledgement could not be saved"
        }
    }

    @Synchronized
    internal fun applyCloud(context: Context, id: String, revision: String, entry: JournalEntry?) {
        if (pending(context).any { it.entryId == id }) return // A newer local save is still queued.
        val prefs = getPrefs(context)
        val current = getEntries(context)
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
