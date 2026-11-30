package com.orbitara.astrology.data

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskNatalChartContextTest {
    private val date = LocalDate.of(1998, 3, 14)
    private val chart = NatalChartData(
        ascendant = "Gemini",
        planets = listOf(
            PlanetPosition(name = "Ascendant", longitude = 65.0, rasiName = "Gemini", house = 1),
            PlanetPosition(name = "Sun", longitude = 335.0, rasiName = "Pisces", house = 10),
            PlanetPosition(name = "Moon", longitude = 155.0, rasiName = "Virgo", house = 4),
            PlanetPosition(name = "Venus", longitude = 95.0, rasiName = "Cancer", house = 2),
        ),
    )

    @Test fun `timed chart supplies distinct house signs and rulers and calculated aspects`() {
        val context = askNatalChartFacts(chart, date, dateOnly = false)
        assertTrue(context.contains("4 Virgo — Mercury"))
        assertTrue(context.contains("7 Sagittarius — Jupiter"))
        assertTrue(context.contains("Sun: Pisces 5° 00'"))
        assertTrue(context.contains("Sun opposition Moon (0.0° orb)"))
        assertTrue(context.contains("Western natal placements (tropical)"))
    }

    @Test fun `date reference omits anything dependent on a birth moment`() {
        val context = askNatalChartFacts(chart, date, dateOnly = true)
        assertTrue(context.contains("Natal reference"))
        assertTrue(context.contains("Sun: Pisces"))
        assertFalse(context.contains("Moon:"))
        assertFalse(context.contains("Ascendant:"))
        assertFalse(context.contains("Vedic whole-sign house signs"))
        assertFalse(context.contains("Calculated natal angular aspects"))
        assertFalse(context.contains("5°"))
    }
}
