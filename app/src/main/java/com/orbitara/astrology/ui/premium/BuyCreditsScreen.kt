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

private val Headline = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.4).sp)
private val Count = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 44.sp, lineHeight = 46.sp, fontWeight = FontWeight.Light, fontFeatureSettings = "lnum, tnum")
private val RowTitle = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
private val RowDetail = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 18.sp)
private val Price = TextStyle(fontFamily = OrbitaraDisplaySansFamily, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.2).sp, fontFeatureSettings = "tnum")
private val Fine = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 12.5.sp, lineHeight = 18.sp)

/**
 * The question-buying page: one-time packs for people who want more than the free tier but
 * will not take a subscription.
 *
 * ## Shape
 *
 * Set like a page, not a form: a serif headline on the flat canvas, the balance as one quiet
 * line, the packs as a ruled table with the count set large in the serif, and one pinned
 * button that states exactly what the tap buys and what it costs. No glow behind the headline,
 * no boxed cards, no badge: "best value" is written into the row. Tapping a row selects it; only the button starts checkout. The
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
    val page = OrbitaraTheme.colors.canvas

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
                    .padding(horizontal = 24.dp),
            ) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Keep the conversation going",
                    style = Headline,
                    color = c.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (balance == 1) "You have 1 question left." else "You have $balance questions left.",
                    style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 20.sp, lineHeight = 26.sp),
                    color = c.inkSecondary,
                )

                Spacer(Modifier.height(30.dp))
                com.orbitara.astrology.ui.home.today.TodayHairline()
                Column {
                    packs.forEach { pack ->
                        val pkg = creditPackages[pack.productId]
                        PackRow(
                            pack = pack,
                            pkg = pkg,
                            isSelected = pack.productId == selectedPackId,
                            isBestValue = pack.productId == bestValueId,
                            enabled = !processing,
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
                        text = "Couldn't load prices. Tap to try again.",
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
                    Spacer(Modifier.height(28.dp))
                    ProCrossSell(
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
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 10.dp),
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
                        .clip(CircleShape)
                        .background(c.primaryFill)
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
                        CircularProgressIndicator(color = c.primaryInk, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    } else {
                        Text(
                            text = label,
                            style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                            color = c.primaryInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Charged once. Added to your balance as soon as the payment is confirmed.",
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

/** The pack with the lowest store price per question, when every price is in one currency. */
private fun bestValuePack(packs: List<CreditPack>, prices: Map<String, StoreProduct>): String? {
    val priced = packs.mapNotNull { pack ->
        val p = prices[pack.productId]?.price ?: return@mapNotNull null
        if (p.amountMicros <= 0 || pack.questions <= 0) null else Triple(pack.productId, p.currencyCode, p.amountMicros.toDouble() / pack.questions)
    }
    if (priced.size < 2 || priced.map { it.second }.distinct().size != 1) return null
    return priced.minByOrNull { it.third }?.first
}

/**
 * One line of the table: the count large in the serif, what each question costs beneath it,
 * the store's price on the right. Selected: the count turns gold and a check sits by the price.
 */
@Composable
private fun PackRow(
    pack: CreditPack,
    pkg: StoreProduct?,
    isSelected: Boolean,
    isBestValue: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val countColor by animateColorAsState(if (isSelected) c.gold else c.ink, tween(200), label = "packCount")
    val check by animateFloatAsState(if (isSelected) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "packCheck")
    val each = PricingFormatter.perUnitPriceLabel(pkg, pack.questions)
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .pressable(enabled = enabled, haptic = null, role = Role.RadioButton, onClick = onClick)
                .semantics(mergeDescendants = true) { selected = isSelected }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${pack.questions}",
                style = Count,
                color = countColor,
                modifier = Modifier.width(72.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "questions", style = RowTitle, color = c.ink)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = each?.let { "$it a question" } ?: "One-time",
                        style = RowDetail,
                        color = c.inkMuted,
                    )
                    if (isBestValue) {
                        Text(
                            text = "  best value",
                            style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 15.sp, lineHeight = 18.sp),
                            color = c.gold,
                        )
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            if (check > 0f) {
                Icon(
                    OrbitaraIcons.Check,
                    contentDescription = null,
                    tint = c.gold,
                    modifier = Modifier.size(18.dp).graphicsLayer { alpha = check; scaleX = 0.7f + 0.3f * check; scaleY = 0.7f + 0.3f * check },
                )
                Spacer(Modifier.width(10.dp))
            }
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
        com.orbitara.astrology.ui.home.today.TodayHairline()
    }
}

/** For someone asking most days, the subscription is the better buy; one plain line says so. */
@Composable
private fun ProCrossSell(enabled: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pressable(enabled = enabled, haptic = HapticFeedbackType.Light, onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Asking most days?",
                style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Medium),
                color = c.ink,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Pro gives you up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} a day, nothing to count.",
                style = RowDetail.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = c.inkSecondary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(text = "See Pro", style = RowTitle.copy(fontSize = 15.sp), color = c.gold)
        Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(16.dp))
    }
}
