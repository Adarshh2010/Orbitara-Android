package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.animation.togetherWith
import com.orbitara.astrology.ui.premium.design.PaywallTokens
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.premium.design.Benefit
import com.orbitara.astrology.ui.premium.design.DetailLine
import com.orbitara.astrology.ui.premium.design.ExpandableDetails
import com.orbitara.astrology.ui.premium.design.CompatibilityHero
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.PaywallPlan
import com.orbitara.astrology.ui.premium.design.PaywallTextAction
import com.orbitara.astrology.ui.premium.design.PlanSelector
import com.orbitara.astrology.ui.premium.design.PremiumPaywall
import com.orbitara.astrology.ui.premium.design.ProSystemHero
import com.orbitara.astrology.ui.premium.design.PurchaseStatus
import com.orbitara.astrology.ui.premium.design.TarotSpreadHero
import com.orbitara.astrology.ui.premium.design.rememberCachedNatalChart
import com.orbitara.astrology.ui.premium.design.rememberProfileInitial

/**
 * How the subscription is presented for the reason the user arrived.
 *
 * Same product, same price, same plans — a different hero, headline and three benefits. This is
 * what stops a feature gate from feeling like a generic wall: somebody who just reached for a
 * three-card tarot spread is not there to read about their ascendant, and answering them with a
 * chart pitch is the single clearest "this is a template" signal a paywall can give.
 *
 * The story is derived from [PaywallContext] rather than passed in, so every existing
 * `showPaywall(...)` call site keeps working unchanged and automatically gets the right framing.
 */
private data class ProStory(
    val palette: PaywallPalette,
    val eyebrow: String,
    val headline: String,
    val subheadline: String,
    val benefits: List<Benefit>,
    val ctaBase: String,
    val hero: ProHeroKind,
    /** Stable id shared by the view, plan-select, CTA and dismissal events. */
    val trigger: String,
)

private enum class ProHeroKind { System, Tarot, Relationship }

