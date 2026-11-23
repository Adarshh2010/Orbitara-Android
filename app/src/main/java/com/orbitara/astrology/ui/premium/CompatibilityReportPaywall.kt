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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.orbitara.astrology.data.reports.CompatFacts
import com.orbitara.astrology.data.reports.CompatProse
import com.orbitara.astrology.data.reports.CompatReportBuilder
import com.orbitara.astrology.data.reports.ReportArchive
import com.orbitara.astrology.data.reports.ReportWriting
import com.orbitara.astrology.data.reports.WesternCharts
import com.orbitara.astrology.data.reports.toJson
import com.orbitara.astrology.utils.report.ReportDocument
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Where the two charts and the report's facts stand while the page opens. */
private sealed interface CompatChartState {
    data object Loading : CompatChartState
    data object MissingDates : CompatChartState
    data object Failed : CompatChartState
    data class Ready(val facts: CompatFacts, val factsJson: JSONObject, val coupleKey: String) : CompatChartState
}

/** The personal writing for this couple. */
private enum class CompatWriting { Idle, Writing, Failed }

private const val COMPAT_UNLOCK_PREFS = "orbitara_compat_unlocks"

/**
 * The couple's key, matching the server's couple id: the user's birth date, the partner's
 * name and the partner's birth date. One purchase per couple, whatever else changes.
 */
private fun compatCoupleKey(facts: CompatFacts): String {
    val raw = listOf(facts.user.birthDate.toString(), facts.partner.name, facts.partner.birthDate.toString())
        .joinToString("|") { it.trim().lowercase() }
    val digest = java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
    return digest.joinToString("") { "%02x".format(it) }.take(32)
}

private fun isCoupleUnlockedLocally(context: android.content.Context, key: String): Boolean =
    runCatching {
        context.getSharedPreferences(COMPAT_UNLOCK_PREFS, android.content.Context.MODE_PRIVATE).getBoolean(key, false)
    }.getOrDefault(false)

