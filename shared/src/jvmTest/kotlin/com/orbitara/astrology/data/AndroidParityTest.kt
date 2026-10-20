package com.orbitara.astrology.data

import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import com.orbitara.astrology.reference.LocalMoon as AndroidMoon
import com.orbitara.astrology.reference.PlanetaryTransitEngine as AndroidEngine

/**
 * The shared engine against the Android app's own copy (compiled in by the build's
 * androidReferenceSources task), value for value.
 *
 * Exact equality, not a tolerance: on the JVM the port must produce the same doubles, because
 * the only changes were the date types and the angle helpers, which use the JDK's constants. Any
 * difference here means the port changed the maths.
 */
class AndroidParityTest {

    private val start = 2_447_892.5 // 1990-01-01
    private val end = 2_466_154.5 // 2040-01-01

    @Test
    fun planetPositionsMatchFrom1990To2040() {
        var jd = start
        while (jd < end) {
            val shared = PlanetaryTransitEngine.currentPositions(jd)
            val android = AndroidEngine.currentPositions(jd)
            assertEquals(android.size, shared.size)
            for ((s, a) in shared.zip(android)) {
                assertEquals(a.name, s.name)
                assertEquals(a.longitude, s.longitude, "${a.name} at jd $jd")
                assertEquals(a.speedDegPerDay, s.speedDegPerDay, "${a.name} speed at jd $jd")
                assertEquals(a.rashiName, s.rashiName)
                assertEquals(a.isRetrograde, s.isRetrograde)
            }
            jd += 2.75
        }
    }

    @Test
    fun ascendantsMatchForCitiesAcrossTheGlobe() {
        val places = listOf(28.61 to 77.21, 51.51 to -0.13, 40.71 to -74.01, -33.87 to 151.21, 19.08 to 72.88)
        var jd = start
        while (jd < end) {
            for ((lat, lon) in places) {
                assertEquals(
                    AndroidEngine.ascendantSiderealDeg(jd, lat, lon),
                    PlanetaryTransitEngine.ascendantSiderealDeg(jd, lat, lon),
                    "ascendant at jd $jd ($lat, $lon)",
                )
            }
            jd += 37.3
        }
    }

    @Test
    fun moonMatchesForEveryPlaceAndZone() {
        val places = listOf(
            Triple(28.61, 77.21, "Asia/Kolkata"),
            Triple(51.51, -0.13, "Europe/London"),
            Triple(40.71, -74.01, "America/New_York"),
            Triple(-33.87, 151.21, "Australia/Sydney"),
            Triple(64.15, -21.94, "Atlantic/Reykjavik"),
        )
        var ms = 1_704_067_200_000L // 2024-01-01T00:00Z
        val endMs = 1_861_920_000_000L // 2029-01-01T00:00Z
        while (ms < endMs) {
            for ((lat, lon, zone) in places) {
                val s = LocalMoon.at(lat, lon, TimeZone.of(zone), Instant.fromEpochMilliseconds(ms))
                val a = AndroidMoon.at(lat, lon, ZoneId.of(zone), java.time.Instant.ofEpochMilli(ms))
                val at = "$zone at $ms"
                assertEquals(a.localDate.toString(), s.localDate.toString(), at)
                assertEquals(a.illuminatedPercent, s.illuminatedPercent, at)
                assertEquals(a.illuminatedFraction, s.illuminatedFraction, at)
                assertEquals(a.ageDays, s.ageDays, at)
                assertEquals(a.phaseName, s.phaseName, at)
                assertEquals(a.altitudeDeg, s.altitudeDeg, at)
                assertEquals(a.brightLimbTiltDeg, s.brightLimbTiltDeg, at)
                assertEquals(a.moonrise?.toString(), s.moonrise?.toString()?.take(5), "rise $at")
                assertEquals(a.moonset?.toString(), s.moonset?.toString()?.take(5), "set $at")
                assertEquals(a.moonRashi, s.moonRashi, at)
                assertEquals(a.moonSignWestern, s.moonSignWestern, at)
            }
            ms += 3L * 86_400_000L + 7L * 3_600_000L
        }
    }

    @Test
    fun signStaysAndIngressesMatch() {
        val atMs = 1_790_000_000_000L
        val sharedStays = PlanetaryTransitEngine.signStays(listOf("Jupiter", "Saturn", "Mars"), atMs)
        val androidStays = AndroidEngine.signStays(listOf("Jupiter", "Saturn", "Mars"), atMs)
        assertEquals(androidStays.size, sharedStays.size)
        for ((s, a) in sharedStays.zip(androidStays)) {
            assertEquals(a.planet, s.planet)
            assertEquals(a.rashiName, s.rashiName)
            assertEquals(a.enteredOn?.toString(), s.enteredOn?.toString())
            assertEquals(a.leavesOn?.toString(), s.leavesOn?.toString())
            assertEquals(a.leavesWhileRetrograde, s.leavesWhileRetrograde)
        }
        val sharedIngresses = PlanetaryTransitEngine.ingressesAhead(years = 12, atMs = atMs)
        val androidIngresses = AndroidEngine.ingressesAhead(years = 12, atMs = atMs)
        assertEquals(
            androidIngresses.map { "${it.planet} ${it.rashiName} ${it.on} ${it.retrograde}" },
            sharedIngresses.map { "${it.planet} ${it.rashiName} ${it.on} ${it.retrograde}" },
        )
    }
}
