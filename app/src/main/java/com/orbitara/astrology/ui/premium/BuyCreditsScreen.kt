package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.orbitara.astrology.data.CreditCatalog
import com.orbitara.astrology.data.CreditPack
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraDisplaySansFamily
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.revenuecat.purchases.models.StoreProduct

private val Headline = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 32.sp, lineHeight = 37.sp, fontWeight = FontWeight.SemiBold)
private val Sub = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 15.5.sp, lineHeight = 22.sp)
private val RowTitle = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
private val RowDetail = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 18.sp)
private val Price = TextStyle(fontFamily = OrbitaraDisplaySansFamily, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, fontFeatureSettings = "tnum")
private val Fine = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 12.5.sp, lineHeight = 18.sp)

/**
 * The question-buying page: one-time packs for people who want more than the free tier but
 * will not take a subscription.
 *
 * ## Shape
 *
 * Built on the same system as the Pro paywall so the two read as one product: a short
 * headline, the packs as full-width rows, and one pinned button that states exactly what the
 * tap buys and what it costs. Tapping a row selects it; only the button starts checkout. The
 * old screen started Google Play's purchase sheet from the row itself, which made a mis-tap
 * on a price list into a checkout.
 *
 * ## Honesty
 *
 * Every price is the store's own string for that pack. The per-question figure is computed
 * from the store's micros. "Best value" goes to whichever pack the store prices lowest per
 * question — computed, never a hardcoded "popular" label — and is hidden until prices load.
 *
 * ## Why it argues for Pro
 *
 * Packs are worse value per question than Pro at any realistic usage, so the screen says so
 * and offers the switch. Selling a pack to someone the subscription would serve better is
 * how refund rates go up.
 */
