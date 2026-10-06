package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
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

private enum class ProPlan(val productId: String, val title: String, val periodLabel: String) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week"),
}

/** Who is reading, as far as the app honestly knows. Either field may be missing. */
private data class ReaderIdentity(val firstName: String?, val sunSign: String?)

/** The headline and the line under it, chosen for why the paywall opened. */
private data class ProPitch(val headline: String, val sub: String)

/** One Pro outcome: a small icon and one bold line. */
private data class ProBenefit(val icon: ImageVector, val title: String)

/**
 * The Orbitara Pro paywall.
 *
 * An iOS purchase sheet: a close button, a hand-drawn orbit around the reader's Sun sign, a
 * personal headline, five outcomes, three plan cards side by side with yearly preselected,
 * and a fixed footer with one gold button and the exact charge.
 *
 * Honest persuasion only. Every number on the page comes from code or the store: the daily
 * question allowance, the twelve houses, prices and per-week / per-day figures computed from
 * the store's own micros, and the yearly saving against weekly (else monthly). No countdowns,
 * no scarcity, no user counts or ratings. While offerings load no price is shown at all.
 * Trial wording appears only when the option BillingManager actually buys has a free phase.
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
    var completed by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }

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
            trigger = "headspace_clean_paywall",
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

    // A failed checkout, or a payment Google Play is still verifying.
    LaunchedEffect(purchaseResult) {
        val isSubscription = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription
        when {
            isSubscription && purchaseResult is PurchaseResult.Error ->
                localError = purchaseResult.message
            isSubscription && purchaseResult is PurchaseResult.Success && purchaseResult.deliveryPending ->
                localError = purchaseResult.message
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        if (!completed) {
            AnalyticsManager.logPaywallDismissed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                trigger = "headspace_clean_paywall",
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
    val yearlyPerDay = remember(annualPackage) { PricingFormatter.perUnitPriceLabel(annualPackage, 365) }

    // Staggered entrance: hero, headline, outcomes, plans. Springs, ~250ms each; instant when
    // the reader has asked for less motion.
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(proBackground())
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Close, top right, the way an iOS sheet places it.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(c.ink.copy(alpha = if (c.isDark) 0.10f else 0.06f))
                        .pressable(
                            enabled = !isProcessing,
                            haptic = HapticFeedbackType.Light,
                            onClick = dismissWithTracking,
                        )
                        .semantics { contentDescription = "Close" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = c.inkSecondary,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ProOrbitHero(
                    sunSign = reader.sunSign,
                    animate = !motion.reduceMotion,
                    modifier = Modifier.rise(0),
                )
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier.rise(1),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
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
                        style = TodayBody.copy(fontSize = 17.sp, lineHeight = 23.sp),
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))
                ProBenefitList(benefits, modifier = Modifier.rise(2))

                Spacer(modifier = Modifier.height(30.dp))
                // All three plans are always on screen. While the store answers, the price shows
                // a placeholder; if it cannot answer, a retry sits under them.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .rise(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ProPlan.entries.forEach { plan ->
                        val pkg = packages[plan]
                        ProPlanCard(
                            title = plan.title,
                            price = pkg?.price?.formatted,
                            perWeek = when (plan) {
                                ProPlan.Annual -> PricingFormatter.perUnitPriceLabel(pkg, 52)
                                ProPlan.Monthly -> monthlyPerWeekLabel(pkg)
                                ProPlan.Weekly -> pkg?.price?.formatted
                            }?.let { "$it / week" },
                            badge = if (plan == ProPlan.Annual) {
                                savingPercent?.let { "Best value · Save $it%" } ?: "Best value"
                            } else null,
                            isSelected = selectedPlan == plan,
                            enabled = !isProcessing,
                            onClick = {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedPlan = plan
                                localError = null
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
                if (offeringsLoaded && packages.values.all { it == null }) {
                    Text(
                        text = "Couldn't reach Google Play. Tap to try again.",
                        style = TodayCaption.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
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
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Fixed footer: the button and the exact charge are always visible.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(proFooterFill())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                localError?.let { err ->
                    Text(
                        text = err,
                        style = TodayCaption,
                        color = MaterialTheme.colorScheme.error,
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
                            ?: if (trial != null) "Start free trial" else "Continue"
                    },
                    enabled = !awaitingPrice,
                    loading = isProcessing,
                    onClick = {
                        localError = null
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
                val perDayNote = if (selectedPlan == ProPlan.Annual && yearlyPerDay != null) " ($yearlyPerDay a day)" else ""
                Text(
                    text = when {
                        selectedPriceLabel == null ->
                            if (offeringsLoaded) "Prices couldn't load from Google Play." else "Getting prices from Google Play…"
                        trial != null -> "$trial, then $selectedPriceLabel$perDayNote. Renews until cancelled in Google Play."
                        else -> "$selectedPriceLabel$perDayNote. Renews until cancelled in Google Play."
                    },
                    style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                // What Pro does not include, said where the decision is made, not in fine print.
                Text(
                    text = "Birth chart, compatibility and Your 2027 reports are sold separately.",
                    style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FooterLink(
                        text = "Terms",
                        enabled = !isProcessing,
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            showTerms = true
                        },
                    )
                    Text(text = "·", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
                    FooterLink(
                        text = "Privacy",
                        enabled = !isProcessing,
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            showTerms = true
                        },
                    )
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
    ProBenefit(Icons.Rounded.ChatBubbleOutline, "Ask up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions every day"),
    ProBenefit(Icons.Rounded.CalendarMonth, "Get exact dates, not vague advice"),
    ProBenefit(Icons.Rounded.GridView, "See all 12 houses of your chart"),
    ProBenefit(Icons.Rounded.AutoStories, "Deep Readings on love, career, money"),
    ProBenefit(Icons.Rounded.WbSunny, "Every daily reading, in full"),
)

/**
 * Control Center benefit lines as outcome rows, reusing the built-in icons in order. A line
 * written "Title: detail" (or "Title — detail") keeps only the title. Null when the list is
 * empty, so the built-in list is kept.
 */
