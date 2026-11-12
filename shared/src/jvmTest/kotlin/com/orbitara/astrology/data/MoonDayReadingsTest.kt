package com.orbitara.astrology.data

import com.orbitara.astrology.reference.PlanetaryTransitEngine as AndroidEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MoonDayReadingsTest {
    @Test fun eachReadingUsesTheTropicalMoonRelativeToTheSelectedSign() {
        val atMs = 1_790_000_000_000L
        val moon = (AndroidEngine.norm360(AndroidEngine.moonLongitude(AndroidEngine.julianDay(atMs))) / 30).toInt()
        zodiacSigns.forEachIndexed { index, sign ->
            val house = (moon - index + 12) % 12 + 1
            val expected = requireNotNull(MoonDayReadings.forHouse(house))
            val reading = MoonDayReadings.fallback(" ${sign.name.uppercase()} ", atMs, 291)
            assertEquals(expected.headline, reading.headline)
            assertEquals(listOf(expected.opening, expected.closing, expected.advice).joinToString("\n\n"), reading.text)
            assertEquals(expected.todo, reading.todo)
            assertTrue(reading.why.startsWith("The Moon is in ${zodiacSigns[moon].name}, "))
        }
    }

    @Test fun unknownSignGetsAReflectionWithoutPlacementClaims() {
        val first = MoonDayReadings.fallback("", 1_790_000_000_000L, 1)
        val next = MoonDayReadings.fallback("Unknown", 1_790_000_000_000L, 2)
        assertEquals("A question for today", first.headline)
        assertEquals("", first.why)
        assertEquals("What deserves your attention, and what can wait?", next.text)
    }
}
