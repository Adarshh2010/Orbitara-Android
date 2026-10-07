package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraDisplaySansFamily
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.revenuecat.purchases.models.StoreProduct
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class ProPlan(val productId: String, val title: String, val periodLabel: String, val billed: String) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year", "Billed once a year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month", "Billed every month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week", "Billed every week"),
}

/** Who is reading, as far as the app honestly knows. Either field may be missing. */
private data class ReaderIdentity(val firstName: String?, val sunSign: String?)

/** The headline and the line under it, chosen for why the paywall opened. */
private data class ProPitch(val headline: String, val sub: String)

/** The drawn glyph beside each outcome. */
private enum class ProGlyph { Ask, Dates, Houses, Deep, Daily }

/** One Pro outcome: a drawn glyph, a line, and the detail under it. */
private data class ProBenefit(val glyph: ProGlyph, val title: String, val detail: String? = null)

// ─────────────────────────────────────────────────────────────────────────────
//  Type. DM Sans at the right optical size for every number; Cormorant for the voice.
// ─────────────────────────────────────────────────────────────────────────────

private val ProEyebrow = TextStyle(fontFamily = CinzelFamily, fontSize = 12.sp, letterSpacing = 3.2.sp, fontWeight = FontWeight.Normal)
private val ProHeadline = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp)
private val ProSub = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
private val ProRowTitle = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp)
private val ProRowDetail = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
private val ProPrice = TextStyle(
    fontFamily = OrbitaraDisplaySansFamily,
    fontSize = 21.sp,
    lineHeight = 24.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.4).sp,
    fontFeatureSettings = "tnum",
)
private val ProFine = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
private val ProCta = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)

