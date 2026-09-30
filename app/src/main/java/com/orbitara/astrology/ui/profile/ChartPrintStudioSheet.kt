package com.orbitara.astrology.ui.profile

import android.Manifest
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.data.birthDateOrNull
import com.orbitara.astrology.data.westernView
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.ChartPrintRenderer
import com.orbitara.astrology.utils.DownloadSaver
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.PosterSize
import com.orbitara.astrology.utils.PosterSpec
import com.orbitara.astrology.utils.PosterStock
import com.orbitara.astrology.utils.SaveResult
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Where the download has got to.
 *
 * Rendering a full poster takes a beat on a slow device, and saving can fail in a way the
 * user can still recover from, so the button has to be able to say all three things
 * instead of just changing nothing when tapped.
 */
private sealed interface DownloadState {
    data object Idle : DownloadState
    data object Working : DownloadState

    /**
     * The file is in the public Downloads folder.
     *
     * Carries [file] as well as [uri] because the two are for different things and both are
     * offered: the uri opens the PDF in a viewer, the file backs the share sheet. Previously only
     * the fallback branch kept a file, so a *successful* download could be opened but not shared —
     * the one action people actually want with a chart they just bought.
     */
    data class Saved(val uri: Uri, val displayName: String, val file: File?) : DownloadState

    /** Downloads was not writable. The same file, routed through the share sheet instead. */
    data class ShareInstead(val file: File) : DownloadState

    /**
     * Generation or saving failed.
     *
     * Retryable, which it previously was not: the state existed, the message was shown, and the
     * only way to try again was to change the paper stock (which resets to Idle as a side effect)
     * or close the sheet. A failure with no way forward on a paid artefact is where a refund
     * request starts.
     */
    data class Failed(val message: String) : DownloadState
}

/**
 * The chart studio: preview the poster, pick the paper look and page size, then download
 * it as a print-ready PDF.
 *
 * There is no physical print to ship. The file itself is the product: vector PDF at true
 * page dimensions, so the buyer can print it at any size at any shop, or keep it. The
 * preview is rendered by the same function that writes the PDF, so the sheet is an
 * accurate proof rather than an approximation of one.
 */
