package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.layout.widthIn

import androidx.compose.ui.draw.drawBehind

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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.QuestionBalanceCheck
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
import kotlinx.coroutines.launch

private val Headline = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold)
private val Sub = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 23.sp)
private val RowTitle = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
private val RowDetail = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 18.sp)
private val Price = TextStyle(fontFamily = OrbitaraDisplaySansFamily, fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, fontFeatureSettings = "tnum")
private val Fine = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 19.sp)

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
fun BuyCreditsScreen(onDismiss: () -> Unit, onSeePro: () -> Unit = {}, isForeground: Boolean = true) {
    val billing = SubscriptionManager.billingManager
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val epoch = AccountScopedData.epoch.intValue
    val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val dark = OrbitaraTheme.colors.isDark
    val page = if (dark) Color(0xFF0B0B10) else Color(0xFFF6F3EE)

    val creditPackages by billing?.creditPackages?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val offeringsLoaded by billing?.offeringsLoaded?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }

    val purchaseResult = purchaseState.result
    val isThisSurface = purchaseState.surface == AnalyticsManager.PaywallSurface.CreditPack &&
        purchaseState.owner == owner && purchaseState.ownerEpoch == epoch
    val processing = purchaseResult is PurchaseResult.InProgress

    val packs = CreditCatalog.packs
    val bestValueId = remember(creditPackages) { bestValuePack(packs, creditPackages) }
    var selectedPackId by rememberSaveable {
        mutableStateOf((packs.firstOrNull { it.isPopular } ?: packs.firstOrNull())?.productId.orEmpty())
    }
    var unlocked by remember(owner, epoch) { mutableStateOf<UnlockedProduct.Credits?>(null) }
    var message by remember(owner, epoch) { mutableStateOf<String?>(null) }
    var balanceCheck by remember(owner, epoch) { mutableStateOf<QuestionBalanceCheck?>(null) }
    var checking by remember(owner, epoch) { mutableStateOf(false) }

    suspend fun checkBalance(showResult: Boolean = false) {
        if (owner == null || checking) return
        checking = true
        try {
            val result = billing?.checkQuestionBalance() ?: QuestionBalanceCheck.UNAVAILABLE
            if (owner != AuthManager.getCurrentUser()?.uid || epoch != AccountScopedData.epoch.intValue) return
            balanceCheck = result
            if (showResult) {
                message = if (result == QuestionBalanceCheck.READY) "Your balance is up to date." else null
            }
        } finally {
            checking = false
        }
    }

    LaunchedEffect(owner, epoch) { checkBalance() }
    LaunchedEffect(Unit) {
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    LaunchedEffect(purchaseState, owner, epoch) {
        val result = purchaseResult
        if (!isThisSurface || owner == null || epoch != AccountScopedData.epoch.intValue ||
            owner != AuthManager.getCurrentUser()?.uid
        ) return@LaunchedEffect
        when (result) {
            is PurchaseResult.Success -> {
                billing?.consumePurchaseResult()
                if (result.deliveryPending) {
                    balanceCheck = QuestionBalanceCheck.PENDING
                } else {
                    balanceCheck = QuestionBalanceCheck.READY
                    AnalyticsManager.logUnlockConfirmed(surface = AnalyticsManager.PaywallSurface.CreditPack, plan = selectedPackId)
                    unlocked = UnlockedProduct.Credits(
                        granted = result.creditsGranted,
                        balance = SubscriptionManager.questionsAvailable(),
                    )
                }
            }
            is PurchaseResult.Error -> {
                message = result.message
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
    BackHandler(enabled = isForeground && !processing && unlocked == null, onBack = dismissWithTracking)

    val selectedPack = packs.firstOrNull { it.productId == selectedPackId }
    val selectedPkg = selectedPack?.let { creditPackages[it.productId] }
    val wallet = SubscriptionManager.questionsRemaining.intValue
    val canChoosePack = owner != null && balanceCheck == QuestionBalanceCheck.READY && !checking
    val monthlyPrice = billing?.premiumProductDetails?.collectAsState(initial = null)?.value?.price?.formatted

    Box(modifier = Modifier.fillMaxSize().background(page)) {
        // Flat page: no glow behind the headline.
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
                    text = "Your questions",
                    style = Headline,
                    color = c.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(8.dp))
                if (owner == null) {
                    Text("Log in from Profile before buying questions.", style = Sub, color = c.inkSecondary)
                } else {
                    if (balanceCheck == QuestionBalanceCheck.READY) {
                        val isPro = SubscriptionManager.isPremiumUser.value
                        val pro = SubscriptionManager.confirmedProQuestions()
                        val available = if (isPro && pro == null) "Not confirmed" else SubscriptionManager.questionsAvailable().toString()
                        Text("Available now  $available", style = RowTitle, color = c.ink)
                        if (isPro) {
                            Text("Pro today  ${pro?.let { "$it left" } ?: "Not confirmed"}", style = Sub, color = c.inkSecondary)
                        }
                        Text("Bought and earned  $wallet", style = Sub, color = c.inkSecondary)
                        if (isPro) {
                            Text("Your daily Pro questions are used first. Unused Pro questions don’t roll over.", style = Sub, color = c.inkSecondary)
                        }
                        Text("Bought and earned questions don’t expire.", style = Sub, color = c.inkSecondary)
                    } else {
                        val detail = when (balanceCheck) {
                            QuestionBalanceCheck.PENDING -> "A purchase still needs confirmation. Check your balance before buying another pack."
                            QuestionBalanceCheck.UNAVAILABLE -> "We couldn’t check your saved purchases. Try again or contact support."
                            else -> "Checking your balance…"
                        }
                        Text(detail, style = Sub, color = c.inkSecondary)
                    }
                    androidx.compose.material3.TextButton(
                        onClick = { scope.launch { checkBalance(showResult = true) } },
                        enabled = !checking && !processing,
                    ) { Text("Check purchases and balance") }
                    if (balanceCheck == QuestionBalanceCheck.PENDING || balanceCheck == QuestionBalanceCheck.UNAVAILABLE) {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                val email = android.content.Intent(
                                    android.content.Intent.ACTION_SENDTO, android.net.Uri.parse("mailto:support@myorbitara.app"),
                                )
                                try { context.startActivity(email) }
                                catch (_: android.content.ActivityNotFoundException) {
                                    message = "Email us at support@myorbitara.app."
                                }
                            },
                        ) { Text("Contact support") }
                    }
                }

                if (canChoosePack) {
                    if (!SubscriptionManager.isPremiumUser.value) {
                        Spacer(Modifier.height(18.dp))
                        ProOption(
                            monthlyPrice = monthlyPrice,
                            enabled = !processing,
                            onClick = {
                                AnalyticsManager.logPaywallCtaTapped(
                                    surface = AnalyticsManager.PaywallSurface.CreditPack,
                                    plan = "cross_sell_pro",
                                    packageAvailable = monthlyPrice != null,
                                )
                                onSeePro()
                            },
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("One-time question packs", style = RowTitle, color = c.ink,
                        modifier = Modifier.semantics { heading() }.padding(bottom = 10.dp))
                    com.orbitara.astrology.ui.home.today.TodayHairline()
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
                                message = null
                            },
                        )
                        com.orbitara.astrology.ui.home.today.TodayHairline()
                    }
                    com.orbitara.astrology.ui.components.ReaderVoices(
                        topic = com.orbitara.astrology.data.ReviewTopic.QUESTIONS,
                        limit = 2,
                        modifier = Modifier.padding(top = 26.dp, bottom = 6.dp),
                    )
                    if (offeringsLoaded && creditPackages.isEmpty()) {
                        Text(
                            text = "Couldn't load prices · Try again",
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
                AnimatedVisibility(visible = message != null, enter = fadeIn(), exit = fadeOut()) {
                    Text(
                        text = message.orEmpty(),
                        style = Fine.copy(fontSize = 13.sp),
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                val price = selectedPkg?.price?.formatted
                val label = when {
                    selectedPack == null -> "Choose a pack"
                    price == null && !offeringsLoaded -> "Loading price…"
                    price == null -> "Try again"
                    else -> "${selectedPack.questions} questions for $price"
                }
                if (processing && isThisSurface) {
                    Box(Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                        com.orbitara.astrology.ui.components.ActivityIndicator(color = c.gold, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                    }
                } else if (canChoosePack) {
                    com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
                        text = label,
                        enabled = !processing && selectedPack != null && !(price == null && !offeringsLoaded),
                        modifier = Modifier.fillMaxWidth()
                            .buyGlow(CircleShape, active = !processing && selectedPack != null && price != null)
                            .semantics { contentDescription = label },
                        onClick = {
                            val pack = selectedPack ?: return@TodayPrimaryPill
                            message = null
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
                        },
                    )
                }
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
private fun PackRow(
    pack: CreditPack,
    pkg: StoreProduct?,
    isSelected: Boolean,
    isBestValue: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val ribbon by animateFloatAsState(if (isSelected) 1f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "packRibbon")
    val ink by animateColorAsState(if (isSelected) c.ink else c.inkSecondary, tween(200), label = "packInk")
    val each = PricingFormatter.perUnitPriceLabel(pkg, pack.questions)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .pressable(enabled = enabled, haptic = null, role = Role.RadioButton, onClick = onClick)
            .semantics(mergeDescendants = true) { selected = isSelected }
            .drawBehind {
                // The chosen pack: a slim gold rule at the edge, nothing boxed.
                if (ribbon > 0f) drawRect(c.gold, size = androidx.compose.ui.geometry.Size(3.dp.toPx() * ribbon, size.height))
            }
            .padding(start = 16.dp, end = 4.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${pack.questions}",
            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 32.sp, fontFeatureSettings = "lnum"),
            color = ink,
            modifier = Modifier.widthIn(min = 52.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "questions", style = RowTitle.copy(fontWeight = FontWeight.Medium), color = ink)
            val tag = listOfNotNull(
                // Only a computed saving earns a label; "Popular" was set by hand, not measured.
                if (isBestValue) "Best value" else null,
            ).firstOrNull()
            if (tag != null || each != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (tag != null) {
                        Text(text = tag, style = RowDetail.copy(fontWeight = FontWeight.SemiBold), color = c.gold)
                        if (each != null) Text(text = " · ", style = RowDetail, color = c.inkMuted)
                    }
                    if (each != null) Text(text = "$each each", style = RowDetail, color = c.inkMuted)
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        val price = pkg?.price?.formatted
        if (price != null) {
            Text(text = price, style = Price, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
}

@Composable
private fun ProOption(monthlyPrice: String?, enabled: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, c.hairline, RoundedCornerShape(14.dp))
            .padding(16.dp),
    ) {
        Text("Orbitara Pro", style = RowTitle, color = c.ink, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day, Deep Readings and your full weekly forecast.",
            style = Sub,
            color = c.inkSecondary,
        )
        if (monthlyPrice != null) {
            Spacer(Modifier.height(6.dp))
            Text("$monthlyPrice per month", style = RowDetail, color = c.inkSecondary)
        }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .pressable(enabled = enabled, haptic = HapticFeedbackType.Light, onClick = onClick)
                .semantics { role = Role.Button },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("View Pro plans", style = Sub.copy(fontWeight = FontWeight.SemiBold), color = c.gold,
                modifier = Modifier.weight(1f))
            Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(16.dp))
        }
    }
}
