package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.ReadableContent
import com.orbitara.astrology.ui.onboarding.BigThreeRevealView
import com.orbitara.astrology.ui.onboarding.CalculationFilm
import com.orbitara.astrology.ui.onboarding.CalculationFilmFrame
import com.orbitara.astrology.utils.*
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h800dp-xhdpi")
class CalculationExperienceTest {
    @get:Rule val compose = createComposeRule()
    private val profile = UserProfile(birthYear = "2000", birthMonth = 1, birthDay = 1, birthTime = "12:00", birthPlace = "London, UK")
    private val chart = NatalChartData(planets = listOf(
        PlanetPosition(name = "Sun", longitude = 280.5, rasiName = "Capricorn"),
        PlanetPosition(name = "Moon", longitude = 217.2, rasiName = "Scorpio"),
        PlanetPosition(name = "Ascendant", longitude = 30.0, rasiName = "Taurus")), ascendant = "Taurus",
        calculation = ChartCalculation.ephemeris().copy(birthJulianDay = 2451545.0, birthUtcOffset = "+00:00",
            birthLatitude = 51.5074, birthLongitude = -.1278))
    @Composable private fun Theme(dark: Boolean = false, scale: Float = 1f, moving: Boolean = false, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = !moving, lowPowerDevice = false),
            LocalDensity provides Density(density.density, scale)) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }
    @Test fun actualJulianDateIsReadableInTheMovingTimeSceneAtLargeText() {
        var continued = false
        compose.setContent { Theme(scale = 2f) {
            CalculationFilmFrame(profile, NatalChartPhase.CalculatingPositions, NatalChartResult.Success(chart), chart,
                scene = 1, progress = { .4f }, onComplete = { continued = true }, onRetry = {}, onSkip = {})
        } }
        compose.onNodeWithText("2451545.00000").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        assertTrue(continued)
    }
    @Test fun anUnknownTimeNeverRevealsTheNoonAscendantAsTheReadersRising() {
        compose.setContent { Theme(dark = true) {
            CalculationFilmFrame(profile.copy(birthTime = ""), NatalChartPhase.CalculatingPositions,
                NatalChartResult.Success(chart), chart, scene = 5, progress = { 1f }, onComplete = {}, onRetry = {}, onSkip = {})
        } }
        compose.onNodeWithText("Taurus").assertDoesNotExist()
        compose.onNodeWithText("Open").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Your Moon uses a noon reference; Rising needs a birth time").performScrollTo().assertIsDisplayed()
    }
    @Test fun failureOffersRetryWithoutInventingAChart() {
        var retried = false
        compose.setContent { Theme {
            CalculationFilmFrame(profile, NatalChartPhase.LocatingBirthPlace,
                NatalChartResult.UnresolvedBirthPlace, null, scene = 2, progress = { .7f },
                onComplete = {}, onRetry = { retried = true }, onSkip = {}, failed = true)
        } }
        compose.onNodeWithText("Try the calculation again").performClick()
        assertTrue(retried)
    }
    @Test fun calculationFilmHasNoSkipAndPlaysTheFullFourteenAndAHalfSeconds() {
        var completed = 0
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(moving = true) {
            CalculationFilm(profile, NatalChartPhase.CalculatingPositions, NatalChartResult.Success(chart), chart,
                onComplete = { completed++ }, onRetry = {}, onSkip = {})
        } }
        compose.onNodeWithText("Skip animation").assertDoesNotExist()
        compose.onNodeWithText("Continue").assertDoesNotExist()
        compose.mainClock.advanceTimeBy(14000)
        compose.runOnIdle { assertEquals(0, completed) }
        compose.mainClock.advanceTimeBy(700)
        compose.runOnIdle { assertEquals(1, completed) }
        compose.mainClock.advanceTimeBy(5000)
        compose.runOnIdle { assertEquals(1, completed) }
    }
    @Test fun slowCalculationNeverRevealsAFabricatedResultWhenTheStoryboardEnds() {
        var completed = 0
        var result by mutableStateOf<NatalChartResult?>(null)
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(moving = true) {
            CalculationFilm(profile, NatalChartPhase.CalculatingPositions, result,
                (result as? NatalChartResult.Success)?.chart,
                onComplete = { completed++ }, onRetry = {}, onSkip = {})
        } }
        compose.mainClock.advanceTimeBy(20000)
        compose.runOnIdle { assertEquals(0, completed) }
        compose.onNodeWithText("Where astrology\nmeets mathematics.").assertDoesNotExist()
        compose.onNodeWithText("Calculating the sky for your birth moment").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { result = NatalChartResult.Success(chart) }
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(3200)
        compose.runOnIdle { assertEquals(1, completed) }
    }
    @Test fun everyCinematicSceneRendersWithTheExistingOrbitaraPalette() {
        var scene by mutableIntStateOf(0)
        var dark by mutableStateOf(false)
        compose.setContent { Theme(dark = dark, moving = true) {
            CalculationFilmFrame(profile, NatalChartPhase.CalculatingPositions, NatalChartResult.Success(chart), chart,
                scene, progress = { listOf(.14f, .31f, .47f, .63f, .79f, 1f)[scene] }, onComplete = {}, onRetry = {}, onSkip = {})
        } }
        val titles = listOf("A place in\nthe world.", "Time becomes\na number.", "The Sun.\nYour centre.",
            "The Moon.\nYour rhythm.", "The pattern\ncomes together.", "Where astrology\nmeets mathematics.")
        for (night in listOf(false, true)) for (step in 0..5) {
            compose.runOnIdle { dark = night; scene = step }
            compose.onNodeWithText(titles[step]).assertIsDisplayed()
            compose.onRoot().captureRoboImage(java.io.File("design_renders", "calculation_film_${if (night) "night" else "day"}_$step.png").path)
        }
    }
    @Test fun filmPreviewUsesTheActualAnimationClock() {
        // Optional review artifact, rendered on the JVM; never starts a device or emulator.
        org.junit.Assume.assumeTrue(java.lang.Boolean.getBoolean("roborazzi.test.record"))
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(dark = true, moving = true) {
            CalculationFilm(profile, NatalChartPhase.CalculatingPositions, NatalChartResult.Success(chart), chart,
                onComplete = {}, onRetry = {}, onSkip = {})
        } }
        repeat(228) { frame ->
            compose.mainClock.advanceTimeBy(64)
            compose.onRoot().captureRoboImage(java.io.File("design_renders/calculation_motion", "frame_%03d.png".format(frame)).path)
        }
    }
    @Test fun bigThreeHasExpandableReadingAndRetainsItsNextActionAtDoubleSize() {
        compose.setContent { Theme(scale = 2f) { BigThreeRevealView("Pisces", "Scorpio", "Taurus", true, {}) } }
        compose.onNodeWithText("Read more about your Sun").performScrollTo().performClick()
        compose.onNodeWithText(PlacementInterpretations.sun("Pisces").whatHelps).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Next: my Moon").assertIsDisplayed().performClick()
        compose.onNodeWithText("Read more about your Moon").performScrollTo().assertIsDisplayed()
    }
    @Test fun longReadFinishesWithAPersonalQuestionThatReachesItsHost() {
        var question = ""
        compose.setContent { Theme { ReadableContent(listOf("house_7"), null, {}, {}, { question = it }) } }
        compose.onNodeWithText("See how this affects you").performScrollTo().performClick()
        assertTrue(question.contains("the 7th house"))
        assertTrue(question.contains("my birth chart"))
    }
}
