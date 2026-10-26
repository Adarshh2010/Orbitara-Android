package com.orbitara.astrology.data

import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.WesternCharts
import com.orbitara.astrology.data.reports.WesternPlacement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TodayTransitTest {

    private val moving = listOf("Sun", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")
    private val points = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Rising")

    @Test
    fun theLibraryIsCompleteAndKeepsItsOwnRules() {
        assertEquals(72, TransitLines.size)
        val banned = listOf(" ai ", "artificial", "guarantee", "doom", "disaster", "die", "death", "cancer", "ruin", "100%")
        for (m in moving) for (p in points) for (easy in listOf(true, false)) {
            val l = TransitLines.of(m, p, easy)
            assertNotNull("$m|$p|$easy", l)
            l!!
            val words = l.headline.split(Regex("\\s+")).size
            assertTrue("headline over 12 words: ${l.headline}", words <= 12)
            assertEquals(2, l.doList.size)
            assertEquals(2, l.dontList.size)
            val all = " ${(listOf(l.headline, l.body) + l.doList + l.dontList).joinToString(" ").lowercase()} "
            banned.forEach { assertFalse("'$it' in $m|$p|$easy", all.contains(it)) }
        }
    }

    @Test
    fun theContactIsRealGeometry() {
        val date = LocalDate.of(2026, 10, 26)
        val jd = WesternCharts.jdOf(date, 12.0)
        val saturn = PlanetaryTransitEngine.tropicalLongitudeOf("Saturn", jd)!!
        val sunLon = (saturn + 90.4) % 360.0
        val chart = WesternChart(
            name = "Test",
            birthDate = LocalDate.of(1990, 1, 1),
            placements = mapOf("Sun" to WesternCharts.placement("Sun", sunLon)),
            rising = null,
            moonCertain = false,
            hasBirthTime = false,
        )
        val contacts = TodayTransit.contacts(chart, date)
        val hit = contacts.firstOrNull { it.moving == "Saturn" && it.point == "Sun" }
        assertNotNull(hit)
        assertEquals("square", hit!!.aspect)
        assertFalse(hit.easy)
        assertEquals(0.4, hit.orb, 0.05)
        assertTrue(hit.receipt.startsWith("SATURN SQUARE YOUR SUN · ORB 0.4"))
    }

    @Test
    fun aConjunctionIsHardOnlyForMarsAndSaturn() {
        assertTrue(TodayTransit.isEasy("Jupiter", "conjunct"))
        assertFalse(TodayTransit.isEasy("Saturn", "conjunct"))
        assertFalse(TodayTransit.isEasy("Venus", "square"))
        assertEquals(10.0, TodayTransit.separation(355.0, 5.0), 1e-9)
    }

    @Test
    fun everyMercuryVenusAndMarsSignHasItsOwnLines() {
        assertEquals(72, RelatableTraits.size)
        val signs = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")
        for (p in listOf("Mercury", "Venus", "Mars")) for (sign in signs) assertEquals("$p $sign", 2, RelatableTraits.lines(p, sign).size)
        val chart = WesternChart(
            name = "Test", birthDate = LocalDate.of(1990, 1, 1),
            placements = mapOf(
                "Sun" to WesternCharts.placement("Sun", 280.0),
                "Mercury" to WesternCharts.placement("Mercury", 95.0),
                "Venus" to WesternCharts.placement("Venus", 100.0),
                "Mars" to WesternCharts.placement("Mars", 10.0),
            ),
            rising = null, moonCertain = false, hasBirthTime = false,
        )
        val day = LocalDate.of(2026, 10, 26)
        val a = RelatableTraits.forDay(chart, day)!!
        val b = RelatableTraits.forDay(chart, day.plusDays(1))!!
        assertTrue("consecutive days change planet", a.planet != b.planet)
        assertTrue(a.receipt.endsWith("IN ${a.sign.uppercase()}"))
    }
}
