package com.orbitara.astrology.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Esoteric insight generator for the Explore screens (gemstones, vastu, soul metrics,
 * compatibility, hidden mystery).
 *
 * This used to call api.anthropic.com directly from the device with
 * `BuildConfig.ANTHROPIC_API_KEY`. That was broken in two ways that only showed up in
 * production:
 *
 *  1. Release builds set ANTHROPIC_API_KEY to "NO_API_KEY", so every one of these
 *     features silently degraded to canned [PreGeneratedContent] for real users. The
 *     live path only ever ran on a developer's debug build.
 *  2. Debug builds shipped a usable Anthropic key inside the APK, where anyone can
 *     extract it and spend against the account.
 *
 * Everything now goes through the backend proxy, which holds the key server-side and
 * routes to Haiku via [ModelClassifier]. [PreGeneratedContent] is retained as a true
 * offline fallback rather than as the normal outcome.
 */
object ClaudeApiClient {

    enum class GuidanceSource { GENERATED, OFFLINE_FALLBACK }
    data class GuidanceResult(val content: String, val source: GuidanceSource)

    fun guidanceResult(generated: String?, fallback: String): GuidanceResult {
        return if (!generated.isNullOrBlank()) {
            GuidanceResult(generated, GuidanceSource.GENERATED)
        } else {
            GuidanceResult(fallback, GuidanceSource.OFFLINE_FALLBACK)
        }
    }

    /**
     * The backend system prompt always appends three follow-up questions as a trailing
     * JSON array. These callers parse strict pipe-delimited shapes, so that array is
     * corruption — `"Ruby|Because...|Warning\n[\"Q1?\"]"` would put a JSON blob inside
     * the last field. Strip it before returning.
     */
    private fun stripFollowUps(raw: String): String {
        val start = raw.lastIndexOf('[')
        val end = raw.lastIndexOf(']')
        if (start == -1 || end == -1 || start >= end) return raw.trim()
        return try {
            org.json.JSONArray(raw.substring(start, end + 1))
            raw.substring(0, start).trim()
        } catch (_: Exception) {
            raw.trim()
        }
    }

    private suspend fun ask(prompt: String, category: String): String? {
        val raw = BackendApiClient.askCosmos(prompt = prompt, category = category)
        return raw?.let { stripFollowUps(it) }?.takeIf { it.isNotBlank() }
    }

    suspend fun getHiddenMystery(userProfile: UserProfile): String? = withContext(Dispatchers.IO) {
        val prompt = "You are a world-class, esoteric astrologer. Your tone is direct, brutally honest, authoritative, and slightly mysterious. " +
                "Based on the user's details (Name: ${userProfile.name}, Sign: ${userProfile.zodiacSign?.name}), " +
                "generate a 4-6 line 'hidden secret mystery' about their destiny or personality. " +
                "Do NOT sugarcoat. Speak with calm authority. Keep it highly personalized. Keep it concise, specific and in plain everyday words; never use the words cosmic, celestial, universe, energy, aura, sacred, journey or manifest."

        ask(prompt, "Hidden Mystery") ?: PreGeneratedContent.hiddenMystery(userProfile)
    }

    suspend fun getCompatibilityInsight(
        userName: String,
        userZodiac: String,
        partnerName: String,
        partnerZodiac: String,
        score: Int
    ): String = withContext(Dispatchers.IO) {
        val prompt = "You are an elite, brutally honest astrologer. The user ($userName, $userZodiac) is checking compatibility with their partner ($partnerName, $partnerZodiac). " +
                "Their compatibility score is $score%. Write a warm, specific 3-line paragraph describing their dynamic based on their zodiac elements and score. " +
                "Do NOT sugarcoat. If the score is low, warn them. If high, praise the alignment. Do NOT include the score number in the text. Make it highly viral and shareable."

        ask(prompt, "Compatibility") ?: PreGeneratedContent.compatibilityInsight(userZodiac, partnerZodiac)
    }

    suspend fun getVastuInsights(userProfile: UserProfile): String? = withContext(Dispatchers.IO) {
        val prompt = "You are a world-class esoteric Vastu Shastra expert. The user is a ${userProfile.zodiacSign?.name ?: "Unknown"} (${userProfile.zodiacSign?.element ?: "Unknown"} element). " +
                "Provide a brutally honest, premium Vastu insight for them. " +
                "Format the response exactly as 'Ideal Direction|Description|Decor Tip' with no line breaks. " +
                "Reply with that single line and nothing else. " +
                "Keep it concise, specific and in plain everyday words; never use the words cosmic, celestial, universe, energy, aura, sacred, journey or manifest."

        ask(prompt, "Vastu") ?: PreGeneratedContent.vastuInsight(userProfile)
    }

    suspend fun getGemstoneRecommendations(userProfile: UserProfile): String? = withContext(Dispatchers.IO) {
        val prompt = "You are an experienced Vedic astrologer who recommends gemstones from the ruling planets. The user is a ${userProfile.zodiacSign?.name ?: "Unknown"}. " +
                "Recommend a single, powerful gemstone for them. " +
                "Format the response exactly as 'Gemstone Name|Why it works for them|Brutal Warning or Tip' with no line breaks. " +
                "Reply with that single line and nothing else. " +
                "Keep it concise, specific and in plain everyday words; never use the words cosmic, celestial, universe, energy, aura, sacred, journey or manifest."

        ask(prompt, "Gemstone") ?: PreGeneratedContent.gemstoneRecommendation(userProfile)
    }

    suspend fun getSoulMetrics(userProfile: UserProfile): String? = withContext(Dispatchers.IO) {
        val prompt = "You are an elite, mystical numerologist. The user is a ${userProfile.zodiacSign?.name ?: "Unknown"}. " +
                "Provide three distinct soul metric scores (out of 100) representing: Intuition, Grounding, and Aura Strength. " +
                "Format the response exactly as 'IntuitionScore|GroundingScore|AuraScore' (e.g. '85|60|92') with absolutely no other text."

        // Null on failure, not `PreGeneratedContent.soulMetrics(userProfile)`.
        //
        // That helper produced the three scores from `abs(profileString.hashCode() % 32)`,
        // rescaled into 55..91 — a hash of the user's name and birth date presented as a measured
        // "Intuition 78 / Grounding 64 / Aura 83". It is not derived from a chart, a number or the
        // sky; it is a string hash, and it is stable per user, which makes it look like a genuine
        // reading of something rather than the noise it is.
        //
        // Returning null is safe here because the caller already has a real fallback:
        // `SoulMetricsScreen` computes `realNumerologySlides(userProfile)` from the birth date
        // before this call is made and only replaces them if a response parses. So a failure now
        // leaves the reader on genuinely computed numerology instead of overwriting it with
        // fabricated percentages, which is the outcome the screen was already built for.
        ask(prompt, "Soul Metrics")
    }
}
