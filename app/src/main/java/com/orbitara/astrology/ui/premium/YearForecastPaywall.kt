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
 * 2027 Celestial Year-Ahead Forecast Dossier ($14.99).
 */
@Composable
fun YearForecastPaywall(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()

    val isUnlocked = SubscriptionManager.hasForecast2027Access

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

    val forecastData = remember(userProfile, natalChart) {
        YearForecast2027Engine.generate(userProfile, natalChart)
    }

    val pagerState = rememberPagerState(pageCount = { YearForecastPrintRenderer.TOTAL_PAGES })

    // Page titles for preview indicators (28 pages)
    val pageTitles = listOf(
        "Cover & Solar Return",
        "Your 2027 at a Glance",
        "The Big Theme of Your Year",
        "What You're Growing Into",
        "What to Leave Behind",
        "Your Personal Priorities",
        "Love & Relationships",
        "Career, Vocation & Purpose",
        "Money, Resources & Planning",
        "Your Energy & Pace",
        "January: The Winter Threshold",
        "February: The Eclipse Awakening",
        "March: The Vernal Spark",
        "April: The Aries Crucible",
        "May: The Taurus Sanctuary",
        "June: Solstice Elevation",
        "July: The Leo Ingress",
        "August: The Great Eclipse",
        "September: The Virgo Discernment",
        "October: The Libra Mirror",
        "November: The Scorpio Alchemy",
        "December: Solstice Culmination",
        "2027 Chronos Calendar Matrix",
        "When to Push / When to Pause",
        "Actionable Quarterly Checklists",
        "Your Three Biggest Opportunities",
        "What to Watch: The Four Traps",
        "Year in Review & Sovereign Seal"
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
                        text = "2027 CELESTIAL DOSSIER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 2.sp,
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        )
                    )
                    Text(
                        text = "28-Page Master Annual Guide",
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

                    // Frosted Lock Overlay for pages 2..20 when locked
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
                                    text = "Page $pageNum of ${YearForecastPrintRenderer.TOTAL_PAGES} • Archival Vector Document",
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
                            text = "${pageNum}/${YearForecastPrintRenderer.TOTAL_PAGES}",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White)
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
                    text = "Page ${pagerState.currentPage + 1} of ${YearForecastPrintRenderer.TOTAL_PAGES}  •  ${pageTitles.getOrElse(pagerState.currentPage) { "Forecast" }}",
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
                        .background(OrbitaraTheme.colors.cardElevated)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = (pagerState.currentPage + 1).toFloat() / YearForecastPrintRenderer.TOTAL_PAGES)
                            .fillMaxHeight()
                            .background(AccentGold)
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
                            ValuePill("28 Pages", "Master Guide")
                            ValuePill("12 Months", "11 Insights Each")
                            ValuePill("Chronos", "Eclipse Matrix")
                            ValuePill("Quarterly", "Action Checklists")
                        }

                        Spacer(modifier = Modifier.height(16.dp))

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
                                    haptic.play(HapticFeedbackType.Success)
                                    SubscriptionManager.unlockForecast2027(context)
                                    showCelebration = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stars,
                                    contentDescription = null,
                                    tint = Color(0xFF14140F),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Unlock 2027 Dossier • $14.99",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = Color(0xFF14140F),
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.3.sp
                                    )
                                )
                            }
                        }
                    } else {
                        // Unlocked State: Direct Download & Share actions
                        Text(
                            text = "• 2027 Dossier Unlocked & Ready",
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
                                                DownloadSaver.share(context, res.file, title = "2027 Celestial Year-Ahead Dossier")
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
                                                title = "2027 Celestial Year-Ahead Dossier"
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
                                    DownloadSaver.share(context, res.file, title = "2027 Celestial Year-Ahead Dossier")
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
    val infiniteTransition = rememberInfiniteTransition(label = "celebration_pulse")
    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.65f,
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
        // Celestial Canvas Background with Pulse Rings & Starburst
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.28f)
            val maxRadius = size.width * 0.45f

            // Golden cosmic aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        StardustGold.copy(alpha = 0.22f),
                        Color(0xFF2E1A47).copy(alpha = 0.32f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * 1.8f
                ),
                center = center,
                radius = maxRadius * 1.8f
            )

            // Expanding celebration rings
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

            // Starburst Orbiting Dots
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

        // Foreground Content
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
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Seal of Solar Return",
                        tint = StardustGold,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Eyebrow Tag
            Text(
                text = "• ASTRONOMICAL RETURN SEALED •",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 2.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentGold
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Main Title
            Text(
                text = "Your 2027 Master Guide",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = AccentIvory
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Your complete 28-page master annual guide is ready. Take your time with it — it contains dedicated monthly playbooks, quarterly decision timing, and strategic opportunity frontiers.",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = AccentIvoryMuted,
                    lineHeight = 20.sp
                ),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Features Card
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CelebrationFeatureRow(
                        title = "28-Page Master Annual Guide",
                        desc = "300 DPI vector typography, Solar Return Mandala & Chronos Matrix"
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.8.dp)
                    CelebrationFeatureRow(
                        title = "Dedicated 12 Monthly Guides",
                        desc = "11 Practical elements per month: focus, love, career, and practical moves"
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.8.dp)
                    CelebrationFeatureRow(
                        title = "Quarterly Actionable Compass",
                        desc = "Checklists for Q1-Q4, when to push/pause, and 4 subtle traps to avoid"
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Primary CTA: Read Your 2027 Guide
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
                        text = "Read Your 2027 Guide",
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
