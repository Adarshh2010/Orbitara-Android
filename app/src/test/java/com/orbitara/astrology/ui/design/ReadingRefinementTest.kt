package com.orbitara.astrology.ui.design

import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.compatibility.FoldedReportCard
import com.orbitara.astrology.ui.components.PalmLineReport
import com.orbitara.astrology.ui.components.ShareStudio
import com.orbitara.astrology.ui.explore.ExploreToolPage
import com.orbitara.astrology.utils.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h800dp-xhdpi")
class ReadingRefinementTest {
    @get:Rule val compose = createComposeRule()
    private var owned = false
    private var premium = false
    private var paywall = false
    @Before fun state() {
        owned = SubscriptionManager.natalChartUnlocked.value
        premium = SubscriptionManager.isPremiumUser.value
        paywall = SubscriptionManager.showNatalChartUnlock.value
        SubscriptionManager.natalChartUnlocked.value = false
        SubscriptionManager.showNatalChartUnlock.value = false
    }
    @After fun restore() {
        SubscriptionManager.natalChartUnlocked.value = owned
        SubscriptionManager.isPremiumUser.value = premium
        SubscriptionManager.showNatalChartUnlock.value = paywall
    }
    @Composable private fun Theme(dark: Boolean = false, scale: Float = 1f, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
            LocalDensity provides Density(density.density, scale),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }
    private fun capture(name: String) = compose.onRoot().captureRoboImage(
        File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "refined_$name.png").path)

    @Test fun proDoesNotUnlockThePaidNatalShareAndPurchaseResumesIt() {
        val rendered = java.util.concurrent.atomic.AtomicInteger(0)
        SubscriptionManager.isPremiumUser.value = true
        compose.setContent { Theme {
            ShareStudio("Your chart card", "Your purchased chart", "natal_chart", "My chart", "test", {},
                render = { rendered.incrementAndGet(); Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888) })
        } }
        compose.waitForIdle()
        assertTrue(SubscriptionManager.showNatalChartUnlock.value)
        assertEquals(0, rendered.get())
        compose.onNodeWithText("Your chart card").assertDoesNotExist()
        compose.runOnIdle { SubscriptionManager.natalChartUnlocked.value = true }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.waitUntil(15_000) { rendered.get() > 0 }
        compose.onNodeWithText("Your chart card").assertIsDisplayed()
        compose.runOnIdle {
            SubscriptionManager.showNatalChartUnlock.value = false
            SubscriptionManager.natalChartUnlocked.value = false
        }
        compose.waitForIdle()
        compose.onNodeWithText("Your chart card").assertDoesNotExist()
        assertTrue(SubscriptionManager.showNatalChartUnlock.value)
    }

    @Test fun legacyNatalShareAlsoRequiresTheSeparateChartPurchase() {
        var launched = false
        val context = object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun startActivity(intent: Intent) { launched = true }
        }
        SubscriptionManager.isPremiumUser.value = true
        val chart = requireNotNull(LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -.12))
        ShareUtils.shareNatalChart(context, "Asha", chart)
        assertFalse(launched)
        assertTrue(SubscriptionManager.showNatalChartUnlock.value)
    }

    private val heart = "The upper crease is visible beneath the fingers, with a gentle curve across the palm.\n\n" +
        "Classical palmistry connects this line with the language of affection and the balance between expressing care and protecting a private inner life.\n\n" +
        "Consider the difference between being understood and being agreed with. A conversation can leave room for two honest perspectives without losing its warmth.\n\n" +
        "Choose one thing you appreciate about someone close to you and put it into plain words. Notice how it feels to offer care without asking it to prove anything."
    private val palm = PalmReadingResult(isValidPalm = true, lifeLine = "The paid life chapter", heartLine = heart,
        headLine = "A clear line crosses the middle of the palm.\n\nA perspective on attention and independent thought.", mounts = "The paid mount chapter",
        metrics = mapOf("heart" to PalmMetric(clarity = 78, strength = 68, length = "long")))

    private fun palmReading(dark: Boolean, scale: Float = 1f) {
        var unlocks = 0
        compose.setContent { Theme(dark, scale) {
            ExploreToolPage("Palm reading", {}) { PalmLineReport(palm, null, isPro = false, onUnlock = { unlocks++ }) }
        } }
        compose.onNodeWithText("The paid life chapter").assertDoesNotExist()
        capture("palm_${if (dark) "dark" else "light"}")
        compose.onNodeWithText(heart.substringBefore("\n\n")).performScrollTo().assertIsDisplayed()
        capture("palm_words_${if (dark) "dark" else "light"}")
        compose.onAllNodesWithText("Open with Pro").onFirst().performScrollTo().performClick()
        assertEquals(1, unlocks)
    }
    @Test fun palmLightKeepsThePaidChaptersLocked() = palmReading(false)
    @Test fun palmDarkAtLargerText() = palmReading(true, 1.3f)

    @Test fun compatibilityChaptersAreReadableAndOpenTheirReport() {
        var opened = false
        compose.setContent { Theme(false, 1.3f) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                FoldedReportCard("Asha", "Ravi", "Unlock our full report", "Read the first pages before you decide", { opened = true })
            }
        } }
        capture("compatibility_chapters")
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
        compose.onNodeWithText("The private patterns and intimacy in your love").performScrollTo().performClick()
        assertTrue(opened)
    }
}
