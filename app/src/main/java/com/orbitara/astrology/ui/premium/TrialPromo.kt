package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayColors
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.notifications.TrialReminder
import com.revenuecat.purchases.models.StoreProduct
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

/**
 * The yearly plan's free trial, as the store will start it: its length in days, the live yearly
 * price, "$0 today" in the store's currency, and the dates the reminder and the first charge fall
 * on. Built only from the product's own free-trial phase, which Google returns only to accounts
 * still eligible for it, so the page never sells a trial the checkout would not start.
 */
internal data class TrialTerms(
    val days: Int,
    /** "$59.99/year". */
    val price: String,
    /** "$0", in the store's currency. */
    val dueToday: String,
    /** "Nov 26": the day the yearly plan begins. */
    val billingDate: String,
)

internal data class TrialStep(val day: String, val title: String, val detail: String)

internal fun zeroPrice(currencyCode: String, locale: Locale = Locale.getDefault()): String? = runCatching {
    NumberFormat.getCurrencyInstance(locale).apply {
        currency = Currency.getInstance(currencyCode)
        minimumFractionDigits = 0
        maximumFractionDigits = 0
    }.format(BigDecimal.ZERO)
}.getOrNull()

internal fun trialTerms(
    days: Int, unit: String, price: String?, currencyCode: String?,
    today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault(),
): TrialTerms? {
    // A promo built on "Day 2" and "Day 3" needs a trial counted in days, at least two of them.
    if (unit != "DAY" || days !in 2..14 || price.isNullOrBlank() || currencyCode.isNullOrBlank()) return null
    val zero = zeroPrice(currencyCode, locale) ?: return null
    val billing = today.plusDays(days.toLong()).format(DateTimeFormatter.ofPattern("MMM d", locale))
    return TrialTerms(days, price, zero, billing)
}

internal fun trialTerms(product: StoreProduct?, today: LocalDate = LocalDate.now()): TrialTerms? {
    val period = product?.subscriptionOptions?.freeTrial?.freePhase?.billingPeriod ?: return null
    return trialTerms(period.value, period.unit.name, PricingFormatter.priceLabel(product, "/year"), product.price.currencyCode, today)
}

/** How the trial works, the way Calm and Headspace lay it out: today, the reminder, the first charge. */
internal fun trialTimeline(terms: TrialTerms): List<TrialStep> = listOf(
    TrialStep("Today", "Everything opens", "Full access to all of Pro, for ${terms.dueToday}."),
    TrialStep("Day ${terms.days - 1}", "A reminder from us", "A note the day before your trial ends."),
    TrialStep("Day ${terms.days}", "Your Pro year begins", "${terms.price.substringBefore('/')} for the year, from ${terms.billingDate}."),
)

/** The renewal terms under the button, in the positive voice the paywall uses. */
internal fun trialDisclosure(terms: TrialTerms) =
    "Free for ${terms.days} days, then ${terms.price} from ${terms.billingDate}. Renews automatically. Cancel anytime in Google Play."

private val PromoBody = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 21.sp)

/**
 * Onboarding's offer step. Readers who can still start the yearly plan's free trial see the
 * trial promo first; "See all plans" opens the full Pro paywall, and so does any account the
 * store offers no trial to.
 */
@Composable
fun OnboardingOfferScreen(onDismiss: () -> Unit, paywallContext: com.orbitara.astrology.data.PaywallContext) {
    val billing = SubscriptionManager.billingManager
    val annual by billing?.yearlyProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val loaded by billing?.offeringsLoaded?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    var showsPlans by rememberSaveable { mutableStateOf(false) }
    val terms = remember(annual) { trialTerms(annual) }
    LaunchedEffect(Unit) { billing?.refreshOfferings() }
    when {
        showsPlans || (loaded && terms == null) || billing == null ->
            PremiumScreen(onDismiss = onDismiss, paywallContext = paywallContext)
        terms == null -> Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas))
        else -> TrialPromoScreen(annual!!, terms, onDismiss = onDismiss, onSeePlans = { showsPlans = true })
    }
}