/**
 * The Orbitara Pro paywall.
 *
 * ### What changed
 *
 * The screen this replaces was 1,013 lines and roughly three viewports tall: a decorative
 * sigil, a headline, a pricing pair, a **six-card 2×3 feature grid**, a four-card "what your
 * reading is calculated from" block, and then a `Spacer(260.dp)` reserving room for a sticky
 * CTA. Four things were wrong with that, and they compound.
 *
 * **The 260dp spacer was a measurement, not a constraint.** It was sized against the button
 * alone while the real footer is button + disclosure + two text links + navigation inset, so on
 * a tall device the CTA rendered *over* the feature grid — "Renews yearly" printed across
 * "Daily horoscopes". The fix is structural: the footer is now a sibling of the scroll region
 * (see [PremiumPaywall]), so no number needs keeping in sync with it.
 *
 * **Two of the six advertised features were not real.** "No interruptions · 100% ad-free
 * experience" described a benefit this app cannot deliver because it has no ads to remove —
 * there is no `InterstitialAd` or `AdView` anywhere in the codebase, only an *opt-in* rewarded
 * ad that mints credits. And "Unlimited Ask · Up to 360 credits monthly" contradicted itself in
 * six words. Both are replaced by what the code actually does: premium is unmetered
 * (`SubscriptionManager.decrementTokens` returns true for a subscriber without touching the
 * wallet), which is why a subscriber never needs the credit ad in the first place.
 *
 * **The natal chart is not part of Pro,** and the post-purchase screen said it was. That is
 * `SubscriptionManager`'s most explicitly documented boundary — the chart is a separate one-time
 * purchase, deliberately, and "anything that reads this must not also fall back to
 * isPremiumUser". Promising it to subscribers is a refund request with a delay on it. Neither
 * this screen nor [UnlockedProduct.Pro] mentions it.
 *
 * **The price was below the fold on short screens.** Annual-versus-monthly is a comparison, and
 * a comparison the reader has to scroll to reach is not one. The plan selector now lives in the
 * fixed footer.
 */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    /**
     * Null hides the credit-pack link.
     */
    onNavigateToCredits: (() -> Unit)? = null,
    /**
     * Overrides the ambient [SubscriptionManager.paywallContext].
     */
    contextOverride: PaywallContext? = null,
) {
    val billing = SubscriptionManager.billingManager

    val monthlyPackage by billing?.premiumProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val yearlyPackage by billing?.yearlyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result
    val purchaseSurface = purchaseState.surface

    val ambientContext by remember { SubscriptionManager.paywallContext }
    val context = contextOverride ?: ambientContext
    val story = remember(context) { storyFor(context) }

    val processing = purchaseResult is PurchaseResult.InProgress
    
    // 3-Step State Machine
    var currentStep by remember { mutableStateOf(PaywallStep.VALUE) }

    var annualSelected by remember { mutableStateOf(true) }
    LaunchedEffect(yearlyPackage, monthlyPackage) {
        if (yearlyPackage == null && monthlyPackage != null) annualSelected = false
    }

    val savingPercent = remember(yearlyPackage, monthlyPackage) {
        PricingFormatter.savingPercent(yearlyPackage, monthlyPackage)
    }
    val annualPerMonth = remember(yearlyPackage) {
        PricingFormatter.annualPerMonthLabel(yearlyPackage)
    }

    val plans = remember(yearlyPackage, monthlyPackage, savingPercent, annualPerMonth) {
        listOf(
            PaywallPlan(
                id = PLAN_ANNUAL,
                title = "Annual",
                price = PricingFormatter.priceLabel(yearlyPackage, ""),
                effectivePrice = annualPerMonth,
                savingsLabel = savingPercent?.let { "Save $it%" } ?: "Best value",
                footnote = "Billed once a year",
                recommended = true,
                available = yearlyPackage != null,
            ),
            PaywallPlan(
                id = PLAN_MONTHLY,
                title = "Monthly",
                price = PricingFormatter.priceLabel(monthlyPackage, ""),
                footnote = "Cancel any time",
                available = monthlyPackage != null,
            ),
        )
    }

    val selectedId = if (annualSelected) PLAN_ANNUAL else PLAN_MONTHLY
    val selectedPackage = if (annualSelected) yearlyPackage else monthlyPackage
    val storeReady = selectedPackage != null

    var unlocked by remember { mutableStateOf(false) }
    val alreadyEntitled = SubscriptionManager.isPremiumUser.value && !unlocked && !processing

    LaunchedEffect(story.trigger) {
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.Subscription,
            trigger = story.trigger,
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    LaunchedEffect(purchaseResult, purchaseSurface, SubscriptionManager.isPremiumUser.value) {
        val result = purchaseResult
        if (result is PurchaseResult.Success &&
            purchaseSurface == AnalyticsManager.PaywallSurface.Subscription &&
            SubscriptionManager.isPremiumUser.value
        ) {
            billing?.consumePurchaseResult()
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                plan = selectedId,
            )
            unlocked = true
        }
    }

    val openedAtMs = remember(story.trigger) { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        AnalyticsManager.logPaywallDismissed(
            surface = AnalyticsManager.PaywallSurface.Subscription,
            trigger = story.trigger,
            selectedPlan = selectedId,
            secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1000L,
        )
        onDismiss()
    }

    // Force close or success overlay if already entitled or unlocked
    if (unlocked || alreadyEntitled) {
        Box(modifier = Modifier.fillMaxSize().background(PaywallTokens.Ground)) {
            if (unlocked) {
                PremiumUnlockSuccess(
                    product = UnlockedProduct.Pro,
                    onPrimaryAction = onDismiss,
                    onDismiss = onDismiss,
                )
            } else {
                LaunchedEffect(Unit) { onDismiss() }
            }
        }
        return
    }

    // Main 3-Step Flow
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PaywallTokens.Ground)
    ) {
        // Subtle Background Glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            PaywallTokens.LuxuryGlow.copy(alpha = 0.4f),
                            Color.Transparent
                        ),
                        radius = 800f
                    )
                )
        )

        // Close Button
        androidx.compose.material3.IconButton(
            onClick = dismissWithTracking,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 48.dp, start = 8.dp)
        ) {
            androidx.compose.material3.Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close",
                tint = PaywallTokens.TextSecondary
            )
        }

        // GSAP-style slide/fade transition
        androidx.compose.animation.AnimatedContent(
            targetState = currentStep,
            label = "paywall_step",
            transitionSpec = {
                androidx.compose.animation.slideInVertically(
                    initialOffsetY = { fullHeight -> fullHeight / 8 },
                    animationSpec = androidx.compose.animation.core.tween(400, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                ) + androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(400)) togetherWith
                        androidx.compose.animation.slideOutVertically(
                            targetOffsetY = { fullHeight -> -fullHeight / 16 },
                            animationSpec = androidx.compose.animation.core.tween(400, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                        ) + androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(400))
            }
        ) { step ->
            when (step) {
                PaywallStep.VALUE -> PaywallStep1Value(
                    palette = story.palette,
                    onNext = { currentStep = PaywallStep.FEATURES }
                )
                PaywallStep.FEATURES -> PaywallStep2Features(
                    palette = story.palette,
                    onNext = { currentStep = PaywallStep.PRICING }
                )
                PaywallStep.PRICING -> PaywallStep3Pricing(
                    palette = story.palette,
                    plans = plans,
                    selectedId = selectedId,
                    onPlanSelect = { plan ->
                        annualSelected = plan.id == PLAN_ANNUAL
                        AnalyticsManager.logPaywallPlanSelected(plan.id, story.trigger)
                    },
                    processing = processing,
                    onCheckout = {
                        AnalyticsManager.logPaywallCtaTapped(
                            surface = AnalyticsManager.PaywallSurface.Subscription,
                            plan = selectedId,
                            packageAvailable = storeReady,
                        )
                        selectedPackage?.let { billing?.purchaseSubscription(it) }
                    }
                )
            }
        }
    }
}

