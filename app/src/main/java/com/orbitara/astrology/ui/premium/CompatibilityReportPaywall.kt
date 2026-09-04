package com.orbitara.astrology.ui.premium

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.CompatibilityReportData
import com.orbitara.astrology.data.CompatibilityReportService
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.PosterStock
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

private val VelvetNight = Color(0xFF0D0610)
private val VelvetPlum = Color(0xFF1C0A1A)
private val SolarGold = Color(0xFFF59E0B)
private val AmberGlow = Color(0xFFD97706)
private val ImperialRose = Color(0xFFE11D48)

@Composable
fun CompatibilityReportPaywall(onDismiss: () -> Unit) {
    val billingManager = SubscriptionManager.billingManager
    val reportPackage by billingManager?.compatibilityReportPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = com.orbitara.astrology.data.BillingManager.PurchaseState())
        ?: remember { mutableStateOf(com.orbitara.astrology.data.BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    val isPremium by SubscriptionManager.isPremiumUser
    val haptic = rememberHapticFeedback()
    val isProcessing = purchaseResult is PurchaseResult.InProgress

    val rawPrice = PricingFormatter.oneTimePrice(reportPackage)
    val price = if (rawPrice == PricingFormatter.PRICE_PENDING || rawPrice.isBlank()) "$9.99" else rawPrice

    LaunchedEffect(isPremium) {
        AnalyticsManager.logScreenView(
            if (isPremium) "Paywall_ExtraReport" else "Paywall_CompatibilityUpsell",
            "CompatibilityReportPaywall",
        )
    }

    LaunchedEffect(purchaseResult, SubscriptionManager.canOpenCompatibilityReport) {
        if (purchaseResult is PurchaseResult.Success &&
            SubscriptionManager.canOpenCompatibilityReport
        ) {
            delay(1200)
            billingManager?.consumePurchaseResult()
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VelvetNight)
    ) {
        // Dynamic alive celestial backdrop
        LivingSynastryCosmos(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))

            // ── Minimalist Luxury Top Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(SolarGold.copy(alpha = 0.12f))
                        .border(0.8.dp, SolarGold.copy(alpha = 0.35f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SolarGold)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "DEEP SYNASTRY DOSSIER",
                        style = OrbitaraEyebrow,
                        color = SolarGold,
                        fontSize = 9.sp,
                        letterSpacing = 1.3.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Balance placeholder for center alignment
                Spacer(modifier = Modifier.size(36.dp))
            }

            // ── Main Compact Content ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Interactive alive celestial gyroscopic orbit canvas
                AliveCelestialHarmonics(modifier = Modifier.size(130.dp))

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "The Complete Natal Bond",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    fontSize = 26.sp,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Your match score is free. The 4-page written dossier reveals the exact planetary geometry, karmic tests, and long-term trajectory.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth(0.95f),
                )

                Spacer(modifier = Modifier.height(18.dp))

                // ── Interactive Multi-Page Live Sample Preview ──
                InteractiveSampleProofViewer()

                Spacer(modifier = Modifier.height(16.dp))

                // ── Compact 3-Column Value Trio ──
                PsychologicalValueTrio()

                Spacer(modifier = Modifier.height(16.dp))

                // ── Single High-Conversion Price Anchor ──
                OneTimePriceCard(price = price)

                Spacer(modifier = Modifier.height(12.dp))

                // Trust reassurance badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = SuccessGreen.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Encrypted & Private · Instant PDF Download · 30-Day Guarantee",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 10.sp
                    )
                }

                PurchaseResultBanner(
                    result = purchaseResult,
                    onDismiss = { billingManager?.consumePurchaseResult() },
                    modifier = Modifier.padding(top = 12.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))
            }

            // ── Bottom Fixed Psychological High-Converting CTA ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentAlignment = Alignment.Center
            ) {
                PsychologicalGoldCta(
                    price = price,
                    isProcessing = isProcessing,
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        billingManager?.purchaseCompatibilityReport()
                    }
                )
            }
        }
    }
}

/**
 * Interactive multi-page live sample proof.
 * Allows the buyer to flip through all 4 real pages rendered natively from CompatibilityPrintRenderer.
 * Seeing the genuine multi-page craftsmanship in Ivory or Midnight maximizes purchase intent.
 */
