package com.orbitara.astrology.data

import com.orbitara.astrology.data.readings.ChartStory
import com.orbitara.astrology.data.match.MatchDynamics
import com.orbitara.astrology.reference.chartstory.readings.ChartStory as AndroidStory
import com.orbitara.astrology.reference.chartstory.classicalDignity as androidDignity
import com.orbitara.astrology.reference.chartstory.isGenericInsight as androidGeneric
import com.orbitara.astrology.reference.LocalNatalChart as AndroidCast
import kotlinx.datetime.LocalDate
import kotlinx.datetime.UtcOffset
import kotlinx.serialization.json.*
import kotlin.test.*

class NatalExplorerTest {
    @Test fun everyBigThreeStoryMatchesAndroid() {
        for (name in listOf("Priya Shah", " You ", "  ")) for (sun in MatchDynamics.SIGNS) {
            for (moon in listOf(null) + MatchDynamics.SIGNS) for (rising in listOf(null) + MatchDynamics.SIGNS) {
                val reference = AndroidStory.build(name, sun, moon, rising)!!
                val actual = ChartStory.build(name, sun, moon, rising)!!
                assertEquals(reference.toString(), actual.toString())
                assertEquals(reference.minutes, actual.minutes)
                val bridged = NatalExplorer.story(name, sun, moon, rising)!!
                assertEquals(actual.chapters.map { it.title }, bridged.chapters.map { it.title })
                assertEquals(actual.minutes, bridged.minutes)
                assertTrue(bridged.chapters.all { it.blocks.isNotEmpty() })
            }
        }
        assertNull(NatalExplorer.story("Priya", "unknown", "Aries", "Aries"))
        assertEquals("Aries", NatalExplorer.story("Priya", "  aries ", null, null)?.sun)
    }

    @Test fun sheetDignityAndWrittenReadingRulesMatchAndroid() {
        for (body in listOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn", "Rahu", "Ketu", "Uranus", "Ascendant")) {
            for (sign in 0..11) for (house in 0..12) {
                val p = PlanetPosition(name = body, longitude = sign * 30.0 + 5.75, rasiName = MatchDynamics.SIGNS[sign], house = house)
                assertEquals(androidDignity(p), classicalDignity(p))
                val detail = NatalExplorer.planet(p)
                assertEquals(androidDignity(p), detail.dignity)
                if (house > 0) {
                    val insight = PlanetHouseInterpretations.getInsight(body, house)
                    assertEquals(androidGeneric(insight, house), isGenericInsight(insight, house))
                    assertEquals(!androidGeneric(insight, house), detail.insight != null)
                } else assertNull(detail.insight)
            }
        }
        for (longitude in listOf(0.0, Double.NaN)) {
            assertNull(NatalExplorer.planet(PlanetPosition(name = "Sun", longitude = longitude)).degree)
        }
        assertNull(NatalExplorer.planet(PlanetPosition(name = "Rahu", longitude = 50.0, isRetrograde = true)).motion)
        assertEquals("retrograde", NatalExplorer.planet(PlanetPosition(name = "Mars", longitude = 50.0, isRetrograde = true)).motion)
    }

    @Test fun realChartMatchesAndroidAndAllTwelveHousesAreAccountedFor() {
        val dates = listOf(LocalDate(1988, 6, 18), LocalDate(2000, 2, 29), LocalDate(2024, 11, 3))
        for (date in dates) for (zone in listOf("UTC", "Asia/Kolkata", "America/New_York")) {
            val actual = NatalExplorer.chart("Priya", date.year, date.monthNumber, date.dayOfMonth, "08:45", zone, 28.6, 77.2)!!
            val javaDate = java.time.LocalDate.parse(date.toString())
            val offset = javaDate.atTime(8, 45).atZone(java.time.ZoneId.of(zone)).offset
            val reference = AndroidCast.cast(javaDate, "08:45", offset, 28.6, 77.2)!!.westernView(date)
            assertEquals(reference.planets.filter { it.name != "Ascendant" }.map { it.longitude }, actual.planets.map { it.longitude })
            assertEquals(reference.ascendant, actual.rising)
            assertTrue(actual.hasHouses)
            assertEquals((1..12).toList(), actual.houses.map { it.number })
            assertEquals(actual.planets.size, actual.houses.sumOf { it.planets.size })
            for (h in actual.houses) {
                assertEquals(PlanetHouseInterpretations.getHouseOverview(h.number).summary, h.overview.summary)
                assertEquals(actual.planets.filter { it.house == h.number }.map { it.name }, h.planets)
            }
            assertTrue(actual.angles.zipWithNext().all { (a, b) -> a.orb <= b.orb })
            assertFalse(actual.angles.any { setOf(it.first, it.second) == setOf("Rahu", "Ketu") })
            assertEquals(listOf("Sun", "Moon", "Rising"), actual.introduction.map { it.point })
        }
    }

