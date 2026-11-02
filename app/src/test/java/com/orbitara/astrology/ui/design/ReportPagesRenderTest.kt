package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.zodiacSigns
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The three report purchase pages, rendered so their bottoms can be checked by eye. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp-xhdpi")
class ReportPagesRenderTest {
    @get:Rule val compose = createComposeRule()

    private val profile = UserProfile(
        name = "Marsh Rivera", birthDay = 8, birthMonth = 3, birthYear = "1996", birthTime = "06:40",
        birthPlace = "London, UK", zodiacSign = zodiacSigns.first { it.name == "Pisces" }, latitude = 51.5, longitude = -0.12,
    )

    @Composable private fun Themed(dark: Boolean, content: @Composable () -> Unit) {
        ThemePreferences.isDarkState.value = dark
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) { MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography, content = content) }
    }

    private fun withProfile(block: () -> Unit) {
        val field = com.orbitara.astrology.data.UserManager::class.java.getDeclaredField("_profileFlow").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val state = field.get(com.orbitara.astrology.data.UserManager) as kotlinx.coroutines.flow.MutableStateFlow<UserProfile?>
        val before = state.value
        state.value = profile
        try { block() } finally { state.value = before }
    }

    @Test fun birthChartPdf() = withProfile {
        val chart = requireNotNull(com.orbitara.astrology.data.LocalNatalChart.cast(
            java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -0.12))
        compose.setContent { Themed(false) {
            com.orbitara.astrology.ui.profile.ChartPrintStudioSheet(profile, chart, "western", 51.5, -0.12, onDismissRequest = {})
        } }
        compose.mainClock.advanceTimeBy(3_000); compose.waitForIdle()
        captureScreenRoboImage("design_renders/report_chart_light.png")
    }

    @Test fun yearAhead() = withProfile {
        compose.setContent { Themed(false) { com.orbitara.astrology.ui.premium.YearForecastPaywall(onDismiss = {}) } }
        compose.mainClock.advanceTimeBy(3_000); compose.waitForIdle()
        captureScreenRoboImage("design_renders/report_year_light.png")
    }

    @Test fun compatibility() = withProfile {
        compose.setContent { Themed(true) { com.orbitara.astrology.ui.premium.CompatibilityReportPaywall(onDismiss = {}) } }
        compose.mainClock.advanceTimeBy(3_000); compose.waitForIdle()
        captureScreenRoboImage("design_renders/report_compat_dark.png")
    }
}