@Composable
private fun InteractiveSampleProofViewer() {
    var selectedPage by remember { mutableStateOf(1) }
    var selectedStock by remember { mutableStateOf(PosterStock.Midnight) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    val haptic = rememberHapticFeedback()

    val pageTitles = listOf(
        1 to "1 · Natal Blueprint",
        2 to "2 · Four Pillars",
        3 to "3 · Alchemy & Karma",
        4 to "4 · Celestial Timing"
    )

    LaunchedEffect(selectedPage, selectedStock) {
        isLoading = true
        previewBitmap = withContext(Dispatchers.Default) {
            val sampleReading = CompatibilityEngine.read(
                userSign = "Leo",
                partnerSign = "Libra",
                userDay = 15,
                userMonth = 8,
                partnerDay = 7,
                partnerMonth = 10,
            )
            val sampleData = CompatibilityReportService.assemble(
                userName = "Elena",
                partnerName = "Julian",
                userSign = "Leo",
                partnerSign = "Libra",
                userBirthDate = "15 August 1996",
                partnerBirthDate = "7 October 1995",
                reading = sampleReading,
                aiInsight = "Sun in sextile generates effortless mutual celebration. Elena provides the incandescent ignition while Julian supplies the harmonic architectural balance.",
            )
            CompatibilityPrintRenderer.renderPreview(sampleData, selectedStock, 640, selectedPage)
        }
        isLoading = false
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .background(VelvetPlum.copy(alpha = 0.5f))
            .border(1.dp, SolarGold.copy(alpha = 0.22f), RoundedCornerShape(CosmicRadius.Large.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Page Selection Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            pageTitles.forEach { (page, label) ->
                val isSelected = selectedPage == page
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) SolarGold.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.04f)
                        )
                        .border(
                            0.8.dp,
                            if (isSelected) SolarGold else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            selectedPage = page
                        }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Page $page",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) SolarGold else Color.White.copy(alpha = 0.6f),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // PDF Live Preview Card
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .aspectRatio(612f / 792f)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = previewBitmap,
                transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(200)) },
                label = "preview_crossfade"
            ) { bmp ->
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Sample report preview page $selectedPage",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = SolarGold,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // Top-left watermark proof pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(VelvetNight.copy(alpha = 0.88f))
                    .border(0.6.dp, SolarGold.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = pageTitles.firstOrNull { it.first == selectedPage }?.second?.uppercase()
                        ?: "PAGE $selectedPage",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            // Bottom-right 4-page vector badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ImperialRose.copy(alpha = 0.9f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "4-PAGE VECTOR PDF",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Stock toggle (Midnight / Ivory)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Preview Style: ",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.width(6.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                    .padding(2.dp)
            ) {
                listOf(
                    PosterStock.Midnight to "Midnight",
                    PosterStock.Ivory to "Ivory"
                ).forEach { (stock, title) ->
                    val isCur = selectedStock == stock
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (isCur) SolarGold else Color.Transparent)
                            .clickable {
                                if (!isCur) {
                                    haptic.play(HapticFeedbackType.Selection)
                                    selectedStock = stock
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCur) VelvetNight else Color.White.copy(alpha = 0.7f),
                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3-Column compact psychological micro-cards. Fits cleanly without user scroll fatigue.
 */
@Composable
private fun PsychologicalValueTrio() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MicroFeatureCard(
            title = "EPHEMERIS",
            subtitle = "Exact synastry aspects & degree angles",
            modifier = Modifier.weight(1f)
        )
        MicroFeatureCard(
            title = "KARMIC TRUTHS",
            subtitle = "Blind spots, growth & shadow dynamic",
            modifier = Modifier.weight(1f)
        )
        MicroFeatureCard(
            title = "HEIRLOOM PDF",
            subtitle = "Gallery vector print in 2 paper styles",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MicroFeatureCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = OrbitaraEyebrow,
            color = SolarGold,
            fontSize = 8.5.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 10.sp,
            lineHeight = 13.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * High-conversion single price anchor card.
 */
@Composable
private fun OneTimePriceCard(price: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        VelvetPlum.copy(alpha = 0.7f),
                        VelvetNight.copy(alpha = 0.9f)
                    )
                )
            )
            .border(1.dp, SolarGold.copy(alpha = 0.35f), RoundedCornerShape(CosmicRadius.Large.dp))
            .padding(vertical = 16.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(SolarGold)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "ONE-TIME PURCHASE · YOURS FOREVER",
                style = OrbitaraEyebrow,
                color = SolarGold,
                fontSize = 9.5.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(SolarGold)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = price,
                style = MaterialTheme.typography.serifDisplayLarge,
                color = Color.White,
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = OrbitaraSerifFamily
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "lifetime access",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Includes both Ivory & Midnight 4-page PDF downloads. No subscription, ever.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Psychological CTA Button:
 * Color psychology leverages Solar Amber Gold to Imperial Velvet Rose.
 * Warm golden hues trigger immediate high-value perception and commitment,
 * while breathing ambient glow draws the eye into the action.
 */
@Composable
private fun PsychologicalGoldCta(
    price: String,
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

    val sweep = rememberInfiniteTransition(label = "gold_sweep")
    val sweepX by sweep.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_x"
    )

    val pulseAura = rememberInfiniteTransition(label = "pulse_aura")
    val auraAlpha by pulseAura.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        // Ambient breathing aura underneath button
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .height(56.dp)
                .blur(20.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(SolarGold.copy(alpha = auraAlpha))
        )

        // Main CTA Pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(
                        if (isProcessing) {
                            listOf(SolarGold.copy(alpha = 0.5f), AmberGlow.copy(alpha = 0.5f))
                        } else {
                            listOf(SolarGold, AmberGlow, ImperialRose)
                        }
                    )
                )
                .border(1.2.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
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
                    color = VelvetNight,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = VelvetNight,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Unlock Complete Dossier • $price",
                        style = MaterialTheme.typography.titleMedium,
                        color = VelvetNight,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        letterSpacing = 0.3.sp
                    )
                }
            }
        }
    }
}

