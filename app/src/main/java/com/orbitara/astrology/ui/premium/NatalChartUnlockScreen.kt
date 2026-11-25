package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.OrbitaraAstrolabeMark
import com.orbitara.astrology.ui.components.StatusBarScrim
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.data.birthDateOrNull
import com.orbitara.astrology.data.westernView
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.rememberCachedNatalChart
import com.orbitara.astrology.utils.ChartPrintRenderer
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.PosterSize
import com.orbitara.astrology.utils.PosterSpec
import com.orbitara.astrology.utils.PosterStock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The natal chart unlock: one purchase, kept for life.
 *
 * Value before price: the reader's own name and big three, their real poster rendered by the
 * same function that writes the PDF, and a plain list of what the purchase opens.
 * Google Play confirms the local price. The buying dock stays outside the scroll.
 *
 * Purchase, restore and dismissal logic are unchanged: buy through
 * [com.orbitara.astrology.data.BillingManager.purchaseNatalChart], close once the receipt
 * grants access.
 */
@Composable
fun NatalChartUnlockScreen(
    onDismiss: () -> Unit,
    onPurchased: (() -> Unit)? = null,
) {
    BackHandler(onBack = onDismiss)

    val billingManager = SubscriptionManager.billingManager
    val chartPackage by billingManager?.natalChartPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = com.orbitara.astrology.data.BillingManager.PurchaseState())
        ?: remember { mutableStateOf(com.orbitara.astrology.data.BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    val haptic = rememberHapticFeedback()
    val isProcessing = purchaseResult is PurchaseResult.InProgress

    val unlockCta = "Buy natal report"

    val tc = rememberTodayColors()
    val isDark = OrbitaraTheme.colors.isDark
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        AnalyticsManager.logScreenView("Paywall_NatalChart", "NatalChartUnlockScreen")
    }

    // Keyed on the entitlement as well as the result. Keyed on the result alone, a receipt that
    // arrived a moment before the unlock was mirrored ran this once with access still false and
    // never again: the buyer was left on the paywall they had just paid on, with nothing saying
    // it had worked, and the chart PDF still behind its lock as far as they could tell.
    val natalAccess = SubscriptionManager.hasNatalChartAccess
    val natalPurchase = purchaseResult is PurchaseResult.Success &&
        purchaseState.surface == com.orbitara.astrology.data.AnalyticsManager.PaywallSurface.NatalChart
    LaunchedEffect(natalPurchase, natalAccess) {
        if (!natalPurchase) return@LaunchedEffect
        if (!natalAccess) {
            // Ask the server to reconcile the receipt, then give the mirror a moment.
            com.orbitara.astrology.data.BackendApiClient.refreshAccountState(reconcilePurchases = true)
            delay(8_000)
            if (!SubscriptionManager.hasNatalChartAccess) {
                billingManager?.consumePurchaseResult()
                android.widget.Toast.makeText(
                    context,
                    "Your purchase is being confirmed. Your chart will be ready in a moment; you won't be charged again.",
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
            return@LaunchedEffect
        }
        billingManager?.consumePurchaseResult()
        if (onPurchased == null) {
            PurchaseSuccess.show(UnlockedProduct.NatalChart)
            onDismiss()
        } else {
            onPurchased()
        }
    }

    // ── The reader: profile off the main thread, chart from the cache only ──
    val profile by produceState<UserProfile?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) { runCatching { UserManager.loadProfile(context) }.getOrNull() }
    }
    val cachedSidereal by rememberCachedNatalChart()
    // The same zodiac as the wheel and the rest of the app.
    val cachedChart = remember(cachedSidereal, profile) {
        cachedSidereal?.westernView(profile?.birthDateOrNull())
    }
    val exactTime = profile?.let { !it.hasUnknownBirthTime() } ?: false
    val firstName = profile?.name?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }

    // Sun always; Moon and rising only with a real birth time, where they are certain.
    val bigThree = remember(cachedChart, exactTime) {
        val c = cachedChart ?: return@remember null
        buildList {
            c.sunSign.takeIf { it.isNotBlank() }?.let { add("Sun in $it") }
            if (exactTime) {
                c.moonSign.takeIf { it.isNotBlank() }?.let { add("Moon in $it") }
                c.ascendant.takeIf { it.isNotBlank() }?.let { add("$it rising") }
            }
        }.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    }

    val skyPlate = remember(profile) {
        profile?.zodiacSign?.name?.let { SkyPlate.forSign(it) } ?: SkyPlate.ORION
    }

    // ── The real poster, drawn by the same renderer as the PDF ──
    val posterStock = if (isDark) PosterStock.Midnight else PosterStock.Ivory
    val poster by produceState<Bitmap?>(initialValue = null, cachedChart, profile, posterStock) {
        val chart = cachedChart
        val p = profile
        if (chart == null || p == null) {
            value = null
            return@produceState
        }
        val birthDate = ChartPrintRenderer.formatBirthDate(p)
        if (birthDate == null) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            runCatching {
                ChartPrintRenderer.renderPreview(
                    PosterSpec(
                        name = p.name,
                        chart = cachedSidereal ?: chart,
                        style = "cosmic",
                        size = PosterSize.Small,
                        stock = posterStock,
                        birthDate = birthDate,
                        birthTime = ChartPrintRenderer.formatBirthTime(p),
                        birthPlace = p.birthPlace,
                        hasExactBirthTime = !p.hasUnknownBirthTime(),
                        birthLocalDate = p.birthDateOrNull(),
                    ),
                    480,
                )
            }.getOrNull()
        }
    }
    // The buyer's own report, built from the library text on the device. It is what the PDF
    // falls back to, so its page count and pages are what they will receive at minimum —
    // the page count shown is measured, never a marketing figure.
    val reportDoc by produceState<com.orbitara.astrology.utils.report.ReportDocument?>(initialValue = null, cachedSidereal, profile) {
        val raw = cachedSidereal
        val p = profile
        if (raw == null || p == null) { value = null; return@produceState }
        value = withContext(Dispatchers.Default) {
            runCatching {
                val facts = com.orbitara.astrology.data.reports.NatalFactsBuilder.build(p, raw.westernView(p.birthDateOrNull()))
                    ?: return@runCatching null
                com.orbitara.astrology.data.reports.NatalReportBuilder.build(facts, null, ChartPrintRenderer.formatBirthDate(p).orEmpty())
            }.getOrNull()
        }
    }
    val reportStock = PosterStock.Ivory
    // The chart poster page, then the written report (its cover through its colophon).
    val reportPages by produceState<Int?>(initialValue = null, reportDoc) {
        val d = reportDoc ?: return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching { com.orbitara.astrology.utils.report.ReportPdfRenderer.pageCount(d, reportStock, com.orbitara.astrology.utils.report.ReportPage.A4) + 1 }.getOrNull()
        }
    }
    val pagePreviews by produceState<List<Bitmap>>(initialValue = emptyList(), reportDoc) {
        val d = reportDoc ?: return@produceState
        value = withContext(Dispatchers.Default) {
            (1..3).mapNotNull { n ->
                runCatching {
                    com.orbitara.astrology.utils.report.ReportPdfRenderer.renderPreview(d, reportStock, com.orbitara.astrology.utils.report.ReportPage.A4, 420, n)
                }.getOrNull()
            }
        }
    }
    val posterAlpha by animateFloatAsState(
        targetValue = if (poster != null) 1f else 0f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 700),
        label = "natal_poster_fade"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        EngravedSky(
            plate = skyPlate,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.6f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── Top bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                        imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = tc.ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // ── Value first: scrolls for readers who want the detail ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
            ) {
                cachedChart?.let { wheelChart ->
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        com.orbitara.astrology.ui.natal.NatalChartWheel(
                            chart = wheelChart,
                            modifier = Modifier.widthIn(max = 300.dp).padding(horizontal = 16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                if (cachedChart == null) {
                    com.orbitara.astrology.ui.premium.PaywallOrrery(heightDp = 180f)
                }
                Spacer(modifier = Modifier.height(8.dp))
                TodayEyebrow(text = "Your birth chart")
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = if (firstName != null) "$firstName, the whole of your chart" else "The whole of your chart",
                    style = MaterialTheme.typography.serifDisplayMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
                    color = tc.ink
                )
                if (bigThree != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = bigThree,
                        style = TodayBody.copy(fontWeight = FontWeight.Medium),
                        color = tc.gold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = reportPages?.let { "A $it-page personal birth chart report, written from your chart: every planet and house explained, yours to keep as a PDF. 📩 It comes to your email too." }
                        ?: "A multi-page personal birth chart report: every planet and house explained, yours to keep as a PDF. 📩 It comes to your email too.",
                    style = TodayBody,
                    color = tc.inkSecondary
                )

                // Three real computed facts from the reader's chart as the hook
                val natalFacts = remember(cachedChart) {
                    val c = cachedChart ?: return@remember emptyList()
                    buildList {
                        if (c.sunSign.isNotBlank()) {
                            val sunHouse = c.getPlanet("Sun")?.house
                            val houseText = if (sunHouse != null && sunHouse > 0) " in house $sunHouse" else ""
                            add("Sun in ${c.sunSign}$houseText: your core vitality, purpose and identity")
                        }
                        if (c.moonSign.isNotBlank()) {
                            val moonHouse = c.getPlanet("Moon")?.house
                            val houseText = if (moonHouse != null && moonHouse > 0) " in house $moonHouse" else ""
                            add("Moon in ${c.moonSign}$houseText: your emotional instinct and inner sanctuary")
                        }
                        if (exactTime && c.ascendant.isNotBlank()) {
                            add("Ascendant at ${c.ascendant}: your natural presence and how you meet new beginnings")
                        } else {
                            val jup = c.getPlanet("Jupiter")
                            if (jup != null && jup.rasiName.isNotBlank()) {
                                add("Jupiter in ${jup.rasiName}: where opportunities and personal growth expand naturally")
                            }
                        }
                    }
                }

                if (natalFacts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(tc.primaryFill.copy(alpha = 0.08f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        TodayEyebrow("From your chart", color = tc.gold)
                        Spacer(modifier = Modifier.height(6.dp))
                        natalFacts.take(3).forEach { fact ->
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
                                    style = TodayBody.copy(fontSize = 15.sp, lineHeight = 21.sp),
                                    color = tc.ink,
                                )
                            }
                        }
                    }
                }

                if (poster != null) {
                    Spacer(modifier = Modifier.height(22.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { alpha = posterAlpha },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bmp = poster
                        Box(
                            modifier = Modifier
                                .width(128.dp)
                                .aspectRatio(PosterSize.Small.aspect)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(posterStock.paper))
                                .border(0.8.dp, tc.hairline, RoundedCornerShape(6.dp))
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Your natal chart poster",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            TodayEyebrow(text = "Your poster")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Your own chart, exactly as the PDF prints it. " +
                                    "12 × 18 in, 18 × 24 in or A2, on ivory or midnight paper.",
                                style = TodayCaption,
                                color = tc.inkSecondary
                            )
                        }
                    }
                }

                if (pagePreviews.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    TodayEyebrow(text = reportPages?.let { "Your report · $it pages" } ?: "Your report")
                    Spacer(modifier = Modifier.height(10.dp))
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(pagePreviews.size) { index ->
                            val bmp = pagePreviews[index]
                            val last = index == pagePreviews.lastIndex
                            Box(
                                modifier = Modifier
                                    .width(150.dp)
                                    .aspectRatio(bmp.width.toFloat() / bmp.height)
                                    .clip(RoundedCornerShape(6.dp))
                                    .border(0.8.dp, tc.hairline, RoundedCornerShape(6.dp))
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Page ${index + 2} of your report",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Fit
                                )
                                // The text below the first page is the paid part: covered by a flat
                                // sheet of the report's paper from 40% down, a clean edge, no fade.
                                if (index > 0) {
                                    Column(Modifier.fillMaxSize()) {
                                        Spacer(Modifier.weight(0.4f))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(0.6f)
                                                .background(Color(reportStock.paper).copy(alpha = 0.97f)),
                                        )
                                    }
                                }
                                if (last && reportPages != null) {
                                    Text(
                                        text = "+${(reportPages!! - 1 - pagePreviews.size).coerceAtLeast(0)} more pages",
                                        style = TodayCaption.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFF4A3828),
                                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))
                TodayEyebrow(text = "What's inside", color = tc.inkMuted)
                Spacer(modifier = Modifier.height(8.dp))
                com.orbitara.astrology.ui.premium.PaywallFeatureList(NATAL_FEATURES)
                Spacer(modifier = Modifier.height(8.dp))
                TodayHairline()
                // Two readers on the birth chart report, then the early readers' rating, quietly.
                com.orbitara.astrology.ui.components.ReaderVoices(
                    topic = com.orbitara.astrology.data.ReviewTopic.NATAL,
                    limit = 2,
                    modifier = Modifier.padding(top = 22.dp),
                )

                // Purchase Error Banner
                if (purchaseResult is PurchaseResult.Error) {
                    Spacer(modifier = Modifier.height(16.dp))
                    PurchaseResultBanner(
                        result = purchaseResult,
                        onDismiss = { billingManager?.consumePurchaseResult() }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
            }

            // Buying dock opens Google Play, which confirms the local price.
            TodayHairline()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                com.orbitara.astrology.ui.premium.StorePurchaseButton(
                    available = chartPackage != null,
                    text = unlockCta,
                    loading = isProcessing,
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        billingManager?.purchaseNatalChart()
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun NatalInsideRow(title: String, desc: String) {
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

/** The one primary action: solid ivory on dark, obsidian on light. No gradient, no sweep. */
@Composable
private fun NatalBuyButton(
    text: String,
    isProcessing: Boolean,
    onClick: () -> Unit
) {
    val tc = rememberTodayColors()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "natal_cta_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .buyGlow(RoundedCornerShape(26.dp), active = !isProcessing)
            .clip(RoundedCornerShape(26.dp))
            .background(if (isProcessing) tc.primaryFill.copy(alpha = 0.6f) else tc.primaryFill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isProcessing,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isProcessing) {
            com.orbitara.astrology.ui.components.ActivityIndicator(
                color = tc.primaryInk,
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(
                text = text,
                style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                color = tc.primaryInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

/** What the birth chart unlock opens. Every line is true of the product today. */
private val NATAL_FEATURES = listOf(
    com.orbitara.astrology.ui.premium.PaywallFeature("\u260A\uFE0E", "Your full written report", "Written from your exact chart. Pro shows the wheel; this explains it, page by page."),
    com.orbitara.astrology.ui.premium.PaywallFeature("\u2609\uFE0E", "A chapter for every planet", "Sun to Ketu and your Ascendant: sign, house, nakshatra and what it means in real life."),
    com.orbitara.astrology.ui.premium.PaywallFeature("\u2643\uFE0E", "All twelve houses, plus aspects", "Each area of life with its sign and planets, and how your planets work together."),
    com.orbitara.astrology.ui.premium.PaywallFeature("\u2644\uFE0E", "Strengths, growth and a closing summary", "Opens with your wheel and Big Three; a print-ready cover, sharp at any size."),
    com.orbitara.astrology.ui.premium.PaywallFeature("\u2640\uFE0E", "Download it again any time", "It stays on your Orbitara account, on every device you sign in to."),
)
