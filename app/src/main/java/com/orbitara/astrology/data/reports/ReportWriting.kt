package com.orbitara.astrology.data.reports

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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

    private fun file(context: Context, kind: Kind, key: String): File =
        File(File(context.filesDir, "report_writing").apply { mkdirs() }, "${kind.wire}_$key.json")

    fun load(context: Context, kind: Kind, key: String): JSONObject? = runCatching {
        val f = file(context, kind, key)
        if (f.exists()) JSONObject(f.readText()) else null
    }.getOrNull()

    private fun revisionFile(context: Context, kind: Kind, key: String) = File(file(context, kind, key).path + ".revision")

    fun save(context: Context, kind: Kind, key: String, prose: JSONObject, revision: String? = null) {
        runCatching {
            val f = file(context, kind, key)
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(prose.toString())
            if (!tmp.renameTo(f)) { f.writeText(prose.toString()); tmp.delete() }
            val revisionFile = revisionFile(context, kind, key)
            if (revision != null) revisionFile.writeText(revision) else revisionFile.delete()
        }
    }

    /**
     * The writing for these facts: from the device if it was written before, otherwise from
     * the server (which checks the purchase, writes it once, and keeps it).
     */
    suspend fun fetch(context: Context, kind: Kind, facts: JSONObject): Result {
        val online = runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        }.getOrDefault(false)
        return fetchWithStore(context, kind, facts, online,
            cachedRequest = { revision -> com.orbitara.astrology.data.BackendApiClient.cachedReport(kind.wire, facts, revision) },
            writeRequest = { com.orbitara.astrology.data.BackendApiClient.writeReport(kind.wire, facts) })
    }

    /** Cached refresh never invokes generation. Offline opens continue to use the local file. */
    internal suspend fun fetchWithStore(
        context: Context, kind: Kind, facts: JSONObject, online: Boolean,
        cachedRequest: suspend (String?) -> Result.Written?, writeRequest: suspend () -> Result,
    ): Result {
        val key = keyFor(kind, facts)
        load(context, kind, key)?.let { local ->
            val revision = runCatching { revisionFile(context, kind, key).readText() }.getOrNull()
            val refreshed = if (online) cachedRequest(revision) else null
            if (refreshed != null) {
                save(context, kind, key, refreshed.prose, refreshed.revision)
                return refreshed
            }
            return Result.Written(local, cached = true, revision = revision)
        }
        val result = writeRequest()
        if (result is Result.Written) save(context, kind, key, result.prose, result.revision)
        return result
    }

    /** Whether the server already considers this report paid for. Never charges. */
    suspend fun isUnlockedOnServer(kind: Kind, facts: JSONObject): Boolean? =
        com.orbitara.astrology.data.BackendApiClient.reportStatus(kind.wire, facts)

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
    )
}
