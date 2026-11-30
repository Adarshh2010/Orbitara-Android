package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.ProWelcomeAction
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
    /** "3 days free": only the yearly plan carries the store's free trial. */
    val trial: String? = null,
    /** The first day the trial plan can charge, e.g. "Nov 20". */
    val trialEnds: String? = null,
    val usdReference: String? = null,
    /** The live price spread over its days, so a yearly total reads at its daily scale. */
    val perDay: String? = null,
)

internal data class ProBenefit(val title: String, val detail: String)
internal const val PRO_PAYWALL_PLACEMENT = "pro_paywall_v5_editorial"

/** Billing stays in the existing store path; this screen presents its live products. */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    paywallContext: PaywallContext? = null,
    modifier: Modifier = Modifier,
    fromAskWallet: Boolean = false,
    fromWallet: Boolean = false,
) {
    val billing = SubscriptionManager.billingManager
    val annual by billing?.yearlyProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val monthly by billing?.premiumProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val weekly by billing?.weeklyProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val loaded by billing?.offeringsLoaded?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    var selected by rememberSaveable { mutableStateOf(ProPlan.Monthly) }
    var showTerms by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }
    val products = remember(annual, monthly, weekly) {
        mapOf(ProPlan.Annual to annual, ProPlan.Monthly to monthly, ProPlan.Weekly to weekly)
    }
    val result = purchaseState.result
    val pendingDelivery = billing?.isProActivationPending == true
    val busy = result is PurchaseResult.InProgress || pendingDelivery
    val entitled = SubscriptionManager.isPremiumUser.value
    val activeContext = paywallContext ?: SubscriptionManager.paywallContext.value
    val openedAt = remember { System.currentTimeMillis() }
    val dismiss = {
        // A paywall closed without buying is not the moment to ask for a rating.
        if (!completed && !pendingDelivery) com.orbitara.astrology.utils.ReviewPrompter.noteSetback()
        if (!completed && !pendingDelivery) AnalyticsManager.logPaywallDismissed(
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
        billing?.recoverProActivation()
    }
    LaunchedEffect(loaded, annual, monthly, weekly) {
        if (loaded && products[selected] == null) products.entries.firstOrNull { it.value != null }?.key?.let { selected = it }
    }
    val reminderContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(result, purchaseState.surface, entitled) {
        val relevant = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription
        if (!relevant) return@LaunchedEffect
        when (result) {
            is PurchaseResult.Error -> { error = result.message; note = null }
            is PurchaseResult.Success -> {
                note = result.message
                error = null
                if (showSubscriptionConfirmation(result, entitled) && !completed) {
                    completed = true
                    // The reminder the trial line promised: the day before the yearly charge.
                    if (selected == ProPlan.Annual) {
                        val annualProduct = products[ProPlan.Annual]
                        val period = trialPeriod(annualProduct)
                        val days = period?.let { if (it.unit.name == "DAY") it.value else if (it.unit.name == "WEEK") it.value * 7 else null }
                        val ends = trialEndLabel(annualProduct)
                        val price = PricingFormatter.priceLabel(annualProduct, "/year")?.substringBefore('/')
                        if (days != null && ends != null && price != null) {
                            com.orbitara.astrology.notifications.TrialReminder.schedule(reminderContext, System.currentTimeMillis(), days, ends, price)
                        }
                    }
                    AnalyticsManager.logUnlockConfirmed(AnalyticsManager.PaywallSurface.Subscription, selected.productId)
                    SubscriptionManager.showCelebration("Orbitara Pro ${selected.title}", proWelcomeAction(activeContext, fromAskWallet, fromWallet))
                    billing?.consumePurchaseResult()
                    onDismiss()
                }
            }
            PurchaseResult.Cancelled -> { error = null; note = null }
            else -> Unit
        }
    }
    if (pendingDelivery) {
        ProActivationScreen(billing, onDismiss = dismiss, modifier = modifier)
        return
    }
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
            trial = if (plan == ProPlan.Annual) trialLabel(product) else null,
            trialEnds = if (plan == ProPlan.Annual) trialEndLabel(product) else null,
            perDay = PricingFormatter.perUnitPriceLabel(product, when (plan) { ProPlan.Annual -> 365; ProPlan.Monthly -> 30; ProPlan.Weekly -> 7 }),
        )
    }
    val showDeepReadingExample = activeContext == PaywallContext.FeatureGate("Deep Reading")
    val usesFeatureCopy = activeContext == PaywallContext.FeatureGate("Your week") ||
        activeContext == PaywallContext.FeatureGate("Your sky ahead") ||
        activeContext == PaywallContext.FeatureGate("Moon ritual") ||
        activeContext == PaywallContext.FeatureGate("Sound: all tones") ||
        showDeepReadingExample ||
        activeContext == PaywallContext.FeatureGate("Longer questions")
    ProPaywallContent(
        // The onboarding paywall answers what the reader just said is on their mind, ahead of any
        // remote copy written for every reader.
        // Every general Pro paywall (and the onboarding one) leads with what the reader came for,
        // from their onboarding answer: "What happens next for you in love." The pages opened
        // from one feature (Ask's limit, tarot, a relationship question) keep their own words.
        headline = if (usesFeatureCopy) copy.first else when (activeContext) {
            is PaywallContext.DestinyBlueprint -> activeContext.focus
            is PaywallContext.AskLimit, is PaywallContext.Tarot, is PaywallContext.Relationship -> null
            else -> profile?.coreFocus
        }
            ?.let(com.orbitara.astrology.data.ReaderFocus::primary)
            ?.let(com.orbitara.astrology.data.ReaderFocus::paywallHeadline)
            ?: remoteCopy?.headline?.takeIf(String::isNotBlank) ?: copy.first,
        subtitle = copy.second.takeIf { usesFeatureCopy },
        showDeepReadingExample = showDeepReadingExample,
        benefits = proBenefits(activeContext), options = options, selected = selected,
        loaded = loaded || billing == null, busy = busy,
        processingLabel = "Opening checkout…",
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
                // Only the yearly plan starts with the free trial; the others buy their base plan.
                billing?.purchaseSubscription(
                    product!!,
                    useTrial = selected == ProPlan.Annual,
                    fromAsk = activeContext == PaywallContext.AskLimit || fromAskWallet || showDeepReadingExample,
                )
            }
        },
        onRetry = { error = null; billing?.refreshOfferings() },
        onTerms = { showTerms = true },
        onClose = { if (result !is PurchaseResult.InProgress) dismiss() },
        closeEnabled = result !is PurchaseResult.InProgress, modifier = modifier,
        firstName = profile?.name?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() && it.length <= 20 },
        signName = profile?.zodiacSign?.name,
    )
    if (showTerms) TermsAndPrivacySheet(palette = PaywallPalette.Pro, onDismiss = { showTerms = false })
}