/**
 * Pure alive Canvas visual language without emojis.
 * Draws two interlocking harmonic celestial rings that rotate and breathe with stardust nodes.
 */
@Composable
private fun AliveCelestialHarmonics(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "harmonics")
    val rotationA by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotA"
    )
    val rotationB by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(28_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotB"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(
        modifier = modifier.drawBehind {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2.3f) * pulse

            // Background subtle resonance glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SolarGold.copy(alpha = 0.18f), Color.Transparent),
                    center = center,
                    radius = radius * 1.5f
                ),
                radius = radius * 1.5f,
                center = center
            )

            // Orbit Ring A (Left Sun Sign)
            val offsetA = Offset(center.x - radius * 0.35f, center.y)
            drawCircle(
                color = SolarGold.copy(alpha = 0.35f),
                radius = radius * 0.65f,
                center = offsetA,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Orbit Ring B (Right Sun Sign)
            val offsetB = Offset(center.x + radius * 0.35f, center.y)
            drawCircle(
                color = ImperialRose.copy(alpha = 0.35f),
                radius = radius * 0.65f,
                center = offsetB,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Harmonic Nodes on Ring A
            val radA = Math.toRadians(rotationA.toDouble())
            val nodeAx = offsetA.x + (radius * 0.65f) * cos(radA).toFloat()
            val nodeAy = offsetA.y + (radius * 0.65f) * sin(radA).toFloat()
            drawCircle(
                color = SolarGold,
                radius = 3.5.dp.toPx(),
                center = Offset(nodeAx, nodeAy)
            )

            // Harmonic Nodes on Ring B
            val radB = Math.toRadians(rotationB.toDouble())
            val nodeBx = offsetB.x + (radius * 0.65f) * cos(radB).toFloat()
            val nodeBy = offsetB.y + (radius * 0.65f) * sin(radB).toFloat()
            drawCircle(
                color = ImperialRose,
                radius = 3.5.dp.toPx(),
                center = Offset(nodeBx, nodeBy)
            )

            // Central Sacred Fusion Compass Star at intersection
            val starPath = Path().apply {
                val starR = 7.dp.toPx() * pulse
                moveTo(center.x, center.y - starR)
                lineTo(center.x + starR * 0.35f, center.y - starR * 0.35f)
                lineTo(center.x + starR, center.y)
                lineTo(center.x + starR * 0.35f, center.y + starR * 0.35f)
                lineTo(center.x, center.y + starR)
                lineTo(center.x - starR * 0.35f, center.y + starR * 0.35f)
                lineTo(center.x - starR, center.y)
                lineTo(center.x - starR * 0.35f, center.y - starR * 0.35f)
                close()
            }
            drawPath(path = starPath, color = Color.White)
        }
    )
}

/**
 * Alive ambient cosmos with subtle drifting starlight.
 */
@Composable
private fun LivingSynastryCosmos(modifier: Modifier = Modifier) {
    val drift = rememberInfiniteTransition(label = "cosmos")
    val phase by drift.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(40_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Box(
        modifier = modifier.drawBehind {
            val rad = Math.toRadians(phase.toDouble())
            val cx = size.width * (0.5f + 0.25f * cos(rad).toFloat())
            val cy = size.height * (0.25f + 0.15f * sin(rad).toFloat())

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ImperialRose.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.width * 0.9f
                ),
                radius = size.width * 0.9f,
                center = Offset(cx, cy)
            )

            val cx2 = size.width * (0.5f - 0.25f * cos(rad).toFloat())
            val cy2 = size.height * (0.65f - 0.15f * sin(rad).toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(SolarGold.copy(alpha = 0.12f), Color.Transparent),
                    center = Offset(cx2, cy2),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(cx2, cy2)
            )
        }
    )
}
