package com.orbitara.astrology.ui.natal

import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.reports.NatalReportBuilder
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.NatalReportRenderer
import com.orbitara.astrology.utils.PosterStock
import com.orbitara.astrology.utils.SaveResult
import com.orbitara.astrology.utils.DownloadSaver
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.report.ReportDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The natal reading's pages, swipeable. Before purchase the first
 * [NatalReportBuilder.FREE_PAGES] pages are readable and the rest sit under a blurred veil.
 */
@Composable
fun NatalReportPager(
    doc: ReportDocument,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val tc = rememberTodayColors()
    val stock = if (OrbitaraTheme.colors.isDark) PosterStock.Midnight else PosterStock.Ivory
    var totalPages by remember(doc, stock) { mutableStateOf(0) }
    LaunchedEffect(doc, stock) {
        totalPages = withContext(Dispatchers.Default) {
            runCatching { NatalReportRenderer.pageCount(doc, stock) }.getOrDefault(0)
        }
    }
    if (totalPages == 0) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = tc.gold, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
        }
        return
    }
    val pagerState = rememberPagerState(pageCount = { totalPages })
    HorizontalPager(
        state = pagerState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 40.dp),
        pageSpacing = 14.dp,
    ) { index ->
        val pageNumber = index + 1
        val locked = !unlocked && pageNumber > NatalReportBuilder.FREE_PAGES
        var bitmap by remember(doc, stock, pageNumber) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(doc, stock, pageNumber) {
            bitmap = withContext(Dispatchers.Default) {
                runCatching { NatalReportRenderer.renderPreview(doc, stock, 720, pageNumber) }.getOrNull()
            }
        }
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .aspectRatio(595f / 842f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(stock.paper))
                    .border(0.8.dp, tc.hairline, RoundedCornerShape(14.dp)),
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Page $pageNumber of your birth chart reading",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (locked) Modifier.blur(14.dp) else Modifier),
                    )
                } else {
                    CircularProgressIndicator(
                        color = tc.gold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp).align(Alignment.Center),
                    )
                }
                if (locked) {
                    // Near-opaque below API 31, where blur does nothing.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                OrbitaraTheme.colors.canvas.copy(
                                    alpha = if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) 0.96f else 0.72f,
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .border(0.8.dp, tc.gold.copy(alpha = 0.6f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = tc.gold, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Page $pageNumber of $totalPages",
                                style = TodayCaption,
                                color = tc.inkSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                Text(
                    text = "$pageNumber / $totalPages",
                    style = TodayCaption.copy(fontSize = 11.sp),
                    color = tc.inkSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .background(OrbitaraTheme.colors.canvas.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/**
 * Full-screen reader for the natal reading. Owners can page through every page and save the
 * PDF to Downloads; everyone else sees the free pages and a way to unlock the rest.
 */
@Composable
fun NatalReadingScreen(
    profile: UserProfile,
    chart: NatalChartData,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onClose)
    val tc = rememberTodayColors()
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val unlocked = SubscriptionManager.hasNatalChartAccess
    val doc = remember(profile, chart) { NatalReportBuilder.build(profile, chart) }
    var saving by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Your birth chart reading",
                style = TodayBody.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
                color = tc.ink,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .pressable(haptic = HapticFeedbackType.Light, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tc.inkSecondary)
            }
        }

        if (doc == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Your chart is still being cast. Try again in a moment.",
                    style = TodayBody,
                    color = tc.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp),
                )
            }
            return@Column
        }

        NatalReportPager(
            doc = doc,
            unlocked = unlocked,
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 16.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (unlocked) {
                TodayPrimaryPill(
                    text = if (saving) "Saving…" else "Download PDF",
                    onClick = click@{
                        if (saving) return@click
                        haptic.play(HapticFeedbackType.Medium)
                        saving = true
                        val stock = PosterStock.Ivory
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                NatalReportRenderer.downloadPdf(context, doc, stock)
                            }
                            saving = false
                            when (result) {
                                is SaveResult.Saved -> Toast.makeText(context, "Saved to Downloads", Toast.LENGTH_LONG).show()
                                is SaveResult.NeedsShareFallback -> DownloadSaver.share(context, result.file, title = doc.fileTitle)
                                is SaveResult.Failed -> Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(
                    text = "The first ${NatalReportBuilder.FREE_PAGES} pages are yours to read.",
                    style = TodayCaption,
                    color = tc.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                TodayPrimaryPill(
                    text = "Unlock the full reading",
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        SubscriptionManager.showNatalChartUnlock.value = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
