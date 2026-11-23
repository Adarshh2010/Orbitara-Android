package com.orbitara.astrology.ui.ask

import com.orbitara.astrology.data.AskQuestionBank
import com.orbitara.astrology.data.AskReadingProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AskSuggestTest {

    private val pool = AskQuestionBank.allForSuggest(personName = null, includePro = false)

    @Test
    fun `typing matches whole-word starts from the question bank`() {
        val hits = AskQuestionBank.suggest("which car", pool)
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.all { it.lowercase().contains("which") })
        assertTrue(hits.contains("Which career actually fits me?"))
    }

    @Test
    fun `free readers never see Pro questions while typing`() {
        val pro = AskQuestionBank.topics.filter { it.isPro }.flatMap { AskQuestionBank.questions(it, null) }.toSet()
        assertTrue(pool.none { it in pro })
        // Every free topic is searchable.
        AskQuestionBank.topics.filter { !it.isPro }.forEach { t ->
            assertTrue(t.name, AskQuestionBank.questions(t, null).all { it in pool })
        }
    }

    @Test
    fun `library search ignores accents and prioritizes the selected topic`() {
        val work = AskQuestionBank.Topic.WORK
        val self = AskQuestionBank.Topic.SELF
        val questions = mapOf(self to listOf("El éxito en mi vida"),
            work to (1..42).map { "Éxito profesional en mi vida $it" })

        val hits = searchQuestionLibrary("EXITO\u00a0vida", questions, work, false)
        assertEquals(40, hits.size)
        assertEquals(work to "Éxito profesional en mi vida 1", hits.first())
        assertEquals(self to "El éxito en mi vida", searchQuestionLibrary("éxito vida", questions, self, false).first())
        assertTrue(searchQuestionLibrary("x", questions, work, false).isEmpty())
    }

    @Test
    fun `slow reply starts when preparation ends and keeps its original deadline`() {
        val preparing = AskReadingProgress(deep = true)
        assertEquals(null, preparing.slowReplyDelay(100_000L))

        val waiting = AskReadingProgress(deep = preparing.deep, waitingSinceMillis = 100_000L)
        assertTrue(waiting.deep)
        assertEquals(12_000L, waiting.slowReplyDelay(100_000L))
        assertEquals(3_000L, waiting.slowReplyDelay(109_000L))
        assertEquals(0L, waiting.slowReplyDelay(118_000L))
    }
}
