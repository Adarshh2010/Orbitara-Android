package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.CreditCatalog
import com.orbitara.astrology.data.CreditPack
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.premium.design.Benefit
import com.orbitara.astrology.ui.premium.design.CreditBalanceHero
import com.orbitara.astrology.ui.premium.design.DetailLine
import com.orbitara.astrology.ui.premium.design.ExpandableDetails
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.PaywallPlan
import com.orbitara.astrology.ui.premium.design.PlanSelector
import com.orbitara.astrology.ui.premium.design.PremiumPaywall
import com.orbitara.astrology.ui.premium.design.PurchaseStatus

private val CreditsPalette = PaywallPalette.Credits

/**
 * Credit top-ups.
 *
 * ### What changed
 *
 * This was a Material 3 `Scaffold` with a `TopAppBar` reading "Buy Credits" and a `LazyColumn`
 * of four bordered cards — the only purchase surface in the app that used stock Material
 * chrome, so it looked like a different product from the three paywalls it sits behind. It is
 * now built from the same [PremiumPaywall] shell as everything else.
 *
 * ### The pack list is a selector, not a list of buttons
 *
 * Previously each card *was* the purchase: tapping a pack launched checkout immediately. Four
 * one-tap purchase targets stacked in a scrolling list, with no confirmation step and no
 * selected state, is a mis-tap away from buying the wrong amount — and the packs differ by 10×.
 * Now the packs select, and a single CTA in the fixed footer buys the selected one. Same number
 * of taps to purchase deliberately (select is a tap the user was making anyway), but the tap that
 * spends money is now the one that says what it costs.
 *
 * ### Prices
 *
 * Read from [com.orbitara.astrology.data.BillingManager.creditPackages], resolved once when
 * offerings load. The old screen matched packs against `allPackages` — which only ever contained
 * `offerings.current` — so consumables configured in their own RevenueCat offering, the normal
 * arrangement, rendered as "Unavailable" for every user.
 */
