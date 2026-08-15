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
}