/**
 * The Orbitara Pro paywall.
 *
 * Built the way the paywalls that convert are built (Duolingo Super, Calm, Headspace,
 * Blinkist): one personal headline, outcomes as a short list, the plans as full-width rows
 * stacked vertically so all three prices are legible at a glance, yearly preselected, and a
 * pinned footer with one button and the exact charge.
 *
 * Honest persuasion only. Every number on the page comes from code or the store: the daily
 * question allowance, the twelve houses, prices and per-week figures computed from the
 * store's own micros, and the yearly saving against weekly (else monthly). No countdowns,
 * no scarcity, no user counts or ratings. While offerings load no price is shown at all.
 * Trial wording and the trial timeline appear only when the option BillingManager actually
 * buys has a free phase.
 */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    paywallContext: PaywallContext? = null,
    modifier: Modifier = Modifier,
) {
    val billing = SubscriptionManager.billingManager
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val context = LocalContext.current

    val annualPackage by billing?.yearlyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val monthlyPackage by billing?.premiumProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val weeklyPackage by billing?.weeklyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val offeringsRefreshing by billing?.offeringsRefreshing?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }
    val offeringsLoaded by billing?.offeringsLoaded?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }
    val purchaseState by billing?.purchaseState?.collectAsState(
        initial = BillingManager.PurchaseState(),
    ) ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    var selectedPlan by rememberSaveable { mutableStateOf(ProPlan.Annual) }
    var localError by remember { mutableStateOf<String?>(null) }
    var localNote by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }

    val packages = remember(annualPackage, monthlyPackage, weeklyPackage) {
        mapOf(
            ProPlan.Annual to annualPackage,
            ProPlan.Monthly to monthlyPackage,
            ProPlan.Weekly to weeklyPackage,
        )
    }

    LaunchedEffect(offeringsLoaded, annualPackage, monthlyPackage, weeklyPackage) {
        if (offeringsLoaded && packages[selectedPlan] == null) {
            packages.entries.firstOrNull { it.value != null }?.let { selectedPlan = it.key }
        }
        if (packages.values.any { it != null }) localError = null
    }

    LaunchedEffect(Unit) {
        billing?.consumePurchaseResult()
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.Subscription,
            trigger = "pro_paywall_v3",
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    val purchaseResult = purchaseState.result
    val isProcessing = purchaseResult is PurchaseResult.InProgress
    val entitlementActive = SubscriptionManager.isPremiumUser.value

    LaunchedEffect(purchaseResult, entitlementActive) {
        val isThisPurchase = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription
        if (purchaseResult is PurchaseResult.Success && entitlementActive && isThisPurchase) {
            completed = true
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                plan = selectedPlan.productId,
            )
            SubscriptionManager.showCelebration(
                planTitle = "Orbitara Pro ${selectedPlan.title}",
            )
            billing?.consumePurchaseResult()
            onDismiss()
        }
    }

    // A failed checkout, a payment Google Play is still verifying, or a restore finishing.
    LaunchedEffect(purchaseResult) {
        val isSubscription = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription
        when {
            isSubscription && purchaseResult is PurchaseResult.Error ->
                localError = purchaseResult.message
            isSubscription && purchaseResult is PurchaseResult.Success && purchaseResult.deliveryPending ->
                localError = purchaseResult.message
            restoring && purchaseState.surface == null && purchaseResult is PurchaseResult.Success -> {
                restoring = false
                billing?.consumePurchaseResult()
                if (SubscriptionManager.isPremiumUser.value) {
                    completed = true
                    onDismiss()
                } else {
                    localNote = purchaseResult.message
                }
            }
            restoring && purchaseState.surface == null && purchaseResult is PurchaseResult.Error -> {
                restoring = false
                billing?.consumePurchaseResult()
                localError = purchaseResult.message
            }
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        if (!completed) {
            AnalyticsManager.logPaywallDismissed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                trigger = "pro_paywall_v3",
                selectedPlan = selectedPlan.productId,
                secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1_000L,
            )
        }
        onDismiss()
    }
    BackHandler(enabled = !isProcessing, onBack = dismissWithTracking)

    // Who is reading, and why they are here.
    val reader = remember { readerIdentity(context) }
    val activeContext = paywallContext ?: SubscriptionManager.paywallContext.value
    val pitch = remember(activeContext, reader) { pitchFor(activeContext, reader) }
    // Control Center copy for the "pro" placement. Any field left blank keeps the built-in text.
    val remoteCopy = remember { com.orbitara.astrology.data.RemoteAppConfig.current.paywallFor("pro") }
    val benefits = remember(remoteCopy) { remoteCopy?.benefits?.let(::remoteBenefits) ?: PRO_BENEFITS }

    // Prices, straight from the store.
    val selectedPackage = packages[selectedPlan]
    val savingPercent = remember(annualPackage, monthlyPackage, weeklyPackage) {
        yearlySaving(annualPackage, weeklyPackage, monthlyPackage)
    }
    val selectedPriceLabel = PricingFormatter.priceLabel(selectedPackage, "/${selectedPlan.periodLabel}")
    val trial = trialLabel(selectedPackage)
    val trialDays = trialDays(selectedPackage)
    // What paying would actually change for this reader: real placements from their own
    // cached chart, in the houses Pro opens. Loss is felt about things already owned, and a
    // reader's own chart is the most owned thing in the app — so it is shown, not described.
    val lockedPlacements = remember { lockedPlacementsFor(context) }
    // The anchor: what a year costs paying weekly, from the store's own weekly price. Shown
    // only when it is real and actually higher, never as an invented "was" price.
    val yearlyAnchor = remember(annualPackage, weeklyPackage) { yearlyAnchorLabel(annualPackage, weeklyPackage) }

    // Staggered entrance: hero, headline, outcomes, plans. Instant with reduce-motion.
    val enter = remember { List(4) { Animatable(if (motion.reduceMotion) 1f else 0f) } }
    LaunchedEffect(Unit) {
        if (motion.reduceMotion) return@LaunchedEffect
        enter.forEachIndexed { i, a ->
            launch {
                delay(70L * i)
                a.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
            }
        }
    }
    fun Modifier.rise(i: Int): Modifier = this.graphicsLayer {
        val f = enter[i].value
        alpha = f
        translationY = (1f - f) * 14.dp.toPx()
    }

    val pageBg = proPageColor()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        ProAtmosphere(gold = c.gold, dark = c.isDark)

        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(modifier = Modifier.height(52.dp))
                    ProOrbitHero(
                        sunSign = reader.sunSign,
                        animate = !motion.reduceMotion,
                        modifier = Modifier.rise(0),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Column(
                        modifier = Modifier.rise(1).padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ProLockup()
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = remoteCopy?.headline?.takeIf { it.isNotBlank() } ?: pitch.headline,
                            style = ProHeadline,
                            color = c.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = remoteCopy?.subtitle?.takeIf { it.isNotBlank() } ?: pitch.sub,
                            style = ProSub,
                            color = c.inkSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }

                    if (lockedPlacements.isNotEmpty() && !entitlementActive) {
                        Spacer(modifier = Modifier.height(24.dp))
                        LockedInYourChart(lockedPlacements, modifier = Modifier.rise(2))
                    }

                    Spacer(modifier = Modifier.height(if (lockedPlacements.isNotEmpty()) 14.dp else 28.dp))
                    ProBenefitList(benefits, modifier = Modifier.rise(2))

                    Spacer(modifier = Modifier.height(28.dp))
                    // All three plans, full width, stacked: every price readable without
                    // squinting at a third of the screen.
                    Column(
                        modifier = Modifier.fillMaxWidth().rise(3),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProPlan.entries.forEach { plan ->
                            val pkg = packages[plan]
                            ProPlanRow(
                                title = plan.title,
                                price = pkg?.price?.formatted,
                                period = plan.periodLabel,
                                anchor = if (plan == ProPlan.Annual) yearlyAnchor else null,
                                detail = when (plan) {
                                    // Reframed to the smallest honest unit: a day.
                                    ProPlan.Annual -> PricingFormatter.perUnitPriceLabel(pkg, 365)?.let { "Just $it a day" }
                                    ProPlan.Monthly -> monthlyPerWeekLabel(pkg)?.let { "$it a week" }
                                    ProPlan.Weekly -> null
                                } ?: plan.billed,
                                badge = if (plan == ProPlan.Annual) savingPercent?.let { "Save $it%" } ?: "Best value" else null,
                                isSelected = selectedPlan == plan,
                                enabled = !isProcessing,
                                onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    selectedPlan = plan
                                    localError = null
                                    localNote = null
                                },
                            )
                        }
                    }
                    if (offeringsLoaded && packages.values.all { it == null }) {
                        Text(
                            text = "Couldn't reach Google Play. Tap to try again.",
                            style = ProRowDetail.copy(fontWeight = FontWeight.Medium),
                            color = c.gold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .pressable(haptic = HapticFeedbackType.Light) { billing?.refreshOfferings() }
                                .padding(vertical = 12.dp),
                        )
                    }

                    if (trial != null && trialDays != null) {
                        Spacer(modifier = Modifier.height(24.dp))
                        TrialTimeline(days = trialDays, priceLabel = selectedPriceLabel)
                    }

                    Spacer(modifier = Modifier.height(20.dp))
                    ReassuranceLine()
                    Spacer(modifier = Modifier.height(24.dp))
                }

                // Close, top right, floating over the scroll like an iOS sheet's.
                CloseButton(
                    enabled = !isProcessing,
                    onClick = dismissWithTracking,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(top = 8.dp, end = 16.dp),
                )
                // Content fades into the footer instead of being cut by a hard edge.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(Brush.verticalGradient(listOf(pageBg.copy(alpha = 0f), pageBg))),
                )
            }

            // Pinned footer: the button and the exact charge are always visible.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(pageBg)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val message = localError ?: localNote
                AnimatedVisibility(visible = message != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = message.orEmpty(),
                        style = ProFine.copy(fontSize = 13.sp, lineHeight = 18.sp),
                        color = if (localError != null) Color(0xFFE5675C) else c.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }

                // Never a dead button: without a price it reads "Loading price…" (disabled) while
                // the store is asked again, and "Try again" if Play still has not answered.
                val awaitingPrice = selectedPackage == null && (!offeringsLoaded || offeringsRefreshing)
                LaunchedEffect(selectedPackage == null) {
                    if (selectedPackage == null) billing?.refreshOfferings()
                }
                GoldCtaButton(
                    text = when {
                        awaitingPrice -> "Loading price…"
                        selectedPackage == null -> "Try again"
                        else -> remoteCopy?.cta?.takeIf { it.isNotBlank() }
                            ?: if (trial != null) "Start my free trial" else "Unlock Orbitara Pro"
                    },
                    enabled = !awaitingPrice,
                    loading = isProcessing && !restoring,
                    onClick = {
                        localError = null
                        localNote = null
                        AnalyticsManager.logPaywallCtaTapped(
                            surface = AnalyticsManager.PaywallSurface.Subscription,
                            plan = selectedPlan.productId,
                            packageAvailable = selectedPackage != null,
                        )
                        if (selectedPackage == null) {
                            localError = if (offeringsLoaded) {
                                "Google Play didn't answer. Check your connection and try again."
                            } else {
                                "Getting prices from Google Play…"
                            }
                            billing?.refreshOfferings()
                        } else {
                            haptic.play(HapticFeedbackType.Medium)
                            billing?.purchaseSubscription(selectedPackage)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when {
                        selectedPriceLabel == null ->
                            if (offeringsLoaded) "Prices couldn't load from Google Play." else "Getting prices from Google Play…"
                        trial != null -> "$trial, then $selectedPriceLabel. Cancel anytime."
                        else -> "$selectedPriceLabel, renews automatically. Cancel anytime."
                    },
                    style = ProFine.copy(fontSize = 12.5.sp),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FooterLink(
                        text = if (restoring) "Restoring…" else "Restore",
                        enabled = !isProcessing,
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            localError = null
                            localNote = null
                            restoring = true
                            billing?.restorePurchases() ?: run {
                                restoring = false
                                localError = "The store isn't available right now."
                            }
                        },
                    )
                    FooterDot()
                    FooterLink(text = "Terms", enabled = !isProcessing, onClick = { haptic.play(HapticFeedbackType.Light); showTerms = true })
                    FooterDot()
                    FooterLink(text = "Privacy", enabled = !isProcessing, onClick = { haptic.play(HapticFeedbackType.Light); showTerms = true })
                }
            }
        }

        if (showTerms) {
            TermsAndPrivacySheet(
                palette = PaywallPalette.Pro,
                onDismiss = { showTerms = false },
            )
        }
    }
}