@Composable
fun BuyCreditsScreen(onDismiss: () -> Unit) {
    val billing = SubscriptionManager.billingManager

    val creditPackages by billing?.creditPackages?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val offeringsLoaded by billing?.offeringsLoaded?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result
    val purchaseSurface = purchaseState.surface

    val balance = SubscriptionManager.walletTokens.intValue
    val processing = purchaseResult is PurchaseResult.InProgress

    val packs = CreditCatalog.packs

    // Default to the smallest pack. A "most popular" claim requires purchase analytics, and
    // the catalogue is not evidence of popularity. Bonus labels still make real pack value
    // visible without presenting an invented crowd preference.
    var selectedId by remember {
        mutableStateOf(packs.first().productId)
    }
    val selectedPack = remember(selectedId) {
        CreditCatalog.findByProductId(selectedId) ?: packs.first()
    }
    val selectedPackage = creditPackages[selectedPack.productId]
    val storeReady = selectedPackage != null

    /**
     * Set only after the *server* has confirmed the grant.
     *
     * Credits are granted backend-side and read back through `/sync-purchases`, so the number
     * shown here is `PurchaseResult.Success.creditsGranted` — the difference the server actually
     * applied — rather than `CreditPack.total`, which is only what the card advertises. Those can
     * disagree if the dashboard bonus differs from the catalogue, and the honest one to celebrate
     * is the one that landed.
     */
    var unlocked by remember { mutableStateOf<UnlockedProduct.Credits?>(null) }

    LaunchedEffect(Unit) {
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    LaunchedEffect(purchaseResult) {
        val result = purchaseResult
        if (result is PurchaseResult.Success &&
            purchaseSurface == AnalyticsManager.PaywallSurface.CreditPack
        ) {
            billing?.consumePurchaseResult()
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.CreditPack,
                plan = selectedPack.productId,
            )
            unlocked = UnlockedProduct.Credits(
                granted = result.creditsGranted,
                balance = SubscriptionManager.walletTokens.intValue,
                deliveryPending = result.deliveryPending,
            )
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        AnalyticsManager.logPaywallDismissed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            selectedPlan = selectedPack.productId,
            secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1000L,
        )
        onDismiss()
    }

    val plans = remember(creditPackages, offeringsLoaded) {
        packs.map { pack -> pack.toPlan(creditPackages[pack.productId]) }
    }
    val pendingQuestion = SubscriptionManager.pendingAskQuestion.value

    Box {
        PremiumPaywall(
            palette = CreditsPalette,
            eyebrow = "Credits",
            headline = if (pendingQuestion.isNotBlank()) {
                "Continue the\nconversation"
            } else {
                "Your questions\nare waiting"
            },
            subheadline = if (pendingQuestion.isNotBlank()) {
                "\u201c${pendingQuestion.take(96)}${if (pendingQuestion.length > 96) "\u2026" else ""}\u201d\n" +
                    "Choose how many questions you want to unlock."
            } else {
                "Choose how many questions you want to unlock. Credits never expire and do not renew."
            },
            benefits = CreditBenefits,
            ctaLabel = PricingFormatter.ctaWithPrice(
                "Unlock ${selectedPack.approxQuestions} questions",
                selectedPackage,
            ),
            renewalDisclosure = "One-time purchase · Credits don't expire and don't renew",
            processing = processing,
            ctaEnabled = storeReady,
            onClose = dismissWithTracking,
            onCta = {
                AnalyticsManager.logPaywallCtaTapped(
                    surface = AnalyticsManager.PaywallSurface.CreditPack,
                    plan = selectedPack.productId,
                    packageAvailable = storeReady,
                )
                billing?.purchaseCredits(selectedPack)
            },
            hero = { progress ->
                // The user's real balance. They are on this screen because it is low, and
                // showing the actual number is both more persuasive and less manipulative than
                // a headline about unlocking guidance.
                CreditBalanceHero(
                    balance = balance,
                    palette = CreditsPalette,
                    progress = progress,
                )
            },
            priceBlock = {
                PlanSelector(
                    plans = plans,
                    selectedId = selectedId,
                    palette = CreditsPalette,
                    onSelect = { plan ->
                        selectedId = plan.id
                        AnalyticsManager.logPaywallPlanSelected(plan.id, "buy_credits")
                    },
                )
            },
            status = {
                PurchaseStatus(
                    result = purchaseResult,
                    resultSurface = purchaseSurface,
                    surface = AnalyticsManager.PaywallSurface.CreditPack,
                    onDismiss = { billing?.consumePurchaseResult() },
                    onRetry = {
                        billing?.consumePurchaseResult()
                        billing?.refreshOfferings()
                    },
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            },
            details = { CreditDetails() },
        )

        unlocked?.let { product ->
            PremiumUnlockSuccess(
                product = product,
                onPrimaryAction = onDismiss,
                onDismiss = onDismiss,
            )
        }
    }
}

/**
 * A catalogue pack as a selectable row.
 *
 * The bonus is surfaced as the savings badge rather than buried in body text, because it is the
 * only honest differentiator between the packs — and it is read from [CreditPack.bonus], the same
 * field the grant is made from, so the number advertised and the number credited cannot drift.
 */
private fun CreditPack.toPlan(
    resolved: com.revenuecat.purchases.Package?,
): PaywallPlan {
    val perQuestion = PricingFormatter.perUnitPriceLabel(resolved, approxQuestions)
    return PaywallPlan(
        id = productId,
        title = "$approxQuestions questions",
        price = resolved?.product?.price?.formatted,
        savingsLabel = if (bonus > 0) "+$bonus bonus" else null,
        footnote = buildString {
            append("$total credits")
            if (perQuestion != null) append(" · $perQuestion / question")
        },
        recommended = false,
        available = resolved != null,
    )
}

private val CreditBenefits = listOf(
    Benefit(
        icon = Icons.Rounded.QuestionAnswer,
        label = "Ask anything",
        detail = "Career, relationships, timing — answered against your own chart.",
    ),
    Benefit(
        icon = Icons.Rounded.AllInclusive,
        label = "No expiry",
        detail = "Credits stay in your balance until you spend them.",
    ),
    Benefit(
        icon = Icons.Rounded.Bolt,
        label = "No commitment",
        detail = "A one-time payment. Nothing renews.",
    ),
)

@Composable
private fun CreditDetails() {
    ExpandableDetails(
        title = "How credits work",
        palette = CreditsPalette,
    ) {
        DetailLine(
            text = "One question costs ${SubscriptionManager.QUESTION_COST} credits. " +
                "Longer, deeper readings are a Pro feature rather than a bigger credit spend.",
            palette = CreditsPalette,
        )
        DetailLine(
            text = "Your balance is held on your account, so it follows you to any device " +
                "you sign in to.",
            palette = CreditsPalette,
        )
        // Stated plainly, because it is the genuinely useful comparison at this moment and the
        // user is entitled to know the cheaper path exists.
        DetailLine(
            text = "Orbitara Pro doesn't meter questions at all. If you ask often, the " +
                "subscription costs less than topping up.",
            palette = CreditsPalette,
        )
        DetailLine(
            text = "Credits are granted by our servers after Google Play confirms payment, " +
                "so they land on every device — even if you buy while offline and reconnect " +
                "later.",
            palette = CreditsPalette,
        )
    }
}
