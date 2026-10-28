package com.orbitara.astrology.ui.design

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.main.BottomNavBar
import com.orbitara.astrology.ui.main.MainDestination
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.MotionPreferences
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w360dp-h140dp-xhdpi")
class BottomNavigationTest {
    @get:Rule val compose = createComposeRule()

    @Composable private fun Theme(dark: Boolean, rtl: Boolean = false, content: @Composable () -> Unit) {
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
            LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).padding(top = 24.dp),
                    contentAlignment = Alignment.Center) { content() }
            }
        }
    }

    @Test fun everyTabKeepsItsSelectionSemanticsAndFullTouchTarget() {
        var selected by mutableStateOf(MainDestination.Home)
        var changes = 0
        compose.setContent { Theme(dark = true) { BottomNavBar(selected, { selected = it; changes++ }) } }
        compose.onNodeWithContentDescription("Home").assertIsSelected().performClick()
        assertEquals(0, changes)
        for (destination in MainDestination.entries.drop(1)) {
            val node = compose.onNodeWithContentDescription(destination.name)
            node.assertIsNotSelected().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()
            node.assertIsSelected()
        }
        assertEquals(4, changes)
    }

    @Test fun dockRendersEverySelectionInBothThemesAndRightToLeft() {
        var selected by mutableStateOf(MainDestination.Home)
        var dark by mutableStateOf(false)
        var rtl by mutableStateOf(false)
        compose.setContent { Theme(dark, rtl) { BottomNavBar(selected, {}) } }
        for (night in listOf(false, true)) for (destination in MainDestination.entries) {
            compose.runOnIdle { selected = destination; dark = night }
            compose.onNodeWithContentDescription(destination.name).assertIsSelected()
            compose.onRoot().captureRoboImage("design_renders/dock_${if (night) "night" else "day"}_${destination.name}.png")
        }
        compose.runOnIdle { rtl = true; selected = MainDestination.Home }
        compose.onNodeWithContentDescription("Home").assertIsSelected()
        compose.onRoot().captureRoboImage("design_renders/dock_rtl.png")
    }
}
