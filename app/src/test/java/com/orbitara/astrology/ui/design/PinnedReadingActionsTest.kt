package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.compatibility.CompatibilityResultPane
import com.orbitara.astrology.ui.main.BottomNavBar
import com.orbitara.astrology.ui.main.MainDestination
import com.orbitara.astrology.ui.natal.BigThreeIntroSeen
import com.orbitara.astrology.ui.natal.NatalWheelScreen
import com.orbitara.astrology.ui.profile.ProfileScreen
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h800dp-xhdpi")
class PinnedReadingActionsTest {
    @get:Rule val compose = createComposeRule()
    private val profile = UserProfile(name = "Asha", birthYear = "1996", birthMonth = 3, birthDay = 8,
        birthTime = "06:40", birthPlace = "London, UK", zodiacSign = zodiacSigns.first { it.name == "Pisces" })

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
        File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "pinned_$name.png").path)

    @Test fun profileShortcutCanBeDismissedWithoutOpeningTheReadingAndRestoredLater() = savedProfile {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val hidden = ProfileReadingShortcut.isHidden(context)
        ProfileReadingShortcut.setHidden(context, false)
        try {
            compose.setContent { Theme { ProfileScreen(profile) } }
            compose.onNodeWithContentDescription("Hide reading shortcut").performClick()
            compose.onNodeWithContentDescription("Hide reading shortcut").assertDoesNotExist()
            compose.onNodeWithText("YOUR CHART").assertDoesNotExist()
            assertTrue(ProfileReadingShortcut.isHidden(context))
            compose.onNodeWithText("Show shortcut").performScrollTo().performClick()
            compose.onNodeWithContentDescription("Hide reading shortcut").assertIsDisplayed()
            assertFalse(ProfileReadingShortcut.isHidden(context))
        } finally { ProfileReadingShortcut.setHidden(context, hidden) }
    }

    @Test fun profileAtDoubleTextSizeClearsTheTallerNavigation() = profileDock(true, 2f)

    private fun savedProfile(block: () -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val field = UserManager::class.java.getDeclaredField("_profileFlow").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val state = field.get(UserManager) as kotlinx.coroutines.flow.MutableStateFlow<UserProfile?>
        val previous = state.value
        val owned = SubscriptionManager.natalChartUnlocked.value
        val paywall = SubscriptionManager.showNatalChartUnlock.value
        val chart = requireNotNull(LocalNatalChart.cast(LocalDate.of(1996, 3, 8), "06:40", ZoneOffset.UTC, 51.5, -.12))
        chart.birthFingerprint = birthFingerprintOf(LocalDate.of(1996, 3, 8), "06:40", profile.birthPlace)
        ChartCacheManager.saveChart(context, profile, chart)
        NatalChartCache.put(chart)
        state.value = profile
        SubscriptionManager.natalChartUnlocked.value = false
        SubscriptionManager.showNatalChartUnlock.value = false
        try {
            val auth = org.mockito.Mockito.mock(com.google.firebase.auth.FirebaseAuth::class.java)
            org.mockito.Mockito.mockStatic(com.google.firebase.auth.FirebaseAuth::class.java).use { api ->
                api.`when`<com.google.firebase.auth.FirebaseAuth> { com.google.firebase.auth.FirebaseAuth.getInstance() }.thenReturn(auth)
                block()
            }
        } finally {
            state.value = previous
            SubscriptionManager.natalChartUnlocked.value = owned
            SubscriptionManager.showNatalChartUnlock.value = paywall
        }
    }

    private fun profileDock(dark: Boolean, scale: Float) = savedProfile {
        compose.setContent { Theme(dark, scale) {
            Box(Modifier.fillMaxSize()) {
                ProfileScreen(profile)
                Box(Modifier.align(Alignment.BottomCenter).testTag("navigation")) {
                    BottomNavBar(MainDestination.Profile, {})
                }
            }
        } }
        val reading = compose.onNodeWithText("Read more about you")
        val unlock = compose.onNodeWithText("Unlock your full chart")
        reading.assertIsDisplayed()
        unlock.assertIsDisplayed()
        val initialReading = reading.getUnclippedBoundsInRoot()
        val initialUnlock = unlock.getUnclippedBoundsInRoot()
        val navigation = compose.onNodeWithTag("navigation").getUnclippedBoundsInRoot()
        assertTrue(initialUnlock.bottom < navigation.top)
        capture("profile_${if (dark) "dark_large_text" else "light"}")
        compose.onNodeWithText("Delete account").performScrollTo().assertIsDisplayed()
        assertEquals(initialReading.top.value, reading.getUnclippedBoundsInRoot().top.value, .5f)
        assertEquals(initialUnlock.top.value, unlock.getUnclippedBoundsInRoot().top.value, .5f)
        capture("profile_scrolled_${if (dark) "dark_large_text" else "light"}")
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
        unlock.performClick()
        assertTrue(SubscriptionManager.showNatalChartUnlock.value)
        compose.runOnIdle { SubscriptionManager.showNatalChartUnlock.value = false }
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
        reading.performClick()
        compose.onNodeWithText("All about you", ignoreCase = true).assertExists()
    }

    @Test fun profileActionsStayAboveNavigationWhenScrolled() = profileDock(false, 1f)
    @Test fun enlargedProfileActionsStayAboveNavigationWhenScrolled() = profileDock(true, 1.3f)

    @Test fun fullChartActionsStayFixedWhenPlacementsScroll() = savedProfile {
        val context = ApplicationProvider.getApplicationContext<Application>()
        BigThreeIntroSeen.mark(context)
        compose.setContent { Theme { NatalWheelScreen(profile, {}, {}) } }
        val reading = compose.onNodeWithText("Read more about you")
        val unlock = compose.onNodeWithText("Unlock your full chart")
        reading.assertIsDisplayed()
        unlock.assertIsDisplayed()
        val before = unlock.getUnclippedBoundsInRoot()
        capture("full_chart")
        compose.onNodeWithText("More than just your Sun sign").performScrollTo().assertIsDisplayed()
        assertEquals(before.top.value, unlock.getUnclippedBoundsInRoot().top.value, .5f)
        capture("full_chart_scrolled")
        compose.runOnIdle { SubscriptionManager.natalChartUnlocked.value = true }
        compose.onNodeWithText("Open your full chart").assertIsDisplayed()
        compose.onNodeWithText("Unlock your full chart").assertDoesNotExist()
    }

    @Test fun matchReadingIsVisibleBeforeThePaidReportAndOpensForFree() {
        val old = SubscriptionManager.showCompatibilityPaywall.value
        SubscriptionManager.showCompatibilityPaywall.value = false
        var paidReports = 0
        try {
            val reading = CompatibilityEngine.read("Aries", "Libra")
            compose.setContent { Theme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
                    CompatibilityResultPane("Asha", "Ravi", "Aries", "Libra", reading, "", 0, 0, 0, { paidReports++ }, {})
                }
            } }
            val free = compose.onNodeWithText("Read more about your match")
            free.assertIsDisplayed()
            assertTrue(free.getUnclippedBoundsInRoot().top < compose.onNodeWithText("Inside your full report", ignoreCase = true).getUnclippedBoundsInRoot().top)
            capture("match_reading_first")
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
            free.performClick()
            compose.onNodeWithText("Asha & Ravi").assertExists()
            assertEquals(0, paidReports)
            assertFalse(SubscriptionManager.showCompatibilityPaywall.value)
        } finally { SubscriptionManager.showCompatibilityPaywall.value = old }
    }
}
