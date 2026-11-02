package com.orbitara.astrology.data

import com.orbitara.astrology.data.readables.ReadableAngles
import com.orbitara.astrology.data.readables.Readables
import com.orbitara.astrology.ui.explore.todaysReads
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReadablesTest {

    private val banned = listOf("cosmic", "celestial", "universe", "journey", "energy", "sacred", "aura", "vibe")

    @Test
    fun everyPageIsCompleteLinkedAndInHouseStyle() {
        val ids = Readables.ids()
        // Original 51 reads, 96 placement guides, 48 lessons/practices, six Moon phases, 24 sourced references.
        assertEquals(225, ids.size)
        listOf("aries", "taurus", "gemini", "cancer", "leo", "virgo", "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces")
            .forEach { assertNotNull(it, Readables.signId(it)) }
        listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune", "Pluto")
            .forEach { assertNotNull(it, Readables.planetId(it)) }
        (1..12).forEach { assertNotNull(Readables.houseId(it)) }
        listOf("Conjunction", "Sextile", "Square", "Trine", "Opposition").forEach { assertNotNull(it, Readables.angleId(it)) }

        ids.forEach { id ->
            val page = Readables.get(id)!!
            assertTrue("$id needs four sections", page.sections.size >= 4)
            assertTrue("$id needs pages to read next", page.related.size >= 3)
            page.related.forEach { assertTrue("$id links to missing $it", it in ids && it != id) }
            val original = !id.startsWith("placement_") && !id.startsWith("guide_") && !id.startsWith("practice_") && !id.startsWith("moon_") && !id.startsWith("reference_")
            if (original) assertNotNull("$id needs a quote", page.quote)
            val words = page.sections.sumOf { it.body.split(' ').size }
            assertTrue("$id is only $words words", words >= if (original) 160 else 75)
            val text = page.sections.joinToString(" ") { it.body }.lowercase() + " " + page.eyebrow.lowercase()
            banned.forEach { assertTrue("$id uses '$it'", !Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(text)) }
            assertTrue("$id uses an em dash", !text.contains('—'))
        }
        assertEquals("Libra", Readables.get("sign_libra")!!.shortName)
        assertEquals("the 7th house", Readables.get("house_7")!!.shortName)
        assertEquals("the Sun", Readables.get("planet_sun")!!.shortName)
    }

    @Test
    fun aCloseAngleOpensWithTheReadersOwnPair() {
        val lead = ReadableAngles.pairLead("Square", "Venus", "Mars", 0.8)
        assertTrue(lead, lead.startsWith("In your chart, Venus and Mars are at a square, 90° apart."))
        assertTrue(lead, lead.contains("Venus is how you love") && lead.contains("Mars is how you go after"))
        assertTrue(lead, lead.contains("0.8° from exact"))
        assertTrue(!ReadableAngles.pairLead("Trine", "Sun", "Moon", 5.0).contains("from exact"))
    }

    @Test
    fun exploreOffersThreeDistinctReadsAndOnlySupportedPlacements() {
        val date = LocalDate.of(2026, 11, 1)
        val reads = todaysReads(date, "Libra")
        assertEquals(3, reads.size)
        assertEquals(3, reads.map { it.id }.toSet().size)
        assertEquals("placement_sun_libra", reads.first().id)
        assertTrue(reads.all { Readables.get(it.id) != null })
        assertTrue(todaysReads(date, null).none { it.id.startsWith("placement_") })
        assertTrue(todaysReads(date.plusDays(1), "Libra").drop(1) != reads.drop(1))
    }
}
