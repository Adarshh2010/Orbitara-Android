package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** The reveal's arithmetic against published reference values (Meeus, Astronomical Algorithms). */
class ChartMathTest {

    @Test fun julianDayMatchesJ2000AndMeeusTable7a() {
        assertEquals(2_451_545.0, ChartMath.julianDay(2000, 1, 1.5), 1e-9)
        assertEquals(2_451_545.0, ChartMath.julianDay(LocalDateTime.of(2000, 1, 1, 12, 0)), 1e-9)
        assertEquals(2_436_116.31, ChartMath.julianDay(1957, 10, 4.81), 1e-6) // Meeus example 7.a
        assertEquals(2_446_822.5, ChartMath.julianDay(1987, 1, 27.0), 1e-9)
        assertEquals(2_447_332.0, ChartMath.julianDay(1988, 6, 19.5), 1e-9)
        assertEquals(2_305_447.5, ChartMath.julianDay(1600, 1, 1.0), 1e-9)
    }

    @Test fun januaryAndFebruaryCountAsMonthsThirteenAndFourteen() {
        val jan = ChartMath.julianDayWorking(2000, 1, 1.5)
        assertTrue(jan.shifted)
        assertEquals(1999, jan.year)
        assertEquals(13, jan.month)
        assertEquals(19, jan.a)
        assertEquals(-13, jan.b)
        assertEquals(2_451_545.0, jan.jd, 1e-9)
        val march = ChartMath.julianDayWorking(1996, 3, 14.05)
        assertFalse(march.shifted)
        assertEquals(2_451_558, march.yearTerm)
        assertEquals(122, march.monthTerm)
        assertEquals(march.yearTerm + march.monthTerm + 14.05 + march.b - 1524.5, march.jd, 1e-9)
    }

    @Test fun greenwichSiderealTimeMatchesMeeus12aAnd12b() {
        assertEquals(280.46061837, ChartMath.gmstDeg(ChartMath.J2000), 1e-8)
        // 1987 April 10, 0h UT: 13h 10m 46.3668s.
        assertEquals(197.693195, ChartMath.gmstDeg(2_446_895.5), 1e-5)
        // 1987 April 10, 19:21:00 UT: 8h 34m 57.0896s.
        assertEquals(128.7378734, ChartMath.gmstDeg(ChartMath.julianDay(LocalDateTime.of(1987, 4, 10, 19, 21))), 1e-5)
    }

    @Test fun localSiderealTimeAddsEastLongitudeAndWraps() {
        assertEquals(10.0, ChartMath.lstDeg(350.0, 20.0), 1e-9)
        assertEquals(350.0, ChartMath.lstDeg(10.0, -20.0), 1e-9)
    }

    @Test fun ascendantUsesTheCorrectAtan2FormNotTheDescendant() {
        val asc = ChartMath.ascendantDeg(75.996, 41.9028, 23.4393)
        assertEquals(169.02, asc, 0.01)
        assertEquals(5, ChartMath.signIndex(asc))
        assertEquals("Virgo", ChartMath.signOf(asc))
        // The commonly quoted atan2(−cos θ, …) lands exactly opposite.
        val theta = Math.toRadians(75.996); val phi = Math.toRadians(41.9028); val e = Math.toRadians(23.4393)
        val wrong = ChartMath.norm360(Math.toDegrees(kotlin.math.atan2(-kotlin.math.cos(theta),
            kotlin.math.sin(theta) * kotlin.math.cos(e) + kotlin.math.tan(phi) * kotlin.math.sin(e))))
        assertEquals(180.0, ChartMath.separation(asc, wrong), 0.01)
    }

    @Test fun aDelhiSunriseBirthRisesWithTheSun() {
        // 14 Mar 1996, 06:42 IST (+05:30) = 01:12 UT, 28.61°N 77.21°E. The Sun is near 354° then,
        // and a birth a few minutes after sunrise must have its Ascendant just past it.
        val jd = ChartMath.julianDay(LocalDateTime.of(1996, 3, 14, 1, 12))
        assertEquals(2_450_156.55, jd, 1e-6)
        val gmst = ChartMath.gmstDeg(jd)
        assertEquals(189.9385, gmst, 1e-3)
        val lst = ChartMath.lstDeg(gmst, 77.21)
        assertEquals(267.1485, lst, 1e-3)
        val asc = ChartMath.ascendantDeg(lst, 28.61, ChartMath.obliquityDeg(jd))
        assertEquals(355.93, asc, 0.02)
        assertEquals("Pisces", ChartMath.signOf(asc))
    }

    @Test fun formulaAgreesWithTheEngineThatCastsLocalCharts() {
        val jd = ChartMath.julianDay(LocalDateTime.of(1996, 3, 14, 1, 12))
        val tropical = ChartMath.ascendantDeg(ChartMath.lstDeg(ChartMath.gmstDeg(jd), 77.21), 28.61, ChartMath.obliquityDeg(jd))
        val sidereal = PlanetaryTransitEngine.ascendantSiderealDeg(jd, 28.61, 77.21)
        assertEquals(PlanetaryTransitEngine.ayanamsaAt(jd), ChartMath.norm360(tropical - sidereal), 0.05)
        assertEquals(PlanetaryTransitEngine.ayanamsaAt(jd), ChartMath.lahiriAyanamsaDeg(jd), 1e-9)
    }

    @Test fun lahiriAyanamsaIsAbout24Point2In2026() {
        val ayanamsa = ChartMath.lahiriAyanamsaDeg(ChartMath.julianDay(2026, 6, 1.0))
        assertTrue("$ayanamsa", ayanamsa in 24.15..24.30)
        val perYear = ChartMath.lahiriAyanamsaDeg(ChartMath.J2000 + 365.25) - ChartMath.lahiriAyanamsaDeg(ChartMath.J2000)
        assertEquals(50.3 / 3600.0, perYear, 0.1 / 3600.0)
    }

    @Test fun signsAreThirtyDegreeFloorsFromAries() {
        assertEquals("Aries", ChartMath.signOf(0.0))
        assertEquals("Aries", ChartMath.signOf(29.999))
        assertEquals("Taurus", ChartMath.signOf(30.0))
        assertEquals("Virgo", ChartMath.signOf(169.02))
        assertEquals("Pisces", ChartMath.signOf(359.99))
        assertEquals("Pisces", ChartMath.signOf(-1.0))
        assertEquals("Aries", ChartMath.signOf(360.0))
        assertEquals(11, ChartMath.signIndex(355.93))
        assertEquals("19° 01′", ChartMath.degreeMinutes(169.02))
        assertEquals("29° 59′", ChartMath.degreeMinutes(29.9999))
        assertEquals(1.0, ChartMath.distanceToSignEdge(31.0), 1e-9)
        assertEquals(1.0, ChartMath.distanceToSignEdge(59.0), 1e-9)
    }

    @Test fun displayFormattingIsLocaleStableWithTrueMinus() {
        assertEquals("−1388.45000", ChartMath.fixed(-1388.45, 5))
        assertEquals("28.61°N 77.21°E", ChartMath.coordinates(28.6139, 77.209))
        assertEquals("40.71°N 74.01°W", ChartMath.coordinates(40.7128, -74.006))
    }
}
