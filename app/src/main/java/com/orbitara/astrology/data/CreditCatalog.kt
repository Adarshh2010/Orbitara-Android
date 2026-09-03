package com.orbitara.astrology.data

/**
 * One purchasable credit pack.
 *
 * [amount] is the headline number; [bonus] is the extra advertised on the card. The
 * user receives `amount + bonus` — see [total].
 */
data class CreditPack(
    val productId: String,
    val amount: Int,
    val bonus: Int,
    val isPopular: Boolean = false
) {
    /** What actually lands in the wallet. */
    val total: Int get() = amount + bonus

    /** Roughly how many questions this pack buys, for display on the purchase card. */
    val approxQuestions: Int get() = total / SubscriptionManager.QUESTION_COST
}

/**
 * The credit packs the app sells, and the single source of truth for how many credits
 * each one grants.
 *
 * This lives in the data layer rather than in BuyCreditsScreen because the granting
 * code needs it too. Previously the amounts existed only in the UI, so BillingManager
 * had to recover them by parsing the product id ("credits_500" → 500) — which silently
 * dropped the bonus. A user who bought "500 + 50 Bonus" received 500. With the catalog
 * here, the number shown on the card and the number granted are the same number.
 *
 * Prices are intentionally absent: they come from RevenueCat at runtime so that Google
 * Play regional pricing applies.
 */
object CreditCatalog {

    val packs = listOf(
        CreditPack(productId = "credits_100", amount = 100, bonus = 20),
        CreditPack(productId = "credits_300", amount = 300, bonus = 60),
        CreditPack(productId = "credits_500", amount = 500, bonus = 100, isPopular = true),
        CreditPack(productId = "credits_1000", amount = 1000, bonus = 200)
    )

    fun findByProductId(productId: String): CreditPack? =
        packs.firstOrNull { it.productId == productId }

    /**
     * Credits to grant for a completed purchase.
     *
     * Falls back to parsing the trailing number out of the product id when the pack is
     * not in the catalog — that is the old behaviour, kept only so a pack added in the
     * RevenueCat dashboard before the app ships still grants something rather than
     * nothing. Catalog packs never take this path, so the bonus is never lost.
     */
    fun creditsForProduct(productId: String): Int =
        findByProductId(productId)?.total
            ?: productId.substringAfterLast('_').toIntOrNull()
            ?: 0

    /**
     * The pack that best covers [questionsNeeded] more questions, for the "recommended"
     * hint on the purchase screen. Returns the smallest pack that clears the need, or
     * the largest pack when nothing does.
     */
    fun recommendedFor(questionsNeeded: Int): CreditPack =
        packs.firstOrNull { it.approxQuestions >= questionsNeeded } ?: packs.last()
}
