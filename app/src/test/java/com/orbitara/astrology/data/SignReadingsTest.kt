package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignReadingsTest {

    private val signs = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )
    private val banned = listOf("cosmic", "celestial", "universe", "journey", "manifest", "energy", "sacred", "aura", "vibe", " ai ")

    @Test
    fun everySignHasASunMoonAndRisingInPlainWords() {
        val lines = mutableSetOf<String>()
        for (sign in signs) for (point in SignReadings.Point.entries) {
            val reading = assertNotNull(SignReadings.of(point, sign)).let { SignReadings.of(point, sign)!! }
            assertEquals("$sign $point", 3, reading.inLife.size)
            val words = reading.body.split(Regex("\\s+")).size
            assertTrue("$sign $point body is $words words", words in 45..90)
            assertTrue("duplicate line for $sign $point", lines.add(reading.line))
            val text = " ${reading.line} ${reading.body} ${reading.inLife.joinToString(" ")} ".lowercase()
            banned.forEach { assertTrue("$sign $point uses '$it'", !text.contains(it)) }
            assertTrue("$sign $point uses a dash", !text.contains('—'))
        }
        // Upper case and stray spaces from a profile still find the sign; unknowns are null.
        assertNotNull(SignReadings.of(SignReadings.Point.SUN, " LEO "))
        assertNull(SignReadings.of(SignReadings.Point.SUN, "Ophiuchus"))
        assertNull(SignReadings.of(SignReadings.Point.RISING, null))
    }

    @Test
    fun retrogradesLandInTheReadersOwnHouse() {
        assertEquals("scorpio", RetrogradeGuide.signOf("In Scorpio and Libra"))
        assertEquals(4, RetrogradeGuide.house("Scorpio", "Leo"))
        assertEquals(1, RetrogradeGuide.house("Leo", "leo"))
        assertEquals(12, RetrogradeGuide.house("Cancer", "Leo"))

        val mercury = CosmicEventsRepository.allEvents.first { it.id == "rx_mercury_2026-10-24" }
        val guide = RetrogradeGuide.forEvent(mercury)!!
        val rising = RetrogradeGuide.forYou(guide, mercury, sun = "Libra", rising = "Leo")!!
        assertTrue(rising, rising.startsWith("As a Leo Rising") && rising.contains("4th house: home and family"))
        val sunOnly = RetrogradeGuide.forYou(guide, mercury, sun = "Libra", rising = null)!!
        assertTrue(sunOnly, sunOnly.startsWith("As a Libra Sun") && sunOnly.contains("2nd house"))
        assertNull(RetrogradeGuide.forYou(guide, mercury, sun = null, rising = null))

        // Every retrograde in the calendar has a guide; nothing else does.
        CosmicEventsRepository.allEvents.forEach { event ->
            val has = RetrogradeGuide.forEvent(event) != null
            assertEquals(event.title, event.type == CosmicEventsRepository.EventType.RETROGRADE, has)
        }
    }
}