@Composable
fun BuyCreditsScreen(onDismiss: () -> Unit, onSeePro: () -> Unit = {}) {
    val billing = SubscriptionManager.billingManager
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val dark = OrbitaraTheme.colors.isDark
    val page = if (dark) Color(0xFF0B0B10) else Color(0xFFF6F3EE)
    val surface = if (dark) Color(0xFF16161D) else Color.White

    val creditPackages by billing?.creditPackages?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val offeringsLoaded by billing?.offeringsLoaded?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }

    val purchaseResult = purchaseState.result
    val isThisSurface = purchaseState.surface == AnalyticsManager.PaywallSurface.CreditPack
    val processing = purchaseResult is PurchaseResult.InProgress

    val packs = CreditCatalog.packs
    val bestValueId = remember(creditPackages) { bestValuePack(packs, creditPackages) }
    var selectedPackId by rememberSaveable {
        mutableStateOf((packs.firstOrNull { it.isPopular } ?: packs.firstOrNull())?.productId.orEmpty())
    }
    var unlocked by remember { mutableStateOf<UnlockedProduct.Credits?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        billing?.consumePurchaseResult()
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    LaunchedEffect(purchaseResult) {
        val result = purchaseResult
        if (!isThisSurface) return@LaunchedEffect
        when (result) {
            is PurchaseResult.Success -> {
                billing?.consumePurchaseResult()
                AnalyticsManager.logUnlockConfirmed(surface = AnalyticsManager.PaywallSurface.CreditPack, plan = selectedPackId)
                unlocked = UnlockedProduct.Credits(
                    granted = result.creditsGranted,
                    balance = SubscriptionManager.questionsRemaining.intValue,
                    deliveryPending = result.deliveryPending,
                )
            }
            is PurchaseResult.Error -> {
                error = result.message
                billing?.consumePurchaseResult()
            }
            else -> Unit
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
    BackHandler(enabled = !processing && unlocked == null, onBack = dismissWithTracking)

    val selectedPack = packs.firstOrNull { it.productId == selectedPackId }
    val selectedPkg = selectedPack?.let { creditPackages[it.productId] }
    val balance = SubscriptionManager.questionsRemaining.intValue

    Box(modifier = Modifier.fillMaxSize().background(page)) {
        // One soft light behind the headline, as on the Pro paywall.
        Canvas(modifier = Modifier.fillMaxWidth().height(360.dp).align(Alignment.TopCenter)) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(c.gold.copy(alpha = if (dark) 0.13f else 0.10f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 0.2f),
                    radius = size.width * 0.8f,
                ),
                radius = size.width * 0.8f,
                center = Offset(size.width / 2f, size.height * 0.2f),
            )
        }

        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .pressable(enabled = !processing, haptic = HapticFeedbackType.Light, onClick = dismissWithTracking)
                        .semantics { contentDescription = "Back" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(OrbitaraIcons.ChevronLeft, contentDescription = null, tint = c.ink, modifier = Modifier.size(22.dp))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "QUESTIONS",
                    style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 11.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold),
                    color = c.gold,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Keep the conversation going",
                    style = Headline,
                    color = c.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "One-time packs, no subscription. Every question is answered against your own chart, and they never expire.",
                    style = Sub,
                    color = c.inkSecondary,
                )
                Spacer(Modifier.height(14.dp))
                BalancePill(balance = balance)

                Spacer(Modifier.height(24.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    packs.forEach { pack ->
                        val pkg = creditPackages[pack.productId]
                        PackRow(
                            pack = pack,
                            pkg = pkg,
                            isSelected = pack.productId == selectedPackId,
                            isBestValue = pack.productId == bestValueId,
                            enabled = !processing,
                            surface = surface,
                            onClick = {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedPackId = pack.productId
                                error = null
                            },
                        )
                    }
                }
                if (offeringsLoaded && creditPackages.isEmpty()) {
                    Text(
                        text = "Couldn't reach Google Play. Tap to try again.",
                        style = RowDetail.copy(fontWeight = FontWeight.Medium),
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

                if (!SubscriptionManager.isPremiumUser.value) {
                    Spacer(Modifier.height(20.dp))
                    ProCrossSell(
                        surface = surface,
                        enabled = !processing,
                        onClick = {
                            AnalyticsManager.logPaywallCtaTapped(
                                surface = AnalyticsManager.PaywallSurface.CreditPack,
                                plan = "cross_sell_pro",
                                packageAvailable = true,
                            )
                            onSeePro()
                        },
                    )
                }
                Spacer(Modifier.height(24.dp))
            }

            // Pinned footer: what the tap buys, and what it costs, in the store's own price.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(page)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AnimatedVisibility(visible = error != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = error.orEmpty(),
                        style = Fine.copy(fontSize = 13.sp),
                        color = Color(0xFFE5675C),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                val price = selectedPkg?.price?.formatted
                val label = when {
                    selectedPack == null -> "Choose a pack"
                    price == null && !offeringsLoaded -> "Loading price…"
                    price == null -> "Try again"
                    else -> "Get ${selectedPack.questions} questions · $price"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(c.gold)
                        .graphicsLayer { alpha = if (price == null && !offeringsLoaded) 0.55f else 1f }
                        .pressable(enabled = !processing && selectedPack != null, haptic = null) {
                            val pack = selectedPack ?: return@pressable
                            error = null
                            AnalyticsManager.logPaywallCtaTapped(
                                surface = AnalyticsManager.PaywallSurface.CreditPack,
                                plan = pack.productId,
                                packageAvailable = selectedPkg != null,
                            )
                            if (selectedPkg == null) {
                                billing?.refreshOfferings()
                            } else {
                                haptic.play(HapticFeedbackType.Medium)
                                billing?.purchaseCredits(pack)
                            }
                        }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    if (processing && isThisSurface) {
                        CircularProgressIndicator(color = onGoldInk(), strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    } else {
                        Text(
                            text = label,
                            style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                            color = onGoldInk(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Charged once by Google Play in your local currency. Added to your balance as soon as Play confirms.",
                    style = Fine,
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        unlocked?.let { product ->
            PremiumUnlockSuccess(
                product = product,
                onPrimaryAction = {
                    com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value =
                        com.orbitara.astrology.data.DeepLinkTab.Ask
                    onDismiss()
                },
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun onGoldInk(): Color = if (rememberTodayColors().isDark) Color(0xFF15120C) else Color.White

/** The pack with the lowest store price per question, when every price is in one currency. */
private fun bestValuePack(packs: List<CreditPack>, prices: Map<String, StoreProduct>): String? {
    val priced = packs.mapNotNull { pack ->
        val p = prices[pack.productId]?.price ?: return@mapNotNull null
        if (p.amountMicros <= 0 || pack.questions <= 0) null else Triple(pack.productId, p.currencyCode, p.amountMicros.toDouble() / pack.questions)
    }
    if (priced.size < 2 || priced.map { it.second }.distinct().size != 1) return null
    return priced.minByOrNull { it.third }?.first
}

@Composable
private fun BalancePill(balance: Int) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(c.ink.copy(alpha = if (c.isDark) 0.08f else 0.05f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(OrbitaraIcons.Message, contentDescription = null, tint = c.gold, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = if (balance == 1) "You have 1 question" else "You have $balance questions",
            style = RowDetail.copy(fontWeight = FontWeight.Medium),
            color = c.inkSecondary,
        )
    }
}

@Composable
private fun PackRow(
    pack: CreditPack,
    pkg: StoreProduct?,
    isSelected: Boolean,
    isBestValue: Boolean,
    enabled: Boolean,
    surface: Color,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(18.dp)
    val border by animateColorAsState(if (isSelected) c.gold else c.hairline, tween(200), label = "packBorder")
    val wash by animateColorAsState(
        if (isSelected) c.gold.copy(alpha = if (c.isDark) 0.09f else 0.06f) else Color.Transparent,
        tween(200), label = "packWash",
    )
    val each = PricingFormatter.perUnitPriceLabel(pkg, pack.questions)
    Box(modifier = Modifier.fillMaxWidth().padding(top = if (isBestValue) 10.dp else 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clip(shape)
                .background(surface)
                .background(wash)
                .border(if (isSelected) 2.dp else 0.8.dp, border, shape)
                .pressable(enabled = enabled, haptic = null, role = Role.RadioButton, onClick = onClick)
                .semantics(mergeDescendants = true) { selected = isSelected }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Radio(selected = isSelected)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "${pack.questions} questions", style = RowTitle, color = c.ink)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = each?.let { "$it a question" } ?: "One-time",
                    style = RowDetail,
                    color = if (isSelected) c.inkSecondary else c.inkMuted,
                )
            }
            Spacer(Modifier.width(10.dp))
            val price = pkg?.price?.formatted
            if (price != null) {
                Text(text = price, style = Price, color = c.ink, maxLines = 1)
            } else {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(c.hairline),
                )
            }
        }
        if (isBestValue) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-16).dp, y = (-10).dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.gold)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "BEST VALUE",
                    style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp),
                    color = onGoldInk(),
                )
            }
        }
    }
}

