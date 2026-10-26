package com.orbitara.astrology.ui.ask

import com.orbitara.astrology.data.AskQuestionBank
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
    fun `thinking steps follow the question`() {
        assertTrue(thinkingSteps("Which career paths suit me?", hasChart = true).any { it.contains("10th house") })
        assertTrue(thinkingSteps("When will I meet the love of my life?", hasChart = true).any { it.contains("7th house") })
        assertTrue(thinkingSteps("When will I meet the love of my life?", hasChart = true).any { it.contains("dasha") })
        assertEquals(listOf("Looking at today's sky"), thinkingSteps("hi", hasChart = true))
        val love = thinkingSteps("Does Rahul love me?", hasChart = true)
        assertEquals("Opening your astrology data", love.first())
        assertTrue(love.contains("Reading your Venus"))
        assertTrue(love.contains("Reading your Sun sign"))
        assertTrue("no writing line", love.none { it.contains("Writing") })
    }
}
