package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Tests for [PlanetaryTransitEngine]'s geocentric positions and retrograde detection.
 *
 * ## What these guard
 *
 * The engine previously computed planet longitudes as a mean longitude advancing at a fixed
 * daily rate. That made `speedDegPerDay` a positive constant, so `isRetrograde` was
 * permanently false for Mercury through Saturn and the RETROGRADE_STATION / DIRECT_STATION
 * events could not fire at all. Nothing failed; the feature was simply absent, and the
 * notification templates written for it were unreachable.
 *
 * A unit test is the only practical way to keep that from returning. Retrograde windows are
 * published facts about real dates, so they can be asserted directly — and any future change
 * that reintroduces a heliocentric-only formula fails here immediately rather than being
 * discovered by a user who notices the app never mentions Mercury retrograde.
 *
 * Dates are taken mid-window rather than near a station, because a simplified Keplerian model
 * is accurate to a day or so at the turning points and asserting on a boundary would make
 * these flaky for no benefit.
 */
class PlanetaryTransitEngineTest {

    @Test
    fun `angular separation wraps across zero degrees`() {
        assertEquals(2.0, PlanetaryTransitEngine.angularSeparation(359.0, 1.0), 0.0001)
        assertEquals(180.0, PlanetaryTransitEngine.angularSeparation(0.0, 180.0), 0.0001)
        assertEquals(29.0, PlanetaryTransitEngine.angularSeparation(1.0, 30.0), 0.0001)
    }

    private fun jdOf(year: Int, month: Int, day: Int): Double =
        PlanetaryTransitEngine.julianDay(
            LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )

    private fun planetOn(name: String, year: Int, month: Int, day: Int) =
        PlanetaryTransitEngine.currentPositions(jdOf(year, month, day))
            .first { it.name == name }

    // ── Retrograde detection ──────────────────────────────────────────────────

    /**
     * Mercury retrograde, 1–25 April 2024. Sampled at the 12th, well inside the window.
     *
     * This is the assertion that would have failed before the engine was rewritten, and it
     * is the one that matters most commercially: Mercury retrograde is the transit the
     * general public actually knows by name.
     */
    @Test
    fun mercuryIsRetrogradeMidAprilTwentyTwentyFour() {
        val mercury = planetOn("Mercury", 2024, 4, 12)
        assertTrue(
            "Mercury must read retrograde on 2024-04-12 (window 1-25 Apr). " +
                "speed=${mercury.speedDegPerDay}",
            mercury.isRetrograde
        )
        assertTrue("Retrograde implies negative speed", mercury.speedDegPerDay < 0)
    }

    /** Mercury retrograde again, 5–28 August 2024. A second window, different geometry. */
    @Test
    fun mercuryIsRetrogradeMidAugustTwentyTwentyFour() {
        assertTrue(planetOn("Mercury", 2024, 8, 15).isRetrograde)
    }

    /**
     * Mercury direct in mid-June 2024, between the April and August retrogrades.
     *
     * The complement of the tests above. Without it, an implementation that reported
     * everything as retrograde would pass the retrograde assertions and still be wrong.
     */
    @Test
    fun mercuryIsDirectMidJuneTwentyTwentyFour() {
        val mercury = planetOn("Mercury", 2024, 6, 15)
        assertFalse(
            "Mercury must read direct on 2024-06-15. speed=${mercury.speedDegPerDay}",
            mercury.isRetrograde
        )
        assertTrue(mercury.speedDegPerDay > 0)
    }

    /** Mars retrograde, 7 December 2024 to 23 February 2025. Sampled mid-January. */
    @Test
    fun marsIsRetrogradeMidJanuaryTwentyTwentyFive() {
        assertTrue(planetOn("Mars", 2025, 1, 15).isRetrograde)
    }

    /** Jupiter retrograde, 9 October 2024 to 4 February 2025. Sampled at the start of December. */
    @Test
    fun jupiterIsRetrogradeEarlyDecemberTwentyTwentyFour() {
        assertTrue(planetOn("Jupiter", 2024, 12, 1).isRetrograde)
    }

    /**
     * The Sun and Moon are never retrograde as seen from Earth.
     *
     * Sampled across a full year because this must hold on every date, not on a convenient
     * one. An app that claims the Sun is retrograde has discredited itself with any reader
     * who knows the subject.
     */
    @Test
    fun sunAndMoonAreNeverRetrograde() {
        var date = LocalDate.of(2026, 1, 1)
        val end = LocalDate.of(2027, 1, 1)
        while (date.isBefore(end)) {
            val positions = PlanetaryTransitEngine.currentPositions(
                jdOf(date.year, date.monthValue, date.dayOfMonth)
            )
            assertFalse(
                "Sun must never be retrograde (failed on $date)",
                positions.first { it.name == "Sun" }.isRetrograde
            )
            assertFalse(
                "Moon must never be retrograde (failed on $date)",
                positions.first { it.name == "Moon" }.isRetrograde
            )
            date = date.plusDays(5)
        }
    }

    /**
     * At least one planet is retrograde on most days, and retrogrades do occur across a year.
     *
     * A coarse liveness check on the whole mechanism: with five planets that each spend a
     * meaningful fraction of the year retrograde, a year with zero retrograde days means the
     * calculation has regressed to a monotonic formula again.
     */
    @Test
    fun retrogradeMotionOccursAcrossAYear() {
        var date = LocalDate.of(2026, 1, 1)
        val end = LocalDate.of(2027, 1, 1)
        var retrogradeDays = 0
        var sampled = 0
        while (date.isBefore(end)) {
            val any = PlanetaryTransitEngine.currentPositions(
                jdOf(date.year, date.monthValue, date.dayOfMonth)
            ).any { it.isRetrograde }
            if (any) retrogradeDays++
            sampled++
            date = date.plusDays(5)
        }
        assertTrue(
            "Expected retrograde motion on a substantial share of days, got " +
                "$retrogradeDays of $sampled",
            retrogradeDays > sampled / 4
        )
    }

    // ── Sidereal frame ────────────────────────────────────────────────────────

    /**
     * Longitudes are sidereal, matching the natal charts transits are compared against.
     *
     * Checked by the Sun, whose tropical longitude on the March equinox is 0° by definition.
     * Sidereal it must therefore sit near 336°, one ayanamsa short of Aries — currently in
     * Pisces. If this ever reads near 0° the engine has reverted to tropical, which silently
     * breaks both the rashi names in notification copy and the natal-aspect orb.
     */
    @Test
    fun longitudesAreSiderealNotTropical() {
        val sun = planetOn("Sun", 2026, 3, 20)
        assertTrue(
            "Sidereal Sun at the equinox should be ~336 deg (Pisces), was ${sun.longitude}",
            sun.longitude in 330.0..342.0
        )
        assertEquals("Pisces", sun.rashiName)
    }

    /** Every planet must land in a valid rashi with a matching index. */
    @Test
    fun everyPlanetHasAConsistentRashi() {
        PlanetaryTransitEngine.currentPositions().forEach { planet ->
            assertTrue(
                "${planet.name} longitude out of range: ${planet.longitude}",
                planet.longitude >= 0.0 && planet.longitude < 360.0
            )
            assertTrue(
                "${planet.name} rashi index out of range: ${planet.rashiIndex}",
                planet.rashiIndex in 0..11
            )
            assertEquals(
                "${planet.name} rashi name must match its index",
                planet.rashiIndex,
                (planet.longitude / 30.0).toInt()
            )
        }
    }
}
