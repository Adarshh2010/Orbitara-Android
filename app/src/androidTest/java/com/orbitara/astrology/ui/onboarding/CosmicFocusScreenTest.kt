package com.orbitara.astrology.ui.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CosmicFocusScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun noTopicIsPreselected_andSelectionControlsContinue() {
        var selected = ""
        var continued = false
        composeTestRule.setContent {
            CosmicFocusScreen(
                onNext = { continued = true },
                onFocusSelected = { selected = it },
            )
        }

        composeTestRule.onAllNodesWithText("Continue").assertCountEquals(0)
        composeTestRule.onNodeWithText("Career Path").performClick()
        composeTestRule.onNodeWithText("Continue").assertIsDisplayed().performClick()

        assertEquals("Career Path", selected)
        assertTrue(continued)
    }
}