@Composable
private fun Radio(selected: Boolean) {
    val c = rememberTodayColors()
    val fill by animateFloatAsState(if (selected) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "packRadio")
    val ink = onGoldInk()
    Canvas(modifier = Modifier.size(24.dp)) {
        val r = size.minDimension / 2f
        drawCircle(c.inkMuted.copy(alpha = 0.6f * (1f - fill)), radius = r - 0.75.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        if (fill > 0f) {
            drawCircle(c.gold, radius = r * fill)
            val u = size.minDimension / 24f
            val check = Path().apply { moveTo(7.2f * u, 12.4f * u); lineTo(10.4f * u, 15.6f * u); lineTo(16.8f * u, 8.8f * u) }
            drawPath(check, ink.copy(alpha = fill), style = Stroke(width = 2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun ProCrossSell(surface: Color, enabled: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surface)
            .border(0.8.dp, c.hairline, shape)
            .pressable(enabled = enabled, haptic = HapticFeedbackType.Light, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(c.gold.copy(alpha = if (c.isDark) 0.14f else 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(OrbitaraIcons.Infinity, contentDescription = null, tint = c.gold, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "Asking most days? Try Pro", style = RowTitle.copy(fontSize = 15.5.sp), color = c.ink)
            Text(
                text = "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day with no balance to watch.",
                style = RowDetail,
                color = c.inkSecondary,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(17.dp))
    }
}
