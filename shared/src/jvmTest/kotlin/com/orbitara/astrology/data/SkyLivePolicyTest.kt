package com.orbitara.astrology.data

import com.orbitara.astrology.reference.LocalMoon as AndroidMoon
import java.io.File
import kotlinx.datetime.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Instant
import kotlin.test.*

class SkyLivePolicyTest {
    private val hour = 3_600_000L
    @Test fun horizonInstantsPreserveAndroidClockValuesAcrossDstAndPolarDates() {
        for (zoneId in listOf("UTC", "Asia/Kolkata", "America/New_York", "Europe/London")) {
            val zone = TimeZone.of(zoneId)
            for (day in listOf("2026-03-08", "2026-03-29", "2026-10-25", "2026-11-01")) for (lat in listOf(-80.0, 0.0, 28.6, 80.0)) {
                val date = LocalDate.parse(day)
                val instant = date.atTime(12, 0).toInstant(zone)
                val current = LocalMoon.at(lat, 77.2, zone, instant)
                val reference = AndroidMoon.at(lat, 77.2, java.time.ZoneId.of(zoneId), java.time.Instant.ofEpochMilli(instant.toEpochMilliseconds()))
                assertEquals(reference.moonrise?.toString(), current.moonrise?.toString()); assertEquals(reference.moonset?.toString(), current.moonset?.toString())
                assertEquals(reference.phaseName, current.phaseName); assertEquals(reference.illuminatedPercent, current.illuminatedPercent)
                val (rise, set) = LocalMoon.horizonCrossings(date, zone, lat, 77.2)
                assertEquals(current.moonrise, rise?.toLocalDateTime(zone)?.time)
                assertEquals(current.moonset, set?.toLocalDateTime(zone)?.time)
                for (crossing in listOfNotNull(rise, set)) {
                    assertTrue(crossing >= date.atStartOfDayIn(zone))
                    assertTrue(crossing <= date.plus(DatePeriod(days = 1)).atStartOfDayIn(zone))
                }
            }
        }
    }
    @Test fun moonSnapshotsKeepUnknownHorizonHonestAndNextClockWithinTheWatch() {
        val now = Instant.parse("2026-10-26T12:00:00Z").toEpochMilliseconds()
        val output = mutableListOf<SkyLiveSnapshot>()
        for (zone in listOf("UTC", "Asia/Kolkata", "America/New_York")) for (lat in listOf(null, 0.0, 28.6, 80.0, Double.NaN, 91.0)) {
            val result = SkyLivePolicy.snapshot("moon", lat, 77.2, zone, now, now + 8 * hour)!!
            assertTrue(result.percent in 0..100)
            assertTrue(result.validUntil > now && result.validUntil <= now + hour)
            if (lat == null || !lat.isFinite() || lat > 90) { assertNull(result.momentAt); assertTrue(result.status.contains("unavailable")) }
            if (result.momentAt != null) assertTrue(result.momentAt in (now + 1)..result.endsAt)
            assertTrue(Json.encodeToString(result).toByteArray().size < 2000)
            output += result
        }
        assertNull(SkyLivePolicy.snapshot("moon", null, null, "invalid/zone", now, now + hour))
        assertNull(SkyLivePolicy.snapshot("moon", null, null, "UTC", now, now + 9 * hour))
        assertNull(SkyLivePolicy.snapshot("moon", null, null, "UTC", now, now))
        assertNull(SkyLivePolicy.snapshot("unknown", null, null, "UTC", now, now + hour))
        fixtures("moon", output)
    }
    @Test fun trueEventMomentsNeverBecomeLocalMidnightCountdowns() {
        val event = CosmicEventsRepository.findById("full_2026-10-26")!!
        val peak = 1792987904000L
        assertEquals(peak, event.startEpochMs); assertNull(event.endEpochMs)
        val output = mutableListOf<SkyLiveSnapshot>()
        for (zone in listOf("UTC", "Asia/Kolkata", "America/Los_Angeles", "Pacific/Auckland")) {
            val before = SkyLivePolicy.snapshot(event.id, null, null, zone, peak - hour, peak + 7 * hour)!!
            assertEquals(peak, before.momentAt); assertEquals("Peak", before.momentLabel)
            assertEquals(peak, before.validUntil); assertFalse(before.dateOnly)
            val after = SkyLivePolicy.snapshot(event.id, null, null, zone, peak + 1, peak + 2 * hour)!!
            assertEquals("Peak reached", after.status); assertNull(after.momentAt)
            assertEquals(peak + hour, after.endsAt)
            assertNull(SkyLivePolicy.snapshot(event.id, null, null, zone, peak + hour, peak + 2 * hour))
            assertNull(SkyLivePolicy.snapshot(event.id, null, null, zone, peak - 9 * hour, peak - hour))
            output += before; output += after
        }
        fixtures("moments", output)
    }
    @Test fun longWindowsExpireAtTheWatchLimitAndPeakNightsNeverInventExactTimes() {
        val output = mutableListOf<SkyLiveSnapshot>()
        val mercury = CosmicEventsRepository.findById("rx_mercury_2026-10-24")!!
        val now = mercury.startEpochMs!! + hour
        val ongoing = SkyLivePolicy.snapshot(mercury.id, null, null, "UTC", now, now + 8 * hour)!!
        assertEquals("Window in progress", ongoing.status); assertNull(ongoing.momentAt)
        assertEquals(mercury.endEpochMs, ongoing.secondaryAt); assertEquals(now + 8 * hour, ongoing.endsAt)
        output += ongoing
        val nearEnd = mercury.endEpochMs!! - hour
        val closing = SkyLivePolicy.snapshot(mercury.id, null, null, "UTC", nearEnd, nearEnd + 8 * hour)!!
        assertEquals(mercury.endEpochMs, closing.momentAt); assertEquals("Window ends", closing.momentLabel)
        output += closing
        val night = CosmicEventsRepository.findById("meteor_orionids_2026")!!
        assertNull(night.startEpochMs); assertNull(night.endEpochMs)
        for (zoneId in listOf("Asia/Kolkata", "America/New_York")) {
            val local = night.date.atTime(20, 0).toInstant(TimeZone.of(zoneId)).toEpochMilliseconds()
            val result = SkyLivePolicy.snapshot(night.id, null, null, zoneId, local, local + 8 * hour)!!
            assertTrue(result.dateOnly); assertNull(result.momentAt); assertTrue(result.status.contains("exact time unavailable"))
            output += result
        }
        fixtures("windows", output)
    }
    private fun fixtures(name: String, snapshots: List<SkyLiveSnapshot>) {
        File("build/sky-live-fixtures").mkdirs()
        File("build/sky-live-fixtures/$name.json").writeText(Json { encodeDefaults = true }.encodeToString(snapshots))
    }
    @Test fun repeatedDstClockHourRetainsTheSecondInstantInsteadOfPickingTheFirst() {
        val zone = TimeZone.of("America/New_York")
        val day = LocalDate(2026, 11, 1)
        val crossing = assertNotNull((-180..180 step 5).asSequence().flatMap { longitude ->
            val (rise, set) = LocalMoon.horizonCrossings(day, zone, 40.7, longitude.toDouble())
            listOfNotNull(rise, set).asSequence()
        }.firstOrNull { it.toLocalDateTime(zone).time.hour == 1 && zone.offsetAt(it).totalSeconds == -5 * 3600 })
        val reconstructedFromClock = crossing.toLocalDateTime(zone).toInstant(zone)
        assertEquals(hour, crossing.toEpochMilliseconds() - reconstructedFromClock.toEpochMilliseconds(),
            "A repeated local clock value would choose the earlier crossing unless its original instant is retained")
    }
    @Test fun cachedCatalogueDatesFollowTheNewPhoneZoneButPeakNightsDoNotShift() {
        val original = java.util.TimeZone.getDefault()
        val full = CosmicEventsRepository.findById("full_2026-10-26")!!
        val retrograde = CosmicEventsRepository.findById("rx_mercury_2026-10-24")!!
        val night = CosmicEventsRepository.findById("meteor_orionids_2026")!!
        val nightDate = night.date
        val dates = mutableSetOf<LocalDate>()
        try {
            for (zoneId in listOf("America/Los_Angeles", "Pacific/Auckland")) {
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zoneId))
                val zone = TimeZone.currentSystemDefault()
                val expected = Instant.fromEpochMilliseconds(full.startEpochMs!!).toLocalDateTime(zone).date
                assertEquals(expected, full.date); dates += full.date
                assertEquals(Instant.fromEpochMilliseconds(retrograde.endEpochMs!!).toLocalDateTime(zone).date, retrograde.endDate)
                assertEquals(nightDate, night.date)
            }
            assertEquals(2, dates.size)
        } finally { java.util.TimeZone.setDefault(original) }
    }
    @Test fun everyCatalogueEntryOffersAnHonestWatchInsideItsOwnWindow() {
        val snapshots = CosmicEventsRepository.allEvents.map { event ->
            val exact = event.startEpochMs
            val now = exact?.minus(hour) ?: event.date.atTime(20, 0).toInstant(TimeZone.UTC).toEpochMilliseconds()
            val snapshot = assertNotNull(SkyLivePolicy.snapshot(event.id, null, null, "UTC", now, now + 8 * hour), event.id)
            assertEquals(event.title, snapshot.title)
            assertEquals(exact == null, snapshot.dateOnly)
            if (exact == null) assertNull(snapshot.momentAt) else assertEquals(exact, snapshot.momentAt)
            assertTrue(snapshot.validUntil > now && snapshot.validUntil <= snapshot.endsAt)
            snapshot
        }
        assertEquals(CosmicEventsRepository.EventType.entries.toSet(), CosmicEventsRepository.allEvents.map { it.type }.toSet())
        fixtures("catalogue", snapshots)
    }
}
