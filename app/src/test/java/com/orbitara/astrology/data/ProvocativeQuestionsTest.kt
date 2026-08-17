package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvocativeQuestionsTest {

    @Test
    fun `bank is handwritten sized and contains no duplicate prompts`() {
        val prompts = ProvocativeQuestions.all.map { it.text }

        assertTrue(prompts.size >= 50)
        assertEquals(prompts.size, prompts.distinct().size)
    }

    @Test
    fun `daily selection is stable and covers every conversation theme`() {
        val first = ProvocativeQuestions.forDay(element = "Water", dayOfYear = 229)
        val second = ProvocativeQuestions.forDay(element = "Water", dayOfYear = 229)

        assertEquals(first, second)
        assertEquals(6, first.size)
        assertEquals(QuestionTheme.entries.toSet(), first.map { it.theme }.toSet())
    }

    @Test
    fun `element only biases selection and never removes available themes`() {
        listOf("Fire", "Earth", "Air", "Water", null).forEach { element ->
            val selection = ProvocativeQuestions.forDay(element, dayOfYear = 1)

            assertEquals(6, selection.size)
            assertEquals(6, selection.map { it.text }.distinct().size)
            assertEquals(QuestionTheme.entries.toSet(), selection.map { it.theme }.toSet())
        }
    }

    @Test
    fun `non positive count returns no prompts`() {
        assertTrue(ProvocativeQuestions.forDay("Fire", dayOfYear = 12, count = 0).isEmpty())
    }

    @Test
    fun `spanish and hindi selections remain localized and cover all themes`() {
        val spanish = ProvocativeQuestions.forDay("Air", 20, language = "Spanish")
        val hindi = ProvocativeQuestions.forDay("Earth", 20, language = "Hindi")

        assertEquals(QuestionTheme.entries.toSet(), spanish.map { it.theme }.toSet())
        assertEquals(QuestionTheme.entries.toSet(), hindi.map { it.theme }.toSet())
        assertTrue(spanish.all { '¿' in it.text })
        assertTrue(hindi.all { it.text.any { char -> char.code in 0x0900..0x097F } })
    }
}
