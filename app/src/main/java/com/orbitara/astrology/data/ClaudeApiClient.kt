package com.orbitara.astrology.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Traditional guidance generator for the Vastu and gemstone Explore screens.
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

    enum class GuidanceSource {
        GENERATED,
        OFFLINE_FALLBACK,
    }

    /** Content plus its provenance, so fallback copy cannot masquerade as a fresh response. */
    data class GuidanceResult(
        val content: String,
        val source: GuidanceSource,
    )

    internal fun guidanceResult(generated: String?, fallback: String): GuidanceResult =
        if (!generated.isNullOrBlank()) {
            GuidanceResult(generated, GuidanceSource.GENERATED)
        } else {
            GuidanceResult(fallback, GuidanceSource.OFFLINE_FALLBACK)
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

    suspend fun getVastuInsights(userProfile: UserProfile): GuidanceResult = withContext(Dispatchers.IO) {
        val prompt = "Give traditional Vastu guidance for a ${userProfile.zodiacSign?.name ?: "Unknown"} Sun sign (${userProfile.zodiacSign?.element ?: "Unknown"} element). " +
                "This is general sign-level guidance, not a reading of the user's home or birth chart. " +
                "Format the response exactly as 'Ideal Direction|Description|Decor Tip' with no line breaks. " +
                "Reply with that single line and nothing else. " +
                "Keep it concise and practical. Do not claim certainty."

        guidanceResult(
            generated = ask(prompt, "Vastu"),
            fallback = PreGeneratedContent.vastuInsight(userProfile),
        )
    }

    suspend fun getGemstoneRecommendations(userProfile: UserProfile): GuidanceResult = withContext(Dispatchers.IO) {
        val prompt = "Give one traditional gemstone association for a ${userProfile.zodiacSign?.name ?: "Unknown"} Sun sign. " +
                "This is cultural and interpretive guidance, not medical treatment or a guaranteed effect. " +
                "Format the response exactly as 'Gemstone Name|Traditional association|Practical use tip' with no line breaks. " +
                "Reply with that single line and nothing else. " +
                "Keep it concise and avoid health, healing, or certainty claims."

        guidanceResult(
            generated = ask(prompt, "Gemstone"),
            fallback = PreGeneratedContent.gemstoneRecommendation(userProfile),
        )
    }

}
