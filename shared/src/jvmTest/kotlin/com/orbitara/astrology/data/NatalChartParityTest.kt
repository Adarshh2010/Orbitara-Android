package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import com.orbitara.astrology.reference.LocalNatalChart as AndroidNatalChart
import com.orbitara.astrology.reference.westernView as androidWesternView

/**
 * The shared chart caster and Western view against the Android app's own copies, field for
 * field: a reader must get the same chart on either phone.
 */
class NatalChartParityTest {

    private data class Place(val lat: Double, val lon: Double, val offsetMinutes: Int)

    private val places = listOf(
        Place(19.076, 72.8777, 330), // Mumbai
        Place(28.6139, 77.209, 330), // Delhi
        Place(51.5072, -0.1276, 60), // London, summer time
        Place(40.7128, -74.006, -300), // New York
        Place(-33.8688, 151.2093, 600), // Sydney
        Place(64.1466, -21.9426, 0), // Reykjavik
    )

    private val times = listOf("00:00", "06:40", "12:00", "17:25", "23:59")

    @Test
    fun chartsMatchForBirthsFrom1940To2013() {
        var checked = 0
        for (year in 1940..2013 step 3) {
            for (month in listOf(1, 4, 7, 10, 12)) {
                val day = (year * 7 + month * 3) % 28 + 1
                for ((i, place) in places.withIndex()) {
                    val time = times[(year + month + i) % times.size]
                    val shared = LocalNatalChart.cast(
                        LocalDate(year, month, day), time,
                        UtcOffset(hours = place.offsetMinutes / 60, minutes = place.offsetMinutes % 60),
                        place.lat, place.lon,
                    )
                    val android = AndroidNatalChart.cast(
                        java.time.LocalDate.of(year, month, day), time,
                        java.time.ZoneOffset.ofTotalSeconds(place.offsetMinutes * 60),
                        place.lat, place.lon,
                    )
                    assertNotNull(shared)
                    assertNotNull(android)
                    val at = "$year-$month-$day $time at $place"
                    assertSame(android, shared, at)

                    val sharedWestern = shared.westernView(LocalDate(year, month, day))
                    val androidWestern = android.androidWesternView(java.time.LocalDate.of(year, month, day))
                    assertSame(androidWestern, sharedWestern, "western $at")
                    checked++
                }
            }
        }
        assertEquals(25 * 5 * places.size, checked)
    }

    @Test
    fun anUnreadableTimeCastsNothingOnEither() {
        val shared = LocalNatalChart.cast(LocalDate(1999, 1, 14), "not a time", UtcOffset(hours = 5, minutes = 30), 19.0, 72.8)
        val android = AndroidNatalChart.cast(java.time.LocalDate.of(1999, 1, 14), "not a time", java.time.ZoneOffset.ofHoursMinutes(5, 30), 19.0, 72.8)
        assertEquals(android, shared)
    }

    private fun assertSame(android: NatalChartData, shared: NatalChartData, at: String) {
        assertEquals(android.sunSign, shared.sunSign, at)
        assertEquals(android.moonSign, shared.moonSign, at)
        assertEquals(android.ascendant, shared.ascendant, at)
        assertEquals(android.planets.size, shared.planets.size, at)
        for ((a, s) in android.planets.zip(shared.planets)) {
            assertEquals(a, s, "${a.name} $at")
        }
    }
}
