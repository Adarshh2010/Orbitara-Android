package com.orbitara.astrology.ui.premium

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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.StatusBarScrim
import com.orbitara.astrology.ui.components.VideoBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private val ObservatoryNavy = Color(0xFF17233D)
private val ObservatoryNavyDeep = Color(0xFF0E1626)
// ASTROLOGER_ANCHOR = "$120" is deliberately not redefined. See the KDoc on PriceAnchor for why a
// struck-through reference price against a service this app does not sell is a fabricated anchor
// rather than a discount. Do not reintroduce one without a real, citable reference price.

@Composable
fun NatalChartUnlockScreen(onDismiss: () -> Unit) {
    val billingManager = SubscriptionManager.billingManager
    val chartPackage by billingManager?.natalChartPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = com.orbitara.astrology.data.BillingManager.PurchaseState())
        ?: remember { mutableStateOf(com.orbitara.astrology.data.BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    val haptic = rememberHapticFeedback()
    val isProcessing = purchaseResult is PurchaseResult.InProgress

    val price = PricingFormatter.oneTimePrice(chartPackage)
    val unlockCta = PricingFormatter.ctaWithPrice("Unlock my chart", chartPackage)

    LaunchedEffect(Unit) {
        AnalyticsManager.logScreenView("Paywall_NatalChart", "NatalChartUnlockScreen")
    }

    LaunchedEffect(purchaseResult) {
        if (purchaseResult is PurchaseResult.Success && SubscriptionManager.hasNatalChartAccess) {
            delay(1600)
            billingManager?.consumePurchaseResult()
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObservatoryNavyDeep)
    ) {
        VideoBackground(
            rawResId = CosmicVideo.SOLAR_ECLIPSE,
            modifier = Modifier.fillMaxSize(),
            overlayColor = CosmicVideo.SOLAR_ECLIPSE_SCRIM
        )
        // Deep Central Glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(StardustGold.copy(alpha = 0.15f), Color.Transparent),
                            center = Offset(size.width / 2f, size.height * 0.25f),
                            radius = size.width * 0.8f
                        )
                    )
                }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                
                GeometricNatalChart()

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = "THE COMPLETE READING",
                    style = OrbitaraEyebrow,
                    color = StardustGold,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Your Natal Chart",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "The exact sky above your birthplace, at the minute you arrived — " +
                        "and what it says about the path you're walking.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp,
                    modifier = Modifier.fillMaxWidth(0.9f),
                )

                Spacer(modifier = Modifier.height(40.dp))
                
                PriceAnchor(price = price)

                Spacer(modifier = Modifier.height(40.dp))
                
                CredibilityPanel()

                Spacer(modifier = Modifier.height(24.dp))
                
                LifetimeNote()

                Spacer(modifier = Modifier.height(40.dp))
                
                PurchaseResultBanner(
                    result = purchaseResult,
                    onDismiss = { billingManager?.consumePurchaseResult() },
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // Bottom CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ShimmerGoldCta(
                        text = unlockCta,
                        isProcessing = isProcessing,
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            billingManager?.purchaseNatalChart()
                        }
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "Already purchased? Restore",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier
                            .clickable(enabled = !isProcessing) {
                                haptic.play(HapticFeedbackType.Light)
                                billingManager?.restorePurchases()
                            }
                            .padding(8.dp)
                    )
                }
            }
        }

        // Last child of the root Box, so it draws above the scrolling content.
        //
        // Without it the gold "Your digital artefact" heading scrolled up and rendered straight
        // through the system clock and signal icons — two sets of text overlapping, neither
        // readable. The top inset spacer inside the Column only offsets the content at rest; it
        // scrolls away with everything else.
        StatusBarScrim(modifier = Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun GeometricNatalChart() {
    val transition = rememberInfiniteTransition(label = "natal_spin")
    val slowSpin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(40_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "slow_spin"
    )

    Box(
        modifier = Modifier.size(160.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer glowing ring
        Box(
            modifier = Modifier
                .size(150.dp)
                .blur(20.dp)
                .clip(CircleShape)
                .background(StardustGold.copy(alpha = 0.1f))
        )
        
        Canvas(modifier = Modifier.size(140.dp).rotate(slowSpin)) {
            // Outer houses ring
            drawCircle(
                color = StardustGold.copy(alpha = 0.4f),
                radius = size.minDimension / 2f,
                style = Stroke(width = 1.dp.toPx())
            )
            
            // Inner zodiac ring
            drawCircle(
                color = StardustGold.copy(alpha = 0.2f),
                radius = size.minDimension / 2f - 16.dp.toPx(),
                style = Stroke(width = 1.dp.toPx())
            )
            
            // House division lines
            for (i in 0 until 12) {
                rotate(degrees = i * 30f) {
                    drawLine(
                        color = StardustGold.copy(alpha = 0.2f),
                        start = Offset(size.width / 2f, 16.dp.toPx()),
                        end = Offset(size.width / 2f, size.height / 2f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }
            
            // Center core
            drawCircle(
                color = ObservatoryNavyDeep,
                radius = 24.dp.toPx(),
            )
            drawCircle(
                color = StardustGold.copy(alpha = 0.5f),
                radius = 24.dp.toPx(),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
        
        // Counter rotating planetary nodes
        Canvas(modifier = Modifier.size(100.dp).rotate(-slowSpin * 1.5f)) {
            val radius = size.minDimension / 2f
            drawCircle(
                color = Color.White,
                radius = 3.dp.toPx(),
                center = Offset(size.width / 2f, 0f)
            )
            drawCircle(
                color = AccentGold,
                radius = 4.dp.toPx(),
                center = Offset(size.width, size.height / 2f)
            )
            drawCircle(
                color = AccentPurple,
                radius = 3.dp.toPx(),
                center = Offset(size.width / 2f, size.height)
            )
        }
    }
}


/**
 * The price, and what it buys. No comparison to a service Orbitara does not sell.
 *
 * ## The struck-through $120 is gone
 *
 * This block used to open with `ASTROLOGER_ANCHOR = "$120"` in a line-through style, captioned
 * "A private natal reading · varies by astrologer", directly above the real price. Three things
 * were wrong with it, in increasing order of seriousness.
 *
 * It was invented. No research produced $120; it is not sourced to a market survey, a competitor,
 * or a rate card. "Varies by astrologer" is the caption of someone who knows the number cannot be
 * defended.
 *
 * It anchored against a product this app does not offer. Orbitara has no human astrologers — there
 * is no consultation, no booking, no practitioner anywhere in the codebase. Presenting a
 * strike-through against a service the seller does not provide is not a discount, it is a
 * fabricated reference price. Under the Consumer Protection Act 2019 (India, the primary market)
 * and the EU Unfair Commercial Practices Directive, a reference price has to be one the trader
 * actually charged or that genuinely exists in the market.
 *
 * And it undersold the thing on the page. The chart is a computed artefact with a documented
 * method — sidereal, Lahiri, historical time zones, whole-sign houses — and the honest pitch is
 * what it *is*, permanently, for one payment. Comparing it to a stranger's hourly rate invites
 * the reader to think of it as a cheap substitute for something better.
 *
 * What replaces it is the durability claim, which is true and checkable: the entitlement is a
 * non-consumable, so RevenueCat reports it as active forever on every device the user signs into.
 * See `SubscriptionManager.NATAL_CHART_ENTITLEMENT_IDS`.
 */
@Composable
private fun PriceAnchor(price: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(CosmicRadius.Large.dp))
            .padding(vertical = 24.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Your chart, cast once and kept",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(1.dp)
                .background(StardustGold.copy(alpha = 0.4f)),
        )
        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Your digital artefact",
            style = MaterialTheme.typography.bodyMedium,
            color = StardustGold,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = price,
            style = MaterialTheme.typography.displayMedium,
            color = Color.White,
            fontFamily = OrbitaraSerifFamily,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "One payment · Unlocked for life",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.7f),
        )
    }
}


@Composable
private fun CredibilityPanel() {
    val rows = listOf(
        "Read through classical Vedic scholarship" to "Interpreted in the parampara of traditional jyotish — the same houses, yogas and dashas the old texts work from.",
        "Calculated from exact ephemeris" to "Planetary positions resolved to your precise birth minute and coordinates, not rounded to your sun sign.",
        "Your life path revealed" to "Ascendant, moon and the placements that shape how you love, work and decide — laid out house by house.",
        "The North Indian kundli, unlocked" to "Your full Vedic chart beside the western wheel — downloaded as a high-resolution PDF to print at any size."
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, (title, detail) ->
            if (index > 0) Spacer(modifier = Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(StardustGold.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = StardustGold,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.6f),
                        lineHeight = 22.sp,
                    )
                }
            }
        }
    }
}


@Composable
private fun LifetimeNote() {
    Text(
        text = "Unlocked for life. Download the PDF any time, on any device you sign in to — no expiry, no renewal.",
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
        lineHeight = 22.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(16.dp),
    )
}


@Composable
private fun ShimmerGoldCta(
    text: String,
    isProcessing: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "cta_scale"
    )

    val sweep = rememberInfiniteTransition(label = "cta_sweep")
    val sweepX by sweep.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_x"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .scale(scale)
            .clip(RoundedCornerShape(29.dp))
            .background(
                Brush.horizontalGradient(
                    if (isProcessing) {
                        listOf(StardustGold.copy(alpha = 0.5f), StardustGold.copy(alpha = 0.5f))
                    } else {
                        listOf(StardustGold, AccentGold, StardustGold)
                    }
                )
            )
            .drawBehind {
                if (!isProcessing) {
                    val bandWidth = size.width * 0.4f
                    val start = size.width * sweepX
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.4f),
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
                color = ObservatoryNavyDeep,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = ObservatoryNavyDeep,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp
            )
        }
    }
}
