package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.*
import com.orbitara.astrology.ui.premium.design.*
import com.orbitara.astrology.ui.premium.design.ProSystemHero
import com.orbitara.astrology.ui.premium.design.rememberCachedNatalChart
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.rememberHapticFeedback

private enum class ProPlan(val productId: String, val title: String, val periodLabel: String) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week"),
}

private data class PaywallStory(
    val eyebrow: String,
    val headline: String,
    val subheadline: String,
    val leadIcon: ImageVector,
    val leadLabel: String,
    val leadDetail: String,
)

/** Native Pro membership screen. All prices come from RevenueCat's Google Play offering. */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    onNavigateToCredits: () -> Unit = {},
    paywallContext: PaywallContext? = null,
    modifier: Modifier = Modifier,
) {
    val billing = SubscriptionManager.billingManager
    val context = paywallContext ?: SubscriptionManager.paywallContext.value
    val story = remember(context) { storyFor(context) }
    val trigger = remember(context) { paywallTrigger(context) }
    val motion = LocalMotionPolicy.current
    val haptic = rememberHapticFeedback()
    val cachedChart by rememberCachedNatalChart()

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

    var selectedPlanName by rememberSaveable { mutableStateOf(ProPlan.Annual.name) }
    var localError by remember { mutableStateOf<String?>(null) }
    var restoreRequested by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }

    val selectedPlan = runCatching { ProPlan.valueOf(selectedPlanName) }.getOrDefault(ProPlan.Annual)
    val packages = remember(annualPackage, monthlyPackage, weeklyPackage) {
        mapOf(
            ProPlan.Annual to annualPackage,
            ProPlan.Monthly to monthlyPackage,
            ProPlan.Weekly to weeklyPackage,
        )
    }

    LaunchedEffect(offeringsLoaded, annualPackage, monthlyPackage, weeklyPackage) {
        if (offeringsLoaded && packages[selectedPlan] == null) {
            packages.entries.firstOrNull { it.value != null }?.let { selectedPlanName = it.key.name }
        }
        if (packages.values.any { it != null }) localError = null
    }

    LaunchedEffect(Unit) {
        billing?.consumePurchaseResult()
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.Subscription,
            trigger = trigger,
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    val purchaseResult = purchaseState.result
    val isProcessing = purchaseResult is PurchaseResult.InProgress
    val entitlementActive = SubscriptionManager.isPremiumUser.value
    LaunchedEffect(purchaseResult, entitlementActive) {
        val isThisPurchase = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription
        val isThisRestore = purchaseState.surface == null && restoreRequested
        if (purchaseResult is PurchaseResult.Success && entitlementActive &&
            (isThisPurchase || isThisRestore)
        ) {
            completed = true
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                plan = if (isThisRestore) "restore" else selectedPlan.productId,
            )
            if (isThisPurchase) {
                SubscriptionManager.showCelebration(
                    planTitle = "Orbitara Pro ${selectedPlan.title}",
                    credits = selectedPlan.renewalCredits(),
                )
            }
            billing?.consumePurchaseResult()
            onDismiss()
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        if (!completed) {
            AnalyticsManager.logPaywallDismissed(
                surface = AnalyticsManager.PaywallSurface.Subscription,
                trigger = trigger,
                selectedPlan = selectedPlan.productId,
                secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1_000L,
            )
        }
        onDismiss()
    }
    BackHandler(enabled = !isProcessing, onBack = dismissWithTracking)

    val annualSavings = PricingFormatter.savingPercent(annualPackage, monthlyPackage)
    val plans = listOf(
        PaywallPlan(
            id = ProPlan.Annual.productId,
            title = "Yearly",
            price = PricingFormatter.priceLabel(annualPackage, " / year"),
            effectivePrice = PricingFormatter.perUnitPriceLabel(annualPackage, 12),
            savingsLabel = annualSavings?.let { "SAVE $it%" },
            footnote = "Best value · billed yearly",
            recommended = true,
            available = !offeringsLoaded || annualPackage != null,
        ),
        PaywallPlan(
            id = ProPlan.Monthly.productId,
            title = "Monthly",
            price = PricingFormatter.priceLabel(monthlyPackage, " / month"),
            footnote = "Pay month to month",
            available = !offeringsLoaded || monthlyPackage != null,
        ),
        PaywallPlan(
            id = ProPlan.Weekly.productId,
            title = "Weekly",
            price = PricingFormatter.priceLabel(weeklyPackage, " / week"),
            footnote = "Short-term access",
            available = !offeringsLoaded || weeklyPackage != null,
        ),
    )
    val selectedPackage = packages[selectedPlan]
    val selectedPrice = selectedPackage?.product?.price?.formatted
    val ctaLabel = when {
        selectedPackage != null -> "Continue · $selectedPrice"
        offeringsLoaded -> "Refresh prices"
        else -> "Connecting to Google Play…"
    }
    val renewalDisclosure = selectedPrice?.let {
        "$it billed every ${selectedPlan.periodLabel}. Renews automatically until cancelled in Google Play."
    } ?: "Your local price and renewal terms will be shown before checkout."
    val displayedResult = localError?.let { PurchaseResult.Error(it) } ?: purchaseResult
    val displayedSurface = if (localError != null) {
        AnalyticsManager.PaywallSurface.Subscription
    } else purchaseState.surface

    val reveal = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(motion.reduceMotion) {
        if (motion.reduceMotion) reveal.snapTo(1f)
        else reveal.animateTo(1f, tween(620, easing = PaywallTokens.EnterEasing))
    }

    Box(modifier = modifier.fillMaxSize().background(Color(0xFF050506))) {
        ProBackdrop(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
            ProHeader(
                processing = isProcessing,
                onClose = dismissWithTracking,
                onRestore = {
                    localError = null
                    restoreRequested = true
                    billing?.restorePurchases()
                },
            )

            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(4.dp))
                ProReveal(reveal.value, 0) {
                    PremiumCosmosHero(
                        chart = cachedChart,
                        progress = reveal.value,
                    )
                }
                Spacer(Modifier.height(16.dp))
                ProReveal(reveal.value, 1) {
                    Text(
                        story.eyebrow.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = PaywallPalette.Pro.accent,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                ProReveal(reveal.value, 2) {
                    Text(
                        story.headline,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color(0xFFF7F5F2),
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 39.sp,
                        letterSpacing = (-0.6).sp,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                Spacer(Modifier.height(10.dp))
                ProReveal(reveal.value, 3) {
                    Text(
                        story.subheadline,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFA8A6AE),
                        textAlign = TextAlign.Center,
                        lineHeight = 23.sp,
                    )
                }
                Spacer(Modifier.height(22.dp))
                ProReveal(reveal.value, 4) { ProValueCard(story) }
                Spacer(Modifier.height(28.dp))
                ProReveal(reveal.value, 5) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(
                            "Choose your membership",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFF7F5F2),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(12.dp))
                        PlanSelector(
                            plans = plans,
                            selectedId = selectedPlan.productId,
                            palette = PaywallPalette.Pro,
                            onSelect = { row ->
                                ProPlan.entries.firstOrNull { it.productId == row.id }?.let { plan ->
                                    selectedPlanName = plan.name
                                    localError = null
                                    AnalyticsManager.logPaywallPlanSelected(plan.productId, trigger)
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                ProTrustStrip()
                Spacer(Modifier.height(24.dp))
            }

            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color(0xF2050506), Color(0xFF050506))))
                    .border(0.5.dp, Color.White.copy(alpha = 0.08f))
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PurchaseStatus(
                    result = displayedResult,
                    resultSurface = displayedSurface,
                    surface = AnalyticsManager.PaywallSurface.Subscription,
                    onDismiss = {
                        localError = null
                        billing?.consumePurchaseResult()
                    },
                    onRetry = if (displayedResult is PurchaseResult.Error) {
                        {
                            localError = null
                            billing?.consumePurchaseResult()
                            billing?.refreshOfferings()
                        }
                    } else null,
                )
                if (displayedResult is PurchaseResult.Error) Spacer(Modifier.height(8.dp))
                PremiumCTA(
                    label = ctaLabel,
                    palette = PaywallPalette.Pro,
                    processing = isProcessing,
                    enabled = billing != null && !isProcessing,
                    onClick = {
                        localError = null
                        restoreRequested = false
                        AnalyticsManager.logPaywallCtaTapped(
                            surface = AnalyticsManager.PaywallSurface.Subscription,
                            plan = selectedPlan.productId,
                            packageAvailable = selectedPackage != null,
                        )
                        if (selectedPackage == null) {
                            localError = if (offeringsLoaded) {
                                "Prices are unavailable right now. Check your connection and try again."
                            } else {
                                "Still connecting to Google Play. Please try again in a moment."
                            }
                            billing?.refreshOfferings()
                        } else {
                            haptic.play(HapticFeedbackType.Medium)
                            billing?.purchaseSubscription(selectedPackage)
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    renewalDisclosure,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF8A8891),
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PaywallTextAction("Terms & Privacy", onClick = { showTerms = true })
                    PaywallTextAction("Buy credits instead", onClick = onNavigateToCredits)
                }
            }
        }
        if (showTerms) {
            TermsAndPrivacySheet(PaywallPalette.Pro, onDismiss = { showTerms = false })
        }
    }
}

