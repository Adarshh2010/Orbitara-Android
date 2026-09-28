package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionPacksTest {

    @Test
    fun `product ids are unique`() {
        val ids = QuestionPacks.packs.map { it.productId }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `grant for each product matches its displayed question count`() {
        QuestionPacks.packs.forEach { pack ->
            assertEquals(pack.questions, QuestionPacks.questionsForProduct(pack.productId))
        }
    }

    @Test
    fun `unknown product grants nothing`() {
        assertEquals(0, QuestionPacks.questionsForProduct("orbitara_questions_999"))
        assertEquals(0, QuestionPacks.questionsForProduct(""))
    }

    /**
     * The ladder has to climb, or a pack further down the page offers fewer questions than one
     * above it and the screen argues against itself.
     */
    @Test
    fun `question counts increase monotonically across the ladder`() {
        QuestionPacks.packs.zipWithNext().forEach { (smaller, larger) ->
            assertTrue(
                "${larger.productId} does not offer more questions than ${smaller.productId}",
                larger.questions > smaller.questions,
            )
        }
    }

    @Test
    fun `recommendation chooses the smallest sufficient pack`() {
        val recommended = QuestionPacks.recommendedFor(10)

        assertTrue(recommended.questions >= 10)
        assertTrue(
            QuestionPacks.packs
                .takeWhile { it != recommended }
                .all { it.questions < 10 }
        )
    }

    @Test
    fun `recommendation falls back to the largest pack when nothing covers the need`() {
        assertEquals(QuestionPacks.packs.last(), QuestionPacks.recommendedFor(10_000))
    }

    /** Exactly one pack may carry the badge, or "most popular" says nothing. */
    @Test
    fun `one pack is marked popular`() {
        assertEquals(1, QuestionPacks.packs.count { it.isPopular })
    }
}
