package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.explore.SoundSanctuaryContent
import com.orbitara.astrology.ui.explore.SoundSanctuaryScreen
import com.orbitara.astrology.data.SubscriptionManager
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
class SoundSanctuaryTest {
    @get:Rule val compose = createComposeRule()
    @Composable private fun Theme(dark: Boolean = false, scale: Float = 1f, rtl: Boolean = false, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalDensity provides Density(density.density, scale),
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false)) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }
    @Test fun playerStartsQuietAndItsPlaybackTimerAndVolumeControlsReachTheHost() {
        var playing by mutableStateOf(false)
        var timer by mutableIntStateOf(15)
        var volume by mutableFloatStateOf(.6f)
        var playCalls = 0
        compose.setContent { Theme {
            SoundSanctuaryContent(0, timer, 0, playing, false, 0, { .5f }, volume, false,
                {}, {}, { playing = !playing; playCalls++ }, { timer = it }, { volume = it })
        } }
        compose.onNodeWithText("Ready to listen").assertIsDisplayed()
        assertEquals(0, playCalls)
        compose.onNodeWithContentDescription("Play sound").performClick()
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(400))
        compose.onNodeWithContentDescription("Pause sound").performClick()
        assertEquals(2, playCalls)
        compose.onNodeWithText("15 min").performClick()
        compose.onNodeWithText("20 minutes").performClick()
        assertEquals(20, timer)
        compose.onNodeWithText("20 min").assertIsDisplayed()
        compose.onNodeWithText("Volume").performClick()
        compose.onNodeWithContentDescription("Sound volume").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(.25f) }
        assertEquals(.25f, volume, .01f)
    }
    @Test fun freeToneSelectionDoesNotAutoplayAndLockedToneOpensPro() {
        val old = SubscriptionManager.isPremiumUser.value
        val oldBilling = SubscriptionManager.billingManager
        val oldPaywall = SubscriptionManager.showPaywallDialog.value
        val oldContext = SubscriptionManager.paywallContext.value
        SubscriptionManager.isPremiumUser.value = false
        SubscriptionManager.billingManager = null
        SubscriptionManager.showPaywallDialog.value = false
        try {
            compose.setContent { Theme { SoundSanctuaryScreen({}) } }
            compose.onNodeWithText("Unwind").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Play sound").assertExists()
            compose.onNodeWithContentDescription("Pause sound").assertDoesNotExist()
            compose.onNodeWithText("Focus").performScrollTo().performClick()
            compose.runOnIdle {
                assertTrue(SubscriptionManager.showPaywallDialog.value)
                assertEquals(com.orbitara.astrology.data.PaywallContext.FeatureGate("Sound: all tones"), SubscriptionManager.paywallContext.value)
            }
        } finally {
            SubscriptionManager.isPremiumUser.value = old
            SubscriptionManager.billingManager = oldBilling
            SubscriptionManager.showPaywallDialog.value = oldPaywall
            SubscriptionManager.paywallContext.value = oldContext
        }
    }
    @Test fun mainPageAndListeningGuideRenderInBothThemesAtNormalAndLargeText() {
        var dark by mutableStateOf(false)
        var scale by mutableFloatStateOf(1f)
        compose.setContent { Theme(dark, scale) {
            SoundSanctuaryContent(0, 15, 0, false, false, 0, { .5f }, .6f, false,
                {}, {}, {}, {}, {})
        } }
        for (night in listOf(false, true)) for (size in listOf(1f, 2f)) {
            compose.runOnIdle { dark = night; scale = size }
            compose.onNodeWithContentDescription("Play sound").performScrollTo().assertIsDisplayed()
            compose.onRoot().captureRoboImage("design_renders/sanctuary_${if (night) "night" else "day"}_${size}.png")
            compose.onNodeWithContentDescription("Listening guide").performClick()
            compose.onNodeWithText("Your listening guide").assertIsDisplayed()
            compose.onNodeWithText("Early research").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Done").performClick()
        }
    }

    @Test fun eachToneHasItsOwnGuideBehindAnInfoButton() {
        var selectedTone = -1
        compose.setContent { Theme(false, 1f) {
            SoundSanctuaryContent(0, 15, 0, false, false, 0, { .5f }, .6f, false,
                {}, { selectedTone = it }, {}, {}, {})
        } }
        // The playing tone shows the tick; every other tone has an ⓘ instead.
        compose.onNodeWithContentDescription("Selected tone").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("About 432 Hz").assertDoesNotExist()
        compose.onNodeWithText("Choose a tone").performScrollTo()
        compose.onRoot().captureRoboImage("design_renders/sanctuary_tone_list.png")
        compose.onNodeWithContentDescription("About 528 Hz").performScrollTo().assertHasClickAction().performClick()
        compose.onNodeWithText("528 Hz · The warm tone").assertIsDisplayed()
        assertEquals(-1, selectedTone)
        compose.onNodeWithText("Done").performClick()
    }

    @Test @Config(sdk = [24], qualifiers = "w320dp-h568dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    fun minimumAndroidAndNarrowPhoneKeepControlsReachableAtLargeText() = configurationCheck(2f, false, "api24_narrow", render = false)

    @Test @Config(sdk = [35], qualifiers = "w320dp-h568dp-xhdpi")
    fun narrowPhoneRendersWithoutClippingAtLargeText() = configurationCheck(2f, false, "api35_narrow")

    @Test @Config(sdk = [28], qualifiers = "w720dp-h360dp-land-xhdpi")
    fun landscapeKeepsPlaybackAndSheetsReachable() = configurationCheck(1f, false, "api28_landscape")

    @Test @Config(sdk = [36], qualifiers = "w840dp-h1180dp-xhdpi")
    fun currentAndroidTabletAndRtlKeepControlsReachable() = configurationCheck(1.5f, true, "api36_tablet_rtl")

    private fun configurationCheck(scale: Float, rtl: Boolean, name: String, render: Boolean = true) {
        var played = false
        var timer = -1
        compose.setContent { Theme(dark = true, scale = scale, rtl = rtl) {
            SoundSanctuaryContent(2, 0, 0, false, false, 0, { .5f }, .6f, true,
                {}, {}, { played = true }, { timer = it }, {})
        } }
        compose.onAllNodesWithText("Connection").onFirst().performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Play sound").performScrollTo()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(played)
        // API 24 uses legacy graphics: verify interaction there and render the same
        // narrow layout with native graphics on API 35 for real font measurements.
        if (render) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onRoot().captureRoboImage("design_renders/sanctuary_$name.png")
            compose.onNodeWithText("Volume", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue("Volume should fit: ${layouts.map { "${it.lineCount} lines, width=${it.size.width}, right=${it.getLineRight(0)}" }}",
                layouts.isNotEmpty() && layouts.all { it.lineCount == 1 && it.getLineRight(0) - it.getLineLeft(0) <= it.size.width + 1f })
        }
        compose.onNodeWithText("No timer").performScrollTo().performClick()
        compose.onNodeWithText("30 minutes").performScrollTo().performClick()
        assertEquals(30, timer)
        compose.onNodeWithContentDescription("Listening guide").performClick()
        compose.onNodeWithText("Where it comes from").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Done").assertIsDisplayed().performClick()
    }
}
