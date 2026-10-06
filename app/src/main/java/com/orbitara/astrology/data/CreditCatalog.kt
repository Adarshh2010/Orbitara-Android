package com.orbitara.astrology.data

/**
 * One purchasable question pack.
 *
 * ## Why this speaks in credits internally and questions everywhere else
 *
 * The wallet is denominated in credits and a question costs
 * [SubscriptionManager.QUESTION_COST] of them. That indirection is worth keeping in the data
 * layer — it is what lets a rewarded video pay a fraction of a question, and what lets the
 * price of a question change without reissuing every Play SKU.
 *
 * It is not worth showing to anyone. "600 credits" requires the reader to know the exchange
 * rate and do division before they can compare two cards; "20 questions" is the number they
 * actually want. So [questions] is the headline on every surface and the credit figures are
 * mechanism, mentioned once in fine print or not at all.
 *
 * [amount] is the nominal credit figure and [bonus] the extra the store grants on top; the
 * user receives [total]. The `productId` values are the live Play product IDs
 * (`orbitara_questions_*`); the old `credits_*` SKUs never existed in Play, so a lookup by them
 * found nothing and every pack stayed unbuyable.
 */
data class CreditPack(
    val productId: String,
    val amount: Int,
    val bonus: Int,
    val isPopular: Boolean = false
) {
    /** What actually lands in the wallet. */
    val total: Int get() = amount + bonus

    /**
     * How many questions this pack buys.
     *
     * Exact, not approximate: every pack's [total] is chosen to be a whole multiple of
     * [SubscriptionManager.QUESTION_COST], so no pack strands credits the buyer cannot spend.
     * `CreditCatalogTest` and the backend's `monetization.test.js` both pin that property, in
     * their respective languages, because it is the kind of thing a price change breaks
     * silently — a pack that grants 610 credits reads as "20 questions" and quietly keeps 10.
     */
    val questions: Int get() = total / 30
}

/**
 * The question packs the app sells, and the single source of truth for how many credits each
 * one grants.
 *
 * ## Who these are for
 *
 * Not subscribers — Pro questions are unmetered, so a pack buys a Pro member nothing. Packs
 * exist for the reader who wants more than the free tier allows but will not take a recurring
 * charge, and they are deliberately worse value per question than Pro at any realistic usage.
 * The largest pack is 40 questions for $16.99; a month of Pro is $12.99 and Pro allows up to 15
 * personal questions a day. That contrast is the point of the page, not an accident of it.
 *
 * ## Why the catalog is here rather than in the screen
 *
 * The granting code needs these figures too. When they lived only in `BuyCreditsScreen`,
 * `BillingManager` had to recover them by parsing the product id ("credits_500" → 500), which
 * silently dropped the bonus: a user who bought "500 + 100 bonus" received 500.
 *
 * Keep [packs] in step with `QUESTION_PACKS` in backend/functions/src/pricing.js. The server
 * grants; this side only displays. Prices are intentionally absent — they come from RevenueCat
 * at runtime so Google Play regional pricing applies.
 */
object CreditCatalog {

    val packs = listOf(
        CreditPack(productId = "orbitara_questions_4_", amount = 100, bonus = 20),
        CreditPack(productId = "orbitara_questions_12", amount = 300, bonus = 60),
        CreditPack(productId = "orbitara_questions_20", amount = 500, bonus = 100, isPopular = true),
        CreditPack(productId = "orbitara_questions_40", amount = 1000, bonus = 200)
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
        packs.firstOrNull { it.questions >= questionsNeeded } ?: packs.last()
}
