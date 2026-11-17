package com.orbitara.astrology.data.partner

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.orbitara.astrology.data.BackendApiClient
import com.orbitara.astrology.data.FirebaseAuthTokenProvider
import com.orbitara.astrology.data.PartnerCallResult
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.WesternCharts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

/**
 * "Your person": the one partner the reader keeps close for love questions.
 *
 * Completely separate from the compatibility report, which has its own partner input and
 * never reads or writes this.
 *
 * The person is cached on the phone so it works offline. The server (`/partner`) is the
 * authority for changes: at most 2 real changes in any rolling 15 days, then one bought
 * `orbitara_partner_change` each. The first person, and saving the same person again, are
 * never counted.
 */
object YourPerson {

    /** All four fields are required; there is no partial person. */
    data class Person(
        val name: String,
        val day: Int,
        val month: Int,
        val year: Int,
        /** "HH:mm", 24-hour, or blank. Optional: with a place it gives their rising sign and exact Moon. */
        val birthTime: String = "",
        /** The place as picked from the search, or blank. Optional. */
        val birthPlace: String = "",
    ) {
        val birthDate: LocalDate? get() = runCatching { LocalDate.of(year, month, day) }.getOrNull()
        val hasMoment: Boolean get() = birthTime.isNotBlank() && birthPlace.isNotBlank()
    }

    /** What a save came to. */
    sealed interface SaveResult {
        data object Saved : SaveResult

        /** Both free changes are used and no bought change is left: open the paywall. */
        data class LimitReached(val nextFreeChangeAt: Long?) : SaveResult

        /** Nothing changed. [message] is safe to show. */
        data class Failed(val message: String) : SaveResult
    }

    const val MAX_FREE_CHANGES = 2
    const val WINDOW_DAYS = 15
    const val NAME_MAX = 40

    private const val PREFS = "orbitara_your_person"
    private const val K_NAME = "name"
    private const val K_DAY = "day"
    private const val K_MONTH = "month"
    private const val K_YEAR = "year"
    private const val K_TIME = "birth_time"
    private const val K_PLACE = "birth_place"
    private const val K_PENDING = "pending_sync"
    private const val K_CHANGES_LEFT = "changes_left"
    private const val K_NEXT_FREE = "next_free_at"
    private const val K_CREDITS = "credits"
    private const val K_OWNER = "owner_uid"
    private const val K_MIGRATED = "migrated_legacy"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()

    @Volatile
    private var loaded = false

    private val _current: MutableState<Person?> = mutableStateOf(null)
    /** Observable current person (Compose State). null = not added yet. */
    val current: State<Person?> get() = _current

    private val _editorOpen = mutableStateOf(false)
    val editorOpen: State<Boolean> get() = _editorOpen

    private val _editorReason = mutableStateOf("")
    /** Why the editor was opened ("love", "profile", ...). Empty when unknown. */
    val editorReason: State<String> get() = _editorReason

    private val _changesLeft = mutableIntStateOf(MAX_FREE_CHANGES)
    /** Free changes left in the current rolling 15-day window, for UI copy. */
    val changesLeft: State<Int> get() = _changesLeft

    private val _nextFreeChangeAt = mutableStateOf<Long?>(null)
    /** When the next free change opens (epoch ms), or null when one is available now. */
    val nextFreeChangeAt: State<Long?> get() = _nextFreeChangeAt

    private val _credits = mutableIntStateOf(0)
    /** Bought changes not yet spent. */
    val credits: State<Int> get() = _credits

