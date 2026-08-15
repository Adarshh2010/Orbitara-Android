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
            BottomNavBar(selectedIndex = 0, onItemSelected = {})
        }

        // Driven off the real list rather than five hardcoded strings, so renaming or adding a
        // destination fails here instead of silently leaving a tab untested.
        assertEquals(5, bottomNavItems.size)
        bottomNavItems.forEach { item ->
            composeTestRule.onNodeWithContentDescription(item.label).assertExists()
        }
    }

    @Test
    fun onlyTheCurrentTab_reportsSelected() {
        composeTestRule.setContent {
            BottomNavBar(selectedIndex = 2, onItemSelected = {})
        }

        // Selection is what a screen reader uses to say where you are. Without it the bar is
        // unusable non-visually: every tab announces identically.
        composeTestRule.onNodeWithContentDescription("Journal").assertIsSelected()
        bottomNavItems.filter { it.index != 2 }.forEach { other ->
            composeTestRule.onNodeWithContentDescription(other.label).assertIsNotSelected()
        }
    }

    @Test
    fun tappingAnotherTab_reportsThatTabsIndex() {
        var selected = 0
        composeTestRule.setContent {
            BottomNavBar(selectedIndex = 0, onItemSelected = { selected = it })
        }

        composeTestRule.onNodeWithContentDescription("Explore").performClick()

        assertEquals(3, selected)
    }

    @Test
    fun tappingTheCurrentTab_doesNotRenavigate() {
        var callbacks = 0
        composeTestRule.setContent {
            BottomNavBar(selectedIndex = 0, onItemSelected = { callbacks++ })
        }

        composeTestRule.onNodeWithContentDescription("Home").performClick()

        // Re-selecting the open tab firing navigation again is how a tab bar ends up resetting
        // scroll position or rebuilding a screen under the user's finger.
        assertEquals(0, callbacks)
    }
}
