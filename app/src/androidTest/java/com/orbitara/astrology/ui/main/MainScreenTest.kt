package com.orbitara.astrology.ui.main

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** UI tests for [com.orbitara.astrology.ui.main.MainScreen]. */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Before
  fun setup() {
    composeTestRule.setContent {
      BottomNavBar(
          selectedDestination = MainDestination.Home,
          onItemSelected = {}
      )
    }
  }

  @Test
  fun homeTab_exists() {
    composeTestRule.onNodeWithContentDescription("Home").assertExists()
  }
}
