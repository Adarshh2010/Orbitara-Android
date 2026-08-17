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

    @Test
    fun `question count never promises more complete questions than pack funds`() {
        CreditCatalog.packs.forEach { pack ->
            val cost = SubscriptionManager.QUESTION_COST

            assertTrue(pack.approxQuestions * cost <= pack.total)
            assertTrue((pack.approxQuestions + 1) * cost > pack.total)
        }
    }

    @Test
    fun `recommendation chooses the smallest sufficient pack`() {
        val recommended = CreditCatalog.recommendedFor(10)

        assertTrue(recommended.approxQuestions >= 10)
        assertTrue(
            CreditCatalog.packs
                .takeWhile { it != recommended }
                .all { it.approxQuestions < 10 }
        )
    }
}
