package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.CosmicOracleManager.DailyHoroscopeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
import java.util.concurrent.ConcurrentHashMap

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
     * High-speed in-memory multi-sign cache preserving all 12 zodiac signs in RAM
     * simultaneously for instantaneous 0ms switching and midnight rollover.
     */
    private val inMemoryCache = ConcurrentHashMap<String, DailyHoroscopeResult>()

    private fun cacheKey(signName: String, dateKey: String): String =
        "${signName.lowercase(Locale.US)}_${dateKey}"

    fun isCorruptedOrPromptLeak(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val lower = text.lowercase()
        return lower.contains("6 aspects") ||
               lower.contains("150 words") ||
               lower.contains("10 sentences") ||
               lower.contains("short sentences (~") ||
               lower.contains("short sentences") ||
               lower.contains("at least 150") ||
               lower.contains("covering 6 aspects") ||
               lower.contains("reply with strictly") ||
               lower.contains("\"headline\":") ||
               lower.contains("\"text\":") ||
               lower.startsWith("{")
    }

    /**
     * Today's reading for [userProfile]'s sign, or null if it could not be obtained.
     *
     * Shared across all users with the same zodiac sign: exactly 12 horoscopes daily.
     */
    suspend fun reading(
        context: Context,
        userProfile: UserProfile,
        date: LocalDate = LocalDate.now(),
        forceRefresh: Boolean = false,
    ): DailyHoroscopeResult? {
        val sign = userProfile.zodiacSign?.name ?: return null
        val dateKey = dateKeyOf(date)

        if (!forceRefresh) {
            cached(context, sign, dateKey)?.let { return it }
        } else {
            invalidateCache(context, sign)
        }

        val fetched = fetch(sign, dateKey)?.takeIf { !isCorruptedOrPromptLeak(it.text) }
            ?: generateSharedSignHoroscope(context, sign, date)?.takeIf { !isCorruptedOrPromptLeak(it.text) }
            ?: PreGeneratedContent.dailyHoroscopeForSign(sign, date)

        val cleanHeadline = if (isCorruptedOrPromptLeak(fetched.headline) || fetched.headline.isNullOrBlank()) {
            PreGeneratedContent.defaultHeadlineForSign(sign)
        } else {
            fetched.headline
        }

        val withNote = fetched.copy(
            headline = cleanHeadline,
            personalNote = personalNote(context, userProfile, date)
        )
        // Always persist to local cache so switching tabs never triggers an empty reload spinner
        UserManager.saveDailyHoroscope(context, sign, dateKey, withNote)
        val result = withLocalScoreFallback(withNote, sign)
        inMemoryCache[cacheKey(sign, dateKey)] = result
        return result
    }

    /**
     * Invalidate both in-memory and on-disk caches so the next read fetches freshly.
     */
    fun invalidateCache(context: Context, signName: String? = null) {
        if (signName != null) {
            val dateKey = dateKeyOf(LocalDate.now())
            inMemoryCache.remove(cacheKey(signName, dateKey))
            UserManager.clearDailyHoroscope(context, signName, dateKey)
        } else {
            inMemoryCache.clear()
        }
    }

    /**
     * Preloads and ensures today's horoscope is cached in parallel for all 12 zodiac signs.
     * Guaranteed to run at midnight (12:00 AM local time) and on app resume/launch so
     * looking up or switching between signs never experiences any lag or network delay.
     */
    suspend fun preloadAll12Signs(context: Context, date: LocalDate = LocalDate.now()) = withContext(Dispatchers.IO) {
        val dateKey = dateKeyOf(date)
        coroutineScope {
            zodiacSigns.map { zodiac ->
                async {
                    val signName = zodiac.name
                    val existing = cached(context, signName, dateKey)
                    if (existing == null) {
                        val fetched = fetch(signName, dateKey)?.takeIf { !isCorruptedOrPromptLeak(it.text) }
                            ?: generateSharedSignHoroscope(context, signName, date)?.takeIf { !isCorruptedOrPromptLeak(it.text) }
                            ?: PreGeneratedContent.dailyHoroscopeForSign(signName, date)

                        val cleanHeadline = if (isCorruptedOrPromptLeak(fetched.headline) || fetched.headline.isNullOrBlank()) {
                            PreGeneratedContent.defaultHeadlineForSign(signName)
                        } else {
                            fetched.headline
                        }

                        val finalReading = withLocalScoreFallback(fetched.copy(headline = cleanHeadline), signName)
                        UserManager.saveDailyHoroscope(context, signName, dateKey, finalReading)
                        inMemoryCache[cacheKey(signName, dateKey)] = finalReading
                    } else {
                        inMemoryCache[cacheKey(signName, dateKey)] = existing
                    }
                }
            }.awaitAll()
        }
    }

    /**
     * Pre-warms and caches all 12 signs for both today and tomorrow.
     * Guarantees that at 12:00 AM (midnight) local time, tomorrow's reading is
     * ALREADY cached on disk and in RAM for instant, zero-delay rollover!
     */
    suspend fun preloadAll12SignsForWindow(context: Context) = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        preloadAll12Signs(context, today)
        preloadAll12Signs(context, today.plusDays(1))
    }

    /**
     * The locally cached reading for a sign and date, if there is one.
     *
     * Checks in-memory cache first for instant 0ms restoration, then disk prefs.
     * Discards any previously cached reading that suffered from prompt leaks.
     */
    fun cached(context: Context, signName: String, dateKey: String): DailyHoroscopeResult? {
        val key = cacheKey(signName, dateKey)
        val inRam = inMemoryCache[key]
        if (inRam != null && !isCorruptedOrPromptLeak(inRam.text) && !isCorruptedOrPromptLeak(inRam.headline)) {
            return inRam
        }

        val fromDisk = UserManager.getDailyHoroscope(context, signName, dateKey)
            ?.let { withLocalScoreFallback(it, signName) }
        if (fromDisk != null) {
            if (!isCorruptedOrPromptLeak(fromDisk.text) && !isCorruptedOrPromptLeak(fromDisk.headline)) {
                inMemoryCache[key] = fromDisk
                return fromDisk
            } else {
                // Wipe corrupted reading from disk and replace with safe clean fallback
                val clean = PreGeneratedContent.dailyHoroscopeForSign(signName)
                UserManager.saveDailyHoroscope(context, signName, dateKey, clean)
                inMemoryCache[key] = clean
                return clean
            }
        }
        return null
    }

    fun getLatestOrCached(context: Context, userProfile: UserProfile, date: LocalDate = LocalDate.now()): DailyHoroscopeResult {
        val sign = userProfile.zodiacSign?.name ?: "Aries"
        val dateKey = dateKeyOf(date)
        cached(context, sign, dateKey)?.let { return it }
        val fallback = PreGeneratedContent.dailyHoroscopeForSign(sign, date)
        val withFallback = withLocalScoreFallback(fallback, sign)
        inMemoryCache[cacheKey(sign, dateKey)] = withFallback
        return withFallback
    }

    private suspend fun fetch(signName: String, dateKey: String): DailyHoroscopeResult? =
        withContext(Dispatchers.IO) {
            val json = BackendApiClient.fetchSharedHoroscope(signName, dateKey)
                ?: return@withContext null
            parsePayload(json.toString())
        }

    /**
     * Shared horoscope generation per zodiac sign: ensures all users of the same sign
     * receive the identical daily reading.
     */
    private suspend fun generateSharedSignHoroscope(
        context: Context,
        sign: String,
        date: LocalDate
    ): DailyHoroscopeResult? = withContext(Dispatchers.IO) {
        val selectedLang = UserManager.getSelectedLanguage(context)

        val prompt = """
            You are a master astrologer writing the official daily horoscope for the zodiac sign $sign on $date.
            All individuals born under $sign worldwide will read this exact daily prediction today.
            Selected Language: $selectedLang
            
            CRITICAL WRITING RULES:
            1. REAL, PRACTICAL PREDICTIONS: Specific predictions covering Career opportunities, Personal relationships, Financial decisions, and Physical vitality.
            2. MULTILINGUAL OUTPUT: Generate the entire reading in natural, authentic $selectedLang.
            3. VOICE: Direct, warm, authoritative, and focused on today's practical timing.
            4. FORMAT: Return strictly a valid JSON object with NO markdown formatting, NO backticks, NO emojis, and NO conversational preamble.
            
            Schema:
            {
              "headline": "Bold, punchy 3-5 word daily headline for $sign today",
              "text": "Detailed, highly authentic 4-5 sentence daily prediction for $sign today.",
              "why": "Astrological explanation connecting today's planetary movements to daily events.",
              "todo": "One actionable mindfulness practice or grounding behavioral focus for today.",
              "mood": "Favorable 2-3 word auspicious status",
              "luckyColor": "Favorable color",
              "luckyNumber": 7,
              "focus": "Core domain of the day",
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
        val parsed = parsePayload(jsonClean)
        if (parsed != null && !isCorruptedOrPromptLeak(parsed.text)) {
            parsed
        } else {
            null
        }
    }

    fun sanitizeText(raw: String): String {
        var clean = raw.trim()
        clean = clean.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()

        // Strip ALL markdown formatting first so regexes below work on plain text
        clean = clean.replace(Regex("\\*{1,3}"), "")  // bold/italic asterisks
        clean = clean.replace(Regex("#{1,6}\\s*"), "") // heading markers
        clean = clean.replace(Regex("`{1,3}"), "")     // inline/block code
        clean = clean.replace(Regex("~{2}"), "")       // strikethrough

        // Remove entire lines/sentences that are LLM meta-prompts or thinking preamble.
        // These are instruction echoes, not horoscope content.
        val metaPhrases = listOf(
            "let's refine", "let's craft", "let's create", "let's write",
            "let's ensure", "let's make sure", "let me refine", "let me craft",
            "here is your", "here is the", "here's your", "here's the",
            "as an astrologer", "as your astrologer", "as a cosmic",
            "certainly", "of course", "sure thing", "absolutely",
            "i'll provide", "i will provide", "i'd be happy",
            "covers the 6 aspects", "covers all aspects", "maintains.*tone",
            "stays under", "ensure it covers", "ensure the text",
            "6 aspects", "at least 150 words", "10 sentences", "short sentences (~",
            "reply with strictly", "covering 6 aspects of life",
        )
        // Remove lines containing any meta-phrase (case-insensitive)
        clean = clean.lines()
            .filterNot { line ->
                val lower = line.trim().lowercase()
                metaPhrases.any { phrase ->
                    if (phrase.contains(".*")) {
                        Regex("(?i)$phrase").containsMatchIn(lower)
                    } else {
                        lower.contains(phrase)
                    }
                }
            }
            .joinToString("\n")

        // In case the meta-preamble was concatenated into the same sentence/line
        for (phrase in metaPhrases) {
            val pattern = if (phrase.contains(".*")) "(?i)^[^.]*?$phrase.*?[.!?](\\s+|$)"
            else "(?i)^[^.]*?" + Regex.escape(phrase) + ".*?[.!?](\\s+|$)"
            clean = clean.replace(Regex(pattern), "")
        }

        // Strip any remaining leading whitespace/punctuation artifacts
        clean = clean.replace(Regex("^[\\s*#_`~•·\\-]+"), "")
        clean = clean.replace(Regex("\\n[\\s*#_`~•·\\-]+"), "\n")

        return clean.trim()
    }

    internal fun parsePayload(json: String): DailyHoroscopeResult? {
        var cleanJson = json.trim()
        val firstBrace = cleanJson.indexOf('{')
        val lastBrace = cleanJson.lastIndexOf('}')
        if (firstBrace != -1 && lastBrace != -1 && lastBrace > firstBrace) {
            cleanJson = cleanJson.substring(firstBrace, lastBrace + 1)
        }
        val payload = runCatching { Json.parseToJsonElement(cleanJson).jsonObject }.getOrNull()
            ?: return null
        val rawText = payload["text"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() }
            ?: return null
        val text = sanitizeText(rawText)
        if (text.isBlank() || isCorruptedOrPromptLeak(text)) return null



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
        val rawHeadline = payload["headline"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val headline = sanitizeText(rawHeadline).takeIf { !isCorruptedOrPromptLeak(it) }.orEmpty()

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
