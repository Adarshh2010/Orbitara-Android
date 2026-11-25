package com.orbitara.astrology.data.reports

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.BackendApiClient
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * The writing for a paid report: parsing what /report-writing returns, and keeping it on the
 * device so a report that was written once re-renders instantly and offline, forever.
 *
 * Every parser here is forgiving by design. A field the model left out becomes "" or an empty
 * list, and the document builders fall back to their own text for exactly that field, so a
 * single missing sentence never costs the reader a page.
 */
object ReportWriting {

    enum class Kind(val wire: String) { YEAR_2027("year2027"), COMPATIBILITY("compatibility"), NATAL("natal") }

    sealed class Result {
        data class Written(val prose: JSONObject, val cached: Boolean, val revision: String? = null) : Result()
        /** Not paid for (or no allowance left). The server's word is final. */
        object NotEntitled : Result()
        /** Network or model trouble. Safe to retry; nothing was charged twice. */
        object Unavailable : Result()
    }

    // ── Local store ──────────────────────────────────────────────────────────

    /** A stable key for a set of facts, so the same report maps to the same file. */
    fun keyFor(kind: Kind, facts: JSONObject): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((kind.wire + "|v1|" + facts.toString()).toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    internal class Session(val owner: String, val isCurrent: () -> Boolean)

    internal fun session(): Session? {
        val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid ?: return null
        val epoch = AccountScopedData.epoch.intValue
        return Session(owner) {
            AccountScopedData.epoch.intValue == epoch && AuthManager.getCurrentUser()?.uid == owner
        }
    }

    private val storageLock = Any()
    private const val MAX_SAVED_BYTES = 1_048_576L

    private fun file(context: Context, kind: Kind, key: String, session: Session): File {
        val ownerKey = MessageDigest.getInstance("SHA-256").digest(session.owner.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(File(context.filesDir, "report_writing/$ownerKey"), "${kind.wire}_$key.json")
    }

    internal fun load(context: Context, kind: Kind, key: String, session: Session): Result.Written? =
        synchronized(storageLock) {
            if (!session.isCurrent()) return@synchronized null
            runCatching {
                val f = file(context, kind, key, session)
                if (f.length() !in 1..MAX_SAVED_BYTES) return@runCatching null
                val json = JSONObject(f.readText())
                if (json.optString("owner") != session.owner) return@runCatching null
                val prose = json.optJSONObject("prose") ?: return@runCatching null
                if (!session.isCurrent() || prose.length() == 0) return@runCatching null
                Result.Written(prose, cached = true, revision = json.optString("revision").takeIf { it.isNotBlank() })
            }.getOrNull()
        }

    internal fun save(context: Context, kind: Kind, key: String, written: Result.Written, session: Session) =
        synchronized(storageLock) {
            if (!session.isCurrent()) return@synchronized
            runCatching {
                val bytes = JSONObject().put("owner", session.owner).put("prose", written.prose)
                    .put("revision", written.revision).toString().toByteArray(Charsets.UTF_8)
                require(bytes.size <= MAX_SAVED_BYTES)
                val f = file(context, kind, key, session)
                val folder = checkNotNull(f.parentFile)
                check(folder.isDirectory || folder.mkdirs())
                val temp = File.createTempFile("report-", ".tmp", folder)
                try {
                    temp.writeBytes(bytes)
                    if (session.isCurrent()) check(temp.renameTo(f))
                } finally {
                    temp.delete()
                }
            }
            Unit
        }

    internal fun clear(context: Context) {
        synchronized(storageLock) { File(context.filesDir, "report_writing").deleteRecursively() }
    }

    /** Reopens a confirmed copy offline, or asks the server for this account’s report. */
    suspend fun fetch(context: Context, kind: Kind, facts: JSONObject): Result {
        val session = session() ?: return Result.NotEntitled
        return fetch(context, kind, facts, session)
    }

    internal suspend fun fetch(context: Context, kind: Kind, facts: JSONObject, session: Session): Result {
        val online = runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        }.getOrDefault(false)
        return fetchWithStore(context, kind, facts, session, online,
            cachedRequest = { revision -> BackendApiClient.cachedReport(kind.wire, facts, revision, session) },
            writeRequest = { BackendApiClient.writeReport(kind.wire, facts, session) })
    }

    /** An online refresh of a saved edition uses the read-only route. */
    internal suspend fun fetchWithStore(
        context: Context, kind: Kind, facts: JSONObject, session: Session, online: Boolean,
        cachedRequest: suspend (String?) -> Result.Written?, writeRequest: suspend () -> Result,
    ): Result {
        if (!session.isCurrent()) return Result.Unavailable
        val key = keyFor(kind, facts)
        val local = load(context, kind, key, session)
        val result = if (local != null) {
            if (online) cachedRequest(local.revision) ?: local else local
        } else writeRequest()
        currentCoroutineContext().ensureActive()
        if (!session.isCurrent()) return Result.Unavailable
        if (result is Result.Written && result !== local) save(context, kind, key, result, session)
        return result
    }

    /** Whether the server already considers this report paid for. */
    suspend fun isUnlockedOnServer(kind: Kind, facts: JSONObject): Boolean? =
        session()?.let { isUnlockedOnServer(kind, facts, it) }

    internal suspend fun isUnlockedOnServer(kind: Kind, facts: JSONObject, session: Session): Boolean? =
        BackendApiClient.reportStatus(kind.wire, facts, session)

    // ── Parsing ──────────────────────────────────────────────────────────────

    /**
     * A field as text. Android's `optString` turns a JSON null into the four letters "null",
     * which then reached the page and made the report validator refuse to write the PDF
     * ("placeholder text"), so a null or a literal "null" is treated as absent.
     */
    private fun JSONObject.s(name: String): String =
        if (isNull(name)) "" else clean(optString(name, ""))

    private fun clean(raw: String): String {
        val t = raw.trim()
        return if (t.equals("null", ignoreCase = true) || t.equals("undefined", ignoreCase = true)) "" else t
    }

    private fun JSONObject.list(name: String): List<String> {
        val a = optJSONArray(name) ?: return emptyList()
        return (0 until a.length()).mapNotNull { i -> (if (a.isNull(i)) "" else clean(a.optString(i, ""))).takeIf { it.isNotEmpty() } }
    }

    private fun JSONObject.paragraphs(name: String): List<String> {
        optJSONArray(name)?.let { a ->
            return (0 until a.length()).mapNotNull { (if (a.isNull(it)) "" else clean(a.optString(it, ""))).takeIf { t -> t.isNotEmpty() } }
        }
        return s(name).split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun JSONObject.titled(name: String): List<TitledText> {
        val a: JSONArray = optJSONArray(name) ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val title = o.s("title")
            val body = o.s("body").ifEmpty { o.s("why") }
            if (title.isEmpty() && body.isEmpty()) null else TitledText(title, body)
        }
    }

    private fun JSONObject.area(name: String): AreaProse {
        val o = optJSONObject(name) ?: return AreaProse("", emptyList())
        return AreaProse(o.s("body"), o.list("moves"))
    }

    private fun JSONObject.chapter(name: String): ChapterProse {
        val o = optJSONObject(name) ?: return ChapterProse("", "", emptyList())
        return ChapterProse(o.s("title"), o.s("body"), o.list("extras"))
    }

    fun parseYear(json: JSONObject): YearProse {
        val monthsArr = json.optJSONArray("months") ?: JSONArray()
        val byMonth = mutableMapOf<Int, YearMonthProse>()
        for (i in 0 until monthsArr.length()) {
            val o = monthsArr.optJSONObject(i) ?: continue
            val m = o.optInt("month", i + 1)
            if (m !in 1..12) continue
            byMonth[m] = YearMonthProse(
                month = m,
                title = o.s("title"),
                feel = o.s("feel"),
                love = o.s("love"),
                work = o.s("work"),
                money = o.s("money"),
                wellbeing = o.s("wellbeing"),
                bestDaysNote = o.s("bestDaysNote"),
                careDaysNote = o.s("careDaysNote"),
                doThis = o.s("doThis"),
                line = o.s("line"),
            )
        }
        return YearProse(
            openingTitle = json.s("openingTitle"),
            opening = json.paragraphs("opening"),
            themes = json.titled("themes"),
            months = (1..12).map { m -> byMonth[m] ?: YearMonthProse(m, "", "", "", "", "", "", "", "", "", "") },
            love = json.area("love"),
            work = json.area("work"),
            money = json.area("money"),
            growth = json.area("growth"),
            priorities = json.titled("priorities"),
            letter = json.s("letter"),
        )
    }

    fun parseCompatibility(json: JSONObject): CompatProse = CompatProse(
        openingTitle = json.s("openingTitle"),
        opening = json.paragraphs("opening"),
        attraction = json.chapter("attraction"),
        feelings = json.chapter("feelings"),
        talking = json.chapter("talking"),
        love = json.chapter("love"),
        friction = json.chapter("friction"),
        longRun = json.chapter("longRun"),
        together = json.chapter("together"),
        questions = json.list("questions"),
        letter = json.s("letter"),
        intimacy = json.chapter("intimacy").takeIf { it.body.isNotBlank() },
    )
}
