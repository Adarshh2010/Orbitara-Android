package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.premium.design.Benefit
import com.orbitara.astrology.ui.premium.design.DetailLine
import com.orbitara.astrology.ui.premium.design.ExpandableDetails
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.PaywallPlan
import com.orbitara.astrology.ui.premium.design.PaywallTextAction
import com.orbitara.astrology.ui.premium.design.PlanSelector
import com.orbitara.astrology.ui.premium.design.PremiumPaywall
import com.orbitara.astrology.ui.premium.design.ProSystemHero
import com.orbitara.astrology.ui.premium.design.PurchaseStatus
import com.orbitara.astrology.ui.premium.design.rememberCachedNatalChart

/** The three recurring products Orbitara sells. IDs also match the RevenueCat products. */
private enum class ProPlan(
    val productId: String,
    val title: String,
    val periodLabel: String,
) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Annual", "year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week"),
}

private data class PaywallStory(
    val eyebrow: String,
    val headline: String,
    val subheadline: String,
    val leadIcon: ImageVector,
    val leadLabel: String,
    val leadDetail: String,
)

/**
 * Native, context-aware Orbitara Pro subscription sheet.
 *
 * Prices and savings always come from RevenueCat's active Google Play offering. Motion is
 * provided by the shared paywall system and automatically stops for reduced-motion or
 * low-power users.
 */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    onNavigateToCredits: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val billing = SubscriptionManager.billingManager
    val paywallContext = SubscriptionManager.paywallContext.value
    val trigger = remember(paywallContext) { paywallTrigger(paywallContext) }
    val story = remember(paywallContext) { storyFor(paywallContext) }
    val cachedChart by rememberCachedNatalChart()

    val annualPackage by billing?.yearlyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val monthlyPackage by billing?.premiumProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val weeklyPackage by billing?.weeklyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val offeringsLoaded by billing?.offeringsLoaded?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }
    val purchaseState by billing?.purchaseState?.collectAsState(
        initial = BillingManager.PurchaseState(),
    ) ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    var selectedPlanName by rememberSaveable { mutableStateOf(ProPlan.Annual.name) }
    var localError by remember { mutableStateOf<String?>(null) }
    var restoreRequested by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    val selectedPlan = runCatching { ProPlan.valueOf(selectedPlanName) }
        .getOrDefault(ProPlan.Annual)
    val packages = remember(annualPackage, monthlyPackage, weeklyPackage) {
        mapOf(
            ProPlan.Annual to annualPackage,
            ProPlan.Monthly to monthlyPackage,
            ProPlan.Weekly to weeklyPackage,
        )
    }

    // Annual is the value anchor, but never leave the selector on a missing SKU.
    LaunchedEffect(offeringsLoaded, annualPackage, monthlyPackage, weeklyPackage) {
        if (offeringsLoaded && packages[selectedPlan] == null) {
            packages.entries.firstOrNull { it.value != null }?.let {
                selectedPlanName = it.key.name
            }
        }
        if (packages.values.any { it != null }) localError = null
    }

    LaunchedEffect(Unit) {
        // Billing results are shared between purchase surfaces. Clear a stale credit-pack or
        // one-time-purchase result before opening this funnel.
        billing?.consumePurchaseResult()
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.Subscription,
            trigger = trigger,
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    val purchaseResult = purchaseState.result
    val isProcessing = purchaseResult is PurchaseResult.InProgress
    val entitlementActive = SubscriptionManager.isPremiumUser.value

    LaunchedEffect(purchaseResult, entitlementActive) {
        val isThisPurchase = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription
        val isThisRestore = purchaseState.surface == null && restoreRequested
        if (purchaseResult is PurchaseResult.Success && entitlementActive &&
            (isThisPurchase || isThisRestore)
        ) {
            completed = true
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                plan = if (isThisRestore) "restore" else selectedPlan.productId,
            )
            if (isThisPurchase) {
                val credits = when (selectedPlan) {
                    ProPlan.Annual -> SubscriptionManager.PREMIUM_ANNUAL_CREDITS
                    ProPlan.Monthly -> SubscriptionManager.PREMIUM_MONTHLY_CREDITS
                    ProPlan.Weekly -> SubscriptionManager.PREMIUM_WEEKLY_CREDITS
                }
                SubscriptionManager.showCelebration(
                    planTitle = "Orbitara Pro ${selectedPlan.title}",
                    credits = credits,
                )
            }
            billing?.consumePurchaseResult()
            onDismiss()
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        if (!completed) {
            AnalyticsManager.logPaywallDismissed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                trigger = trigger,
                selectedPlan = selectedPlan.productId,
                secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1_000L,
            )
        }
        onDismiss()
    }

    val annualSavings = PricingFormatter.savingPercent(annualPackage, monthlyPackage)
    val planRows = listOf(
        PaywallPlan(
            id = ProPlan.Annual.productId,
            title = "Annual",
            price = PricingFormatter.priceLabel(annualPackage, " / year"),
            effectivePrice = PricingFormatter.perUnitPriceLabel(annualPackage, 12),
            savingsLabel = annualSavings?.let { "SAVE $it%" },
            footnote = "Best value · renews yearly",
            recommended = true,
            available = !offeringsLoaded || annualPackage != null,
        ),
        PaywallPlan(
            id = ProPlan.Monthly.productId,
            title = "Monthly",
            price = PricingFormatter.priceLabel(monthlyPackage, " / month"),
            footnote = "Flexible · renews monthly",
            available = !offeringsLoaded || monthlyPackage != null,
        ),
        PaywallPlan(
            id = ProPlan.Weekly.productId,
            title = "Weekly",
            price = PricingFormatter.priceLabel(weeklyPackage, " / week"),
            footnote = "Short-term access · renews weekly",
            available = !offeringsLoaded || weeklyPackage != null,
        ),
    )

    val selectedPackage = packages[selectedPlan]
    val selectedPrice = selectedPackage?.product?.price?.formatted
    val ctaLabel = when {
        selectedPackage == null && !offeringsLoaded -> "Loading local prices…"
        selectedPackage == null -> "Plan unavailable"
        else -> "Continue with ${selectedPlan.title} · $selectedPrice"
    }
    val renewalDisclosure = selectedPrice?.let {
        "$it billed every ${selectedPlan.periodLabel}. Auto-renews unless cancelled in Google Play."
    } ?: "Your exact local price and renewal terms appear before you confirm in Google Play."

    val displayedResult = localError?.let { PurchaseResult.Error(it) } ?: purchaseResult
    val displayedSurface = if (localError != null) {
        AnalyticsManager.PaywallSurface.Subscription
    } else {
        purchaseState.surface
    }

    PremiumPaywall(
        palette = PaywallPalette.Pro,
        eyebrow = story.eyebrow,
        headline = story.headline,
        subheadline = story.subheadline,
        benefits = listOf(
            Benefit(story.leadIcon, story.leadLabel, story.leadDetail),
            Benefit(
                Icons.Rounded.Psychology,
                "Unmetered guidance",
                "Ask without credit deductions, subject to fair use.",
            ),
            Benefit(
                Icons.Rounded.Explore,
                "Your timing, connected",
                "Transits, dashas and forecasts read against your birth chart.",
            ),
        ),
        ctaLabel = ctaLabel,
        renewalDisclosure = renewalDisclosure,
        onClose = dismissWithTracking,
        onCta = {
            localError = null
            restoreRequested = false
            AnalyticsManager.logPaywallCtaTapped(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                plan = selectedPlan.productId,
                packageAvailable = selectedPackage != null,
            )
            if (selectedPackage == null) {
                localError = if (offeringsLoaded) {
                    "That plan is not available right now. Refresh prices or choose another plan."
                } else {
                    "Still connecting to Google Play. Please try again in a moment."
                }
                billing?.refreshOfferings()
            } else {
                billing?.purchaseSubscription(selectedPackage)
            }
        },
        modifier = modifier,
        processing = isProcessing,
        ctaEnabled = billing != null && !isProcessing && selectedPackage != null,
        hero = { progress ->
            ProSystemHero(
                chart = cachedChart,
                palette = PaywallPalette.Pro,
                progress = progress,
            )
        },
        priceBlock = {
            PlanSelector(
                plans = planRows,
                selectedId = selectedPlan.productId,
                palette = PaywallPalette.Pro,
                onSelect = { row ->
                    ProPlan.entries.firstOrNull { it.productId == row.id }?.let { plan ->
                        selectedPlanName = plan.name
                        localError = null
                        AnalyticsManager.logPaywallPlanSelected(
                            plan = plan.productId,
                            trigger = trigger,
                        )
                    }
                },
            )
        },
        status = {
            PurchaseStatus(
                result = displayedResult,
                resultSurface = displayedSurface,
                surface = AnalyticsManager.PaywallSurface.Subscription,
                onDismiss = {
                    localError = null
                    billing?.consumePurchaseResult()
                },
                onRetry = if (displayedResult is PurchaseResult.Error) {
                    {
                        localError = null
                        billing?.consumePurchaseResult()
                        billing?.refreshOfferings()
                    }
                } else null,
            )
        },
        details = {
            ExpandableDetails(
                title = "Everything included in Pro",
                palette = PaywallPalette.Pro,
            ) {
                DetailLine("Full three-card tarot synthesis and relationship readings.", PaywallPalette.Pro)
                DetailLine("Ad-free access across every reading and forecast.", PaywallPalette.Pro)
                DetailLine("Subscription credit top-ups remain in your wallet if you cancel.", PaywallPalette.Pro)
                DetailLine("Your subscription works across devices on the same account.", PaywallPalette.Pro)
            }
        },
        footerExtra = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                PaywallTextAction(
                    label = "Restore purchases",
                    enabled = !isProcessing,
                    onClick = {
                        localError = null
                        restoreRequested = true
                        billing?.restorePurchases()
                    },
                )
                Spacer(modifier = Modifier.width(4.dp))
                PaywallTextAction(
                    label = "Buy credits instead",
                    enabled = !isProcessing,
                    onClick = onNavigateToCredits,
                )
            }
        },
    )
}

