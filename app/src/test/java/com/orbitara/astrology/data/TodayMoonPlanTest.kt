package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class TodayMoonPlanTest {
    private val zone = ZoneId.of("America/New_York")
    private val newYork = SkyHorizon("New York", 40.7128, -74.006)

    @Test fun samplesSevenCivilEveningsAcrossBothClockChanges() {
        val fixtures = listOf(
            Triple("2026-03-08", "2026-03-09T01:00:00Z", 23L),
            Triple("2026-11-01", "2026-11-02T02:00:00Z", 25L),
        )
        for ((date, utcEvening, hoursFromLastNight) in fixtures) {
            val day = LocalDate.parse(date)
            val plan = TodayMoonPlan(day, zone, newYork)
            assertEquals(Instant.parse(utcEvening), plan.evening())
            assertEquals(hoursFromLastNight, Duration.between(plan.evening(1), plan.evening()).toHours())
            for (back in 0L..6L) {
                val local = plan.evening(back).atZone(zone)
                assertEquals(day.minusDays(back), local.toLocalDate())
                assertEquals(21, local.hour)
            }
        }
    }

    @Test fun historyStartsWithTheExactCardValueAndFollowsTheEveningSign() {
        val day = LocalDate.of(2026, 11, 17)
        val plan = TodayMoonPlan(day, zone, newYork)
        val morning = LocalMoon.at(40.7128, -74.006, zone, day.atTime(8, 0).atZone(zone).toInstant())
        val tonight = plan.sky()
        val nights = plan.history(tonight)
        assertEquals("Aquarius", morning.moonSignWestern)
        assertEquals("Pisces", tonight.moonSignWestern)
        assertEquals("First Quarter", tonight.phaseName)
        assertEquals(56, tonight.illuminatedPercent)
        assertSame(tonight, nights.first())
        assertEquals((0L..6L).map { day.minusDays(it) }, nights.map { it.localDate })
        assertEquals(nights[1], LocalMoon.at(40.7128, -74.006, zone, plan.evening(1), "New York"))
    }

    @Test fun aMissingReferenceKeepsPhaseAndSignWithoutSupplyingAPlace() {
        val day = LocalDate.of(2026, 11, 21)
        val actual = TodayMoonPlan(day, zone, newYork).sky()
        val missing = TodayMoonPlan(day, zone, horizon = null).sky()
        assertEquals("New York", actual.placeLabel)
        assertEquals("", missing.placeLabel)
        assertEquals(actual.illuminatedPercent, missing.illuminatedPercent)
        assertEquals(actual.moonSignWestern, missing.moonSignWestern)
    }

    @Test fun bundledCatalogResolvesNamedZonesAndAliasesWithoutInferringFromOffsets() {
        val relativePath = "src/main/assets/moon_horizons.txt"
        val asset = listOf(File(relativePath), File("app", relativePath)).first { it.isFile }
        val locations = asset.useLines { SkyHorizon.catalog(it) }
        val newYork = locations[zone.id]
        assertEquals(SkyHorizon("New York", 40.714167, -74.006389), newYork)
        assertEquals(newYork, locations["US/Eastern"])
        assertEquals("Kolkata", locations["Asia/Kolkata"]?.label)
        assertEquals(locations["Asia/Kolkata"], locations["Asia/Calcutta"])
        assertEquals(-0.125278, locations["Europe/London"]?.longitude)
        for (unknown in listOf("Etc/UTC", "EST", "GMT+05:30")) assertNull(locations[unknown])
        val invalid = sequenceOf("Bad/Latitude\tCity\tNaN\t10", "Bad/Longitude\tCity\t30\t181", "No/City\t\t0\t0")
        assertTrue(SkyHorizon.catalog(invalid).isEmpty())
    }
}