@Composable
private fun ProHeader(processing: Boolean, onClose: () -> Unit, onRestore: () -> Unit) {
    val haptic = rememberHapticFeedback()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = {
                haptic.play(HapticFeedbackType.Light)
                onClose()
            },
            enabled = !processing,
            modifier = Modifier.size(48.dp),
        ) { Icon(Icons.Rounded.Close, "Close", tint = Color(0xFFEAE8E4)) }
        Spacer(Modifier.weight(1f))
        PaywallTextAction(
            label = "Restore",
            enabled = !processing,
            color = Color(0xFFD1CFD5),
            onClick = onRestore,
        )
    }
}

@Composable
private fun PremiumCosmosHero(chart: NatalChartData?, progress: Float) {
    val motion = LocalMotionPolicy.current
    val imageScale = if (motion.allowExpressiveMotion) {
        val transition = rememberInfiniteTransition(label = "pro_cosmos")
        transition.animateFloat(
            1f,
            1.045f,
            infiniteRepeatable(tween(9_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "pro_cosmos_scale",
        ).value
    } else 1f

    Box(
        Modifier.fillMaxWidth().height(198.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF111116))
            .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp)),
    ) {
        Image(
            painter = painterResource(R.drawable.orbitara_pro_webb),
            contentDescription = "James Webb view of a star-forming region in the Carina Nebula",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = imageScale
                scaleY = imageScale
            },
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.52f to Color(0x18050506),
                    1f to Color(0xE8050506),
                )
            )
        )
        Surface(
            color = Color.Black.copy(alpha = 0.42f),
            shape = RoundedCornerShape(50),
            border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
        ) {
            Text(
                "ORBITARA PRO",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(12.dp).size(86.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.34f))
                .border(0.5.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                .padding(8.dp),
        ) {
            ProSystemHero(
                chart = chart,
                palette = PaywallPalette.Pro,
                progress = progress,
            )
        }
        Column(
            Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                "THE OBSERVED UNIVERSE",
                style = MaterialTheme.typography.labelSmall,
                color = PaywallPalette.Pro.accent,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "Carina Nebula · James Webb Space Telescope",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFF7F5F2),
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Image: ESA/Webb, NASA & CSA · M. Reiter",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
            )
        }
    }
}

