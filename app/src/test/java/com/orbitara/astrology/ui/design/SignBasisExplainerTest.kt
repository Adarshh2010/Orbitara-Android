package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.orbitara.astrology.data.DailyReadingBasis
import com.orbitara.astrology.theme.CosmicTypography
import com.orbitara.astrology.theme.LocalOrbitaraColors
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SolarParchmentPalette
import com.orbitara.astrology.ui.home.today.HoroscopeCard
import com.orbitara.astrology.ui.home.today.basisNote
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w400dp-h860dp-xhdpi")
class SignBasisExplainerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun everySignBasisIsExplainedInFourPlainParts() {
        for (basis in DailyReadingBasis.entries) {
            val (title, parts) = basisNote(basis, "Pisces")
            assertEquals("Your ${basis.label} sign, Pisces", title)
            assertEquals(listOf("What it is", "What it shows", "How often it changes", "Reading today by it"), parts.map { it.first })
            assertTrue(parts.all { it.second.split(' ').size in 12..60 })
        }
    }

    @Test fun theInfoButtonOpensTheExplainerForTheChosenSign() {
        compose.setContent {
            CompositionLocalProvider(
                LocalOrbitaraColors provides SolarParchmentPalette,
                LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
            ) {
                MaterialTheme(colorScheme = lightColorScheme(), typography = CosmicTypography) {
                    Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).padding(24.dp)) {
                        HoroscopeCard(signName = "Libra", dateLabel = "2 Nov", reading = null, basis = DailyReadingBasis.MOON)
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("About your Moon sign").performClick()
        compose.onNodeWithText("Your Moon sign, Libra").assertIsDisplayed()
        compose.onNodeWithText("How often it changes").assertIsDisplayed()
        captureScreenRoboImage("design_renders/sign_basis_moon_light.png")
    }
}