private fun storyFor(context: PaywallContext): PaywallStory = when (context) {
    PaywallContext.AskLimit -> PaywallStory(
        eyebrow = "Keep the conversation going",
        headline = "Your questions deserve more than a limit",
        subheadline = "Continue the reading while the context is still fresh — with every answer grounded in your chart.",
        leadIcon = Icons.Rounded.AutoAwesome,
        leadLabel = "Continue in context",
        leadDetail = "Keep this reading flowing without starting over.",
    )
    is PaywallContext.FeatureGate -> PaywallStory(
        eyebrow = "Made for your chart",
        headline = "Open ${context.feature}",
        subheadline = "Turn the placements you have already explored into a deeper, connected reading.",
        leadIcon = Icons.Rounded.AutoAwesome,
        leadLabel = context.feature,
        leadDetail = "Unlock the complete experience, personalized to your birth data.",
    )
    is PaywallContext.StreakRisk -> PaywallStory(
        eyebrow = "Your daily ritual",
        headline = "Keep your momentum",
        subheadline = "Make the next check-in part of a continuous story, not another isolated horoscope.",
        leadIcon = Icons.Rounded.AutoAwesome,
        leadLabel = "${context.streakDays}-day rhythm",
        leadDetail = "Stay consistent with an ad-free daily practice.",
    )
    is PaywallContext.Tarot -> PaywallStory(
        eyebrow = "The full spread",
        headline = "See what the cards are connecting",
        subheadline = "Go beyond one card with a complete ${context.spread} interpreted alongside your current sky.",
        leadIcon = Icons.Rounded.AutoAwesome,
        leadLabel = "Deeper tarot",
        leadDetail = "Full spreads with one connected interpretation.",
    )
    PaywallContext.Relationship -> PaywallStory(
        eyebrow = "Two charts, one story",
        headline = "Understand the pattern between you",
        subheadline = "See where your charts support, challenge and change each other across the moments that matter.",
        leadIcon = Icons.Rounded.Favorite,
        leadLabel = "Relationship depth",
        leadDetail = "Synastry insights across your complete charts.",
    )
    is PaywallContext.DestinyBlueprint -> PaywallStory(
        eyebrow = "Your blueprint is ready",
        headline = "See the pattern only your chart can show",
        subheadline = "Open the complete reading built from your birth time, place and planetary pattern.",
        leadIcon = Icons.Rounded.AutoAwesome,
        leadLabel = "Your full blueprint",
        leadDetail = "Reveal the themes, timing and next chapter in one place.",
    )
    PaywallContext.Generic -> PaywallStory(
        eyebrow = "Orbitara Pro",
        headline = "Your sky, fully unlocked",
        subheadline = "One membership for deeper answers, relationship insight and the timing behind what comes next.",
        leadIcon = Icons.Rounded.AutoAwesome,
        leadLabel = "One connected reading",
        leadDetail = "Every insight builds on the same personal chart.",
    )
}

private fun paywallTrigger(context: PaywallContext): String = when (context) {
    PaywallContext.Generic -> "generic"
    PaywallContext.AskLimit -> "ask_limit"
    is PaywallContext.FeatureGate -> "feature_${context.feature.lowercase().replace(' ', '_')}"
    is PaywallContext.StreakRisk -> "streak_risk"
    is PaywallContext.Tarot -> "tarot"
    PaywallContext.Relationship -> "relationship"
    is PaywallContext.DestinyBlueprint -> "destiny_blueprint"
}
