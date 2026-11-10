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
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.ask.AskAnswerBeat
import com.orbitara.astrology.ui.ask.AskScreen
import com.orbitara.astrology.ui.components.CalculationMethodSheet
import com.orbitara.astrology.ui.onboarding.WelcomeScreen
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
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
class ObservatoryExperienceTest {
    @get:Rule val compose = createComposeRule()
    private val profile = UserProfile(name = "Asha", birthYear = "1996", birthMonth = 3, birthDay = 8,
        birthTime = "06:40", birthPlace = "London, UK", zodiacSign = zodiacSigns.first { it.name == "Pisces" })
    @Composable private fun Theme(dark: Boolean, scale: Float = 1f, rtl: Boolean = false, content: @Composable () -> Unit) {
        ThemePreferences.isDarkState.value = dark
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
            LocalDensity provides Density(density.density, scale),
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }
    private fun capture(name: String) = compose.onRoot().captureRoboImage(
        File(System.getProperty("roborazzi.output.dir"), "observatory_$name.png").path)
    @Test fun welcomeLight() {
        compose.setContent { Theme(false) { WelcomeScreen({}, {}) } }
        capture("welcome_light")
    }
    @Test fun welcomeDark() {
        compose.setContent { Theme(true) { WelcomeScreen({}, {}) } }
        capture("welcome_dark")
    }
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi") fun smallWelcome() {
        compose.setContent { Theme(false, 1.3f) { WelcomeScreen({}, {}) } }
        capture("welcome_small_large_text")
    }
    @Test fun askLight() {
        compose.setContent { Theme(false) { AskScreen(profile, {}) } }
        compose.onNodeWithText("What's on your mind?").assertDoesNotExist()
        capture("ask_light")
    }
    @Test fun askDark() {
        compose.setContent { Theme(true) { AskScreen(profile, {}) } }
        compose.onNodeWithText("What's on your mind?").assertDoesNotExist()
        capture("ask_dark")
    }
    @Test fun hindiLibraryKeepsQuestionsAndNavigationAvailable() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        UserManager.setSelectedLanguage(context, "Hindi")
        try {
            compose.setContent { Theme(false) { AskScreen(profile, {}) } }
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(1))
            // The library opens from the ideas button (the empty page no longer links to it).
            compose.onNodeWithContentDescription("Question ideas").performClick()
            val first = FeaturedQuestions.forTopic(AskQuestionBank.Topic.SELF, "Hindi", java.time.LocalDate.now().dayOfYear).first()
            compose.onAllNodesWithText(first).onLast().assertIsDisplayed()
            capture("question_library_hindi")
        } finally { UserManager.setSelectedLanguage(context, "English") }
    }
    @Test fun methodLight() {
        compose.setContent { Theme(false) { CalculationMethodSheet(ChartCalculation.local(1792706400000L), {}) } }
        compose.onNodeWithText("The mathematics\nof your sky.").assertExists()
        capture("method_light")
    }
    @Test fun profileRestoresItsSavedChartBeforeRequestingAService() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        val field = UserManager::class.java.getDeclaredField("_profileFlow").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val state = field.get(UserManager) as kotlinx.coroutines.flow.MutableStateFlow<UserProfile?>
        val previous = state.value
        val chart = requireNotNull(LocalNatalChart.cast(java.time.LocalDate.of(1996, 3, 8), "06:40", java.time.ZoneOffset.UTC, 51.5, -.12))
        chart.birthFingerprint = birthFingerprintOf(java.time.LocalDate.of(1996, 3, 8), "06:40", profile.birthPlace)
        ChartCacheManager.saveChart(context, profile, chart)
        state.value = profile
        try {
            val auth = org.mockito.Mockito.mock(com.google.firebase.auth.FirebaseAuth::class.java)
            org.mockito.Mockito.mockStatic(com.google.firebase.auth.FirebaseAuth::class.java).use { authApi ->
            authApi.`when`<com.google.firebase.auth.FirebaseAuth> { com.google.firebase.auth.FirebaseAuth.getInstance() }.thenReturn(auth)
            compose.setContent { Theme(false) { com.orbitara.astrology.ui.profile.ProfileScreen(profile) } }
            compose.onNodeWithContentDescription("Get your birth chart report").assertExists()
            compose.onNodeWithText("Checking your saved chart", substring = true).assertDoesNotExist()
            capture("profile_saved_light")
            }
        } finally { state.value = previous }
    }
    @Test fun answerHindi() {
        compose.setContent { Theme(false) { Column(Modifier.padding(26.dp)) {
            AskAnswerBeat("hi", "अपनी बात साफ़ रखें। आपने जिस बदलाव की बात की है, उसे एक छोटे कदम से शुरू करें। आपकी कुंडली में बुध का स्थान बातचीत और सीखने के विषय को सामने लाता है।", false, true, {})
        } } }
        capture("answer_hindi")
    }
    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi") fun answerRtlLargeText() {
        compose.setContent { Theme(true, 1.3f, true) { Column(Modifier.padding(26.dp)) {
            AskAnswerBeat("ar", "ابدأ بخطوة واضحة اليوم. أنت تسأل عن تغيير مهم في عملك، ويمكنك أن تمنح نفسك وقتًا للتفكير في ما تحتاج إليه قبل اتخاذ القرار.", false, true, {})
        } } }
        capture("answer_rtl_large_text")
    }
}
