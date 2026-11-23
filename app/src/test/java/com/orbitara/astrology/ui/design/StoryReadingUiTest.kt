package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.*
import com.orbitara.astrology.data.match.MatchStory
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.compatibility.MatchStoryContent
import com.orbitara.astrology.ui.components.PalmLineReport
import com.orbitara.astrology.ui.explore.SoulMetricsScreen
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h915dp-xhdpi")
class StoryReadingUiTest {
    @get:Rule val compose = createComposeRule()
    @After fun resetEntitlement() { SubscriptionManager.isPremiumUser.value = false }
    private fun capture(name: String) {
        compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir"), "$name.png").path)
    }
    @Composable private fun Theme(dark: Boolean = false, content: @Composable () -> Unit) {
        ThemePreferences.isDarkState.value = dark
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography, content = content)
        }
    }
    @Test fun chaptersNavigateAndOnlyTheFinalButtonRequestsAReport() {
        val story = requireNotNull(MatchStory.build("Alex Morgan", "Sam Rivera", "Aries", "Libra", CompatibilityEngine.read("Aries", "Libra")))
        var reportCalls = 0
        compose.setContent { Theme { MatchStoryContent(story, {}, { reportCalls++ }) } }
        compose.onNodeWithText("Alex & Sam").assertIsDisplayed()
        capture("match_story_cover_light")
        compose.onNodeWithText("Chapters").performClick()
        compose.onNodeWithText("7. When it gets hard").performClick()
        compose.onNodeWithText("When it gets hard").assertIsDisplayed()
        assertEquals(0, reportCalls)
        capture("match_story_chapter_light")
        compose.onNodeWithText("Chapters").performClick()
        compose.onNodeWithText("8. Your four numbers").performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(story.chapters.size + 1)
        compose.onNodeWithText("Read the free report preview").performScrollTo().performClick()
        assertEquals(1, reportCalls)
        capture("match_story_ending_light")
    }
    @Test fun resultEndsWithTheRestOfTheStoryThenTheFreeRead() {
        val reading = CompatibilityEngine.read("Aries", "Libra")
        var reports = 0
        compose.setContent { Theme { Column(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).verticalScroll(rememberScrollState()).padding(24.dp)) {
            com.orbitara.astrology.ui.compatibility.CompatibilityResultPane("Alex Morgan", "Sam", "Aries", "Libra", reading, { reports++ }, {})
        } } }
        compose.onNodeWithText("Inside your full report", ignoreCase = true).performScrollTo()
        capture("compatibility_result_offer_light")
        compose.onNodeWithText("Read more about your match").performScrollTo()
        capture("compatibility_result_readmore_light")
        // pressable ignores taps within 350 ms of uptime zero; Robolectric's clock starts there.
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
        compose.onNodeWithText("Read the free report preview").performScrollTo().performClick()
        assertEquals(1, reports)
    }
    @Test fun darkReaderRendersLongNamesWithoutTruncatingThem() {
        val story = requireNotNull(MatchStory.build("Alexandriana", "Christopher", "Pisces", "Taurus", CompatibilityEngine.read("Pisces", "Taurus")))
        compose.setContent { Theme(true) { MatchStoryContent(story, {}, {}) } }
        compose.onNodeWithText("Alexandriana & Christopher").assertIsDisplayed()
        capture("match_story_cover_dark")
    }
    @Test fun freePalmShowsAllScoresButCannotReachPaidTextThroughSelection() {
        val result = PalmReadingResult(isValidPalm = true, heartLine = "Visible heart chapter", headLine = "Visible head chapter", lifeLine = "Private life chapter", mounts = "Private mounts chapter",
            metrics = mapOf("heart" to PalmMetric(90, 82, "long"), "head" to PalmMetric(88, 76, "long"), "life" to PalmMetric(91, 87, "long"), "mounts" to PalmMetric(80, 64, null)))
        var unlocks = 0
        compose.setContent { Theme { Column(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).verticalScroll(rememberScrollState()).padding(24.dp)) {
            PalmLineReport(result, null, isPro = false, onUnlock = { unlocks++ })
        } } }
        compose.onNodeWithText("82%").assertExists()
        compose.onNodeWithText("77%").assertDoesNotExist()
        compose.onNodeWithText("64%").assertExists()
        capture("palm_scorecard_free_light")
        compose.onNodeWithText("Ambition and confidence").performScrollTo().performClick()
        compose.onNodeWithText("Private mounts chapter").assertDoesNotExist()
        compose.onNodeWithText("Open with Pro").performScrollTo().performClick()
        assertEquals(1, unlocks)
        compose.onAllNodesWithText("Life line").filter(hasClickAction()).onFirst().performClick()
        compose.onNodeWithText("Private life chapter").assertDoesNotExist()
    }
    @Test fun numerologyPreviewAndProChaptersRespondToEntitlement() {
        SubscriptionManager.isPremiumUser.value = false
        compose.setContent { Theme { SoulMetricsScreen(UserProfile(name = "Alex Morgan", birthDay = 17, birthMonth = 3, birthYear = "1994"), {}) } }
        compose.onNodeWithText("How your number is calculated").assertDoesNotExist()
        compose.onNodeWithText("Your Life Path is read through", substring = true).assertExists()
        compose.onNodeWithText("Your personal year").assertExists()
        compose.onNodeWithText("Your personal day").assertExists()
        capture("numerology_free_light")
        compose.onNodeWithText("The part that takes practice").assertDoesNotExist()
        compose.runOnIdle { SubscriptionManager.isPremiumUser.value = true }
        compose.onAllNodesWithText("The part that takes practice").onFirst().assertExists()
        compose.onNodeWithText("How the three fit together").performScrollTo().assertIsDisplayed()
        capture("numerology_together_light")
        compose.runOnIdle { SubscriptionManager.isPremiumUser.value = false }
    }
}
