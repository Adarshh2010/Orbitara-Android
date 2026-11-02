package com.orbitara.astrology.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.data.moments.MomentEngine
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZonedDateTime
import java.time.ZoneId
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MomentPersonalizationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val profile = UserProfile(birthYear = "2008", birthMonth = 11, birthDay = 2, birthTime = "06:40", birthPlace = "Moment test", gender = "Female", professionalStatus = "Student", coreFocus = "Work")
    @Test fun deviceLocalDateAndAgeFollowTravelAcrossMidnightWithoutUsingBirthplace() {
        val instant = Instant.parse("2026-11-01T20:30:00Z")
        val india = MomentPersonalization.build(context, profile, "reader", ZonedDateTime.ofInstant(instant, ZoneId.of("Asia/Kolkata")))
        val california = MomentPersonalization.build(context, profile, "reader", ZonedDateTime.ofInstant(instant, ZoneId.of("America/Los_Angeles")))
        assertEquals(2, india.day); assertEquals(18, india.age); assertTrue(india.birthday)
        assertEquals(1, california.day); assertEquals(17, california.age); assertFalse(california.birthday)
        assertEquals(MomentEngine.Part.NIGHT, india.part)
        assertEquals(MomentEngine.Part.AFTERNOON, california.part)
        assertEquals(india.moonPhase, california.moonPhase)
        assertEquals(india.retrogrades, california.retrogrades)
    }
    @Test fun tropicalContactsUseCurrentOffsetAndExcludeInvalidNatalPositions() {
        val jd = PlanetaryTransitEngine.julianDay(Instant.parse("2026-11-01T12:00:00Z").toEpochMilli())
        val offset = PlanetaryTransitEngine.ayanamsaAt(jd)
        val live = PlanetaryTransitEngine.LivePlanet("Saturn", "", 10.0, 0, "Aries", false, .03)
        val tropical = PlanetaryTransitEngine.norm360(10.0 + offset)
        val natal = NatalChartData(planets = listOf(PlanetPosition(name = "Sun", longitude = tropical + 90.0), PlanetPosition(name = "Moon", longitude = 0.0), PlanetPosition(name = "Venus", longitude = Double.NaN)))
        assertEquals(listOf(MomentEngine.Contact("Saturn", "Sun", "square")), MomentPersonalization.contacts(listOf(live), natal, jd))
        val wrongFrame = natal.copy(planets = listOf(PlanetPosition(name = "Sun", longitude = 100.0)))
        assertTrue(MomentPersonalization.contacts(listOf(live), wrongFrame, jd).isEmpty())
    }
    @Test fun cachedNoonChartCannotClaimAPersonalContactWithoutReliableBirthTime() {
        val unknown = profile.copy(birthTime = "Don't know")
        ChartCacheManager.saveChart(context, unknown, NatalChartData(planets = listOf(PlanetPosition(name = "Sun", longitude = 320.5))))
        val now = ZonedDateTime.parse("2026-11-01T10:00:00+05:30[Asia/Kolkata]")
        assertTrue(MomentPersonalization.build(context, unknown, "reader", now).contacts.isEmpty())
        val blank = MomentPersonalization.build(context, UserProfile(), "reader", now)
        assertNull(blank.age)
        assertTrue(blank.contacts.isEmpty())
        assertNotNull(blank.moonPhase)
        assertEquals(PlanetaryTransitEngine.moonPhaseName(PlanetaryTransitEngine.julianDay(now.toInstant().toEpochMilli())), blank.moonPhase)
    }
    @Test fun accountHistoryPlansAndDurationDoNotLeakOrReshuffle() {
        context.getSharedPreferences(MomentStore.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        val a = MomentStore(context, "reader-A")
        val now = ZonedDateTime.parse("2026-11-01T10:00:00+05:30[Asia/Kolkata]")
        val c = MomentPersonalization.build(context, profile, "reader-A", now)
        val first = a.plan(c)
        first.forEach { a.shown(it.note.id, c.dayNumber) }
        assertEquals(first, a.plan(c))
        val restored = MomentStore(context, "reader-A")
        assertEquals(first, restored.plan(c))
        assertTrue(a.plan(c.copy(minutes = 1)).all { it.note.minutes <= 1 })
        val b = MomentStore(context, "reader-B")
        assertTrue(b.recent(c.dayNumber).isEmpty())
        assertTrue(a.recent(c.dayNumber - 1).isEmpty())
        assertTrue(a.recent(c.dayNumber + 15).isEmpty())
    }
}
