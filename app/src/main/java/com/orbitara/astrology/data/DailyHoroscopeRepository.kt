package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.CosmicOracleManager.DailyHoroscopeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/**
 * The daily reading, in two layers: a shared one and a free one.
 *
 * WHAT CHANGED AND WHY
 *
 * This used to be [CosmicOracleManager].generateDailyHoroscope: for every user, every day,
 * one Prokerala daily-horoscope call, one current-sky call for the ring scores, one live-
 * transits call for the prompt, and one AI completion. Four upstream calls per daily active
 * user to produce a sun-sign horoscope, which has exactly twelve possible values a day.
 *
 * It also made those twelve values inconsistent. Two Taurus users comparing phones saw
 * different predictions for the same day, because each phone had generated its own — which
 * reads as invented, and was.
 *
 * The reading is now generated twelve times a day, server-side, and shared. See
 * backend/functions/dailyHoroscope.js. Upstream cost is flat in the number of users.
 *
 * THE TWO LAYERS
 *
 * 1. Shared text and category bars, fetched from the backend, cached here under sign+date.
 *    Identical for every user of the sign, which is the honest thing for a sun-sign reading
 *    to be, and is what every publisher of one already does.
 *
 * 2. [personalNote] — the reader's actual Vimshottari period, computed on the device from the
 *    already-cached natal chart. This is the layer that was worth keeping personal, and it
 *    costs nothing: [VimshottariDasha] is pure arithmetic and [ChartCacheManager] is a
 *    SharedPreferences read. No network, no model, no credits.
 *
 * The note is deliberately factual rather than interpretive. Naming the period the reader is
 * actually in is something a newspaper column cannot do; inventing a sentence about what a
 * Saturn mahadasha "means" without a model would be canned copy dressed as a reading, which
 * is the thing this codebase refuses to do elsewhere and should not start doing here.
 */
object DailyHoroscopeRepository {

    /** Date format the backend expects, and the same key the local cache uses. */
    private val DATE_KEY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun dateKeyOf(date: LocalDate): String = date.format(DATE_KEY)

    /**
     * Today's reading for [userProfile]'s sign, or null if it could not be obtained.
     *
     * Null means "no reading right now" — the backend answers 503 while a sign is still being
     * generated, and the device may simply be offline. Callers must render an unavailable state
     * instead of substituting pre-written astrology that looks like today's computed reading.
     */
    suspend fun reading(
        context: Context,
        userProfile: UserProfile,
        date: LocalDate = LocalDate.now(),
    ): DailyHoroscopeResult? {
        val sign = userProfile.zodiacSign?.name ?: return null
        val dateKey = dateKeyOf(date)

        cached(context, sign, dateKey)?.let { return it }

        val fetched = fetch(sign, dateKey)
            ?: generateDirectDailyHoroscope(context, userProfile, date)
            ?: PreGeneratedContent.dailyHoroscope(userProfile, date)

        val withNote = fetched.copy(personalNote = personalNote(context, userProfile, date))
        if (!withNote.isGeneralGuidance) {
            UserManager.saveDailyHoroscope(context, sign, dateKey, withNote)
        }
        return withLocalScoreFallback(withNote, sign)
    }

    /**
     * The locally cached reading for a sign and date, if there is one.
     *
     * Separate from [reading] so the home screen can decide whether the reveal card starts
     * open without touching the network — the common case, every open after the first each
     * day, and the reason this migration removes traffic rather than moving it.
     */
    fun cached(context: Context, signName: String, dateKey: String): DailyHoroscopeResult? =
        UserManager.getDailyHoroscope(context, signName, dateKey)
            ?.let { withLocalScoreFallback(it, signName) }

    private suspend fun fetch(signName: String, dateKey: String): DailyHoroscopeResult? =
        withContext(Dispatchers.IO) {
            val json = BackendApiClient.fetchSharedHoroscope(signName, dateKey)
                ?: return@withContext null
            parsePayload(json.toString())
        }

