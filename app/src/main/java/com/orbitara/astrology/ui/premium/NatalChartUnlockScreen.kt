package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.OrbitaraAstrolabeMark
import com.orbitara.astrology.ui.components.StatusBarScrim
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

/**
 * High-conversion, honest Natal Chart Paywall.
 *
 * Designed with modern iOS & Android best practices:
 * - Persistent/Sticky Bottom CTA in the thumb zone (never buried or lost).
 * - 100% Dual-Theme Native: Works flawlessly in Solar Parchment & Celestial Obsidian.
 * - Clear one-time pricing ($4.99) with zero subscription lock-in.
 * - Tangible feature breakdown (12 Houses, Vedic + Western, PDF Print Studio).
 * - Bespoke Orbitara Astrolabe centerpiece instead of generic illustrations.
 */
@Composable
fun NatalChartUnlockScreen(onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)

    val billingManager = SubscriptionManager.billingManager
    val chartPackage by billingManager?.natalChartPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = com.orbitara.astrology.data.BillingManager.PurchaseState())
        ?: remember { mutableStateOf(com.orbitara.astrology.data.BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    val haptic = rememberHapticFeedback()
    val isProcessing = purchaseResult is PurchaseResult.InProgress

    val price = PricingFormatter.natalChartPrice(chartPackage)
    val unlockCta = PricingFormatter.ctaWithPrice("Unlock Full Natal Chart", chartPackage, PricingFormatter.FALLBACK_NATAL_CHART_PRICE)

    val isDark = OrbitaraTheme.colors.isDark
    val bgColor = OrbitaraTheme.colors.canvas
    val cardBg = OrbitaraTheme.colors.cardElevated
    val cardBorder = OrbitaraTheme.colors.separatorOpaque
    val goldAccent = OrbitaraTheme.colors.accentGold
    val textPrimary = OrbitaraTheme.colors.textPrimary
    val textSecondary = OrbitaraTheme.colors.textSecondary
    val textTertiary = OrbitaraTheme.colors.textMuted

    var showTermsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AnalyticsManager.logScreenView("Paywall_NatalChart", "NatalChartUnlockScreen")
    }

    LaunchedEffect(purchaseResult) {
        if (purchaseResult is PurchaseResult.Success && SubscriptionManager.hasNatalChartAccess) {
            delay(1400)
            billingManager?.consumePurchaseResult()
            onDismiss()
        }
    }

    if (showTermsSheet) {
        TermsAndPrivacySheet(
            palette = PaywallPalette.Chart,
            onDismiss = { showTermsSheet = false }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        // Deep ambient glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                goldAccent.copy(alpha = if (isDark) 0.12f else 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height * 0.18f),
                            radius = size.width * 0.85f
                        )
                    )
                }
        )

        // ── Main Scrollable Body ──
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))

            // ── Top Navigation Bar: Close + Restore ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                TextButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        billingManager?.restorePurchases()
                    }
                ) {
                    Text(
                        text = "RESTORE",
                        style = OrbitaraEyebrow,
                        color = textSecondary,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ── Hero Section ──
            OrbitaraAstrolabeMark(
                size = 84.dp,
                modifier = Modifier.size(84.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Eyebrow Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(goldAccent.copy(alpha = if (isDark) 0.14f else 0.10f))
                    .border(0.6.dp, goldAccent.copy(alpha = 0.35f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "LIFETIME BLUEPRINT • CAST ONCE & KEEP",
                    style = OrbitaraEyebrow,
                    color = goldAccent,
                    fontSize = 10.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Your Full Natal Blueprint",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.3.sp
                ),
                color = textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "The exact astronomical sky above your birthplace at the minute you arrived — translated into your personal Vedic & Western life map.",
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // ── Prominent Value & Price Card ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "ONE-TIME PURCHASE",
                        style = OrbitaraEyebrow,
                        color = goldAccent,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = price,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFamily = OrbitaraSerifFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 36.sp
                        ),
                        color = textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pay once · Yours forever on every device",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ── What You Unlock: High-Value Tangible Deliverables ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "WHAT YOU UNLOCK",
                    style = OrbitaraEyebrow,
                    color = textTertiary,
                    letterSpacing = 1.4.sp,
                    fontSize = 10.5.sp,
                    modifier = Modifier.padding(start = 4.dp)
                )

                NatalFeatureRow(
                    title = "House-by-House Destiny Blueprint",
                    subtitle = "Deep interpretations for all 12 astrological houses: purpose, wealth, career, relationships, and karma.",
                    isDark = isDark,
                    goldAccent = goldAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                )

                NatalFeatureRow(
                    title = "Vedic Kundli & Western Wheels",
                    subtitle = "Interactive dual-tradition chart wheels calculated via classical Lahiri sidereal ephemeris.",
                    isDark = isDark,
                    goldAccent = goldAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                )

                NatalFeatureRow(
                    title = "All Planetary Placements & Dignities",
                    subtitle = "Exact degrees, signs, houses, nakshatras, and planetary dignities for Sun, Moon, and all 9 Grahas.",
                    isDark = isDark,
                    goldAccent = goldAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                )

                NatalFeatureRow(
                    title = "Vector PDF Print Studio",
                    subtitle = "Export high-resolution, gallery-quality printable posters in A4, A3, and US Letter sizes anytime.",
                    isDark = isDark,
                    goldAccent = goldAccent,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    cardBg = cardBg,
                    cardBorder = cardBorder
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── Scientific Integrity Footnote ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NASA JPL Ephemeris · Sub-arcsecond astronomical accuracy",
                    style = OrbitaraTechnical,
                    color = textTertiary,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center
                )
            }

            // Purchase Error Banner
            if (purchaseResult is PurchaseResult.Error) {
                Spacer(modifier = Modifier.height(16.dp))
                PurchaseResultBanner(
                    result = purchaseResult,
                    onDismiss = { billingManager?.consumePurchaseResult() },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            // Bottom spacer so content can scroll past the sticky dock
            Spacer(modifier = Modifier.height(130.dp))
        }

        // ── Sticky Bottom Buying Dock (Always in the thumb zone) ──
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            // Gradient fade behind sticky CTA
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                bgColor.copy(alpha = 0.88f),
                                bgColor
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Persistent Golden Shimmer CTA Button
                NatalShimmerBuyButton(
                    text = unlockCta,
                    isProcessing = isProcessing,
                    isDark = isDark,
                    goldAccent = goldAccent,
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        billingManager?.purchaseNatalChart()
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "One-time purchase · Lifetime access · Never renews",
                    style = MaterialTheme.typography.bodySmall,
                    color = textTertiary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Terms of Service",
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary.copy(alpha = 0.75f),
                        fontSize = 10.5.sp,
                        modifier = Modifier.clickable { showTermsSheet = true }
                    )
                    Text(
                        text = "•",
                        fontSize = 10.sp,
                        color = textTertiary
                    )
                    Text(
                        text = "Privacy Policy",
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary.copy(alpha = 0.75f),
                        fontSize = 10.5.sp,
                        modifier = Modifier.clickable { showTermsSheet = true }
                    )
                }
            }
        }

        StatusBarScrim(modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun NatalFeatureRow(
    title: String,
    subtitle: String,
    isDark: Boolean,
    goldAccent: Color,
    textPrimary: Color,
    textSecondary: Color,
    cardBg: Color,
    cardBorder: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(0.8.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(goldAccent.copy(alpha = if (isDark) 0.18f else 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = goldAccent,
                modifier = Modifier.size(12.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = textPrimary,
                fontSize = 13.5.sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = textSecondary,
                lineHeight = 18.sp,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun NatalShimmerBuyButton(
    text: String,
    isProcessing: Boolean,
    isDark: Boolean,
    goldAccent: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "natal_cta_scale"
    )

    val sweep = rememberInfiniteTransition(label = "natal_cta_sweep")
    val sweepX by sweep.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_x"
    )

    val buttonDarkText = Color(0xFF141310)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(27.dp))
            .background(
                Brush.horizontalGradient(
                    if (isProcessing) {
                        listOf(goldAccent.copy(alpha = 0.5f), goldAccent.copy(alpha = 0.5f))
                    } else {
                        listOf(
                            Color(0xFFE8C872),
                            Color(0xFFD4AF37),
                            Color(0xFFE8C872)
                        )
                    }
                )
            )
            .drawBehind {
                if (!isProcessing) {
                    val bandWidth = size.width * 0.35f
                    val start = size.width * sweepX
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.45f),
                                Color.Transparent
                            ),
                            startX = start,
                            endX = start + bandWidth
                        )
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isProcessing,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isProcessing) {
            CircularProgressIndicator(
                color = buttonDarkText,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = buttonDarkText,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                letterSpacing = 0.3.sp
            )
        }
    }
}