/** What Pro opens, as outcomes. Five at most; every line is true of the product today. */
private val PRO_BENEFITS = listOf(
    ProBenefit(ProGlyph.Ask, "${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day", "Ask about love, work, timing — answered from your chart"),
    ProBenefit(ProGlyph.Dates, "Exact dates, not vague advice", "When a transit starts, peaks and ends"),
    ProBenefit(ProGlyph.Houses, "All 12 houses of your chart", "Not just the first four"),
    ProBenefit(ProGlyph.Deep, "Deep Readings", "Long-form answers on love, career and money"),
    ProBenefit(ProGlyph.Daily, "Every daily reading, in full", "Nothing cut off at the good part"),
)

/**
 * Control Center benefit lines as outcome rows, reusing the built-in glyphs in order. A line
 * written "Title: detail" (or "Title — detail") is split into title and detail. Null when the
 * list is empty, so the built-in list is kept.
 */
private fun remoteBenefits(lines: List<String>): List<ProBenefit>? {
    val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
    if (clean.isEmpty()) return null
    return clean.mapIndexed { i, line ->
        val parts = line.split(" — ", ": ", limit = 2)
        ProBenefit(
            glyph = PRO_BENEFITS[i % PRO_BENEFITS.size].glyph,
            title = parts[0].trim(),
            detail = parts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() },
        )
    }
}

/** Dark ink on the bright dark-theme gold; white on the deeper light-theme bronze. */
@Composable
private fun onGold(): Color = if (rememberTodayColors().isDark) Color(0xFF15120C) else Color.White

/** The page: iOS grouped background, near-black in dark, warm off-white in light. */
@Composable
private fun proPageColor(): Color =
    if (OrbitaraTheme.colors.isDark) Color(0xFF0B0B10) else Color(0xFFF6F3EE)

/** Raised surface for the plan rows and the benefit card. */
@Composable
private fun proSurface(): Color =
    if (OrbitaraTheme.colors.isDark) Color(0xFF16161D) else Color.White

/**
 * One soft light behind the hero, falling off before the plans. A page lit from one place
 * reads as a room; a full-height gradient reads as a template.
 */
@Composable
private fun BoxScope.ProAtmosphere(gold: Color, dark: Boolean) {
    Canvas(modifier = Modifier.fillMaxWidth().height(460.dp).align(Alignment.TopCenter)) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(gold.copy(alpha = if (dark) 0.16f else 0.12f), Color.Transparent),
                center = Offset(size.width / 2f, size.height * 0.30f),
                radius = size.width * 0.85f,
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width / 2f, size.height * 0.30f),
        )
    }
}

