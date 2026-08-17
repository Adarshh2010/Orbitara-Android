package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityEngineTest {

    private val signs = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    @Test
    fun `same sign pair always produces the same sign-level reading`() {
        val first = CompatibilityEngine.read("Pisces", "Taurus")
        val second = CompatibilityEngine.read("Pisces", "Taurus")

        assertEquals(first, second)
    }

    @Test
    fun `pair order does not change sign relationship or facets`() {
        val forward = CompatibilityEngine.read("Aries", "Libra")
        val reverse = CompatibilityEngine.read("Libra", "Aries")

        assertEquals(forward.verdict, reverse.verdict)
        assertEquals(forward.aspect, reverse.aspect)
        assertEquals(forward.facets.map { it.tone }, reverse.facets.map { it.tone })
    }

    @Test
    fun `all valid sign pairs return four qualitative themes without numbers`() {
        signs.forEach { first ->
            signs.forEach { second ->
                val reading = CompatibilityEngine.read(first, second)
                assertEquals(4, reading.facets.size)
                assertTrue(reading.facets.all { it.tone.label.isNotBlank() })
                assertTrue(reading.facets.all { facet -> facet.note.none(Char::isDigit) })
            }
        }
    }

    @Test
    fun `methodology explicitly discloses that this is not full synastry`() {
        val method = CompatibilityEngine.METHODOLOGY.lowercase()

        assertTrue(method.contains("sun signs"))
        assertTrue(method.contains("not full synastry"))
        assertTrue(method.contains("not") && method.contains("probability"))
    }

    @Test
    fun `teaser does not claim fate or relationship outcome`() {
        val teaser = CompatibilityEngine.teaser(
            "Sam",
            CompatibilityEngine.read("Taurus", "Scorpio"),
        ).lowercase()

        assertFalse(teaser.contains("not a coincidence"))
        assertFalse(teaser.contains("go the distance"))
        assertTrue(teaser.contains("not a verdict"))
    }
}
