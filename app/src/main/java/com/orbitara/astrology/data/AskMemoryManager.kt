package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID

/**
 * What Orbitara remembers about one reader, from what they have told it in Ask.
 *
 * This is the honest version of what Astrotalk did by scanning 244 installed apps: instead of
 * guessing a person's life from which apps are on their phone, Orbitara keeps only the short,
 * concrete facts the reader themselves put into a reading ("partner Rahul, long distance",
 * "job interview on 4 Dec"). The facts are chosen by the reading itself (see the RESPONSE
 * METADATA `remember` field in [CosmicOracleManager.buildDeepProfileContext]) and fed back into
 * the next prompt so an answer, an opener and a notification can pick up where the reader left
 * off.
 *
 * Why it is safe where theirs was not:
 *  - Nothing is collected from outside the app. Only the reader's own words become a fact.
 *  - [forget] and [forgetAll] exist for a future "What Orbitara remembers" screen (not built
 *    yet), and the store detaches on sign-out ([clear], called from [UserManager.clear]).
 *  - It is stored encrypted and per account, exactly like the Journal, so a shared phone never
 *    leaks one person's facts to the next login.
 *  - Sensitive turns (self-harm, health, anything [NotificationSignals.isSensitive] flags) never
 *    become a notification, and the reading is told not to store intimate or medical specifics.
 *
 * Modelled on [JournalManager]: encrypted, account-scoped store name, a [revision] flow the UI
 * observes, and a session guard so a write for one account is never committed under another.
 */
object AskMemoryManager {

    private const val LEGACY_NAME = "orbitara_ask_memory"
    private const val KEY_FACTS = "facts_v1"

    /** The most facts kept. The oldest fall off; a reader who wants fewer prunes them by hand. */
    const val MAX_FACTS = 40

    /** One fact is one short line. Longer text is a paragraph, not a fact worth remembering. */
    const val MAX_FACT_CHARS = 160

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision

    @Serializable
    data class MemoryFact(
        val id: String,
        val text: String,
        val savedAtMs: Long,
        /** A sensitive fact is kept for readings but never surfaced in a notification. */
        val sensitive: Boolean = false,
        /** The day it happens (ISO yyyy-MM-dd), when the reader gave or implied one. */
        val date: String? = null,
        /** A short first-person question the reader would ask about it, for a notification tap. */
        val ask: String? = null,
    )

    /** One fact as a reading returned it, before it is stored. */
    data class Incoming(val text: String, val date: java.time.LocalDate? = null, val ask: String? = null)

    /** Where a dated fact sits relative to today, which decides the notification's words. */
    enum class Phase { DAY_BEFORE, JUST_AFTER, UNDATED }

    /** The one fact worth a notification today, and when it falls. */
    data class Nudge(val text: String, val phase: Phase, val ask: String?)

    private fun accountId(): String? = runCatching {
        com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.takeUnless { it.isAnonymous }?.uid
    }.getOrNull()

    private data class Session(val owner: String?, val epoch: Int)
    private fun session() = Session(accountId(), AccountScopedData.epoch.intValue)
    private fun isCurrent(s: Session) =
        AccountScopedData.epoch.intValue == s.epoch && accountId() == s.owner

    private fun storeName(uid: String?) =
        if (uid == null) LEGACY_NAME else "orbitara_ask_memory_${hash(uid)}"

    private fun hash(text: String) = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    @Volatile private var cachedPrefs: SharedPreferences? = null
    private var cachedUid: String? = null

    @Synchronized
    private fun prefs(context: Context, uid: String? = accountId()): SharedPreferences =
        cachedPrefs?.takeIf { cachedUid == uid } ?: create(context, uid).also {
            cachedUid = uid
            cachedPrefs = it
        }

    private fun create(context: Context, uid: String?): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context, storeName(uid), masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    private fun read(prefs: SharedPreferences): List<MemoryFact> =
        prefs.getString(KEY_FACTS, null)
            ?.let { runCatching { Json.decodeFromString<List<MemoryFact>>(it) }.getOrNull() }
            .orEmpty()

    /** Newest first, which is how the sheet shows them. */
    fun facts(context: Context): List<MemoryFact> =
        runCatching { read(prefs(context)).sortedByDescending { it.savedAtMs } }.getOrDefault(emptyList())

