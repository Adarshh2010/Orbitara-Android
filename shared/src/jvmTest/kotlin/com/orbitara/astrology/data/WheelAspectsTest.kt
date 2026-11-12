package com.orbitara.astrology.data

import com.orbitara.astrology.reference.aspects.AspectEngine as AndroidAspects
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import kotlinx.serialization.json.*
import java.io.File
import kotlin.test.*

class WheelAspectsTest {
    private fun expected(planets: List<PlanetPosition>): List<WheelAspectFact> =
        AndroidAspects.calculateAspects(planets).filter {
            it.type.name != "CONJUNCTION" &&
                setOf(it.planet1.name.lowercase(), it.planet2.name.lowercase()) != setOf("rahu", "ketu") &&
                it.planet1.withinSignDegreeLabel != null && it.planet2.withinSignDegreeLabel != null
        }.map { WheelAspectFact(it.planet1.name, it.planet2.name, it.type.name.lowercase(), it.orb, it.type.maxOrb) }

    @Test fun realChartsMatchTheActiveAndroidWheelAndRetainEveryDrawableAspect() {
        for (index in 0 until 750) {
            val date = LocalDate(1900 + index % 126, 1 + index % 12, 1 + index % 28)
            val chart = LocalNatalChart.cast(date, "08:45", UtcOffset.ZERO,
                -65.0 + index % 130, -170.0 + index % 340)!!.westernView(date)
            val bodies = chart.plottableBodies().filter { it.longitude.isFinite() && it.longitude != 0.0 }
            val actual = WheelAspects.facts(AspectEngine.calculateAspects(bodies))
            assertEquals(expected(bodies), actual, date.toString())
            assertTrue(actual.zipWithNext().all { (a, b) -> a.orb <= b.orb })
            assertTrue(actual.all { it.orb.isFinite() && it.orb in 0.0..it.maxOrb })
        }
        val chart = NatalExplorer.chart("Priya", 1988, 6, 18, "08:45", "Asia/Kolkata", 28.6, 77.2)!!
        val bodies = chart.planets.map { PlanetPosition(name = it.name, longitude = it.longitude) }
        assertEquals(expected(bodies), chart.wheelAspects)
        assertEquals(chart.wheelAspects,
            Json.decodeFromString<List<WheelAspectFact>>(WheelAspects.currentJson(bodies.map { it.name }, bodies.map { it.longitude })!!))
        File("build/wheel-aspect-fixtures").mkdirs()
        File("build/wheel-aspect-fixtures/chart.json").writeText(NatalExplorer.chartJson("Priya", 1988, 6, 18, "08:45", "Asia/Kolkata", 28.6, 77.2)!!)
    }

    @Test fun exactOrbEdgesWrapAndExcludedPairsMatchTheAndroidRules() {
        fun pair(a: Double, b: Double, first: String = "Sun", second: String = "Moon") =
            Json.decodeFromString<List<WheelAspectFact>>(WheelAspects.currentJson(listOf(first, second), listOf(a, b))!!)
        assertEquals(listOf(WheelAspectFact("Sun", "Moon", "sextile", 0.0, 6.0)), pair(359.0, 59.0))
        for ((difference, kind, limit) in listOf(66.0 to ("sextile" to 6.0),
            83.0 to ("square" to 7.0), 128.0 to ("trine" to 8.0), 172.0 to ("opposition" to 8.0)).map { Triple(it.first, it.second.first, it.second.second) }) {
            val aspect = pair(10.0, 10.0 + difference).single()
            assertEquals(kind, aspect.kind); assertEquals(limit, aspect.orb); assertEquals(limit, aspect.maxOrb)
        }
        for (difference in listOf(66.001, 82.999, 128.001, 171.999)) assertTrue(pair(10.0, 10.0 + difference).isEmpty())
        assertTrue(pair(10.0, 15.0).isEmpty(), "Conjunctions remain in the reader, not the wheel web")
        assertTrue(pair(10.0, 190.0, "Rahu", "Ketu").isEmpty())
        for (name in CHART_ANGLE_NAMES + " ") assertTrue(pair(10.0, 70.0, name, "Moon").isEmpty())
        for (longitude in listOf(0.0, Double.NaN, Double.POSITIVE_INFINITY)) assertTrue(pair(longitude, 70.0).isEmpty())
        assertNull(WheelAspects.currentJson(listOf("Sun"), emptyList()))
    }
}
