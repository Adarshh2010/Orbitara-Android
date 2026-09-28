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
import com.orbitara.astrology.data.reports.ReportWriting
import com.orbitara.astrology.data.reports.WesternCharts
import com.orbitara.astrology.data.reports.YearFacts
import com.orbitara.astrology.data.reports.YearProse
import com.orbitara.astrology.data.reports.YearReportBuilder
import com.orbitara.astrology.data.reports.toJson
import com.orbitara.astrology.utils.report.ReportDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Where the reader's chart and 2027 facts stand while the page opens. */
private sealed interface YearChartState {
    data object Loading : YearChartState
    data object NoBirthDate : YearChartState
    data object Failed : YearChartState
    data class Ready(val facts: YearFacts, val birthLabel: String) : YearChartState
}

/** The personal writing, after purchase. */
private enum class YearWriting { Idle, Writing, Failed }

/**
 * The facts block sent to /report-writing, plus a small "reader" object (age, gender, goal,
 * life score) that the server validates and uses to tailor the writing. Bounds match the
 * server's validation exactly; anything outside them is left out rather than sent.
 */
private fun yearFactsJson(facts: YearFacts, profile: UserProfile): JSONObject {
    val json = facts.toJson()
    val reader = JSONObject()
    // Age during the report's year: stable for the whole report, so the cached writing keeps
    // matching these facts.
    profile.birthYear.trim().toIntOrNull()?.let { y ->
        val age = 2027 - y
        if (age in 13..110) reader.put("age", age)
    }
    profile.gender.trim().take(20).takeIf { it.isNotEmpty() }?.let { reader.put("gender", it) }
    profile.coreFocus.trim().take(60).takeIf { it.isNotEmpty() }?.let { reader.put("goal", it) }
    profile.lifeScore.takeIf { it in 0..10 }?.let { reader.put("lifeScore", it) }
    if (reader.length() > 0) json.put("reader", reader)
    return json
}

/**
 * Preview, purchase and download of "Your 2027".
 *
 * Before purchase the document is built from the calculated facts alone and the first
 * [YearReportBuilder.FREE_PAGES] pages are readable; the rest sit under a cover. After the
 * receipt, the reader's own writing is fetched from /report-writing (once, then kept on the
 * device) and the document is rebuilt with it. If the writing is not available the template
 * document stays, complete and readable, with a quiet retry.
 *
 * Colours come from [rememberTodayColors] so the page reads correctly on both canvases. The
 * price is whatever the store returns; nothing here hardcodes one.
 */
