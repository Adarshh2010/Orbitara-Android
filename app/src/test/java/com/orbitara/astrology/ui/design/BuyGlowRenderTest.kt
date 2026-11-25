package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.theme.*
import androidx.compose.runtime.CompositionLocalProvider
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import com.orbitara.astrology.ui.compatibility.FoldedReportCard
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.PaywallCtaButton
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The compatibility buy card with its intimacy line, and the glowing buy buttons, by day and night. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w393dp-h852dp-xxhdpi")
class BuyGlowRenderTest {
    @get:Rule val compose = createComposeRule()

    @Composable private fun Theme(dark: Boolean, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = false, lowPowerDevice = false),
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                content()
            }
        }
    }

    @Test fun byDay() = render(night = false)

    @Test fun byNight() = render(night = true)

    private fun render(night: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Theme(dark = night) {
                val c = rememberTodayColors()
                Column(
                    Modifier.background(OrbitaraTheme.colors.canvas).verticalScroll(rememberScrollState()).padding(20.dp),
                ) {
                    FoldedReportCard(you = "You", them = "Rahul", cta = "Unlock the full report · ₹799", note = "One-time purchase. The PDF comes to your email too.", onUnlock = {})
                    Spacer(Modifier.height(36.dp))
                    Text("Every buy button: a gold halo that breathes, and a band of light that crosses it", style = TodayCaption, color = c.inkSecondary)
                    Spacer(Modifier.height(20.dp))
                    PaywallCtaButton(text = "Try 7 days free", loading = false, onClick = {}, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(28.dp))
                    PaywallCtaButton(text = "20 questions for ₹499", loading = false, onClick = {}, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(28.dp))
                }
            }
        }
        // Into the breath and mid-sweep, so the picture shows the effect rather than its first frame.
        compose.mainClock.advanceTimeBy(1_300)
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("design_renders/buy_glow_${if (night) "night" else "day"}.png")
    }
}
