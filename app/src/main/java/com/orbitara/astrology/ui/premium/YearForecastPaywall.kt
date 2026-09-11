package com.orbitara.astrology.ui.premium

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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

    // Page titles for preview indicators
    val pageTitles = listOf(
        "Cover & Solar Return",
        "The Macrocosm",
        "Pillar I: Dharma",
        "Pillar II: Love",
        "Pillar III: Abundance",
        "Pillar IV: Vitality",
        "2027 Calendar",
        "Sacred Seal"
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
                        text = "8-Page Archival Forecast",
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
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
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

                    // Frosted Lock Overlay for pages 2..8 when locked
                    if (isPageLocked) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.40f)),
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
                                    text = "Page $pageNum of 8 • Archival Vector Document",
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
                            text = "${pageNum}/8",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color.White)
                        )
                    }
                }
            }

            // Carousel dots
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(YearForecastPrintRenderer.TOTAL_PAGES) { idx ->
                    val isSelected = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (isSelected) 8.dp else 5.dp)
                            .background(
                                if (isSelected) AccentGold else OrbitaraTheme.colors.textSecondary.copy(alpha = 0.4f),
                                CircleShape
                            )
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
                            ValuePill("8 Pages", "Vector PDF")
                            ValuePill("Solar Return", "Exact Mandala")
                            ValuePill("4 Pillars", "Life Forecast")
                            ValuePill("Ephemeris", "2027 Horizon")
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
                            text = "✦ 2027 Dossier Unlocked & Ready",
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

        // Celebration Dialog
        if (showCelebration) {
            AlertDialog(
                onDismissRequest = { showCelebration = false },
                containerColor = OrbitaraTheme.colors.cardElevated,
                title = {
                    Text(
                        text = "✦ 2027 Dossier Unlocked",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = AccentGold
                        ),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                text = {
                    Text(
                        text = "Your complete 8-page archival forecast for 2027 is ready. You can swipe through all pages or download the vector print PDF anytime.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = OrbitaraTheme.colors.textPrimary),
                        textAlign = TextAlign.Center
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { showCelebration = false },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("View My 2027 Dossier", color = Color(0xFF14140F), fontWeight = FontWeight.Bold)
                    }
                }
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
