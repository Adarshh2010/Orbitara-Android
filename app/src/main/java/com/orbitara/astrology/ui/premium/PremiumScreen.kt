package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

private enum class ProPlan(val productId: String, val title: String, val periodLabel: String) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week"),
}

private data class ProPaywallSlide(
    val tag: String,
    val title: String,
    val subtitle: String,
    val darkDrawable: Int,
    val lightDrawable: Int,
)

/**
 * Clean, Minimalist Celestial Sanctuary Paywall.
 *
 * Inspired by the warm, friendly, clutter-free Headspace design:
 * - Floating close button (X) at top right.
 * - Serene astronomical illustration: smiling celestial sun in day mode, tranquil crescent moon in night mode.
 * - Clean title & subtitle.
 * - Minimal pagination dots.
 * - Modern dual plan selector cards: Annual (with Best Value badge) and Monthly.
 * - Big, bold rounded CTA button: "Unlock Orbitara Pro".
 * - Clean "Terms & Privacy" legal link (strictly no restore purchase or clutter).
 * - 100% theme adaptive between Solar Parchment (Light) and Celestial Obsidian (Dark).
 */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    paywallContext: PaywallContext? = null,
    modifier: Modifier = Modifier,
) {
    val billing = SubscriptionManager.billingManager
    val isDark = OrbitaraTheme.colors.isDark
    val haptic = rememberHapticFeedback()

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

    // Gentle breathing scale for the celestial hero artwork
    val infiniteTransition = rememberInfiniteTransition(label = "hero_breath")
    val heroScale by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heroScale"
    )

    // Dynamic background gradient based on Day / Night theme
    val backgroundBrush = if (isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF0F1221),
                Color(0xFF0B0D18),
                Color(0xFF07080F)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFFFFDF5),
                Color(0xFFFBF4E4),
                Color(0xFFF5ECE0)
            )
        )
    }

    val selectedPackage = packages[selectedPlan]
    val selectedPrice = selectedPackage?.product?.price?.formatted
    val annualPriceStr = annualPackage?.product?.price?.formatted
    val annualPerMonth = PricingFormatter.perUnitPriceLabel(annualPackage, 12)
    val monthlyPriceStr = monthlyPackage?.product?.price?.formatted
    val weeklyPriceStr = weeklyPackage?.product?.price?.formatted

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // ── Top Header Row: Floating Clean Close Button (X) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.12f)
                            else Color.Black.copy(alpha = 0.06f)
                        )
                        .clickable(enabled = !isProcessing) {
                            haptic.play(HapticFeedbackType.Light)
                            dismissWithTracking()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            val paywallSlides = remember {
                listOf(
                    ProPaywallSlide(
                        tag = "SACRED NATAL BLUEPRINT",
                        title = "Your Cosmic Blueprint",
                        subtitle = "Your full 12-house natal chart, planet aspects, and sacred ascendant matrix revealed with Swiss astronomical precision.",
                        darkDrawable = R.drawable.paywall_moon_hero,
                        lightDrawable = R.drawable.paywall_sun_hero,
                    ),
                    ProPaywallSlide(
                        tag = "ORBITARA WELLNESS",
                        title = "Sound Sanctuary & Orba",
                        subtitle = "Premium wellness sound therapy featuring 432Hz Cosmic Healing and 528Hz Love Frequencies to align your mind and body.",
                        darkDrawable = R.drawable.paywall_moon_hero,
                        lightDrawable = R.drawable.paywall_sun_hero,
                    ),
                    ProPaywallSlide(
                        tag = "78-CARD SACRED TAROT",
                        title = "Full Tarot Deck",
                        subtitle = "Draw from all 78 Major and Minor Arcana with rich, multi-paragraph archetypal readings for daily draws and 3-card spreads.",
                        darkDrawable = R.drawable.real_moon_hd,
                        lightDrawable = R.drawable.paywall_sun_hero,
                    ),
                    ProPaywallSlide(
                        tag = "SYNASTRY \u0026 BONDS",
                        title = "Deep Compatibility",
                        subtitle = "Unlock comprehensive love chemistry matrices, karmic bond dynamics, and romantic synastry for any two souls.",
                        darkDrawable = R.drawable.premium_compatibility,
                        lightDrawable = R.drawable.premium_compatibility,
                    ),
                    ProPaywallSlide(
                        tag = "SOUND SANCTUARY",
                        title = "9 Celestial Frequencies",
                        subtitle = "High-fidelity solfeggio frequencies, binaural theta sleep journeys, and ambient planetary healing.",
                        darkDrawable = R.drawable.real_moon_hd,
                        lightDrawable = R.drawable.real_moon_hd,
                    ),
                    ProPaywallSlide(
                        tag = "SACRED NUMEROLOGY",
                        title = "Your Numbers Revealed",
                        subtitle = "Complete Life Path, Destiny Number, Soul Urge, and Karmic Cycle readings derived from your exact birth data.",
                        darkDrawable = R.drawable.paywall_moon_hero,
                        lightDrawable = R.drawable.paywall_sun_hero,
                    ),
                    ProPaywallSlide(
                        tag = "DAILY PLANETARY TRANSITS",
                        title = "Real-Time Sky Alerts",
                        subtitle = "Same-day ephemeris tracking, retrograde alerts, and planetary ingress notifications as they happen.",
                        darkDrawable = R.drawable.orbitara_pro_webb,
                        lightDrawable = R.drawable.paywall_sun_hero,
                    ),
                    ProPaywallSlide(
                        tag = "DEEP VEDIC ASTROLOGY",
                        title = "Dasha & Transit Timelines",
                        subtitle = "Detailed planetary periods, dasha cycles, and custom timing windows crafted for your journey.",
                        darkDrawable = R.drawable.paywall_moon_hero,
                        lightDrawable = R.drawable.paywall_sun_hero,
                    ),
                )
            }

            val pagerState = rememberPagerState(pageCount = { paywallSlides.size })
            val pagerScope = rememberCoroutineScope()

            // Smooth auto-advancing carousel: gently slides every 4.5 seconds unless user is interacting
            LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
                if (!pagerState.isScrollInProgress) {
                    delay(4500L)
                    val nextPage = (pagerState.currentPage + 1) % paywallSlides.size
                    pagerState.animateScrollToPage(
                        page = nextPage,
                        animationSpec = tween(550, easing = FastOutSlowInEasing)
                    )
                }
            }

            // Haptic feedback on user-initiated page change
            LaunchedEffect(pagerState.currentPage) {
                if (pagerState.isScrollInProgress) {
                    haptic.play(HapticFeedbackType.Selection)
                }
            }

            // ── Scrollable Body ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // ── 1. The Headspace/Snap-Style Top Sliding Carousel ──
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    beyondViewportPageCount = 1,
                    flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapAnimationSpec = androidx.compose.animation.core.spring(
                            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                            stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                        )
                    ),
                ) { page ->
                    val slide = paywallSlides[page]
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        com.orbitara.astrology.ui.premium.design.PaywallSlideHeroIllustration(
                            slideIndex = page,
                            isDark = isDark,
                            modifier = Modifier
                                .graphicsLayer {
                                    scaleX = heroScale
                                    scaleY = heroScale
                                }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Category Tag Badge (Revolut / Instagram style)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isDark) Color(0xFF2563EB).copy(alpha = 0.22f)
                                    else Color(0xFF2563EB).copy(alpha = 0.12f)
                                )
                                .border(
                                    0.5.dp,
                                    if (isDark) Color(0xFF3B82F6).copy(alpha = 0.45f)
                                    else Color(0xFF2563EB).copy(alpha = 0.35f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 3.5.dp)
                        ) {
                            Text(
                                text = slide.tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.6.sp
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = slide.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = OrbitaraSerifFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp
                            ),
                            color = LabelPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { heading() }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = slide.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ── 2. Interactive Snap/Insta-Style Animated Pagination Pills ──
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    paywallSlides.indices.forEach { index ->
                        val isSelected = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 22.dp else 6.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "paywall_dot_w"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
                            } else {
                                LabelSecondary.copy(alpha = 0.35f)
                            },
                            animationSpec = tween(280),
                            label = "paywall_dot_c"
                        )

                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(dotColor)
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    pagerScope.launch {
                                        pagerState.animateScrollToPage(index)
                                    }
                                }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // ── 4. Plan Selector Cards (Annual & Monthly) ──
                val isAnnualSelected = selectedPlan == ProPlan.Annual
                val isMonthlySelected = selectedPlan == ProPlan.Monthly

                // Annual Card (Featured / Best Value)
                val annualCardBg = if (isAnnualSelected) {
                    if (isDark) Color(0xFFD97706).copy(alpha = 0.88f)
                    else Color(0xFFE58235)
                } else {
                    if (isDark) Color(0xFF161826)
                    else Color(0xFFFFFFFF)
                }

                val annualBorderColor = if (isAnnualSelected) {
                    Color.Transparent
                } else {
                    if (isDark) Color.White.copy(alpha = 0.12f)
                    else Color.Black.copy(alpha = 0.08f)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(annualCardBg)
                        .border(1.dp, annualBorderColor, RoundedCornerShape(18.dp))
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            selectedPlan = ProPlan.Annual
                            localError = null
                        }
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .semantics {
                            role = Role.RadioButton
                            selected = isAnnualSelected
                        }
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val annualTitle = when {
                                annualPriceStr != null && annualPerMonth != null -> "$annualPriceStr Annual ($annualPerMonth)"
                                annualPriceStr != null -> "$annualPriceStr Annual"
                                else -> "Annual Plan"
                            }
                            Text(
                                text = annualTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isAnnualSelected) Color.White else LabelPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            // "Best value" pill badge
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF2563EB))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Best value",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = "Billed annually · Full unmetered access",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAnnualSelected) Color.White.copy(alpha = 0.90f) else LabelSecondary,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Monthly Card
                val monthlyCardBg = if (isMonthlySelected) {
                    if (isDark) Color(0xFF22263A)
                    else Color(0xFFF3ECE0)
                } else {
                    if (isDark) Color(0xFF141622)
                    else Color(0xFFFFFFFF)
                }

                val monthlyBorderColor = if (isMonthlySelected) {
                    Color(0xFF2563EB)
                } else {
                    if (isDark) Color.White.copy(alpha = 0.12f)
                    else Color.Black.copy(alpha = 0.08f)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(monthlyCardBg)
                        .border(1.dp, monthlyBorderColor, RoundedCornerShape(18.dp))
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            selectedPlan = ProPlan.Monthly
                            localError = null
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .semantics {
                            role = Role.RadioButton
                            selected = isMonthlySelected
                        }
                ) {
                    Column {
                        val monthlyTitle = if (monthlyPriceStr != null) "$monthlyPriceStr Monthly" else "Monthly Plan"
                        Text(
                            text = monthlyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Billed monthly · Cancel anytime",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Weekly Card
                val isWeeklySelected = selectedPlan == ProPlan.Weekly
                val weeklyCardBg = if (isWeeklySelected) {
                    if (isDark) Color(0xFF22263A)
                    else Color(0xFFF3ECE0)
                } else {
                    if (isDark) Color(0xFF141622)
                    else Color(0xFFFFFFFF)
                }

                val weeklyBorderColor = if (isWeeklySelected) {
                    Color(0xFF2563EB)
                } else {
                    if (isDark) Color.White.copy(alpha = 0.12f)
                    else Color.Black.copy(alpha = 0.08f)
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(weeklyCardBg)
                        .border(1.dp, weeklyBorderColor, RoundedCornerShape(18.dp))
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            selectedPlan = ProPlan.Weekly
                            localError = null
                        }
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .semantics {
                            role = Role.RadioButton
                            selected = isWeeklySelected
                        }
                ) {
                    Column {
                        val weeklyTitle = if (weeklyPriceStr != null) "$weeklyPriceStr Weekly" else "Weekly Plan"
                        Text(
                            text = weeklyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Billed weekly · Flexible celestial access · Cancel anytime",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            fontSize = 12.5.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // ── 5. Visual Feature Comparison Table (Duolingo / Revolut inspired) ──
                PaywallComparisonTable(isDark = isDark)

                Spacer(modifier = Modifier.height(16.dp))

                // Question Packs Alternative Entry Point
                Row(
                    modifier = Modifier
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            onDismiss()
                            SubscriptionManager.showWalletDialog.value = true
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Prefer one-time questions without subscribing? ",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        fontSize = 12.5.sp
                    )
                    Text(
                        text = "View Packs →",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2563EB),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Error notice if any
                localError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
            }

            // ── Fixed Bottom Footer: Clean Terms & Big CTA ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Clean Minimal Legal Link (Strictly no restore purchase or clutter)
                Text(
                    text = "Terms & Conditions",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF2563EB),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable { showTerms = true }
                        .padding(bottom = 14.dp)
                )

                // Big Bold Rounded CTA Button
                val ctaInteraction = remember { MutableInteractionSource() }
                val isCtaPressed by ctaInteraction.collectIsPressedAsState()
                val ctaScale by animateFloatAsState(
                    targetValue = if (isCtaPressed) 0.96f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 600f
                    ),
                    label = "ctaScale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .graphicsLayer {
                            scaleX = ctaScale
                            scaleY = ctaScale
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFD4AF37),
                                    Color(0xFFE2C992),
                                    Color(0xFFD4AF37)
                                )
                            )
                        )
                        .clickable(
                            interactionSource = ctaInteraction,
                            indication = null,
                            enabled = !isProcessing
                        ) {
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
                                    "Connecting to Google Play. Please try again in a moment."
                                }
                                billing?.refreshOfferings()
                            } else {
                                haptic.play(HapticFeedbackType.Medium)
                                billing?.purchaseSubscription(selectedPackage)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            color = Color(0xFF1A1200),
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = "Unlock Orbitara Pro",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF1A1200),
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    }
                }
            }
        }
    }

    if (showTerms) {
        TermsAndPrivacySheet(
            palette = com.orbitara.astrology.ui.premium.design.PaywallPalette.Pro,
            onDismiss = { showTerms = false }
        )
    }
}