@Composable
fun ChartPrintStudioSheet(
    userProfile: UserProfile,
    chart: NatalChartData,
    chartStyle: String,
    latitude: Double?,
    longitude: Double?,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()

    var size by remember { mutableStateOf(PosterSize.Medium) }
    var stock by remember { mutableStateOf(PosterStock.Ivory) }
    var download by remember { mutableStateOf<DownloadState>(DownloadState.Idle) }
    var workingLabel by remember { mutableStateOf("Preparing your PDF…") }

    val hasAccess = SubscriptionManager.hasNatalChartAccess
    val chartPackage by SubscriptionManager.billingManager?.natalChartPackage
        ?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val unlockCta = PricingFormatter.ctaWithPrice("Unlock my chart PDF", chartPackage)

    // A missing or partial birth date blocks the download. Everywhere else in the app an
    // unresolved birth detail quietly falls back to a default; on a file someone pays for
    // and may frame, a wrong ascendant is a refund, so the sale waits for real data.
    val birthDate = remember(userProfile) { ChartPrintRenderer.formatBirthDate(userProfile) }
    val canOrder = birthDate != null

    // An unknown birth time does not block the sale — the Sun, Moon and every other
    // placement on the sheet are exact regardless, because the planets do not move far
    // in twelve hours. The ascendant does: it crosses all twelve signs in a day, so a
    // noon cast is right for roughly two hours out of twenty-four. The buyer is told
    // before paying, and the poster itself carries the same note, so nobody frames an
    // approximate rising sign believing it exact.
    val hasExactBirthTime = remember(userProfile) { !userProfile.hasUnknownBirthTime() }

    val spec = remember(
        userProfile, chart, chartStyle, size, stock, birthDate, latitude, longitude,
        hasExactBirthTime,
    ) {
        PosterSpec(
            name = userProfile.name,
            chart = chart,
            style = chartStyle,
            size = size,
            stock = stock,
            birthDate = birthDate.orEmpty(),
            birthTime = ChartPrintRenderer.formatBirthTime(userProfile),
            birthPlace = userProfile.birthPlace,
            latitude = latitude,
            longitude = longitude,
            hasExactBirthTime = hasExactBirthTime,
            birthLocalDate = userProfile.birthDateOrNull(),
        )
    }

    // Changing paper or size makes the previous download stale — leaving "Saved to
    // Downloads" under a poster that no longer matches it would be a lie.
    LaunchedEffect(size, stock) { download = DownloadState.Idle }

    /**
     * Close the studio, then raise the unlock paywall.
     *
     * The order is the entire fix for two separate bugs that were the same bug.
     *
     * This sheet is a Compose [Dialog], which means its own platform window. The unlock paywall
     * is composed inside `MainScreen` by `PremiumOverlayDialogs` at `zIndex(101f)` — and z-index
     * only orders siblings *within one composition*. It cannot lift a composable above a
     * different window. So setting the flag while this dialog was still up mounted the paywall
     * behind an opaque full-screen window:
     *
     *  - "Unlock my chart PDF" looked completely dead. Nothing appeared, because the thing that
     *    appeared was underneath.
     *  - The flag stayed `true`, so the paywall was still mounted when the user later dismissed
     *    the studio — surfacing the Pro page seemingly out of nowhere on a back press. That is
     *    the "Pro page pops up every time I go back" complaint, and it was never a back handler
     *    at all.
     *
     * Dismissing first puts the paywall in the only window that can show it.
     */
    val openChartUnlock: () -> Unit = {
        onDismissRequest()
        SubscriptionManager.showNatalChartUnlock.value = true
    }

    // Shared by the download button and by the storage-permission callback, so a user who
    // has just granted access does not have to find and tap Download a second time.
    val startDownload: () -> Unit = {
        // Entitlement re-checked here, not only at the button.
        //
        // The footer already branches on `hasAccess`, so this is a second lock rather than the
        // only one — but it is the lock on the path that actually writes the file. The storage
        // permission callback also calls this function, and it fires whenever the system dialog
        // is answered, including on a recomposition where the button's branch was evaluated
        // against an entitlement that has since been revoked. Guarding the operation rather than
        // the affordance is the difference between a UI that hides a paid artefact and a code
        // path that cannot produce one.
        //
        // Note this remains a client-side check: there is no server PDF endpoint, the render is
        // entirely local, and `SubscriptionManager.hasNatalChartAccess` mirrors a RevenueCat
        // entitlement into encrypted local storage. That mirror is reconciled against the receipt
        // on every launch, purchase and restore, which is the strongest guarantee available
        // without moving generation server-side.
        if (!SubscriptionManager.hasNatalChartAccess) {
            openChartUnlock()
        } else if (download !is DownloadState.Working) {
            download = DownloadState.Working
            scope.launch {
                // The written reading: facts from this chart, the reader's own prose from
                // /report-writing (written once, then kept on the device), and Orbitara's own
                // placement library when the network is not there. It never blocks the poster.
                workingLabel = "Writing your reading…"
                val reading = withContext(Dispatchers.IO) {
                    runCatching {
                        val facts = com.orbitara.astrology.data.reports.NatalFactsBuilder.build(
                            userProfile,
                            chart.westernView(userProfile.birthDateOrNull()),
                        )
                            ?: return@runCatching null
                        val written = com.orbitara.astrology.data.reports.ReportWriting.fetch(
                            context,
                            com.orbitara.astrology.data.reports.ReportWriting.Kind.NATAL,
                            facts.toJson(userProfile),
                        )
                        val prose = (written as? com.orbitara.astrology.data.reports.ReportWriting.Result.Written)
                            ?.let { com.orbitara.astrology.data.reports.NatalProseParser.parse(it.prose) }
                        ChartPrintRenderer.NatalReading(
                            document = com.orbitara.astrology.data.reports.NatalReportBuilder.build(
                                facts, prose, birthDate.orEmpty(),
                            ),
                            availableData = com.orbitara.astrology.data.reports.NatalReportBuilder.availableData(facts),
                        )
                    }.getOrNull()
                }
                workingLabel = "Preparing your PDF…"
                // Rendering a 1296x1728pt page and copying it into Downloads are both
                // blocking; neither belongs on the frame pipeline.
                val outcome = withContext(Dispatchers.IO) {
                    ChartPrintRenderer.downloadPdfKeepingFile(context, spec, reading)
                }
                download = when (val result = outcome.result) {
                    is SaveResult.Saved ->
                        // The staged file travels with the success state so Share works on the
                        // happy path, not only when Downloads was unwritable.
                        DownloadState.Saved(result.uri, result.displayName, outcome.stagedFile)
                    is SaveResult.NeedsShareFallback ->
                        DownloadState.ShareInstead(result.file)
                    is SaveResult.Failed ->
                        DownloadState.Failed(result.message)
                }
                haptic.play(
                    if (outcome.result is SaveResult.Failed) HapticFeedbackType.Error
                    else HapticFeedbackType.Success
                )
            }
        }
    }

    // Below API 29 the public Downloads folder sits outside this process's storage view
    // until the user grants this, and the manifest declaration alone confers nothing — so
    // without the ask, "Download" could never once put a file in Downloads on Android 7-9.
    // The download runs either way once the dialog is answered: declining is not a dead
    // end, it routes the same file through the share sheet instead.
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { startDownload() }

    // Rendered off the main thread and held in state: recomposition never repeats the
    // draw, and switching stock or size never lands work on the frame pipeline.
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(spec) {
        preview = withContext(Dispatchers.Default) {
            runCatching { ChartPrintRenderer.renderPreview(spec, 720) }.getOrNull()
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(DeepSpace),
        ) {
            Column(
            modifier = Modifier
                .fillMaxSize()
                .background(DeepSpace),
        ) {
            StudioHeader(onClose = {
                haptic.play(HapticFeedbackType.Light)
                onDismissRequest()
            })

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CosmicSpacing.Large.dp),
            ) {
                PosterPreview(preview = preview, aspect = size.aspect)

                Spacer(modifier = Modifier.height(CosmicSpacing.XLarge.dp))

                StudioSectionLabel("PAPER")
                Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(CosmicSpacing.Small.dp)) {
                    PosterStock.entries.forEach { option ->
                        StudioOption(
                            title = option.label,
                            subtitle = option.blurb,
                            selected = stock == option,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.play(HapticFeedbackType.Selection)
                                stock = option
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(CosmicSpacing.Large.dp))

                StudioSectionLabel("PAGE SIZE")
                Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(CosmicSpacing.Small.dp)) {
                    PosterSize.entries.forEach { option ->
                        StudioOption(
                            title = option.inches,
                            subtitle = option.label,
                            selected = size == option,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.play(HapticFeedbackType.Selection)
                                size = option
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(CosmicSpacing.Large.dp))
                StudioIncludes()

                if (!canOrder) {
                    Spacer(modifier = Modifier.height(CosmicSpacing.Medium.dp))
                    StudioNotice(
                        "Add your full birth date in your profile to download your chart. " +
                            "We only render charts we can calculate exactly."
                    )
                } else if (!hasExactBirthTime) {
                    // Shown before the unlock, not after: someone paying for a framed
                    // keepsake deserves to know which line on it is approximate while
                    // the money is still theirs.
                    Spacer(modifier = Modifier.height(CosmicSpacing.Medium.dp))
                    StudioNotice(
                        "No birth time is recorded, so your chart is cast for noon. " +
                            "Your sun, moon and planetary placements are exact; the " +
                            "rising sign is approximate, and the poster is marked as such."
                    )
                }

                Spacer(modifier = Modifier.height(CosmicSpacing.XLarge.dp))
            }

            StudioFooter(
                hasAccess = hasAccess,
                unlockCta = unlockCta,
                workingLabel = workingLabel,
                canOrder = canOrder,
                download = download,
                onDownload = {
                    if (!hasAccess) {
                        // The chart unlock is what buys this file, and it is permanent: a
                        // buyer can come back and re-download it years later.
                        haptic.play(HapticFeedbackType.Light)
                        openChartUnlock()
                    } else if (download !is DownloadState.Working) {
                        haptic.play(HapticFeedbackType.Medium)
                        if (DownloadSaver.needsLegacyStoragePermission(context)) {
                            storagePermissionLauncher.launch(
                                Manifest.permission.WRITE_EXTERNAL_STORAGE
                            )
                        } else {
                            startDownload()
                        }
                    }
                },
                onOpen = { uri ->
                    haptic.play(HapticFeedbackType.Light)
                    if (!DownloadSaver.open(context, uri)) {
                        download = DownloadState.Failed(
                            "Saved, but no app on this device can open a PDF."
                        )
                    }
                },
                onShare = { file ->
                    haptic.play(HapticFeedbackType.Light)
                    DownloadSaver.share(context, file, title = "Your natal chart")
                },
                onRetry = {
                    haptic.play(HapticFeedbackType.Medium)
                    // Straight back through the same path, including the permission check, so a
                    // failure caused by a declined permission is recoverable without leaving.
                    if (DownloadSaver.needsLegacyStoragePermission(context)) {
                        storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    } else {
                        startDownload()
                    }
                },
            )
        }
    }
    }
}