@Composable
private fun ProValueCard(story: PaywallStory) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.055f))
            .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        ProBenefitRow(story.leadIcon, story.leadLabel, story.leadDetail)
        ProHairline()
        ProBenefitRow(
            Icons.Rounded.Psychology,
            "Guidance without credit deductions",
            "Ask freely as your reading develops, subject to fair use.",
        )
        ProHairline()
        ProBenefitRow(
            Icons.Rounded.Explore,
            "One connected timing system",
            "Transits, dashas and forecasts interpreted with your birth chart.",
        )
    }
}

@Composable
private fun ProBenefitRow(icon: ImageVector, title: String, detail: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                .background(PaywallPalette.Pro.accent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = PaywallPalette.Pro.accent, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color(0xFFF4F2EF), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Color(0xFF9C9AA2), lineHeight = 18.sp)
        }
        Icon(Icons.Rounded.Check, null, tint = Color(0xFF72C9A2), modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProHairline() {
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.09f)))
}

@Composable
private fun ProTrustStrip() {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Lock, null, tint = Color(0xFF85838B), modifier = Modifier.size(15.dp))
        Spacer(Modifier.size(6.dp))
        Text("Private by design  ·  Cancel in Google Play", style = MaterialTheme.typography.labelMedium, color = Color(0xFF85838B))
    }
}

