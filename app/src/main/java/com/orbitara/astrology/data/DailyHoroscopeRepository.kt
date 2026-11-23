package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.CosmicOracleManager.DailyHoroscopeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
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
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** The published reading is shared by sign and civil date. An offline reflection stays local. */
object DailyHoroscopeRepository {

    /** Date format the backend expects, and the same key the local cache uses. */
    private val DATE_KEY: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun dateKeyOf(date: LocalDate): String = date.format(DATE_KEY)

    /**
     * High-speed in-memory multi-sign cache preserving all 12 zodiac signs in RAM
     * simultaneously for instantaneous 0ms switching and midnight rollover.
     */
    private val inMemoryCache = ConcurrentHashMap<String, DailyHoroscopeResult>()
    private val requests = DailySignRequests<DailyHoroscopeResult>(
        CoroutineScope(SupervisorJob() + Dispatchers.IO),
        android.os.SystemClock::elapsedRealtime,
    )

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
     * The published reading for the selected sign, or an on-device reflection while it’s unavailable.
     */
    suspend fun reading(
        context: Context,
        userProfile: UserProfile,
        date: LocalDate = LocalDate.now(),
    ): DailyHoroscopeResult? {
        val sign = userProfile.zodiacSign?.name ?: return null
        val dateKey = dateKeyOf(date)

        return withContext(Dispatchers.IO) {
            val app = context.applicationContext
            val key = cacheKey(sign, dateKey)
            val fresh = requests.read(key, cached = { cached(app, sign, dateKey) }) {
                val fetched = fetch(sign, dateKey)?.takeIf(::isPublished) ?: return@read null
                val headline = HeadlineGuard.ensureConcrete(fetched.headline, sign, date)
                val published = fetched.copy(headline = headline)
                inMemoryCache[key] = published
                UserManager.saveDailyHoroscope(app, sign, dateKey, published)
                published
            }
            fresh ?: cached(app, sign, dateKey) ?: PreGeneratedContent.dailyHoroscopeForSign(sign, date)
        }
    }

    /** The same Sun/Moon/Rising choice used by Today and its morning notification. */
    internal fun selectedReadingProfile(context: Context, profile: UserProfile): UserProfile {
        val basis = DailyReadingSelection.load(context)
        val sign = DailyReadingSelection.signs(context, profile)[basis] ?: return profile
        return profile.copy(zodiacSign = sign)
    }

    /** Warm the selected sign for the current and following civil days. */
    suspend fun warmOwnReadingWindow(context: Context) = withContext(Dispatchers.IO) {
        val saved = UserManager.loadProfile(context) ?: return@withContext
        val profile = selectedReadingProfile(context, saved)
        if (profile.zodiacSign == null) return@withContext
        val today = LocalDate.now()
        runCatching { reading(context, profile, today) }
        runCatching { reading(context, profile, today.plusDays(1)) }
    }

    /**
     * The locally cached reading for a sign and date, if there is one.
     *
     * Checks in-memory cache first for instant 0ms restoration, then disk prefs.
     * Discards any previously cached reading that suffered from prompt leaks.
     */
    fun cached(context: Context, signName: String, dateKey: String): DailyHoroscopeResult? {
        val key = cacheKey(signName, dateKey)
        inMemoryCache[key]?.takeIf(::isPublished)?.let { return it }
        val saved = UserManager.getDailyHoroscope(context, signName, dateKey) ?: return null
        if (!isPublished(saved)) return null

        val date = runCatching { LocalDate.parse(dateKey) }.getOrNull() ?: return null
        val reading = saved.copy(headline = HeadlineGuard.ensureConcrete(saved.headline, signName, date))
        return inMemoryCache.putIfAbsent(key, reading) ?: reading
    }

    private fun isPublished(reading: DailyHoroscopeResult): Boolean =
        !reading.isGeneralGuidance && reading.text.isNotBlank() &&
            !isCorruptedOrPromptLeak(reading.text) && !isCorruptedOrPromptLeak(reading.headline)

    fun getLatestOrCached(context: Context, userProfile: UserProfile, date: LocalDate = LocalDate.now()): DailyHoroscopeResult {
        val sign = userProfile.zodiacSign?.name ?: "Aries"
        return cached(context, sign, dateKeyOf(date)) ?: PreGeneratedContent.dailyHoroscopeForSign(sign, date)
    }

    /**
     * The reading published for [signName] on a past [date], read-only: the server returns
     * what it already stored and never writes one after the fact. Null when none exists.
     */
    suspend fun published(signName: String, date: LocalDate): DailyHoroscopeResult? = withContext(Dispatchers.IO) {
        val payload = BackendApiClient.fetchPublishedHoroscope(signName, dateKeyOf(date)) ?: return@withContext null
        parsePayload(payload.toString())?.takeIf { it.text.isNotBlank() && !isCorruptedOrPromptLeak(it.text) }
    }

    private suspend fun fetch(signName: String, dateKey: String): DailyHoroscopeResult? =
        withContext(Dispatchers.IO) {
            val json = BackendApiClient.fetchSharedHoroscope(signName, dateKey)
                ?: return@withContext null
            parsePayload(json.toString())?.let { withDailyExtras(it, signName, dateKey) }
        }

    /** Missing model fields stay absent. A sign/date hash is not evidence for a timing window. */
    @Suppress("UNUSED_PARAMETER")
    internal fun withDailyExtras(result: DailyHoroscopeResult, signName: String, dateKey: String): DailyHoroscopeResult = result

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
        if ((payload["isGeneralGuidance"] as? JsonPrimitive)?.contentOrNull == "true") return null
        val rawText = (payload["text"] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull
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
            bestTime = payload["bestTime"]?.jsonPrimitive?.contentOrNull.orEmpty().take(24),
            sunLead = listOf("sunLead", "risingLead").firstNotNullOfOrNull { key ->
                (payload[key] as? JsonPrimitive)?.takeIf { it.isString }?.contentOrNull?.trim()
                    ?.takeIf { it.isNotEmpty() && !isCorruptedOrPromptLeak(it) }
            }.orEmpty(),
        )
    }

}