@Composable
private fun StudioHeader(onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .padding(top = CosmicSpacing.XSmall.dp, bottom = CosmicSpacing.Medium.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = LabelSecondary,
                    modifier = Modifier.size(CosmicIconSize.Medium.dp),
                )
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "CHART STUDIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentGold,
                    letterSpacing = 2.sp,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Your chart, as a PDF",
                    style = MaterialTheme.typography.titleMedium,
                    color = LabelPrimary,
                    fontFamily = OrbitaraSerifFamily,
                )
            }
        }
    }
}

/**
 * The proof.
 *
 * Reserving the aspect ratio before the bitmap arrives keeps the sheet from jumping
 * when the render lands, and keeps it from resizing when the customer switches size.
 */
@Composable
private fun PosterPreview(preview: Bitmap?, aspect: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(CosmicRadius.Small.dp))
            .background(CardBackground)
            .border(1.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Small.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = preview
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Poster preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // A caption, not a bare spinner. The preview is rendered by the same code that writes
            // the PDF, so on a slow device this takes a visible moment — and an unlabelled
            // spinner inside a page-shaped box reads as a failed image load rather than as work.
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(
                    color = AccentGold,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.height(CosmicSpacing.XSmall.dp))
                Text(
                    text = "Setting your chart",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelTertiary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun StudioSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = LabelTertiary,
        letterSpacing = 1.5.sp,
        fontSize = 11.sp,
    )
}

