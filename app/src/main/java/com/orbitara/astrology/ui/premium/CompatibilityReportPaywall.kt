package com.orbitara.astrology.ui.premium

import android.graphics.Bitmap
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Minimalist, Luxury Full-Screen Compatibility PDF Studio.
 *
 * Designed from the ground up:
 * - Direct options for two fine art stocks: Ivory (Light) and Midnight (Dark).
 * - Full-screen 4-page swipeable carousel (Page 1 preview, Pages 2-4 locked with frosted blur).
 * - Floating minimal unlock card: Dynamic RevenueCat pricing with zero bloated subheadings.
 * - Cute celestial celebration dialog upon successful purchase.
 * - Minimal top download icon: Exports PDF to device storage AND automatically saves report
 *   to "Your Reports" for permanent lifetime access.
 */
@Composable
fun CompatibilityReportPaywall(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()

    val billingManager = SubscriptionManager.billingManager
    val reportPackage by billingManager?.compatibilityReportPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    var isPurchasedLocally by remember { mutableStateOf(false) }
    val isUnlocked = isPurchasedLocally ||
            SubscriptionManager.canOpenCompatibilityReport

    val isProcessing = purchaseResult is PurchaseResult.InProgress

    val price = reportPackage?.product?.price?.formatted

    // Paper stock: Ivory (Light) or Midnight (Dark)
    var selectedStock by remember { mutableStateOf(PosterStock.Ivory) }

    // Download size: Print (12x18"), Gallery (18x24"), A2 (Collector)
    var selectedSize by remember { mutableStateOf(PosterSize.Small) }

    // Download state
    var isDownloading by remember { mutableStateOf(false) }

    // Cute celebration dialog on purchase success
    var showCelebration by remember { mutableStateOf(false) }

    LaunchedEffect(isUnlocked) {
        AnalyticsManager.logScreenView(
            if (isUnlocked) "Paywall_ExtraReport" else "Paywall_CompatibilityUpsell",
            "CompatibilityReportStudio",
        )
    }

    LaunchedEffect(purchaseResult) {
        if (purchaseResult is PurchaseResult.Success) {
            isPurchasedLocally = true
            showCelebration = true
            billingManager?.consumePurchaseResult()
        }
    }

    // User profile and partner profile resolution
    val userProfile = remember { UserManager.loadProfile(context) }
    val partnerProfile = remember { PartnerManager.getPartner(context) }

    val actualUserName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "You"
    val actualPartnerName = partnerProfile?.name?.takeIf { it.isNotBlank() } ?: "Your Person"
    val actualUserSign = userProfile?.zodiacSign?.name ?: "Leo"
    val actualPartnerSign = partnerProfile?.zodiacSign?.name ?: "Libra"
    val actualUserBirthDate = if (userProfile != null && userProfile.birthDay > 0) {
        "${userProfile.birthDay} ${monthName(userProfile.birthMonth)} ${userProfile.birthYear}"
    } else "15 August 1996"
    val actualPartnerBirthDate = if (partnerProfile != null && partnerProfile.birthDay > 0) {
        "${partnerProfile.birthDay} ${monthName(partnerProfile.birthMonth)} ${partnerProfile.birthYear}"
    } else "7 October 1995"

    var sampleData by remember { mutableStateOf<CompatibilityReportData?>(null) }

    LaunchedEffect(actualUserName, actualPartnerName) {
        val previewReading = CompatibilityEngine.read(
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userDay = userProfile?.birthDay ?: 15,
            userMonth = userProfile?.birthMonth ?: 8,
            partnerDay = partnerProfile?.birthDay ?: 7,
            partnerMonth = partnerProfile?.birthMonth ?: 10,
        )
        val teaserInsight = CompatibilityEngine.teaser(actualPartnerName, previewReading)
        val assembled = CompatibilityReportService.assemble(
            userName = actualUserName,
            partnerName = actualPartnerName,
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userBirthDate = actualUserBirthDate,
            partnerBirthDate = actualPartnerBirthDate,
            reading = previewReading,
            aiInsight = "$teaserInsight How your two charts align reveals a rare gravitational pull—balancing lessons you learn together with a deep, effortless understanding.",
        )
        sampleData = assembled
        // Pre-save report to library so user can access it anytime
        CompatibilityReportService.saveReport(context, assembled)
    }

    fun handleDownload() {
        val data = sampleData ?: return
        if (!isUnlocked) {
            haptic.play(HapticFeedbackType.Medium)
            billingManager?.purchaseCompatibilityReport()
            return
        }

        haptic.play(HapticFeedbackType.Light)
        isDownloading = true
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                // Also ensure saved in "Your Reports"
                CompatibilityReportService.saveReport(context, data)
                CompatibilityPrintRenderer.downloadPdf(context, data, selectedStock, selectedSize)
            }
            isDownloading = false
            when (result) {
                is SaveResult.Saved -> {
                    Toast.makeText(context, "Saved to Downloads & Your Reports", Toast.LENGTH_SHORT).show()
                }
                is SaveResult.NeedsShareFallback -> {
                    DownloadSaver.share(context, result.file, title = "${data.userName} & ${data.partnerName} Compatibility Blueprint")
                }
                is SaveResult.Failed -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { 4 })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0B10))
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        if (sampleData != null) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 104.dp, bottom = 48.dp)
            ) { pageIndex ->
                val pageNumber = pageIndex + 1
                val isPageLocked = pageNumber > 1 && !isUnlocked

                ArtisticPdfPage(
                    pageNumber = pageNumber,
                    reportData = sampleData!!,
                    stock = selectedStock,
                    isLocked = isPageLocked,
                    isProcessing = isProcessing,
                    price = price,
                    onUnlock = {
                        if (!isProcessing) {
                            haptic.play(HapticFeedbackType.Medium)
                            billingManager?.purchaseCompatibilityReport()
                        }
                    }
                )
            }
        } else {
            CircularProgressIndicator(
                color = AccentGold,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // ── Top Studio Header & Dual Selectors (Stock & Size) ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Action Bar (Close, Title, Download)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Close Button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                        .clickable {
                            haptic.play(HapticFeedbackType.Light)
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = "Compatibility Blueprint",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.4.sp
                    ),
                    color = Color.White
                )

                // Download Button (Exports in selected stock & size, saves to library)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isUnlocked) AccentGold.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.10f))
                        .border(
                            0.5.dp,
                            if (isUnlocked) AccentGold.copy(alpha = 0.50f) else Color.White.copy(alpha = 0.20f),
                            CircleShape
                        )
                        .clickable(enabled = !isDownloading) { handleDownload() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            color = AccentGold,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download Report",
                            tint = if (isUnlocked) AccentGold else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Studio Customization Controls: Stock (Ivory / Midnight) & Size (Print / Gallery / A2)
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaperStockToggle(
                    selectedStock = selectedStock,
                    onStockSelected = { stock ->
                        haptic.play(HapticFeedbackType.Selection)
                        selectedStock = stock
                    }
                )

                PosterSizeToggle(
                    selectedSize = selectedSize,
                    onSizeSelected = { size ->
                        haptic.play(HapticFeedbackType.Selection)
                        selectedSize = size
                    }
                )
            }
        }

        // ── Pager Indicator Dots ──
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(4) { idx ->
                val isActive = pagerState.currentPage == idx
                val dotWidth by animateDpAsState(
                    targetValue = if (isActive) 18.dp else 6.dp,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 500f),
                    label = "dotWidth"
                )
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(dotWidth)
                        .clip(CircleShape)
                        .background(
                            if (isActive) AccentGold else Color.White.copy(alpha = 0.28f)
                        )
                )
            }
        }

        // ── Cute Celebration Dialog upon Purchase Success ──
        if (showCelebration) {
            CuteCelebrationModal(
                onDismiss = { showCelebration = false }
            )
        }
    }
}