/** Western glyph for a sign name, text presentation (never emoji). */
private fun signGlyph(sign: String?): String? = when (sign?.trim()?.lowercase()) {
    "aries" -> "♈"
    "taurus" -> "♉"
    "gemini" -> "♊"
    "cancer" -> "♋"
    "leo" -> "♌"
    "virgo" -> "♍"
    "libra" -> "♎"
    "scorpio" -> "♏"
    "sagittarius" -> "♐"
    "capricorn" -> "♑"
    "aquarius" -> "♒"
    "pisces" -> "♓"
    else -> null
}?.plus("︎")

/** "ORBITARA" in Cinzel and a gold PRO tag: the product name, said once, quietly. */
@Composable
private fun ProLockup() {
    val c = rememberTodayColors()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = "ORBITARA", style = ProEyebrow, color = c.inkSecondary)
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(c.gold)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = "PRO",
                style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                color = onGold(),
            )
        }
    }
}

/**
 * The hero: the reader's Sun-sign glyph inside three tilted gold orbits, each carrying one
 * small body, turning slowly. Drawn by hand on a Canvas; static when reduce-motion is on.
 */
@Composable
private fun ProOrbitHero(sunSign: String?, animate: Boolean, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val gold = c.gold
    val angle = if (animate) {
        val t = rememberInfiniteTransition(label = "pro_orbit")
        t.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(72_000, easing = LinearEasing), RepeatMode.Restart),
            label = "pro_orbit_angle",
        ).value
    } else 24f
    val glyph = signGlyph(sunSign) ?: "☉︎"
    Box(
        modifier = modifier
            .size(136.dp)
            .semantics { contentDescription = sunSign?.let { "$it, your Sun sign" } ?: "Orbitara Pro" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            val orbits = listOf(
                Triple(0.98f, 0.40f, 1.0f),
                Triple(0.82f, 0.34f, -1.35f),
                Triple(0.64f, 0.64f, 0.7f),
            )
            orbits.forEachIndexed { i, (rx, ry, speed) ->
                val tilt = -22f + i * 38f + angle * speed * 0.15f
                rotate(degrees = tilt, pivot = center) {
                    val w = r * rx * 2f
                    val h = r * ry * 2f
                    drawOval(
                        color = gold.copy(alpha = 0.50f - i * 0.1f),
                        topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                        size = Size(w, h),
                        style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                    )
                    val theta = ((angle * speed) + i * 120f) * (PI / 180f).toFloat()
                    val body = Offset(center.x + cos(theta) * w / 2f, center.y + sin(theta) * h / 2f)
                    drawCircle(color = gold, radius = (3f - i * 0.6f).dp.toPx(), center = body)
                }
            }
            // A solid disc behind the glyph, so the orbits pass behind it.
            drawCircle(color = gold.copy(alpha = 0.10f), radius = r * 0.33f, center = center)
            drawCircle(
                color = gold.copy(alpha = 0.85f),
                radius = r * 0.33f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx()),
            )
        }
        Text(
            text = glyph,
            style = TextStyle(fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.Normal),
            color = gold,
        )
    }
}