/**
 * One paper or size choice.
 *
 * Selection reads as a border plus a check badge rather than a fill change alone,
 * which is easy to miss against this background.
 */
@Composable
private fun StudioOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(CosmicRadius.Medium.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) AccentGold.copy(alpha = 0.10f) else CardBackground)
            .border(1.dp, if (selected) AccentGold else SeparatorColor, shape)
            .iosPressable(hapticType = HapticFeedbackType.Selection) { onClick() }
            .padding(horizontal = CosmicSpacing.Small.dp, vertical = CosmicSpacing.Small.dp),
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) AccentGold else LabelTertiary,
                maxLines = 1,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(CosmicIconSize.Small.dp),
            )
        }
    }
}

/** What the buyer gets. Concrete specifics, because vagueness reads as a downgrade. */
@Composable
private fun StudioIncludes() {
    val lines = listOf(
        "Your chart as a poster, sharp at any print size",
        "A written reading of every planet: what it means and how it shows up in your real life",
        "Your strengths, growing edges, love, work and money, read from your own chart",
        "Your houses and the conversations between your planets",
        "Yours for life. Download it again any time",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(CardBackgroundSubtle)
            .padding(CosmicSpacing.Medium.dp),
    ) {
        lines.forEachIndexed { index, line ->
            if (index > 0) Spacer(modifier = Modifier.height(CosmicSpacing.XSmall.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(CosmicIconSize.Small.dp),
                )
                Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                )
            }
        }
    }
}

@Composable
private fun StudioNotice(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = AccentOrange,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(AccentOrange.copy(alpha = 0.10f))
            .padding(CosmicSpacing.Small.dp),
    )
}

/**
 * One button, and whatever the last tap produced.
 *
 * Locked and unlocked share the same primary action deliberately: the buyer should see
 * the price on the thing they already configured, not have to find a separate upsell.
 */
