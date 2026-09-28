package com.orbitara.astrology.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Tests for the tab bar.
 *
 * These exist because of a bug that shipped through every green build: the bar painted
 * `glassmorphicBackground(tint = SystemDarkElevated.copy(alpha = 0.85f))` and called itself
 * translucent glass, but that modifier does not blur what is behind it — so the scrolling page
 * stayed legible *through* the bar and the Weekly Energy Graph's weekday labels rendered on top
 * of the tab labels. Nothing caught it because nothing looked at the bar at all.
 *
 * A unit test cannot see a bleed-through, and these tests do not claim to. What they do cover is
 * the contract the bar has to keep for the fix to stay meaningful: five tabs, each one reachable
 * and announced, exactly one selected at a time, and a re-tap on the current tab that does not
 * re-fire navigation.
 */
class BottomNavBarTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun allFiveTabs_arePresent() {
        composeTestRule.setContent {
            BottomNavBar(selectedDestination = MainDestination.Home, onItemSelected = {})
        }

        assertEquals(5, MainDestination.entries.size)
        listOf("Home", "Ask", "Journal", "Explore", "Profile").forEach { label ->
            composeTestRule.onNodeWithContentDescription(label).assertExists()
        }
    }

    @Test
    fun onlyTheCurrentTab_reportsSelected() {
        composeTestRule.setContent {
            BottomNavBar(selectedDestination = MainDestination.Journal, onItemSelected = {})
        }

        composeTestRule.onNodeWithContentDescription("Journal").assertIsSelected()
        listOf("Home", "Ask", "Explore", "Profile").forEach { other ->
            composeTestRule.onNodeWithContentDescription(other).assertIsNotSelected()
        }
    }

    @Test
    fun tappingAnotherTab_reportsThatTabsIndex() {
        var selected = MainDestination.Home
        composeTestRule.setContent {
            BottomNavBar(selectedDestination = MainDestination.Home, onItemSelected = { selected = it })
        }

        composeTestRule.onNodeWithContentDescription("Explore").performClick()

        assertEquals(MainDestination.Explore, selected)
    }

    @Test
    fun tappingTheCurrentTab_doesNotRenavigate() {
        var callbacks = 0
        composeTestRule.setContent {
            BottomNavBar(selectedDestination = MainDestination.Home, onItemSelected = { callbacks++ })
        }

        composeTestRule.onNodeWithContentDescription("Home").performClick()

        assertEquals(0, callbacks)
    }
}