    private suspend fun generateDirectDailyHoroscope(
        context: Context,
        userProfile: UserProfile,
        date: LocalDate
    ): DailyHoroscopeResult? = withContext(Dispatchers.IO) {
        val sign = userProfile.zodiacSign?.name ?: return@withContext null
        val transits = AstrologyApiClient.getLiveTransitsSummary(userProfile)
        
        // Ground in user's real natal placements & current Vimshottari period
        val chart = runCatching { ChartCacheManager.getChart(context, userProfile) }.getOrNull()
        val moonSign = chart?.moonSign?.takeIf { it.isNotBlank() } ?: sign
        val ascendant = chart?.ascendant?.takeIf { it.isNotBlank() } ?: "Ascendant aligning"
        val dashaContext = personalNote(context, userProfile, date).ifBlank { "Active planetary transit cycle" }

        val selectedLang = UserManager.getSelectedLanguage(context)

        val prompt = """
            You are a senior, highly experienced Vedic and Western astrologer writing a practical, specific daily horoscope for $date. Write the way a practising astrologer speaks to a client of many years: plainly, concretely, and about today rather than about the cosmos.
            User Profile: Name: ${userProfile.name}, Sun Sign: $sign, Moon Sign: $moonSign, Ascendant: $ascendant, Core Focus: ${userProfile.coreFocus}, Profession: ${userProfile.professionalStatus}
            Active Vedic Timeline (Dasha): $dashaContext
            Active Planetary Transits: $transits
            Selected App Language: $selectedLang
            
            CRITICAL WRITING RULES:
            1. REAL, PRACTICAL PREDICTIONS: No cosmic poetry, no philosophical essays, no lines that would read the same for any other sign. Name things that could actually happen today across Career, Relationships, Finances and Health.
            2. MULTILINGUAL OUTPUT: Generate the entire reading ("text", "why", "todo", "mood", "focus", "luckyColor") in natural, authentic, fluent $selectedLang (e.g. if Hindi, write in pure Devanagari script).
            3. STRUCTURE OF THE READING ("text"):
               - Morning / Professional Life: Specific predictions on meetings, tasks, superiors, or business decisions.
               - Afternoon / Personal & Love: Interaction with partner, spouse, or family members.
               - Evening / Finances & Mindset: Spending warnings, pending dues, or relaxation.
            4. DAILY REMEDY / UPAY ("todo"): Provide ONE tangible, authentic astrological remedy or daily action (e.g. offering water to the Sun, wearing a specific color, chanting a mantra, or practical spending discipline).
            5. VOICE: Direct, warm, authoritative, and deeply personal ("You will notice...", "Today brings favorable results for...", "Be mindful of...").
            6. FORMAT: Return strictly a raw JSON object with NO markdown formatting, NO backticks, NO emojis, and NO conversational preamble.
            
            Schema:
            {
              "text": "Detailed, highly authentic 4-5 sentence daily prediction covering Career, Personal Relationships, Money, and Energy flow.",
              "why": "Astrological explanation connecting today's planetary transits (e.g. Moon transit, Jupiter aspect, Saturn's placement) to these daily events.",
              "todo": "Specific Daily Remedy (Upay): Actionable ritual, mantra, or practical precaution for today.",
              "mood": "2-3 word auspicious status (e.g., 'Favorable Breakthrough', 'Balanced Growth', 'Strategic Focus')",
              "luckyColor": "Favorable color (e.g., 'Radiant Gold', 'Sage Green', 'Warm Saffron', 'Pearl White')",
              "luckyNumber": 7,
              "focus": "Core domain of the day (e.g., 'Career Advancement', 'Financial Clarity', 'Family Harmony')",
              "ringScores": {
                "love": 0.82,
                "mind": 0.78,
                "career": 0.85
              },
              "scores": {
                "relationship": 0.82,
                "mind": 0.78,
                "career": 0.85,
                "finances": 0.80,
                "health": 0.84,
                "family": 0.79
              }
            }
        """.trimIndent()

        val raw = BackendApiClient.fallbackToDirectGemini(prompt, AstrologerPersona.IDENTITY_AND_SAFETY)
            ?: return@withContext null

        val jsonClean = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        parsePayload(jsonClean)
    }