    @Test fun incompleteBirthDetailsNeverClaimHouses() {
        fun cast(time: String? = "08:45", zone: String? = "Asia/Kolkata", lat: Double? = 28.6, lon: Double? = 77.2) =
            NatalExplorer.chart("Priya", 1988, 6, 18, time, zone, lat, lon)!!
        for (s in listOf(cast(time = "unknown"), cast(time = "24:00"), cast(zone = "bad/zone"), cast(zone = null),
            cast(lat = null), cast(lat = Double.NaN), cast(lat = 91.0), cast(lon = 181.0))) {
            assertFalse(s.hasHouses); assertNull(s.rising); assertNull(s.ascendant)
            assertTrue(s.houses.isEmpty() && s.planets.all { it.house == null && it.insight == null })
            assertNotNull(s.note)
            assertFalse(s.introduction.any { it.point == "Rising" })
        }
        assertTrue(cast(lat = 0.0, lon = 0.0).hasHouses, "Actual coordinates at zero are valid")
        assertNull(NatalExplorer.chart("Priya", 2023, 2, 29, "08:45", "UTC", 0.0, 0.0))
        assertNull(NatalExplorer.chart("Priya", 0, 1, 1, "08:45", "UTC", 0.0, 0.0))
    }

    @Test fun jsonBoundaryContainsEveryStoryBlockAndNoPaidOrNetworkOperation() {
        val raw = NatalExplorer.chartJson("Priya Shah", 1988, 6, 18, "08:45", "Asia/Kolkata", 28.6, 77.2)!!
        val snapshot = Json.parseToJsonElement(raw).jsonObject
        assertEquals(12, snapshot.getValue("houses").jsonArray.size)
        val calculation = snapshot.getValue("calculation").jsonObject
        assertEquals("local", calculation.getValue("origin").jsonPrimitive.content)
        assertEquals("tropical", calculation.getValue("referenceFrame").jsonPrimitive.content)
        assertEquals(ChartCalculation.LOCAL_ENGINE_VERSION, calculation.getValue("engineVersion").jsonPrimitive.content)
        assertTrue(calculation.getValue("calculatedAtMs").jsonPrimitive.long > 0)
        val story = snapshot.getValue("story").jsonObject
        val types = story.getValue("chapters").jsonArray.flatMap { it.jsonObject.getValue("blocks").jsonArray }
            .map { it.jsonObject.getValue("type").jsonPrimitive.content }.toSet()
        assertTrue(types.containsAll(listOf("lead", "paragraph", "facts", "recognise", "sky", "pull", "heading")))
        java.io.File("build/natal-fixtures").mkdirs()
        java.io.File("build/natal-fixtures/chart.json").writeText(raw)
    }

    @Test fun unknownTimeOrZoneCannotInventAMoonPlacement() {
        var changingDays = 0
        for (day in 1..28) {
            val s = NatalExplorer.chart("Priya", 2024, 6, day, "unknown", "Asia/Kolkata", 28.6, 77.2)!!
            if (s.moon == null) {
                changingDays++
                assertFalse(s.planets.any { it.name == "Moon" })
                assertFalse(s.introduction.any { it.point == "Moon" })
                assertFalse(s.angles.any { it.first == "Moon" || it.second == "Moon" })
                assertFalse(s.story!!.chapters.any { it.title.startsWith("Your Moon") })
                assertTrue(s.note!!.contains("Moon sign is not confirmed"))
            }
        }
        assertTrue(changingDays > 0)
        val noZone = NatalExplorer.chart("Priya", 2024, 6, 18, "08:45", null, 28.6, 77.2)!!
        assertNull(noZone.moon)
        assertFalse(noZone.planets.any { it.name == "Moon" })
        assertNotNull(NatalExplorer.chart("Priya", 2024, 6, 18, "08:45", "Asia/Kolkata", null, null)!!.moon,
            "A real birth instant establishes the Moon even when coordinates are missing")
    }
}
