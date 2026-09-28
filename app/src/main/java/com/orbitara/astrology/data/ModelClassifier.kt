package com.orbitara.astrology.data

enum class ModelTier {
    FAST_CHAT,     // Claude Haiku 4.5 — free/ad tier
    DEEP_REASONING // Claude Sonnet 4.6 — premium unmetered + paid questions
}

/**
 * Intelligent Model Classifier & Routing Engine.
 * Classifies user requests and assigns cost-appropriate models within the 70% margin constraint.
 *
 * **Economics**: Free/ad tier must route to Haiku 4.5 ($1/$5 per 1M) to stay above margin.
 * Premium users and question pack buyers get Sonnet 4.6 for deep questions.
 */
object ModelClassifier {

    const val MODEL_HAIKU = "anthropic/claude-haiku-4.5"
    const val MODEL_SONNET = "anthropic/claude-sonnet-4.6"

    // Resilience fallback only. At $1.50/$9 per 1M this is dearer than Haiku ($1/$5),
    // so it is deliberately last in every chain — it exists to survive an Anthropic
    // outage, not to save money. (The older gemini-1.5-flash was retired by Google.)
    const val MODEL_GEMINI_FLASH = "google/gemini-3.5-flash"

    val FAST_CHAT_CHAIN = listOf(MODEL_HAIKU, MODEL_GEMINI_FLASH)
    val DEEP_REASONING_CHAIN = listOf(MODEL_SONNET, MODEL_HAIKU, MODEL_GEMINI_FLASH)

    fun classifyRequest(prompt: String, category: String = ""): Pair<ModelTier, String> {
        val p = prompt.lowercase()
        val c = category.lowercase()

        val deepKeywords = listOf(
            "natal chart", "birth chart", "synastry", "palmistry", "palm reading",
            "yearly forecast", "life purpose", "soul purpose", "deep analysis",
            "compatibility report", "karmic debt", "raja dasha", "transits analysis",
            "comprehensive reading", "destiny path"
        )

        val isDeepCategory = c.contains("past life") || c.contains("soul urge") || c.contains("compatibility")
        val containsDeepKeyword = deepKeywords.any { p.contains(it) }

        return if (isDeepCategory) {
            Pair(ModelTier.DEEP_REASONING, "Category matches deep category keywords")
        } else if (containsDeepKeyword) {
            Pair(ModelTier.DEEP_REASONING, "Prompt contains deep keywords")
        } else {
            Pair(ModelTier.FAST_CHAT, "Standard request, no deep keywords found")
        }
    }

    fun selectPrimaryModel(tier: ModelTier): String {
        return when (tier) {
            ModelTier.FAST_CHAT -> MODEL_HAIKU
            ModelTier.DEEP_REASONING -> MODEL_SONNET
        }
    }

    fun getFallbackChain(tier: ModelTier): List<String> {
        return when (tier) {
            ModelTier.FAST_CHAT -> FAST_CHAT_CHAIN
            ModelTier.DEEP_REASONING -> DEEP_REASONING_CHAIN
        }
    }
}
