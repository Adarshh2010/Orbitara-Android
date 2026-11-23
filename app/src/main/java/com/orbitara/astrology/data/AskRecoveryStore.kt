package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID

@Serializable
internal data class SavedAsk(
    val owner: String,
    val id: String,
    val question: String,
    val category: String,
    val deep: Boolean,
    val history: List<Pair<String, String>>,
    val context: String,
    val language: String?,
    val stage: Stage = Stage.AWAITING_REPLY,
    val answer: String? = null,
    val version: Int = 1,
) {
    @Serializable
    enum class Stage { AWAITING_REPLY, RELEASED, ANSWERED }

    fun retry(nextId: () -> String = { UUID.randomUUID().toString() }): SavedAsk {
        check(stage != Stage.ANSWERED)
        return if (stage == Stage.RELEASED) copy(id = nextId(), stage = Stage.AWAITING_REPLY) else this
    }

    fun completed(response: String) =
        copy(stage = Stage.ANSWERED, answer = response, history = emptyList(), context = "", language = null)

    fun validate() {
        check(version == 1 && owner.isNotBlank() && runCatching { UUID.fromString(id).toString() == id.lowercase() }.getOrDefault(false))
        check(question.isNotBlank() && question.length <= 6_000 && category.isNotBlank() && category.length <= 40)
        check(context.length <= 24_000 && history.size <= 4 && history.all { (q, a) -> q.length <= 300 && a.length <= 500 })
        if (stage == Stage.ANSWERED) check(!answer.isNullOrBlank() && context.isEmpty() && history.isEmpty() && language == null)
        else check(answer == null)
    }
}

/** The compare-and-replace keeps a stale callback from replacing a newly saved request. */
internal class AskRecoveryStore(private val preferences: SharedPreferences) {
    private val uncertainWrites = mutableMapOf<String, String?>()

    @Synchronized
    fun read(owner: String): SavedAsk? {
        check(owner !in uncertainWrites) { "The last write did not reach storage" }
        val raw = preferences.getString(owner, null) ?: return null
        check(raw.length <= MAX_RECORD_CHARS)
        return Json.decodeFromString<SavedAsk>(raw).also {
            it.validate()
            check(it.owner == owner)
        }
    }

    @Synchronized
    fun begin(record: SavedAsk, isCurrent: () -> Boolean = { true }) {
        check(isCurrent())
        check(record.stage == SavedAsk.Stage.AWAITING_REPLY)
        val previous = read(record.owner)
        check(previous == null || previous.stage == SavedAsk.Stage.ANSWERED)
        write(record)
    }

    @Synchronized
    fun replace(expected: SavedAsk, record: SavedAsk, isCurrent: () -> Boolean = { true }) {
        check(isCurrent())
        check(expected.owner == record.owner && read(record.owner) == expected)
        val allowed = when (expected.stage) {
            SavedAsk.Stage.AWAITING_REPLY -> record == expected.copy(stage = SavedAsk.Stage.RELEASED) ||
                record.answer?.let { record == expected.completed(it) } == true
            SavedAsk.Stage.RELEASED -> record.id != expected.id && record == expected.retry { record.id }
            SavedAsk.Stage.ANSWERED -> false
        }
        check(allowed)
        write(record)
    }

    @Synchronized
    fun matches(expected: SavedAsk): Boolean = read(expected.owner) == expected

    @Synchronized
    fun remove(owner: String, expected: SavedAsk?, isCurrent: () -> Boolean = { true }) {
        check(isCurrent())
        if (expected != null) check(read(owner) == expected)
        else check(runCatching { read(owner) }.isFailure)
        erase(owner)
    }

    @Synchronized
    fun erase(owner: String) {
        commit(owner, null)
    }

    @Synchronized
    fun retryStorage(owner: String, isCurrent: () -> Boolean): SavedAsk? {
        check(isCurrent())
        if (owner in uncertainWrites) commit(owner, uncertainWrites[owner])
        return read(owner)
    }

    private fun write(record: SavedAsk) {
        record.validate()
        val raw = Json.encodeToString(record)
        check(raw.length <= MAX_RECORD_CHARS)
        commit(record.owner, raw)
    }

    private fun commit(owner: String, raw: String?) {
        uncertainWrites[owner] = raw
        val edit = preferences.edit()
        if (raw == null) edit.remove(owner) else edit.putString(owner, raw)
        if (!edit.commit()) throw IOException("Couldn't commit Ask recovery")
        uncertainWrites.remove(owner)
    }

    companion object {
        private const val MAX_RECORD_CHARS = 262_144
        private const val PREFS = "orbitara_ask_recovery"
        @Volatile private var cached: AskRecoveryStore? = null

        @Suppress("DEPRECATION") // Reuse the app's existing Android Keystore-backed storage.
        fun onDevice(context: Context): AskRecoveryStore = cached ?: synchronized(this) {
            cached ?: run {
                val app = context.applicationContext
                val key = MasterKey.Builder(app).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
                AskRecoveryStore(EncryptedSharedPreferences.create(
                    app, PREFS, key,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )).also { cached = it }
            }
        }
    }
}
