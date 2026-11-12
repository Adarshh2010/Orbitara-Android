package com.orbitara.astrology.data

import com.orbitara.astrology.data.readings.NumberStories
import com.orbitara.astrology.data.readings.SoulNumbers
import java.text.Normalizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SoulNumbersTest {
    @Test
    fun fullReadingUsesCalendarDateAndDecomposedName() {
        val name = "Álex Morgan"
        val reading = SoulNumbers.read(Normalizer.normalize(name, Normalizer.Form.NFD), 14, 7, "1995", 2026)
        assertEquals(listOf("Life Path" to 9, "Soul Urge" to 4, "Destiny" to 11),
            reading.results.map { it.label to it.number })
        assertTrue(reading.question().contains("Life Path 9, Soul Urge 4, Destiny 11"))
        assertTrue(reading.results.last().question().contains("Destiny number is 11"))
        assertTrue(assertNotNull(reading.together(name)).startsWith("Álex, look"))
    }

    @Test
    fun masterNumbersSurviveAndImpossibleDatesAreOmitted() {
        val dates = listOf(Triple(11, 11, "2005"), Triple(11, 2, "1980"), Triple(11, 11, "2009"))
        assertEquals(listOf(11, 22, 33), dates.map { (day, month, year) ->
            SoulNumbers.read("", day, month, year, 2026).results.single().number
        })
        assertEquals(1, SoulNumbers.read("", 29, 2, "2000", 2026).results.size)
        for ((day, month, year) in listOf(Triple(29, 2, "1900"), Triple(31, 4, "2000"), Triple(1, 1, "2027"))) {
            assertTrue(SoulNumbers.read("", day, month, year, 2026).results.isEmpty())
        }
    }

    @Test
    fun partialInputsOnlyProduceSupportedReadings() {
        val consonants = SoulNumbers.read("Rhythm", 0, 0, "", 2026)
        assertEquals(listOf("Destiny"), consonants.results.map { it.label })
        assertNull(consonants.together("Rhythm"))
        assertTrue(SoulNumbers.read("नमस्ते", 0, 0, "", 2026).results.isEmpty())
        for (number in NumberStories.supportedNumbers) {
            val chapters = NumberStories.Kind.entries.map { assertNotNull(NumberStories.chapter(number, it)) }
            assertEquals(3, chapters.map { it.opening }.toSet().size)
            assertTrue(chapters.all { it.turningPoint.isNotBlank() && it.practice.isNotBlank() })
            assertNotNull(NumberStories.lore(number))
        }
    }
}
