package com.orbitara.astrology.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.orbitara.astrology.data.reports.NatalFactsBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * The two streak mystery boxes.
 *
 * The device holds no key to either box. Whether a box opens, and the words inside it, are
 * decided by the server (`mysteryBoxService.js`): it counts the account's days of use on its
 * own clock, writes each box once from the reader's chart, and returns that same reading
 * every time after. The device only keeps a copy of an opened reading so it reads offline.
 */
enum class MysteryBoxKind(
    val wire: String,
    val day: Int,
    val label: String,
    val promise: String,
) {
    PERSONALITY(
        wire = "personality",
        day = 15,
        label = "The first box",
        promise = "Three things about who you are that your chart shows and you rarely say.",
    ),
    RELATIONSHIPS(
        wire = "relationships",
        day = 30,
        label = "The second box",
        promise = "How you love: what you need, the pattern you repeat, what makes you fall.",
    );

    companion object {
        fun forDay(day: Int): MysteryBoxKind? = entries.firstOrNull { it.day == day }
    }
}

data class MysteryBoxSecret(val heading: String, val text: String)

data class MysteryBoxReading(
    val title: String,
    val opening: String,
    val secrets: List<MysteryBoxSecret>,
    val closing: String?,
) {
    companion object {
        fun parse(json: JSONObject?): MysteryBoxReading? {
            if (json == null) return null
            val arr = json.optJSONArray("secrets") ?: return null
            val secrets = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val h = o.optString("heading").trim()
                val t = o.optString("text").trim()
                if (h.isEmpty() || t.isEmpty()) null else MysteryBoxSecret(h, t)
            }
            val opening = json.optString("opening").trim()
            if (secrets.isEmpty() || opening.isEmpty()) return null
            return MysteryBoxReading(
                title = json.optString("title").trim(),
                opening = opening,
                secrets = secrets,
                closing = json.optString("closing").trim().takeIf { it.isNotEmpty() && it != "null" },
            )
        }
    }
}

object MysteryBoxes {

    sealed class OpenResult {
        data class Opened(val reading: MysteryBoxReading) : OpenResult()
        data class Locked(val daysToGo: Int) : OpenResult()
        object Busy : OpenResult()
        object TryTomorrow : OpenResult()
        object NeedsChart : OpenResult()
        object Failed : OpenResult()
    }

    private fun owner(): String =
        FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it.isNotBlank() } ?: "signed_out"

    private fun file(context: Context, kind: MysteryBoxKind): File =
        File(File(context.filesDir, "mystery_boxes").apply { mkdirs() }, "${owner()}_${kind.wire}.json")

    /** The reading this account already opened, from the device. */
    fun cached(context: Context, kind: MysteryBoxKind): MysteryBoxReading? = runCatching {
        val f = file(context, kind)
        if (f.exists()) MysteryBoxReading.parse(JSONObject(f.readText())) else null
    }.getOrNull()

    private fun save(context: Context, kind: MysteryBoxKind, content: JSONObject) {
        runCatching { file(context, kind).writeText(content.toString()) }
    }

    /** Opened readings the server holds, copied to the device. Returns which boxes are ready. */
    suspend fun refresh(context: Context, currentStreak: Int): Map<MysteryBoxKind, BackendApiClient.MysteryBoxState>? {
        val states = BackendApiClient.mysteryBoxes(currentStreak) ?: return null
        return states.mapNotNull { s ->
            val kind = MysteryBoxKind.entries.firstOrNull { it.wire == s.id } ?: return@mapNotNull null
            if (s.opened && s.content != null) save(context, kind, s.content)
            kind to s
        }.toMap()
    }

    /**
     * Opens [kind]. A box opened before comes straight from the device; otherwise the server
     * is asked, with this reader's chart facts to write from.
     */
    suspend fun open(context: Context, kind: MysteryBoxKind, currentStreak: Int): OpenResult {
        cached(context, kind)?.let { return OpenResult.Opened(it) }

        val facts = withContext(Dispatchers.IO) {
            runCatching {
                val profile = UserManager.loadProfile(context) ?: return@runCatching null
                val chart = ChartCacheManager.getChart(context, profile)
                    ?: (getNatalChart(profile) as? NatalChartResult.Success)?.chart
                    ?: return@runCatching null
                NatalFactsBuilder.build(profile, chart.westernView(profile.birthDateOrNull()))
                    ?.toJson(profile)
            }.getOrNull()
        } ?: return OpenResult.NeedsChart

        return when (val r = BackendApiClient.openMysteryBox(kind.wire, currentStreak, facts)) {
            is BackendApiClient.MysteryBoxOpen.Opened -> {
                val reading = MysteryBoxReading.parse(r.content) ?: return OpenResult.Failed
                save(context, kind, r.content)
                OpenResult.Opened(reading)
            }
            is BackendApiClient.MysteryBoxOpen.Locked ->
                OpenResult.Locked((r.needed - r.activeDays).coerceAtLeast(1))
            BackendApiClient.MysteryBoxOpen.Busy -> OpenResult.Busy
            BackendApiClient.MysteryBoxOpen.TryTomorrow -> OpenResult.TryTomorrow
            BackendApiClient.MysteryBoxOpen.Failed -> OpenResult.Failed
        }
    }
}
