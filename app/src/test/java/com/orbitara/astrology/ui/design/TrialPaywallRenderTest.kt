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
import com.orbitara.astrology.ui.premium.ProPaywallContent
import com.orbitara.astrology.ui.premium.ProPlan
import com.orbitara.astrology.ui.premium.ProPlanOption
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Pro paywall with the yearly plan's free trial, as a new reader who came for love sees it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class TrialPaywallRenderTest {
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

    @Test fun yearlyTrialPaywallByDay() = render(night = false)

    @Test fun yearlyTrialPaywallByNight() = render(night = true)

    /** Each palette in its own composition, so both open at the top of the page. */
    private fun render(night: Boolean) {
        compose.setContent { Theme(dark = night) {
            ProPaywallContent(
                headline = "What happens next\nfor you in love.", subtitle = "",
                // Prices come from the store in the reader's currency: US dollars by day, pounds by night.
                benefits = emptyList(), options = if (night) listOf(
                    ProPlanOption(ProPlan.Annual, "£74.99/year", "", saving = 47, perDay = "£0.21", trial = "3 days free", trialEnds = "20 Nov"),
                    ProPlanOption(ProPlan.Monthly, "£11.99/month", "", perDay = "£0.40"),
                    ProPlanOption(ProPlan.Weekly, "£6.49/week", "", perDay = "£0.93"),
                ) else listOf(
                    ProPlanOption(ProPlan.Annual, "$79.99/year", "", saving = 48, perDay = "$0.22", trial = "3 days free", trialEnds = "Nov 20"),
                    ProPlanOption(ProPlan.Monthly, "$12.99/month", "", perDay = "$0.43"),
                    ProPlanOption(ProPlan.Weekly, "$6.99/week", "", perDay = "$1.00")),
                selected = ProPlan.Annual, loaded = true, busy = false, processingLabel = "Opening checkout…",
                entitled = false, message = null, isError = false,
                onSelect = {}, onPurchase = {}, onRetry = {}, onTerms = {}, onClose = {}, closeEnabled = true,
                firstName = "Asha", signName = "Leo",
            )
        } }
        val palette = if (night) "night" else "day"
        compose.onNodeWithText("Try 3 days free").assertIsDisplayed()
        compose.onRoot().captureRoboImage("design_renders/trial_paywall_${palette}_top.png")
    }
}