private fun rememberCoupleUnlock(context: android.content.Context, key: String, unlocked: Boolean) {
    runCatching {
        context.getSharedPreferences(COMPAT_UNLOCK_PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(key, unlocked).apply()
    }
}

/**
 * Preview, unlock and download of the compatibility report for the user and their partner.
 *
 * A couple is unlocked only when the server says so. Opening the report with an allowance, or
 * after buying one, asks /report-writing for the writing, which spends exactly one allowance on
 * the server the first time for this couple and nothing ever after. The answer is remembered
 * per couple so an unlocked report opens offline.
 *
 * When either birth date is missing the page says so and offers nothing to buy. Colours come
 * from [rememberTodayColors] so the page reads correctly on the light and the dark canvas.
 */
@Composable
fun CompatibilityReportPaywall(onDismiss: () -> Unit) {
    val partner by CompatibilityReportSubject.current
    val profile by UserManager.profileFlow.collectAsState()
    // A changed couple owns a fresh document and fresh async jobs, never the old prose.
    key(profile, partner) { CompatibilityReportStudio(onDismiss) }
}

@Composable
private fun CompatibilityReportStudio(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val reportSession = remember { ReportWriting.session() }
    val epoch = remember { AccountScopedData.epoch.intValue }
    val currentEpoch = AccountScopedData.epoch.intValue
    if (epoch != currentEpoch || reportSession?.isCurrent?.invoke() == false) {
        LaunchedEffect(currentEpoch) { onDismiss() }
        return
    }
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val tc = rememberTodayColors()
    val isDarkTheme = OrbitaraTheme.colors.isDark

    val billingManager = SubscriptionManager.billingManager
    val reportPackage by billingManager?.compatibilityReportPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result
    val isProcessing = purchaseResult is PurchaseResult.InProgress &&
        purchaseState.surface == AnalyticsManager.PaywallSurface.CompatibilityReport

    var selectedStock by remember { mutableStateOf(if (isDarkTheme) PosterStock.Midnight else PosterStock.Ivory) }
    var isDownloading by remember { mutableStateOf(false) }
    var showCelebration by remember { mutableStateOf(false) }
    var awaitingPurchaseDelivery by rememberSaveable { mutableStateOf(false) }

    // The user's profile, fresh on display. The partner comes ONLY from the compatibility
    // tool (CompatibilityReportSubject), never from "Your person": the founder keeps the
    // report and "your person" completely separate.
    val paywallVisible by SubscriptionManager.showCompatibilityPaywall
    val userProfile = remember(paywallVisible) { UserManager.loadProfile(context) }
    val partnerProfile by CompatibilityReportSubject.current
    val hasPartner = partnerProfile != null

    val actualUserName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "You"
    val actualPartnerName = partnerProfile?.name?.takeIf { it.isNotBlank() } ?: "Partner"

    val userDay = userProfile?.birthDay?.takeIf { it in 1..31 } ?: 0
    val userMonth = userProfile?.birthMonth?.takeIf { it in 1..12 } ?: 0
    val userYear = userProfile?.birthYear?.trim()?.toIntOrNull() ?: 0
    val partnerDay = partnerProfile?.day?.takeIf { it in 1..31 } ?: 0
    val partnerMonth = partnerProfile?.month?.takeIf { it in 1..12 } ?: 0
    val partnerYear = partnerProfile?.year?.takeIf { it > 0 } ?: 0

    val userHasBirthDate = userDay > 0 && userMonth > 0 && userYear > 0
    val partnerHasBirthDate = partnerDay > 0 && partnerMonth > 0 && partnerYear > 0
    val hasBothBirthDates = userHasBirthDate && partnerHasBirthDate

    // ── Both charts and the report's facts (Western zodiac, calculated on the phone) ──
    val chartState by produceState<CompatChartState>(
        initialValue = CompatChartState.Loading,
        userProfile, partnerProfile,
    ) {
        val up = userProfile
        val pp = partnerProfile
        if (!hasBothBirthDates || up == null || pp == null) {
            value = CompatChartState.MissingDates
            return@produceState
        }
        // castProfile looks the birth place up over the network. Bounded, so a slow lookup
        // can never leave the page on an endless spinner; the date-only chart is the fallback.
        val userChart = runCatching {
            kotlinx.coroutines.withTimeoutOrNull(12_000) { WesternCharts.castProfile(up) }
                ?: WesternCharts.castDate(up.name.trim(), LocalDate.of(userYear, userMonth, userDay))
        }.getOrNull()
        val partnerDate = runCatching { LocalDate.of(partnerYear, partnerMonth, partnerDay) }.getOrNull()
        if (userChart == null || partnerDate == null) {
            value = CompatChartState.MissingDates
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            runCatching {
                // Their birth time and place, when given in the tool, give their exact Moon.
                val partnerChart = kotlinx.coroutines.withTimeoutOrNull(12_000) {
                    WesternCharts.castAt(pp.name.trim(), partnerDate, pp.birthTime, pp.birthPlace)
                } ?: WesternCharts.castDate(pp.name.trim(), partnerDate)
                val facts = CompatibilityPrintRenderer.facts(userChart, partnerChart)
                CompatChartState.Ready(facts, facts.toJson(), compatCoupleKey(facts))
            }.getOrNull() ?: CompatChartState.Failed
        }
    }
    val ready = chartState as? CompatChartState.Ready

    // ── Unlock: the server's word, remembered per couple for offline ──
    var coupleUnlocked by remember { mutableStateOf(false) }
    var prose by remember { mutableStateOf<CompatProse?>(null) }
    var writing by remember { mutableStateOf(CompatWriting.Idle) }
    var writingAttempt by remember { mutableIntStateOf(0) }
    var lastFetchAttempt by remember { mutableIntStateOf(-1) }

    LaunchedEffect(ready) {
        val r = ready ?: return@LaunchedEffect
        val session = reportSession ?: return@LaunchedEffect
        val scopedKey = "${session.owner}:${r.coupleKey}"
        coupleUnlocked = isCoupleUnlockedLocally(context, scopedKey)
        val onServer = withContext(Dispatchers.IO) {
            ReportWriting.isUnlockedOnServer(ReportWriting.Kind.COMPATIBILITY, r.factsJson, session)
        }
        if (!session.isCurrent()) return@LaunchedEffect
        if (onServer == true) {
            coupleUnlocked = true
            rememberCoupleUnlock(context, scopedKey, true)
        } else if (onServer == false && prose == null) {
            coupleUnlocked = false
            rememberCoupleUnlock(context, scopedKey, false)
        }
    }

    LaunchedEffect(coupleUnlocked) {
        AnalyticsManager.logScreenView(
            if (coupleUnlocked) "Studio_CompatibilityReportUnlocked" else "Paywall_CompatibilityUpsell",
            "CompatibilityReportStudio",
        )
    }

    /** Ask the server for the writing; [reconcile] adds one receipt sync and retry on 402. */
    suspend fun fetchWriting(r: CompatChartState.Ready, reconcile: Boolean): ReportWriting.Result {
        val session = reportSession?.takeIf { it.isCurrent() } ?: return ReportWriting.Result.Unavailable
        var result = withContext(Dispatchers.IO) {
            ReportWriting.fetch(context, ReportWriting.Kind.COMPATIBILITY, r.factsJson, session)
        }
        if (result is ReportWriting.Result.NotEntitled && reconcile && session.isCurrent()) {
            BackendApiClient.refreshAccountState(reconcilePurchases = true, expectedAccount = BillingAccount(session.owner, epoch))
            delay(3_000)
            result = withContext(Dispatchers.IO) {
                ReportWriting.fetch(context, ReportWriting.Kind.COMPATIBILITY, r.factsJson, session)
            }
        }
        return result
    }

    /** Apply a writing result; true when the couple is (now) unlocked. */
    suspend fun applyWriting(r: CompatChartState.Ready, result: ReportWriting.Result): Boolean {
        val session = reportSession?.takeIf { it.isCurrent() } ?: return false
        val scopedKey = "${session.owner}:${r.coupleKey}"
        return when (result) {
            is ReportWriting.Result.Written -> {
                val json = result.prose
                val parsed = withContext(Dispatchers.Default) {
                    runCatching { ReportWriting.parseCompatibility(json) }.getOrNull()
                }
                if (!session.isCurrent()) return false
                prose = parsed
                coupleUnlocked = true
                rememberCoupleUnlock(context, scopedKey, true)
                writing = if (parsed != null) CompatWriting.Idle else CompatWriting.Failed
                true
            }
            is ReportWriting.Result.NotEntitled -> {
                writing = CompatWriting.Idle
                false
            }
            is ReportWriting.Result.Unavailable -> {
                writing = CompatWriting.Failed
                // The allowance may already be spent and the couple unlocked on the server even
                // though the writing failed; the template report is then theirs to read.
                val onServer = withContext(Dispatchers.IO) {
                    ReportWriting.isUnlockedOnServer(ReportWriting.Kind.COMPATIBILITY, r.factsJson, session)
                }
                if (!session.isCurrent()) return false
                if (onServer == true) {
                    coupleUnlocked = true
                    rememberCoupleUnlock(context, scopedKey, true)
                }
                coupleUnlocked
            }
        }
    }

    /** Open the report on the server (spends one allowance, once) and celebrate on success. */
    fun unlockOnServer(afterPurchase: Boolean) {
        val r = ready ?: return
        val session = reportSession?.takeIf { it.isCurrent() } ?: return
        if (writing == CompatWriting.Writing) return
        writing = CompatWriting.Writing
        lastFetchAttempt = writingAttempt
        coroutineScope.launch {
            if (afterPurchase) {
                BackendApiClient.refreshAccountState(
                    reconcilePurchases = true, expectedAccount = BillingAccount(session.owner, epoch),
                )
            }
            val result = fetchWriting(r, reconcile = afterPurchase)
            val unlocked = applyWriting(r, result)
            if (!session.isCurrent()) return@launch
            if (unlocked) {
                awaitingPurchaseDelivery = false
                if (afterPurchase) billingManager?.consumePurchaseResult()
                haptic.play(HapticFeedbackType.Success)
                showCelebration = true
            } else if (result is ReportWriting.Result.NotEntitled) {
                Toast.makeText(
                    context,
                    if (afterPurchase) "Your purchase is still being confirmed. Open the report again in a moment."
                    else "No reports left on this account.",
                    Toast.LENGTH_LONG,
                ).show()
            } else {
                Toast.makeText(context, "Couldn't open the report right now. Please try again.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Already unlocked (earlier purchase, another device): fetch the writing, which is free.
    LaunchedEffect(coupleUnlocked, ready, writingAttempt) {
        val r = ready ?: return@LaunchedEffect
        if (!coupleUnlocked || prose != null || writing == CompatWriting.Writing) return@LaunchedEffect
        if (lastFetchAttempt == writingAttempt) return@LaunchedEffect
        lastFetchAttempt = writingAttempt
        writing = CompatWriting.Writing
        applyWriting(r, fetchWriting(r, reconcile = false))
    }

    // A purchase made from this paywall: sync the receipt, then open the report on the server,
    // which spends the allowance the purchase granted. The purchase state is shared across
    // surfaces, so only this surface's result counts.
    LaunchedEffect(purchaseResult, purchaseState.surface, ready) {
        if (purchaseState.surface != AnalyticsManager.PaywallSurface.CompatibilityReport) return@LaunchedEffect
        when (purchaseResult) {
            is PurchaseResult.Success -> {
                // A receipt can arrive before chart calculation finishes. Keep it until
                // there is an actual couple to unlock, and until delivery succeeds.
                if (ready == null) return@LaunchedEffect
                awaitingPurchaseDelivery = true
                unlockOnServer(afterPurchase = true)
            }
            is PurchaseResult.Error -> {
                Toast.makeText(context, purchaseResult.message, Toast.LENGTH_LONG).show()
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

    // ── The document: facts plus writing when there is some, otherwise the template ──
    val currentProse = prose
    var docFailed by remember { mutableStateOf(false) }
    var docAttempt by remember { mutableIntStateOf(0) }
    val doc by produceState<ReportDocument?>(initialValue = null, ready, currentProse, docAttempt) {
        val r = ready
        val personalized = if (r != null && currentProse != null) withContext(Dispatchers.Default) {
            runCatching { CompatibilityPrintRenderer.document(r.facts, currentProse) }
                .onFailure { android.util.Log.e("CompatReport", "Document build failed", it) }
                .getOrNull()
        } else null
        if (personalized != null && r != null && reportSession != null) {
            withContext(Dispatchers.IO) {
                val id = ReportWriting.keyFor(ReportWriting.Kind.COMPATIBILITY, r.factsJson)
                ReportArchive.save(context, reportSession, id, personalized, CompatReportBuilder.availableData())
            }
        }
        value = personalized ?: r?.let {
            withContext(Dispatchers.Default) {
                runCatching { CompatibilityPrintRenderer.document(it.facts, null) }.getOrNull()
            }
        }
        docFailed = r != null && value == null
    }
    val docVersion = remember(doc) { doc?.let { System.identityHashCode(it) } ?: 0 }

    val totalPages by produceState(initialValue = 1, doc, selectedStock) {
        val d = doc ?: return@produceState
        value = withContext(Dispatchers.Default) {
            runCatching { CompatibilityPrintRenderer.pageCount(d, selectedStock) }.getOrDefault(1)
        }.coerceAtLeast(1)
    }
    val pagesShown = if (doc == null) 1 else totalPages

    val pagerState = rememberPagerState(pageCount = { pagesShown })

    // Rendered pages, per (page, stock, document version). Bounded in bytes: a page is ~2.7 MB.
    val previewCache = remember {
        // An eighth of this device's heap, capped at 40 MB: a fixed 40 MB was a third of the
        // heap on a 2 GB phone and enough, with the rest of the screen, to run out of memory.
        object : android.util.LruCache<String, Bitmap>(
            (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(40L * 1024 * 1024).toInt()
        ) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
        }
    }

    val shareTitle = "$actualUserName & $actualPartnerName compatibility report"

    // Where the last download landed, so the button can open it. A different paper or a newly
    // written report is a different file, so either clears it.
    var savedUri by remember { mutableStateOf<android.net.Uri?>(null) }
    LaunchedEffect(docVersion, selectedStock) { savedUri = null }

    fun shareFile(file: java.io.File) {
        if (!DownloadSaver.share(context = context, file = file, title = shareTitle)) {
            Toast.makeText(context, "Couldn't open the share sheet for the PDF. Please try again.", Toast.LENGTH_LONG).show()
        }
    }

    fun canExport() = reportSession?.isCurrent?.invoke() == true && coupleUnlocked

    fun saveOrShare(share: Boolean) {
        val d = doc
        if (d == null) {
            Toast.makeText(context, "The report is still being prepared. One moment.", Toast.LENGTH_SHORT).show()
            return
        }
        if (isDownloading || !canExport()) return
        val stock = selectedStock
        isDownloading = true
        coroutineScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    CompatibilityPrintRenderer.exportPdf(context, d, stock)?.let {
                        if (canExport()) it else {
                            it.delete()
                            null
                        }
                    }
                }
                if (!canExport()) {
                    file?.delete()
                    return@launch
                }
                if (file == null) {
                    Toast.makeText(context, "Couldn't prepare the PDF. Please try again.", Toast.LENGTH_LONG).show()
                    return@launch
                }
                if (share) {
                    shareFile(file)
                    return@launch
                }
                val res = withContext(Dispatchers.IO) {
                    DownloadSaver.saveToDownloads(context, file, d.fileTitle, allowPublish = ::canExport)
                }
                if (!canExport()) {
                    file.delete()
                    return@launch
                }
                when (res) {
                    is SaveResult.Saved -> {
                        haptic.play(HapticFeedbackType.Success)
                        savedUri = res.uri
                        Toast.makeText(context, "Saved to Downloads: ${res.displayName}", Toast.LENGTH_LONG).show()
                        if (!DownloadSaver.open(context, res.uri)) {
                            Toast.makeText(context, "Saved. No app on this phone can open a PDF.", Toast.LENGTH_LONG).show()
                        }
                    }
                    is SaveResult.NeedsShareFallback -> shareFile(res.file)
                    is SaveResult.Failed -> {
                        haptic.play(HapticFeedbackType.Error)
                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                    }
                }
            } finally {
                isDownloading = false
            }
        }
    }

    // Below Android 10 the public Downloads folder needs this grant; without asking, the
    // download could never land there. Declining still works: the file goes to the share sheet.
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { saveOrShare(share = false) }

    fun download() {
        if (!canExport()) return
        val uri = savedUri
        if (uri != null) {
            if (DownloadSaver.open(context, uri)) return
            savedUri = null
        }
        if (DownloadSaver.needsLegacyStoragePermission(context)) {
            storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            saveOrShare(share = false)
        }
    }

    var showTextReader by remember { mutableStateOf(false) }
    if (showTextReader) {
        doc?.let { document ->
            ReportChapterReader(document, unlocked = coupleUnlocked, onClose = { showTextReader = false })
        }
    }

    // The reader's own constellation, engraved and quiet behind the pages.
    val skyPlate = remember(userProfile) {
        userProfile?.zodiacSign?.name?.let { SkyPlate.forSign(it) } ?: SkyPlate.CASSIOPEIA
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
                .navigationBarsPadding()
        ) {
            // ── Top bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "FOR THE TWO OF YOU",
                        style = OrbitaraEyebrow,
                        color = tc.gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (hasPartner) "$actualUserName & $actualPartnerName" else "Compatibility report",
                        style = MaterialTheme.typography.serifDisplayMedium.copy(
                            fontSize = 21.sp,
                            lineHeight = 25.sp
                        ),
                        color = tc.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Both Sun signs, calculated from the two birth dates.
                    val signsLine = ready?.facts?.let { f -> "${f.user.sun.sign} and ${f.partner.sun.sign}" }
                    if (signsLine != null) {
                        Text(
                            text = signsLine,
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
                        .clip(RoundedCornerShape(20.dp))
                        .border(0.8.dp, tc.hairline, RoundedCornerShape(20.dp))
                        .padding(2.5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(PosterStock.Ivory to "Light", PosterStock.Midnight to "Dark").forEach { (stock, label) ->
                        val selected = selectedStock == stock
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) tc.primaryFill else Color.Transparent)
                                .clickable {
                                    if (!selected) {
                                        haptic.play(HapticFeedbackType.Selection)
                                        selectedStock = stock
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = if (selected) tc.primaryInk else tc.inkSecondary
                                )
                            )
                        }
                    }
                }
            }

            if (!hasPartner) {
                // Nothing to build without a partner, and nothing is guessed or borrowed from
                // "Your person". Send the reader to the tool where the partner is entered.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Who is this report for?",
                        style = MaterialTheme.typography.serifDisplayMedium.copy(fontSize = 24.sp, lineHeight = 30.sp),
                        color = tc.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Add their name and birth date in Compatibility. " +
                            "We'll read your two charts together, then bring you back here.",
                        style = TodayBody,
                        color = tc.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(tc.primaryFill)
                            .iosPressable {
                                haptic.play(HapticFeedbackType.Medium)
                                CompatibilityReportSubject.openToolRequested.value = true
                                DeepLinkRouter.pendingTab.value = DeepLinkTab.Explore
                                onDismiss()
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Open compatibility",
                            style = TodayBody.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                            color = tc.primaryInk
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    TodaySecondaryPill(
                        text = "Not now",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else if (chartState == CompatChartState.MissingDates || chartState == CompatChartState.Failed) {
                // Say plainly what is missing; offer no purchase for a report we cannot build.
                val missingLine = when {
                    chartState == CompatChartState.Failed -> "This report couldn't be worked out."
                    !userHasBirthDate && !partnerHasBirthDate -> "Both birth dates are missing."
                    !userHasBirthDate -> "Your birth date is missing."
                    else -> "$actualPartnerName's birth date is missing."
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = missingLine,
                        style = MaterialTheme.typography.serifDisplayMedium.copy(fontSize = 21.sp, lineHeight = 27.sp),
                        color = tc.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (chartState == CompatChartState.Failed) {
                            "The two charts didn't finish calculating. Close this page and open it again."
                        } else {
                            "This report is worked out from both birth dates. Add the missing one, then open the report again."
                        },
                        style = TodayBody,
                        color = tc.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    TodaySecondaryPill(
                        text = "Close",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                // ── Swipeable page carousel ──
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 32.dp),
                    pageSpacing = 14.dp
                ) { pageIdx ->
                    val pageNum = pageIdx + 1
                    val isPageLocked = !coupleUnlocked && pageNum > CompatReportBuilder.FREE_PAGES
                    val pageDoc = doc
                    val cacheKey = "${pageNum}_${selectedStock.name}_$docVersion"

                    var previewBitmap by remember(cacheKey) { mutableStateOf<Bitmap?>(previewCache.get(cacheKey)) }
                    var previewFailed by remember(cacheKey) { mutableStateOf(false) }
                    var previewAttempt by remember(cacheKey) { mutableIntStateOf(0) }
                    LaunchedEffect(cacheKey, pageDoc, previewAttempt) {
                        if (previewBitmap != null || pageDoc == null) return@LaunchedEffect
                        val stock = selectedStock
                        val rendered = withContext(Dispatchers.Default) {
                            runCatching {
                                CompatibilityPrintRenderer.renderPreview(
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
                        } else {
                            previewFailed = true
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
                            } else if (previewFailed || (pageDoc == null && docFailed)) {
                                // Said plainly rather than left spinning: the PDF itself may
                                // still save, and the reader can try again.
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = if (pageDoc == null) "This report couldn't be put together" else "This page couldn't be drawn",
                                        style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(selectedStock.ink),
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = "Try again",
                                        style = TodayCaption.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(selectedStock.accent),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                haptic.play(HapticFeedbackType.Light)
                                                if (pageDoc == null) docAttempt++ else {
                                                    previewCache.remove(cacheKey)
                                                    previewFailed = false
                                                    previewBitmap = null
                                                    previewAttempt++
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    com.orbitara.astrology.ui.components.ActivityIndicator(color = tc.gold, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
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
                                                imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Lock,
                                                contentDescription = null,
                                                tint = tc.gold,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "The rest is about the two of you",
                                            style = TodayBody.copy(fontWeight = FontWeight.SemiBold),
                                            color = tc.ink,
                                            textAlign = TextAlign.Center
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Page $pageNum of $pagesShown",
                                            style = TodayCaption,
                                            color = tc.inkSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            if (!coupleUnlocked && !isPageLocked && pageDoc != null) {
                                ReportFreePageTag(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(10.dp)
                                )
                            }

                            if (pageDoc != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(10.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(OrbitaraTheme.colors.canvas.copy(alpha = 0.88f))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "$pageNum / $pagesShown",
                                        style = TodayCaption.copy(fontSize = 12.sp),
                                        color = tc.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // ── Carousel progress track ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (doc != null) {
                        TextButton(onClick = { showTextReader = true }) {
                            Text("Read as text", color = tc.gold)
                        }
                    }
                    Text(
                        text = "Page ${pagerState.currentPage + 1} of $pagesShown",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = tc.inkSecondary,
                            letterSpacing = 0.4.sp,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp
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
                        .padding(horizontal = 24.dp)
                        .padding(top = 14.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!coupleUnlocked) {
                        // Only what the buyer needs: the size of the report, then the button.
                        if (doc != null && totalPages > 1) {
                            Text(
                                text = "$totalPages-page PDF · the first ${CompatReportBuilder.FREE_PAGES} pages are free to read",
                                style = TodayCaption.copy(fontSize = 12.sp),
                                color = tc.inkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        com.orbitara.astrology.ui.components.ReaderVoiceLine(
                            com.orbitara.astrology.data.ReviewTopic.LOVE, Modifier.padding(top = 12.dp),
                        )
                        com.orbitara.astrology.ui.components.EarlyReaderRating(centered = true, modifier = Modifier.padding(top = 10.dp))

                        Spacer(modifier = Modifier.height(12.dp))

                        val canUseAllowance = SubscriptionManager.canOpenCompatibilityReport
                        val busy = isProcessing || writing == CompatWriting.Writing
                        val unlockLabel = when {
                            writing == CompatWriting.Writing -> "Opening your report…"
                            awaitingPurchaseDelivery -> "Check my purchase"
                            canUseAllowance -> "Open report (included)"
                            else -> "Buy report"
                        }

                        if (reportSession == null) {
                            Text(
                                "Log in from Profile to open and keep the full report.",
                                style = TodayCaption,
                                color = tc.inkSecondary,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            StorePurchaseButton(
                                available = awaitingPurchaseDelivery || canUseAllowance || reportPackage != null,
                                text = unlockLabel,
                                loading = isProcessing,
                                onClick = {
                                    if (busy) return@StorePurchaseButton
                                    if (ready == null) {
                                        Toast.makeText(context, "Your charts are still being prepared. One moment.", Toast.LENGTH_SHORT).show()
                                        return@StorePurchaseButton
                                    }
                                    haptic.play(HapticFeedbackType.Medium)
                                    if (awaitingPurchaseDelivery) {
                                        unlockOnServer(afterPurchase = true)
                                    } else if (canUseAllowance) {
                                        // The server spends the allowance, once, for this couple.
                                        unlockOnServer(afterPurchase = false)
                                    } else {
                                        billingManager?.purchaseCompatibilityReport()
                                    }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val remaining = SubscriptionManager.compatibilityReportsRemaining
                        if (awaitingPurchaseDelivery || canUseAllowance) Text(
                            text = if (awaitingPurchaseDelivery) {
                                "Your purchase is being confirmed. Check again to open your report; this does not buy another one."
                            } else {
                                "You have $remaining report${if (remaining == 1) "" else "s"} included. Opening this one uses one."
                            },
                            style = TodayCaption.copy(fontSize = 12.sp),
                            color = tc.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )


                    } else {
                        when (writing) {
                            CompatWriting.Writing -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    com.orbitara.astrology.ui.components.ActivityIndicator(color = tc.gold, strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Writing your report… this takes about a minute",
                                        style = TodayCaption,
                                        color = tc.inkSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                            CompatWriting.Failed -> {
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
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            CompatWriting.Idle -> Unit
                        }

                        // Hold the PDF while the writing is on its way, so nobody saves the
                        // template copy thinking it is the finished report.
                        val canSave = doc != null && writing != CompatWriting.Writing
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    download()
                                },
                                enabled = canSave,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = tc.primaryFill,
                                    contentColor = tc.primaryInk,
                                    disabledContainerColor = tc.primaryFill.copy(alpha = 0.4f),
                                    disabledContentColor = tc.primaryInk.copy(alpha = 0.7f)
                                ),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                if (isDownloading) {
                                    com.orbitara.astrology.ui.components.ActivityIndicator(color = tc.primaryInk, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Download, contentDescription = null, tint = tc.primaryInk, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (savedUri != null) "Open PDF" else "Download PDF", color = tc.primaryInk, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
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
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(24.dp),
                                border = BorderStroke(0.8.dp, tc.hairline)
                            ) {
                                Icon(imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Share, contentDescription = null, tint = tc.ink, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share", color = tc.ink, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                            }
                        }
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
            // The shared purchase confirmation; its one action opens the report at page 1.
            PremiumUnlockSuccess(
                product = UnlockedProduct.CompatibilityReport,
                onPrimaryAction = {
                    showCelebration = false
                    coroutineScope.launch { pagerState.scrollToPage(0) }
                },
                onDismiss = { showCelebration = false },
            )
        }
    }
}

/** How two placements relate, in a few plain words. */
private fun compatAspectPhrase(aspect: String): String = when (aspect.lowercase()) {
    "conjunct" -> "sit together"
    "sextile" -> "form a sextile"
    "square" -> "form a square"
    "trine" -> "form a trine"
    "opposite" -> "sit opposite each other"
    else -> "are in contact"
}

private fun monthName(month: Int): String {
    val months = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )
    return months.getOrNull(month - 1) ?: "January"
}
