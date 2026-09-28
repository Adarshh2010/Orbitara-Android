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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
 * Full-screen luxury studio for previewing, purchasing, reading, and downloading the
 * Compatibility Blueprint Archival Dossier ($9.99).
 *
 * Styled with quiet luxury aesthetics and robust responsiveness:
 * - Zero overflow top bar with compact paper stock selector (Ivory vs Midnight).
 * - Exact aspect-ratio matted proof cards with instantaneous in-memory bitmap cache.
 * - Responsive 2x2 feature grid that never overflows on any device width.
 * - Allowance-aware purchase / unlock handling.
 * - Celestial celebration overlay with certified 12-page archival field guide seal.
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

    // In-memory cache for rendered page preview bitmaps to prevent GC churn and repeated renders
    val previewCache = remember { mutableStateMapOf<String, Bitmap>() }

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

    // Resolve user profile and partner profile fresh on display
    val paywallVisible by SubscriptionManager.showCompatibilityPaywall
    val userProfile = remember(paywallVisible) { UserManager.loadProfile(context) }
    val partnerProfile = remember(paywallVisible) { PartnerManager.getPartner(context) }

    val actualUserName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "You"
    val actualPartnerName = partnerProfile?.name?.takeIf { it.isNotBlank() } ?: "Partner"
    val actualUserSign = userProfile?.zodiacSign?.name ?: "Leo"
    val actualPartnerSign = partnerProfile?.zodiacSign?.name ?: "Libra"

    val userDay = userProfile?.birthDay?.takeIf { it > 0 } ?: 24
    val userMonth = userProfile?.birthMonth?.takeIf { it in 1..12 } ?: 8
    val userYear = userProfile?.birthYear?.takeIf { it.isNotBlank() } ?: "1995"

    val partnerDay = partnerProfile?.birthDay?.takeIf { it > 0 } ?: 15
    val partnerMonth = partnerProfile?.birthMonth?.takeIf { it in 1..12 } ?: 10
    val partnerYear = partnerProfile?.birthYear?.takeIf { it.isNotBlank() } ?: "1996"

    val actualUserBirthDate = "$userDay ${monthName(userMonth)} $userYear"
    val actualPartnerBirthDate = "$partnerDay ${monthName(partnerMonth)} $partnerYear"

    // Synchronous non-null initial data so page 1 renders instantly without blank flickers
    var sampleData by remember(actualUserName, actualPartnerName, actualUserBirthDate, actualPartnerBirthDate) {
        val initialReading = CompatibilityEngine.read(
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userDay = userDay,
            userMonth = userMonth,
            partnerDay = partnerDay,
            partnerMonth = partnerMonth,
        )
        val initialAi = CompatibilityEngine.teaser(actualPartnerName, initialReading) +
            " How your two charts align reveals a rare gravitational pull—balancing lessons you learn together with a deep, effortless understanding."
        mutableStateOf(
            CompatibilityReportService.assemble(
                userName = actualUserName,
                partnerName = actualPartnerName,
                userSign = actualUserSign,
                partnerSign = actualPartnerSign,
                userBirthDate = actualUserBirthDate,
                partnerBirthDate = actualPartnerBirthDate,
                reading = initialReading,
                aiInsight = initialAi,
            )
        )
    }

    // Personalised dossier prose is part of what the report purchase buys, so it is requested
    // only once the report is unlocked; the preview shows the template pages. Keyed on
    // isUnlocked and isPurchasedLocally so the pages upgrade in place the moment the report is
    // opened (the server counts a report as unlocked once its allowance is spent).
    LaunchedEffect(actualUserName, actualPartnerName, actualUserBirthDate, actualPartnerBirthDate, isUnlocked, isPurchasedLocally) {
        if (!isUnlocked) return@LaunchedEffect
        val previewReading = CompatibilityEngine.read(
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userDay = userDay,
            userMonth = userMonth,
            partnerDay = partnerDay,
            partnerMonth = partnerMonth,
        )
        val teaserInsight = CompatibilityEngine.teaser(actualPartnerName, previewReading)
        val aiText = "$teaserInsight How your two charts align reveals a rare gravitational pull—balancing lessons you learn together with a deep, effortless understanding."
        val assembled = withContext(Dispatchers.IO) {
            CompatibilityReportService.assemblePersonalized(
                userName = actualUserName,
                partnerName = actualPartnerName,
                userSign = actualUserSign,
                partnerSign = actualPartnerSign,
                userBirthDate = actualUserBirthDate,
                partnerBirthDate = actualPartnerBirthDate,
                reading = previewReading,
                aiInsight = aiText,
            )
        }
        sampleData = assembled
        CompatibilityReportService.saveReport(context, assembled)
        previewCache.clear() // Clear cache so enhanced pages render with deep details
    }

    val pagerState = rememberPagerState(pageCount = { CompatibilityPrintRenderer.TOTAL_PAGES })

    val pageTitles = listOf(
        "Sacred Union Mandala & Source Charts",
        "The Gravitational Signature & Synergy",
        "Core Identity & Shared Purpose",
        "Your Superpowers & Easy Harmonies",
        "Emotional Resonance & Inner Sanctuary",
        "How You Talk, Listen & Understand",
        "Physical Chemistry, Passion & Drive",
        "Navigating Differences with Grace",
        "Long-Term Foundations & Enduring Bond",
        "Your Future Together & Key Milestones",
        "Practical Playbook & Heart-to-Heart Inquiries",
        "Celestial Blessing & Sovereign Seal"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C0B10))
    ) {
        // Subtle celestial ambient radiance
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerTop = Offset(size.width * 0.5f, size.height * 0.15f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        EnergyLove.copy(alpha = 0.08f),
                        StardustGold.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = centerTop,
                    radius = size.width * 0.85f
                ),
                center = centerTop,
                radius = size.width * 0.85f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── Top Bar (Zero Overflows Guaranteed) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Circular frosted glass dismiss button
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1E1C25).copy(alpha = 0.85f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = AccentIvory,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Centered Title Column with Flex Weight
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "COMPATIBILITY DOSSIER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold,
                            fontSize = 10.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "$actualUserName & $actualPartnerName",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Segmented Paper Stock Selector (Ivory vs Midnight)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF1B1922))
                        .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .padding(2.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isIvory = selectedStock == PosterStock.Ivory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isIvory) AccentGold else Color.Transparent)
                            .clickable {
                                if (!isIvory) {
                                    haptic.play(HapticFeedbackType.Selection)
                                    selectedStock = PosterStock.Ivory
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Ivory",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isIvory) Color(0xFF14140F) else Color.White.copy(alpha = 0.65f)
                            )
                        )
                    }

                    val isMidnight = selectedStock == PosterStock.Midnight
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isMidnight) AccentGold else Color.Transparent)
                            .clickable {
                                if (!isMidnight) {
                                    haptic.play(HapticFeedbackType.Selection)
                                    selectedStock = PosterStock.Midnight
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Midnight",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (isMidnight) Color(0xFF14140F) else Color.White.copy(alpha = 0.65f)
                            )
                        )
                    }
                }
            }

            // ── Swipeable Page Carousel (Exact Aspect Ratio Proof) ──
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 32.dp),
                pageSpacing = 14.dp
            ) { pageIdx ->
                val pageNum = pageIdx + 1
                val isPageLocked = !isUnlocked && pageNum > 1
                val cacheKey = "${pageNum}_${selectedStock.name}"

                var previewBitmap by remember(cacheKey, sampleData) {
                    mutableStateOf(previewCache[cacheKey])
                }

                LaunchedEffect(cacheKey, sampleData) {
                    if (previewBitmap == null) {
                        val rendered = withContext(Dispatchers.Default) {
                            CompatibilityPrintRenderer.renderPreview(
                                data = sampleData,
                                stock = selectedStock,
                                widthPx = 720,
                                pageNumber = pageNum
                            )
                        }
                        previewCache[cacheKey] = rendered
                        previewBitmap = rendered
                    }
                }

                // Centered matted art frame bounded by exact PDF aspect ratio
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(612f / 792f)
                            .fillMaxHeight()
                            .shadow(elevation = 10.dp, shape = RoundedCornerShape(16.dp), spotColor = Color.Black)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(selectedStock.paper))
                            .border(1.dp, Color(selectedStock.accent).copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    ) {
                        val currentPreview = previewBitmap
                        if (currentPreview != null) {
                            Image(
                                bitmap = currentPreview.asImageBitmap(),
                                contentDescription = pageTitles.getOrElse(pageIdx) { "Report Page ${pageIdx + 1}" },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (isPageLocked) Modifier.blur(16.dp) else Modifier),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AccentGold, modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                            }
                        }

                        // Frosted Luxury Lock Overlay for locked pages
                        if (isPageLocked) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.50f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(20.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .background(
                                                Brush.radialGradient(listOf(Color(0xFFF6E7C4), AccentGold)),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = Color(0xFF14140F),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = pageTitles.getOrElse(pageIdx) { "Report Page ${pageIdx + 1}" },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        ),
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "Page $pageNum of 12 • Archival Relationship Guide",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = Color.White.copy(alpha = 0.8f),
                                            fontSize = 11.5.sp
                                        ),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Page tag badge bottom-right
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "$pageNum / 12",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }
            }

            // ── Carousel Progress Track ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Page ${pagerState.currentPage + 1} of 12  •  ${pageTitles.getOrElse(pagerState.currentPage) { "Field Guide" }}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = AccentIvoryMuted,
                        letterSpacing = 0.4.sp,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                Spacer(modifier = Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .width(140.dp)
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(1.5.dp))
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = (pagerState.currentPage + 1).toFloat() / CompatibilityPrintRenderer.TOTAL_PAGES)
                            .fillMaxHeight()
                            .background(AccentGold)
                    )
                }
            }

            // ── Floating Bottom Action Card (LiquidGlassCard) ──
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isUnlocked) {
                        // Responsive 2x2 Feature Grid (Impossible to overflow)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FeatureBadge(
                                modifier = Modifier.weight(1f),
                                icon = Icons.AutoMirrored.Rounded.MenuBook,
                                title = "12 Archival Pages",
                                subtitle = "Printable dossier"
                            )
                            FeatureBadge(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Stars,
                                title = "Exact Synastry",
                                subtitle = "Aspect geometry"
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FeatureBadge(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Insights,
                                title = "Conflict Repair",
                                subtitle = "De-escalation guide"
                            )
                            FeatureBadge(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Rounded.Favorite,
                                title = "Five Discoveries",
                                subtitle = "Core dynamics"
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val canUseAllowance = SubscriptionManager.canOpenCompatibilityReport
                        val unlockLabel = when {
                            canUseAllowance -> "Open Dossier (Included in Allowance)"
                            !price.isNullOrBlank() && price != PricingFormatter.PRICE_PENDING -> "Unlock Compatibility Dossier • $price"
                            else -> "Unlock Compatibility Dossier • $9.99"
                        }

                        // High-converting gold unlock CTA
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(26.dp))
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
                                        if (canUseAllowance) {
                                            coroutineScope.launch {
                                                SubscriptionManager.consumeCompatibilityReportAuthoritative()
                                                isPurchasedLocally = true
                                                showCelebration = true
                                            }
                                        } else {
                                            billingManager?.purchaseCompatibilityReport()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isProcessing) {
                                CircularProgressIndicator(color = Color(0xFF14140F), modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LockOpen,
                                        contentDescription = null,
                                        tint = Color(0xFF14140F),
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = unlockLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = Color(0xFF14140F),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.2.sp,
                                            fontSize = 14.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Separate archival keepsake • Vector PDF export included",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = OrbitaraTheme.colors.textSecondary,
                                fontSize = 10.5.sp
                            ),
                            textAlign = TextAlign.Center
                        )

                        val currentStreak = StreakManager.streakState.collectAsState().value.currentStreak
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "• Or unlock free on Day 30 of your streak ($currentStreak/30 Days)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = AccentGold.copy(alpha = 0.90f),
                                fontSize = 10.sp
                            ),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        // Unlocked State: Direct Download & Share actions
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = AccentGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Compatibility Dossier Unlocked & Ready",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = AccentGold,
                                    fontSize = 13.5.sp
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Download Button
                            Button(
                                onClick = {
                                    val data = sampleData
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
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(color = Color(0xFF14140F), modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(imageVector = Icons.Rounded.Download, contentDescription = null, tint = Color(0xFF14140F), modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download PDF", color = Color(0xFF14140F), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }

                            // Share Button
                            OutlinedButton(
                                onClick = {
                                    val data = sampleData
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
                                    .height(48.dp),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(1.2.dp, AccentGold)
                            ) {
                                Icon(imageVector = Icons.Rounded.Share, contentDescription = null, tint = AccentGold, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = AccentGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Saved in crisp 300 DPI vector fine-art stock directly to Downloads.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = OrbitaraTheme.colors.textSecondary,
                                fontSize = 10.sp
                            ),
                            textAlign = TextAlign.Center
                        )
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
                    if (!isDownloading) {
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
 * Luxury feature badge for the bottom action card.
 * Structured with guaranteed flex width so it never overflows.
 */
@Composable
private fun FeatureBadge(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E1C25).copy(alpha = 0.8f))
            .border(0.8.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = AccentIvory,
                    fontSize = 11.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = AccentIvoryMuted,
                    fontSize = 9.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                text = "Your complete 12-page bespoke relationship field guide is ready. Take your time with it — it contains deep observations, real-world conflict repair scripts, and daily practices for your partnership.",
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
                        title = "12-Page Archival Field Guide",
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
                    .height(54.dp)
                    .clip(RoundedCornerShape(27.dp))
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
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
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

private fun monthName(month: Int): String {
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    return months.getOrNull(month - 1) ?: "January"
}
