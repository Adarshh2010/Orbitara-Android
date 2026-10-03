package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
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
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraGlyphs
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.revenuecat.purchases.Package

private enum class ProPlan(val productId: String, val title: String, val periodLabel: String) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week"),
}

/** Who is reading, as far as the app honestly knows. Either field may be missing. */
private data class ReaderIdentity(val firstName: String?, val sunSign: String?)

/** The headline and the line under it, chosen for why the paywall opened. */
private data class ProPitch(val headline: String, val sub: String)

/**
 * The Orbitara Pro paywall — iOS-style redesign.
 *
 * A frosted-glass paywall with three beautiful plan cards, animated gradient CTA,
 * and smooth spring entrance animations. Every price is the store's own string from
 * the RevenueCat package. The yearly saving is computed from live prices.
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
    val palette = OrbitaraTheme.colors
    val canvas = palette.canvas
    val motion = LocalMotionPreferences.current
    val context = LocalContext.current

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

    var selectedPlan by rememberSaveable { mutableStateOf(ProPlan.Annual) }
    var localError by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }

    var restoreRequested by remember { mutableStateOf(false) }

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
            trigger = "ios_glass_paywall",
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

    LaunchedEffect(purchaseResult, entitlementActive) {
        val surface = purchaseState.surface
        val isSubscription = surface == AnalyticsManager.PaywallSurface.Subscription
        when {
            isSubscription && purchaseResult is PurchaseResult.Error ->
                localError = purchaseResult.message
            isSubscription && purchaseResult is PurchaseResult.Success && purchaseResult.deliveryPending ->
                localError = purchaseResult.message
            restoreRequested && surface == null && purchaseResult is PurchaseResult.Success -> {
                restoreRequested = false
                billing?.consumePurchaseResult()
                if (entitlementActive) {
                    completed = true
                    onDismiss()
                } else {
                    localError = purchaseResult.message
                }
            }
            restoreRequested && surface == null && purchaseResult is PurchaseResult.Error -> {
                restoreRequested = false
                localError = purchaseResult.message
                billing?.consumePurchaseResult()
            }
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        if (!completed) {
            AnalyticsManager.logPaywallDismissed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                trigger = "ios_glass_paywall",
                selectedPlan = selectedPlan.productId,
                secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1_000L,
            )
        }
        onDismiss()
    }
    BackHandler(enabled = !isProcessing, onBack = dismissWithTracking)

    val reader = remember { readerIdentity(context) }
    val activeContext = paywallContext ?: SubscriptionManager.paywallContext.value
    val pitch = remember(activeContext, reader) { pitchFor(activeContext, reader) }
    val plate = remember(reader) { reader.sunSign?.let { SkyPlate.forSign(it) } ?: SkyPlate.ORION }

    val selectedPackage = packages[selectedPlan]
    val annualPerMonth = PricingFormatter.perUnitPriceLabel(annualPackage, 12)
    val weeklyPerMonth = PricingFormatter.weeklyPerMonthLabel(weeklyPackage)
    val savingPercent = remember(annualPackage, monthlyPackage, weeklyPackage) {
        yearlySaving(annualPackage, weeklyPackage, monthlyPackage)
    }
    val selectedPriceLabel = PricingFormatter.priceLabel(selectedPackage, " a ${selectedPlan.periodLabel}")
    val trial = trialLabel(selectedPackage)

    // ── Entrance animations ──
    val enterAlpha = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    val enterSlide = remember { Animatable(if (motion.reduceMotion) 0f else 40f) }
    LaunchedEffect(Unit) {
        if (!motion.reduceMotion) {
            launch { enterAlpha.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
            launch { enterSlide.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 200f)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        // Background constellation
        EngravedSky(
            plate = plate,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.25f,
        )

        // Ambient glow orbs behind the content
        AmbientGlowOrbs(palette.isDark)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // ── Close button ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (palette.isDark) Color.White.copy(alpha = 0.08f)
                            else Color.Black.copy(alpha = 0.05f)
                        )
                        .pressable(
                            enabled = !isProcessing,
                            haptic = HapticFeedbackType.Light,
                            onClick = dismissWithTracking,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.inkSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // ── Scrollable content ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .graphicsLayer {
                        alpha = enterAlpha.value
                        translationY = enterSlide.value
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // ── Orrery hero ──
                PaywallOrrery(heightDp = 170f)

                // ── Headline ──
                Spacer(modifier = Modifier.height(4.dp))
                IosPillBadge(text = "ORBITARA PRO")
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = pitch.headline,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = c.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = pitch.sub,
                    style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )

                Spacer(modifier = Modifier.height(28.dp))

                // ── Plan cards ── all three, iOS glass style
                ProPlan.entries.forEachIndexed { index, plan ->
                    val pkg = packages[plan]
                    IosPlanCard(
                        plan = plan,
                        price = pkg?.product?.price?.formatted,
                        detail = when (plan) {
                            ProPlan.Annual -> annualPerMonth?.let { "$it/month" } ?: "Billed yearly"
                            ProPlan.Monthly -> "Billed monthly"
                            ProPlan.Weekly -> weeklyPerMonth?.let { "≈ $it/month" } ?: "Billed weekly"
                        },
                        saving = if (plan == ProPlan.Annual) savingPercent?.let { "Save $it%" } else null,
                        isBestValue = plan == ProPlan.Annual,
                        isSelected = selectedPlan == plan,
                        enabled = !isProcessing,
                        isDark = palette.isDark,
                        entranceDelay = index * 80,
                        onClick = {
                            selectedPlan = plan
                            localError = null
                        },
                    )
                    if (index < ProPlan.entries.size - 1) {
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                // ── Features list ──
                IosFeatureSection(isDark = palette.isDark)

                Spacer(modifier = Modifier.height(28.dp))

                // ── Comparison table ──
                FreeVsPro()

                Spacer(modifier = Modifier.height(24.dp))
            }

            // ── Fixed frosted footer ──
            IosPaywallFooter(
                priceLabel = when {
                    selectedPriceLabel == null ->
                        if (offeringsLoaded) "Prices couldn't load." else "Getting prices…"
                    trial != null -> "$trial, then $selectedPriceLabel"
                    else -> selectedPriceLabel
                },
                ctaText = if (trial != null) "Start free trial" else "Continue with ${selectedPlan.title}",
                isProcessing = isProcessing,
                errorMessage = localError,
                isDark = palette.isDark,
                onCtaClick = {
                    localError = null
                    AnalyticsManager.logPaywallCtaTapped(
                        surface = AnalyticsManager.PaywallSurface.Subscription,
                        plan = selectedPlan.productId,
                        packageAvailable = selectedPackage != null,
                    )
                    if (selectedPackage == null) {
                        localError = if (offeringsLoaded) {
                            "Prices are unavailable right now. Check connection and retry."
                        } else {
                            "Connecting to the store. Please try again in a moment."
                        }
                        billing?.refreshOfferings()
                    } else {
                        haptic.play(HapticFeedbackType.Medium)
                        billing?.purchaseSubscription(selectedPackage)
                    }
                },
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  iOS-style plan card
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun IosPlanCard(
    plan: ProPlan,
    price: String?,
    detail: String,
    saving: String?,
    isBestValue: Boolean,
    isSelected: Boolean,
    enabled: Boolean,
    isDark: Boolean,
    entranceDelay: Int,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current

    // Entrance animation per card
    val appear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!motion.reduceMotion) {
            kotlinx.coroutines.delay(entranceDelay.toLong() + 200L)
            appear.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 280f))
        }
    }

    val borderColor by animateColorAsState(
        if (isSelected) c.gold else if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
        tween(280),
        label = "planBorder",
    )
    val fillColor by animateColorAsState(
        if (isSelected) {
            c.gold.copy(alpha = if (isDark) 0.12f else 0.06f)
        } else {
            if (isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.85f)
        },
        tween(280),
        label = "planFill",
    )
    val scale by animateFloatAsState(
        if (isSelected) 1.02f else 1f,
        spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "planScale",
    )

    val shape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 24f
                scaleX = scale
                scaleY = scale
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .clip(shape)
                .background(fillColor)
                .border(
                    if (isSelected) 1.6.dp else 0.8.dp,
                    borderColor,
                    shape,
                )
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .semantics(mergeDescendants = true) { selected = isSelected },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Radio circle — Canvas-drawn, no Material icon
            Canvas(modifier = Modifier.size(24.dp)) {
                val r = size.minDimension / 2f
                val centre = center
                // Outer ring
                drawCircle(
                    color = if (isSelected) c.gold else c.inkMuted.copy(alpha = 0.35f),
                    radius = r - 1.dp.toPx(),
                    center = centre,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                // Fill when selected
                if (isSelected) {
                    drawCircle(
                        color = c.gold,
                        radius = r - 1.dp.toPx(),
                        center = centre,
                    )
                    // Inner dot
                    drawCircle(
                        color = if (isDark) Color.Black else Color.White,
                        radius = 3.5.dp.toPx(),
                        center = centre,
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = plan.title,
                        style = TodayBody.copy(
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = c.ink,
                        maxLines = 1,
                    )
                    if (saving != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = saving,
                            style = TextStyle(
                                fontFamily = OrbitaraSansFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.2.sp,
                            ),
                            color = if (isDark) Color(0xFF0D0D0D) else Color.White,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.gold)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 17.sp),
                    color = c.inkMuted,
                    maxLines = 1,
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                if (price != null) {
                    Text(
                        text = price,
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            lineHeight = 24.sp,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = if (isSelected) c.gold else c.ink,
                        maxLines = 1,
                    )
                } else {
                    // Shimmer placeholder while loading
                    Box(
                        modifier = Modifier
                            .width(60.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.inkMuted.copy(alpha = 0.15f)),
                    )
                }
            }
        }

        // "Popular" ribbon for Annual
        if (isBestValue) {
            Text(
                text = "POPULAR",
                style = OrbitaraEyebrow.copy(
                    fontSize = 9.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (isDark) Color(0xFF0D0D0D) else Color.White,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp)
                    .graphicsLayer { translationY = -9.dp.toPx() }
                    .clip(RoundedCornerShape(50))
                    .background(c.gold)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  iOS-style pill badge
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun IosPillBadge(text: String) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(c.gold.copy(alpha = if (c.isDark) 0.12f else 0.08f))
            .border(0.8.dp, c.gold.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = OrbitaraGlyphs.Orbit,
            contentDescription = null,
            tint = c.gold,
            modifier = Modifier.size(13.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            style = OrbitaraEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.5.sp),
            color = c.gold,
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  iOS-style features section — Canvas-drawn celestial marks, no emoji
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Each feature is paired with a [CelestialMark] that draws a small piece of celestial
 * geometry inside a 32 dp gold medallion. No Unicode, no Material icon.
 */
