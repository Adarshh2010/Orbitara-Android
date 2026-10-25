package com.orbitara.astrology.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ObservatoryCalculationTest {
    @Test fun offlineCityNeverDiscardsAConflictingRegion() {
        assertEquals("Europe/London", GeoLocationProvider.offlineCityFor("London, UK")?.zoneId)
        assertNull(GeoLocationProvider.offlineCityFor("London, Ontario, Canada"))
        assertNull(GeoLocationProvider.offlineCityFor("York"))
        assertEquals("Asia/Kolkata", GeoLocationProvider.offlineCityFor("Mumbai, India")?.zoneId)
    }
    @Test fun signedSubHourOffsetAndNonLatinLocaleRemainIsoCompatible() {
        val previous = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ar-EG"))
            assertEquals("-00:30", GeoLocationProvider.formatOffset(-1800))
            assertEquals("+05:45", GeoLocationProvider.formatOffset(20700))
        } finally { java.util.Locale.setDefault(previous) }
    }
    @Test fun birthOffsetsUseHistoricalRulesAndSeparateCacheEntries() = runBlocking {
        val january = LocalDateTime.of(1996, 1, 12, 6, 40)
        val july = january.withMonth(7)
        assertEquals("+00:00", GeoLocationProvider.getCoordinates("London, UK", january)?.timezoneOffset)
        assertEquals("+01:00", GeoLocationProvider.getCoordinates("London, UK", july)?.timezoneOffset)
        assertEquals("-05:00", GeoLocationProvider.getCoordinates("New York, NY, USA", january)?.timezoneOffset)
        assertEquals("-04:00", GeoLocationProvider.getCoordinates("New York, NY, USA", july)?.timezoneOffset)
        assertNotEquals(GeoLocationProvider.locationCacheKey("London, UK", january), GeoLocationProvider.locationCacheKey("London, UK", july))
    }

    @Test fun resolvedBirthLocationSurvivesAStorageRoundTrip() {
        ChartCacheManager.initialize(ApplicationProvider.getApplicationContext())
        val key = GeoLocationProvider.locationCacheKey("A resolved village", LocalDateTime.of(1992, 8, 9, 16, 20))
        val location = GeoCoordinates(48.123, 11.456, "+02:00")
        ChartCacheManager.saveLocation(key, location)
        assertEquals(location, ChartCacheManager.savedLocation(key))
    }

    @Test fun savedChartPreservesItsCalculationOriginAndChangesWithBirthDetails() {
        ChartCacheManager.initialize(ApplicationProvider.getApplicationContext())
        val profile = UserProfile(birthYear = "1996", birthMonth = 3, birthDay = 8,
            birthTime = "06:40", birthPlace = "London, UK")
        val chart = NatalChartData(planets = listOf(PlanetPosition(name = "Sun", longitude = 320.5, degree = "20.5°")),
            calculation = ChartCalculation.ephemeris(123456789L))
        ChartCacheManager.persist(profile, chart)
        assertEquals(chart.calculation, ChartCacheManager.restore(profile)?.calculation)
        assertNull(ChartCacheManager.restore(profile.copy(birthTime = "07:40")))
    }

    @Test fun existingChartsWithoutMetadataRemainReadable() {
        val chart = Json.decodeFromString<NatalChartData>("""{"sunSign":"Pisces","planets":[]}""")
        assertEquals("Pisces", chart.sunSign)
        assertNull(chart.calculation)
    }

    @Test fun oldLocalLunarCalculationsAreRecomputedWhileServiceChartsRemainReusable() {
        ChartCacheManager.initialize(ApplicationProvider.getApplicationContext())
        val profile = UserProfile(birthYear = "1995", birthMonth = 4, birthDay = 7, birthTime = "03:40", birthPlace = "London, UK")
        val chart = NatalChartData(planets = listOf(PlanetPosition(name = "Sun", longitude = 12.5)),
            calculation = ChartCalculation.local().copy(engineVersion = "kepler-meeus-1"))
        ChartCacheManager.persist(profile, chart)
        assertNull(ChartCacheManager.restore(profile))
        assertTrue(ChartCalculation.ephemeris().isReusable())
        assertTrue(ChartCalculation.local().isReusable())
    }

    @Test fun liveSkyHasRealPositionsWithoutAProfileOrNetwork() = runBlocking {
        LiveSkyRepository.invalidateCache()
        val state = LiveSkyRepository.currentSky(null)
        assertTrue(state is LiveSkyState.Live)
        state as LiveSkyState.Live
        assertEquals(LiveSkyState.Source.ON_DEVICE, state.source)
        assertTrue(state.planets.size >= 7)
        assertTrue(state.planets.all { it.longitude.isFinite() && it.rasiName.isNotBlank() })
        assertTrue(state.computedAtMs > 0)
    }
}
