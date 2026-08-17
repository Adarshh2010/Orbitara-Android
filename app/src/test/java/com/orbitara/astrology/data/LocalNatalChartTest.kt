package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

class LocalNatalChartTest {

    private val date = LocalDate.of(1992, 7, 18)
    private val offset = ZoneOffset.ofHoursMinutes(5, 30)

    private fun cast(time: String = "14:35"): NatalChartData =
        requireNotNull(
            LocalNatalChart.cast(
                birthDate = date,
                birthTime24 = time,
                utcOffset = offset,
                latitude = 28.6139,
                longitude = 77.2090,
            )
        )

    @Test
    fun `invalid local birth time cannot produce a chart`() {
        assertNull(
            LocalNatalChart.cast(
                birthDate = date,
                birthTime24 = "2:35 PM",
                utcOffset = offset,
                latitude = 28.6139,
                longitude = 77.2090,
            )
        )
    }

    @Test
    fun `cast contains only finite real placements and valid houses`() {
        val chart = cast()
        val names = chart.planets.map { it.name }.toSet()

        assertTrue(
            names.containsAll(
                setOf(
                    "Ascendant", "Sun", "Moon", "Mercury", "Venus", "Mars",
                    "Jupiter", "Saturn", "Rahu", "Ketu",
                )
            )
        )
        chart.planets.forEach { placement ->
            assertTrue("${placement.name} longitude", placement.longitude.isFinite())
            assertTrue("${placement.name} longitude", placement.longitude in 0.0..<360.0)
            assertTrue("${placement.name} house", placement.house in 1..12)
            assertTrue("${placement.name} sign", placement.rasiName in zodiacSigns.map { it.name })
            assertTrue("${placement.name} degree", placement.degree.matches(Regex("\\d{1,2}\\.\\d{2}°")))
        }
        assertEquals(chart.getPlanet("Sun")?.rasiName, chart.sunSign)
        assertEquals(chart.getPlanet("Moon")?.rasiName, chart.moonSign)
        assertEquals(chart.getPlanet("Ascendant")?.rasiName, chart.ascendant)
    }

    @Test
    fun `lunar nodes are opposite and marked retrograde`() {
        val chart = cast()
        val rahu = requireNotNull(chart.getPlanet("Rahu"))
        val ketu = requireNotNull(chart.getPlanet("Ketu"))
        val separation = abs(rahu.longitude - ketu.longitude)

        assertTrue(abs(separation - 180.0) < 1e-8)
        assertTrue(rahu.isRetrograde)
        assertTrue(ketu.isRetrograde)
    }

    @Test
    fun `birth time changes ascendant instead of reusing a sign fallback`() {
        val morning = cast("06:00")
        val evening = cast("18:00")

        assertNotNull(morning.getPlanet("Ascendant"))
        assertNotNull(evening.getPlanet("Ascendant"))
        assertNotEquals(
            morning.getPlanet("Ascendant")?.longitude,
            evening.getPlanet("Ascendant")?.longitude,
        )
    }

    @Test
    fun `summary omits unknown house zero and chart angles are not plottable bodies`() {
        val chart = NatalChartData(
            planets = listOf(
                PlanetPosition(name = "Ascendant", longitude = 12.0, rasiName = "Aries", house = 1),
                PlanetPosition(name = "Sun", longitude = 42.0, rasiName = "Taurus", house = 0),
            ),
            sunSign = "Taurus",
            moonSign = "Cancer",
            ascendant = "Aries",
        )

        assertFalse(chart.getSummary().contains("House 0"))
        assertEquals(listOf("Sun"), chart.plottableBodies().map { it.name })
    }
}
