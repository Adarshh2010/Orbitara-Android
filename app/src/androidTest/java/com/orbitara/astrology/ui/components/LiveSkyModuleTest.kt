package com.orbitara.astrology.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.orbitara.astrology.data.LiveSkyState
import com.orbitara.astrology.data.PlanetPosition
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Tests for the live sky surfaces.
 *
 * Before [LiveSkyState] existed, the home and explore screens filled this module from a
 * hardcoded list of planets and presented it as the current sky. The unavailable card is the
 * replacement for that lie, so the assertion that matters is that the reason reaches the screen
 * and that a retry is offered — an empty or silent module would leave the same gap the fabricated
 * data was invented to hide.
 */
class LiveSkyModuleTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun unavailable_showsTheReasonItGaveAndOffersRetry() {
        var retries = 0
        val reason = "No connection, and the on-device solver could not run."
        composeTestRule.setContent {
            LiveSkyUnavailableCard(reason = reason, onRetry = { retries++ })
        }

        // The reason is passed through verbatim rather than replaced with a generic string,
        // because "unavailable" alone does not tell the user whether to retry or fix their wifi.
        composeTestRule.onNodeWithText(reason, substring = true).assertIsDisplayed()

        composeTestRule.onNodeWithText("Live sky data unavailable").assertIsDisplayed()
        composeTestRule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }

    @Test
    fun live_rendersRealPositionsAndReportsTheTappedPlanet() {
        val mars = PlanetPosition(
            id = 4,
            name = "Mars",
            longitude = 12.5,
            rasiName = "Aries",
            degree = "12°30'",
            house = 1,
        )
        var tapped: PlanetPosition? = null

        composeTestRule.setContent {
            LiveSkyPlanetRow(
                sky = LiveSkyState.Live(
                    planets = listOf(mars),
                    source = LiveSkyState.Source.ON_DEVICE,
                    computedAtMs = System.currentTimeMillis(),
                ),
                onSelect = { tapped = it },
            )
        }

        // Asserted through the content description, not the visible Text, because the card calls
        // clearAndSetSemantics: it deliberately hides its four child labels behind one spoken
        // sentence so a screen reader says "Mars in Aries, at 12° 30'" instead of reading a glyph,
        // a name, a sign and a degree as four disconnected nodes. Looking for a "Mars" Text node
        // here is what the first version of this test got wrong — the node genuinely is not there,
        // and that is the component working as designed.
        composeTestRule.onNodeWithContentDescription("Mars in Aries", substring = true)
            .assertIsDisplayed()

        // The provenance line is real text and must stay readable: it is the sentence that tells
        // the user these positions were computed rather than invented.
        composeTestRule.onNodeWithText("computed on this device", substring = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Mars in Aries", substring = true)
            .performClick()

        assertEquals("Mars", tapped?.name)
    }
}
