package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.revenuecat.purchases.models.StoreProduct

internal enum class ProPlan(val productId: String, val title: String, val period: String) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week"),
}

internal data class ProPlanOption(
    val plan: ProPlan,
    val price: String?,
    val detail: String,
    val saving: Int? = null,
    val trial: String? = null,
    val usdReference: String? = null,
    /** The live price spread over its days, so a yearly total reads at its daily scale. */
    val perDay: String? = null,
)

internal data class ProBenefit(val title: String, val detail: String)
internal const val PRO_PAYWALL_PLACEMENT = "pro_paywall_v5_editorial"

/** Billing stays in the existing store path; this screen presents its live products. */
@Composable
fun PremiumScreen(onDismiss: () -> Unit, paywallContext: PaywallContext? = null, modifier: Modifier = Modifier) {
    val billing = SubscriptionManager.billingManager
    val annual by billing?.yearlyProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val monthly by billing?.premiumProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val weekly by billing?.weeklyProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val loaded by billing?.offeringsLoaded?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    var selected by rememberSaveable { mutableStateOf(ProPlan.Annual) }
    var showTerms by remember { mutableStateOf(false) }
    var restoring by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }
    val products = remember(annual, monthly, weekly) {
        mapOf(ProPlan.Annual to annual, ProPlan.Monthly to monthly, ProPlan.Weekly to weekly)
    }
    val result = purchaseState.result
    val pendingDelivery = result is PurchaseResult.Success && result.deliveryPending
    val busy = result is PurchaseResult.InProgress || pendingDelivery
    val entitled = SubscriptionManager.isPremiumUser.value
    val openedAt = remember { System.currentTimeMillis() }
    val dismiss = {
        if (!completed) AnalyticsManager.logPaywallDismissed(
            AnalyticsManager.PaywallSurface.Subscription, PRO_PAYWALL_PLACEMENT,
            selected.productId, (System.currentTimeMillis() - openedAt) / 1_000L,
        )
        onDismiss()
    }
    BackHandler { if (result !is PurchaseResult.InProgress) dismiss() }
    LaunchedEffect(Unit) {
        // Preserve an in-flight operation when the activity is recreated.
        if (purchaseState.result !is PurchaseResult.InProgress && !pendingDelivery) billing?.consumePurchaseResult()
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(AnalyticsManager.PaywallSurface.Subscription, PRO_PAYWALL_PLACEMENT, entitled)
    }
    LaunchedEffect(loaded, annual, monthly, weekly) {
        if (loaded && products[selected] == null) products.entries.firstOrNull { it.value != null }?.key?.let { selected = it }
    }
    LaunchedEffect(result, purchaseState.surface, entitled) {
        val relevant = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription || restoring
        if (!relevant) return@LaunchedEffect
        when (result) {
            is PurchaseResult.Error -> { error = result.message; note = null; restoring = false }
            is PurchaseResult.Success -> {
                note = result.message
                error = null
                if (entitled && !completed) {
                    completed = true
                    if (!restoring) {
                        AnalyticsManager.logUnlockConfirmed(AnalyticsManager.PaywallSurface.Subscription, selected.productId)
                        SubscriptionManager.showCelebration("Orbitara Pro ${selected.title}")
                    }
                    billing?.consumePurchaseResult()
                    onDismiss()
                }
                if (!result.deliveryPending) restoring = false
            }
            PurchaseResult.Cancelled -> { error = null; note = null; restoring = false }
            else -> Unit
        }
    }
    val activeContext = paywallContext ?: SubscriptionManager.paywallContext.value
    val profile by com.orbitara.astrology.data.UserManager.profileFlow.collectAsState()
    val remoteCopy = remember { RemoteAppConfig.current.paywallFor("pro") }
    val copy = proPaywallCopy(activeContext)
    val options = products.map { (plan, product) ->
        val equivalent = when (plan) {
            ProPlan.Annual -> PricingFormatter.perUnitPriceLabel(product, 12)
            ProPlan.Weekly -> PricingFormatter.weeklyPerMonthLabel(product)
            ProPlan.Monthly -> null
        }
        ProPlanOption(
            plan = plan,
            price = PricingFormatter.priceLabel(product, "/${plan.period}"),
            detail = when (plan) {
                ProPlan.Annual -> equivalent?.let { "$it/month equivalent" } ?: "Billed once a year"
                ProPlan.Monthly -> "Billed every month"
                ProPlan.Weekly -> equivalent?.let { "About $it/month equivalent" } ?: "Billed every week"
            },
            saving = if (plan == ProPlan.Annual) PricingFormatter.savingPercent(annual, monthly) else null,
            trial = trialSummary(product),
            perDay = PricingFormatter.perUnitPriceLabel(product, when (plan) { ProPlan.Annual -> 365; ProPlan.Monthly -> 30; ProPlan.Weekly -> 7 }),
        )
    }
    ProPaywallContent(
        headline = remoteCopy?.headline?.takeIf(String::isNotBlank) ?: copy.first,
        subtitle = remoteCopy?.subtitle?.takeIf(String::isNotBlank) ?: copy.second,
        benefits = proBenefits(activeContext), options = options, selected = selected,
        loaded = loaded || billing == null, busy = busy,
        processingLabel = if (pendingDelivery) "Activating Pro…" else if (restoring) "Restoring…" else "Opening checkout…",
        entitled = entitled, message = error ?: note, isError = error != null,
        onSelect = { plan ->
            selected = plan; error = null; note = null
            AnalyticsManager.logPaywallPlanSelected(plan.productId, PRO_PAYWALL_PLACEMENT)
        },
        onPurchase = {
            val product = products[selected]
            if (canPurchasePro(product != null, busy, entitled)) {
                error = null; note = null
                AnalyticsManager.logPaywallCtaTapped(AnalyticsManager.PaywallSurface.Subscription, selected.productId, true)
                billing?.purchaseSubscription(product!!)
            }
        },
        onRetry = { error = null; billing?.refreshOfferings() },
        onRestore = {
            if (!busy) {
                if (billing == null) error = "The store is unavailable. Please reopen Orbitara and try again."
                else { restoring = true; error = null; note = null; billing.restorePurchases() }
            }
        },
        onTerms = { showTerms = true },
        onClose = { if (result !is PurchaseResult.InProgress) dismiss() },
        closeEnabled = result !is PurchaseResult.InProgress, modifier = modifier,
        firstName = profile?.name?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() && it.length <= 20 },
        signName = profile?.zodiacSign?.name,
    )
    if (showTerms) TermsAndPrivacySheet(palette = PaywallPalette.Pro, onDismiss = { showTerms = false })
}