/**
 * High-aesthetic Paper Stock Toggle: Ivory (Light) and Midnight (Dark).
 */
@Composable
private fun PaperStockToggle(
    selectedStock: PosterStock,
    onStockSelected: (PosterStock) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PosterStock.entries.forEach { stock ->
            val isSelected = selectedStock == stock
            val animatedBg by animateColorAsState(
                targetValue = if (isSelected) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                label = "stockBg"
            )
            val animatedTextColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f),
                label = "stockText"
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(animatedBg)
                    .clickable { onStockSelected(stock) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Color swatch dot
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (stock == PosterStock.Ivory) Color(0xFFF6F1E6) else Color(0xFF0E0D14))
                        .border(
                            0.5.dp,
                            if (stock == PosterStock.Ivory) Color(0xFFC4B8A2) else AccentGold,
                            CircleShape
                        )
                )
                Text(
                    text = stock.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = animatedTextColor,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp
                )
            }
        }
    }
}

/**
 * High-aesthetic Poster Size Toggle: Print (12x18"), Gallery (18x24"), and A2.
 */
@Composable
private fun PosterSizeToggle(
    selectedSize: PosterSize,
    onSizeSelected: (PosterSize) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.5.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PosterSize.entries.forEach { size ->
            val isSelected = selectedSize == size
            val animatedBg by animateColorAsState(
                targetValue = if (isSelected) AccentGold.copy(alpha = 0.22f) else Color.Transparent,
                label = "sizeBg"
            )
            val animatedTextColor by animateColorAsState(
                targetValue = if (isSelected) AccentGold else Color.White.copy(alpha = 0.6f),
                label = "sizeText"
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(animatedBg)
                    .clickable { onSizeSelected(size) }
                    .padding(horizontal = 9.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = size.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = animatedTextColor,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp
                )
            }
        }
    }
}

/**
 * Individual Page Renderer with artistic presentation and soft frosted blur when locked.
 */