@Composable
private fun TrialPromoScreen(annual: StoreProduct, terms: TrialTerms, onDismiss: () -> Unit, onSeePlans: () -> Unit) {
    val context = LocalContext.current
    val billing = SubscriptionManager.billingManager
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val profile by com.orbitara.astrology.data.UserManager.profileFlow.collectAsState()
    var showTerms by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }
    val result = purchaseState.result
    val busy = result is PurchaseResult.InProgress || (result is PurchaseResult.Success && result.deliveryPending)
    val entitled = SubscriptionManager.isPremiumUser.value
    val stayFree = {
        if (result !is PurchaseResult.InProgress) {
            // Closing an offer is not the moment to ask for a rating.
            com.orbitara.astrology.utils.ReviewPrompter.noteSetback()
            AnalyticsManager.logPaywallDismissed(AnalyticsManager.PaywallSurface.Subscription, TRIAL_PROMO_PLACEMENT, annual.id, 0L)
            onDismiss()
        }
    }
    BackHandler { stayFree() }
    LaunchedEffect(Unit) {
        if (purchaseState.result !is PurchaseResult.InProgress) billing?.consumePurchaseResult()
        AnalyticsManager.logPaywallViewed(AnalyticsManager.PaywallSurface.Subscription, TRIAL_PROMO_PLACEMENT, entitled)
    }
    LaunchedEffect(result, purchaseState.surface, entitled) {
        if (purchaseState.surface != AnalyticsManager.PaywallSurface.Subscription) return@LaunchedEffect
        when (result) {
            is PurchaseResult.Error -> error = result.message
            is PurchaseResult.Success -> if (entitled && !completed) {
                completed = true
                TrialReminder.schedule(context, System.currentTimeMillis(), terms.days, terms.billingDate, terms.price.substringBefore('/'))
                AnalyticsManager.logUnlockConfirmed(AnalyticsManager.PaywallSurface.Subscription, annual.id)
                SubscriptionManager.showCelebration("Orbitara Pro Yearly")
                billing?.consumePurchaseResult()
                onDismiss()
            }
            PurchaseResult.Cancelled -> error = null
            else -> Unit
        }
    }
    TrialPromoContent(
        terms = terms,
        firstName = profile?.name?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() && it.length <= 20 },
        signName = profile?.zodiacSign?.name,
        busy = busy, message = error,
        onStart = {
            if (!busy && !entitled) {
                error = null
                AnalyticsManager.logPaywallCtaTapped(AnalyticsManager.PaywallSurface.Subscription, annual.id, true)
                billing?.purchaseSubscription(annual, useTrial = true)
            }
        },
        onSeePlans = { if (!busy) onSeePlans() },
        onStayFree = stayFree,
        onTerms = { if (!busy) showTerms = true },
    )
    if (showTerms) TermsAndPrivacySheet(palette = PaywallPalette.Pro, onDismiss = { showTerms = false })
}

internal const val TRIAL_PROMO_PLACEMENT = "onboarding_trial_promo_v1"