internal fun canPurchasePro(hasProduct: Boolean, busy: Boolean, entitled: Boolean) = hasProduct && !busy && !entitled

internal fun proPaywallCopy(context: PaywallContext): Pair<String, String> = when (context) {
    PaywallContext.AskLimit -> "There’s more\nto your question." to "Keep exploring love, work and what comes next with Orbitara Pro."
    is PaywallContext.Tarot -> "One question.\nA wider perspective." to "Open the three-card spread, with more ways to explore what’s on your mind."
    PaywallContext.Relationship -> "Understand how\nyou connect." to "Explore your relationship questions with deeper, personal readings."
    is PaywallContext.DestinyBlueprint -> "Get to know\nyour whole chart." to "Explore every planet and house interpretation, and ask what it means for you."
    else -> "Your whole sky,\nfully open." to "Every reading, every tool and up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day, all read from your own chart."
}

internal fun proBenefits(context: PaywallContext): List<ProBenefit> {
    val ask = ProBenefit("Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day", "Personal answers. No pause between asks.")
    val depth = ProBenefit("Deep Reading, when it matters", "Longer answers with more personal context.")
    val discovery = ProBenefit("Explore more of yourself", "Three-card tarot, palmistry and numerology.")
    return when (context) {
        is PaywallContext.Tarot -> listOf(ProBenefit("The full three-card spread", "Explore past, present and future together."), ask, depth)
        is PaywallContext.DestinyBlueprint -> listOf(ProBenefit("Every planet. All 12 houses.", "Full in-app interpretations of your birth chart."), ask, depth)
        else -> listOf(ask, depth, discovery)
    }
}

/** Mirror the option actually purchased in BillingManager; never advertise an unselected offer. */
private fun trialSummary(product: StoreProduct?): String? {
    val option = product?.subscriptionOptions?.basePlan ?: product?.defaultOption ?: return null
    val period = option.freePhase?.billingPeriod ?: return null
    val unit = when (period.unit.name) { "DAY" -> "day"; "WEEK" -> "week"; "MONTH" -> "month"; "YEAR" -> "year"; else -> return null }
    return "${period.value}-$unit free trial"
}

internal fun proRenewalDisclosure(option: ProPlanOption): String {
    val price = option.price ?: return "Prices load from your store account."
    val start = option.trial?.let { "$it, then $price." } ?: "$price."
    return "$start Renews automatically. Cancel anytime."
}
