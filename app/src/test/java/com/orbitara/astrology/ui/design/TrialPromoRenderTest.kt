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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.premium.TrialPromoContent
import com.orbitara.astrology.ui.premium.trialTerms
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import java.time.LocalDate
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Onboarding's trial promo: "$0 today" and how the three days go, by day and by night. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h1500dp-xxhdpi")
class TrialPromoRenderTest {
    @get:Rule val compose = createComposeRule()

    @Composable private fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
            }
        }
    }

    @Test fun trialPromoByDay() = render(night = false)

    @Test fun trialPromoByNight() = render(night = true)

    private fun render(night: Boolean) {
        // Prices come from the store in the reader's currency: US dollars by day, pounds by night.
        val terms = if (night) trialTerms(3, "DAY", "£49.99/year", "GBP", LocalDate.of(2026, 11, 23), Locale.UK)!!
        else trialTerms(3, "DAY", "$59.99/year", "USD", LocalDate.of(2026, 11, 23), Locale.US)!!
        compose.setContent { Theme(dark = night) {
            TrialPromoContent(terms = terms, firstName = "Asha", signName = "Leo", busy = false, message = null,
                onStart = {}, onSeePlans = {}, onStayFree = {}, onTerms = {})
        } }
        compose.onNodeWithText("Start my free trial").assertIsDisplayed()
        compose.onNodeWithText("Stay on free").assertIsDisplayed()
        compose.onRoot().captureRoboImage("design_renders/trial_promo_${if (night) "night" else "day"}.png")
    }
}