@Composable
fun YearForecastPaywall(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val tc = rememberTodayColors()
    val isDarkTheme = OrbitaraTheme.colors.isDark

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

    // Paper follows the app theme until the reader picks one.
    var selectedStock by remember { mutableStateOf(if (isDarkTheme) PosterStock.Midnight else PosterStock.Ivory) }
    var isDownloading by remember { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }
    var restoreRequested by remember { mutableStateOf(false) }

    ReportRestoreFeedback(
        restoreRequested = restoreRequested,
        onFinished = { restoreRequested = false },
    )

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

    // ── The reader's chart and their 2027 facts (Western zodiac, calculated on the phone) ──
    val userProfile = remember { UserManager.loadProfile(context) ?: UserProfile() }
    val chartState by produceState<YearChartState>(initialValue = YearChartState.Loading, userProfile) {
        val chart = runCatching { WesternCharts.castProfile(userProfile) }.getOrNull()
        value = if (chart == null) {
            YearChartState.NoBirthDate
        } else {
            val facts = withContext(Dispatchers.Default) {
                runCatching { YearForecastPrintRenderer.facts(chart) }.getOrNull()
            }
            if (facts == null) YearChartState.Failed
            else YearChartState.Ready(facts, YearForecastPrintRenderer.birthLabel(chart, userProfile.birthPlace))
        }
    }
    val ready = chartState as? YearChartState.Ready

    // ── The personal writing (after purchase only) ──
    var prose by remember { mutableStateOf<YearProse?>(null) }
    var writing by remember { mutableStateOf(YearWriting.Idle) }
    var writingAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(isUnlocked, ready, writingAttempt) {
        val r = ready ?: return@LaunchedEffect
        if (!isUnlocked || prose != null) return@LaunchedEffect
        writing = YearWriting.Writing
        val factsJson = withContext(Dispatchers.Default) { yearFactsJson(r.facts, userProfile) }
        var result = withContext(Dispatchers.IO) {
            ReportWriting.fetch(context, ReportWriting.Kind.YEAR_2027, factsJson)
        }
        if (result is ReportWriting.Result.NotEntitled) {
            // Straight after a purchase the server may not have seen the receipt yet.
            BackendApiClient.refreshAccountState(reconcilePurchases = true)
            delay(3_000)
            result = withContext(Dispatchers.IO) {
                ReportWriting.fetch(context, ReportWriting.Kind.YEAR_2027, factsJson)
            }
        }
        val outcome = result
        if (outcome is ReportWriting.Result.Written) {
            val written = outcome.prose
            val parsed = withContext(Dispatchers.Default) {
                runCatching { ReportWriting.parseYear(written) }.getOrNull()
            }
            prose = parsed
            writing = if (parsed != null) YearWriting.Idle else YearWriting.Failed
        } else {
            writing = YearWriting.Failed
        }
    }

    // ── The document: facts plus writing when there is some, otherwise the template ──
    val currentProse = prose
    val doc by produceState<ReportDocument?>(initialValue = null, ready, currentProse) {
        val r = ready
        value = if (r == null) null else withContext(Dispatchers.Default) {
            runCatching { YearForecastPrintRenderer.document(r.facts, currentProse, r.birthLabel) }.getOrNull()
        }
    }
    val docVersion = remember(doc) { doc?.let { System.identityHashCode(it) } ?: 0 }

    val totalPages by produceState(initialValue = 1, doc, selectedStock) {
        val d = doc ?: return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching { YearForecastPrintRenderer.pageCount(d, selectedStock) }.getOrDefault(1)
        }.coerceAtLeast(1)
    }

    val pagerState = rememberPagerState(pageCount = { if (doc == null) 1 else totalPages })

    // Rendered pages, per (page, stock, document version). Bounded in bytes: a page is ~2.7 MB.
    val previewCache = remember {
        object : android.util.LruCache<String, Bitmap>(40 * 1024 * 1024) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
        }
    }

    fun saveOrShare(share: Boolean) {
        val d = doc ?: return
        if (isDownloading) return
        isDownloading = true
        coroutineScope.launch {
            if (share) {
                val file = withContext(Dispatchers.IO) {
                    YearForecastPrintRenderer.exportPdf(context = context, doc = d, stock = selectedStock)
                }
                isDownloading = false
                if (file != null) {
                    DownloadSaver.share(context = context, file = file, title = "Your 2027")
                } else {
                    Toast.makeText(context, "Couldn't prepare the PDF. Please try again.", Toast.LENGTH_LONG).show()
                }
            } else {
                val res = withContext(Dispatchers.IO) {
                    YearForecastPrintRenderer.downloadPdf(context = context, doc = d, stock = selectedStock)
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

    // The reader's own constellation, engraved and quiet behind the pages.
    val skyPlate = remember(userProfile) {
        userProfile.zodiacSign?.name?.let { SkyPlate.forSign(it) } ?: SkyPlate.ARGO
    }
    val firstName = remember(userProfile) {
        userProfile.name.trim().substringBefore(' ').takeIf { it.isNotBlank() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        EngravedSky(
            plate = skyPlate,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.45f
        )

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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TodayEyebrow(text = if (firstName != null) "Written for $firstName" else "Year ahead")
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
                    // The reader's Sun, from their own chart.
                    val sunLine = ready?.facts?.chart?.sun?.sign
                    if (sunLine != null) {
                        Text(
                            text = "$sunLine Sun · read from your chart",
                            style = TodayCaption.copy(fontSize = 12.sp),
                            color = tc.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Paper: light or dark stock for the PDF.
                Row(
                    modifier = Modifier
                        .border(0.8.dp, tc.hairline, RoundedCornerShape(20.dp))
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(PosterStock.Ivory to "Light", PosterStock.Midnight to "Dark").forEach { (stock, label) ->
                        val selected = selectedStock == stock
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) tc.primaryFill else Color.Transparent)
                                .clickable {
                                    if (!selected) {
                                        haptic.play(HapticFeedbackType.Selection)
                                        selectedStock = stock
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) tc.primaryInk else tc.inkSecondary
                                )
                            )
                        }
                    }
                }
            }

            when (chartState) {
                YearChartState.NoBirthDate, YearChartState.Failed -> {
                    val noDate = chartState == YearChartState.NoBirthDate
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 28.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (noDate) "Add your birth date" else "Your 2027 couldn't be worked out",
                            style = MaterialTheme.typography.serifDisplayMedium.copy(fontSize = 22.sp, lineHeight = 28.sp),
                            color = tc.ink,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (noDate) {
                                "Your 2027 is worked out from your own birth chart. Add your birth date " +
                                    "in your profile, then open this page again."
                            } else {
                                "Something went wrong while calculating your year. Close this page and " +
                                    "open it again."
                            },
                            style = TodayBody,
                            color = tc.inkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        TodaySecondaryPill(
                            text = "Close",
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                else -> {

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
                val isPageLocked = !isUnlocked && pageNum > YearReportBuilder.FREE_PAGES
                val pageDoc = doc
                val cacheKey = "${pageNum}_${selectedStock.name}_$docVersion"

                var previewBitmap by remember(cacheKey) { mutableStateOf<Bitmap?>(previewCache.get(cacheKey)) }
                LaunchedEffect(cacheKey, pageDoc) {
                    if (previewBitmap != null || pageDoc == null) return@LaunchedEffect
                    val stock = selectedStock
                    val rendered = withContext(Dispatchers.Default) {
                        runCatching {
                            YearForecastPrintRenderer.renderPreview(
                                doc = pageDoc,
                                stock = stock,
                                widthPx = 720,
                                pageNumber = pageNum
                            )
                        }.getOrNull()
                    }
                    if (rendered != null) {
                        previewCache.put(cacheKey, rendered)
                        previewBitmap = rendered
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .aspectRatio(612f / 792f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(selectedStock.paper))
                            .border(0.8.dp, tc.hairline, RoundedCornerShape(16.dp))
                    ) {
                        val currentPreview = previewBitmap
                        if (currentPreview != null) {
                            Image(
                                bitmap = currentPreview.asImageBitmap(),
                                contentDescription = "Page $pageNum of your 2027",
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
                                        text = "The rest of your year is here",
                                        style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
                                        color = tc.ink,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Page $pageNum of $totalPages",
                                        style = TodayCaption,
                                        color = tc.inkSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }

                        if (!isUnlocked && !isPageLocked && pageDoc != null) {
                            ReportFreePageTag(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            )
                        }

                        // Page number, bottom-right
                        if (pageDoc != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                                    .background(OrbitaraTheme.colors.canvas.copy(alpha = 0.88f), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "$pageNum / $totalPages",
                                    style = TodayCaption.copy(fontSize = 11.sp),
                                    color = tc.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Carousel Progress Track
            val pagesShown = if (doc == null) 1 else totalPages
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Page ${pagerState.currentPage + 1} of $pagesShown",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = tc.inkSecondary,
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
                            .fillMaxWidth(fraction = ((pagerState.currentPage + 1).toFloat() / pagesShown).coerceIn(0f, 1f))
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
                    .padding(top = 14.dp, bottom = 8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isUnlocked) {
                        // Three real computed facts from the reader's chart as the hook
                        fun ord(n: Int): String = when (n) { 1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; else -> "${n}th" }
                        val factsList = buildList {
                            val jup = ready?.facts?.jupiter?.firstOrNull()
                            if (jup != null) {
                                val monthStr = jup.from?.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.getDefault()))
                                val timing = if (monthStr != null) "in $monthStr" else "in 2027"
                                add("Jupiter enters your ${ord(jup.house)} house (${jup.sign}) $timing")
                            }
                            val sat = ready?.facts?.saturn?.firstOrNull()
                            if (sat != null) {
                                add("Saturn grounds your ${ord(sat.house)} house in ${sat.sign}")
                            }
                            val firstHit = ready?.facts?.yearHits?.minByOrNull { it.date }
                            if (firstHit != null) {
                                val hitDate = firstHit.date.format(
                                    java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.getDefault())
                                )
                                add("${firstHit.label.replaceFirstChar { it.uppercase() }}, exact on $hitDate")
                            } else {
                                val ecl = ready?.facts?.eclipses?.firstOrNull()
                                if (ecl != null) {
                                    val eclDate = ecl.date.format(
                                        java.time.format.DateTimeFormatter.ofPattern("d MMMM", java.util.Locale.getDefault())
                                    )
                                    add("Eclipse in your ${ord(ecl.house)} house (${ecl.sign}) on $eclDate")
                                }
                            }
                        }

                        if (factsList.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(tc.primaryFill.copy(alpha = 0.08f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(
                                    text = "READ FROM YOUR 2027 SKY",
                                    style = OrbitaraEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.3.sp),
                                    color = tc.gold,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                factsList.take(3).forEach { fact ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = "•",
                                            style = TodayBody.copy(fontWeight = FontWeight.Bold),
                                            color = tc.gold,
                                            modifier = Modifier.padding(end = 8.dp),
                                        )
                                        Text(
                                            text = fact,
                                            style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
                                            color = tc.ink,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Text(
                            text = "Twelve months read for you, each with its best and gentler days, the " +
                                "year's turning points, and a letter written to you. Worked out from " +
                                "your chart and the real 2027 sky.",
                            style = TodayCaption,
                            color = tc.inkSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (doc != null && totalPages > 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$totalPages-page PDF · the first ${YearReportBuilder.FREE_PAGES} pages are free to read",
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

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "One-time purchase. Yours to keep as a PDF.",
                            style = TodayCaption.copy(fontSize = 12.sp),
                            color = tc.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ReportLegalRow(
                            onRestore = {
                                haptic.play(HapticFeedbackType.Light)
                                restoreRequested = true
                                billingManager?.restorePurchases()
                            },
                            restoreEnabled = !isProcessing
                        )
                    } else {
                        when (writing) {
                            YearWriting.Writing -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(color = tc.gold, strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Writing your year… this takes about a minute",
                                        style = TodayCaption,
                                        color = tc.inkSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            YearWriting.Failed -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Your personal writing isn't ready yet",
                                        style = TodayCaption,
                                        color = tc.inkSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Try again",
                                        style = TodayCaption.copy(fontWeight = FontWeight.SemiBold),
                                        color = tc.gold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptic.play(HapticFeedbackType.Light)
                                                writingAttempt++
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                            YearWriting.Idle -> {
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
                            }
                        }

                        // Hold the PDF while the writing is on its way, so nobody saves the
                        // template copy thinking it is the finished report.
                        val canSave = doc != null && writing != YearWriting.Writing
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    saveOrShare(share = false)
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tc.primaryFill,
                                    contentColor = tc.primaryInk,
                                    disabledContainerColor = tc.primaryFill.copy(alpha = 0.4f),
                                    disabledContentColor = tc.primaryInk.copy(alpha = 0.7f)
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

                            OutlinedButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    saveOrShare(share = true)
                                },
                                enabled = canSave,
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
                    if (writing == YearWriting.Writing) {
                        Toast.makeText(context, "Your year is still being written. Save it in a minute.", Toast.LENGTH_LONG).show()
                    } else {
                        saveOrShare(share = false)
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
