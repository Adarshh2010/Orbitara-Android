package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The ten-year Jupiter and Saturn sign changes behind long-range timing in Ask. */
class IngressesAheadTest {

    @Test
    fun `ingresses are ordered, inside ten years, and plausible in number`() {
        val list = PlanetaryTransitEngine.ingressesAhead(years = 10)
        val today = LocalDate.now()
        assertTrue(list.zipWithNext().all { (a, b) -> !b.on.isBefore(a.on) })
        assertTrue(list.all { !it.on.isBefore(today.minusDays(1)) && it.on.isBefore(today.plusYears(10).plusDays(2)) })
        // Saturn changes sign every ~2.5 years (plus retrograde dips); Jupiter about yearly.
        val saturn = list.count { it.planet == "Saturn" }
        val jupiter = list.count { it.planet == "Jupiter" }
        assertTrue("Saturn $saturn", saturn in 3..9)
        assertTrue("Jupiter $jupiter", jupiter in 7..28)
    }

    @Test
    fun `the first sign change agrees with the verified sign stays`() {
        val stays = PlanetaryTransitEngine.signStays()
        val ingresses = PlanetaryTransitEngine.ingressesAhead(years = 10)
        for (name in listOf("Jupiter", "Saturn")) {
            val leaves = stays.first { it.planet == name }.leavesOn ?: continue
            val first = ingresses.first { it.planet == name }.on
            assertTrue("$name: $first vs $leaves", kotlin.math.abs(ChronoUnit.DAYS.between(leaves, first)) <= 4)
        }
    }

    @Test
    fun `each ingress names the sign it enters`() {
        PlanetaryTransitEngine.ingressesAhead(years = 10).forEach {
            assertEquals(it.rashiIndex in 0..11, true)
            assertTrue(it.rashiName.isNotBlank())
        }
    }
}