/** The outcomes, grouped in one inset card like an iOS settings section. */
@Composable
private fun ProBenefitList(benefits: List<ProBenefit>, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(proSurface())
            .border(0.6.dp, c.hairline, RoundedCornerShape(20.dp))
            .padding(vertical = 6.dp),
    ) {
        benefits.forEachIndexed { i, b ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.gold.copy(alpha = if (c.isDark) 0.14f else 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    ProGlyphIcon(b.glyph, c.gold, Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = b.title,
                        style = ProRowTitle.copy(fontSize = 15.5.sp),
                        color = c.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    b.detail?.let {
                        Text(
                            text = it,
                            style = ProRowDetail,
                            color = c.inkSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (i != benefits.lastIndex) {
                Box(
                    modifier = Modifier
                        .padding(start = 66.dp)
                        .fillMaxWidth()
                        .height(0.6.dp)
                        .background(c.hairline),
                )
            }
        }
    }
}

/**
 * Line glyphs drawn for this page, on a 24-unit grid with one stroke weight, so the five read
 * as one set rather than five picks from an icon library.
 */
@Composable
private fun ProGlyphIcon(glyph: ProGlyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        val stroke = Stroke(width = 1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * u, y * u)
        when (glyph) {
            ProGlyph.Ask -> {
                val bubble = Path().apply {
                    moveTo(5f * u, 4.5f * u)
                    lineTo(19f * u, 4.5f * u)
                    quadraticTo(21f * u, 4.5f * u, 21f * u, 6.5f * u)
                    lineTo(21f * u, 15f * u)
                    quadraticTo(21f * u, 17f * u, 19f * u, 17f * u)
                    lineTo(10f * u, 17f * u)
                    lineTo(6f * u, 20.5f * u)
                    lineTo(6f * u, 17f * u)
                    lineTo(5f * u, 17f * u)
                    quadraticTo(3f * u, 17f * u, 3f * u, 15f * u)
                    lineTo(3f * u, 6.5f * u)
                    quadraticTo(3f * u, 4.5f * u, 5f * u, 4.5f * u)
                    close()
                }
                drawPath(bubble, color, style = stroke)
                drawSparkle(this, p(12f, 10.75f), 3.4f * u, color)
            }
            ProGlyph.Dates -> {
                drawRoundRect(color, topLeft = p(3.5f, 5.5f), size = Size(17f * u, 15f * u), cornerRadius = CornerRadius(2.5f * u), style = stroke)
                drawLine(color, p(3.5f, 10f), p(20.5f, 10f), strokeWidth = 1.6f * u)
                drawLine(color, p(8f, 3.5f), p(8f, 7f), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
                drawLine(color, p(16f, 3.5f), p(16f, 7f), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
                drawCircle(color, radius = 1.7f * u, center = p(15.5f, 15.5f))
            }
            ProGlyph.Houses -> {
                val c = p(12f, 12f)
                drawCircle(color, radius = 9f * u, center = c, style = stroke)
                drawCircle(color, radius = 3.4f * u, center = c, style = stroke)
                for (i in 0 until 12) {
                    val a = Math.toRadians(i * 30.0)
                    val inner = 3.4f * u
                    val outer = 9f * u
                    drawLine(
                        color,
                        Offset(c.x + inner * cos(a).toFloat(), c.y + inner * sin(a).toFloat()),
                        Offset(c.x + outer * cos(a).toFloat(), c.y + outer * sin(a).toFloat()),
                        strokeWidth = (if (i % 3 == 0) 1.4f else 0.9f) * u,
                    )
                }
            }
            ProGlyph.Deep -> {
                val left = Path().apply {
                    moveTo(12f * u, 7f * u)
                    cubicTo(9.5f * u, 5f * u, 6f * u, 4.8f * u, 3f * u, 5.5f * u)
                    lineTo(3f * u, 18.5f * u)
                    cubicTo(6f * u, 17.8f * u, 9.5f * u, 18f * u, 12f * u, 20f * u)
                }
                val right = Path().apply {
                    moveTo(12f * u, 7f * u)
                    cubicTo(14.5f * u, 5f * u, 18f * u, 4.8f * u, 21f * u, 5.5f * u)
                    lineTo(21f * u, 18.5f * u)
                    cubicTo(18f * u, 17.8f * u, 14.5f * u, 18f * u, 12f * u, 20f * u)
                }
                drawPath(left, color, style = stroke)
                drawPath(right, color, style = stroke)
                drawLine(color, p(12f, 7f), p(12f, 20f), strokeWidth = 1.6f * u)
            }
            ProGlyph.Daily -> {
                val c = p(12f, 12f)
                drawCircle(color, radius = 4f * u, center = c, style = stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians(i * 45.0)
                    drawLine(
                        color,
                        Offset(c.x + 6.6f * u * cos(a).toFloat(), c.y + 6.6f * u * sin(a).toFloat()),
                        Offset(c.x + 9f * u * cos(a).toFloat(), c.y + 9f * u * sin(a).toFloat()),
                        strokeWidth = 1.6f * u,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

/** A four-point star: the brand's one ornament, used sparingly. */
private fun drawSparkle(scope: DrawScope, center: Offset, r: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - r)
        quadraticTo(center.x + r * 0.14f, center.y - r * 0.14f, center.x + r, center.y)
        quadraticTo(center.x + r * 0.14f, center.y + r * 0.14f, center.x, center.y + r)
        quadraticTo(center.x - r * 0.14f, center.y + r * 0.14f, center.x - r, center.y)
        quadraticTo(center.x - r * 0.14f, center.y - r * 0.14f, center.x, center.y - r)
        close()
    }
    scope.drawPath(path, color)
}

/**
 * One plan as a full-width row: radio, name and what it works out to, price on the right.
 * Selected: a 2dp gold border, a faint gold wash, and the radio fills.
 */
@Composable
private fun ProPlanRow(
    title: String,
    price: String?,
    period: String,
    detail: String,
    anchor: String? = null,
    badge: String?,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(18.dp)
    val border by animateColorAsState(if (isSelected) c.gold else c.hairline, tween(200), label = "planBorder")
    val wash by animateColorAsState(
        if (isSelected) c.gold.copy(alpha = if (c.isDark) 0.09f else 0.06f) else Color.Transparent,
        tween(200),
        label = "planWash",
    )
    Box(modifier = Modifier.fillMaxWidth().padding(top = if (badge != null) 10.dp else 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 74.dp)
                .clip(shape)
                .background(proSurface())
                .background(wash)
                .border(if (isSelected) 2.dp else 0.8.dp, border, shape)
                .pressable(enabled = enabled, haptic = null, role = Role.RadioButton, onClick = onClick)
                .semantics(mergeDescendants = true) { selected = isSelected }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlanRadio(selected = isSelected, color = c.gold, idle = c.inkMuted)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = ProRowTitle, color = c.ink, maxLines = 1)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = ProRowDetail,
                    color = if (isSelected) c.inkSecondary else c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (anchor != null && price != null) {
                    Text(
                        text = anchor,
                        style = ProFine.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough, fontFeatureSettings = "tnum"),
                        color = c.inkMuted,
                        maxLines = 1,
                    )
                }
                if (price != null) {
                    Text(text = price, style = ProPrice, color = c.ink, maxLines = 1)
                } else {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 5.dp)
                            .width(68.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(c.hairline),
                    )
                }
                Text(text = "per $period", style = ProFine, color = c.inkMuted, maxLines = 1)
            }
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-16).dp, y = (-10).dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.gold)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = badge.uppercase(),
                    style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp),
                    color = onGold(),
                )
            }
        }
    }
}

