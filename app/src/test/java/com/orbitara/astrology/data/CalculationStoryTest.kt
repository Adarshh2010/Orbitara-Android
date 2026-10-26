package com.orbitara.astrology.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.data.readables.Readable
import com.orbitara.astrology.data.readables.Readables
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CalculationStoryTest {
    @Test fun illustrativeCoordinatesAndSeparationPreserveActualChartGeometry() {
        val east = CalculationStory.projection(0.0)!!
        assertEquals(1.0, east.x, .000001)
        assertEquals(0.0, east.y, .000001)
        val south = CalculationStory.projection(-90.0)!!
        assertEquals(270.0, south.longitude, .000001)
        assertEquals(0.0, south.x, .000001)
        assertEquals(-1.0, south.y, .000001)
        assertEquals(20.0, CalculationStory.separation(350.0, 10.0)!!, .000001)
        assertEquals(20.0, CalculationStory.separation(10.0, 350.0)!!, .000001)
        assertEquals(180.0, CalculationStory.separation(0.0, 180.0)!!, .000001)
        assertNull(CalculationStory.projection(Double.NaN))
        assertNull(CalculationStory.separation(Double.POSITIVE_INFINITY, 0.0))
    }
    @Test fun julianDateMatchesTheJ2000NoonUtcReference() {
        val epoch = Instant.parse("2000-01-01T12:00:00Z").toEpochMilli()
        assertEquals(2451545.0, CalculationStory.julianDay(epoch), .000001)
        assertEquals(PlanetaryTransitEngine.julianDay(epoch), CalculationStory.julianDay(epoch), .000001)
        assertEquals("30.00° = 1 × 30° + 0.00°", CalculationStory.signEquation(30.0))
        assertEquals("359.00° = 11 × 30° + 29.00°", CalculationStory.signEquation(-1.0))
        assertNull(CalculationStory.signEquation(Double.NaN))
        assertEquals("(350.00° + 24.00°) mod 360°\n≈ 14.00°", CalculationStory.longitudeEquation(350.0, 14.0))
        assertNull(CalculationStory.longitudeEquation(Double.NaN, 14.0))
    }
    @Test fun olderSavedChartsGainRealBirthArithmeticWithoutChangingTheirPlanetPositionsOrSource() = kotlinx.coroutines.runBlocking {
        val profile = UserProfile(birthYear = "2000", birthMonth = 1, birthDay = 1,
            birthTime = "12:00 PM", birthPlace = "London, UK")
        val original = NatalChartData(planets = listOf(PlanetPosition(name = "Sun", longitude = 280.5)),
            calculation = ChartCalculation.ephemeris(123L))
        val resolved = CalculationStory.withBirthInputs(profile, original)
        assertEquals(2451545.0, resolved.calculation!!.birthJulianDay!!, .000001)
        assertEquals("ephemeris", resolved.calculation!!.origin)
        assertEquals(123L, resolved.calculation!!.calculatedAtMs)
        assertEquals(original.planets, resolved.planets)
        assertNull(original.calculation!!.birthJulianDay)
    }

    @Test fun sourceAttributionFollowsTheActualCalculationOrigin() {
        assertTrue(CalculationStory.source(ChartCalculation.local()).contains("published NASA JPL orbital elements"))
        assertFalse(CalculationStory.source(ChartCalculation.ephemeris()).contains("NASA"))
        assertFalse(CalculationStory.source(null).contains("NASA"))
    }
    @Test fun resolvedBirthInputsSurviveSerializationAndOldSavedChartsStillLoad() {
        val metadata = ChartCalculation.local().copy(birthJulianDay = 2451545.0, birthUtcOffset = "+05:30",
            birthLatitude = 28.61, birthLongitude = 77.21, usedNoonReference = false)
        assertEquals(metadata, Json.decodeFromString<ChartCalculation>(Json.encodeToString(metadata)))
        val old = Json.decodeFromString<ChartCalculation>("""{"origin":"ephemeris","engineVersion":"ephemeris-service"}""")
        assertNull(old.birthJulianDay)
        assertNull(old.usedNoonReference)
    }
    @Test fun everyPlanetAndHouseHasAnOriginalPracticalExtensionAndReflection() {
        val pages = Readables.ids().mapNotNull { Readables.get(it) }
            .filter { it.kind in listOf(Readable.Kind.PLANET, Readable.Kind.HOUSE) }
        assertEquals(22, pages.size)
        assertEquals(22, pages.map { it.sections.last().body }.distinct().size)
        pages.forEach { page ->
            assertTrue(page.id, page.sections.last().body.split(Regex("\\s+")).size >= 100)
            assertTrue(page.id, page.reflectionPrompt.endsWith("?"))
            assertTrue(page.id, page.sections.size >= 5)
        }
    }
    @Test fun shortcutDismissalSurvivesReloadAndCanBeRestored() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val previous = ProfileReadingShortcut.isHidden(context)
        try {
            ProfileReadingShortcut.setHidden(context, true)
            assertTrue(ProfileReadingShortcut.isHidden(context))
            ProfileReadingShortcut.setHidden(context, false)
            assertFalse(ProfileReadingShortcut.isHidden(context))
        } finally { ProfileReadingShortcut.setHidden(context, previous) }
    }
}
