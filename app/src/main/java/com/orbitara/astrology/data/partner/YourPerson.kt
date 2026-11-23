package com.orbitara.astrology.data.partner

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.orbitara.astrology.data.AskDraftHandoff
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.BackupSessionFence
import com.orbitara.astrology.data.BackendApiClient
import com.orbitara.astrology.data.PartnerCallResult
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.WesternCharts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
        val firstName: String get() = name.substringBefore(' ')
        val askQuestion: String
            get() = "What stands out in my relationship with $firstName right now? Where could we understand each other better?"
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
    private const val K_GUEST = "saved_as_guest"
    private const val LOCAL_OWNER = "local"
    private const val SESSION_CHANGED = "Your account changed. Reopen this page to continue."

    enum class Lookup { CHECKING, READY, UNAVAILABLE }

    private data class Account(val owner: String, val guest: Boolean) {
        val key: String get() = if (guest) "guest:$owner" else "member:$owner"
    }

    private data class Record(
        val account: Account,
        val person: Person? = null,
        val pending: Boolean = false,
        val changesLeft: Int = MAX_FREE_CHANGES,
        val nextFreeChangeAt: Long? = null,
        val credits: Int = 0,
        val lookup: Lookup = Lookup.CHECKING,
    )

    private data class Sync(
        val account: Account,
        val ticket: BackupSessionFence.Ticket,
        val epoch: Int,
        val mutex: Mutex,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionFence = BackupSessionFence()
    private var syncMutex = Mutex()
    private val record = mutableStateOf<Record?>(null)

    @Volatile private var signingOutOwner: String? = null

    private val _editorOpen = mutableStateOf(false)
    val editorOpen: State<Boolean> get() = _editorOpen
    private val _editorReason = mutableStateOf("")
    val editorReason: State<String> get() = _editorReason

    val current = observe { it?.person }
    val changesLeft = observe { it?.changesLeft ?: MAX_FREE_CHANGES }
    val nextFreeChangeAt = observe { it?.nextFreeChangeAt }
    val credits = observe { it?.credits ?: 0 }
    val lookup = observe { it?.lookup ?: Lookup.CHECKING }
    val canChangeNow: Boolean get() = changesLeft.value > 0 || credits.value > 0

    private fun <T> observe(read: (Record?) -> T): State<T> = object : State<T> {
        override val value: T
            get() {
                // Read the epoch as well as the record so observers recompose on account cleanup.
                val epoch = AccountScopedData.epoch.intValue
                val cached = record.value
                val account = currentAccount()
                return read(cached?.takeIf {
                    it.account == account && account.owner != signingOutOwner && epoch == AccountScopedData.epoch.intValue
                })
            }
    }

    private fun currentAccount(): Account {
        val user = runCatching { AuthManager.getCurrentUser() }.getOrNull()
        return Account(user?.uid ?: LOCAL_OWNER, guest = user?.isAnonymous != false)
    }

    @Synchronized private fun capture(): Sync? {
        val account = currentAccount()
        if (account.owner == signingOutOwner) return null
        return Sync(account, checkNotNull(sessionFence.capture(account.key)), AccountScopedData.epoch.intValue, syncMutex)
    }

    private fun isCurrent(sync: Sync): Boolean =
        sync.epoch == AccountScopedData.epoch.intValue && sync.account.owner != signingOutOwner &&
            sessionFence.isCurrent(sync.ticket, currentAccount().key)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Load only the current account's cached record, then refresh it in the background. */
    fun load(context: Context) {
        val app = context.applicationContext
        val sync = capture() ?: return
        val started = synchronized(this) {
            val cached = record.value
            isCurrent(sync) && cached?.account != sync.account && loadRecord(app, sync) != null
        }
        if (started && !sync.account.guest) scope.launch { refresh(app, sync) }
    }

    /** Opens the full-screen "Your person" page over any tab. `reason` e.g. "love". */
    fun openEditor(reason: String = "") {
        _editorReason.value = reason
        _editorOpen.value = true
    }

    fun closeEditor() {
        _editorOpen.value = false
    }

    fun prepareAskDraft(person: Person): Boolean {
        val sync = capture()?.takeUnless { it.account.guest } ?: return false
        if (current.value != person || !isCurrent(sync)) return false
        val owner = sync.account.owner
        SubscriptionManager.autoSubmitQuestion.value = ""
        SubscriptionManager.autoCategory.value = ""
        SubscriptionManager.prefillQuestion.value = ""
        AskDraftHandoff.offer(owner, person.askQuestion, topic = "Love")
        return true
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

    internal fun editorSession(): BackupSessionFence.Ticket? = capture()?.ticket

    /** Save an explicit edit with the account and original editor record still in place. */
    internal suspend fun save(
        context: Context,
        person: Person,
        expectedPerson: Person?,
        expectedSession: BackupSessionFence.Ticket?,
    ): SaveResult {
        val app = context.applicationContext
        validate(person.name, person.day, person.month, person.year)?.let { return SaveResult.Failed(it) }
        val sync = capture()?.takeIf { it.ticket == expectedSession } ?: return SaveResult.Failed(SESSION_CHANGED)
        val clean = person.copy(name = cleanName(person.name))
        return sync.mutex.withLock {
            val previous = loadRecord(app, sync) ?: return@withLock SaveResult.Failed(SESSION_CHANGED)
            if (previous.person != expectedPerson) {
                return@withLock SaveResult.Failed("Your saved person changed. Open their details again before saving.")
            }
            val reply = if (sync.account.guest) PartnerCallResult.Unavailable else request(sync, clean)
            if (!isCurrent(sync)) return@withLock SaveResult.Failed(SESSION_CHANGED)
            when (reply) {
                is PartnerCallResult.Ok -> {
                    val saved = serverRecord(reply.json, previous, clean)?.takeIf { it.person != null }
                        ?: return@withLock SaveResult.Failed("Couldn't confirm the saved details. Try loading your person again.")
                    if (commit(app, sync, saved)) SaveResult.Saved else SaveResult.Failed(SESSION_CHANGED)
                }
                is PartnerCallResult.LimitReached -> {
                    reply.json?.let { serverRecord(it, previous) }?.let { commit(app, sync, it) }
                    if (!isCurrent(sync)) SaveResult.Failed(SESSION_CHANGED)
                    else SaveResult.LimitReached(nextFreeChangeAt.value)
                }
                is PartnerCallResult.Rejected -> SaveResult.Failed(
                    if (reply.code == 400) "Please check their name and date of birth."
                    else "Please sign in again to save your person."
                )
                PartnerCallResult.Unavailable -> {
                    if (previous.person != null && !previous.pending) {
                        SaveResult.Failed("We couldn't reach Orbitara, so the saved details haven't changed. Try again when you're online.")
                    } else if (commit(app, sync, previous.copy(person = clean, pending = true))) {
                        SaveResult.Saved
                    } else SaveResult.Failed(SESSION_CHANGED)
                }
            }
        }
    }

    suspend fun refresh(context: Context) {
        val sync = capture() ?: return
        if (!sync.account.guest) refresh(context.applicationContext, sync)
    }

    private suspend fun refresh(app: Context, sync: Sync) {
        sync.mutex.withLock {
            val previous = loadRecord(app, sync) ?: return@withLock
            val checked = (request(sync) as? PartnerCallResult.Ok)?.let { serverRecord(it.json, previous) }
            if (checked == null) {
                synchronized(this) {
                    if (isCurrent(sync) && previous.lookup != Lookup.READY) {
                        record.value = previous.copy(lookup = Lookup.UNAVAILABLE)
                    }
                }
                return@withLock
            }
            if (checked.person == null && previous.person == null) {
                // An empty account does not replace a disk record it has never owned.
                synchronized(this) { if (isCurrent(sync)) record.value = checked }
                return@withLock
            }
            if (checked.person != null || !previous.pending) {
                commit(app, sync, checked)
                return@withLock
            }

            // The server atomically keeps any person saved by another device since the GET.
            val local = previous.person ?: return@withLock
            val restored = request(sync, local, restoreOnly = true) as? PartnerCallResult.Ok
            val confirmed = restored?.let { serverRecord(it.json, previous) }?.takeIf { it.person != null }
            if (confirmed != null) commit(app, sync, confirmed)
            else commit(app, sync, checked.copy(person = local, pending = true))
        }
    }

    private suspend fun request(sync: Sync, person: Person? = null, restoreOnly: Boolean = false): PartnerCallResult =
        BackendApiClient.requestPartner(
            owner = sync.account.owner,
            stillCurrent = { isCurrent(sync) },
            details = person?.let {
                JSONObject().put("name", it.name).put("day", it.day).put("month", it.month).put("year", it.year)
                    .put("birthTime", it.birthTime).put("birthPlace", it.birthPlace)
            },
            restoreOnly = restoreOnly,
        )

    /** For the partner-change purchase: re-read credits once the server has reconciled. */
    fun refreshAsync(context: Context) {
        val app = context.applicationContext
        val sync = capture()?.takeUnless { it.account.guest } ?: return
        scope.launch { refresh(app, sync) }
    }

    /** Close before clearing disk so an in-flight response cannot recreate the record. */
    @Synchronized fun signOut(context: Context) {
        signingOutOwner = currentAccount().owner.takeUnless { it == LOCAL_OWNER }
        sessionFence.invalidate()
        syncMutex = Mutex()
        closeEditor()
        record.value = null
        prefs(context).edit().clear().commit()
    }

    @Synchronized fun accountAuthenticated(owner: String) {
        val account = Account(owner, guest = false)
        if (currentAccount() != account) return
        sessionFence.invalidate()
        syncMutex = Mutex()
        signingOutOwner = null
        if (record.value?.account != account) {
            record.value = null
            closeEditor()
        }
    }

    /** The signup screen has verified a new account or a link of its own anonymous session. */
    @Synchronized fun claimGuestForSignup(context: Context, guestUid: String?, owner: String) {
        if (currentAccount() != Account(owner, guest = false)) return
        val p = prefs(context)
        if (!p.getBoolean(K_GUEST, false) || !p.getBoolean(K_PENDING, false) ||
            p.getString(K_OWNER, null) != (guestUid ?: LOCAL_OWNER)
        ) return
        val person = readPerson(p) ?: return
        sessionFence.invalidate()
        syncMutex = Mutex()
        val sync = capture() ?: return
        if (commit(context, sync, Record(sync.account, person = person, pending = true))) {
            scope.launch { refresh(context.applicationContext, sync) }
        }
    }

    @Synchronized private fun loadRecord(app: Context, sync: Sync): Record? {
        if (!isCurrent(sync)) return null
        record.value?.takeIf { it.account == sync.account }?.let { return it }
        val p = prefs(app)
        val owner = p.getString(K_OWNER, null)
        val belongs = owner == sync.account.owner
        val guestDraft = sync.account.guest && (
            owner == null || (owner == LOCAL_OWNER && p.getBoolean(K_GUEST, false))
        )
        val loaded = if (belongs || guestDraft) {
            val cached = readPerson(p)
            val legacy = if (sync.account.guest && owner == null && cached == null &&
                !p.contains(K_NAME) && !p.getBoolean(K_MIGRATED, false)
            ) readLegacy(app) else null
            Record(
                sync.account,
                person = cached ?: legacy,
                pending = legacy != null || (cached != null && p.getBoolean(K_PENDING, false)),
                changesLeft = p.getInt(K_CHANGES_LEFT, MAX_FREE_CHANGES).coerceIn(0, MAX_FREE_CHANGES),
                nextFreeChangeAt = p.getLong(K_NEXT_FREE, 0L).takeIf { it > 0 },
                credits = p.getInt(K_CREDITS, 0).coerceAtLeast(0),
            )
        } else Record(sync.account)
        if (sync.account.guest && guestDraft && loaded.person != null) commit(app, sync, loaded.copy(pending = true))
        else record.value = loaded
        return record.value
    }

    @Synchronized private fun commit(app: Context, sync: Sync, value: Record): Boolean {
        if (!isCurrent(sync)) return false
        val editor = prefs(app).edit()
            .putString(K_OWNER, value.account.owner)
            .putBoolean(K_GUEST, value.account.guest)
            .putBoolean(K_MIGRATED, true)
            .putBoolean(K_PENDING, value.pending)
            .putInt(K_CHANGES_LEFT, value.changesLeft)
            .putLong(K_NEXT_FREE, value.nextFreeChangeAt ?: 0L)
            .putInt(K_CREDITS, value.credits)
        val person = value.person
        if (person == null) {
            editor.remove(K_NAME).remove(K_DAY).remove(K_MONTH).remove(K_YEAR).remove(K_TIME).remove(K_PLACE)
        } else {
            editor.putString(K_NAME, person.name)
                .putInt(K_DAY, person.day).putInt(K_MONTH, person.month).putInt(K_YEAR, person.year)
                .putString(K_TIME, person.birthTime).putString(K_PLACE, person.birthPlace)
        }
        editor.apply()
        record.value = value
        return true
    }

    private fun readPerson(p: SharedPreferences): Person? {
        val name = p.getString(K_NAME, null) ?: return null
        val person = Person(
            cleanName(name), p.getInt(K_DAY, 0), p.getInt(K_MONTH, 0), p.getInt(K_YEAR, 0),
            p.getString(K_TIME, null).orEmpty(), p.getString(K_PLACE, null).orEmpty(),
        )
        return person.takeIf { validate(it.name, it.day, it.month, it.year) == null }
    }

    private fun readLegacy(app: Context): Person? {
        val legacy = runCatching { PartnerManager.getPartner(app) }.getOrNull() ?: return null
        val year = legacy.birthYear.trim().toIntOrNull() ?: return null
        val candidate = Person(cleanName(legacy.name), legacy.birthDay, legacy.birthMonth, year)
        return candidate.takeIf { validate(it.name, it.day, it.month, it.year) == null }
    }

    private fun serverRecord(json: JSONObject, base: Record, entered: Person? = base.person): Record? {
        val person = when (val raw = json.opt("partner")) {
            JSONObject.NULL -> null
            is JSONObject -> {
                val name = (raw.opt("name") as? String)?.let(::cleanName) ?: return null
                val day = raw.opt("day") as? Int ?: return null
                val month = raw.opt("month") as? Int ?: return null
                val year = raw.opt("year") as? Int ?: return null
                if (validate(name, day, month, year) != null) return null
                val saved = Person(name, day, month, year)
                val local = entered?.takeIf { same(it, saved) }
                saved.copy(
                    birthTime = (raw.opt("birthTime") as? String)?.trim() ?: local?.birthTime.orEmpty(),
                    birthPlace = (raw.opt("birthPlace") as? String)?.trim() ?: local?.birthPlace.orEmpty(),
                )
            }
            else -> return null
        }
        val next = when {
            !json.has("nextFreeChangeAt") -> base.nextFreeChangeAt
            else -> json.optLong("nextFreeChangeAt", 0L).takeIf { it > 0L }
        }
        return base.copy(
            person = person,
            pending = false,
            changesLeft = json.optInt("changesLeft", base.changesLeft).coerceIn(0, MAX_FREE_CHANGES),
            nextFreeChangeAt = next,
            credits = json.optInt("credits", base.credits).coerceAtLeast(0),
            lookup = Lookup.READY,
        )
    }
}
