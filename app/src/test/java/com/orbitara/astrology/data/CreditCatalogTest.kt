package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreditCatalogTest {

    @Test
    fun `displayed totals match authoritative grant totals`() {
        CreditCatalog.packs.forEach { pack ->
            assertEquals(pack.amount + pack.bonus, pack.total)
            assertEquals(pack.total, CreditCatalog.creditsForProduct(pack.productId))
        }
    }

    /**
     * Every pack must divide evenly into questions.
     *
     * This replaces a pair of bounds that only checked the displayed count was not an
     * over-promise. That allowed a pack granting 610 credits at 30 a question: it displays as
     * "20 questions", passes, and quietly keeps 10 the buyer can never spend. Now that the card
     * leads with the question count rather than the credit figure, the exchange has to be exact.
     *
     * The backend pins the same property over the same product ids in
     * `backend/functions/src/services/monetization.test.js`.
     */
    @Test
    fun `packs leave no stranded credits`() {
        CreditCatalog.packs.forEach { pack ->
            assertEquals(
                "${pack.productId} strands credits the user cannot spend",
                0,
                pack.total % SubscriptionManager.QUESTION_COST,
            )
            assertEquals(
                "${pack.productId} question count disagrees with its grant",
                pack.total / SubscriptionManager.QUESTION_COST,
                pack.questions,
            )
        }
    }

    /**
     * The ladder has to climb, or a pack further down the page offers fewer questions than one
     * above it and the screen argues against itself.
     */
    @Test
    fun `question counts increase monotonically across the ladder`() {
        CreditCatalog.packs.zipWithNext().forEach { (smaller, larger) ->
            assertTrue(
                "${larger.productId} does not offer more questions than ${smaller.productId}",
                larger.questions > smaller.questions,
            )
        }
    }

    @Test
    fun `recommendation chooses the smallest sufficient pack`() {
        val recommended = CreditCatalog.recommendedFor(10)

        assertTrue(recommended.questions >= 10)
        assertTrue(
            CreditCatalog.packs
                .takeWhile { it != recommended }
                .all { it.questions < 10 }
        )
    }

    /** Exactly one pack may carry the badge, or "most popular" says nothing. */
    @Test
    fun `one pack is marked popular`() {
        assertEquals(1, CreditCatalog.packs.count { it.isPopular })
    }
}
