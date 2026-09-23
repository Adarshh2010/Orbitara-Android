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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.OrbitaraAstrolabeMark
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
 * Preview, purchase and download of the 2027 year-ahead report.
 *
 * Colours come from [rememberTodayColors] so the page reads correctly on both the light and
 * the dark canvas. The price is whatever the store returns; nothing here hardcodes one.
 */
@Composable
fun YearForecastPaywall(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val tc = rememberTodayColors()

    val isUnlocked = SubscriptionManager.hasForecast2027Access

    // Checkout goes through the store; the report unlocks from the receipt, never the tap.
    val billingManager = SubscriptionManager.billingManager
    val forecastPackage by billingManager?.forecast2027Package?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val isProcessing = purchaseState.result is PurchaseResult.InProgress &&
        purchaseState.surface == AnalyticsManager.PaywallSurface.YearForecast
    val unlockCta = PricingFormatter.ctaWithPrice(
        "Unlock Your 2027", forecastPackage, null, // no guessed currency before the store answers
    )

    var selectedStock by remember { mutableStateOf(PosterStock.Ivory) }
    var isDownloading by remember { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }

    // Celebrate the receipt, not the tap; say plainly when checkout did not go through.
    LaunchedEffect(purchaseState.result) {
        if (purchaseState.surface != AnalyticsManager.PaywallSurface.YearForecast) return@LaunchedEffect
        when (val r = purchaseState.result) {
            is PurchaseResult.Success -> if (SubscriptionManager.hasForecast2027Access) {
                showCelebration = true
                billingManager?.consumePurchaseResult()
            }
            is PurchaseResult.Error -> {
                Toast.makeText(context, r.message, Toast.LENGTH_LONG).show()
                billingManager?.consumePurchaseResult()
            }
            else -> Unit
        }
    }

    androidx.activity.compose.BackHandler {
        if (showCelebration) {
            showCelebration = false
        } else {
            onDismiss()
        }
    }

    // Resolve user profile & chart
    val userProfile = remember { UserManager.loadProfile(context) ?: UserProfile() }
    var natalChart by remember {
        mutableStateOf(
            ChartCacheManager.getChart(context, userProfile) ?: NatalChartData()
        )
    }

    LaunchedEffect(userProfile) {
        if (natalChart.planets.isEmpty()) {
            natalChart = LocalNatalChart.castForProfile(userProfile)
        }
    }

    // Name and birth date for the report. Everything written about 2027 is computed by the
    // document builder from the real sky; nothing here calls a model.
    val forecastData = remember(userProfile, natalChart) {
        YearForecast2027Engine.generate(userProfile, natalChart)
    }

    // The report is as long as its content: count its real pages instead of promising 28.
    val previewPages by produceState(initialValue = 1, forecastData) {
        value = withContext(Dispatchers.Default) {
            runCatching { YearForecastPrintRenderer.pageCount(forecastData) }.getOrDefault(1)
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
                        .border(0.8.dp, tc.hairline, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = tc.ink,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TodayEyebrow(text = "Year ahead")
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Your 2027",
                        style = MaterialTheme.typography.serifDisplayMedium.copy(
                            fontSize = 22.sp,
                            lineHeight = 26.sp
                        ),
                        color = tc.ink,
                        maxLines = 1
                    )
                }

                // Paper Stock Toggle (Ivory vs Midnight)
                Row(
                    modifier = Modifier
                        .border(0.8.dp, tc.hairline, RoundedCornerShape(20.dp))
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selectedStock == PosterStock.Ivory) tc.primaryFill else Color.Transparent)
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedStock = PosterStock.Ivory
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Ivory",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedStock == PosterStock.Ivory) tc.primaryInk else tc.inkSecondary
                            )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selectedStock == PosterStock.Midnight) tc.primaryFill else Color.Transparent)
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedStock = PosterStock.Midnight
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Midnight",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedStock == PosterStock.Midnight) tc.primaryInk else tc.inkSecondary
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

                // Render page bitmap proof asynchronously
                var previewBitmap by remember(pageNum, selectedStock) { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(pageNum, selectedStock) {
                    withContext(Dispatchers.Default) {
                        previewBitmap = YearForecastPrintRenderer.renderPreview(
                            data = forecastData,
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
                        .border(0.8.dp, tc.hairline, RoundedCornerShape(16.dp))
                ) {
                    val currentPreview = previewBitmap
                    if (currentPreview != null) {
                        Image(
                            bitmap = currentPreview.asImageBitmap(),
                            contentDescription = "Page ${pageIdx + 1} of your 2027",
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (isPageLocked) Modifier.blur(14.dp) else Modifier),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = tc.gold, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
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
                                modifier = Modifier.padding(24.dp)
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
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Page $pageNum of $previewPages",
                                    style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
                                    color = tc.ink,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Opens when you unlock your 2027",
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
                            .padding(12.dp)
                            .background(OrbitaraTheme.colors.canvas.copy(alpha = 0.88f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "$pageNum / $previewPages",
                            style = TodayCaption.copy(fontSize = 11.sp),
                            color = tc.inkSecondary
                        )
                    }
                }
            }

            // Carousel Progress Track
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Page ${pagerState.currentPage + 1} of $previewPages",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = OrbitaraTheme.colors.textSecondary,
                        letterSpacing = 0.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(3.dp)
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
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(top = 18.dp, bottom = 20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isUnlocked) {
                        // Only what the report actually contains (see YearForecast2027DocumentBuilder).
                        Text(
                            text = "Twelve dated months, the year's retrograde windows and eclipses, " +
                                "and three priorities with four checkpoints. Worked out from your " +
                                "chart and the real 2027 sky.",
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

                        Spacer(modifier = Modifier.height(16.dp))

                        // The one primary action: solid ivory on dark, obsidian on light.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(tc.primaryFill)
                                .iosPressable {
                                    if (isProcessing) return@iosPressable
                                    haptic.play(HapticFeedbackType.Medium)
                                    billingManager?.purchaseForecast2027()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isProcessing) "Opening checkout…" else unlockCta,
                                style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                                color = tc.primaryInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }
                    } else {
                        // Unlocked State: Direct Download & Share actions
                        Text(
                            text = "Your 2027 is ready",
                            style = MaterialTheme.typography.serifDisplayMedium.copy(
                                fontSize = 22.sp,
                                lineHeight = 28.sp
                            ),
                            color = tc.ink,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Download Button
                            Button(
                                onClick = {
                                    if (isDownloading) return@Button
                                    isDownloading = true
                                    haptic.play(HapticFeedbackType.Light)
                                    coroutineScope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            YearForecastPrintRenderer.downloadPdf(
                                                context = context,
                                                data = forecastData,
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
                                                DownloadSaver.share(context, res.file, title = "Your 2027")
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tc.primaryFill,
                                    contentColor = tc.primaryInk
                                ),
                                shape = RoundedCornerShape(26.dp)
                            ) {
                                if (isDownloading) {
                                    CircularProgressIndicator(color = tc.primaryInk, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                } else {
                                    Icon(imageVector = Icons.Rounded.Download, contentDescription = null, tint = tc.primaryInk, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Download PDF", color = tc.primaryInk, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            // Share Button
                            OutlinedButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    coroutineScope.launch {
                                        val file = withContext(Dispatchers.IO) {
                                            YearForecastPrintRenderer.exportPdf(
                                                context = context,
                                                data = forecastData,
                                                stock = selectedStock
                                            )
                                        }
                                        if (file != null) {
                                            DownloadSaver.share(
                                                context = context,
                                                file = file,
                                                title = "Your 2027"
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                shape = RoundedCornerShape(26.dp),
                                border = BorderStroke(0.8.dp, tc.hairline)
                            ) {
                                Icon(imageVector = Icons.Rounded.Share, contentDescription = null, tint = tc.ink, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = tc.ink, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }

        // ── Purchase confirmation (shown only after a receipt) ──
        AnimatedVisibility(
            visible = showCelebration,
            enter = fadeIn(tween(320)),
            exit = fadeOut(tween(240))
        ) {
            YearForecastCelebrationOverlay(
                onExplore = {
                    haptic.play(HapticFeedbackType.Selection)
                    showCelebration = false
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(0)
                    }
                },
                onDownload = {
                    haptic.play(HapticFeedbackType.Light)
                    showCelebration = false
                    if (!isDownloading) {
                        isDownloading = true
                        coroutineScope.launch {
                            val res = withContext(Dispatchers.IO) {
                                YearForecastPrintRenderer.downloadPdf(
                                    context = context,
                                    data = forecastData,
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
                                    DownloadSaver.share(context, res.file, title = "Your 2027")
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
private fun YearForecastCelebrationOverlay(
    onExplore: () -> Unit,
    onDownload: () -> Unit,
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
            plate = SkyPlate.ARGO,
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
            TodayEyebrow(text = "Purchase complete")
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Your 2027 is ready",
                style = MaterialTheme.typography.serifDisplayMedium,
                color = tc.ink
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Every date in it was calculated from the real sky and your birth chart. " +
                    "Take it a month at a time.",
                style = TodayBody,
                color = tc.inkSecondary
            )

            Spacer(modifier = Modifier.height(28.dp))

            TodayHairline()
            CelebrationFeatureRow(
                title = "What happens in 2027",
                desc = "The ingresses, retrograde windows and eclipses, each with its date"
            )
            TodayHairline()
            CelebrationFeatureRow(
                title = "Twelve months, read for you",
                desc = "What each month is good for, and what to do with it"
            )
            TodayHairline()
            CelebrationFeatureRow(
                title = "Priorities and checkpoints",
                desc = "Three priorities in order, four checkpoints, and what to watch for"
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
                    text = "Read your 2027",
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