private const val PLAN_ANNUAL = "annual"
private const val PLAN_MONTHLY = "monthly"

// ═══════════════════════════════════════════════════════════════════════════
//  STORIES
// ═══════════════════════════════════════════════════════════════════════════

private fun storyFor(context: PaywallContext): ProStory = when (context) {
    is PaywallContext.Tarot -> ProStory(
        palette = PaywallPalette.Tarot,
        eyebrow = "Orbitara Pro",
        headline = "Turn the\nwhole spread",
        subheadline = "Your daily card stays free. Pro opens the ${context.spread} — " +
            "past, present and what's forming.",
        benefits = TarotBenefits,
        ctaBase = "Start Orbitara Pro",
        hero = ProHeroKind.Tarot,
        trigger = "Tarot",
    )

    PaywallContext.Relationship -> ProStory(
        palette = PaywallPalette.Relationship,
        eyebrow = "Orbitara Pro",
        headline = "See what exists\nbetween you",
        // Was "Pro reads the two charts against each other, house by house." Neither half was
        // true: CompatibilityEngine compares two sun signs, and there is no house calculation
        // anywhere in the compatibility path — the matcher never collects a partner's birth time,
        // so houses cannot be computed even in principle. What Pro actually adds is the written
        // report, which is real and is what the sentence now sells.
        subheadline = "Scores are free and unlimited. Pro adds the full written reading " +
            "for the two of you.",
        benefits = RelationshipBenefits,
        ctaBase = "Start Orbitara Pro",
        hero = ProHeroKind.Relationship,
        trigger = "Relationship",
    )

    is PaywallContext.AskLimit -> ProStory(
        palette = PaywallPalette.Pro,
        eyebrow = "Orbitara Pro",
        headline = "Stop counting\ncredits",
        subheadline = "Pro asks aren't metered. Keep going as long as the conversation " +
            "is useful.",
        benefits = ProBenefits,
        ctaBase = "Start Orbitara Pro",
        hero = ProHeroKind.System,
        trigger = "AskLimit",
    )

    is PaywallContext.StreakRisk -> ProStory(
        palette = PaywallPalette.Pro,
        eyebrow = "Orbitara Pro",
        // Loss aversion, stated once and without a countdown. The streak is real — it comes
        // from StreakManager — so naming it is honest; dressing it as an expiring offer would
        // be manufactured urgency, which this design does not use.
        headline = "Keep your\n${context.streakDays}-day streak",
        subheadline = "Pro gives you a reason to open Orbitara every day: a reading that " +
            "changes with the sky, written against your chart.",
        benefits = ProBenefits,
        ctaBase = "Start Orbitara Pro",
        hero = ProHeroKind.System,
        trigger = "StreakRisk",
    )

    is PaywallContext.FeatureGate -> ProStory(
        palette = PaywallPalette.Pro,
        eyebrow = "Orbitara Pro",
        headline = "Unlock\n${context.feature}",
        subheadline = "It's part of Pro, along with everything else Orbitara reads from " +
            "your chart.",
        benefits = ProBenefits,
        ctaBase = "Start Orbitara Pro",
        hero = ProHeroKind.System,
        trigger = "FeatureGate_${context.feature.replace(' ', '_')}",
    )

    PaywallContext.Generic -> ProStory(
        palette = PaywallPalette.Pro,
        eyebrow = "Orbitara Pro",
        headline = "Meet the\nfull Orbitara",
        subheadline = "Your chart, your timing, your relationships — read together, " +
            "every day.",
        benefits = ProBenefits,
        ctaBase = "Start Orbitara Pro",
        hero = ProHeroKind.System,
        trigger = "Generic",
    )
}

