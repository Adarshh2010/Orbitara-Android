package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.CalculationMethodologySheet
import com.orbitara.astrology.ui.onboarding.BigThreeRevealView
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Phone-sized renders of the reader's focus line after the Big Three and the method page's reader results. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class ShowcaseRenderTest {
    @get:Rule val compose = createComposeRule()

    private val profile = UserProfile(name = "Asha", birthDay = 14, birthMonth = 3, birthYear = "1996", birthTime = "06:42",
        birthPlace = "Delhi, India", coreFocus = "Love & that one person")
    private val chart = NatalChartData(
        planets = listOf(
            PlanetPosition(name = "Sun", longitude = 329.5, rasiName = "Aquarius"),
            PlanetPosition(name = "Moon", longitude = 100.0, rasiName = "Cancer"),
            PlanetPosition(name = "Venus", longitude = 0.4, rasiName = "Aries"),
            PlanetPosition(name = "Ascendant", longitude = 332.13, rasiName = "Pisces"),
        ),
        calculation = ChartCalculation.ephemeris().copy(birthJulianDay = 2_450_156.55, birthUtcOffset = "+05:30",
            birthLatitude = 28.61, birthLongitude = 77.21),
    )

    @Composable private fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false)) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }

    @Test fun focusLineAfterTheBigThree() {
        val facts = ChartReveal.facts(profile, null, null, null, chart)
        val line = ReaderFocus.line(profile.coreFocus, chart, facts.birthDate)!!
        compose.setContent { Theme(dark = false) { BigThreeRevealView(BigThreeReading.from(facts), facts, onComplete = {}, focusLine = line) } }
        compose.onNodeWithText(line.body).performScrollTo()
        compose.onRoot().captureRoboImage("design_renders/showcase_focus_line.png")
    }

    @Test fun readerResultsOnTheMethodPage() {
        compose.setContent { Theme(dark = true) { CalculationMethodologySheet(onDismiss = {}) } }
        compose.onNodeWithText(CalculationProvenance.VERIFY_INVITATION, useUnmergedTree = true).performScrollTo()
        compose.waitForIdle()
        captureScreenRoboImage("design_renders/showcase_method_readers.png")
    }
}