internal fun canPurchasePro(hasProduct: Boolean, busy: Boolean, entitled: Boolean) = hasProduct && !busy && !entitled

internal fun proWelcomeAction(context: PaywallContext, fromAskWallet: Boolean, fromWallet: Boolean = false): ProWelcomeAction {
    return when (context) {
        PaywallContext.FeatureGate("Your week"), PaywallContext.FeatureGate("Your sky ahead") -> ProWelcomeAction.BACK_TO_FORECAST
        PaywallContext.FeatureGate("Moon ritual") -> ProWelcomeAction.BACK_TO_RITUAL
        PaywallContext.FeatureGate("Sound: all tones") -> ProWelcomeAction.BACK_TO_SOUND
        PaywallContext.FeatureGate("Longer questions") -> ProWelcomeAction.BACK_TO_DRAFT
        PaywallContext.AskLimit, PaywallContext.FeatureGate("Deep Reading") -> ProWelcomeAction.BACK_TO_ASK
        is PaywallContext.DestinyBlueprint -> ProWelcomeAction.BACK_TO_CHART
        is PaywallContext.Tarot, PaywallContext.Relationship, PaywallContext.FeatureGate("Intimacy"),
        PaywallContext.FeatureGate("Palm Reading"), PaywallContext.FeatureGate("Numerology") -> ProWelcomeAction.BACK_TO_READING
        else -> when {
            fromAskWallet -> ProWelcomeAction.BACK_TO_ASK
            fromWallet -> ProWelcomeAction.CONTINUE
            context is PaywallContext.FeatureGate && context.feature != "Profile Insights" -> ProWelcomeAction.CONTINUE
            else -> ProWelcomeAction.START_ASKING
        }
    }
}

internal fun showSubscriptionConfirmation(result: PurchaseResult, entitled: Boolean) =
    result is PurchaseResult.Success && !result.deliveryPending && entitled

