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
    fun `a birth date reference has no houses or unsupported Moon`() {
        val raw = cast()
        assertTrue(raw.forBirthChart(date, birthTimeUnknown = false).hasReaderHouses())
        for (chart in listOf(
            raw.forBirthChart(date, birthTimeUnknown = true),
            requireNotNull(birthDateReferenceChart(date)),
        )) {
            val western = chart.westernView(date)
            assertNotNull(western.getPlanet("Sun"))
            assertFalse(western.hasReaderHouses())
            assertNull(western.ascendantLongitudeOrNull())
            assertNull(western.getPlanet("Moon"))
            assertTrue(western.moonSign.isEmpty())
            assertTrue(western.planets.all { it.house == 0 })
        }
        assertNull(birthDateReferenceChart(null))
    }

    @Test
    fun `confirming an exact noon birth time can reuse a chart cast at real coordinates`() {
        val chart = cast("12:00")
        val source = requireNotNull(chart.calculation).copy(
            birthLatitude = 28.6139,
            birthLongitude = 77.2090,
            usedNoonReference = true,
        )
        val cached = chart.copy(calculation = source)
        val reading = cached.forBirthChart(date, birthTimeUnknown = false)
        assertTrue(reading.hasReaderHouses())
        assertEquals(false, reading.calculation?.usedNoonReference)
        assertFalse(requireNotNull(birthDateReferenceChart(date)).forBirthChart(date, birthTimeUnknown = false).hasReaderHouses())
    }

    @Test
    fun `a referenced Moon is shown only when its sign holds across the birth day`() {
        var held = 0
        var changed = 0
        for (day in 14..21) {
            val birthDate = LocalDate.of(2024, 6, day)
            fun chartAt(time: String) = requireNotNull(LocalNatalChart.cast(birthDate, time, offset, 28.6139, 77.2090))
            val first = chartAt("00:00").westernView(birthDate).moonSign
            val last = chartAt("23:59").westernView(birthDate).moonSign
            val noon = chartAt("12:00")
            val raw = noon.copy(calculation = ChartCalculation.local().copy(
                usedNoonReference = true,
                birthZoneId = "Asia/Kolkata",
            ))
            val reading = raw.forBirthChart(birthDate, birthTimeUnknown = true).westernView(birthDate)
            assertFalse(reading.hasReaderHouses())
            if (first == last) {
                assertEquals(first, reading.moonSign)
                held++
            } else {
                assertNull(reading.getPlanet("Moon"))
                changed++
            }
        }
        assertTrue(held > 0)
        assertTrue(changed > 0)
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