// ═══════════════════════════════════════════════════════════════════════════
//  BENEFITS
//
//  Every line below corresponds to something that exists in this codebase. The check that
//  matters is not whether a claim sounds good but whether a grep finds the thing enforcing it:
//
//   • personalised readings   → CosmicOracleManager builds prompts from NatalChartData and
//                               VimshottariDasha.promptContext
//   • daily / transits        → PlanetaryTransitEngine + the daily horoscope path
//   • unmetered asks          → SubscriptionManager.decrementTokens returns true for premium
//                               without spending the wallet
//   • deeper readings         → SubscriptionManager.isDeepAnalysisActive routes to the
//                               reasoning tier via BackendApiClient.askCosmos(deepAnalysis)
//   • included reports        → SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS
//   • premium readings        → the FeatureGate call sites in ExploreScreen (palmistry,
//                               numerology, vastu, gemstones) and TarotScreen
//
//  Two claims from the old grid are deliberately absent. See the KDoc on [PremiumScreen].
// ═══════════════════════════════════════════════════════════════════════════

private val ProBenefits = listOf(
    Benefit(
        icon = Icons.Rounded.Insights,
        label = "See the patterns behind what keeps happening",
        detail = "Every answer uses your real placements and your current dasha.",
    ),
    Benefit(
        icon = Icons.Rounded.Today,
        label = "Know what's changing before you feel it",
        detail = "Daily readings built from live transits against your own chart.",
    ),
    Benefit(
        icon = Icons.Rounded.QuestionAnswer,
        label = "Ask the questions you usually keep to yourself",
        detail = "Questions aren't metered on Pro — no credits, no ads to watch.",
    ),
    // The credit allowance, stated for the one thing it genuinely does for a subscriber.
    //
    // Getting this row right took some care, because the obvious phrasing is a contradiction.
    // Pro is unmetered — the row above says so and `decrementTokens` enforces it — so "420
    // credits a month" cannot be sold as what buys the questions. That is exactly the
    // self-contradicting "Unlimited Ask · Up to 360 credits monthly" line this grid removed once
    // already, and re-adding it with a bigger number would be the same mistake.
    //
    // What is true, and worth saying, is that credits do not expire and are not clawed back when
    // a subscription ends. Nothing in the app revokes a balance: `resetLocalState` resets the
    // local mirror on sign-out but the server-side wallet persists, and the free tier spends from
    // the same wallet. So the allowance accumulates into a genuine cushion — a member who
    // subscribes for a few months and then stops is not cut off mid-conversation, they carry
    // several hundred credits' worth of questions into the free tier.
    //
    // Both halves of the sentence are checkable: the number against
    // SubscriptionManager.PREMIUM_MONTHLY_CREDITS and the backend constant it is pinned to, and
    // the non-expiry against the absence of any expiry path in the wallet.
    Benefit(
        icon = Icons.Rounded.AccountBalanceWallet,
        label = "${SubscriptionManager.PREMIUM_MONTHLY_CREDITS} credits a month, yours to keep",
        detail = "Added every month on top of unmetered questions. Credits never expire, so " +
            "they stay in your wallet even if you stop.",
    ),
    Benefit(
        icon = Icons.Rounded.Favorite,
        label = "Understand how two people actually meet",
        detail = "${SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS} full compatibility " +
            "reports included.",
    ),
    Benefit(
        icon = Icons.Rounded.AutoAwesome,
        label = "The readings most people never see",
        detail = "Palmistry, numerology, vastu, gemstones and the full tarot spread.",
    ),
)