internal fun proPaywallCopy(context: PaywallContext): Pair<String, String> = when (context) {
    PaywallContext.AskLimit -> "There’s more\nto your question." to "Keep exploring love, work and what comes next with Orbitara Pro."
    is PaywallContext.Tarot -> "One question.\nA wider perspective." to "Open the three-card spread, with more ways to explore what’s on your mind."
    PaywallContext.Relationship -> "Understand how\nyou connect." to "Explore your relationship questions with deeper, personal readings."
    is PaywallContext.DestinyBlueprint -> "Get to know\nyour whole chart." to "Explore every planet and house interpretation, and ask what it means for you."
    PaywallContext.FeatureGate("Your week") -> "Read the rest\nof your week." to "See seven days of Moon placements, the week’s transits and a journal prompt."
    PaywallContext.FeatureGate("Your sky ahead") -> "See more of\nyour sky ahead." to "See the next two years of changes in your chart and ask about any date."
    PaywallContext.FeatureGate("Moon ritual") -> "Read the rest\nof your Moon ritual." to "Open all three steps for the next New or Full Moon in your chart."
    PaywallContext.FeatureGate("Sound: all tones") -> "Find the right\nsound for today." to "Open every frequency in the sound library."
    PaywallContext.FeatureGate("Deep Reading") -> "See what changes\nthe reading." to "Ask about the same situation and see which chart factors carry the most weight. A Deep Reading uses one of your Ask questions."
    PaywallContext.FeatureGate("Longer questions") -> "Room for the\nwhole question." to "Give your question more context. Pro supports longer drafts, and yours will be waiting when you return."
    else -> "Everything your\nchart can answer." to "Every reading, every tool and up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day, all read from your own chart."
}

internal fun proBenefits(context: PaywallContext): List<ProBenefit> {
    val ask = ProBenefit("Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day", "Personal answers. No pause between asks.")
    val depth = ProBenefit("Deep Reading, when it matters", "How the chart factors fit together and what would change the interpretation.")
    val discovery = ProBenefit("Explore more of yourself", "Three-card tarot, palmistry and numerology.")
    return when (context) {
        is PaywallContext.Tarot -> listOf(ProBenefit("The full three-card spread", "Explore past, present and future together."), ask, depth)
        is PaywallContext.DestinyBlueprint -> listOf(ProBenefit("Every planet. All 12 houses.", "Full in-app interpretations of your birth chart."), ask, depth)
        PaywallContext.FeatureGate("Your week") -> listOf(ProBenefit("Your full week", "Daily Moon placements and a journal prompt."), ask, depth)
        PaywallContext.FeatureGate("Deep Reading") -> listOf(depth, ask, discovery)
        else -> listOf(ask, depth, discovery)
    }
}

/**
 * The free trial BillingManager buys with the yearly plan (its `freeTrial` option), so the page
 * never advertises a trial the checkout would not start. Google returns only offers the account
 * is still eligible for, so a returning subscriber sees no trial here.
 */
private fun trialPeriod(product: StoreProduct?) = product?.subscriptionOptions?.freeTrial?.freePhase?.billingPeriod

internal fun trialLabel(product: StoreProduct?): String? {
    val period = trialPeriod(product) ?: return null
    return trialLabel(period.value, period.unit.name)
}

internal fun trialLabel(value: Int, unit: String): String? {
    val word = when (unit) { "DAY" -> "day"; "WEEK" -> "week"; "MONTH" -> "month"; else -> return null }
    return "$value $word${if (value == 1) "" else "s"} free"
}

private fun trialEndLabel(product: StoreProduct?, today: java.time.LocalDate = java.time.LocalDate.now()): String? {
    val period = trialPeriod(product) ?: return null
    val end = when (period.unit.name) {
        "DAY" -> today.plusDays(period.value.toLong())
        "WEEK" -> today.plusWeeks(period.value.toLong())
        "MONTH" -> today.plusMonths(period.value.toLong())
        else -> return null
    }
    return end.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.getDefault()))
}

internal fun proRenewalDisclosure(option: ProPlanOption): String {
    val price = option.price ?: return "Prices load from your store account."
    val trial = option.trial ?: return "$price. Renews automatically. No surprise charges. Cancel anytime."
    val from = option.trialEnds?.let { " from $it" }.orEmpty()
    return "Enjoy everything in Pro free for ${trial.removeSuffix(" free")}, then $price$from. Renews automatically. Cancel anytime."
}