@Composable
private fun StudioFooter(
    hasAccess: Boolean,
    unlockCta: String,
    workingLabel: String,
    canOrder: Boolean,
    download: DownloadState,
    onDownload: () -> Unit,
    onOpen: (Uri) -> Unit,
    onShare: (File) -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Follows the theme: a hard-coded night colour made the caption under the button
            // invisible on the light canvas.
            .background(OrbitaraTheme.colors.card)
            .border(
                width = 0.8.dp,
                color = SeparatorColor.copy(alpha = 0.4f),
                shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
            )
            .navigationBarsPadding()
            .padding(horizontal = CosmicSpacing.Large.dp, vertical = CosmicSpacing.Medium.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = download !is DownloadState.Idle,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val state = download) {
                    is DownloadState.Saved -> DownloadReceipt(
                        // "Your chart is saved" first, filename second. The filename is
                        // verification; the sentence is the confirmation, and it is what the
                        // buyer is looking for.
                        message = "Your chart is saved · ${state.displayName}",
                        actionLabel = "Open",
                        tint = SuccessGreen,
                        onAction = { onOpen(state.uri) },
                        // Share alongside Open rather than instead of it. A chart is a thing
                        // people send to someone; the previous version only offered sharing when
                        // the save had failed.
                        secondaryLabel = state.file?.let { "Share" },
                        onSecondaryAction = { state.file?.let(onShare) },
                    )
                    is DownloadState.ShareInstead -> DownloadReceipt(
                        message = "Your PDF is ready. Downloads isn't writable on this device.",
                        actionLabel = "Save it elsewhere",
                        tint = AccentOrange,
                        onAction = { onShare(state.file) },
                    )
                    is DownloadState.Failed -> DownloadReceipt(
                        message = state.message,
                        // Retryable, which it was not. The state existed and the message showed,
                        // but the only routes back were changing the paper stock — which resets
                        // to Idle as a side effect — or closing the sheet. A dead end on a paid
                        // artefact is where a refund request begins.
                        actionLabel = "Try again",
                        tint = AccentOrange,
                        onAction = onRetry,
                    )
                    else -> Spacer(modifier = Modifier.height(0.dp))
                }
                Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
            }
        }

        val working = download is DownloadState.Working
        GoldenButton(
            text = when {
                working -> workingLabel
                !hasAccess -> unlockCta
                download is DownloadState.Saved -> "Download again"
                else -> "Download PDF"
            },
            onClick = onDownload,
            enabled = canOrder && !working,
        )

        Spacer(modifier = Modifier.height(CosmicSpacing.XSmall.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!hasAccess) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = LabelTertiary,
                    modifier = Modifier.size(CosmicIconSize.Small.dp),
                )
                Spacer(modifier = Modifier.width(CosmicSpacing.XXSmall.dp))
            }
            Text(
                text = if (hasAccess) {
                    "Unlocked for life. Download it as often as you like."
                } else {
                    "One-time payment. Yours for life, no subscription."
                },
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The line under the button after a download attempt: what happened, and what to do next. */
@Composable
private fun DownloadReceipt(
    message: String,
    actionLabel: String?,
    tint: androidx.compose.ui.graphics.Color,
    onAction: () -> Unit,
    secondaryLabel: String? = null,
    onSecondaryAction: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(tint.copy(alpha = 0.10f))
            .padding(horizontal = CosmicSpacing.Small.dp, vertical = CosmicSpacing.XSmall.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = tint,
            modifier = Modifier.weight(1f),
        )
        if (secondaryLabel != null) {
            Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
            ReceiptAction(label = secondaryLabel, tint = tint, onClick = onSecondaryAction)
        }
        if (actionLabel != null) {
            Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
            ReceiptAction(label = actionLabel, tint = tint, onClick = onAction)
        }
    }
}

/**
 * One action in the receipt row.
 *
 * A 44dp minimum touch target rather than the 2dp-padded `Text` this replaced. These sit inches
 * from the download button and there are now two of them side by side, so a target roughly 20dp
 * tall was a mis-tap waiting to happen — and one of the neighbours triggers a purchase.
 */
@Composable
private fun ReceiptAction(
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(CosmicRadius.Small.dp))
            .sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .semantics { role = Role.Button }
            .iosPressable(hapticType = HapticFeedbackType.Light) { onClick() }
            .padding(horizontal = CosmicSpacing.XSmall.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = tint,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
