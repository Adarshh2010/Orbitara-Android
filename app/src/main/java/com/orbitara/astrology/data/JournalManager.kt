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
    private const val PREF_NAME = "journal_prefs"
    private const val KEY_ENTRIES = "journal_entries"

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

    private fun getPrefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs ?: createPrefs(context).also { cachedPrefs = it }
        }
    }

    private fun createPrefs(context: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREF_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (e: Throwable) {
            try {
                context.deleteSharedPreferences(PREF_NAME)
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREF_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (e2: Throwable) {
                context.getSharedPreferences("${PREF_NAME}_fallback", Context.MODE_PRIVATE)
            }
        }
    }

    fun saveEntry(context: Context, entry: JournalEntry) {
        val entries = getEntries(context).toMutableList()
        entries.add(0, entry) // Add to top
        saveAll(context, entries)
        CloudBackupManager.autoSync(context)
    }

    fun deleteEntry(context: Context, entryId: String) {
        val entries = getEntries(context).filter { it.id != entryId }
        saveAll(context, entries)
        CloudBackupManager.autoSync(context)
    }

    fun getEntries(context: Context): List<JournalEntry> {
        val prefs = getPrefs(context)
        val jsonStr = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return try {
            val serializableList = Json.decodeFromString<List<SerializableJournalEntry>>(jsonStr)
            serializableList.map { s ->
                JournalEntry(
                    id = s.id,
                    date = LocalDateTime.parse(s.dateIso, DateTimeFormatter.ISO_DATE_TIME),
                    content = s.content,
                    mood = CosmicMood.entries.firstOrNull { it.name == s.moodName } ?: CosmicMood.CALM,
                    astrologicalContext = s.astrologicalContext
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveAll(context: Context, entries: List<JournalEntry>) {
        val serializableList = entries.map { e ->
            SerializableJournalEntry(
                id = e.id,
                dateIso = e.date.format(DateTimeFormatter.ISO_DATE_TIME),
                content = e.content,
                moodName = e.mood.name,
                astrologicalContext = e.astrologicalContext
            )
        }
        val jsonStr = Json.encodeToString(serializableList)
        getPrefs(context).edit().putString(KEY_ENTRIES, jsonStr).commit()
    }

    /**
     * Wipes every journal entry on this device. Called from [UserManager.clear] on
     * logout: journal entries live in their own prefs file, so clearing the profile
     * file alone used to leave the previous account's private entries readable by
     * whoever signed in next.
     */
    fun clear(context: Context) {
        getPrefs(context).edit().clear().apply()
    }

    /**
     * The raw serialized entry list, for [CloudBackupManager]. Returns null when
     * there is nothing to back up so callers can skip writing an empty field and
     * accidentally erasing a good cloud copy.
     */
    fun exportJson(context: Context): String? =
        getPrefs(context).getString(KEY_ENTRIES, null)?.takeIf { it.isNotBlank() }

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

        var kept = entries
        while (kept.isNotEmpty()) {
            val candidate = Json.encodeToString(kept)
            if (candidate.toByteArray(Charsets.UTF_8).size <= maxBytes) return candidate
            kept = kept.dropLast(1)
        }
        return null
    }

    /**
     * Replaces local entries with a payload produced by [exportJson]. Malformed
     * input is ignored rather than wiping what is already on the device.
     */
    fun importJson(context: Context, json: String) {
        if (json.isBlank()) return
        try {
            Json.decodeFromString<List<SerializableJournalEntry>>(json)
        } catch (e: Exception) {
            return
        }
        getPrefs(context).edit().putString(KEY_ENTRIES, json).apply()
    }
}
