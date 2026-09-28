package com.orbitara.astrology.storeshots

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.FULL_TAROT_DECK
import com.orbitara.astrology.data.TarotManager
import com.orbitara.astrology.storeshots.StoreShotHarness.advance
import com.orbitara.astrology.storeshots.StoreShotHarness.capture
import com.orbitara.astrology.storeshots.StoreShotHarness.demoProfile
import com.orbitara.astrology.ui.ask.AskScreen
import com.orbitara.astrology.ui.components.CompatibilityMatcher
import com.orbitara.astrology.ui.explore.ExploreScreen
import com.orbitara.astrology.ui.explore.SoundSanctuaryScreen
import com.orbitara.astrology.ui.home.HomeScreen
import com.orbitara.astrology.ui.natal.NatalWheelScreen
import com.orbitara.astrology.ui.premium.YearForecastPaywall
import com.orbitara.astrology.ui.tarot.TarotReadingScreen
import com.orbitara.astrology.ui.void_.VoidScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val TALL = "w412dp-h1900dp-xxhdpi"

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi", application = Application::class)
class CampaignShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Before fun seed() {
        // Store captures only run when asked for (-PstoreshotsOut=...), never in the normal suite.
        org.junit.Assume.assumeTrue(System.getProperty("storeshots.out") != null)
        StoreShotSeeds.account()
        StoreShotSeeds.horoscope()
        StoreShotSeeds.partner()
        StoreShotSeeds.conversation()
    }

    private fun bump() = org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2))
    private fun tap(xDp: Float, yDp: Float) = bump().let { rule.onRoot() }.performTouchInput {
        click(Offset(xDp.dp.toPx(), yDp.dp.toPx()))
    }
    private fun exact(t: String) { bump(); rule.onAllNodesWithText(t).onFirst().performClick(); advance(rule, 800) }
    private fun fillPartner() {
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction()).onFirst().performTextInput("Hen"); advance(rule, 500)
        exact("Month"); exact("June"); exact("Day"); exact("Day 22"); exact("Year"); runCatching { rule.onAllNodesWithText("1994").onFirst().performScrollTo() }; exact("1994")
    }
    private fun clickText(t: String) { bump(); rule.onAllNodesWithText(t, substring = true).onFirst().performClick() }

    @Test fun homeLight() = capture(rule, "c_home_light", false) { HomeScreen(demoProfile, {}, {}) }
    @Test fun homeDark() = capture(rule, "c_home_dark", true) { HomeScreen(demoProfile, {}, {}) }
    @Config(qualifiers = TALL)
    @Test fun homeLightTall() = capture(rule, "c_home_light_tall", false) { HomeScreen(demoProfile, {}, {}) }
    @Config(qualifiers = TALL)
    @Test fun homeSheetLight() = capture(rule, "c_home_sheet_light", false, afterActMs = 1_000, realWaitMs = 4_000, act = { clickText("Read the full day") }) { HomeScreen(demoProfile, {}, {}) }
    @Config(qualifiers = TALL)
    @Test fun homeSheetDark() = capture(rule, "c_home_sheet_dark", true, afterActMs = 1_000, realWaitMs = 4_000, act = { clickText("Read the full day") }) { HomeScreen(demoProfile, {}, {}) }

    @Config(qualifiers = TALL)
    @Test fun natalDark() = capture(rule, "c_natal_dark", true) { NatalWheelScreen(demoProfile, {}, {}) }
    @Config(qualifiers = TALL)
    @Test fun natalLight() = capture(rule, "c_natal_light", false) { NatalWheelScreen(demoProfile, {}, {}) }

    @Config(qualifiers = TALL)
    @Test fun compatDark() = capture(rule, "c_compat_dark", true, afterActMs = 14_000, act = { fillPartner(); clickText("Check compatibility") }) { com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Compatibility", onClose = {}) { CompatibilityMatcher(demoProfile) } }
    @Config(qualifiers = TALL)
    @Test fun compatLight() = capture(rule, "c_compat_light", false, afterActMs = 14_000, act = { fillPartner(); clickText("Check compatibility") }) { com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Compatibility", onClose = {}) { CompatibilityMatcher(demoProfile) } }

    @Config(qualifiers = TALL)
    @Test fun compatReportDark() = capture(rule, "c_compat_report_dark", true, afterActMs = 4_000, act = {
        clickText("Check compatibility"); advance(rule, 14_000); clickText("Show Full Report")
    }) { com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Compatibility", onClose = {}) { CompatibilityMatcher(demoProfile) } }
    @Config(qualifiers = TALL)
    @Test fun compatReportLight() = capture(rule, "c_compat_report_light", false, afterActMs = 4_000, act = {
        clickText("Check compatibility"); advance(rule, 14_000); clickText("Show Full Report")
    }) { com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Compatibility", onClose = {}) { CompatibilityMatcher(demoProfile) } }

    @Test fun compatDossier() = capture(rule, "c_compat_dossier", true, settleMs = 3_000, realWaitMs = 8_000) {
        com.orbitara.astrology.ui.premium.CompatibilityReportPaywall({})
    }
    @Config(qualifiers = TALL)
    @Test fun natalKundali() = capture(rule, "c_natal_kundali", true, afterActMs = 3_000, act = { clickText("VEDIC KUNDALI") }) {
        NatalWheelScreen(demoProfile, {}, {})
    }

    @Test fun chartStudio() = capture(rule, "c_chart_studio", true, afterActMs = 2_000, realWaitMs = 8_000, act = { clickText("DOWNLOAD") }) {
        NatalWheelScreen(demoProfile, {}, {})
    }
    @Test fun chartStudioLight() = capture(rule, "c_chart_studio_light", false, afterActMs = 2_000, realWaitMs = 8_000, act = { clickText("DOWNLOAD") }) {
        NatalWheelScreen(demoProfile, {}, {})
    }

    @Test fun tarotDaily() = capture(
        rule, "c_tarot_daily", true, afterActMs = 5_000,
        before = { TarotManager.lastDrawnCard.value = FULL_TAROT_DECK.first { it.name == "The Star" } },
        act = { tap(206f, 420f) },
    ) { TarotReadingScreen(demoProfile, "daily", {}) }
    @Config(qualifiers = TALL)
    @Test fun tarotDailyTall() = capture(
        rule, "c_tarot_daily_tall", true, afterActMs = 5_000,
        before = { TarotManager.lastDrawnCard.value = FULL_TAROT_DECK.first { it.name == "The Star" } },
        act = { tap(206f, 420f) },
    ) { TarotReadingScreen(demoProfile, "daily", {}) }
    @Test fun tarotDailyClosed() = capture(
        rule, "c_tarot_daily_closed", true,
        before = { TarotManager.lastDrawnCard.value = FULL_TAROT_DECK.first { it.name == "The Star" } },
    ) { TarotReadingScreen(demoProfile, "daily", {}) }
    @Test fun tarotThree() = capture(
        rule, "c_tarot_three", true, afterActMs = 5_000,
        act = { tap(79f, 280f); advance(rule, 1500); tap(206f, 280f); advance(rule, 1500); tap(332f, 280f) },
    ) { TarotReadingScreen(demoProfile, "three", {}) }

    @Test fun sound528() = capture(
        rule, "c_sound_528", true, afterActMs = 3_000,
        act = {
            clickText("528 Hz"); advance(rule, 1500)
            bump(); rule.onAllNodesWithContentDescription("Next").onFirst().performClick(); advance(rule, 600)
            bump(); rule.onAllNodesWithContentDescription("Next").onFirst().performClick()
        },
    ) { SoundSanctuaryScreen({}) }
    @Test fun sound432() = capture(rule, "c_sound_432", true) { SoundSanctuaryScreen({}) }
    @Test fun orba() = capture(rule, "c_orba", true) { VoidScreen({}, {}, {}) }

    @Test fun askDark() = capture(rule, "c_ask_dark", true, afterActMs = 2_000, act = { tap(370f, 261f); advance(rule, 800); rule.onRoot().performTouchInput { swipeDown() } }) { AskScreen(demoProfile, {}) }
    @Test fun askLight() = capture(rule, "c_ask_light", false, afterActMs = 2_000, act = { tap(370f, 261f); advance(rule, 800); rule.onRoot().performTouchInput { swipeDown() } }) { AskScreen(demoProfile, {}) }

    @Test fun forecast() = capture(rule, "c_forecast", true, settleMs = 3_000, realWaitMs = 8_000) { YearForecastPaywall({}) }
    @Config(qualifiers = TALL)
    @Test fun exploreLight() = capture(rule, "c_explore_light", false) { ExploreScreen(demoProfile) }
}
