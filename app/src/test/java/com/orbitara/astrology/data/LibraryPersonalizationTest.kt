package com.orbitara.astrology.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LibraryPersonalizationTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val profile = UserProfile(birthYear = "1996", birthMonth = 3, birthDay = 8, birthTime = "06:40", birthPlace = "Library test place", zodiacSign = zodiacSigns.first { it.name == "Pisces" })
    private val chart = NatalChartData(planets = listOf(
        PlanetPosition(name = "Sun", longitude = 320.5),
        PlanetPosition(name = "Moon", longitude = 110.3),
        PlanetPosition(name = "Ascendant", longitude = 150.2),
        PlanetPosition(name = "Venus", longitude = 300.1),
        PlanetPosition(name = "Mars", longitude = 0.0, rasiName = "Aries"),
    ))
    @Test fun matchingCacheUsesTheSameTropicalSignsAsTheChartAndRejectsPlaceholders() {
        ChartCacheManager.saveChart(context, profile, chart)
        val picks = LibraryPersonalization.placements(context, profile)
        val view = chart.westernView(profile.birthDateOrNull())
        assertEquals(view.getPlanet("Sun")!!.rasiName, picks["Sun"])
        assertEquals(view.getPlanet("Moon")!!.rasiName, picks["Moon"])
        assertEquals(view.getPlanet("Ascendant")!!.rasiName, picks["Rising"])
        assertEquals(view.getPlanet("Venus")!!.rasiName, picks["Venus"])
        assertFalse("Mars" in picks)
        assertEquals(mapOf("Sun" to "Pisces"), LibraryPersonalization.placements(context, profile.copy(birthTime = "07:40")))
    }
    @Test fun evenACachedNoonChartCannotInventMoonOrRisingWithUnknownTime() {
        val unknown = profile.copy(birthTime = "Don't know")
        ChartCacheManager.saveChart(context, unknown, chart)
        assertEquals(mapOf("Sun" to "Pisces"), LibraryPersonalization.placements(context, unknown))
        assertTrue(LibraryPersonalization.placements(context, UserProfile()).isEmpty())
    }
}