/** An iOS-style radio: a hairline ring, or a gold disc with a drawn check. */
@Composable
private fun PlanRadio(selected: Boolean, color: Color, idle: Color) {
    val fill by animateFloatAsState(if (selected) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "radio")
    val ink = onGold()
    Canvas(modifier = Modifier.size(24.dp)) {
        val r = size.minDimension / 2f
        drawCircle(idle.copy(alpha = 0.6f * (1f - fill)), radius = r - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        if (fill > 0f) {
            drawCircle(color, radius = r * fill)
            val u = size.minDimension / 24f
            val check = Path().apply {
                moveTo(7.2f * u, 12.4f * u)
                lineTo(10.4f * u, 15.6f * u)
                lineTo(16.8f * u, 8.8f * u)
            }
            drawPath(check, ink.copy(alpha = fill), style = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/**
 * What happens when, for a free trial: today, and the day of the first charge. Shown only
 * when the store says the trial exists, and it promises nothing the app does not do.
 */
@Composable
private fun TrialTimeline(days: Int, priceLabel: String?) {
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(proSurface())
            .border(0.6.dp, c.hairline, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        TimelineStep(title = "Today", detail = "Everything in Pro opens", first = true, last = false)
        TimelineStep(
            title = "Day $days",
            detail = priceLabel?.let { "Your first charge, $it. Cancel before to pay nothing." } ?: "Your first charge. Cancel before to pay nothing.",
            first = false,
            last = true,
        )
    }
}

@Composable
private fun TimelineStep(title: String, detail: String, first: Boolean, last: Boolean) {
    val c = rememberTodayColors()
    Row(modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.width(20.dp).height(if (last) 40.dp else 52.dp)) {
            val x = size.width / 2f
            val dotY = 9.dp.toPx()
            if (!last) drawLine(c.gold.copy(alpha = 0.45f), Offset(x, dotY), Offset(x, size.height + 4.dp.toPx()), strokeWidth = 1.5.dp.toPx())
            if (first) drawCircle(c.gold, radius = 5.dp.toPx(), center = Offset(x, dotY))
            else drawCircle(c.gold, radius = 4.5.dp.toPx(), center = Offset(x, dotY), style = Stroke(1.5.dp.toPx()))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(text = title, style = ProRowTitle.copy(fontSize = 15.sp), color = c.ink)
            Text(text = detail, style = ProRowDetail, color = c.inkSecondary)
        }
    }
}

/** The line that answers the question everyone has before tapping. */
@Composable
private fun ReassuranceLine() {
    val c = rememberTodayColors()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.size(14.dp)) {
            val u = size.minDimension / 24f
            val shield = Path().apply {
                moveTo(12f * u, 2.5f * u)
                lineTo(20f * u, 5.5f * u)
                lineTo(20f * u, 11.5f * u)
                cubicTo(20f * u, 16.5f * u, 16.5f * u, 20f * u, 12f * u, 21.5f * u)
                cubicTo(7.5f * u, 20f * u, 4f * u, 16.5f * u, 4f * u, 11.5f * u)
                lineTo(4f * u, 5.5f * u)
                close()
            }
            drawPath(shield, c.inkSecondary, style = Stroke(1.8f * u, join = StrokeJoin.Round))
            val check = Path().apply { moveTo(8.5f * u, 12f * u); lineTo(11f * u, 14.5f * u); lineTo(15.5f * u, 9.5f * u) }
            drawPath(check, c.inkSecondary, style = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Cancel anytime in Google Play · Reports sold separately",
            style = ProFine,
            color = c.inkSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

/** Close: a frosted 30dp disc with a drawn cross. */
@Composable
private fun CloseButton(enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Box(
        modifier = modifier
            .size(44.dp)
            .pressable(enabled = enabled, haptic = HapticFeedbackType.Light, onClick = onClick)
            .semantics { contentDescription = "Close" },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(c.ink.copy(alpha = if (c.isDark) 0.12f else 0.07f)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(11.dp)) {
                val w = 1.8.dp.toPx()
                drawLine(c.inkSecondary, Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = w, cap = StrokeCap.Round)
                drawLine(c.inkSecondary, Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = w, cap = StrokeCap.Round)
            }
        }
    }
}

/** The one gold button. Shows a spinner while Google Play is working. */
@Composable
private fun GoldCtaButton(
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val c = rememberTodayColors()
    val ink = onGold()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .pressable(enabled = !loading && enabled, haptic = null, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .background(Brush.verticalGradient(listOf(lighten(c.gold, 0.08f), c.gold))),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(
                text = text,
                style = ProCta,
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

private fun lighten(color: Color, amount: Float): Color = Color(
    red = color.red + (1f - color.red) * amount,
    green = color.green + (1f - color.green) * amount,
    blue = color.blue + (1f - color.blue) * amount,
    alpha = color.alpha,
)

@Composable
private fun FooterDot() {
    val c = rememberTodayColors()
    Text(text = "·", style = ProFine, color = c.inkMuted)
}

@Composable
private fun FooterLink(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    Text(
        text = text,
        style = ProFine.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
        color = c.inkSecondary,
        modifier = Modifier
            .pressable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
    )
}

/** One real placement Pro would open: planet, house, and what that house is about. */
private data class LockedPlacement(val glyph: String, val planet: String, val house: Int, val about: String)

private val HOUSE_ABOUT = mapOf(
    5 to "romance, joy and creativity",
    6 to "health, habits and daily work",
    7 to "partners and commitment",
    8 to "intimacy and shared money",
    9 to "beliefs, study and travel",
    10 to "career and reputation",
    11 to "friends and future hopes",
    12 to "the private, hidden self",
)

/**
 * Up to three planets from the reader's own cached chart that sit in houses Pro opens.
 * Empty when there is no chart yet; nothing is ever made up to fill the card.
 */
private fun lockedPlacementsFor(context: android.content.Context): List<LockedPlacement> = runCatching {
    val profile = UserManager.loadProfile(context) ?: return emptyList()
    // Houses move with the birth time; without one they would be a guess dressed as a fact.
    if (profile.hasUnknownBirthTime()) return emptyList()
    val chart = com.orbitara.astrology.data.ChartCacheManager.getChart(context, profile)
        ?: com.orbitara.astrology.data.NatalChartCache.get(profile)
        ?: return emptyList()
    val priority = listOf("venus", "moon", "mars", "sun", "jupiter", "saturn", "mercury")
    chart.planets
        .filter { it.house in 5..12 && it.name.lowercase() in priority }
        .sortedBy { priority.indexOf(it.name.lowercase()) }
        .distinctBy { it.house }
        .take(3)
        .map { LockedPlacement(com.orbitara.astrology.data.getPlanetSymbol(it.name), it.name, it.house, HOUSE_ABOUT[it.house].orEmpty()) }
}.getOrDefault(emptyList())

/** "Weekly for a year" in the store's currency, when that is higher than the yearly price. */
private fun yearlyAnchorLabel(yearly: StoreProduct?, weekly: StoreProduct?): String? {
    val y = yearly?.price ?: return null
    val w = weekly?.price ?: return null
    if (y.currencyCode != w.currencyCode) return null
    val year = w.amountMicros * 52
    if (year <= y.amountMicros * 11 / 10) return null
    return PricingFormatter.perUnitPriceLabel(year, w.currencyCode, 1)
}

private fun houseOrdinal(n: Int): String = when {
    n % 100 in 11..13 -> "${n}th"
    n % 10 == 1 -> "${n}st"
    n % 10 == 2 -> "${n}nd"
    n % 10 == 3 -> "${n}rd"
    else -> "${n}th"
}

/**
 * "Locked in your chart": the reader's own placements, with what they govern, behind a lock.
 * This is the page's strongest argument and it is entirely true.
 */
@Composable
private fun LockedInYourChart(items: List<LockedPlacement>, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(c.gold.copy(alpha = if (c.isDark) 0.07f else 0.06f))
            .border(0.8.dp, c.gold.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "STILL LOCKED IN YOUR CHART",
            style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp),
            color = c.gold,
        )
        Spacer(modifier = Modifier.height(10.dp))
        items.forEachIndexed { i, item ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.glyph + "︎",
                    style = TextStyle(fontSize = 20.sp, lineHeight = 22.sp),
                    color = c.gold,
                    modifier = Modifier.width(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.planet} in your ${houseOrdinal(item.house)} house",
                        style = ProRowTitle.copy(fontSize = 15.sp),
                        color = c.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.about.isNotBlank()) {
                        Text(text = item.about.replaceFirstChar { it.uppercase() }, style = ProRowDetail, color = c.inkSecondary, maxLines = 1)
                    }
                }
                LockGlyph(color = c.gold, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun LockGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        drawRoundRect(color, topLeft = Offset(5f * u, 10.5f * u), size = Size(14f * u, 10.5f * u), cornerRadius = CornerRadius(2.5f * u), style = Stroke(1.8f * u))
        val shackle = Path().apply {
            moveTo(8f * u, 10.5f * u)
            lineTo(8f * u, 7.5f * u)
            cubicTo(8f * u, 3.5f * u, 16f * u, 3.5f * u, 16f * u, 7.5f * u)
            lineTo(16f * u, 10.5f * u)
        }
        drawPath(shackle, color, style = Stroke(1.8f * u, cap = StrokeCap.Round))
        drawCircle(color, radius = 1.4f * u, center = Offset(12f * u, 15.5f * u))
    }
}

/** Length of the free phase in days, for the timeline. Null when there is no trial. */
private fun trialDays(pkg: StoreProduct?): Int? {
    val product = pkg ?: return null
    val option = product.subscriptionOptions?.basePlan ?: product.defaultOption
    val period = option?.freePhase?.billingPeriod ?: return null
    val perUnit = when (period.unit.name) {
        "DAY" -> 1
        "WEEK" -> 7
        "MONTH" -> 30
        "YEAR" -> 365
        else -> return null
    }
    return (period.value * perUnit).takeIf { it > 0 }
}

/** What the monthly plan works out to per week (12 months / 52 weeks), in the store's currency. */
private fun monthlyPerWeekLabel(monthly: StoreProduct?): String? {
    val price = monthly?.price ?: return null
    if (price.amountMicros <= 0L) return null
    return PricingFormatter.perUnitPriceLabel(price.amountMicros * 12, price.currencyCode, 52)
}

// ─────────────────────────────────────────────────────────────────────────────
//  Personal copy
// ─────────────────────────────────────────────────────────────────────────────

/**
 * The reader's first name and Sun sign, from the saved profile or, during onboarding,
 * from the onboarding draft. Anything unknown stays null and the copy simply leaves it out.
 */
private fun readerIdentity(context: android.content.Context): ReaderIdentity {
    val profile = runCatching { UserManager.loadProfile(context) }.getOrNull()
    val draft = if (profile == null) runCatching { UserManager.loadOnboardingDraft(context) }.getOrNull() else null
    val rawName = profile?.name ?: draft?.name
    val firstName = rawName?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() && it.length <= 24 }
    val day = profile?.birthDay ?: draft?.birthDay ?: 0
    val month = profile?.birthMonth ?: draft?.birthMonth ?: 0
    val sign = profile?.zodiacSign?.name
        ?: if (month in 1..12 && day in 1..31) getZodiacByMonth(month, day).name else null
    return ReaderIdentity(firstName = firstName, sunSign = sign)
}

private fun pitchFor(context: PaywallContext, reader: ReaderIdentity): ProPitch {
    val name = reader.firstName
    return when (context) {
        PaywallContext.AskLimit -> ProPitch(
            headline = if (name != null) "Keep asking, $name." else "Keep asking.",
            sub = "Pro gives you up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day, with real dates and clear next steps.",
        )
        is PaywallContext.FeatureGate -> featurePitch(context.feature, reader)
        is PaywallContext.StreakRisk ->
            if (context.streakDays > 0) {
                ProPitch(
                    headline = "${context.streakDays} days in tune.",
                    sub = "With Pro, restoring a missed day is always free.",
                )
            } else {
                genericPitch(name)
            }
        is PaywallContext.Tarot -> ProPitch(
            headline = if (context.spread.contains("three", ignoreCase = true)) {
                "Three cards, one clear story."
            } else {
                "See the whole spread."
            },
            sub = "Past, present and future, each card read in its place.",
        )
        PaywallContext.Relationship -> ProPitch(
            headline = "Ask about the two of you.",
            sub = "Love questions whenever they come to you, and the private ones too, read from your chart.",
        )
        is PaywallContext.DestinyBlueprint -> context.house?.let { housePitch(it) } ?: ProPitch(
            headline = if (name != null) "$name, your chart is ready." else "Your chart is ready.",
            sub = "Pro opens all of it: every planet, all twelve houses, up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day and Deep Reading.",
        )
        else -> genericPitch(name)
    }
}

private fun genericPitch(name: String?): ProPitch = ProPitch(
    headline = if (name != null) "$name, there's more in your chart." else "There's more in your chart.",
    sub = "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day, your whole chart, and deeper answers whenever you want them.",
)

private fun housePitch(house: Int): ProPitch =
    if (house in 1..12) {
        ProPitch(
            headline = "Your ${ordinal(house)} house is waiting.",
            sub = "Pro reads all twelve houses of your chart, not only the first four.",
        )
    } else {
        ProPitch(
            headline = "Every house, read in full.",
            sub = "Pro reads all twelve houses of your chart, not only the first four.",
        )
    }

private fun ordinal(n: Int): String = when {
    n % 100 in 11..13 -> "${n}th"
    n % 10 == 1 -> "${n}st"
    n % 10 == 2 -> "${n}nd"
    n % 10 == 3 -> "${n}rd"
    else -> "${n}th"
}

/** Copy for a locked feature, keyed off the display names the call sites actually pass. */
private fun featurePitch(feature: String, reader: ReaderIdentity): ProPitch {
    val f = feature.lowercase()
    val sign = reader.sunSign
    val house = Regex("house\\s+(\\d{1,2})").find(f)?.groupValues?.getOrNull(1)?.toIntOrNull()
    return when {
        house != null -> housePitch(house)
        "deep" in f -> ProPitch(
            headline = "Some questions deserve the long answer.",
            sub = "Deep Reading slows down, reads more of your chart, and tells you more.",
        )
        "intimacy" in f -> ProPitch(
            headline = "How you love, up close.",
            sub = "Ask the questions you'd only ask in private. Answered from your own chart.",
        )
        "palm" in f -> ProPitch(
            headline = "Your hand has more to say.",
            sub = "Scan your palm and read what each line means for you.",
        )
        "numerology" in f -> ProPitch(
            headline = "Your numbers, all of them.",
            sub = "Your life path and the numbers in your birth date, read in full.",
        )
        "story" in f -> ProPitch(
            headline = "Read the whole story.",
            sub = "Every planet's story, chapter by chapter.",
        )
        "horoscope" in f -> ProPitch(
            headline = "Today, read in full.",
            sub = "The whole of today's ${sign?.let { "$it " } ?: ""}reading, with the detail the preview leaves out.",
        )
        "career" in f || "financ" in f -> ProPitch(
            headline = "Work and money, read for you.",
            sub = "The full career and money guides${sign?.let { " for $it" } ?: ""}.",
        )
        f.startsWith("sound") -> ProPitch(
            headline = "Every tone, whenever you need it.",
            sub = "All the tones in the sanctuary, not just the first two.",
        )
        else -> genericPitch(reader.firstName)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Store arithmetic
// ─────────────────────────────────────────────────────────────────────────────

/**
 * What yearly saves against paying weekly for 52 weeks, or monthly for 12 months when the
 * weekly price is not available. Null when either price is missing, the currencies differ,
 * or yearly is not actually cheaper; the badge is then hidden rather than invented.
 */
private fun yearlySaving(yearly: StoreProduct?, weekly: StoreProduct?, monthly: StoreProduct?): Int? {
    val y = yearly?.price ?: return null
    val w = weekly?.price
    if (w != null) {
        percentSaved(y.amountMicros, w.amountMicros * 52, y.currencyCode == w.currencyCode)?.let { return it }
    }
    val m = monthly?.price ?: return null
    return percentSaved(y.amountMicros, m.amountMicros * 12, y.currencyCode == m.currencyCode)
}

private fun percentSaved(yearlyMicros: Long, comparedMicros: Long, sameCurrency: Boolean): Int? {
    if (!sameCurrency || yearlyMicros <= 0L || comparedMicros <= yearlyMicros) return null
    val percent = ((comparedMicros - yearlyMicros) * 100 / comparedMicros).toInt()
    return if (percent >= 1) percent else null
}

/**
 * "Free for 7 days" when the option BillingManager will actually buy has a free phase.
 *
 * BillingManager.purchaseSubscription buys the base plan when there is one, and a base plan
 * never carries a free phase, so this mirrors that choice rather than reading the default
 * offer: advertising a trial the checkout will not apply would be a false promise.
 */
private fun trialLabel(pkg: StoreProduct?): String? {
    val product = pkg ?: return null
    val option = product.subscriptionOptions?.basePlan ?: product.defaultOption
    val free = option?.freePhase ?: return null
    val period = free.billingPeriod
    val count = period.value
    val unit = when (period.unit.name) {
        "DAY" -> "day"
        "WEEK" -> "week"
        "MONTH" -> "month"
        "YEAR" -> "year"
        else -> null
    }
    return if (unit != null && count > 0) {
        "Free for $count ${if (count == 1) unit else unit + "s"}"
    } else {
        "Free trial"
    }
}
