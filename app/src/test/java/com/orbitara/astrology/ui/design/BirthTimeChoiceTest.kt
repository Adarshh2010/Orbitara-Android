package com.orbitara.astrology.ui.design

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.orbitara.astrology.ui.onboarding.BirthTimeScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** No birth time is ever saved, or shown, that the reader did not choose. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w412dp-h1100dp-xhdpi")
class BirthTimeChoiceTest {
    @get:Rule val compose = createComposeRule()

    // The Continue button ignores a tap within 350 ms of the last; the test clock starts at zero.
    @org.junit.Before fun clock() { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(2)) }

    @Test fun anUntouchedClockSavesNoTime() {
        var saved: String? = null
        compose.setContent { BirthTimeScreen(onNext = {}, onTimeCollected = { saved = it }) }
        compose.onNodeWithContentDescription("No time chosen yet", substring = true).assertExists()
        compose.onAllNodesWithText("12").assertCountEqualsZero()
        compose.onNodeWithText("Continue without a time").performClick()
        compose.runOnIdle { assertEquals("", saved) }
    }

    @Test fun choosingAmAloneIsNotATime() {
        var saved: String? = null
        compose.setContent { BirthTimeScreen(onNext = {}, onTimeCollected = { saved = it }) }
        compose.onNodeWithText("AM").performClick()
        compose.onNodeWithText("Continue without a time").performClick()
        compose.runOnIdle { assertEquals("", saved) }
    }

    @Test fun aChosenHourIsSaved() {
        var saved: String? = null
        compose.setContent { BirthTimeScreen(onNext = {}, onTimeCollected = { saved = it }) }
        compose.onNodeWithText("Set it with buttons").performScrollTo().performClick()
        compose.onAllNodesWithText("+").onFirst().performClick()
        compose.onNodeWithText("Continue").performClick()
        compose.runOnIdle { assertEquals("13:00", saved) }
    }

    @Test fun aSavedNoonIsStillARealTime() {
        var saved: String? = null
        compose.setContent { BirthTimeScreen(onNext = {}, initialTime = "12:00", onTimeCollected = { saved = it }) }
        compose.onNodeWithText("Continue").performClick()
        compose.runOnIdle { assertEquals("12:00", saved) }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.assertCountEqualsZero() =
        assertEquals(0, fetchSemanticsNodes().size)
}
