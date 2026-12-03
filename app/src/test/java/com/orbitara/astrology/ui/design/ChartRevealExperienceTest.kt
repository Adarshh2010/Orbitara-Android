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
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.ReadableContent
import com.orbitara.astrology.ui.onboarding.BigThreeRevealView
import com.orbitara.astrology.ui.onboarding.ChartRevealFilm
import com.orbitara.astrology.ui.onboarding.RevealGeometry
import com.orbitara.astrology.ui.onboarding.RevealScene
import com.orbitara.astrology.ui.onboarding.RevealTimeline
import com.orbitara.astrology.ui.onboarding.RevealTiming
import com.orbitara.astrology.utils.*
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
class ChartRevealExperienceTest {
    @get:Rule val compose = createComposeRule()

    private val profile = UserProfile(birthDay = 14, birthMonth = 3, birthYear = "1996", birthTime = "06:42", birthPlace = "Delhi, India")
    private val chart = NatalChartData(
        planets = listOf(
            PlanetPosition(name = "Sun", longitude = 329.5, rasiName = "Aquarius"),
            PlanetPosition(name = "Moon", longitude = 100.0, rasiName = "Cancer"),
            PlanetPosition(name = "Ascendant", longitude = 332.13, rasiName = "Pisces"),
        ),
        calculation = ChartCalculation.ephemeris().copy(birthJulianDay = 2_450_156.55, birthUtcOffset = "+05:30",
            birthLatitude = 28.61, birthLongitude = 77.21),
    )
    private val ready = ChartReveal.facts(profile, null, null, null, chart)
    private val coordinatesOnly = ChartReveal.facts(profile, 28.61, 77.21, "+05:30", null)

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

    @Composable private fun Film(facts: ChartRevealFacts, timeline: RevealTimeline, failure: NatalChartResult? = null,
        onReveal: (Boolean) -> Unit = {}, onRetry: () -> Unit = {}, onContinue: () -> Unit = {}) {
        ChartRevealFilm(facts, NatalChartPhase.CalculatingPositions, failure, timeline, remember { RevealGeometry() },
            handoff = { 0f }, onReveal = onReveal, onRetry = onRetry, onContinueWithoutChart = onContinue)
    }

