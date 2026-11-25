package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.auth.LoginScreen
import com.orbitara.astrology.ui.auth.SignupScreen
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sign up and log in, by day and night, as a new reader sees them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class AuthScreensRenderTest {
    @get:Rule val compose = createComposeRule()

    @Composable private fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                content()
            }
        }
    }

    @Test fun signupByDay() = shot("signup_day", dark = false) { SignupScreen(onSignupSuccess = {}, onLoginClick = {}) }
    @Test fun signupByNight() = shot("signup_night", dark = true) { SignupScreen(onSignupSuccess = {}, onLoginClick = {}) }
    @Test fun loginByDay() = shot("login_day", dark = false) { LoginScreen(onBack = {}, onSignedIn = {}) }
    @Test fun loginByNight() = shot("login_night", dark = true) { LoginScreen(onBack = {}, onSignedIn = {}) }

    private fun shot(name: String, dark: Boolean, screen: @Composable () -> Unit) {
        compose.setContent { Theme(dark) { screen() } }
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("design_renders/auth_$name.png")
    }
}
