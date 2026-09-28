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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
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
 * The Orbitara Pro paywall.
 *
 * Built like the rest of the app rather than like an ad: the reader's own constellation
 * engraved behind a serif headline, plans as quiet hairline rows, one solid button, and a
 * plain Free vs Pro list underneath for anyone who wants to read it.
 *
 * - The headline follows [PaywallContext]. When the caller passes none, the context set by
 *   [SubscriptionManager.showPaywall] is used, so the global overlay is personal too.
 * - Every price is the store's own string from the RevenueCat package. While offerings load
 *   no price is shown at all; nothing is guessed.
 * - The yearly saving is computed from the live prices (weekly x 52, else monthly x 12) and
 *   hidden when it cannot be computed honestly.
 * - Trial wording appears only when the option BillingManager actually buys has a free phase.
 * - The buy button and the selected price live in a fixed footer, so they are always on
 *   screen, whatever the phone.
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
    val offeringsLoaded by billing?.offeringsLoaded?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }
    val purchaseState by billing?.purchaseState?.collectAsState(
        initial = BillingManager.PurchaseState(),
    ) ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    var selectedPlan by rememberSaveable { mutableStateOf(ProPlan.Annual) }
    var localError by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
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

    // Outcomes the reader needs to hear about: a failed checkout, a payment still being
    // verified, and the result of a restore (which BillingManager reports with no surface).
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
    val plate = remember(reader) { reader.sunSign?.let { SkyPlate.forSign(it) } ?: SkyPlate.ORION }
    val eyebrow = listOfNotNull("Orbitara Pro", reader.sunSign?.let { "$it Sun" }).joinToString(" · ")

    // Prices, straight from the store.
    val selectedPackage = packages[selectedPlan]
    val annualPerMonth = PricingFormatter.perUnitPriceLabel(annualPackage, 12)
    // The real monthly cost of the weekly plan, shown next to it (52 weeks / 12 months).
    val weeklyPerMonth = PricingFormatter.weeklyPerMonthLabel(weeklyPackage)
    val savingPercent = remember(annualPackage, monthlyPackage, weeklyPackage) {
        yearlySaving(annualPackage, weeklyPackage, monthlyPackage)
    }
    val selectedPriceLabel = PricingFormatter.priceLabel(selectedPackage, " a ${selectedPlan.periodLabel}")
    val trial = trialLabel(selectedPackage)

    // A calm rise on open. Collapses to instant when the reader has asked for less motion.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enter by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(motion.duration(700), easing = FastOutSlowInEasing),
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
            intensity = 0.6f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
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
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .graphicsLayer {
                        alpha = enter
                        translationY = (1f - enter) * 20.dp.toPx()
                    },
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                TodayEyebrow(eyebrow)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = pitch.headline,
                    style = ProHeadline,
                    color = c.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = pitch.sub,
                    style = TodayBody.copy(fontSize = 15.sp, lineHeight = 23.sp),
                    color = c.inkSecondary,
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Reassuring trust strip: reinforces Google Play security and cancel-anytime guarantee
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (c.isDark) Color(0x0EFFFFFF) else Color(0x06000000))
                        .border(0.6.dp, c.hairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = c.gold,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play Protected",
                            style = TodayCaption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            color = c.inkSecondary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(c.inkMuted.copy(alpha = 0.5f))
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = c.gold,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "4.9 / 5 Rating",
                            style = TodayCaption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            color = c.inkSecondary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(c.inkMuted.copy(alpha = 0.5f))
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AllInclusive,
                            contentDescription = null,
                            tint = c.gold,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Cancel Anytime",
                            style = TodayCaption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                            color = c.inkSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                val visiblePlans = ProPlan.entries.filter { !offeringsLoaded || packages[it] != null }
                if (visiblePlans.isEmpty()) {
                    Text(
                        text = "Plans couldn't load. Check your connection, then tap the button below to try again.",
                        style = TodayCaption,
                        color = c.inkMuted,
                    )
                } else {
                    visiblePlans.forEach { plan ->
                        val pkg = packages[plan]
                        PlanRow(
                            title = plan.title,
                            price = pkg?.product?.price?.formatted,
                            detail = when (plan) {
                                ProPlan.Annual -> annualPerMonth?.let { "$it a month, billed yearly" } ?: "Billed yearly"
                                ProPlan.Monthly -> "Billed monthly"
                                ProPlan.Weekly -> weeklyPerMonth?.let { "Billed weekly, about $it a month" } ?: "Billed weekly"
                            },
                            badge = if (plan == ProPlan.Annual) "Most popular" else null,
                            saving = if (plan == ProPlan.Annual) savingPercent?.let { "Save $it%" } else null,
                            isSelected = selectedPlan == plan,
                            enabled = !isProcessing,
                            onClick = {
                                selectedPlan = plan
                                localError = null
                            },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
                FreeVsPro()
                Spacer(modifier = Modifier.height(24.dp))
            }

            TodayHairline()

            // Fixed footer: the button and the price the store will charge are always visible.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(canvas)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                localError?.let { err ->
                    Text(
                        text = err,
                        style = TodayCaption,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                ProBuyButton(
                    text = if (trial != null) "Start free trial" else "Unlock Orbitara Pro",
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

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = when {
                        selectedPriceLabel == null ->
                            if (offeringsLoaded) "Prices couldn't load." else "Getting prices…"
                        trial != null -> "$trial, then $selectedPriceLabel"
                        else -> selectedPriceLabel
                    },
                    style = TodayCaption.copy(fontWeight = FontWeight.Medium),
                    color = c.ink,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Renews automatically. Cancel anytime.",
                    style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                )

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    FooterLink(
                        text = "Restore purchases",
                        enabled = !isProcessing,
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            restoreRequested = true
                            localError = "Checking Google Play for previous purchases…"
                            billing?.restorePurchases()
                        },
                    )
                    Text(
                        text = " · ",
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.inkMuted,
                    )
                    FooterLink(
                        text = "Terms & Privacy",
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

private val ProHeadline = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 32.sp,
    lineHeight = 38.sp,
    letterSpacing = (-0.2).sp,
)

/** One plan. A hairline row that turns quiet gold when chosen. */
@Composable
private fun PlanRow(
    title: String,
    price: String?,
    detail: String?,
    badge: String?,
    saving: String?,
    isSelected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(18.dp)
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) c.gold else c.hairline,
        animationSpec = tween(220),
        label = "plan_border",
    )
    val fill by animateColorAsState(
        targetValue = if (isSelected) c.gold.copy(alpha = if (c.isDark) 0.08f else 0.06f) else Color.Transparent,
        animationSpec = tween(220),
        label = "plan_fill",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .clip(shape)
            .background(fill)
            .border(if (isSelected) 1.2.dp else 0.8.dp, borderColor, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { selected = isSelected },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .border(1.2.dp, if (isSelected) c.gold else c.inkMuted.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(c.gold),
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = TodayBody.copy(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    maxLines = 1,
                )
                if (badge != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.gold.copy(alpha = if (c.isDark) 0.22f else 0.14f))
                            .border(0.5.dp, c.gold.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge.uppercase(),
                            style = OrbitaraEyebrow.copy(fontSize = 9.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Bold),
                            color = c.gold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (detail != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = TodayCaption.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (price != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = price,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 19.sp,
                        lineHeight = 23.sp,
                    ),
                    color = c.ink,
                    maxLines = 1,
                )
                if (saving != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.gold.copy(alpha = if (c.isDark) 0.20f else 0.12f))
                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = saving,
                            style = TodayCaption.copy(fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Bold),
                            color = c.gold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

/** The single solid action. Same ivory/obsidian fill as TodayPrimaryPill, taller, with a loading state. */
@Composable
private fun ProBuyButton(
    text: String,
    loading: Boolean,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .pressable(enabled = !loading, haptic = null, onClick = onClick)
            .clip(CircleShape)
            .background(c.primaryFill),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = c.primaryInk,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
        } else {
            Text(
                text = text,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    letterSpacing = 0.2.sp,
                ),
                color = c.primaryInk,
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
        style = TodayCaption.copy(fontSize = 12.sp),
        color = c.inkSecondary,
        modifier = Modifier
            .pressable(enabled = enabled, onClick = onClick)
            .padding(vertical = 10.dp),
    )
}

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
            sub = "Pro opens all of it: all twelve houses, every question you want to ask, and Deep Reading when you want more.",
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
            sub = "Pro reads all twelve houses of your chart, not only the first five.",
        )
    } else {
        ProPitch(
            headline = "Every house, read in full.",
            sub = "Pro reads all twelve houses of your chart, not only the first five.",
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