    @Test fun theFilmPlaysInFullEvenWhenTheChartIsAlreadyHere() {
        var revealed: Boolean? = null
        val timeline = RevealTimeline(knownTime = true)
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(moving = true) { Film(ready, timeline, onReveal = { revealed = it }) } }
        val film = RevealTiming.totalMs(true) - RevealTiming.HandoffMs
        assertTrue(film in 22_000..28_000)
        compose.mainClock.advanceTimeBy(film - 600L)
        compose.runOnIdle { assertNull(revealed) }
        compose.mainClock.advanceTimeBy(1_400L)
        compose.runOnIdle { assertEquals(true, revealed) }
    }

    @Test fun skipAppearsAfterOneAndAHalfSecondsAndGoesStraightToTheReveal() {
        var revealed: Boolean? = null
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(moving = true) { Film(ready, remember { RevealTimeline(true) }, onReveal = { revealed = it }) } }
        compose.mainClock.advanceTimeBy(500L)
        compose.onNodeWithText("Skip").assertIsNotEnabled()
        compose.mainClock.advanceTimeBy(1_300L)
        compose.onNodeWithText("Skip").assertIsEnabled().performClick()
        compose.mainClock.advanceTimeBy(100L)
        compose.runOnIdle { assertEquals(false, revealed) }
    }

    @Test fun skippingBeforeThePositionsExistWaitsTruthfullyThenReveals() {
        var revealed: Boolean? = null
        var facts by mutableStateOf(coordinatesOnly)
        val timeline = RevealTimeline(true)
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(moving = true) { Film(facts, timeline, onReveal = { revealed = it }) } }
        compose.mainClock.advanceTimeBy(1_800L)
        compose.onNodeWithText("Skip").performClick()
        compose.mainClock.advanceTimeBy(600L)
        compose.onNodeWithText("Calculating your chart from the birth details you entered.").assertExists()
        compose.runOnIdle { assertNull(revealed) }
        compose.runOnIdle { facts = ready }
        compose.mainClock.advanceTimeBy(200L)
        compose.runOnIdle { assertEquals(false, revealed) }
    }

    @Test fun aSlowCastHoldsBeforeTheHorizonInsteadOfInventingPositions() {
        var revealed: Boolean? = null
        var facts by mutableStateOf(coordinatesOnly)
        val timeline = RevealTimeline(knownTime = true)
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(moving = true) { Film(facts, timeline, onReveal = { revealed = it }) } }
        compose.mainClock.advanceTimeBy(20_000L)
        compose.runOnIdle {
            assertTrue(timeline.scene is RevealScene.Waiting)
            assertEquals(RevealScene.Turn, timeline.holding)
            assertNull(revealed)
        }
        compose.onNodeWithText("Calculating your chart from the birth details you entered.").assertExists()
        compose.runOnIdle { facts = ready }
        compose.mainClock.advanceTimeBy(5_800L)
        compose.runOnIdle { assertEquals(RevealScene.Resolve, timeline.holding); assertNull(revealed) }
        compose.mainClock.advanceTimeBy(6_000L)
        compose.runOnIdle { assertEquals(true, revealed) }
    }

    @Test fun failureOffersRetryAndContinueWithoutInventingAChart() {
        var retried = false
        var continued = false
        compose.setContent { Theme(moving = true) {
            Film(coordinatesOnly, remember { RevealTimeline(true) }, failure = NatalChartResult.UnresolvedBirthPlace,
                onRetry = { retried = true }, onContinue = { continued = true })
        } }
        compose.onNodeWithText("We couldn’t locate that birth place. Try again, or update it in Profile.").assertExists()
        compose.onNodeWithText("Try again").performClick()
        compose.onNodeWithText("Continue for now").performClick()
        assertTrue(retried)
        assertTrue(continued)
    }

    @Test fun reducedMotionPutsEveryWorkingOnOneStillCardAtDoubleText() {
        var revealed: Boolean? = null
        compose.setContent { Theme(scale = 2f) { Film(ready, remember { RevealTimeline(true) }, onReveal = { revealed = it }) } }
        compose.onNodeWithText("2450156.55000").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("267.1485°").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pisces   25° 55′").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        assertEquals(false, revealed)
    }

    @Test fun everySceneRendersInBothThemesFromTheRealClock() {
        var dark by mutableStateOf(false)
        compose.mainClock.autoAdvance = false
        compose.setContent { Theme(dark = dark, moving = true) {
            // A fresh timeline per theme, so each pass plays the film from its first frame.
            val timeline = remember(dark) { RevealTimeline(knownTime = true) }
            Film(ready, timeline)
        } }
        val captures = listOf(
            "coordinates" to "A moment has coordinates.",
            "days" to "First, your birth as a count of days.",
            "turn" to "Then, how far the sky had turned.",
            "horizon" to "Where your horizon met the Sun\u2019s path.",
            "resolve" to "The first impression is only part of your story.",
        )
        for (night in listOf(false, true)) {
            compose.runOnIdle { dark = night }
            var elapsed = 0L
            RevealScene.Stages.forEachIndexed { i, stage ->
                // 300 ms before each stage ends: its working and copy are complete on screen.
                val target = RevealScene.Stages.take(i + 1).sumOf { RevealTiming.durationMs(it, true) } - 300L
                compose.mainClock.advanceTimeBy(target - elapsed)
                elapsed = target
                val (name, line) = captures[i]
                assertTrue(name, compose.onAllNodesWithText(line).fetchSemanticsNodes().isNotEmpty())
                compose.onRoot().captureRoboImage(java.io.File("design_renders",
                    "chart_reveal_${if (night) "night" else "day"}_${i + 1}_$name.png").path)
            }
        }
    }

    @Test fun bigThreeReadsAsThreeChaptersThatExpandAndCollapseAtDoubleText() {
        val reading = BigThreeReading.from(ready)
        compose.setContent { Theme(scale = 2f) { BigThreeRevealView(reading, ready, onComplete = {}) } }
        compose.onNodeWithText("How you come across in a room").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("The sign rising in the east at 06:42 over Delhi.").performScrollTo().assertIsDisplayed()
        // The headline is Western; the sidereal sign waits inside "Read more".
        compose.onNodeWithText("Western Sun: Pisces · Vedic Sun: Aquarius", substring = true).assertDoesNotExist()
        val practice = BigThreeDepth.of(RevealPoint.Rising, "Pisces")!!.practice!!
        compose.onNodeWithText(practice).assertDoesNotExist()
        compose.onNodeWithText("Read more about your Rising").performScrollTo().performClick()
        compose.onNodeWithText(practice).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Show less")[1].performScrollTo().performClick()
        compose.onNodeWithText(practice).assertDoesNotExist()
        compose.onNodeWithText("Read more about your Sun").performScrollTo().performClick()
        compose.onNodeWithText("Western Sun: Pisces · Vedic Sun: Aquarius", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test fun bigThreeNeverStatesRisingWithoutABirthTime() {
        val facts = ChartReveal.facts(profile.copy(birthTime = ""), null, null, null, chart)
        compose.setContent { Theme(dark = true) { BigThreeRevealView(BigThreeReading.from(facts), facts, onComplete = {}) } }
        compose.onNodeWithText("Your Rising sign needs a birth time.").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Not yet known").onFirst().performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Read more about your Rising").assertDoesNotExist()
    }

    // Carried over from the calculation-film suite.
    @Test fun longReadFinishesWithAPersonalQuestionThatReachesItsHost() {
        var question = ""
        compose.setContent { Theme { ReadableContent(listOf("house_7"), null, {}, {}, { question = it }) } }
        compose.onNodeWithText("See how this affects you").performScrollTo().performClick()
        assertTrue(question.contains("the 7th house"))
        assertTrue(question.contains("my birth chart"))
    }
}
