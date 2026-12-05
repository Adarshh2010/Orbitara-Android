package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VargaChartsTest {
    private fun sign(lon: Double) = (lon / 30.0).toInt()

    @Test fun navamsaStartsFromEachElementsSign() {
        // Fire from Aries, earth from Capricorn, air from Libra, water from Cancer.
        assertEquals(0, sign(VargaCharts.navamsa(1.0)))        // Aries 1°
        assertEquals(9, sign(VargaCharts.navamsa(31.0)))       // Taurus 1°
        assertEquals(6, sign(VargaCharts.navamsa(61.0)))       // Gemini 1°
        assertEquals(3, sign(VargaCharts.navamsa(91.0)))       // Cancer 1°
        assertEquals(8, sign(VargaCharts.navamsa(29.9)))       // Aries 29°54': ninth part, Sagittarius
        assertEquals(11, sign(VargaCharts.navamsa(359.9)))     // Pisces end: Pisces (vargottama)
    }

    @Test fun dashamsaCountsFromTheSignOrTheNinthFromIt() {
        assertEquals(0, sign(VargaCharts.dashamsa(1.0)))       // Aries, odd: Aries
        assertEquals(9, sign(VargaCharts.dashamsa(29.0)))      // Aries tenth part: Capricorn
        assertEquals(9, sign(VargaCharts.dashamsa(31.0)))      // Taurus, even: ninth from Taurus is Capricorn
        assertEquals(6, sign(VargaCharts.dashamsa(181.0)))     // Libra, odd: Libra
        assertEquals(3, sign(VargaCharts.dashamsa(211.0)))     // Scorpio, even: ninth from it is Cancer
    }

    @Test fun chartsAreMadeOnlyWithHousesAndKeepTheirHousesInStep() {
        val chart = NatalChartData(
            planets = listOf(
                PlanetPosition(name = "Ascendant", longitude = 95.0, rasiName = "Cancer", house = 1),
                PlanetPosition(name = "Moon", longitude = 200.0, rasiName = "Libra", house = 4, nakshatraName = "Swati"),
                PlanetPosition(name = "Venus", longitude = 31.0, rasiName = "Taurus", house = 11),
            ),
            ascendant = "Cancer",
        )
        val moon = VargaCharts.of(chart, VargaCharts.Kind.MOON)!!
        assertEquals("Libra", moon.ascendant)
        assertEquals(1, moon.getPlanet("Moon")!!.house)
        assertEquals(8, moon.getPlanet("Venus")!!.house)
        val d9 = VargaCharts.of(chart, VargaCharts.Kind.NAVAMSA)!!
        d9.planets.forEach { p ->
            val lagna = KundaliChartLayout.ascendantRashi(d9)!!
            assertEquals(p.name, Math.floorMod(sign(p.longitude) - (lagna - 1), 12) + 1, p.house)
            assertEquals("", p.nakshatraName)
        }
        assertNull(VargaCharts.of(chart.copy(planets = chart.planets.drop(1), ascendant = ""), VargaCharts.Kind.NAVAMSA))
        assertTrue(VargaCharts.vargottama(PlanetPosition(name = "Sun", longitude = 359.9)))
    }
}
