package com.orbitara.astrology.ui.premium

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.CreditCatalog
import com.orbitara.astrology.data.CreditPack
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.ask.OrbitMark
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * The question-buying page: one-time packs for people who want more than the free tier allows
 * but will not take a subscription.
 *
 * Clean iOS-themed design with gold Orbitara accents. No cheap icons. Prices from RevenueCat.
 * "POPULAR" on the 20-question pack, "BEST VALUE" on the 40-question pack.
 */
@Composable
fun BuyCreditsScreen(onDismiss: () -> Unit, onSeePro: () -> Unit = {}) {
    val billing = SubscriptionManager.billingManager
    val haptic = rememberHapticFeedback()
    val isDark = OrbitaraTheme.colors.isDark
    val motion = LocalMotionPreferences.current
    val palette = OrbitaraTheme.colors

    // Theme-adaptive Orbitara palette (gold, not blue)
    val canvas = palette.canvas
    val ink = palette.textPrimary
    val inkSecondary = palette.textSecondary
    val inkMuted = palette.textMuted
    val gold = palette.accentGold
    val goldSoft = gold.copy(alpha = if (isDark) 0.14f else 0.08f)
    val hairline = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
    val cardBg = if (isDark) Color.White.copy(alpha = 0.04f) else Color.White.copy(alpha = 0.85f)
    val cardSelectedBg = gold.copy(alpha = if (isDark) 0.10f else 0.06f)

    val creditPackages by billing?.creditPackages?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    // Pro price for the cross-sell card
    val annualPackage by billing?.yearlyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val proPrice = annualPackage?.product?.price?.formatted

    val purchaseResult = purchaseState.result
    val purchaseSurface = purchaseState.surface
    val processing = purchaseResult is PurchaseResult.InProgress

    val packs = CreditCatalog.packs

    var selectedPackId by remember {
        mutableStateOf((packs.firstOrNull { it.isPopular } ?: packs.firstOrNull())?.productId.orEmpty())
    }

    var unlocked by remember { mutableStateOf<UnlockedProduct.Credits?>(null) }

    // Entrance animation
    val enterAlpha = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
        if (!motion.reduceMotion) {
            enterAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        }
    }

    LaunchedEffect(purchaseResult) {
        val result = purchaseResult
        if (result is PurchaseResult.Success &&
            purchaseSurface == AnalyticsManager.PaywallSurface.CreditPack
        ) {
            billing?.consumePurchaseResult()
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.CreditPack,
                plan = selectedPackId,
            )
            unlocked = UnlockedProduct.Credits(
                granted = result.creditsGranted,
                balance = SubscriptionManager.questionsRemaining.intValue,
                deliveryPending = result.deliveryPending,
            )
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        AnalyticsManager.logPaywallDismissed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            selectedPlan = selectedPackId,
            secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1000L,
        )
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .graphicsLayer { alpha = enterAlpha.value }
        ) {
            // ── Top bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
                        .iosPressable(hapticType = HapticFeedbackType.Light) { dismissWithTracking() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = ink,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "Add Questions",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = ink,
                )
            }

            // ── Scrollable content ──
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // Headline
                Text(
                    text = "Ask as much as you like",
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 28.sp,
                        lineHeight = 34.sp,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = ink,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "One-time packs. Each question reads your personal chart.",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                    ),
                    color = inkSecondary,
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ── Pack cards ──
                packs.forEachIndexed { index, pack ->
                    val isSelected = selectedPackId == pack.productId
                    val pkg = creditPackages[pack.productId]
                    val defaultFallbackPrice = when (pack.productId) {
                        "credits_100" -> "$2.99"
                        "credits_300" -> "$6.99"
                        "credits_500" -> "$9.99"
                        "credits_1000" -> "$16.99"
                        else -> "$2.99"
                    }
                    val priceFormatted = pkg?.product?.price?.formatted?.takeIf { it.isNotBlank() && it != PricingFormatter.PRICE_PENDING } ?: defaultFallbackPrice
                    val shape = RoundedCornerShape(20.dp)
                    val isLargest = pack == packs.last()

                    // Card entrance
                    val cardAppear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
                    LaunchedEffect(Unit) {
                        if (!motion.reduceMotion) {
                            kotlinx.coroutines.delay(100L + index * 70L)
                            cardAppear.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 300f))
                        }
                    }

                    val borderColor by animateColorAsState(
                        if (isSelected) gold else hairline,
                        tween(280),
                        label = "packBorder_$index",
                    )
                    val fillColor by animateColorAsState(
                        if (isSelected) cardSelectedBg else cardBg,
                        tween(280),
                        label = "packFill_$index",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .graphicsLayer {
                                alpha = cardAppear.value
                                translationY = (1f - cardAppear.value) * 20f
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(fillColor)
                                .border(
                                    if (isSelected) 1.5.dp else 0.8.dp,
                                    borderColor,
                                    shape,
                                )
                                .semantics { role = Role.Button }
                                .iosPressable(
                                    enabled = !processing,
                                    pressedScale = 0.98f,
                                    hapticType = HapticFeedbackType.Medium,
                                ) {
                                    selectedPackId = pack.productId
                                    AnalyticsManager.logPaywallCtaTapped(
                                        surface = AnalyticsManager.PaywallSurface.CreditPack,
                                        plan = pack.productId,
                                        packageAvailable = pkg != null,
                                    )
                                    if (pkg != null) {
                                        billing?.purchaseCredits(pack)
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OrbitMark(
                                size = 20.dp,
                                spinning = processing && isSelected,
                                color = if (isSelected) gold else inkMuted,
                            )
                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${pack.questions} questions",
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        lineHeight = 22.sp,
                                        letterSpacing = (-0.2).sp,
                                    ),
                                    color = ink,
                                )
                                val fallbackEach = when (pack.productId) {
                                    "credits_100" -> "$0.75"
                                    "credits_300" -> "$0.58"
                                    "credits_500" -> "$0.50"
                                    "credits_1000" -> "$0.42"
                                    else -> "$0.75"
                                }
                                val eachLabel = PricingFormatter.perUnitPriceLabel(pkg, pack.questions) ?: "$fallbackEach per question"
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${pack.total} credits · $eachLabel",
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                    ),
                                    color = if (isSelected) gold else inkMuted,
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                if (processing && isSelected) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = gold,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(
                                        text = priceFormatted,
                                        style = TextStyle(
                                            fontFamily = OrbitaraSansFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 18.sp,
                                            letterSpacing = (-0.3).sp,
                                        ),
                                        color = if (isSelected) gold else ink,
                                    )
                                }
                            }
                        }

                        // Badges — POPULAR on the 20-question pack, BEST VALUE on the 40-question
                        if (pack.isPopular) {
                            Text(
                                text = "POPULAR",
                                style = OrbitaraEyebrow.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (isDark) Color(0xFF0D0D0D) else Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 18.dp)
                                    .graphicsLayer { translationY = -8.dp.toPx() }
                                    .clip(RoundedCornerShape(50))
                                    .background(gold)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                        if (isLargest) {
                            Text(
                                text = "BEST VALUE",
                                style = OrbitaraEyebrow.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = if (isDark) Color(0xFF0D0D0D) else Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 18.dp)
                                    .graphicsLayer { translationY = -8.dp.toPx() }
                                    .clip(RoundedCornerShape(50))
                                    .background(gold)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // ── Pro cross-sell ── gold-themed, no blue
                if (!SubscriptionManager.isPremiumUser.value) {
                    val proShape = RoundedCornerShape(20.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(proShape)
                            .background(gold.copy(alpha = if (isDark) 0.10f else 0.06f))
                            .border(0.8.dp, gold.copy(alpha = 0.35f), proShape)
                            .semantics { role = Role.Button }
                            .iosPressable(
                                enabled = !processing,
                                pressedScale = 0.98f,
                                hapticType = HapticFeedbackType.Light,
                            ) {
                                AnalyticsManager.logPaywallCtaTapped(
                                    surface = AnalyticsManager.PaywallSurface.CreditPack,
                                    plan = "cross_sell_pro",
                                    packageAvailable = true,
                                )
                                onSeePro()
                            }
                            .padding(horizontal = 18.dp, vertical = 18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OrbitMark(size = 22.dp, spinning = false, color = gold)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Get ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day",
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        letterSpacing = (-0.2).sp,
                                    ),
                                    color = ink,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Join Orbitara Pro" + if (proPrice != null) " from $proPrice/year" else "",
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp,
                                    ),
                                    color = gold,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "One-time purchase. Questions never expire.",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    ),
                    color = inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                )

                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        // Purchase Success Celebratory Dialog
        unlocked?.let { product ->
            PremiumUnlockSuccess(
                product = product,
                onPrimaryAction = onDismiss,
                onDismiss = onDismiss,
            )
        }
    }
}
