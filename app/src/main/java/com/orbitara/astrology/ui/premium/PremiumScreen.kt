package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.revenuecat.purchases.models.StoreProduct

private enum class ProPlan(val productId: String, val title: String, val periodLabel: String) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week"),
}

/** Who is reading, as far as the app honestly knows. Either field may be missing. */
private data class ReaderIdentity(val firstName: String?, val sunSign: String?)

/** The headline and the line under it, chosen for why the paywall opened. */
private data class ProPitch(val headline: String, val sub: String)

/** One Pro benefit: a small icon, a title and one plain line. */
private data class ProBenefit(val icon: ImageVector, val title: String, val line: String)

/**
 * The Orbitara Pro paywall.
 *
 * Laid out like an iOS purchase sheet: "Not now" pinned at the top, a personal serif
 * headline, the benefits as one grouped card with a small icon per row, three plan cards
 * with an unmistakable selected state, and a fixed footer with one gold button and one line
 * saying exactly what will be charged.
 *
 * - The headline follows [PaywallContext]. When the caller passes none, the context set by
 *   [SubscriptionManager.showPaywall] is used, so the global overlay is personal too.
 * - Every price is the store's own string from the RevenueCat package. While offerings load
 *   no price is shown at all; nothing is guessed.
 * - The yearly saving is computed from the live prices (weekly x 52, else monthly x 12) and
 *   hidden when it cannot be computed honestly.
 * - Trial wording appears only when the option BillingManager actually buys has a free phase.
 * - Restore lives in Profile, not here.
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
    val canvas = OrbitaraTheme.colors.canvas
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
    val plate = remember(reader) { reader.sunSign?.let { SkyPlate.forSign(it) } ?: SkyPlate.ORION }
    val benefits = remember(remoteCopy) { remoteCopy?.benefits?.let(::remoteBenefits) ?: PRO_BENEFITS }

    // Prices, straight from the store.
    val selectedPackage = packages[selectedPlan]
    val savingPercent = remember(annualPackage, monthlyPackage, weeklyPackage) {
        yearlySaving(annualPackage, weeklyPackage, monthlyPackage)
    }
    val selectedPriceLabel = PricingFormatter.priceLabel(selectedPackage, "/${selectedPlan.periodLabel}")
    val trial = trialLabel(selectedPackage)

    // A calm rise on open. Collapses to instant when the reader has asked for less motion.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enter by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(motion.duration(600), easing = FastOutSlowInEasing),
        label = "pro_enter",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvas)
    ) {
        EngravedSky(
            plate = plate,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.25f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // "Not now" is always on screen, top right, the way an iOS sheet places Cancel.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Not now",
                    style = TodayBody.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
                    color = c.inkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .pressable(
                            enabled = !isProcessing,
                            haptic = HapticFeedbackType.Light,
                            onClick = dismissWithTracking,
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.graphicsLayer {
                        alpha = enter
                        translationY = (1f - enter) * 16.dp.toPx()
                    },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ProMark()
                    Spacer(modifier = Modifier.height(18.dp))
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
                        style = TodayBody.copy(fontSize = 16.sp, lineHeight = 23.sp),
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))
                ProBenefitsCard(benefits)

                Spacer(modifier = Modifier.height(28.dp))
                Text(
                    text = "Choose your plan",
                    style = TodayBody.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
                    color = c.inkSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 10.dp)
                        .semantics { heading() },
                )
                // All three plans are always on screen. While the store answers, the price shows
                // a placeholder; if it cannot answer, a retry sits under them.
                ProPlan.entries.forEach { plan ->
                    val pkg = packages[plan]
                    ProPlanCard(
                        title = plan.title,
                        price = PricingFormatter.priceLabel(pkg, "/${plan.periodLabel}"),
                        perWeek = when (plan) {
                            ProPlan.Annual -> PricingFormatter.perUnitPriceLabel(pkg, 52)
                                ?.let { "$it a week, billed yearly" }
                            ProPlan.Monthly -> monthlyPerWeekLabel(pkg)?.let { "$it a week, billed monthly" }
                            ProPlan.Weekly -> if (pkg != null) "Billed every week" else null
                        },
                        badge = if (plan == ProPlan.Annual) "Best value" else null,
                        saving = if (plan == ProPlan.Annual) savingPercent?.let { "Save $it%" } else null,
                        isSelected = selectedPlan == plan,
                        enabled = !isProcessing,
                        onClick = {
                            selectedPlan = plan
                            localError = null
                        },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
                if (offeringsLoaded && packages.values.all { it == null }) {
                    Text(
                        text = "Couldn't reach Google Play. Tap to try again.",
                        style = TodayCaption.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        color = c.gold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .pressable(haptic = HapticFeedbackType.Light) { billing?.refreshOfferings() }
                            .padding(vertical = 12.dp),
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }

            TodayHairline()

            // Fixed footer: the button and the exact charge are always visible.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(canvas)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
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
                // What Pro does not include, said where the decision is made, not in fine print.
                Text(
                    text = "Birth chart, compatibility and Your 2027 reports are sold separately.",
                    style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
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
                Text(
                    text = when {
                        selectedPriceLabel == null ->
                            if (offeringsLoaded) "Prices couldn't load from Google Play." else "Getting prices from Google Play…"
                        trial != null -> "$trial, then $selectedPriceLabel. Renews until cancelled in Google Play."
                        else -> "$selectedPriceLabel. Renews until cancelled in Google Play."
                    },
                    style = TodayCaption.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = c.inkSecondary,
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

/** What Pro opens, in the order people value it. Every line is true of the product today. */
private val PRO_BENEFITS = listOf(
    ProBenefit(
        Icons.Rounded.ChatBubbleOutline,
        "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day",
        "Straight answers with real dates, for love, work and money.",
    ),
    ProBenefit(Icons.Rounded.Psychology, "Deep Reading", "Longer answers when a question really matters."),
    ProBenefit(Icons.Rounded.Explore, "Your full birth chart", "All planets and all twelve houses, explained simply."),
    ProBenefit(Icons.Rounded.Insights, "Every daily reading", "Today in full, plus your career and money guides."),
    ProBenefit(Icons.Rounded.Favorite, "Love and intimacy", "The private questions, answered from your own chart."),
    ProBenefit(Icons.Rounded.SelfImprovement, "Palm, numbers, tarot and sound", "Palm scans, numerology, three-card spreads and every tone."),
)

