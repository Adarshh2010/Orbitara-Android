package com.orbitara.astrology.ui.ask

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.viewmodel.SystemNoticeKind
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * Tests for the honest out-of-credits / failure states in Ask.
 *
 * This card replaced a canned fallback answer: when a request could not be paid for or could not
 * be completed, the app used to produce generic prose that was indistinguishable from a real
 * reading. The whole point of the card is that the user is told the truth, so the assertions here
 * are about the truth being on screen — the stated balance, the per-question cost, and an action
 * that matches the situation — not about pixels.
 */
class SystemNoticeCardTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun outOfCredits_statesBalanceAndCost() {
        composeTestRule.setContent {
            SystemNoticeCard(
                kind = SystemNoticeKind.OUT_OF_CREDITS,
                text = "This question needs more credits than you have right now.",
                balance = 10,
                onGetPro = {},
                onTopUp = {},
                onRetry = {},
            )
        }

        composeTestRule.onNodeWithText("You're out of credits").assertIsDisplayed()
        // "Not enough credits" with no numbers is unfalsifiable from the user's side. Both
        // figures have to be present for the top-up to be an informed decision.
        composeTestRule
            .onNodeWithText("Balance 10 \u00B7 ${SubscriptionManager.QUESTION_COST} per question")
            .assertIsDisplayed()
    }

    @Test
    fun outOfCredits_offersBothPurchasePaths() {
        var pro = 0
        var topUp = 0
        composeTestRule.setContent {
            SystemNoticeCard(
                kind = SystemNoticeKind.OUT_OF_CREDITS,
                text = "Out of credits.",
                balance = 0,
                onGetPro = { pro++ },
                onTopUp = { topUp++ },
                onRetry = {},
            )
        }

        composeTestRule.onNodeWithText("Get Pro").performClick()
        composeTestRule.onNodeWithText("Top up").performClick()

        // Two different people hit this state — the heavy asker and the occasional one. Losing
        // either action turns the card into a wall for one of them.
        assertEquals(1, pro)
        assertEquals(1, topUp)
    }

    @Test
    fun requestFailed_offersRetryAndDoesNotFakeAnAnswer() {
        var retries = 0
        val message = "The reading service didn't respond."
        composeTestRule.setContent {
            SystemNoticeCard(
                kind = SystemNoticeKind.REQUEST_FAILED,
                text = message,
                balance = 120,
                onGetPro = {},
                onTopUp = {},
                onRetry = { retries++ },
            )
        }

        composeTestRule.onNodeWithText("Couldn't complete that").assertIsDisplayed()
        composeTestRule.onNodeWithText(message).assertIsDisplayed()
        composeTestRule.onNodeWithText("Try again").performClick()

        assertEquals(1, retries)
    }

    @Test
    fun requestFailed_doesNotShowBillingActions() {
        composeTestRule.setContent {
            SystemNoticeCard(
                kind = SystemNoticeKind.REQUEST_FAILED,
                text = "Network unavailable.",
                balance = 120,
                onGetPro = {},
                onTopUp = {},
                onRetry = {},
            )
        }

        // A failure on our side must not be monetised. Asking someone to buy Pro because a
        // request timed out is the reading of that state we do not want to ship.
        composeTestRule.onNodeWithText("Get Pro").assertDoesNotExist()
        composeTestRule.onNodeWithText("Top up").assertDoesNotExist()
    }

    @Test
    fun premiumRequired_pointsAtWhatIsIncluded() {
        var pro = 0
        composeTestRule.setContent {
            SystemNoticeCard(
                kind = SystemNoticeKind.PREMIUM_REQUIRED,
                text = "Deep analysis is part of Orbitara Pro.",
                balance = 120,
                onGetPro = { pro++ },
                onTopUp = {},
                onRetry = {},
            )
        }

        composeTestRule.onNodeWithText("Part of Orbitara Pro").assertIsDisplayed()
        composeTestRule.onNodeWithText("See what's included").performClick()

        assertEquals(1, pro)
    }

    @Test
    fun safetyBoundary_hasPlainProductCopyAndNoRetryOrPurchaseAction() {
        composeTestRule.setContent {
            SystemNoticeCard(
                kind = SystemNoticeKind.SAFETY_BOUNDARY,
                titleOverride = "This needs medical guidance",
                text = "A birth chart cannot diagnose illness.",
                balance = 0,
                onGetPro = {},
                onTopUp = {},
                onRetry = {},
            )
        }

        composeTestRule.onNodeWithText("This needs medical guidance").assertIsDisplayed()
        composeTestRule.onNodeWithText("A birth chart cannot diagnose illness.").assertIsDisplayed()
        composeTestRule.onNodeWithText("Try again").assertDoesNotExist()
        composeTestRule.onNodeWithText("Get Pro").assertDoesNotExist()
    }
}
