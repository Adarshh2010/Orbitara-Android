package com.orbitara.astrology.data

/**
 * One purchasable question pack. [productId] is the Google Play / RevenueCat product and
 * [questions] is exactly what it adds to the user's question balance.
 */
data class QuestionPack(
    val productId: String,
    val questions: Int,
    val isPopular: Boolean = false
)

/**
 * The question packs the app sells.
 *
 * Packs are for readers who want more than the free tier allows without a recurring charge;
 * Pro questions are unmetered, so a pack buys a Pro member nothing.
 *
 * Keep [packs] in step with the backend's question pack table. The server grants; this side
 * only displays. Prices are intentionally absent — they come from RevenueCat at runtime so
 * Google Play regional pricing applies.
 */
object QuestionPacks {

    val packs = listOf(
        // Play Console ID has a trailing underscore: "orbitara_questions_4" was unavailable.
        QuestionPack(productId = "orbitara_questions_4_", questions = 4),
        QuestionPack(productId = "orbitara_questions_12", questions = 12),
        QuestionPack(productId = "orbitara_questions_20", questions = 20, isPopular = true),
        QuestionPack(productId = "orbitara_questions_40", questions = 40)
    )

    fun findByProductId(productId: String): QuestionPack? =
        packs.firstOrNull { it.productId == productId }

    /** Questions granted by a completed purchase of [productId]; 0 for an unknown product. */
    fun questionsForProduct(productId: String): Int =
        findByProductId(productId)?.questions ?: 0

    /**
     * The pack that best covers [questionsNeeded] more questions, for the "recommended"
     * hint on the purchase screen. Returns the smallest pack that clears the need, or
     * the largest pack when nothing does.
     */
    fun recommendedFor(questionsNeeded: Int): QuestionPack =
        packs.firstOrNull { it.questions >= questionsNeeded } ?: packs.last()
}