    /** True when a change can go through without the paywall, as far as the app knows. */
    val canChangeNow: Boolean get() = _changesLeft.intValue > 0 || _credits.intValue > 0

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Reads the cached person (and migrates the old PartnerManager value on first run), then
     * syncs with the server in the background. Cheap and idempotent: call it early.
     */
    fun load(context: Context) {
        val app = context.applicationContext
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val p = prefs(app)
                    migrateLegacy(app, p)
                    _current.value = readPerson(p)
                    _changesLeft.intValue = p.getInt(K_CHANGES_LEFT, MAX_FREE_CHANGES).coerceIn(0, MAX_FREE_CHANGES)
                    _nextFreeChangeAt.value = p.getLong(K_NEXT_FREE, 0L).takeIf { it > 0L }
                    _credits.intValue = p.getInt(K_CREDITS, 0).coerceAtLeast(0)
                    loaded = true
                }
            }
            scope.launch { refresh(app) }
        }
    }

    /** Opens the full-screen "Your person" page over any tab. `reason` e.g. "love". */
    fun openEditor(reason: String = "") {
        _editorReason.value = reason
        _editorOpen.value = true
    }

    fun closeEditor() {
        _editorOpen.value = false
    }

    /** The person's Western chart from their date of birth alone (no birth time), or null. */
    fun chartOf(person: Person?): WesternChart? {
        val date = person?.birthDate ?: return null
        return runCatching { WesternCharts.castDate(person.name, date) }.getOrNull()
    }

    /**
     * Their fullest chart: cast for the minute and place they were born when both are known
     * (rising sign, exact Moon), from the date alone otherwise. The place lookup can take a
     * moment, so it is bounded; on a slow network the date-only chart stands in.
     */
    suspend fun fullChartOf(person: Person?): WesternChart? {
        val date = person?.birthDate ?: return null
        if (!person.hasMoment) return chartOf(person)
        return runCatching {
            kotlinx.coroutines.withTimeoutOrNull(8_000) { WesternCharts.castAt(person.name, date, person.birthTime, person.birthPlace) }
        }.getOrNull() ?: chartOf(person)
    }

    /** Local check, mirrored on the server: a real date, 1900..this year, not in the future. */
    fun validate(name: String, day: Int, month: Int, year: Int): String? {
        val clean = cleanName(name)
        if (clean.isEmpty()) return "Add their name."
        if (clean.codePointCount(0, clean.length) > NAME_MAX) return "A shorter name, please. $NAME_MAX letters at most."
        val today = LocalDate.now()
        if (year < 1900 || year > today.year) return "That year doesn't look right."
        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
            ?: return "That date doesn't exist."
        if (date.isAfter(today)) return "That date is still to come."
        return null
    }

    fun cleanName(raw: String): String = raw.replace(Regex("\\p{Cntrl}"), " ").replace(Regex("\\s+"), " ").trim()

    private fun same(a: Person?, b: Person?): Boolean =
        a != null && b != null &&
            a.name.trim().equals(b.name.trim(), ignoreCase = true) &&
            a.day == b.day && a.month == b.month && a.year == b.year

    /**
     * Saves [person]. The server decides whether a change is allowed; on 402 this returns
     * [SaveResult.LimitReached] and the page opens the partner-change paywall.
     */
    suspend fun save(context: Context, person: Person): SaveResult {
        val app = context.applicationContext
        load(app)
        validate(person.name, person.day, person.month, person.year)?.let { return SaveResult.Failed(it) }
        val clean = person.copy(name = cleanName(person.name))
        return syncMutex.withLock {
            val existing = _current.value
            val pendingFirst = existing == null || prefs(app).getBoolean(K_PENDING, false)
            when (val r = BackendApiClient.savePartner(clean.name, clean.day, clean.month, clean.year, clean.birthTime, clean.birthPlace)) {
                is PartnerCallResult.Ok -> {
                    applyServerState(app, r.json, fallback = clean)
                    SaveResult.Saved
                }
                is PartnerCallResult.LimitReached -> {
                    r.json?.let { applyCounters(app, it) }
                    SaveResult.LimitReached(_nextFreeChangeAt.value)
                }
                is PartnerCallResult.Rejected -> {
                    if (r.code == 400) {
                        SaveResult.Failed("Please check their name and date of birth.")
                    } else if (pendingFirst || same(existing, clean)) {
                        // Signed out: the very first person (or the same one) stays on the phone
                        // and is sent once there is an account to send it to.
                        writeLocal(app, clean, pending = true)
                        SaveResult.Saved
                    } else {
                        SaveResult.Failed("Please sign in to change your person.")
                    }
                }
                PartnerCallResult.Unavailable -> {
                    if (pendingFirst || same(existing, clean)) {
                        writeLocal(app, clean, pending = true)
                        SaveResult.Saved
                    } else {
                        SaveResult.Failed(
                            "We couldn't reach Orbitara just now, so your person hasn't changed. " +
                                "Please try again when you're online."
                        )
                    }
                }
            }
        }
    }

    /**
     * Pulls the server's view: the person, changes left, next free change and credits. A
     * person saved offline, or migrated from the old storage, is sent up as the first set.
     */
    suspend fun refresh(context: Context) {
        val app = context.applicationContext
        syncMutex.withLock {
            val p = prefs(app)
            val uid = runCatching { FirebaseAuthTokenProvider.uid() }.getOrNull()
            val owner = p.getString(K_OWNER, null)
            if (uid != null && owner != null && owner != uid) {
                // Another account signed in on this phone: its person is not this one's.
                clearLocal(app)
            }
            val r = BackendApiClient.fetchPartner()
            if (r !is PartnerCallResult.Ok) return@withLock
            val server = parsePerson(r.json.optJSONObject("partner"))
            val local = _current.value
            if (uid != null) p.edit().putString(K_OWNER, uid).apply()
            if (server == null && local != null) {
                val up = BackendApiClient.savePartner(local.name, local.day, local.month, local.year, local.birthTime, local.birthPlace)
                when (up) {
                    is PartnerCallResult.Ok -> applyServerState(app, up.json, fallback = local)
                    is PartnerCallResult.LimitReached -> up.json?.let { applyCounters(app, it) }
                    else -> applyCounters(app, r.json)
                }
            } else {
                applyServerState(app, r.json, fallback = null)
            }
        }
    }

    /** For the partner-change purchase: re-read credits once the server has reconciled. */
    fun refreshAsync(context: Context) {
        val app = context.applicationContext
        scope.launch { refresh(app) }
    }

    // ── Storage ────────────────────────────────────────────────────────────────

    private fun readPerson(p: SharedPreferences): Person? {
        val name = p.getString(K_NAME, null)?.takeIf { it.isNotBlank() } ?: return null
        val person = Person(
            name, p.getInt(K_DAY, 0), p.getInt(K_MONTH, 0), p.getInt(K_YEAR, 0),
            birthTime = p.getString(K_TIME, null).orEmpty(), birthPlace = p.getString(K_PLACE, null).orEmpty(),
        )
        return person.takeIf { it.birthDate != null }
    }

    private suspend fun writeLocal(app: Context, person: Person, pending: Boolean) {
        prefs(app).edit()
            .putString(K_NAME, person.name)
            .putInt(K_DAY, person.day)
            .putInt(K_MONTH, person.month)
            .putInt(K_YEAR, person.year)
            .putString(K_TIME, person.birthTime)
            .putString(K_PLACE, person.birthPlace)
            .putBoolean(K_PENDING, pending)
            .apply()
        withContext(Dispatchers.Main) { _current.value = person }
    }

    /**
     * Forget the signed-in person's person, in memory too. Files are deleted by
     * AccountScopedData; this drops the loaded copy so the next account reloads its own.
     */
    fun signOut() {
        loaded = false
        _current.value = null
        _changesLeft.intValue = MAX_FREE_CHANGES
        _nextFreeChangeAt.value = null
        _credits.intValue = 0
    }

    private suspend fun clearLocal(app: Context) {
        prefs(app).edit()
            .remove(K_NAME).remove(K_DAY).remove(K_MONTH).remove(K_YEAR).remove(K_TIME).remove(K_PLACE)
            .remove(K_PENDING).remove(K_CHANGES_LEFT).remove(K_NEXT_FREE).remove(K_CREDITS)
            .remove(K_OWNER)
            .apply()
        withContext(Dispatchers.Main) {
            _current.value = null
            _changesLeft.intValue = MAX_FREE_CHANGES
            _nextFreeChangeAt.value = null
            _credits.intValue = 0
        }
    }

    private fun parsePerson(json: JSONObject?): Person? {
        if (json == null) return null
        val name = json.optString("name", "").trim().takeIf { it.isNotEmpty() } ?: return null
        val person = Person(
            name, json.optInt("day", 0), json.optInt("month", 0), json.optInt("year", 0),
            birthTime = json.optString("birthTime", "").trim(), birthPlace = json.optString("birthPlace", "").trim(),
        )
        return person.takeIf { it.birthDate != null }
    }

    private suspend fun applyCounters(app: Context, json: JSONObject) {
        val left = json.optInt("changesLeft", _changesLeft.intValue).coerceIn(0, MAX_FREE_CHANGES)
        val next = if (json.isNull("nextFreeChangeAt")) null
            else json.optLong("nextFreeChangeAt", 0L).takeIf { it > 0L }
        val credits = json.optInt("credits", _credits.intValue).coerceAtLeast(0)
        prefs(app).edit()
            .putInt(K_CHANGES_LEFT, left)
            .putLong(K_NEXT_FREE, next ?: 0L)
            .putInt(K_CREDITS, credits)
            .apply()
        withContext(Dispatchers.Main) {
            _changesLeft.intValue = left
            _nextFreeChangeAt.value = next
            _credits.intValue = credits
        }
    }

    private suspend fun applyServerState(app: Context, json: JSONObject, fallback: Person?) {
        applyCounters(app, json)
        val server = parsePerson(json.optJSONObject("partner"))
        // A server that does not yet keep a birth time and place sends the person back without
        // them; the ones just entered, for the same person, are kept rather than wiped.
        val person = server?.let { s ->
            val local = fallback ?: _current.value
            if (local != null && same(local, s) && s.birthTime.isBlank() && s.birthPlace.isBlank())
                s.copy(birthTime = local.birthTime, birthPlace = local.birthPlace) else s
        } ?: fallback
        if (person != null) writeLocal(app, person, pending = false)
    }

    /**
     * Moves a person saved by the old PartnerManager into this store, once, so current users
     * keep their person. Only a complete one (name, day, month and a real year) is moved.
     */
    private fun migrateLegacy(app: Context, p: SharedPreferences) {
        if (p.getBoolean(K_MIGRATED, false)) return
        if (p.getString(K_NAME, null).isNullOrBlank()) {
            val legacy = runCatching { PartnerManager.getPartner(app) }.getOrNull()
            val year = legacy?.birthYear?.trim()?.toIntOrNull()
            if (legacy != null && year != null) {
                val candidate = Person(cleanName(legacy.name), legacy.birthDay, legacy.birthMonth, year)
                if (validate(candidate.name, candidate.day, candidate.month, candidate.year) == null) {
                    p.edit()
                        .putString(K_NAME, candidate.name)
                        .putInt(K_DAY, candidate.day)
                        .putInt(K_MONTH, candidate.month)
                        .putInt(K_YEAR, candidate.year)
                        .putBoolean(K_PENDING, true)
                        .apply()
                }
            }
        }
        p.edit().putBoolean(K_MIGRATED, true).apply()
    }
}
