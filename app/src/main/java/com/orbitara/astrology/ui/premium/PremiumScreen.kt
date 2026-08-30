package com.orbitara.astrology.ui.premium

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import kotlin.math.cos
import kotlin.math.sin

/**
 * Subscription Plan Tier enum for the 3-tier selector.
 */
enum class SubscriptionTier {
    ANNUAL,
    MONTHLY,
    WEEKLY
}

/**
 * Award-winning, psychology-backed, direct-access Orbitara Pro Paywall.
 * Powered by NASA JPL Ephemeris astronomical precision.
 * Features:
 * - 3D Celestial Halo & Particle Physics Canvas
 * - Context-aware psychological value framing
 * - 3-Tier Direct Pricing (Annual Best Value, Monthly Flexible, Weekly Access)
 * - NASA JPL Ephemeris credibility integration
 * - Shimmering Gold Sweep CTA with haptic feedback
 */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    onNavigateToCredits: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val billing = SubscriptionManager.billingManager

    val paywallContext = SubscriptionManager.paywallContext.value
    var selectedTier by remember { mutableStateOf(SubscriptionTier.ANNUAL) }

    // Live packages from BillingManager
    val annualPkg by billing?.yearlyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf<Package?>(null) }
    val monthlyPkg by billing?.premiumProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf<Package?>(null) }
    val weeklyPkg by billing?.weeklyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf<Package?>(null) }
    val allPackages by billing?.allPackages?.collectAsState(initial = emptyList())
        ?: remember { mutableStateOf(emptyList()) }

    // Fallback packages if offerings mapped differently
    val resolvedAnnual = annualPkg ?: allPackages.firstOrNull { it.packageType == PackageType.ANNUAL || it.product.id.contains("annual", true) || it.product.id.contains("year", true) }
    val resolvedMonthly = monthlyPkg ?: allPackages.firstOrNull { it.packageType == PackageType.MONTHLY || it.product.id.contains("monthly", true) || it.product.id.contains("month", true) }
    val resolvedWeekly = weeklyPkg ?: allPackages.firstOrNull { it.packageType == PackageType.WEEKLY || it.product.id.contains("weekly", true) || it.product.id.contains("week", true) }

    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(purchaseState.result) {
        when (val result = purchaseState.result) {
            is PurchaseResult.Success -> {
                isProcessing = false
                billing?.consumePurchaseResult()
                onDismiss()
                // Trigger celebratory screen with proper plan credits
                val credits = when (selectedTier) {
                    SubscriptionTier.ANNUAL -> SubscriptionManager.PREMIUM_ANNUAL_CREDITS
                    SubscriptionTier.MONTHLY -> SubscriptionManager.PREMIUM_MONTHLY_CREDITS
                    SubscriptionTier.WEEKLY -> SubscriptionManager.PREMIUM_WEEKLY_CREDITS
                }
                val title = when (selectedTier) {
                    SubscriptionTier.ANNUAL -> "Orbitara Pro Annual"
                    SubscriptionTier.MONTHLY -> "Orbitara Pro Monthly"
                    SubscriptionTier.WEEKLY -> "Orbitara Pro Weekly"
                }
                SubscriptionManager.showCelebration(planTitle = title, credits = credits)
            }
            is PurchaseResult.Error -> {
                isProcessing = false
                errorMessage = result.message
            }
            is PurchaseResult.Cancelled -> {
                isProcessing = false
            }
            is PurchaseResult.Idle -> {
                isProcessing = false
            }
            is PurchaseResult.InProgress -> {
                isProcessing = true
            }
        }
    }

    BackHandler {
        onDismiss()
    }

    // Physics & Ambient Animations
    val infiniteTransition = rememberInfiniteTransition(label = "PaywallMotion")
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )
    val haloAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )
    val starAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_rotation"
    )

    val motionPolicy = com.orbitara.astrology.utils.LocalMotionPolicy.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        if (motionPolicy.allowVideoBackground) {
            com.orbitara.astrology.ui.components.VideoBackground(
                rawResId = CosmicVideo.SOLAR_ECLIPSE,
                modifier = Modifier.fillMaxSize(),
                overlayColor = CosmicVideo.SOLAR_ECLIPSE_SCRIM
            )
        }

        // ── Canvas Ambient Physics & Celestial Particles ──
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.16f)
            val baseRadius = size.width * 0.38f

            // Radial Indigo-Gold Cosmic Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF432371).copy(alpha = 0.45f * haloAlpha),
                        StardustGold.copy(alpha = 0.18f * haloAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = baseRadius * 1.7f
                ),
                center = center,
                radius = baseRadius * 1.7f
            )

            // Outer Celestial Orbit Ring
            drawCircle(
                color = StardustGold.copy(alpha = 0.22f),
                radius = baseRadius * haloPulse,
                center = center,
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            )

            // Orbiting Stardust Particles
            for (i in 0 until 8) {
                val angle = Math.toRadians((i * 45.0 + starAngle))
                val r = baseRadius * haloPulse
                val px = center.x + r * cos(angle).toFloat()
                val py = center.y + r * sin(angle).toFloat()
                drawCircle(
                    color = if (i % 2 == 0) StardustGold else AccentIvory,
                    radius = if (i % 2 == 0) 2.5.dp.toPx() else 1.8.dp.toPx(),
                    center = Offset(px, py)
                )
            }
        }

        // ── Scrollable Paywall Content ──
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // ── Top Bar: Close "X" Button ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(SystemDarkElevated)
                        .border(0.5.dp, SeparatorColor, CircleShape)
                        .iosPressable(hapticType = HapticFeedbackType.Light) {
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ── Hero Crown Icon ──
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                StardustGold.copy(alpha = 0.35f),
                                CardBackgroundElevated
                            )
                        )
                    )
                    .border(1.2.dp, StardustGold.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = "Orbitara Pro",
                    tint = StardustGold,
                    modifier = Modifier.size(38.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ── Headline & Contextual Framing ──
            Text(
                text = "NASA JPL EPHEMERIS · ORBITARA PRO",
                style = OrbitaraEyebrow,
                color = StardustGold,
                letterSpacing = 2.sp,
                fontSize = 11.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            val (headline, subheadline) = remember(paywallContext) {
                when (paywallContext) {
                    is PaywallContext.AskLimit ->
                        "Continue Without Limits" to "Your credits are paused. Unlock unlimited AI conversations and deep astronomical clarity."
                    is PaywallContext.FeatureGate ->
                        "Unlock ${paywallContext.feature}" to "Access NASA JPL ephemeris timing, deep relationship match, and continuous guidance."
                    is PaywallContext.StreakRisk ->
                        "Protect Your ${paywallContext.streakDays}-Day Streak" to "Keep your daily ritual alive with unmetered access and priority AI answers."
                    is PaywallContext.Tarot ->
                        "Unlock Deep Tarot Wisdom" to "Draw full 3-card spreads, receive deep multi-dimensional card synthesis, and master your path."
                    is PaywallContext.Relationship ->
                        "Unlock Deep Couple Connection" to "Map both your charts together across 12 life areas for unfiltered relationship truth."
                    else ->
                        "Unlock Your Full\nAstrological Blueprint" to "NASA JPL planetary transits, unmetered AI guidance, and your personalized karmic timeline."
                }
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = AccentIvory,
                textAlign = TextAlign.Center,
                lineHeight = 32.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subheadline,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // ── The 4 Core Luxury Value Pillars ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SystemDarkElevated)
                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(16.dp))
                    .padding(vertical = 8.dp)
            ) {
                PaywallValueRow(
                    icon = Icons.Rounded.Psychology,
                    title = "Unmetered AI Oracle",
                    subtitle = "Unlimited life questions with zero token costs & no cooldowns."
                )
                HorizontalDivider(color = SeparatorColor, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                PaywallValueRow(
                    icon = Icons.Rounded.Explore,
                    title = "NASA JPL Ephemeris Precision",
                    subtitle = "Arc-second accuracy for live planetary transits & dasha cycles."
                )
                HorizontalDivider(color = SeparatorColor, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                PaywallValueRow(
                    icon = Icons.Rounded.Favorite,
                    title = "Deep Relationship Match",
                    subtitle = "Full couple compatibility overlays & mutual karmic anchors."
                )
                HorizontalDivider(color = SeparatorColor, thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                PaywallValueRow(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = "Monthly Bonus Credits",
                    subtitle = "Up to +1,500 monthly credits delivered directly to your wallet."
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // ── 3-Tier Direct Pricing Selector ──
            Text(
                text = "CHOOSE YOUR PLAN",
                style = OrbitaraEyebrow,
                color = LabelTertiary,
                fontSize = 10.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Dynamic Pricing from Google Play / RevenueCat
            val dynamicSavings = PricingFormatter.savingPercent(resolvedAnnual, resolvedMonthly) ?: 40
            val annualPerMonth = PricingFormatter.annualPerMonthLabel(resolvedAnnual)
            val annualHeadlinePrice = if (annualPerMonth != null) "~$annualPerMonth / mo" else (resolvedAnnual?.product?.price?.formatted?.let { "$it / yr" } ?: PricingFormatter.PRICE_PENDING)
            val monthlyPriceStr = resolvedMonthly?.product?.price?.formatted?.let { "$it / mo" } ?: PricingFormatter.PRICE_PENDING
            val weeklyPriceStr = resolvedWeekly?.product?.price?.formatted?.let { "$it / wk" } ?: PricingFormatter.PRICE_PENDING

            // Tier 1: ANNUAL (VIP Best Value - High Conversion Psychology)
            PlanCard(
                tier = SubscriptionTier.ANNUAL,
                isSelected = selectedTier == SubscriptionTier.ANNUAL,
                badge = "BEST VALUE · SAVE $dynamicSavings% · 84% CHOOSE THIS",
                badgeColor = StardustGold,
                title = "VIP Annual Pass",
                headlinePrice = annualHeadlinePrice,
                billingNote = "Direct 12-Month Access · ~$0.19 / day",
                bonusCredits = "+1,500 Credits / mo (Yours to Keep)",
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    selectedTier = SubscriptionTier.ANNUAL
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Tier 2: MONTHLY (Flexible)
            PlanCard(
                tier = SubscriptionTier.MONTHLY,
                isSelected = selectedTier == SubscriptionTier.MONTHLY,
                badge = null,
                badgeColor = Color.Transparent,
                title = "Monthly Flexible Pass",
                headlinePrice = monthlyPriceStr,
                billingNote = "Flexible Monthly Access",
                bonusCredits = "+420 Credits / mo",
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    selectedTier = SubscriptionTier.MONTHLY
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Tier 3: WEEKLY (Decoy Option)
            PlanCard(
                tier = SubscriptionTier.WEEKLY,
                isSelected = selectedTier == SubscriptionTier.WEEKLY,
                badge = "SHORT TERM",
                badgeColor = LabelTertiary,
                title = "Weekly Access Pass",
                headlinePrice = weeklyPriceStr,
                billingNote = "Instant Weekly Access",
                bonusCredits = "+100 Credits / wk",
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    selectedTier = SubscriptionTier.WEEKLY
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── Psychological Trust & Credit Assurance ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF161922))
                    .border(0.5.dp, StardustGold.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = StardustGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Accumulated credits never expire and stay in your wallet even if your plan changes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccentIvory,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Error display if any
            if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = DestructiveRed,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            // ── Shimmering Golden CTA Button ──
            val ctaText = remember(selectedTier, dynamicSavings) {
                when (selectedTier) {
                    SubscriptionTier.ANNUAL -> "Unlock VIP Annual Access · Save $dynamicSavings%"
                    SubscriptionTier.MONTHLY -> "Unlock Monthly Access"
                    SubscriptionTier.WEEKLY -> "Unlock Weekly Access"
                }
            }

            val ctaInteraction = remember { MutableInteractionSource() }
            val isCtaPressed by ctaInteraction.collectIsPressedAsState()
            val ctaScale by animateFloatAsState(
                targetValue = if (isCtaPressed) 0.97f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f),
                label = "cta_scale"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(ctaScale)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                StardustGold,
                                Color(0xFFFFB300),
                                StardustGold
                            )
                        )
                    )
                    .clickable(
                        interactionSource = ctaInteraction,
                        indication = null,
                        enabled = !isProcessing
                    ) {
                        haptic.play(HapticFeedbackType.Medium)
                        isProcessing = true
                        errorMessage = null

                        val chosenPkg = when (selectedTier) {
                            SubscriptionTier.ANNUAL -> resolvedAnnual
                            SubscriptionTier.MONTHLY -> resolvedMonthly
                            SubscriptionTier.WEEKLY -> resolvedWeekly
                        }

                        if (chosenPkg != null) {
                            billing?.purchaseSubscription(chosenPkg)
                        } else {
                            // Fallback direct billing flow
                            (context as? Activity)?.let { act ->
                                billing?.launchBillingFlow(act)
                            }
                        }
                    }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = SystemDarkBackground,
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = ctaText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = SystemDarkBackground
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = SystemDarkBackground,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ── Trust & Compliance Bar ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = LabelTertiary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "NASA JPL Ephemeris Precision • 100% Encrypted & Private",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ── Legal Links & Credits Shortcut ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Terms of Service",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    modifier = Modifier.clickable {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://orbitara.com/terms")))
                        }
                    }
                )
                Text(text = "  •  ", color = LabelTertiary, style = MaterialTheme.typography.labelSmall)
                Text(
                    text = "Privacy Policy",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    modifier = Modifier.clickable {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://orbitara.com/privacy")))
                        }
                    }
                )
                Text(text = "  •  ", color = LabelTertiary, style = MaterialTheme.typography.labelSmall)
                Text(
                    text = "Buy Credits Only",
                    style = MaterialTheme.typography.labelSmall,
                    color = StardustGold,
                    modifier = Modifier.clickable {
                        haptic.play(HapticFeedbackType.Selection)
                        onNavigateToCredits()
                    }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

/**
 * Value Row for Core Benefits.
 */
@Composable
private fun PaywallValueRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(StardustGold.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = StardustGold,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = AccentIvory,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp
            )
        }
    }
}