private fun remoteBenefits(lines: List<String>): List<ProBenefit>? {
    val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
    if (clean.isEmpty()) return null
    return clean.mapIndexed { i, line ->
        ProBenefit(
            icon = PRO_BENEFITS[i % PRO_BENEFITS.size].icon,
            title = line.split(" — ", ": ", limit = 2)[0].trim(),
        )
    }
}

private val ProHeadline: TextStyle
    get() = TodayBody.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp)

/** Dark ink on the bright dark-theme gold; white on the deeper light-theme bronze. */
@Composable
private fun onGold(): Color = if (rememberTodayColors().isDark) Color(0xFF15120C) else Color.White

/** Full-height page background, so the sheet never ends in a flat void. */
@Composable
private fun proBackground(): Brush {
    val dark = OrbitaraTheme.colors.isDark
    return remember(dark) {
        if (dark) Brush.verticalGradient(listOf(Color(0xFF1A1724), Color(0xFF100F17), Color(0xFF0C0B12)))
        else Brush.verticalGradient(listOf(Color(0xFFFBF7EF), Color(0xFFF5F0E7), Color(0xFFF1ECE3)))
    }
}

@Composable
private fun proFooterFill(): Color =
    if (OrbitaraTheme.colors.isDark) Color(0xFF0C0B12) else Color(0xFFF1ECE3)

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