    internal fun parsePayload(json: String): DailyHoroscopeResult? {
        val payload = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull()
            ?: return null
        val text = payload["text"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: return null

        // `?.toMap()`, not `.toMap()`: mapNotNull on a nullable receiver yields a nullable list,
        // and calling toMap() straight off it does not compile.
        //
        // The value is read through `as? JsonPrimitive` rather than `.jsonPrimitive` because the
        // latter *throws* when the element is an object or array. This map comes off the wire, so
        // one unexpected nested value would take out the whole horoscope parse — and the caller
        // treats null as "no reading today", meaning a single odd field would blank the screen
        // instead of dropping one bar.
        val categoryScores = payload["scores"]
            ?.let { runCatching { it.jsonObject }.getOrNull() }
            ?.mapNotNull { (key, value) ->
                (value as? JsonPrimitive)?.floatOrNull?.let { key to it }
            }
            ?.toMap()
            ?: emptyMap()

        // The rings need a number to draw. 0.5 is the neutral the UI already used when there
        // was no reading at all, so an unscored day looks the same as it did before rather
        // than collapsing every ring to empty.
        val rings = payload["ringScores"]?.let { runCatching { it.jsonObject }.getOrNull() }
        fun ring(name: String, category: String): Float {
            val direct = rings?.get(name)?.jsonPrimitive?.floatOrNull
            if (direct != null) return direct
            return categoryScores[category] ?: 0.5f
        }

        // ── Headline ──
        val headline = payload["headline"]?.jsonPrimitive?.contentOrNull.orEmpty()

        // ── Embrace / Release ──
        // Backend may return these as JSON arrays of strings. If absent, the UI fills them
        // from EmbraceReleaseCatalog.forDay(), so the reading is never missing these visually.
        val embrace = runCatching {
            payload["embrace"]?.jsonArray?.map { it.jsonPrimitive.content }
        }.getOrNull() ?: emptyList()

        val release = runCatching {
            payload["release"]?.jsonArray?.map { it.jsonPrimitive.content }
        }.getOrNull() ?: emptyList()

        return DailyHoroscopeResult(
            text = text,
            loveScore = ring("love", "relationship"),
            mindScore = ring("mind", "mind"),
            careerScore = ring("career", "career"),
            categoryScores = categoryScores,
            why = payload["why"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            todo = payload["todo"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            mood = payload["mood"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            luckyColor = payload["luckyColor"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            luckyNumber = payload["luckyNumber"]?.jsonPrimitive?.intOrNull ?: 0,
            focus = payload["focus"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            headline = headline,
            embrace = embrace,
            release = release,
        )
    }

    /**
     * Fill any missing life-area score from the on-device ephemeris.
     *
     * The server's numbers win wherever it supplied them — it reads a fuller sky, including the
     * lunar nodes. This only covers the gaps, which is every score on three paths that would
     * otherwise show three bars instead of six: an older backend payload or a reading cached by a
     * build that predates the category scores. With no reading, Home renders unavailable instead.
     *
     * ## Not free, despite what this used to say
     *
     * The previous KDoc claimed: *"Costs nothing to call. [LocalEnergyScores] is arithmetic over
     * [PlanetaryTransitEngine], with no I/O of any kind, so this runs on whatever thread asked for
     * it."* The absence of I/O was the only true part. `LocalEnergyScores.forSign` calls
     * `PlanetaryTransitEngine.currentPositions`, which solves Kepler's equation iteratively for
     * seven bodies and for Earth's own orbit — around twenty-one solves, plus a sidereal
     * conversion per body. That is small, but it is not nothing, and "runs on whatever thread
     * asked for it" turned it into a main-thread cost at the one call site that was not already
     * inside a dispatcher: Home's reveal tap ran it through `offline()` inside a
     * `rememberCoroutineScope().launch`, which is the main dispatcher, so the tap that reveals the
     * reading paid for the whole ephemeris on the frame thread.
     *
     * [offline] is now `suspend` and moves this to [Dispatchers.Default]. This function stays
     * synchronous because its other caller, [reading], is already off the main thread.
     */
    private fun withLocalScoreFallback(
        result: DailyHoroscopeResult,
        signName: String,
    ): DailyHoroscopeResult {
        val local = LocalEnergyScores.forSign(signName)
        if (local.isEmpty()) return result
        val merged = local + result.categoryScores
        if (merged == result.categoryScores) return result
        return result.copy(categoryScores = merged)
    }

    /**
     * "Saturn mahadasha, Mercury antardasha until Mar 2029. Birth Moon in Pushya."
     *
     * Empty string when there is no usable chart or the birth time is unknown —
     * [VimshottariDasha.fromChart] already returns null in both cases, and it is right to:
     * a dasha computed from a noon Moon can name the wrong lord entirely, and the whole point
     * of this line is that it states a fact.
     *
     * Runs off cached data only. If the chart has not been cast yet this returns nothing
     * rather than casting one, because this is called on the path to displaying a horoscope
     * and a geocode plus an ephemeris round trip is not a thing to hide behind a reveal
     * animation.
     */
    private fun personalNote(context: Context, userProfile: UserProfile, date: LocalDate): String {
        val chart = try {
            ChartCacheManager.getChart(context, userProfile)
        } catch (e: Exception) {
            null
        } ?: return ""
        if (chart.planets.isEmpty()) return ""

        val timeline = VimshottariDasha.fromChart(chart, userProfile) ?: return ""
        val maha = timeline.mahadashaOn(date) ?: return ""
        val antar = timeline.antardashaOn(date)

        return buildString {
            append("${maha.lord} mahadasha")
            if (antar != null) {
                append(", ${antar.lord} antardasha until ${monthYear(antar.end)}")
            } else {
                append(" until ${monthYear(maha.end)}")
            }
            append(". Birth Moon in ${timeline.nakshatra}.")
        }
    }

    /**
     * "Mar 2029".
     *
     * [Locale.US] for the month abbreviation, matching every other formatted date this app
     * puts in front of a model or into a cache. The reading itself is translated by the
     * language rule in the prompt; a period boundary is a date, and a date that changes
     * spelling between devices is a cache key hazard.
     */
    private fun monthYear(date: LocalDate): String =
        "${date.month.getDisplayName(TextStyle.SHORT, Locale.US)} ${date.year}"
}
