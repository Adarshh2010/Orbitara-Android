package com.orbitara.astrology.ui.design

import android.app.Application
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.orbitara.astrology.data.LibraryProgress
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.explore.LibraryPage
import com.orbitara.astrology.utils.*
import org.junit.Before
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
class LibraryExperienceTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    @Before fun clear() { context.getSharedPreferences(LibraryProgress.PREFS, Context.MODE_PRIVATE).edit().clear().commit() }
    @Composable private fun Theme(dark: Boolean = false, scale: Float = 1f, content: @Composable () -> Unit) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalOrbitaraColors provides if (dark) CelestialObsidianPalette else SolarParchmentPalette,
            LocalDensity provides Density(density.density, scale),
            LocalMotionPreferences provides MotionPreferences(reduceMotion = true, lowPowerDevice = false),
        ) { MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme(), typography = CosmicTypography) {
            Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) { content() }
        } }
    }
    private fun capture(name: String) = compose.onRoot().captureRoboImage(File(System.getProperty("roborazzi.output.dir") ?: "design_renders", "library_$name.png").path)
    private fun reveal(tag: String) {
        compose.onNodeWithTag("library_list").performScrollToNode(hasTestTag(tag))
    }
    @Test fun searchSaveAndSavedShelfWorkTogether() {
        compose.setContent { Theme { LibraryPage({}, UserProfile()) } }
        compose.onNodeWithTag("library_search").performTextInput("Venus Taurus")
        reveal("library_read:placement_venus_taurus")
        compose.onNodeWithTag("library_read:placement_venus_taurus").assertIsDisplayed()
        compose.onNodeWithContentDescription("Save read: Venus in Taurus").performClick()
        reveal("library_filter:Saved")
        compose.onNodeWithTag("library_filter:Saved").performClick()
        reveal("library_read:placement_venus_taurus")
        compose.onNodeWithTag("library_read:placement_venus_taurus").assertIsDisplayed()
        capture("search_saved")
        compose.onNodeWithContentDescription("Remove saved read: Venus in Taurus").performClick()
        compose.onNodeWithText("Keep something for later. Tap Save beside any read and find it here.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Show every read").performClick()
        compose.onNodeWithTag("library_search").performScrollTo().assertTextContains("Search the library")
    }
    @Test fun openingDoesNotMarkReadAndExplicitCompletionUpdatesTheUnreadShelf() {
        compose.setContent { Theme { LibraryPage({}, UserProfile()) } }
        compose.onNodeWithTag("library_search").performTextInput("waxing crescent")
        reveal("library_read:moon_waxing_crescent")
        compose.onNodeWithTag("library_read:moon_waxing_crescent").performClick()
        compose.onNodeWithText("Save for later").performScrollTo().performClick()
        compose.onNodeWithText("Mark as read").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Sources and scope", ignoreCase = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("NASA Science · Moon phases").assertExists()
        compose.onNodeWithText("Mark as read").performScrollTo().performClick()
        compose.onNodeWithText("Read · mark unread").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithTag("library_filter:Unread").performScrollTo().performClick()
        compose.onNodeWithTag("library_read:moon_waxing_crescent").assertDoesNotExist()
    }
    @Test fun dayAndNightAndLargeTextKeepSearchAndFiltersReachable() {
        var dark by mutableStateOf(false)
        var scale by mutableFloatStateOf(1f)
        compose.setContent { Theme(dark, scale) { LibraryPage({}, UserProfile()) } }
        for (night in listOf(false, true)) for (textScale in listOf(1f, 2f)) {
            compose.runOnIdle { dark = night; scale = textScale }
            compose.onNodeWithTag("library_search").performScrollTo().assertIsDisplayed()
            capture("${if (night) "night" else "day"}_$textScale")
            reveal("library_filter:Saved")
        compose.onNodeWithTag("library_filter:Saved").performClick()
            compose.onNodeWithText("Show every read").performScrollTo().assertIsDisplayed().performClick()
        }
    }
    @Test fun aReadingPathOpensInItsAuthoredOrder() {
        compose.setContent { Theme { LibraryPage({}, UserProfile()) } }
        reveal("library_paths")
        compose.onNodeWithTag("library_paths").performScrollToNode(hasTestTag("library_path:start"))
        compose.onNodeWithTag("library_path:start").performClick()
        reveal("library_read:guide_showing_work")
        compose.onNodeWithTag("library_read:guide_showing_work").assertIsDisplayed()
        compose.onNodeWithTag("library_read:guide_birth_time").assertDoesNotExist()
        compose.onNodeWithText("Back to every read").performScrollTo().performClick()
        compose.onNodeWithTag("library_search").performScrollTo().assertIsDisplayed()
    }
}
