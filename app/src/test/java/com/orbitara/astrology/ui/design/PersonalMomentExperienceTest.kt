package com.orbitara.astrology.ui.design

import android.app.Application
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
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.moments.MomentEngine
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.PersonalMomentContent
import com.orbitara.astrology.utils.*
import org.junit.Assert.*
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
class PersonalMomentExperienceTest {
    @get:Rule val compose = createComposeRule()
    private val context = MomentEngine.Context("reader", 2026, 11, 1, 20758, 7, 18, 31, "Female", "Employed", "work", minutes = 5,
        contacts = listOf(MomentEngine.Contact("Saturn", "Sun", "square")))
    @Composable private fun Theme(dark: Boolean = false, scale: Float = 1f, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalDensity provides Density(density.density, scale), LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false)) {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
                Column(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).verticalScroll(rememberScrollState()).padding(16.dp)) { content() }
            }
        }
    }
    @Test fun theReadingHasOneThingToDoAndALine() {
        val pick = MomentEngine.choose(context).first { it.evidence != null }
        val line = com.orbitara.astrology.data.moments.MomentLines.pick("reader", context.dayNumber, MomentEngine.Part.EVENING)
        compose.setContent { Theme { PersonalMomentContent(pick, MomentEngine.Part.EVENING, line = line) } }
        compose.onNodeWithText("THIS EVENING").assertIsDisplayed()
        compose.onNodeWithText(pick.note.title).assertIsDisplayed()
        compose.onNodeWithText(pick.note.body).assertIsDisplayed()
        compose.onNodeWithText("Saturn is pressing on your Sun today").assertExists()
        compose.onNodeWithText("One thing to do", ignoreCase = true).assertExists()
        compose.onNodeWithText(pick.note.action).assertExists()
        compose.onNodeWithText("Mark done").assertExists()
        compose.onNodeWithText(line).assertExists()
        compose.onNodeWithText("Choose the time you have", substring = true).assertDoesNotExist()
        compose.onNodeWithText("A different angle").assertDoesNotExist()
        compose.onNodeWithText(pick.note.question).assertDoesNotExist()
        compose.onNodeWithText("Read more", substring = true).performScrollTo().performClick()
        compose.onNodeWithText(com.orbitara.astrology.data.readables.Readables.get(pick.note.related)!!.title).assertExists()
        compose.onNodeWithContentDescription("Close").performClick()
    }
    @Test fun orbitaraReadingTypographyAndOneLinkWorkInBothThemesAtDoubleTextSize() {
        val pick = MomentEngine.choose(context).first { it.evidence != null }
        var dark by mutableStateOf(false)
        var scale by mutableFloatStateOf(1f)
        compose.setContent { Theme(dark, scale) { PersonalMomentContent(pick, MomentEngine.Part.EVENING, line = "Recycle the waste, not your same stories.") } }
        for (night in listOf(false, true)) for (size in listOf(1f, 2f)) {
            compose.runOnIdle { dark = night; scale = size }
            compose.onNodeWithText("THIS EVENING").performScrollTo().assertIsDisplayed()
            compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "moment_${if (night) "night" else "day"}_$size.png").path)
            if (size == 1f) compose.onNodeWithTag("personal_moment").captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "moment_refined_${if (night) "night" else "day"}.png").path)
            compose.onNodeWithText(pick.evidence!!).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Read more", substring = true).performScrollTo().assertIsDisplayed()
        }
    }
}
