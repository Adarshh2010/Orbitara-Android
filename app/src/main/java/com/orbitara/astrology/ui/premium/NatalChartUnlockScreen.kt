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
import com.orbitara.astrology.data.PricingFormatter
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
 * same function that writes the PDF, and a plain list of what the purchase opens. The price
 * comes only from the store; while offerings load, no price is shown. The buying dock sits
 * outside the scroll so the button and price are on screen from the first frame.
 *
 * Purchase, restore and dismissal logic are unchanged: buy through
 * [com.orbitara.astrology.data.BillingManager.purchaseNatalChart], close once the receipt
 * grants access.
 */
@Composable
fun NatalChartUnlockScreen(onDismiss: () -> Unit) {
    BackHandler(onBack = onDismiss)

    val billingManager = SubscriptionManager.billingManager
    val chartPackage by billingManager?.natalChartPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = com.orbitara.astrology.data.BillingManager.PurchaseState())
        ?: remember { mutableStateOf(com.orbitara.astrology.data.BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    val haptic = rememberHapticFeedback()
    val isProcessing = purchaseResult is PurchaseResult.InProgress

    // The store's price, or nothing while offerings load. Never a guessed one.
    val storePrice = chartPackage?.product?.price?.formatted
    val unlockCta = PricingFormatter.ctaWithPrice("Unlock my full chart", chartPackage, null)

    val tc = rememberTodayColors()
    val isDark = OrbitaraTheme.colors.isDark
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        AnalyticsManager.logScreenView("Paywall_NatalChart", "NatalChartUnlockScreen")
    }

    LaunchedEffect(purchaseResult) {
        if (purchaseResult is PurchaseResult.Success && SubscriptionManager.hasNatalChartAccess) {
            delay(1400)
            billingManager?.consumePurchaseResult()
            onDismiss()
        }
    }

    // ── The reader: profile off the main thread, chart from the cache only ──
    val profile by produceState<UserProfile?>(initialValue = null, context) {
        value = withContext(Dispatchers.IO) { runCatching { UserManager.loadProfile(context) }.getOrNull() }
    }
    val cachedChart by rememberCachedNatalChart()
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
                        chart = chart,
                        style = "cosmic",
                        size = PosterSize.Small,
                        stock = posterStock,
                        birthDate = birthDate,
                        birthTime = ChartPrintRenderer.formatBirthTime(p),
                        birthPlace = p.birthPlace,
                        hasExactBirthTime = !p.hasUnknownBirthTime(),
                    ),
                    480,
                )
            }.getOrNull()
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
                        imageVector = Icons.Rounded.Close,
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
                    text = "Your Sun sign is the part people see. The Moon, the rising sign and all twelve " +
                        "houses are the parts that explain you. This keeps all of it, for good.",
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
                        if (c.ascendant.isNotBlank()) {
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
                                    style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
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

                // The written reading itself: the first pages are readable now.
                val readingDoc = remember(profile, cachedChart) {
                    val p = profile
                    val c = cachedChart
                    if (p != null && c != null) {
                        com.orbitara.astrology.data.reports.NatalReportBuilder.build(p, c)
                    } else null
                }
                if (readingDoc != null) {
                    Spacer(modifier = Modifier.height(26.dp))
                    Text(
                        text = "Your reading, page by page",
                        style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                        color = tc.ink,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Swipe through. The first ${com.orbitara.astrology.data.reports.NatalReportBuilder.FREE_PAGES} pages are free.",
                        style = TodayCaption,
                        color = tc.inkSecondary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    com.orbitara.astrology.ui.natal.NatalReportPager(
                        doc = readingDoc,
                        unlocked = false,
                        modifier = Modifier.height(380.dp),
                    )
                }

                Spacer(modifier = Modifier.height(26.dp))
                TodayEyebrow(text = "What's inside", color = tc.inkMuted)
                Spacer(modifier = Modifier.height(6.dp))
                TodayHairline()
                NatalInsideRow(
                    title = "Your full written reading",
                    desc = "A page for every planet: its sign, its house, and what it means for love, work, money and how you feel."
                )
                TodayHairline()
                NatalInsideRow(
                    title = "Your Vedic chart",
                    desc = "The sidereal (Lahiri) kundli beside your Western wheel. Its signs can differ from your Western big three."
                )
                TodayHairline()
                NatalInsideRow(
                    title = "All twelve houses",
                    desc = "Houses 6 to 12 open in full: work and health, partners, shared money, travel, career, friends and the hidden house."
                )
                TodayHairline()
                NatalInsideRow(
                    title = "A print-ready PDF poster",
                    desc = "A vector file you can print at any size, at any print shop, or simply keep."
                )
                TodayHairline()
                NatalInsideRow(
                    title = "Pay once",
                    desc = "No subscription. Yours on every phone you sign in to."
                )
                TodayHairline()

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

            // ── Buying dock: always on screen, price from the store ──
            TodayHairline()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "One-time purchase",
                            style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                            color = tc.ink
                        )
                        Text(
                            text = "Yours for life. Never renews.",
                            style = TodayCaption,
                            color = tc.inkSecondary
                        )
                    }
                    if (!storePrice.isNullOrBlank()) {
                        Text(
                            text = storePrice,
                            style = MaterialTheme.typography.serifDisplayMedium.copy(fontSize = 26.sp, lineHeight = 30.sp),
                            color = tc.ink,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                NatalBuyButton(
                    text = unlockCta,
                    isProcessing = isProcessing,
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        billingManager?.purchaseNatalChart()
                    }
                )

                ReportLegalRow(
                    onRestore = {
                        haptic.play(HapticFeedbackType.Light)
                        billingManager?.restorePurchases()
                    },
                    restoreEnabled = !isProcessing
                )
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
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(26.dp))
            .background(if (isProcessing) tc.primaryFill.copy(alpha = 0.6f) else tc.primaryFill)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isProcessing,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isProcessing) {
            CircularProgressIndicator(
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