private enum class CelestialMark {
    /** A ring with two bodies on it — "ask the orbiting chart". */
    Orbit,
    /** Concentric arcs opening upward — "deep, layered reading". */
    DeepArc,
    /** A twelve-spoked wheel — "all twelve houses". */
    Wheel,
    /** A half-filled circle — "today, light and shadow". */
    HalfMoon,
    /** Two overlapping rings — "two people, connected". */
    Union,
    /** A hand with radiating lines — "palm, touch, body". */
    Radiate,
    /** Three concentric rings, fading — "sound, waves, sanctuary". */
    Ripple,
}

private val IOS_PRO_FEATURES = listOf(
    CelestialMark.Orbit to "Ask anything, as often as you like",
    CelestialMark.DeepArc to "Deep Reading — longer, more careful answers",
    CelestialMark.Wheel to "Your whole birth chart, all twelve houses",
    CelestialMark.HalfMoon to "Today's full reading, career & money guides",
    CelestialMark.Union to "Love and intimacy questions",
    CelestialMark.Radiate to "Palm reading, numerology & three-card tarot",
    CelestialMark.Ripple to "Every tone in the sound sanctuary",
)

/** A 32 dp gold medallion with a Canvas-drawn celestial mark inside. */
@Composable
private fun CelestialMedallion(mark: CelestialMark, gold: Color, isDark: Boolean) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(gold.copy(alpha = if (isDark) 0.10f else 0.07f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val stroke = 1.2.dp.toPx()
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f

            when (mark) {
                CelestialMark.Orbit -> {
                    drawCircle(gold, r * 0.85f, center, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawCircle(gold, 1.8.dp.toPx(), Offset(cx + r * 0.55f, cy - r * 0.55f))
                    drawCircle(gold, 1.1.dp.toPx(), center)
                }
                CelestialMark.DeepArc -> {
                    for (i in 0..2) {
                        val arcR = r * (0.45f + i * 0.22f)
                        val alpha = 1f - i * 0.25f
                        drawArc(
                            color = gold.copy(alpha = alpha),
                            startAngle = 200f, sweepAngle = 140f, useCenter = false,
                            topLeft = Offset(cx - arcR, cy - arcR),
                            size = Size(arcR * 2, arcR * 2),
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                CelestialMark.Wheel -> {
                    drawCircle(gold, r * 0.85f, center, style = Stroke(stroke))
                    drawCircle(gold, r * 0.30f, center, style = Stroke(stroke * 0.7f))
                    for (i in 0 until 12) {
                        val ang = Math.toRadians(i * 30.0)
                        drawLine(
                            gold.copy(alpha = 0.6f),
                            Offset(cx + r * 0.30f * kotlin.math.cos(ang).toFloat(), cy + r * 0.30f * kotlin.math.sin(ang).toFloat()),
                            Offset(cx + r * 0.85f * kotlin.math.cos(ang).toFloat(), cy + r * 0.85f * kotlin.math.sin(ang).toFloat()),
                            strokeWidth = stroke * 0.55f,
                        )
                    }
                }
                CelestialMark.HalfMoon -> {
                    drawCircle(gold, r * 0.78f, center, style = Stroke(stroke))
                    drawArc(
                        color = gold, startAngle = 90f, sweepAngle = 180f, useCenter = true,
                        topLeft = Offset(cx - r * 0.78f, cy - r * 0.78f),
                        size = Size(r * 1.56f, r * 1.56f),
                    )
                }
                CelestialMark.Union -> {
                    val offset = r * 0.28f
                    drawCircle(gold, r * 0.55f, Offset(cx - offset, cy), style = Stroke(stroke, cap = StrokeCap.Round))
                    drawCircle(gold, r * 0.55f, Offset(cx + offset, cy), style = Stroke(stroke, cap = StrokeCap.Round))
                }
                CelestialMark.Radiate -> {
                    drawCircle(gold, r * 0.25f, center)
                    for (i in 0 until 8) {
                        val ang = Math.toRadians(i * 45.0)
                        drawLine(
                            gold.copy(alpha = 0.7f),
                            Offset(cx + r * 0.42f * kotlin.math.cos(ang).toFloat(), cy + r * 0.42f * kotlin.math.sin(ang).toFloat()),
                            Offset(cx + r * 0.82f * kotlin.math.cos(ang).toFloat(), cy + r * 0.82f * kotlin.math.sin(ang).toFloat()),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                }
                CelestialMark.Ripple -> {
                    for (i in 0..2) {
                        val ringR = r * (0.30f + i * 0.25f)
                        val alpha = 0.9f - i * 0.25f
                        drawCircle(gold.copy(alpha = alpha), ringR, center, style = Stroke(stroke * 0.9f))
                    }
                    drawCircle(gold, 1.2.dp.toPx(), center)
                }
            }
        }
    }
}

/** A small Canvas-drawn gold tick — a hairline arc, not a Material checkmark. */
@Composable
private fun CelestialTick(gold: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(14.dp)) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(
            path,
            color = gold.copy(alpha = 0.75f),
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun IosFeatureSection(isDark: Boolean) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(16.dp)
    val motion = LocalMotionPreferences.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isDark) Color.White.copy(alpha = 0.04f)
                else Color.White.copy(alpha = 0.85f)
            )
            .border(
                0.8.dp,
                if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f),
                shape,
            )
            .padding(16.dp),
    ) {
        Text(
            text = "Everything in Pro",
            style = TodayBody.copy(
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = c.ink,
        )
        Spacer(modifier = Modifier.height(12.dp))

        IOS_PRO_FEATURES.forEachIndexed { i, (mark, label) ->
            if (i > 0) {
                Spacer(modifier = Modifier.height(10.dp))
            }
            val appear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
            LaunchedEffect(Unit) {
                if (!motion.reduceMotion) {
                    kotlinx.coroutines.delay(400L + i * 60L)
                    appear.animateTo(1f, tween(400, easing = FastOutSlowInEasing))
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = appear.value
                        translationX = (1f - appear.value) * 12f
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CelestialMedallion(mark = mark, gold = c.gold, isDark = isDark)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = label,
                    style = TodayBody.copy(fontSize = 14.sp, lineHeight = 19.sp),
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
                CelestialTick(gold = c.gold)
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  Ambient glow orbs
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun AmbientGlowOrbs(isDark: Boolean) {
    val motion = LocalMotionPreferences.current
    val transition = if (!motion.reduceMotion) {
        rememberInfiniteTransition(label = "glowOrbs")
    } else null

    val drift = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Reverse),
        label = "orbDrift",
    )?.value ?: 0.5f

    val goldAlpha = if (isDark) 0.06f else 0.04f
    val purpleAlpha = if (isDark) 0.04f else 0.03f

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .size(260.dp)
                .graphicsLayer {
                    translationX = -40f + drift * 30f
                    translationY = 180f + drift * 20f
                }
                .blur(120.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFFC8A96E).copy(alpha = goldAlpha),
                            Color.Transparent,
                        )
                    ),
                    CircleShape,
                )
        )
        Box(
            modifier = Modifier
                .size(200.dp)
                .align(Alignment.TopEnd)
                .graphicsLayer {
                    translationX = 60f - drift * 20f
                    translationY = 100f - drift * 15f
                }
                .blur(100.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(0xFF8A8098).copy(alpha = purpleAlpha),
                            Color.Transparent,
                        )
                    ),
                    CircleShape,
                )
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  iOS-style frosted footer
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun IosPaywallFooter(
    priceLabel: String,
    ctaText: String,
    isProcessing: Boolean,
    errorMessage: String?,
    isDark: Boolean,
    onCtaClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isDark) Color(0xCC09090D) else Color(0xDDF8F5EE)
            )
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Error
        errorMessage?.let { err ->
            Text(
                text = err,
                style = TodayCaption,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        // Price
        Text(
            text = priceLabel,
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                letterSpacing = (-0.2).sp,
            ),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        // CTA button with animated gradient
        IosGradientCtaButton(
            text = ctaText,
            loading = isProcessing,
            isDark = isDark,
            onClick = onCtaClick,
        )

        Spacer(modifier = Modifier.height(14.dp))
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  iOS gradient CTA button
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
private fun IosGradientCtaButton(
    text: String,
    loading: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current

    // Animated shimmer sweep across the button
    val sweep = if (motion.reduceMotion || loading) {
        remember { mutableFloatStateOf(-1f) }
    } else {
        rememberInfiniteTransition(label = "iosCtaSweep").animateFloat(
            initialValue = -0.5f,
            targetValue = 2.0f,
            animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
            label = "iosCtaSweepX",
        )
    }

    val buttonGradient = if (isDark) {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFC8A96E),
                Color(0xFFE5C07B),
                Color(0xFFC8A96E),
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                Color(0xFF1C1917),
                Color(0xFF2E2A26),
                Color(0xFF1C1917),
            )
        )
    }

    val textColor = if (isDark) Color(0xFF0D0D0D) else Color(0xFFF5EFE6)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .pressable(enabled = !loading, haptic = null, onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(buttonGradient)
            .drawWithContent {
                drawContent()
                val x = sweep.value
                if (x in -0.4f..1.4f) {
                    val w = size.width
                    val sheenColor = if (isDark) Color.White.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.12f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color.Transparent, sheenColor, Color.Transparent),
                            startX = w * x - 80f,
                            endX = w * x + 80f,
                        ),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = textColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    letterSpacing = 0.2.sp,
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
//  Free vs Pro (rewritten for iOS style)
// ═══════════════════════════════════════════════════════════════════════════════

/** Free vs Pro, as typography and hairlines. Rows come from [PAYWALL_COMPARISON_FEATURES]. */
@Composable
private fun FreeVsPro() {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        TodayEyebrow("Free and Pro")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "What Pro opens",
            style = TextStyle(
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 26.sp,
                lineHeight = 32.sp,
            ),
            color = c.ink,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "FREE",
                style = OrbitaraEyebrow,
                color = c.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(72.dp),
            )
            Text(
                text = "PRO",
                style = OrbitaraEyebrow,
                color = c.gold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(80.dp),
            )
        }
        PAYWALL_COMPARISON_FEATURES.forEach { feature ->
            TodayHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = feature.title,
                        style = TodayBody.copy(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium),
                        color = c.ink,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = feature.description,
                        style = TodayCaption.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                        color = c.inkMuted,
                    )
                }
                Text(
                    text = if (feature.isFreeSupported) feature.freeTier else "—",
                    style = TodayCaption.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = if (feature.isFreeSupported) c.inkSecondary else c.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(72.dp),
                )
                Text(
                    text = feature.proTier,
                    style = TodayCaption.copy(fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = c.gold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(80.dp),
                )
            }
        }
        TodayHairline()
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Unlimited questions follow a fair-use limit of " +
                "${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} a day. " +
                "Your natal chart PDF, compatibility reports and Your 2027 are bought separately.",
            style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 17.sp),
            color = c.inkMuted,
        )
    }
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
            sub = "Whatever is on your mind, Pro answers it. And the question after that.",
        )
        is PaywallContext.FeatureGate -> featurePitch(context.feature, reader)
        is PaywallContext.StreakRisk ->
            if (context.streakDays > 0) {
                ProPitch(
                    headline = "Keep your ${context.streakDays}-day streak.",
                    sub = "With Pro, bringing a broken streak back is always free.",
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
            sub = "Pro opens all of it: every planet and all twelve houses, every question you want to ask, and Deep Reading when you want more.",
        )
        else -> genericPitch(name)
    }
}

private fun genericPitch(name: String?): ProPitch = ProPitch(
    headline = if (name != null) "$name, there's more in your chart." else "There's more in your chart.",
    sub = "Ask as much as you like, read all twelve houses, and go deeper whenever you want.",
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
private fun yearlySaving(yearly: Package?, weekly: Package?, monthly: Package?): Int? {
    val y = yearly?.product?.price ?: return null
    val w = weekly?.product?.price
    if (w != null) {
        percentSaved(y.amountMicros, w.amountMicros * 52, y.currencyCode == w.currencyCode)?.let { return it }
    }
    val m = monthly?.product?.price ?: return null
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
private fun trialLabel(pkg: Package?): String? {
    val product = pkg?.product ?: return null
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
