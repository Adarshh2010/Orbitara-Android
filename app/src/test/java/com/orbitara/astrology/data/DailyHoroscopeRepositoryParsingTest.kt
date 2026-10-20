package com.orbitara.astrology.data

import com.orbitara.astrology.ui.components.dailyEnergyMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyHoroscopeRepositoryParsingTest {

    @Test
    fun `parsePayload keeps backend scores and renders six bars`() {
        val payload = """
            {
              "text": "The Moon steadies your day while Mercury sharpens your focus.",
              "scores": {
                "physique": 0.61,
                "status": 0.55,
                "finances": 0.72,
                "relationship": 0.68,
                "career": 0.64,
                "travel": 0.49,
                "family": 0.58,
                "friends": 0.52,
                "health": 0.63,
                "mind": 0.66
              },
              "ringScores": {
                "love": 0.68,
                "mind": 0.66,
                "career": 0.64
              },
              "why": "Mercury and the Moon support practical clarity.",
              "todo": "Finish one delayed task before noon.",
              "mood": "Steady",
              "luckyColor": "Blue",
              "luckyNumber": 8,
              "focus": "Communication"
            }
            """.trimIndent()

        val parsed = DailyHoroscopeRepository.parsePayload(payload)
        assertNotNull(parsed)

        val result = requireNotNull(parsed)
        assertTrue(result.categoryScores.containsKey("finances"))
        assertTrue(result.categoryScores.containsKey("family"))
        assertTrue(result.categoryScores.containsKey("health"))
        assertEquals(10, result.categoryScores.size)

        val metrics = dailyEnergyMetrics(result)
        assertEquals(6, metrics.size)
        assertEquals(
            listOf(
                "Love & Harmony",
                "Mind & Intellect",
                "Career & Discipline",
                "Money & Fortune",
                "Family & Home",
                "Health & Vitality",
            ),
            metrics.map { it.label },
        )
    }

    @Test
    fun `dailyEnergyMetrics hides supplemental trio when partial`() {
        val result = CosmicOracleManager.DailyHoroscopeResult(
            text = "Sample",
            loveScore = 0.5f,
            mindScore = 0.5f,
            careerScore = 0.5f,
            categoryScores = mapOf("finances" to 0.7f),
        )

        val metrics = dailyEnergyMetrics(result)
        assertEquals(3, metrics.size)
    }

    @Test
    fun `offline readings come from the real Moon and never invent scores`() {
        val signs = listOf(
            "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
            "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
        )
        val today = java.time.LocalDate.now()
        val tomorrow = today.plusDays(1)

        for (sign in signs) {
            val readingToday = PreGeneratedContent.dailyHoroscopeForSign(sign, today)
            val readingTomorrow = PreGeneratedContent.dailyHoroscopeForSign(sign, tomorrow)

            assertTrue("Headline must not be blank for $sign", readingToday.headline.isNotBlank())
            assertTrue("Text must not be blank for $sign", readingToday.text.isNotBlank())
            assertTrue("Why must not be blank for $sign", readingToday.why.isNotBlank())
            assertTrue("Todo must not be blank for $sign", readingToday.todo.isNotBlank())
            assertTrue(readingToday.isGeneralGuidance)
            assertTrue(readingToday.categoryScores.isEmpty())
            assertTrue(readingToday.bestTime.isBlank())
            assertEquals(0, readingToday.luckyNumber)
            assertTrue("Offline reading names the real Moon for $sign", readingToday.why.startsWith("The Moon is in"))
            assertTrue("Offline reading has two paragraphs for $sign", readingToday.text.contains("\n\n"))
            assertTrue("Embrace must not be empty for $sign", readingToday.embrace.isNotEmpty())
            assertTrue("Release must not be empty for $sign", readingToday.release.isNotEmpty())

            // Verify no sign has corrupted prompt leaks
            assertTrue(!DailyHoroscopeRepository.isCorruptedOrPromptLeak(readingToday.text))
            assertTrue(!DailyHoroscopeRepository.isCorruptedOrPromptLeak(readingToday.headline))

            // The Moon changes sign every two to three days, so five days always show more than one reading.
            val week = (0L..4L).map { PreGeneratedContent.dailyHoroscopeForSign(sign, today.plusDays(it)).text }.toSet()
            assertTrue("Reading text should change with the Moon for $sign", week.size >= 2)
            assertTrue(readingTomorrow.text.isNotBlank())

            // Verify Pisces specifically does not have the old fixed fallback text
            if (sign == "Pisces") {
                assertTrue(
                    "Pisces must not have the old static fallback text",
                    !readingToday.text.startsWith("Intuition and creative imagination are at their peak today.")
                )
            }
        }
    }
}
