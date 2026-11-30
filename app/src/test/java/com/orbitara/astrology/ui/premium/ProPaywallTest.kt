package com.orbitara.astrology.ui.premium

import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.ProWelcomeAction
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.viewmodel.AskViewModel
import com.orbitara.astrology.viewmodel.SubmitValidation
import org.junit.Assert.*
import org.junit.Test

class ProPaywallTest {
    @Test fun `activation returns to the feature that opened checkout`() {
        assertEquals(ProWelcomeAction.BACK_TO_FORECAST, proWelcomeAction(PaywallContext.FeatureGate("Your week"), false))
        assertEquals(ProWelcomeAction.BACK_TO_DRAFT, proWelcomeAction(PaywallContext.FeatureGate("Longer questions"), false))
        assertEquals(ProWelcomeAction.BACK_TO_ASK, proWelcomeAction(PaywallContext.Generic, true))
        assertEquals(ProWelcomeAction.CONTINUE, proWelcomeAction(PaywallContext.Generic, false, fromWallet = true))
        assertEquals(ProWelcomeAction.START_ASKING, proWelcomeAction(PaywallContext.Generic, false))
    }
    @Test fun `a store receipt still syncing does not show the Pro welcome`() {
        val pending = PurchaseResult.Success("Receipt confirmed", deliveryPending = true)
        val activated = PurchaseResult.Success("Pro is active")
        assertFalse(showSubscriptionConfirmation(pending, entitled = true))
        assertFalse(showSubscriptionConfirmation(activated, entitled = false))
        assertTrue(showSubscriptionConfirmation(activated, entitled = true))
    }

    @Test fun `checkout requires a price and rejects duplicate or already entitled purchases`() {
        assertTrue(canPurchasePro(hasProduct = true, busy = false, entitled = false))
        assertFalse(canPurchasePro(hasProduct = false, busy = false, entitled = false))
        assertFalse(canPurchasePro(hasProduct = true, busy = true, entitled = false))
        assertFalse(canPurchasePro(hasProduct = true, busy = false, entitled = true))
    }

    @Test fun `receipt discloses the full renewal price and cancellation for every interval`() {
        val prices = mapOf(ProPlan.Annual to "₹2,999/year", ProPlan.Monthly to "₹399/month", ProPlan.Weekly to "₹149/week")
        for ((plan, price) in prices) {
            val text = proRenewalDisclosure(ProPlanOption(plan, price, ""))
            assertTrue(text.startsWith(price))
            assertTrue(text.contains("Renews automatically"))
            assertTrue(text.contains("Cancel anytime"))
            assertFalse(text.contains("free trial"))
        }
    }

    @Test fun `a trial includes its duration, the full price after it and the first charge day`() {
        val text = proRenewalDisclosure(ProPlanOption(ProPlan.Annual, "€49.99/year", "", trial = "3 days free", trialEnds = "Nov 20"))
        assertEquals("Enjoy everything in Pro free for 3 days, then €49.99/year from Nov 20. Renews automatically. Cancel anytime.", text)
        assertTrue(text.contains("Renews automatically"))
        assertTrue(text.contains("Cancel anytime"))
    }

    @Test fun `trial lengths read in plain words`() {
        assertEquals("3 days free", trialLabel(3, "DAY"))
        assertEquals("1 week free", trialLabel(1, "WEEK"))
        assertEquals("1 month free", trialLabel(1, "MONTH"))
        assertNull(trialLabel(1, "YEAR"))
    }

    @Test fun `missing store price never becomes a free trial or invented price`() {
        val text = proRenewalDisclosure(ProPlanOption(ProPlan.Annual, null, "", trial = "3 days free"))
        assertEquals("Prices load from your store account.", text)
    }

    @Test fun `entry points match the attempted product and keep the real question cap`() {
        val contexts = listOf(PaywallContext.Generic, PaywallContext.AskLimit, PaywallContext.Relationship,
            PaywallContext.Tarot("Three cards"), PaywallContext.DestinyBlueprint(), PaywallContext.StreakRisk(7))
        for (context in contexts) {
            val benefits = proBenefits(context)
            assertTrue(benefits.any { it.title == "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day" })
            assertFalse((benefits.toString() + proPaywallCopy(context)).contains("unlimited", ignoreCase = true))
        }
        assertTrue(proBenefits(PaywallContext.Tarot("Three cards")).first().title.contains("three-card"))
        assertTrue(proBenefits(PaywallContext.DestinyBlueprint()).first().detail.contains("in-app"))
        assertEquals(proPaywallCopy(PaywallContext.Generic), proPaywallCopy(PaywallContext.StreakRisk(7)))
    }

    @Test fun `long drafts count all whitespace and unlock with Pro`() {
        val draft = List(301) { "word" }.joinToString("\u00A0")
        val ask = AskViewModel()
        assertEquals(301, AskViewModel.questionWordCount(draft))
        assertEquals(SubmitValidation.WordLimitExceeded(301, 300), ask.validateSubmit(draft, isPremium = false))
        assertEquals(SubmitValidation.Ok, ask.validateSubmit(draft, isPremium = true))
    }

    @Test fun `longer questions describe the actual benefit on the paywall`() {
        val context = PaywallContext.FeatureGate("Longer questions")
        assertTrue(proPaywallCopy(context).second.contains("drafts"))
        assertTrue(proMore.any { it.title == "Longer questions with more context" })
        assertFalse(proInventory.any { it.title.contains("No word limit", ignoreCase = true) })
    }
}