    /**
     * Fold the facts a reading chose into the store. Near-duplicates (same text ignoring case and
     * punctuation) replace the older copy so a fact stated twice is not kept twice. Returns true
     * when anything changed.
     */
    fun remember(context: Context, incoming: List<Incoming>): Boolean {
        val session = session()
        if (session.owner == null) return false // never store for a signed-out / anonymous reader
        val today = java.time.LocalDate.now()
        val clean = incoming
            .asSequence()
            .map { it.copy(text = it.text.trim().replace(Regex("\\s+"), " ")) }
            .filter { it.text.length in 3..MAX_FACT_CHARS }
            .distinctBy { fingerprint(it.text) }
            .map { item ->
                // A date the reading could not have meant (years away, long past) is dropped.
                val date = item.date?.takeIf { !it.isBefore(today.minusDays(60)) && !it.isAfter(today.plusDays(400)) }
                val ask = item.ask?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.length in 6..120 }
                item.copy(date = date, ask = ask)
            }
            .toList()
        if (clean.isEmpty()) return false

        val prefs = prefs(context, session.owner)
        val existing = read(prefs).toMutableList()
        val byPrint = existing.associateBy { fingerprint(it.text) }.toMutableMap()
        var changed = false
        val now = System.currentTimeMillis()
        for (item in clean) {
            val text = item.text
            val print = fingerprint(text)
            val sensitive = com.orbitara.astrology.notifications.NotificationSignals.isSensitive(text, "")
            val prior = byPrint[print]
            if (prior != null) {
                existing.remove(prior)
            }
            existing += MemoryFact(id = prior?.id ?: UUID.randomUUID().toString(),
                text = text, savedAtMs = now, sensitive = sensitive,
                date = (item.date?.toString() ?: prior?.date), ask = item.ask ?: prior?.ask)
            byPrint[print] = existing.last()
            changed = true
        }
        if (!changed) return false
        val trimmed = existing.sortedByDescending { it.savedAtMs }.take(MAX_FACTS)
        if (!isCurrent(session)) return false
        val ok = prefs.edit().putString(KEY_FACTS, Json.encodeToString(trimmed)).commit()
        if (ok) _revision.value += 1
        return ok
    }

    fun forget(context: Context, id: String) {
        val session = session()
        val prefs = prefs(context, session.owner)
        val remaining = read(prefs).filterNot { it.id == id }
        if (!isCurrent(session)) return
        if (prefs.edit().putString(KEY_FACTS, Json.encodeToString(remaining)).commit()) {
            _revision.value += 1
        }
    }

    fun forgetAll(context: Context) {
        val session = session()
        val prefs = prefs(context, session.owner)
        if (!isCurrent(session)) return
        if (prefs.edit().remove(KEY_FACTS).commit()) _revision.value += 1
    }

    /**
     * The block injected into the Ask prompt, or an empty string when there is nothing to recall.
     * It is plain facts the reading may weave in, never a script to read back.
     */
    fun promptBlock(context: Context): String {
        val facts = facts(context).take(MAX_FACTS)
        if (facts.isEmpty()) return ""
        val lines = facts.joinToString("\n") { f -> "- ${f.text}" + (f.date?.let { " (date: $it)" } ?: "") }
        return """
            # WHAT THE READER HAS TOLD YOU BEFORE (their own words, from earlier readings)
            Use these to sound like you remember them. Weave in only what the current question needs,
            never list them back, never treat a remembered line as a chart fact, and never assume it
            still holds if it reads as out of date. Ask how something turned out when it fits.
            $lines
        """.trimIndent()
    }

    /**
     * The fact worth a notification on [today], or null. In order: something happening
     * tomorrow (the evening before is when a word helps), something that happened in the last
     * two days (ask how it went), else the freshest undated fact from the last two weeks. A
     * dated fact outside those windows is left alone: nobody wants a nudge about a trip that
     * is still a month away, or one that ended last week. Sensitive facts never qualify.
     */
    fun nudge(context: Context, today: java.time.LocalDate = java.time.LocalDate.now()): Nudge? {
        val open = facts(context).filter { !it.sensitive }
        fun dateOf(f: MemoryFact) = f.date?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() }
        open.firstOrNull { dateOf(it) == today.plusDays(1) }
            ?.let { return Nudge(it.text, Phase.DAY_BEFORE, it.ask) }
        open.filter { dateOf(it)?.let { d -> !d.isBefore(today.minusDays(2)) && d.isBefore(today) } == true }
            .maxByOrNull { dateOf(it)!! }
            ?.let { return Nudge(it.text, Phase.JUST_AFTER, null) }
        val twoWeeks = System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000
        return open.firstOrNull { it.date == null && it.savedAtMs >= twoWeeks }
            ?.let { Nudge(it.text, Phase.UNDATED, it.ask) }
    }

    /** Detach the current account. The encrypted per-account store stays for that account's return. */
    fun clear(context: Context) {
        cachedPrefs = null
        cachedUid = null
        runCatching { context.deleteSharedPreferences(LEGACY_NAME) }
        _revision.value += 1
    }

    private fun fingerprint(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9 ]"), "").replace(Regex("\\s+"), " ").trim()
}
