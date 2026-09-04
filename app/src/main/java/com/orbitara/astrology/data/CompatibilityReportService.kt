package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/**
 * All the data a compatibility report needs, resolved before rendering begins.
 *
 * This is the single bundle that the PDF renderer draws from. Nothing here is optional —
 * the service that builds it is responsible for falling back to pre-generated content
 * when the AI insight cannot be fetched, so the renderer never has to decide what to do
 * about a missing field.
 */
data class CompatibilityReportData(
    val userName: String,
    val partnerName: String,
    val userSign: String,
    val partnerSign: String,
    val userBirthDate: String,
    val partnerBirthDate: String,
    val reading: CompatibilityReading,
    val aiInsight: String,
    val facetProse: List<String>,
    val aspectNarrative: String,
    val elementStory: String,
    val closingBlessing: String,
    val holdOnto: String,
    val watchFor: String,
    val titleLine: String,
    val methodology: String,
    val generatedAt: Long,
)

/**
 * A saved report, serialisable to SharedPreferences.
 *
 * The full [CompatibilityReportData] is too large to serialise comfortably and contains
 * derived fields that can be recomputed. This holds only what the library card needs to
 * display and what the renderer needs to reproduce the PDF.
 */
data class SavedReport(
    val userName: String,
    val partnerName: String,
    val userSign: String,
    val partnerSign: String,
    val userBirthDate: String,
    val partnerBirthDate: String,
    val overall: Int,
    val verdict: String,
    val aspect: String,
    val aiInsight: String,
    val generatedAt: Long,
)

/**
 * Assembles a compatibility report from a [CompatibilityReading] and the poetry library.
 *
 * The service exists so the UI layer does not need to know about the poetry, the AI call,
 * or the persistence — it hands over a reading and a pair of names and gets back a
 * [CompatibilityReportData] ready to render.
 */
object CompatibilityReportService {

    private const val PREFS_NAME = "orbitara_compat_reports"
    private const val KEY_REPORTS = "saved_reports"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Assembles a report from the given inputs.
     *
     * The AI insight is optional — when it is blank (network failure, timeout), the report
     * falls back to the pre-generated aspect narrative, which is always available. The PDF
     * looks complete either way; the AI text is a bonus, not a dependency.
     */
    fun assemble(
        userName: String,
        partnerName: String,
        userSign: String,
        partnerSign: String,
        userBirthDate: String,
        partnerBirthDate: String,
        reading: CompatibilityReading,
        aiInsight: String,
    ): CompatibilityReportData {
        val elemA = zodiacSigns.firstOrNull { it.name == userSign }?.element ?: "Fire"
        val elemB = zodiacSigns.firstOrNull { it.name == partnerSign }?.element ?: "Fire"

        val facetProse = reading.facets.mapIndexed { index, facet ->
            CompatibilityPoetry.allFacets.getOrNull(index)?.forScore(facet.score) ?: ""
        }

        val advice = CompatibilityPoetry.holdAndWatch(reading.aspect, reading.overall)

        return CompatibilityReportData(
            userName = userName.ifBlank { "You" },
            partnerName = partnerName.ifBlank { "Them" },
            userSign = userSign,
            partnerSign = partnerSign,
            userBirthDate = userBirthDate,
            partnerBirthDate = partnerBirthDate,
            reading = reading,
            aiInsight = aiInsight.ifBlank {
                // Graceful fallback: the aspect narrative stands on its own when the
                // network is unavailable, so the report is never missing its centre.
                CompatibilityPoetry.aspectNarrative(reading.aspect)
            },
            facetProse = facetProse,
            aspectNarrative = CompatibilityPoetry.aspectNarrative(reading.aspect),
            elementStory = CompatibilityPoetry.elementStory(elemA, elemB),
            closingBlessing = CompatibilityPoetry.closingBlessing(reading.overall),
            holdOnto = advice.holdOnto,
            watchFor = advice.watchFor,
            titleLine = CompatibilityPoetry.titleLine(reading.overall),
            methodology = CompatibilityEngine.METHODOLOGY,
            generatedAt = System.currentTimeMillis(),
        )
    }

    /** Creates a rich sample report for previews and demonstrations. */
    fun sampleReport(): CompatibilityReportData {
        val sampleReading = CompatibilityEngine.read(
            userSign = "Scorpio",
            partnerSign = "Cancer",
            userDay = 4,
            userMonth = 11,
            partnerDay = 15,
            partnerMonth = 7,
        )
        return assemble(
            userName = "Aria",
            partnerName = "Julian",
            userSign = "Scorpio",
            partnerSign = "Cancer",
            userBirthDate = "4 Nov 1996",
            partnerBirthDate = "15 Jul 1994",
            reading = sampleReading,
            aiInsight = "The mutual gravitation here is deeply intuitive and emotionally resonant. You move together like tides responding to the same moon.",
        )
    }

