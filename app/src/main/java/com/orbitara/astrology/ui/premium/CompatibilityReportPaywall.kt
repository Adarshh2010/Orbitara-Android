package com.orbitara.astrology.ui.premium

import com.orbitara.astrology.ui.components.OrbitaraGlyphs

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.*
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Preview, purchase and download of the compatibility report for the user and their partner.
 *
 * The report is calculated from both real birth dates. When either is missing the page says so
 * and offers no purchase, rather than building a report for stand-in dates. Colours come from
 * [rememberTodayColors] so the page reads correctly on the light and the dark canvas.
 */
@Composable
fun CompatibilityReportPaywall(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val tc = rememberTodayColors()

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

    // Celebrate only a purchase made from this paywall. The purchase state is shared across
    // surfaces, so without this check a subscription or 2027 forecast purchase would unlock
    // and celebrate the compatibility report (mirrors YearForecastPaywall).
    LaunchedEffect(purchaseResult, purchaseState.surface) {
        if (purchaseState.surface != AnalyticsManager.PaywallSurface.CompatibilityReport) return@LaunchedEffect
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
    // No stand-in signs or birth dates: a report about invented people is worse than none.
    val actualUserSign = userProfile?.zodiacSign?.name ?: ""
    val actualPartnerSign = partnerProfile?.zodiacSign?.name ?: ""

    val userDay = userProfile?.birthDay?.takeIf { it in 1..31 } ?: 0
    val userMonth = userProfile?.birthMonth?.takeIf { it in 1..12 } ?: 0
    val userYear = userProfile?.birthYear?.trim()?.takeIf { it.isNotBlank() } ?: ""

    val partnerDay = partnerProfile?.birthDay?.takeIf { it in 1..31 } ?: 0
    val partnerMonth = partnerProfile?.birthMonth?.takeIf { it in 1..12 } ?: 0
    val partnerYear = partnerProfile?.birthYear?.trim()?.takeIf { it.isNotBlank() } ?: ""

    val userHasBirthDate = userDay > 0 && userMonth > 0 && userYear.isNotEmpty()
    val partnerHasBirthDate = partnerDay > 0 && partnerMonth > 0 && partnerYear.isNotEmpty()
    val hasBothBirthDates = userHasBirthDate && partnerHasBirthDate

    // Blank when missing: the renderer then shows a plain "not yet ready" page instead of a chart.
    val actualUserBirthDate = if (userHasBirthDate) "$userDay ${monthName(userMonth)} $userYear" else ""
    val actualPartnerBirthDate = if (partnerHasBirthDate) "$partnerDay ${monthName(partnerMonth)} $partnerYear" else ""

    // Synchronous non-null initial data so page 1 renders instantly without blank flickers
    var sampleData by remember(actualUserName, actualPartnerName, actualUserBirthDate, actualPartnerBirthDate) {
        val initialReading = CompatibilityEngine.read(
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userDay = userDay.coerceAtLeast(1),
            userMonth = userMonth.coerceAtLeast(1),
            partnerDay = partnerDay.coerceAtLeast(1),
            partnerMonth = partnerMonth.coerceAtLeast(1),
        )
        val initialAi = CompatibilityEngine.teaser(actualPartnerName, initialReading)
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

    // Asynchronously enhance with personalized backend insights (only for real birth dates)
    LaunchedEffect(actualUserName, actualPartnerName, actualUserBirthDate, actualPartnerBirthDate) {
        if (!hasBothBirthDates) return@LaunchedEffect
        val previewReading = CompatibilityEngine.read(
            userSign = actualUserSign,
            partnerSign = actualPartnerSign,
            userDay = userDay,
            userMonth = userMonth,
            partnerDay = partnerDay,
            partnerMonth = partnerMonth,
        )
        val aiText = CompatibilityEngine.teaser(actualPartnerName, previewReading)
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

    // The carousel is as long as the report itself, counted from the real document.
    val docForCount = sampleData
    val previewPages by produceState(initialValue = 1, docForCount) {
        value = withContext(Dispatchers.Default) {
            runCatching { CompatibilityPrintRenderer.pageCount(docForCount) }.getOrDefault(1)
        }.coerceAtLeast(1)
    }

    val pagerState = rememberPagerState(pageCount = { previewPages })

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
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
                        .border(0.8.dp, tc.hairline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = tc.ink,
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
                        text = "COMPATIBILITY",
                        style = OrbitaraEyebrow,
                        color = tc.gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$actualUserName & $actualPartnerName",
                        style = MaterialTheme.typography.serifDisplayMedium.copy(
                            fontSize = 20.sp,
                            lineHeight = 24.sp
                        ),
                        color = tc.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Segmented Paper Stock Selector (Ivory vs Midnight)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .border(0.8.dp, tc.hairline, RoundedCornerShape(20.dp))
                        .padding(2.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isIvory = selectedStock == PosterStock.Ivory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isIvory) tc.primaryFill else Color.Transparent)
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
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = if (isIvory) tc.primaryInk else tc.inkSecondary
                            )
                        )
                    }

                    val isMidnight = selectedStock == PosterStock.Midnight
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isMidnight) tc.primaryFill else Color.Transparent)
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
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = if (isMidnight) tc.primaryInk else tc.inkSecondary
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
                            .shadow(elevation = 4.dp, shape = RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(selectedStock.paper))
                            .border(0.8.dp, tc.hairline, RoundedCornerShape(16.dp))
                    ) {
                        val currentPreview = previewBitmap
                        if (currentPreview != null) {
                            Image(
                                bitmap = currentPreview.asImageBitmap(),
                                contentDescription = "Page $pageNum of your compatibility report",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(if (isPageLocked) Modifier.blur(16.dp) else Modifier),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = tc.gold, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                            }
                        }

                        // Locked pages sit under a canvas-coloured veil. It is near-opaque below
                        // API 31, where Modifier.blur does nothing and the page would otherwise show.
                        if (isPageLocked) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        OrbitaraTheme.colors.canvas.copy(
                                            alpha = if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) 0.96f else 0.78f
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(20.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .border(0.8.dp, tc.gold.copy(alpha = 0.6f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = tc.gold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Page $pageNum of $previewPages",
                                        style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
                                        color = tc.ink,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Opens when you unlock the report",
                                        style = TodayCaption,
                                        color = tc.inkSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Page number, bottom-right
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(OrbitaraTheme.colors.canvas.copy(alpha = 0.88f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "$pageNum / $previewPages",
                                style = TodayCaption.copy(fontSize = 11.sp),
                                color = tc.inkSecondary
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
                    text = "Page ${pagerState.currentPage + 1} of $previewPages",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = tc.inkSecondary,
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
                        .background(tc.hairline)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = (pagerState.currentPage + 1).toFloat() / previewPages)
                            .fillMaxHeight()
                            .background(tc.gold)
                    )
                }
            }

            // ── Bottom action area ──
            TodayHairline()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 16.dp, bottom = 14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!hasBothBirthDates) {
                        // Say plainly what is missing; offer no purchase for a report we cannot build.
                        val missingLine = when {
                            !userHasBirthDate && !partnerHasBirthDate -> "Both birth dates are missing."
                            !userHasBirthDate -> "Your birth date is missing."
                            else -> "$actualPartnerName's birth date is missing."
                        }
                        Text(
                            text = missingLine,
                            style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
                            color = tc.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "This report is worked out from both birth dates. Add the missing one, then open the report again.",
                            style = TodayCaption,
                            color = tc.inkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        TodaySecondaryPill(
                            text = "Close",
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (!isUnlocked) {
                        // Only what the report actually contains (see CompatibilityDocumentBuilder).
                        Text(
                            text = "Ten chapters on the two of you: who you each are, how you feel and " +
                                "talk, attraction, where you clash and how to repair it, the long run, " +
                                "and questions to ask each other. Worked out from both birth dates.",
                            style = TodayCaption,
                            color = tc.inkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (previewPages > 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$previewPages-page PDF",
                                style = TodayCaption.copy(fontSize = 12.sp),
                                color = tc.inkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        val canUseAllowance = SubscriptionManager.canOpenCompatibilityReport
                        val unlockLabel = when {
                            canUseAllowance -> "Open report (included)"
                            !price.isNullOrBlank() && price != PricingFormatter.PRICE_PENDING -> "Unlock the report • $price"
                            else -> "Unlock the report"
                        }

                        // The one primary action: solid ivory on dark, obsidian on light.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(tc.primaryFill)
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
                                CircularProgressIndicator(color = tc.primaryInk, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = unlockLabel,
                                    style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                                    color = tc.primaryInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Downloads as a PDF you can keep and print.",
                            style = TodayCaption.copy(fontSize = 12.sp),
                            color = tc.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        val currentStreak = StreakManager.streakState.value.currentStreak
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Or unlock it free on day 30 of your streak. You are on day $currentStreak.",
                            style = TodayCaption.copy(fontSize = 12.sp),
                            color = tc.gold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        // Unlocked State: Direct Download & Share actions
                        Text(
                            text = "Your report is ready",
                            style = MaterialTheme.typography.serifDisplayMedium.copy(
                                fontSize = 22.sp,
                                lineHeight = 28.sp
                            ),
                            color = tc.ink,
                            textAlign = TextAlign.Center
                        )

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
                                                DownloadSaver.share(context, res.file, title = "${data.userName} & ${data.partnerName} compatibility report")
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tc.primaryFill,
                                    contentColor = tc.primaryInk
                                ),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(color = tc.primaryInk, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(imageVector = Icons.Rounded.Download, contentDescription = null, tint = tc.primaryInk, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download PDF", color = tc.primaryInk, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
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
                                                title = "${data.userName} & ${data.partnerName} compatibility report"
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(0.8.dp, tc.hairline)
                            ) {
                                Icon(imageVector = Icons.Rounded.Share, contentDescription = null, tint = tc.ink, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = tc.ink, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Saves to your Downloads folder as a PDF.",
                            style = TodayCaption.copy(fontSize = 12.sp),
                            color = tc.inkMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // ── Unlock confirmation ──
        AnimatedVisibility(
            visible = showCelebration,
            enter = fadeIn(tween(320)),
            exit = fadeOut(tween(240))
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
                                    DownloadSaver.share(context, res.file, title = "${data.userName} & ${data.partnerName} compatibility report")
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

@Composable
private fun CompatibilityCelebrationOverlay(
    onExplore: () -> Unit,
    onDownload: () -> Unit
) {
    val tc = rememberTodayColors()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            // Take the taps so nothing underneath can be pressed through the overlay.
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        EngravedSky(
            plate = SkyPlate.CASSIOPEIA,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.6f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp)
        ) {
            Spacer(modifier = Modifier.height(96.dp))

            Icon(
                imageVector = OrbitaraGlyphs.Orbit,
                contentDescription = null,
                tint = tc.gold,
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))
            TodayEyebrow(text = "Report unlocked")
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Your compatibility report is ready",
                style = MaterialTheme.typography.serifDisplayMedium,
                color = tc.ink
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Worked out from both of your birth dates. Take it a chapter at a time, " +
                    "and read it together if you can.",
                style = TodayBody,
                color = tc.inkSecondary
            )

            Spacer(modifier = Modifier.height(28.dp))

            TodayHairline()
            CelebrationFeatureRow(
                title = "Who you each are",
                desc = "Sun, Moon and Mercury side by side, and what each means for the two of you"
            )
            TodayHairline()
            CelebrationFeatureRow(
                title = "Where you clash, and how to repair it",
                desc = "Your harder contacts, and a three-step way back after an argument"
            )
            TodayHairline()
            CelebrationFeatureRow(
                title = "The long run",
                desc = "What holds over time, the sky through 2027, and five questions to ask each other"
            )
            TodayHairline()

            Spacer(modifier = Modifier.height(32.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(tc.primaryFill)
                    .iosPressable { onExplore() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Read your report",
                    style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                    color = tc.primaryInk
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TodaySecondaryPill(
                text = "Save PDF",
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CelebrationFeatureRow(title: String, desc: String) {
    val tc = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp)
    ) {
        Text(
            text = title,
            style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = tc.ink
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = desc,
            style = TodayCaption,
            color = tc.inkSecondary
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