@Composable
private fun ProBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val radius = size.maxDimension * 0.65f
        val first = Offset(size.width * 0.78f, size.height * 0.08f)
        drawCircle(
            Brush.radialGradient(listOf(Color(0xFF6D5E9D).copy(alpha = 0.09f), Color.Transparent), first, radius),
            radius,
            first,
        )
    }
}

@Composable
private fun ProReveal(progress: Float, index: Int, content: @Composable () -> Unit) {
    val local = ((progress - index * 0.07f) / 0.58f).coerceIn(0f, 1f)
    Box(
        Modifier.graphicsLayer {
            alpha = local
            translationY = (1f - local) * 18.dp.toPx()
        }
    ) { content() }
}

private fun ProPlan.renewalCredits(): Int = when (this) {
    ProPlan.Annual -> SubscriptionManager.PREMIUM_ANNUAL_CREDITS
    ProPlan.Monthly -> SubscriptionManager.PREMIUM_MONTHLY_CREDITS
    ProPlan.Weekly -> SubscriptionManager.PREMIUM_WEEKLY_CREDITS
}

private fun storyFor(context: PaywallContext): PaywallStory = when (context) {
    PaywallContext.AskLimit -> PaywallStory(
        "Continue your reading", "Stay with the question that brought you here",
        "Keep the context of this reading and explore what your chart says next.",
        Icons.Rounded.AutoAwesome, "Keep the full context", "Continue without restarting or losing the thread.",
    )
    is PaywallContext.FeatureGate -> PaywallStory(
        "Made for your chart", "Open ${context.feature}",
        "See the complete interpretation behind the placement you chose.",
        Icons.Rounded.AutoAwesome, context.feature, "Unlock the complete chart-based experience.",
    )
    is PaywallContext.StreakRisk -> PaywallStory(
        "Your daily practice", "Keep your momentum meaningful",
        "Turn each check-in into part of one continuous personal story.",
        Icons.Rounded.History, "${context.streakDays}-day rhythm", "Continue your daily practice without ads.",
    )
    is PaywallContext.Tarot -> PaywallStory(
        "The complete spread", "See what the cards are connecting",
        "Read the full ${context.spread} as one story alongside your current sky.",
        Icons.Rounded.AutoAwesome, "Complete tarot synthesis", "Move beyond isolated cards to one connected interpretation.",
    )
    PaywallContext.Relationship -> PaywallStory(
        "Two charts, one pattern", "Understand what moves between you",
        "See where your charts support, challenge and change each other.",
        Icons.Rounded.Favorite, "Relationship depth", "Synastry interpreted across both complete charts.",
    )
    is PaywallContext.DestinyBlueprint -> PaywallStory(
        "Your blueprint is ready", "See the pattern only your chart can show",
        "Open the complete reading built from your birth time, place and planetary pattern.",
        Icons.Rounded.AutoAwesome, "Your complete blueprint", "Themes, timing and practical guidance in one place.",
    )
    PaywallContext.Generic -> PaywallStory(
        "Orbitara Pro", "A deeper relationship with your sky",
        "One membership for personal guidance, relationship insight and better timing.",
        Icons.Rounded.AutoAwesome, "One connected reading", "Every insight begins with the same personal chart.",
    )
}

private fun paywallTrigger(context: PaywallContext): String = when (context) {
    PaywallContext.Generic -> "generic"
    PaywallContext.AskLimit -> "ask_limit"
    is PaywallContext.FeatureGate -> "feature_${context.feature.lowercase().replace(' ', '_')}"
    is PaywallContext.StreakRisk -> "streak_risk"
    is PaywallContext.Tarot -> "tarot"
    PaywallContext.Relationship -> "relationship"
    is PaywallContext.DestinyBlueprint -> "destiny_blueprint"
}