    /**
     * Fetch the written body of the report.
     *
     * [full] `false` asks for the free opening chapter shown as the sample; `true` spends
     * one report entitlement. Re-requesting a report already paid for returns the stored
     * text and spends nothing, so the caller may call this every time the document opens.
     *
     * ## Why this does not go through the question path
     *
     * It used to call [CosmicOracleManager.generateResponseRaw], which posts to `/ask`.
     * That endpoint answers `403 Premium entitlement required` for an unmetered call from a
     * non-subscriber — which is the report's most common buyer, a free user who has just
     * paid $9.99. The failure was then swallowed by the `catch` below and the report
     * silently fell back to pre-generated poetry, so the one thing the money bought was the
     * one thing missing. `/ask` also caps output at the caller's tier (700 tokens for a
     * free account, roughly two of the six pages) and bills the call to the subscriber
     * model budget, so a Pro user buying a report degraded their own chat allowance.
     *
     * `/compatibility-report` is entitlement-aware, pinned to the OpenAI report model, and
     * outside the subscription ledger. See `compatibilityReportService.js`.
     */
    suspend fun fetchReportBody(
        userName: String,
        partnerName: String,
        userSign: String,
        partnerSign: String,
        partnerBirthDate: String,
        reading: CompatibilityReading,
        full: Boolean,
    ): BackendApiClient.ReportResult {
        val elemA = zodiacSigns.firstOrNull { it.name == userSign }?.element ?: "Fire"
        val elemB = zodiacSigns.firstOrNull { it.name == partnerSign }?.element ?: "Fire"

        // The house overlay is the one piece of genuine chart geometry available without a
        // birth time, so it is worth passing through rather than leaving the model with
        // only the two signs.
        val overlay = reading.synastryHighlights
            .firstOrNull { it.title.startsWith("House Overlay") }
            ?.description
            ?.substringAfter("your house of ", "")
            ?.trimEnd('.', ' ')
            .orEmpty()

        return BackendApiClient.generateCompatibilityReport(
            userName = userName,
            partnerName = partnerName,
            userSign = userSign,
            partnerSign = partnerSign,
            userElement = elemA,
            partnerElement = elemB,
            partnerBirthDate = partnerBirthDate,
            reading = reading,
            houseOverlay = overlay,
            full = full,
        )
    }

    /**
     * The paid report body, or an empty string.
     *
     * Kept as a thin wrapper over [fetchReportBody] for callers that only render text and
     * have nothing to do with a paywall. Anything that must react to an empty allowance
     * should call [fetchReportBody] and match on [BackendApiClient.ReportResult] instead —
     * collapsing all three outcomes to `""` here is what hid the 403 for so long.
     */
    suspend fun generateExtendedInsight(
        userName: String,
        partnerName: String,
        userSign: String,
        partnerSign: String,
        reading: CompatibilityReading,
        partnerBirthDate: String = "",
        full: Boolean = true,
    ): String {
        val result = fetchReportBody(
            userName = userName,
            partnerName = partnerName,
            userSign = userSign,
            partnerSign = partnerSign,
            partnerBirthDate = partnerBirthDate,
            reading = reading,
            full = full,
        )
        return (result as? BackendApiClient.ReportResult.Success)?.text.orEmpty()
    }

    // ── Library ──────────────────────────────────────────────────────────────

    /** Saves a report to the library. */
    fun saveReport(context: Context, data: CompatibilityReportData) {
        val saved = SavedReport(
            userName = data.userName,
            partnerName = data.partnerName,
            userSign = data.userSign,
            partnerSign = data.partnerSign,
            userBirthDate = data.userBirthDate,
            partnerBirthDate = data.partnerBirthDate,
            overall = data.reading.overall,
            verdict = data.reading.verdict,
            aspect = data.reading.aspect,
            aiInsight = data.aiInsight,
            generatedAt = data.generatedAt,
        )
        val existing = loadReports(context).toMutableList()
        // Replace if same partner exists, append if new.
        val idx = existing.indexOfFirst {
            it.partnerName.equals(saved.partnerName, ignoreCase = true) &&
                it.partnerSign == saved.partnerSign
        }
        if (idx >= 0) existing[idx] = saved else existing.add(0, saved)
        val array = JSONArray()
        for (report in existing) {
            val obj = JSONObject().apply {
                put("userName", report.userName)
                put("partnerName", report.partnerName)
                put("userSign", report.userSign)
                put("partnerSign", report.partnerSign)
                put("userBirthDate", report.userBirthDate)
                put("partnerBirthDate", report.partnerBirthDate)
                put("overall", report.overall)
                put("verdict", report.verdict)
                put("aspect", report.aspect)
                put("aiInsight", report.aiInsight)
                put("generatedAt", report.generatedAt)
            }
            array.put(obj)
        }
        prefs(context).edit()
            .putString(KEY_REPORTS, array.toString())
            .apply()
    }

    /** Loads all saved reports, newest first. */
    fun loadReports(context: Context): List<SavedReport> {
        val json = prefs(context).getString(KEY_REPORTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<SavedReport>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    SavedReport(
                        userName = obj.optString("userName", ""),
                        partnerName = obj.optString("partnerName", ""),
                        userSign = obj.optString("userSign", ""),
                        partnerSign = obj.optString("partnerSign", ""),
                        userBirthDate = obj.optString("userBirthDate", ""),
                        partnerBirthDate = obj.optString("partnerBirthDate", ""),
                        overall = obj.optInt("overall", 0),
                        verdict = obj.optString("verdict", ""),
                        aspect = obj.optString("aspect", ""),
                        aiInsight = obj.optString("aiInsight", ""),
                        generatedAt = obj.optLong("generatedAt", 0L),
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Whether any reports have been saved. */
    fun hasReports(context: Context): Boolean =
        prefs(context).getString(KEY_REPORTS, null)?.let { it != "[]" && it.isNotBlank() } == true
}