/**
 * Control Center benefit lines as benefit rows, reusing the built-in icons in order. A line
 * written "Title: detail" (or "Title — detail") is split into title and detail. Null when the
 * list is empty, so the built-in list is kept.
 */
private fun remoteBenefits(lines: List<String>): List<ProBenefit>? {
    val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }.take(6)
    if (clean.isEmpty()) return null
    return clean.mapIndexed { i, line ->
        val parts = line.split(" — ", ": ", limit = 2)
        ProBenefit(
            icon = PRO_BENEFITS[i % PRO_BENEFITS.size].icon,
            title = parts[0].trim(),
            line = parts.getOrNull(1)?.trim().orEmpty(),
        )
    }
}

private val ProHeadline = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 32.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.2).sp,
)

/** Dark ink on the bright dark-theme gold; white on the deeper light-theme bronze. */
@Composable
private fun onGold(): Color = if (rememberTodayColors().isDark) Color(0xFF15120C) else Color.White

/** The small Pro emblem above the headline: a gold medallion and the product name. */
@Composable
private fun ProMark() {
    val c = rememberTodayColors()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(c.gold.copy(alpha = 0.95f), c.gold.copy(alpha = 0.72f)),
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = onGold(),
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "ORBITARA PRO",
            style = OrbitaraEyebrow.copy(fontSize = 11.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.SemiBold),
            color = c.gold,
        )
    }
}

/** The benefits as one grouped card: a small icon per row and inset hairlines between rows. */
@Composable
private fun ProBenefitsCard(benefits: List<ProBenefit>) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OrbitaraTheme.colors.card.copy(alpha = if (c.isDark) 0.62f else 1f))
            .border(0.6.dp, c.hairline, shape),
    ) {
        benefits.forEachIndexed { i, b ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(c.gold.copy(alpha = if (c.isDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = b.icon,
                        contentDescription = null,
                        tint = c.gold,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = b.title,
                        style = TodayBody.copy(fontSize = 15.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                        color = c.ink,
                    )
                    if (b.line.isNotEmpty()) {
                        Text(
                            text = b.line,
                            style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp),
                            color = c.inkSecondary,
                        )
                    }
                }
            }
            if (i < benefits.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 62.dp)
                        .height(0.6.dp)
                        .background(c.hairline),
                )
            }
        }
    }
}

/**
 * One plan. Selected: gold border, a light gold wash and a filled gold check. Unselected: a
 * hairline card with an empty ring. The price is the store's string; a hairline bar stands in
 * while it loads.
 */
@Composable
private fun ProPlanCard(
    title: String,
    price: String?,
    perWeek: String?,
    badge: String?,
    saving: String?,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(18.dp)
    val border by animateColorAsState(if (isSelected) c.gold else c.hairline, tween(220), label = "proPlanBorder")
    val fill by animateColorAsState(
        if (isSelected) c.gold.copy(alpha = if (c.isDark) 0.10f else 0.07f)
        else OrbitaraTheme.colors.card.copy(alpha = if (c.isDark) 0.45f else 1f),
        tween(220),
        label = "proPlanFill",
    )
    Box(modifier = Modifier.fillMaxWidth().padding(top = if (badge != null) 10.dp else 0.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .pressable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
                .background(fill)
                .border(if (isSelected) 1.6.dp else 0.8.dp, border, shape)
                .padding(horizontal = 16.dp, vertical = if (badge != null) 18.dp else 15.dp)
                .semantics(mergeDescendants = true) { selected = isSelected },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) c.gold else Color.Transparent)
                    .border(1.4.dp, if (isSelected) c.gold else c.inkMuted.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = onGold(),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        style = TodayBody.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
                        color = c.ink,
                        maxLines = 1,
                    )
                    if (saving != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = saving,
                            style = TodayCaption.copy(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold),
                            color = c.gold,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.gold.copy(alpha = if (c.isDark) 0.18f else 0.12f))
                                .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        )
                    }
                }
                if (perWeek != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = perWeek,
                        style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 17.sp),
                        color = c.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            if (price != null) {
                Text(
                    text = price,
                    style = TodayBody.copy(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    maxLines = 1,
                )
            } else {
                Box(
                    modifier = Modifier
                        .width(64.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(c.hairline),
                )
            }
        }
        if (badge != null) {
            Text(
                text = badge.uppercase(),
                style = OrbitaraEyebrow.copy(fontSize = 9.5.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                color = onGold(),
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = 18.dp, y = (-9).dp)
                    .clip(RoundedCornerShape(50))
                    .background(c.gold)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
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
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .pressable(enabled = !loading && enabled, haptic = null, onClick = onClick)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .background(
                Brush.verticalGradient(listOf(c.gold, c.gold.copy(alpha = 0.86f)))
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
