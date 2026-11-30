package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import com.orbitara.astrology.data.ProWelcomeAction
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
 * price, "$0 today" in the store's currency, and the day the yearly plan begins. Built only from the product's own free-trial phase, which Google returns only to accounts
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

/** The renewal terms under the button, in the positive voice the paywall uses. */
internal fun trialDisclosure(terms: TrialTerms) =
    "Free for ${terms.days} days, then ${terms.price} from ${terms.billingDate}. Renews automatically. Cancel anytime in Google Play."

private val PromoBody = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 21.sp)

/**
 * The contextual Ask offer. If the store already confirmed a yearly trial, show its terms.
 * Otherwise open the plan selector immediately and let it load the available prices.
 */
@Composable
fun AskProOfferScreen(onDismiss: () -> Unit) {
    val billing = SubscriptionManager.billingManager
    val annual by billing?.yearlyProductDetails?.collectAsState() ?: remember { mutableStateOf(null) }
    val terms = remember(annual) { trialTerms(annual) }
    var showsPlans by rememberSaveable { mutableStateOf(terms == null) }
    when {
        showsPlans || terms == null ->
            PremiumScreen(onDismiss = onDismiss, paywallContext = com.orbitara.astrology.data.PaywallContext.AskLimit)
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
    val pendingDelivery = billing?.isProActivationPending == true
    val busy = result is PurchaseResult.InProgress
    val entitled = SubscriptionManager.isPremiumUser.value
    val stayFree = {
        if (result !is PurchaseResult.InProgress) {
            // Closing an offer is not the moment to ask for a rating.
            if (!completed && !pendingDelivery) {
                com.orbitara.astrology.utils.ReviewPrompter.noteSetback()
                AnalyticsManager.logPaywallDismissed(AnalyticsManager.PaywallSurface.Subscription, TRIAL_PROMO_PLACEMENT, annual.id, 0L)
            }
            onDismiss()
        }
    }
    BackHandler { stayFree() }
    LaunchedEffect(Unit) {
        if (purchaseState.result !is PurchaseResult.InProgress && !pendingDelivery) billing?.consumePurchaseResult()
        AnalyticsManager.logPaywallViewed(AnalyticsManager.PaywallSurface.Subscription, TRIAL_PROMO_PLACEMENT, entitled)
        billing?.recoverProActivation()
    }
    LaunchedEffect(result, purchaseState.surface, entitled) {
        if (purchaseState.surface != AnalyticsManager.PaywallSurface.Subscription) return@LaunchedEffect
        when (result) {
            is PurchaseResult.Error -> error = result.message
            is PurchaseResult.Success -> if (showSubscriptionConfirmation(result, entitled) && !completed) {
                completed = true
                TrialReminder.schedule(context, System.currentTimeMillis(), terms.days, terms.billingDate, terms.price.substringBefore('/'))
                AnalyticsManager.logUnlockConfirmed(AnalyticsManager.PaywallSurface.Subscription, annual.id)
                SubscriptionManager.showCelebration("Orbitara Pro Yearly", ProWelcomeAction.BACK_TO_ASK)
                billing?.consumePurchaseResult()
                onDismiss()
            }
            PurchaseResult.Cancelled -> error = null
            else -> Unit
        }
    }
    if (pendingDelivery) {
        ProActivationScreen(billing, onDismiss = stayFree)
        return
    }
    TrialPromoContent(
        terms = terms,
        firstName = profile?.name?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() && it.length <= 20 },
        signName = profile?.zodiacSign?.name,
        busy = busy, message = error, entitled = entitled,
        onStart = {
            if (entitled) {
                onDismiss()
            } else if (!busy) {
                error = null
                AnalyticsManager.logPaywallCtaTapped(AnalyticsManager.PaywallSurface.Subscription, annual.id, true)
                billing?.purchaseSubscription(annual, useTrial = true, fromAsk = true)
            }
        },
        onSeePlans = { if (!busy) onSeePlans() },
        onStayFree = stayFree,
        onTerms = { if (!busy) showTerms = true },
    )
    if (showTerms) TermsAndPrivacySheet(palette = PaywallPalette.Pro, onDismiss = { showTerms = false })
}

internal const val TRIAL_PROMO_PLACEMENT = "ask_limit_trial_promo_v1"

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
    entitled: Boolean = false,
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
                    Text(if (entitled) "Continue" else "Stay on free", style = PromoBody.copy(fontSize = 12.sp), color = colors.inkSecondary)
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
                        Text(terms.dueToday, style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraPriceFamily, fontWeight = FontWeight.SemiBold, fontSize = 40.sp, lineHeight = 44.sp, fontFeatureSettings = "lnum"), color = colors.ink)
                        Spacer(Modifier.width(8.dp))
                        Text("today", style = PromoBody.copy(fontSize = 17.sp), color = colors.inkSecondary, modifier = Modifier.padding(bottom = 5.dp))
                    }
                    Spacer(Modifier.height(30.dp))
                    // What the trial opens, first: the same inventory the Pro paywall sells, one
                    // line per real gate, so the promo sells the product and not only the price.
                    Text("What you get", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 29.sp), color = colors.ink)
                    Spacer(Modifier.height(6.dp))
                    ProBenefitList(colors) { title -> TrialBenefitRow(title, colors) }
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
                        Text(when {
                            busy -> "Opening checkout…"
                            entitled -> "Back to Orbitara"
                            else -> "Start my free trial"
                        }, style = PromoBody.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold))
                    }
                    if (!entitled) TextButton(onClick = onSeePlans, enabled = !busy) {
                        Text("See all plans", style = PromoBody.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = colors.gold)
                    }
                    Text(
                        buildAnnotatedString {
                            if (entitled) {
                                append("Orbitara Pro is active on your account.")
                            } else {
                                append(trialDisclosure(terms))
                                append("  ")
                                withLink(LinkAnnotation.Clickable("terms", TextLinkStyles(SpanStyle(color = colors.inkSecondary, textDecoration = TextDecoration.Underline))) { onTerms() }) {
                                    append("Terms & Privacy")
                                }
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
