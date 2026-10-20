package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus

/**
 * The Android app's PlanetaryTransitEngineTest, run against the shared engine on every target
 * (JVM and iOS). Same dates and the same published retrograde windows; see that file for why
 * each assertion exists.
 */
class PlanetaryTransitEngineTest {

    @Test
    fun angularSeparationWrapsAcrossZeroDegrees() {
        assertEquals(2.0, PlanetaryTransitEngine.angularSeparation(359.0, 1.0), 0.0001)
        assertEquals(180.0, PlanetaryTransitEngine.angularSeparation(0.0, 180.0), 0.0001)
        assertEquals(29.0, PlanetaryTransitEngine.angularSeparation(1.0, 30.0), 0.0001)
    }

    private fun jdOf(date: LocalDate): Double =
        PlanetaryTransitEngine.julianDay(date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds())

    private fun planetOn(name: String, year: Int, month: Int, day: Int) =
        PlanetaryTransitEngine.currentPositions(jdOf(LocalDate(year, month, day)))
            .first { it.name == name }

    @Test
    fun mercuryIsRetrogradeMidAprilTwentyTwentyFour() {
        val mercury = planetOn("Mercury", 2024, 4, 12)
        assertTrue(
            mercury.isRetrograde,
            "Mercury must read retrograde on 2024-04-12 (window 1-25 Apr). speed=${mercury.speedDegPerDay}",
        )
        assertTrue(mercury.speedDegPerDay < 0, "Retrograde implies negative speed")
    }

    @Test
    fun mercuryIsRetrogradeMidAugustTwentyTwentyFour() {
        assertTrue(planetOn("Mercury", 2024, 8, 15).isRetrograde)
    }

    @Test
    fun mercuryIsDirectMidJuneTwentyTwentyFour() {
        val mercury = planetOn("Mercury", 2024, 6, 15)
        assertFalse(mercury.isRetrograde, "Mercury must read direct on 2024-06-15. speed=${mercury.speedDegPerDay}")
        assertTrue(mercury.speedDegPerDay > 0)
    }

    @Test
    fun marsIsRetrogradeMidJanuaryTwentyTwentyFive() {
        assertTrue(planetOn("Mars", 2025, 1, 15).isRetrograde)
    }

    @Test
    fun jupiterIsRetrogradeEarlyDecemberTwentyTwentyFour() {
        assertTrue(planetOn("Jupiter", 2024, 12, 1).isRetrograde)
    }

    @Test
    fun sunAndMoonAreNeverRetrograde() {
        var date = LocalDate(2026, 1, 1)
        val end = LocalDate(2027, 1, 1)
        while (date < end) {
            val positions = PlanetaryTransitEngine.currentPositions(jdOf(date))
            assertFalse(positions.first { it.name == "Sun" }.isRetrograde, "Sun must never be retrograde (failed on $date)")
            assertFalse(positions.first { it.name == "Moon" }.isRetrograde, "Moon must never be retrograde (failed on $date)")
            date = date.plus(5, DateTimeUnit.DAY)
        }
    }

    @Test
    fun retrogradeMotionOccursAcrossAYear() {
        var date = LocalDate(2026, 1, 1)
        val end = LocalDate(2027, 1, 1)
        var retrogradeDays = 0
        var sampled = 0
        while (date < end) {
            if (PlanetaryTransitEngine.currentPositions(jdOf(date)).any { it.isRetrograde }) retrogradeDays++
            sampled++
            date = date.plus(5, DateTimeUnit.DAY)
        }
        assertTrue(
            retrogradeDays > sampled / 4,
            "Expected retrograde motion on a substantial share of days, got $retrogradeDays of $sampled",
        )
    }

    @Test
    fun longitudesAreSiderealNotTropical() {
        val sun = planetOn("Sun", 2026, 3, 20)
        assertTrue(sun.longitude in 330.0..342.0, "Sidereal Sun at the equinox should be ~336 deg (Pisces), was ${sun.longitude}")
        assertEquals("Pisces", sun.rashiName)
    }

    @Test
    fun everyPlanetHasAConsistentRashi() {
        PlanetaryTransitEngine.currentPositions().forEach { planet ->
            assertTrue(planet.longitude >= 0.0 && planet.longitude < 360.0, "${planet.name} longitude out of range: ${planet.longitude}")
            assertTrue(planet.rashiIndex in 0..11, "${planet.name} rashi index out of range: ${planet.rashiIndex}")
            assertEquals(planet.rashiIndex, (planet.longitude / 30.0).toInt(), "${planet.name} rashi name must match its index")
        }
    }
}