private val TarotBenefits = listOf(
    Benefit(
        icon = Icons.Rounded.Style,
        label = "The full spread",
        detail = "Three cards read in sequence, not one card in isolation.",
    ),
    Benefit(
        icon = Icons.Rounded.Insights,
        label = "Read against your chart",
        detail = "The cards are interpreted alongside your placements, not generically.",
    ),
    Benefit(
        icon = Icons.Rounded.QuestionAnswer,
        label = "Ask about the pull",
        detail = "Follow a reading with as many questions as you like, unmetered.",
    ),
    Benefit(
        icon = Icons.Rounded.Bolt,
        label = "Everything else in Pro",
        detail = "Daily readings, compatibility, and the premium reports.",
    ),
)

// Three of these four rows described a synastry engine this app does not have.
//
// "Chart against chart" / "full synastry reports", and "with both charts in the answer", all
// asserted a comparison of two birth charts. CompatibilityEngine compares two sun signs — their
// angle, elements and modality — and the matcher collects only the partner's name and date of
// birth, so a second chart is not merely uncomputed but uncollectable. The brief's instruction is
// explicit: do not claim "full synastry" or "chart against chart" unless the engine performs those
// calculations. It does not.
//
// The rewritten rows sell the report, the named aspects and the unmetered follow-up questions, all
// of which are real. See the removal note in CompatibilityEngine for what it would take to make
// the original claims true.
private val RelationshipBenefits = listOf(
    Benefit(
        icon = Icons.Rounded.Favorite,
        label = "The full written reading",
        detail = "${SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS} complete compatibility " +
            "reports included with Pro.",
    ),
    Benefit(
        icon = Icons.Rounded.Insights,
        label = "Where it's easy, where it isn't",
        detail = "The angle between your signs named plainly, both kinds.",
    ),
    Benefit(
        icon = Icons.Rounded.QuestionAnswer,
        label = "Ask about them",
        detail = "Unmetered follow-up questions about the two of you.",
    ),
    Benefit(
        icon = Icons.Rounded.Today,
        label = "Everything else in Pro",
        detail = "Daily readings from live transits, and the premium reports.",
    ),
)

/**
 * The method claims, behind one tap.
 *
 * This is what the old screen showed as four full-width glass cards under the heading "What your
 * reading is calculated from". The content is worth keeping — it is the argument that lands with
 * a reader who knows Vedic astrology, and every line is verifiable against the code — but it is
 * *verification*, not *decision*, so it belongs behind a disclosure rather than between the
 * reader and the price.
 */
@Composable
private fun ProDetails(palette: PaywallPalette) {
    ExpandableDetails(
        title = "How your readings are calculated",
        palette = palette,
    ) {
        // No wrapping Column: ExpandableDetails already lays its content out in one with the
        // system's own spacing, and nesting a second would either double the gap or lose it.
        DetailLine(
            text = "Your exact birth time and coordinates — ascendant, house cusps and " +
                "every planet, not just your sun sign.",
            palette = palette,
        )
        DetailLine(
            text = "Sidereal positions on the Lahiri ayanamsa, the frame classical " +
                "jyotish is read against.",
            palette = palette,
        )
        DetailLine(
            text = "Nakshatra, nakshatra lord and your Vimshottari mahadasha, computed " +
                "from the Moon's longitude.",
            palette = palette,
        )
        DetailLine(
            text = "Today's transits compared against your own placements, refreshed " +
                "daily.",
            palette = palette,
        )
        // Stated on the paywall, not discovered after paying. This is the boundary
        // SubscriptionManager documents most emphatically, and the previous post-purchase
        // screen broke it by listing "your full natal chart" and "chart export" as things a
        // subscriber had just unlocked.
        DetailLine(
            text = "The natal chart PDF is a separate one-time unlock, not part of Pro.",
            palette = palette,
        )
    }
}