/** The trial promo itself, stateless so it renders in previews and Roborazzi. */
@Composable
internal fun TrialPromoContent(
    terms: TrialTerms,
    firstName: String?,
    signName: String?,
    busy: Boolean,
    message: String?,
    onStart: () -> Unit,
    onSeePlans: () -> Unit,
    onStayFree: () -> Unit,
    onTerms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = rememberTodayColors()
    val plate = remember(signName) { signName?.let { s -> SkyPlate.entries.firstOrNull { it.key.equals(s, ignoreCase = true) } } ?: SkyPlate.ORION }
    Box(modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        EngravedSky(plate = plate, placement = SkyPlacement.HeaderEnd, intensity = 0.5f)
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(
                Modifier.align(Alignment.CenterHorizontally).widthIn(max = 560.dp).fillMaxWidth().padding(start = 24.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text("Orbitara", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp), color = colors.ink)
                    Spacer(Modifier.width(9.dp))
                    Text("PRO", style = PromoBody.copy(fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold), color = colors.gold,
                        modifier = Modifier.border(1.dp, colors.gold.copy(alpha = 0.45f), RoundedCornerShape(5.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
                }
                TextButton(onClick = onStayFree, enabled = !busy, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text("Stay on free", style = PromoBody.copy(fontSize = 12.sp), color = colors.inkSecondary)
                }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(26.dp))
                    if (!firstName.isNullOrBlank()) {
                        com.orbitara.astrology.ui.home.today.TodayEyebrow("For $firstName")
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        buildAnnotatedString {
                            append("Start your ${terms.days}-day\n")
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = colors.gold)) { append("free trial.") }
                        },
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 44.sp, lineHeight = 47.sp, letterSpacing = (-0.7).sp),
                        color = colors.ink, modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(terms.dueToday, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 36.sp, lineHeight = 40.sp), color = colors.ink)
                        Spacer(Modifier.width(8.dp))
                        Text("today", style = PromoBody.copy(fontSize = 17.sp), color = colors.inkSecondary, modifier = Modifier.padding(bottom = 5.dp))
                    }
                    Spacer(Modifier.height(30.dp))
                    // What the trial opens, first: the same inventory the Pro paywall sells, one
                    // line per real gate, so the promo sells the product and not only the price.
                    Text("What you get", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 29.sp), color = colors.ink)
                    Spacer(Modifier.height(6.dp))
                    proInventory.forEach { item -> TrialBenefitRow(item.title, colors) }
                    Spacer(Modifier.height(30.dp))
                    Text("How the trial works", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 29.sp), color = colors.ink)
                    Spacer(Modifier.height(16.dp))
                    val steps = trialTimeline(terms)
                    steps.forEachIndexed { index, step -> TrialStepRow(step, first = index == 0, last = index == steps.lastIndex, colors = colors) }
                    Spacer(Modifier.height(24.dp))
                }
            }
            Column(Modifier.fillMaxWidth().background(OrbitaraTheme.colors.canvas).windowInsetsPadding(WindowInsets.navigationBars), horizontalAlignment = Alignment.CenterHorizontally) {
                HorizontalDivider(color = colors.hairline)
                Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!message.isNullOrBlank()) {
                        Text(message, style = PromoBody.copy(fontSize = 12.sp, lineHeight = 17.sp), color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    Button(
                        onClick = onStart, enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                        shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primaryFill, contentColor = colors.primaryInk,
                            disabledContainerColor = colors.primaryFill.copy(alpha = 0.20f), disabledContentColor = colors.inkSecondary),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 15.dp),
                    ) {
                        if (busy) {
                            com.orbitara.astrology.ui.components.ActivityIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.inkSecondary)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(if (busy) "Opening checkout…" else "Start my free trial", style = PromoBody.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                    }
                    TextButton(onClick = onSeePlans, enabled = !busy) {
                        Text("See all plans", style = PromoBody.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = colors.gold)
                    }
                    Text(
                        buildAnnotatedString {
                            append(trialDisclosure(terms))
                            append("  ")
                            withLink(LinkAnnotation.Clickable("terms", TextLinkStyles(SpanStyle(color = colors.inkSecondary, textDecoration = TextDecoration.Underline))) { onTerms() }) {
                                append("Terms & Privacy")
                            }
                        },
                        style = PromoBody.copy(fontSize = 12.sp, lineHeight = 17.sp), color = colors.inkMuted,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    )
                }
            }
        }
    }
}

/** One thing Pro opens: a gold check and the line, as on the Pro paywall. */
@Composable
private fun TrialBenefitRow(title: String, colors: TodayColors) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(com.orbitara.astrology.ui.components.OrbitaraIcons.Check, contentDescription = null, tint = colors.gold, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, style = PromoBody.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold), color = colors.ink)
    }
}

/** One stop on the trial's timeline: a gold point on a hairline, the day, what happens. */
@Composable
private fun TrialStepRow(step: TrialStep, first: Boolean, last: Boolean, colors: TodayColors) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).semantics(mergeDescendants = true) {}) {
        Box(Modifier.width(22.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(1.dp).height(6.dp).background(if (first) androidx.compose.ui.graphics.Color.Transparent else colors.hairline))
                Box(Modifier.size(11.dp).background(if (first) colors.gold else OrbitaraTheme.colors.canvas, CircleShape).border(1.5.dp, colors.gold, CircleShape))
                if (!last) Box(Modifier.width(1.dp).weight(1f).background(colors.hairline))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).padding(bottom = if (last) 0.dp else 18.dp)) {
            Text(step.day.uppercase(), style = PromoBody.copy(fontSize = 12.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold), color = colors.gold)
            Spacer(Modifier.height(2.dp))
            Text(step.title, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 20.sp, lineHeight = 25.sp), color = colors.ink)
            Spacer(Modifier.height(3.dp))
            Text(step.detail, style = PromoBody, color = colors.inkSecondary)
        }
    }
}
