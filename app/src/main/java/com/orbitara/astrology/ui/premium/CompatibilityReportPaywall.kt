package com.orbitara.astrology.ui.premium

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.*
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full-screen luxury studio for previewing, purchasing, and downloading the
 * Compatibility Blueprint Archival Dossier ($9.99).
 *
 * Distinct one-time purchase: Orbitara Pro does not grant this PDF.
 * Styled in exact parity with the 2027 Celestial Year-Ahead Forecast Dossier:
 * - Two luxury fine art stocks: Ivory (Warm Cream & Solar Gold) and Midnight (Obsidian & Stardust Gold).
 * - 4-page swipeable carousel: Page 1 shows in crystal clear preview, Pages 2-4 are blurred & locked.
 * - Floating action card with $9.99 unlock CTA, value pills, and 300 DPI vector PDF export.
 * - Celestial celebration overlay with rotating 12-star constellation and expanding pulse rings.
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
    val isUnlocked = isPurchasedLocally || SubscriptionManager.canOpenCompatibilityReport
    val isProcessing = purchaseResult is PurchaseResult.InProgress
    val price = reportPackage?.product?.price?.formatted

    var selectedStock by remember { mutableStateOf(PosterStock.Ivory) }
    var isDownloading by remember { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler {
        if (showCelebration) {
            showCelebration = false
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(isUnlocked) {
        AnalyticsManager.logScreenView(
            if (isUnlocked) "Studio_CompatibilityReportUnlocked" else "Paywall_CompatibilityUpsell",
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

    // Resolve user profile and partner profile
    val userProfile = remember { UserManager.loadProfile(context) }
    val partnerProfile = remember { PartnerManager.getPartner(context) }

    val actualUserName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "You"
    val actualPartnerName = partnerProfile?.name?.takeIf { it.isNotBlank() } ?: "Your Person"
    val actualUserSign = userProfile?.zodiacSign?.name ?: "Leo"
    val actualPartnerSign = partnerProfile?.zodiacSign?.name ?: "Libra"
    
    if (userProfile == null || userProfile.birthDay <= 0 || (userProfile.birthYear.toIntOrNull() ?: 0) <= 0) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Complete your birth details to unlock this report.", color = Color.White)
        }
        return
    }
    
    if (partnerProfile == null || partnerProfile.birthDay <= 0 || (partnerProfile.birthYear.toIntOrNull() ?: 0) <= 0) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Complete ${actualPartnerName}'s birth details to unlock this report.", color = Color.White)
        }
        return
    }

    val actualUserBirthDate = "${userProfile.birthDay} ${monthName(userProfile.birthMonth)} ${userProfile.birthYear}"
    val actualPartnerBirthDate = "${partnerProfile.birthDay} ${monthName(partnerProfile.birthMonth)} ${partnerProfile.birthYear}"

    var sampleData by remember { mutableStateOf<CompatibilityReportData?>(null) }

    LaunchedEffect(actualUserName, actualPartnerName, actualUserSign, actualPartnerSign) {
        val previewReading = CompatibilityEngine.read(
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userDay = userProfile.birthDay,
            userMonth = userProfile.birthMonth,
            partnerDay = partnerProfile.birthDay,
            partnerMonth = partnerProfile.birthMonth,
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
        CompatibilityReportService.saveReport(context, assembled)
    }

    val pagerState = rememberPagerState(pageCount = { CompatibilityPrintRenderer.TOTAL_PAGES })

    val pageTitles = listOf(
        "Sacred Union Mandala & Dial",
        "The Bond: 4 Elemental Pillars",
        "The Core Dynamic",
        "You — How You Move in Love",
        "Them — How They Move in Love",
        "What You Need",
        "What They Need",
        "How You Naturally Connect",
        "What Makes Them Feel Loved",
        "What Makes You Feel Loved",
        "Your Emotional Dynamic",
        "Their Emotional World",
        "Communication & Mercury Resonance",
        "How Arguments Can Happen",
        "How to Repair After Conflict",
        "Attraction, Chemistry & Desire",
        "What You Bring Out in Each Other",
        "Your Natural Strengths",
        "Your Friction Points",
        "Things to Avoid",
        "Things to Try & Date Ideas",
        "What They May Need From You",
        "What You May Need From Them",
        "Your Sacred Bond",
        "The Relationship in Everyday Life",
        "Practical Relationship Guide",
        "Your 5 Biggest Discoveries",
        "Things You May Not Have Realized",
        "Questions Worth Asking Each Other",
        "Final Relationship Reflection & Seal"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // ── Top Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(40.dp)
                        .background(OrbitaraTheme.colors.cardElevated.copy(alpha = 0.8f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = OrbitaraTheme.colors.textPrimary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "COMPATIBILITY BLUEPRINT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                    )
                    Text(
                        text = "30-Page Archival Field Guide",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = OrbitaraTheme.colors.textSecondary
                        )
                    )
                }

                // Paper Stock Toggle (Ivory vs Midnight)
                Row(
                    modifier = Modifier
                        .background(OrbitaraTheme.colors.cardElevated, RoundedCornerShape(20.dp))
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selectedStock == PosterStock.Ivory) AccentGold else Color.Transparent)
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedStock = PosterStock.Ivory
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Ivory",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (selectedStock == PosterStock.Ivory) Color(0xFF14140F) else OrbitaraTheme.colors.textSecondary
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selectedStock == PosterStock.Midnight) AccentGold else Color.Transparent)
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedStock = PosterStock.Midnight
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Midnight",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = if (selectedStock == PosterStock.Midnight) Color(0xFF14140F) else OrbitaraTheme.colors.textSecondary
                            )
                        )
                    }
                }
            }

            // ── Swipeable Page Carousel ──
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 36.dp),
                pageSpacing = 16.dp
            ) { pageIdx ->
                val pageNum = pageIdx + 1
                val isPageLocked = !isUnlocked && pageNum > 1

                var previewBitmap by remember(pageNum, selectedStock, sampleData) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(pageNum, selectedStock, sampleData) {
                    val data = sampleData ?: return@LaunchedEffect
                    withContext(Dispatchers.Default) {
                        previewBitmap = CompatibilityPrintRenderer.renderPreview(
                            data = data,
                            stock = selectedStock,
                            widthPx = 720,
                            pageNumber = pageNum
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(selectedStock.paper))
                        .border(1.dp, Color(selectedStock.accent).copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                ) {
                    val currentPreview = previewBitmap
                    if (currentPreview != null) {
                        Image(
                            bitmap = currentPreview.asImageBitmap(),
                            contentDescription = pageTitles[pageIdx],
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isPageLocked) Modifier.blur(14.dp) else Modifier),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AccentGold, modifier = Modifier.size(32.dp))
                        }
                    }

                    // Frosted Lock Overlay for pages 2..4 when locked
                    if (isPageLocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) 0.94f else 0.40f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .background(
                                            Brush.radialGradient(listOf(AccentGold, AccentGold.copy(alpha = 0.75f))),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked",
                                        tint = Color(0xFF14140F),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = pageTitles[pageIdx],
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Page $pageNum of 30 • Archival Relationship Guide",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White.copy(alpha = 0.8f)
                                    ),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Page tag pill bottom-right
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "$pageNum / 30",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White)
                        )
                    }
                }
            }

            // Carousel page progress pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .background(OrbitaraTheme.colors.cardElevated.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "•  Page ${pagerState.currentPage + 1} of 30: ${pageTitles.getOrElse(pagerState.currentPage) { "Field Guide" }}  •",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = AccentGold,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                }
            }

            // ── Floating Bottom Action Card ──
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isUnlocked) {
                        // Value props
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ValuePill("30 Pages", "Field Guide")
                            ValuePill("Synastry", "Exact Aspects")
                            ValuePill("Actionable", "What to Do/Avoid")
                            ValuePill("Discovery", "5 Key Insights")
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        val unlockLabel = if (!price.isNullOrBlank() && price != PricingFormatter.PRICE_PENDING) {
                            "Unlock Dossier • $price"
                        } else {
                            "Unlock Compatibility Dossier • $9.99"
                        }

                        // High-converting gold unlock CTA
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFFF6E7C4),
                                            Color(0xFFD4AF37),
                                            Color(0xFFC09B38)
                                        )
                                    )
                                )
                                .iosPressable {
                                    if (!isProcessing) {
                                        haptic.play(HapticFeedbackType.Medium)
                                        billingManager?.purchaseCompatibilityReport()
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(color = Color(0xFF14140F), modifier = Modifier.size(24.dp))
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LockOpen,
                                        contentDescription = null,
                                        tint = Color(0xFF14140F),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = unlockLabel,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color(0xFF14140F),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.3.sp
                                        )
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Separate keepsake purchase • Not included with Orbitara Pro",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = OrbitaraTheme.colors.textSecondary,
                                fontSize = 11.sp
                            ),
                            textAlign = TextAlign.Center
                        )

                        val currentStreak = StreakManager.streakState.value.currentStreak
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "• Or unlock free on Day 30 of your streak ($currentStreak/30 Days)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = AccentGold.copy(alpha = 0.90f),
                                fontSize = 10.5.sp
                            ),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        // Unlocked State: Direct Download & Share actions
                        Text(
                            text = "• Compatibility Dossier Unlocked & Ready",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = AccentGold
                            )
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Download Button
                            Button(
                                onClick = {
                                    val data = sampleData ?: return@Button
                                    if (isDownloading) return@Button
                                    isDownloading = true
                                    haptic.play(HapticFeedbackType.Light)
                                    coroutineScope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            CompatibilityReportService.saveReport(context, data)
                                            CompatibilityPrintRenderer.downloadPdf(
                                                context = context,
                                                data = data,
                                                stock = selectedStock
                                            )
                                        }
                                        isDownloading = false
                                        when (res) {
                                            is SaveResult.Saved -> {
                                                haptic.play(HapticFeedbackType.Success)
                                                Toast.makeText(context, "Saved to Downloads: ${res.displayName}", Toast.LENGTH_LONG).show()
                                            }
                                            is SaveResult.NeedsShareFallback -> {
                                                DownloadSaver.share(context, res.file, title = "${data.userName} & ${data.partnerName} Compatibility Blueprint")
                                            }
                                            is SaveResult.Failed -> {
                                                Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                                shape = RoundedCornerShape(26.dp)
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(color = Color(0xFF14140F), modifier = Modifier.size(20.dp))
                                } else {
                                    Icon(imageVector = Icons.Rounded.Download, contentDescription = null, tint = Color(0xFF14140F))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download PDF", color = Color(0xFF14140F), fontWeight = FontWeight.Bold)
                                }
                            }

                            // Share Button
                            OutlinedButton(
                                onClick = {
                                    val data = sampleData ?: return@OutlinedButton
                                    haptic.play(HapticFeedbackType.Light)
                                    coroutineScope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            CompatibilityReportService.saveReport(context, data)
                                            CompatibilityPrintRenderer.exportPdf(
                                                context = context,
                                                data = data,
                                                stock = selectedStock
                                            )
                                        }
                                        if (file != null) {
                                            DownloadSaver.share(
                                                context = context,
                                                file = file,
                                                title = "${data.userName} & ${data.partnerName} Compatibility Blueprint"
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(26.dp),
                                border = BorderStroke(1.2.dp, AccentGold)
                            ) {
                                Icon(imageVector = Icons.Rounded.Share, contentDescription = null, tint = AccentGold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = AccentGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // ── Grand Celestial Celebration Overlay ──
        AnimatedVisibility(
            visible = showCelebration,
            enter = fadeIn(tween(400)) + scaleIn(initialScale = 0.93f, animationSpec = tween(400, easing = FastOutSlowInEasing)),
            exit = fadeOut(tween(280)) + scaleOut(targetScale = 0.95f, animationSpec = tween(280))
        ) {
            CompatibilityCelebrationOverlay(
                onExplore = {
                    haptic.play(HapticFeedbackType.Selection)
                    showCelebration = false
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(0)
                    }
                },
                onDownload = {
                    val data = sampleData
                    haptic.play(HapticFeedbackType.Light)
                    showCelebration = false
                    if (data != null && !isDownloading) {
                        isDownloading = true
                        coroutineScope.launch {
                            val res = withContext(Dispatchers.IO) {
                                CompatibilityReportService.saveReport(context, data)
                                CompatibilityPrintRenderer.downloadPdf(
                                    context = context,
                                    data = data,
                                    stock = selectedStock
                                )
                            }
                            isDownloading = false
                            when (res) {
                                is SaveResult.Saved -> {
                                    haptic.play(HapticFeedbackType.Success)
                                    Toast.makeText(context, "Saved to Downloads: ${res.displayName}", Toast.LENGTH_LONG).show()
                                }
                                is SaveResult.NeedsShareFallback -> {
                                    DownloadSaver.share(context, res.file, title = "${data.userName} & ${data.partnerName} Compatibility Blueprint")
                                }
                                is SaveResult.Failed -> {
                                    Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

/**
 * Luxury celebration overlay for the unlocked Compatibility Blueprint.
 * Pulsing gold rings, 12-star constellation rotation, and Sacred Union seal.
 */
@Composable
private fun CompatibilityCelebrationOverlay(
    onExplore: () -> Unit,
    onDownload: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "compat_celebration")
    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_pulse"
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_alpha"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_rotation"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF50A090E))
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.28f)
            val maxRadius = size.width * 0.45f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        StardustGold.copy(alpha = 0.22f),
                        EnergyLove.copy(alpha = 0.28f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * 1.8f
                ),
                center = center,
                radius = maxRadius * 1.8f
            )

            drawCircle(
                color = StardustGold.copy(alpha = ringAlpha * 0.65f),
                radius = maxRadius * ringPulse,
                center = center,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = AccentIvory.copy(alpha = ringAlpha * 0.45f),
                radius = maxRadius * (ringPulse * 0.75f),
                center = center,
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            )

            for (i in 0 until 12) {
                val angle = Math.toRadians((i * 30.0 + rotation))
                val dotRadius = maxRadius * 0.82f
                val dx = center.x + dotRadius * cos(angle).toFloat()
                val dy = center.y + dotRadius * sin(angle).toFloat()
                drawCircle(
                    color = StardustGold.copy(alpha = 0.6f),
                    radius = 2.5.dp.toPx(),
                    center = Offset(dx, dy)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(20.dp))

            // Central Seal Emblem
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                Color(0xFFF6E7C4),
                                Color(0xFFD4AF37),
                                Color(0xFF8A6A1C)
                            )
                        )
                    )
                    .border(2.dp, Color(0xFFF6E7C4).copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF14140F).copy(alpha = 0.85f))
                        .border(1.dp, StardustGold.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = "Seal of Sacred Union",
                        tint = EnergyLove,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "• SACRED UNION BOND SEALED •",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 2.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentGold
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Compatibility Field Guide",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = AccentIvory
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Your complete 30-page bespoke relationship field guide is ready. Take your time with it — it contains deep observations, real-world conflict repair scripts, and daily practices for your partnership.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = AccentIvoryMuted,
                    lineHeight = 20.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CelebrationFeatureRow(
                        title = "30-Page Private Field Guide",
                        desc = "300 DPI vector typography, exact synastry ephemerides & Vesica Piscis mandala"
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.8.dp)
                    CelebrationFeatureRow(
                        title = "Needs, Communication & Conflict",
                        desc = "Concrete emotional needs, de-escalation protocols, and things to avoid"
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.8.dp)
                    CelebrationFeatureRow(
                        title = "The Five Discoveries & Sacred Seal",
                        desc = "5 Pivotal relationship insights, practical checklists, and certified archival seal"
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Primary CTA: Read Your Field Guide
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFFF6E7C4),
                                Color(0xFFD4AF37),
                                Color(0xFFC09B38)
                            )
                        )
                    )
                    .iosPressable { onExplore() },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = Color(0xFF14140F),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Read Your Field Guide",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color(0xFF14140F),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Secondary CTA: Save PDF
            OutlinedButton(
                onClick = onDownload,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.2.dp, AccentGold)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Save PDF",
                    color = AccentGold,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun CelebrationFeatureRow(title: String, desc: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "•",
            color = AccentGold,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = AccentIvory
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = AccentIvoryMuted,
                    fontSize = 12.sp
                )
            )
        }
    }
}

@Composable
private fun ValuePill(top: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = top,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                color = AccentGold
            )
        )
        Text(
            text = sub,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                color = OrbitaraTheme.colors.textSecondary
            )
        )
    }
}

private fun monthName(month: Int): String {
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    return months.getOrNull(month - 1) ?: "January"
}