/**
 * The hero: the reader's Sun-sign glyph inside three tilted gold orbits, each carrying one
 * small body, turning slowly (one revolution in a minute or more). Drawn by hand on a Canvas;
 * static when reduce-motion is on.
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
            .size(168.dp)
            .semantics { contentDescription = sunSign?.let { "$it, your Sun sign" } ?: "Orbitara Pro" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            // Soft halo behind the glyph.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(gold.copy(alpha = 0.20f), gold.copy(alpha = 0.0f)),
                    center = center,
                    radius = r * 0.62f,
                ),
                radius = r * 0.62f,
                center = center,
            )
            // Three orbits: an ellipse each, tilted, turning at slightly different speeds.
            val orbits = listOf(
                Triple(0.98f, 0.42f, 1.0f),
                Triple(0.80f, 0.36f, -1.35f),
                Triple(0.62f, 0.62f, 0.7f),
            )
            orbits.forEachIndexed { i, (rx, ry, speed) ->
                val tilt = -22f + i * 38f + angle * speed * 0.15f
                rotate(degrees = tilt, pivot = center) {
                    val w = r * rx * 2f
                    val h = r * ry * 2f
                    drawOval(
                        color = gold.copy(alpha = 0.55f - i * 0.1f),
                        topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                        size = Size(w, h),
                        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round),
                    )
                    // The orbiting body.
                    val theta = ((angle * speed) + i * 120f) * (PI / 180f).toFloat()
                    val body = Offset(center.x + cos(theta) * w / 2f, center.y + sin(theta) * h / 2f)
                    drawCircle(color = gold, radius = (3.2f - i * 0.6f).dp.toPx(), center = body)
                }
            }
            // Inner ring around the glyph.
            drawCircle(
                color = gold.copy(alpha = 0.9f),
                radius = r * 0.30f,
                center = center,
                style = Stroke(width = 1.3.dp.toPx()),
            )
        }
        Text(
            text = glyph,
            style = TextStyle(fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.Normal),
            color = gold,
        )
    }
}

/** The outcomes: a small gold icon and one bold line each. No card, no filler sub-lines. */
@Composable
private fun ProBenefitList(benefits: List<ProBenefit>, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        benefits.forEach { b ->
            Row(
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = b.icon,
                    contentDescription = null,
                    tint = c.gold,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = b.title,
                    style = TodayBody.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * One plan, as one of three side-by-side cards. Selected: gold border and a light gold wash.
 * The price is the store's string; a hairline bar stands in while it loads.
 */
@Composable
private fun ProPlanCard(
    title: String,
    price: String?,
    perWeek: String?,
    badge: String?,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(14.dp)
    val border by animateColorAsState(if (isSelected) c.gold else c.hairline, tween(220), label = "proPlanBorder")
    val fill by animateColorAsState(
        if (isSelected) c.gold.copy(alpha = if (c.isDark) 0.12f else 0.08f)
        else if (c.isDark) Color(0xFF1D1B26) else Color.White,
        tween(220),
        label = "proPlanFill",
    )
    Column(
        modifier = modifier
            .clip(shape)
            .pressable(enabled = enabled, haptic = null, role = Role.RadioButton, onClick = onClick)
            .background(fill)
            .border(if (isSelected) 1.8.dp else 0.8.dp, border, shape)
            .semantics(mergeDescendants = true) { selected = isSelected },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The badge strip sits inside the card so all three cards keep one height.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 22.dp)
                .background(if (badge != null) c.gold else Color.Transparent)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (badge != null) {
                Text(
                    text = badge,
                    style = TodayCaption.copy(fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold),
                    color = onGold(),
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = TodayBody.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                color = if (isSelected) c.ink else c.inkSecondary,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (price != null) {
                Text(
                    text = price,
                    style = TodayBody.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            } else {
                Box(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .width(56.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(c.hairline),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = perWeek ?: " ",
                style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = c.inkSecondary,
                maxLines = 2,
                textAlign = TextAlign.Center,
            )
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
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .pressable(enabled = !loading && enabled, haptic = null, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .background(
                Brush.verticalGradient(listOf(c.gold, c.gold.copy(alpha = 0.88f)))
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Text(
                text = text,
                style = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, letterSpacing = 0.2.sp),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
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
        style = TodayCaption.copy(fontSize = 12.5.sp),
        color = c.inkSecondary,
        modifier = Modifier
            .pressable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    )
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
