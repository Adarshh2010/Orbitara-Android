package com.orbitara.astrology.ui.explore

import com.orbitara.astrology.data.SkyHorizon
import com.orbitara.astrology.data.CosmicEventsRepository
import com.orbitara.astrology.data.readables.Readables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class ExploreLiveSkyTest {
    private val newYork = SkyHorizon("New York", 40.714167, -74.006389)
    private val london = SkyHorizon("London", 51.508333, -0.125278)
    private val newYorkZone = ZoneId.of("America/New_York")
    private val instant = Instant.parse("2026-11-21T16:00:40Z")

    @Test fun anUnknownHorizonStillHasTheMoonPlanetsAndNodes() {
        val sky = sampleLiveSky(instant.atZone(ZoneId.of("UTC")), horizon = null)
        assertNull(sky.horizonLabel)
        assertNull(sky.ascendant)
        assertTrue(sky.upNow.isEmpty())
        assertEquals(CLASSICAL_SKY_BODIES + setOf("rahu", "ketu"), sky.planets.map { it.name.lowercase() }.toSet())
        val moon = requireNotNull(sky.moon)
        assertEquals("", moon.placeLabel)
        assertTrue(moonLine(moon, sky.now.toLocalTime()).matches(Regex("\\d+% lit, (waxing|waning)")))
    }

    @Test fun travellingChangesTheHorizonWithoutChangingPlanetPositions() {
        val east = sampleLiveSky(instant.atZone(newYorkZone), newYork)
        val west = sampleLiveSky(instant.atZone(ZoneId.of("Europe/London")), london)
        assertEquals("New York", east.horizonLabel)
        assertEquals("London", west.horizonLabel)
        assertNotEquals(east.ascendant, west.ascendant)
        assertEquals(east.planets.map { it.name to it.longitude }, west.planets.map { it.name to it.longitude })
        assertEquals(east.moon?.illuminatedPercent, west.moon?.illuminatedPercent)
        assertEquals(0, east.now.second)
    }

    @Test fun bothOccurrencesOfARepeatedLocalMinuteUseTheirActualInstant() {
        val overlap = LocalDateTime.of(2026, 11, 1, 1, 30).atZone(newYorkZone)
        val first = sampleLiveSky(overlap.withEarlierOffsetAtOverlap(), newYork)
        val second = sampleLiveSky(overlap.withLaterOffsetAtOverlap(), newYork)
        assertEquals(first.now, second.now)
        assertNotEquals(first.ascendant, second.ascendant)
        assertNotEquals(first.moon?.elongationDeg, second.moon?.elongationDeg)
        val firstMoon = first.planets.first { it.name == "Moon" }.longitude
        val secondMoon = second.planets.first { it.name == "Moon" }.longitude
        assertNotEquals(firstMoon, secondMoon, 0.01)
    }

    @Test fun aPastRiseOrSetIsNotAnnouncedAsUpcoming() {
        val moon = requireNotNull(sampleLiveSky(instant.atZone(newYorkZone), newYork).moon)
        val noon = LocalTime.NOON
        val down = moon.copy(isUpNow = false, moonrise = LocalTime.of(11, 0))
        assertTrue(moonLine(down, noon).endsWith("below the horizon"))
        assertTrue(moonLine(down.copy(moonrise = LocalTime.of(13, 0)), noon).contains(" · rises "))
        val up = moon.copy(isUpNow = true, moonset = LocalTime.of(11, 0))
        assertTrue(moonLine(up, noon).endsWith("up now"))
        assertTrue(moonLine(up.copy(moonset = LocalTime.of(13, 0)), noon).contains(" · sets "))
    }

    @Test fun allNineLiveGuidesAreFreeAndTheSevenBodyStoriesLinkToTheLibrary() {
        val guides = WesternSky.stories(sampleLiveSky(instant.atZone(newYorkZone), newYork).planets)
        assertEquals(CLASSICAL_SKY_BODIES + setOf("rahu", "ketu"), guides.map { it.id }.toSet())
        assertTrue(guides.none { it.isPremium })
        assertEquals(CLASSICAL_SKY_BODIES, guides.filter { Readables.planetId(it.id) != null }.map { it.id }.toSet())
    }

    @Test fun timedEventsKeepTheirInstantWhenThePhoneCrossesMidnight() {
        val event = requireNotNull(CosmicEventsRepository.findById("full_2026-12-24"))
        val losAngeles = ZoneId.of("America/Los_Angeles")
        val kolkata = ZoneId.of("Asia/Kolkata")
        assertEquals(LocalDate.of(2026, 12, 23), event.dateIn(losAngeles))
        assertEquals(LocalDate.of(2026, 12, 24), event.dateIn(kolkata))
        val peak = requireNotNull(preciseEventTime(event))
        for (zone in listOf(losAngeles, kolkata)) {
            assertEquals("in 1 h 15 min", liveWhen(event, peak.minusSeconds(4_500).atZone(zone)))
            assertEquals("in less than a minute", liveWhen(event, peak.minusSeconds(20).atZone(zone)))
            assertEquals("now", liveWhen(event, peak.atZone(zone)))
            assertEquals("earlier today", liveWhen(event, peak.plusSeconds(30).atZone(zone)))
        }
    }

    @Test fun dateBasedEventsDoNotOfferInventedClockTimes() {
        val shower = requireNotNull(CosmicEventsRepository.findById("meteor_geminids_2026"))
        assertNull(preciseEventTime(shower))
        assertEquals(LocalDate.of(2026, 12, 14), shower.dateIn(newYorkZone))
        assertEquals(LocalDate.of(2026, 12, 15), shower.endDateIn(newYorkZone))
        assertEquals("tomorrow", liveWhen(shower, LocalDateTime.of(2026, 12, 13, 23, 30).atZone(newYorkZone)))
        val retrograde = requireNotNull(CosmicEventsRepository.findById("rx_venus_2026-10-03"))
        assertNull(preciseEventTime(retrograde))
        assertEquals("in progress", liveWhen(retrograde, LocalDateTime.of(2026, 10, 19, 12, 0).atZone(newYorkZone)))
    }
}