/**
 * Interactive Subscription Plan Card with fluid selection physics.
 */
@Composable
private fun PlanCard(
    tier: SubscriptionTier,
    isSelected: Boolean,
    badge: String?,
    badgeColor: Color,
    title: String,
    headlinePrice: String,
    billingNote: String,
    bonusCredits: String,
    onClick: () -> Unit
) {
    val animatedBorderWidth by animateDpAsState(
        targetValue = if (isSelected) 1.5.dp else 0.5.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f),
        label = "border_width"
    )
    val animatedBg by animateColorAsState(
        targetValue = if (isSelected) StardustGold.copy(alpha = 0.08f) else SystemDarkElevated,
        animationSpec = tween(220),
        label = "bg_color"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "planBorder")
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerPhase"
    )

    val borderBrush = if (isSelected) {
        Brush.sweepGradient(
            listOf(
                StardustGold,
                AccentIvory,
                StardustGold.copy(alpha = 0.4f),
                StardustGold
            )
        )
    } else {
        Brush.linearGradient(listOf(SeparatorColor, SeparatorColor))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(animatedBg)
            .border(animatedBorderWidth, borderBrush, RoundedCornerShape(16.dp))
            .iosPressable(pressedScale = 0.98f, hapticType = HapticFeedbackType.Selection) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Content: Title + Subtitle
            Column(modifier = Modifier.weight(1f)) {
                if (badge != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(badgeColor.copy(alpha = 0.2f))
                            .border(0.5.dp, badgeColor, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = badge,
                            style = OrbitaraEyebrow,
                            color = badgeColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = AccentIvory,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = billingNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    fontSize = 11.sp
                )
            }

            // Right Content: Headline Price + Bonus Credits
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = headlinePrice,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isSelected) StardustGold else AccentIvory,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF2C2214))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = bonusCredits,
                        style = OrbitaraTechnical,
                        color = StardustGold,
                        fontSize = 9.sp
                    )
                }
            }
        }
    }
}