@Composable
private fun ArtisticPdfPage(
    pageNumber: Int,
    reportData: CompatibilityReportData,
    stock: PosterStock,
    isLocked: Boolean,
    isProcessing: Boolean,
    price: String?,
    onUnlock: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidth = configuration.screenWidthDp.dp
    val widthPx = with(density) { screenWidth.toPx() }.toInt().coerceAtMost(1600)

    var previewBitmap by remember(reportData, stock, pageNumber) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(reportData, stock, pageNumber) {
        previewBitmap = withContext(Dispatchers.IO) {
            CompatibilityPrintRenderer.renderPreview(reportData, stock, widthPx, pageNumber)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        // Outer paper container with fine letter-size proportions
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(612f / 792f)
                .shadow(elevation = 16.dp, shape = RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(if (stock == PosterStock.Ivory) Color(0xFFF6F1E6) else Color(0xFF0A0A10))
                .border(
                    width = 0.5.dp,
                    color = if (stock == PosterStock.Ivory) Color(0x33000000) else Color(0x33FFFFFF),
                    shape = RoundedCornerShape(12.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap!!.asImageBitmap(),
                    contentDescription = "Page $pageNumber",
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (isLocked) Modifier.blur(16.dp) else Modifier),
                    contentScale = ContentScale.Fit
                )
            } else {
                CircularProgressIndicator(
                    color = AccentGold,
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.dp
                )
            }

            // Locked Scrim & Minimal Floating Card
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (stock == PosterStock.Ivory)
                                Color.Black.copy(alpha = 0.35f)
                            else
                                Color.Black.copy(alpha = 0.55f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    MinimalUnlockCard(
                        pageNumber = pageNumber,
                        isProcessing = isProcessing,
                        price = price,
                        onUnlock = onUnlock
                    )
                }
            }
        }
    }
}

/**
 * Floating minimal unlock card: Zero bloated subheadings, clean typography, luxury button.
 */
@Composable
private fun MinimalUnlockCard(
    pageNumber: Int,
    isProcessing: Boolean,
    price: String?,
    onUnlock: () -> Unit
) {
    val haptic = rememberHapticFeedback()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth(0.88f)
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF14131B).copy(alpha = 0.94f))
            .border(0.5.dp, AccentGold.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(AccentGold.copy(alpha = 0.15f))
                .border(0.5.dp, AccentGold.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Archival 4-Page Dossier",
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            ),
            color = Color.White,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Unlock the complete gallery-grade relationship blueprint across all four archival pages:",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.70f),
            textAlign = TextAlign.Center,
            lineHeight = 16.sp,
            fontSize = 11.5.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Bulleted dossier overview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "✦", color = AccentGold, fontSize = 9.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Page 1: Sacred Union Mandala & Dial",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "✦", color = AccentGold, fontSize = 9.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Page 2: Passion, Trust & Longevity Depth",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "✦", color = AccentGold, fontSize = 9.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Page 3: Element Synergy & Hold / Watch",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "✦", color = AccentGold, fontSize = 9.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Page 4: Provenance & Celestial Union Seal",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val ctaText = if (!price.isNullOrBlank() && price != PricingFormatter.PRICE_PENDING) {
            "Unlock Dossier • $price"
        } else {
            "Unlock 4-Page Dossier"
        }

        // Radiant Gold CTA button (Psychological contrast)
        Button(
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                onUnlock()
            },
            enabled = !isProcessing,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = Color(0xFF14120B)
            ),
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFFF6E7C4),
                            Color(0xFFD4AF37),
                            Color(0xFFC09B38)
                        )
                    )
                )
        ) {
            if (isProcessing) {
                CircularProgressIndicator(
                    color = Color(0xFF14120B),
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = ctaText,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF14120B),
                        fontSize = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        val currentStreak = StreakManager.streakState.value.currentStreak
        Text(
            text = "✦ Or unlock free on Day 30 of your streak ($currentStreak/30 Days)",
            style = MaterialTheme.typography.labelSmall,
            color = AccentGold.copy(alpha = 0.90f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Cute, Heartfelt Cosmic Celebration Modal upon successful purchase.
 */
@Composable
private fun CuteCelebrationModal(onDismiss: () -> Unit) {
    val haptic = rememberHapticFeedback()
    val infinite = rememberInfiniteTransition(label = "cute_sparkle")

    val pulseScale by infinite.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    val stardustRotate by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing)
        ),
        label = "stardustRotate"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.75f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFF161421))
                    .border(1.dp, AccentGold.copy(alpha = 0.5f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 26.dp, vertical = 28.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* absorb click */ }
            ) {
                // Cute Interlocking Cosmic Heart & Sparkle
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .scale(pulseScale),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(EnergyLove.copy(alpha = 0.35f), Color.Transparent)))
                    )
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = EnergyLove,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "A Sacred Bond Unlocked",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = AccentGold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Your complete compatibility blueprint has been unlocked. Cherish your sacred connection and export your keepsake anytime.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp,
                    fontSize = 13.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                Button(
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGold,
                        contentColor = SystemBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Text(
                        text = "View Blueprint",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = SystemBlack,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

private fun monthName(month: Int): String {
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    return months.getOrNull(month - 1) ?: "January"
}
