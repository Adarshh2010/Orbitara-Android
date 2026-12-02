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
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * The pages that need a Firebase app to draw: streak, Profile, compatibility, question packs, the
 * question library and a planet's page. A throwaway app with made-up keys is enough; nothing
 * here reaches the network. Written only when run with -Proborazzi.test.record=true.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w412dp-h1500dp-xhdpi")
class SignedInPagesRenderTest {
    @get:Rule val compose = createComposeRule()

    private val profile = UserProfile(name = "Marsh Rivera", birthYear = "1996", birthMonth = 3, birthDay = 8,
        birthTime = "06:40", birthPlace = "London, UK", zodiacSign = zodiacSigns.first { it.name == "Pisces" })

    @org.junit.Before fun firebase() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        if (com.google.firebase.FirebaseApp.getApps(app).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(app, com.google.firebase.FirebaseOptions.Builder()
                .setApplicationId("1:1:android:1").setApiKey("TEST_FIREBASE_API_KEY").setProjectId("test").build())
        }
    }

    @Composable private fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        ThemePreferences.isDarkState.value = dark
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }

    private fun shot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent { Theme(dark, content) }
        compose.waitForIdle()
        compose.onAllNodes(isRoot()).onLast().captureRoboImage(
            File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "${name}_${if (dark) "dark" else "light"}.png").path)
    }

    private fun streak(dark: Boolean) = shot("streak", dark) { com.orbitara.astrology.ui.profile.StreakRoadmapScreen(onClose = {}) }
    @Test fun streakDay() = streak(false)
    @Test fun streakNight() = streak(true)
    private fun profilePage(dark: Boolean) = shot("profile_full", dark) { com.orbitara.astrology.ui.profile.ProfileScreen(profile) }
    @Test @Config(qualifiers = "w412dp-h3200dp-xhdpi") fun profileDay() = profilePage(false)
    @Test @Config(qualifiers = "w412dp-h3200dp-xhdpi") fun profileNight() = profilePage(true)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun packs() = shot("packs", true) { com.orbitara.astrology.ui.premium.BuyCreditsScreen(onDismiss = {}) }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun compatibility() = shot("compatibility_start", false) {
        com.orbitara.astrology.ui.explore.ExploreToolPage(title = "Compatibility", onClose = {}) {
            com.orbitara.astrology.ui.components.CompatibilityMatcher(userProfile = profile)
        }
    }
    @Test fun library() = shot("ask_library", false) {
        com.orbitara.astrology.ui.ask.AskQuestionLibrary(null, false, com.orbitara.astrology.data.AskQuestionBank.Topic.WORK, {}, { _, _ -> }, {})
    }
    private fun pair(dark: Boolean) = shot("match_pair", dark) {
        Column(Modifier.padding(24.dp)) {
            com.orbitara.astrology.ui.compatibility.MatchPair("Pisces", null)
            com.orbitara.astrology.ui.compatibility.MatchPair("Pisces", "Leo", Modifier.padding(top = 32.dp))
        }
    }
    @Test @Config(qualifiers = "w412dp-h500dp-xhdpi") fun pairDay() = pair(false)
    @Test @Config(qualifiers = "w412dp-h500dp-xhdpi") fun pairNight() = pair(true)
    private fun story(dark: Boolean) = shot("planet_story", dark) {
        com.orbitara.astrology.ui.components.ReadableContent(listOf("planet_venus"), null, {}, {})
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun storyDay() = story(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun storyNight() = story(true)
    private fun retrograde(dark: Boolean) = shot("sky_body_pages", dark) {
        Column {
            com.orbitara.astrology.ui.components.SkyBody("mercury")
            com.orbitara.astrology.ui.components.SkyBody("sun")
            com.orbitara.astrology.ui.components.SkyBody("neptune")
        }
    }
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun bodiesDay() = retrograde(false)
    @Test @Config(qualifiers = "w412dp-h915dp-xhdpi") fun bodiesNight() = retrograde(true)
}
