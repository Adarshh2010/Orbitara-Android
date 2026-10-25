package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Independent JPL Horizons DE441/planetary ephemeris fixtures, not engine-generated values.
 * Quantity 31: geocentric apparent ecliptic-of-date longitude; source requests are archived
 * in docs/qa/horizons-2026-10-23. The approximation omits full apparent-place corrections.
 */
class ObservatoryAccuracyTest {
    @Test fun mathematicalPositionsStayWithinPublishedProductResolutionAcrossFiveEpochs() {
        val resource = requireNotNull(javaClass.getResourceAsStream("/horizons-geocentric.csv"))
        val rows = resource.bufferedReader().use { it.readLines().drop(1).filter(String::isNotBlank) }
        assertEquals(35, rows.size)
        val maxima = linkedMapOf<String, Double>()
        val failures = mutableListOf<String>()
        for (row in rows) {
            val (date, name, longitude) = row.split(',')
            val instant = LocalDate.parse(date).atStartOfDay().toInstant(ZoneOffset.UTC)
            val jd = PlanetaryTransitEngine.julianDay(instant.toEpochMilli())
            val actual = requireNotNull(PlanetaryTransitEngine.tropicalLongitudeOf(name, jd))
            val error = PlanetaryTransitEngine.angularSeparation(longitude.toDouble(), actual)
            maxima[name] = maxOf(maxima[name] ?: 0.0, error)
            val bound = when (name) { "Sun" -> .04; "Moon" -> .15; else -> .4 }
            if (error > bound) failures += "$date $name differs from Horizons by $error degrees (bound $bound)"
        }
        println("Horizons fixture maximum errors (degrees): $maxima")
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
