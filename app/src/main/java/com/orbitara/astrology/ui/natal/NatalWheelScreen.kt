package com.orbitara.astrology.ui.natal

import androidx.compose.animation.*
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.IosGroupedCard
import com.orbitara.astrology.ui.components.IosRowDivider
import com.orbitara.astrology.ui.components.CelestialNode
import com.orbitara.astrology.ui.components.cosmicPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import kotlinx.coroutines.launch
import com.orbitara.astrology.ui.components.DataInfoButton
import com.orbitara.astrology.ui.components.DataInfos
import com.orbitara.astrology.ui.components.OrbitaraIcons

@Composable
fun NatalWheelScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskOracle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPolicy.current
    val initialChartResult = remember(userProfile) {
        NatalChartCache.get(userProfile)?.let { NatalChartResult.Success(it) }
    }
    var chartResult by remember(userProfile) { mutableStateOf<NatalChartResult?>(initialChartResult) }
    var focusPlanet by remember { mutableStateOf<PlanetPosition?>(null) }
    var focusKey by remember { mutableIntStateOf(0) }
    var showPrintStudio by remember { mutableStateOf(false) }
    var showNatalReport by remember { mutableStateOf(false) }
    var showShareStudio by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var loadAttempt by remember { mutableIntStateOf(0) }
    var vedic by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val birthDate = remember(userProfile) { userProfile.birthDateOrNull() }
    val birthTimeUnknown = remember(userProfile) { userProfile.hasUnknownBirthTime() }

    LaunchedEffect(userProfile, loadAttempt) {
        if (chartResult !is NatalChartResult.Success) {
            val result = getNatalChart(userProfile)
            if (result is NatalChartResult.Success) {
                chartResult = result
            } else {
                val reference = birthDateReferenceChart(birthDate)
                chartResult = reference?.let { NatalChartResult.Success(it) } ?: result
            }
        }
    }

    val chartData = remember(chartResult, birthDate, birthTimeUnknown) {
        (chartResult as? NatalChartResult.Success)?.chart?.forBirthChart(birthDate, birthTimeUnknown)
    }
    val hasHouses = chartData?.hasReaderHouses() == true

    // After the chart purchase: "See my chart" lands here and opens the PDF studio, whether it
    // was tapped on this screen or on the main screen (which opened this one).
    val studioLink by DeepLinkRouter.openChartStudio
    LaunchedEffect(studioLink, chartData != null) {
        if (studioLink && chartData != null) {
            DeepLinkRouter.openChartStudio.value = false
            vedic = false
            showPrintStudio = true
        }
    }
    val studioRequested = com.orbitara.astrology.ui.premium.PurchaseSuccess.openPrintStudioRequested.value ||
        com.orbitara.astrology.ui.premium.PurchaseSuccess.openNatalChartRequested.value
    LaunchedEffect(studioRequested, chartData != null, SubscriptionManager.hasNatalChartAccess) {
        if (studioRequested && chartData != null && SubscriptionManager.hasNatalChartAccess) {
            com.orbitara.astrology.ui.premium.PurchaseSuccess.openPrintStudioRequested.value = false
            com.orbitara.astrology.ui.premium.PurchaseSuccess.openNatalChartRequested.value = false
            // A purchase made from Share resumes that intent, without opening two studios.
            vedic = false
            if (!showShareStudio) showPrintStudio = true
        }
    }
    LaunchedEffect(chartData != null) {
        if (chartData != null) com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("chart_viewed")
    }
    val westernChart = remember(chartData, birthDate) { chartData?.westernView(birthDate) }
    if (showShareStudio && westernChart != null) com.orbitara.astrology.ui.components.ShareStudio(
        title = "Your sky, your signature", subtitle = "Share the placements confirmed by your birth details.",
        cardType = "natal_chart", caption = "My Western birth chart. Send me yours so we can compare.",
        renderKey = westernChart, onDismiss = { showShareStudio = false }, allowNames = true,
        render = { names -> com.orbitara.astrology.utils.ShareCards.natal(
            context, if (names) userProfile.name else "My birth chart",
            drawChart = { canvas, cx, cy, radius ->
                val layout = com.orbitara.astrology.utils.NatalWheelRenderer.layout(westernChart, cx, cy, radius / 1.08f)
                com.orbitara.astrology.utils.NatalWheelRenderer.draw(canvas, layout,
                    com.orbitara.astrology.utils.NatalWheelRenderer.Colors.dark())
            }, sun = westernChart.sunSign, moon = westernChart.moonSign, rising = westernChart.ascendant,
        ) },
    )
    // The first visit introduces the Sun, Moon and Rising in plain words, then the wheel draws.
    var showBigThree by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showWallpaper by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var openAngle by remember { mutableStateOf<Pair<String, String>?>(null) }
    openAngle?.let { (id, lead) ->
        com.orbitara.astrology.ui.components.ReadableDialog(
            startId = id, onDismiss = { openAngle = null }, lead = lead,
            onAsk = { onAskOracle(it + " Please use my Western tropical chart.") },
        )
    }
    var bigThreeStart by remember { mutableStateOf(SignReadings.Point.SUN) }
    val linkedPoint by DeepLinkRouter.pendingBigThree
    LaunchedEffect(linkedPoint, westernChart != null) {
        val chart = westernChart ?: return@LaunchedEffect
        val key = linkedPoint ?: return@LaunchedEffect
        val point = SignReadings.Point.entries.firstOrNull { it.name.equals(key, true) }
        DeepLinkRouter.pendingBigThree.value = null
        if (point == null || (point == SignReadings.Point.MOON && chart.moonSign.isBlank()) ||
            (point == SignReadings.Point.RISING && chart.ascendant.isBlank())
        ) return@LaunchedEffect
        bigThreeStart = point
        vedic = false
        showBigThree = true
    }
    LaunchedEffect(westernChart != null) {
        if (westernChart != null && !studioLink && linkedPoint == null && !vedic && !BigThreeIntroSeen.get(context)) {
            showBigThree = true
        }
    }
    val risingSign = westernChart?.ascendant?.takeIf { !userProfile.hasUnknownBirthTime() && it.isNotBlank() }
    // "Read more about you": the big three as a free long read, ending on the rest of the chart.
    var showChartStory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val chartStory = remember(westernChart, userProfile.name, risingSign) {
        westernChart?.let { com.orbitara.astrology.data.readings.ChartStory.build(userProfile.name, it.sunSign, it.moonSign, risingSign) }
    }
    if (showChartStory && chartStory != null) ChartStoryReader(
        story = chartStory,
        ownsReport = SubscriptionManager.hasNatalChartAccess,
        onReport = { showNatalReport = true },
        onClose = { showChartStory = false },
    )
    if (showNatalReport) {
        com.orbitara.astrology.ui.premium.NatalReportReader(
            profile = userProfile,
            chart = chartData,
            chartPending = chartResult == null,
            onRetryChart = { chartResult = null; loadAttempt++ },
            onClose = { showNatalReport = false },
            onOpenStudio = { showNatalReport = false; showPrintStudio = true },
        )
    }
    if (showWallpaper && westernChart != null) com.orbitara.astrology.ui.components.ShareStudio(
        title = "Your big three, on your lock screen", subtitle = "Wallpaper",
        cardType = "wallpaper", caption = "My big three.",
        renderKey = westernChart, onDismiss = { showWallpaper = false }, wallpaper = true,
        render = { com.orbitara.astrology.utils.ShareCards.wallpaper(context, westernChart.sunSign, westernChart.moonSign.takeIf { it.isNotBlank() }, risingSign) },
    )
    val plottedPlanets = remember(westernChart) { westernChart?.plottableBodies().orEmpty() }
    val allAspects = remember(plottedPlanets) { AspectEngine.calculateAspects(plottedPlanets) }
    // Rahu and Ketu are always exactly opposite, so listing them says nothing about this chart.
    // A body without a real longitude (0.0) would produce angles that were never measured.
    val closeAngles = remember(allAspects) {
        allAspects.filter { aspect ->
            val pair = setOf(aspect.planet1.name.lowercase(), aspect.planet2.name.lowercase())
            pair != setOf("rahu", "ketu") &&
                aspect.planet1.withinSignDegreeLabel != null &&
                aspect.planet2.withinSignDegreeLabel != null
        }
    }
    val ascendantBody = remember(westernChart) {
        westernChart?.planets?.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
    }
    val c = rememberTodayColors()
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var chartActionsHeightPx by remember { mutableIntStateOf(0) }
    val chartActionsHeight = with(LocalDensity.current) { chartActionsHeightPx.toDp() }
    val showChartActions = !vedic && chartStory != null && !showBigThree && !showPrintStudio

    // The rows below point at a body on the wheel. The North Indian chart has no planet
    // selection of its own, so switch to the wheel and bring it into view.
    val showOnWheel: (PlanetPosition) -> Unit = { planet ->
        focusPlanet = planet
        focusKey += 1
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("birth_chart"),
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.6f,
            scrollPx = { scrollState.value },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showChartActions) chartActionsHeight else 0.dp)
                .systemBarsPadding()
                .verticalScroll(scrollState)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        onBack()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = OrbitaraIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = c.ink,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (!vedic && chartData != null) {
                    // The big three on a story card is the most reposted thing in this
                    // category; it had a renderer and no button.
                    IconButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            showShareStudio = true
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = OrbitaraIcons.Share,
                            contentDescription = "Share your chart",
                            tint = c.inkSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            showPrintStudio = true
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = OrbitaraIcons.Download,
                            contentDescription = "Save or print your chart",
                            tint = c.inkSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                // The 48dp touch target sits in the eyebrow row, so it stands in for the 8dp gap.
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TodayEyebrow(text = "Birth chart", modifier = Modifier.weight(1f))
                    DataInfoButton(DataInfos.natalChart, Modifier.offset(x = 14.dp))
                }
                Text(
                    text = "Your sky, the moment you arrived",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = c.ink
                )
                val bigThree = remember(chartData, ascendantBody) {
                    val sun = plottedPlanets.firstOrNull { it.name.equals("Sun", true) }
                    val moon = plottedPlanets.firstOrNull { it.name.equals("Moon", true) }
                    listOfNotNull(
                        sun?.let { "Sun ${it.englishSign()}" },
                        moon?.let { "Moon ${it.englishSign()}" },
                        ascendantBody?.takeIf { !birthTimeUnknown }?.let { "Rising ${it.englishSign()}" },
                    ).joinToString("  ·  ")
                }
                if (!vedic && bigThree.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = bigThree,
                        style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        color = c.gold,
                        modifier = Modifier.pressable { showBigThree = true }
                    )
                }
                if (!vedic && chartData != null && !hasHouses) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            !birthTimeUnknown && userProfile.birthPlace.isNotBlank() ->
                                "Showing a birth-date reference while your birth moment is unavailable. Check your birth place in Profile."
                            westernChart?.moonSign.isNullOrBlank() ->
                                "Confirm your birth time and place in Profile to see your Moon, Rising and houses."
                            else -> "Confirm your birth time and place in Profile to see your Rising sign and houses."
                        },
                        style = TodayCaption,
                        color = c.inkMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (chartData == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 360.dp)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (chartResult == null) {
                        com.orbitara.astrology.ui.components.ActivityIndicator(
                            color = c.gold,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Working out your chart",
                            style = TodayCaption,
                            color = c.inkMuted
                        )
                    } else {
                        Text(
                            text = when (chartResult) {
                                NatalChartResult.UnresolvedBirthPlace ->
                                    "We couldn't find your birth place on the map. Check its spelling in Profile and your chart will draw."
                                NatalChartResult.ServiceUnavailable ->
                                    "We couldn't reach the chart service just now. Check your connection and try again."
                                else ->
                                    "Add your birth date and place in Profile and your chart will draw here."
                            },
                            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp),
                            color = c.inkSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        if (chartResult == NatalChartResult.ServiceUnavailable) {
                            Spacer(modifier = Modifier.height(20.dp))
                            TodaySecondaryPill(
                                text = "Try again",
                                onClick = {
                                    chartResult = null
                                    loadAttempt += 1
                                }
                            )
                        }
                    }
                }
            } else if (showBigThree) {
                Spacer(modifier = Modifier.height(360.dp))
            } else {
                NatalChartExplorer(
                    chart = chartData,
                    birthDate = birthDate,
                    onAskOracle = onAskOracle,
                    vedic = vedic,
                    onVedicSelected = { vedic = it },
                    externalSelection = focusPlanet,
                    externalSelectionKey = focusKey,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    if (!vedic || hasHouses) {
                        com.orbitara.astrology.ui.components.ObservatorySignature(
                            calculation = chartData.calculation?.copy(referenceFrame = if (vedic) "sidereal_lahiri" else "tropical"),
                        )
                    }
                    if (!vedic && closeAngles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(36.dp))
                        TodayEyebrow(text = "Close angles")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Pairs of planets sitting at a classic angle to each other, tightest first. Measured from your own positions.",
                            style = TodayCaption,
                            color = c.inkSecondary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TodayHairline()
                        closeAngles.take(6).forEach { aspect ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressable {
                                        // Each close angle opens its long read, starting with the reader's own pair.
                                        val id = com.orbitara.astrology.data.readables.Readables.angleId(aspect.type.label)
                                        if (id == null) showOnWheel(aspect.planet1)
                                        else openAngle = id to com.orbitara.astrology.data.readables.ReadableAngles.pairLead(
                                            aspect.type.label, aspect.planet1.name, aspect.planet2.name, aspect.orb,
                                        )
                                    }
                                    .padding(vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${aspect.planet1.name} and ${aspect.planet2.name}",
                                        style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                                        color = c.ink
                                    )
                                    Text(
                                        text = "${aspect.type.label}, ${aspect.type.angle.toInt()}°",
                                        style = TodayCaption.copy(fontSize = 12.sp),
                                        color = c.inkMuted
                                    )
                                }
                                Text(
                                    text = String.format(java.util.Locale.US, "%.1f° off", aspect.orb),
                                    style = OrbitaraTechnical,
                                    color = c.inkMuted
                                )
                            }
                            TodayHairline()
                        }
                    }

                    if (!vedic) {
                        com.orbitara.astrology.ui.components.ShareMomentCard(
                            title = "More than just your Sun sign",
                            body = if (!westernChart?.moonSign.isNullOrBlank() && risingSign != null) {
                                "Share your Sun, Moon and Rising. Ask your friends to send theirs back."
                            } else "Share the placements confirmed by your birth details.",
                            action = if (SubscriptionManager.hasNatalChartAccess) "Make my chart card" else "Unlock chart sharing",
                            onClick = { showShareStudio = true },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 24.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(64.dp))
                }
            }
        }

        if (showChartActions) chartStory?.let { story ->
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { chartActionsHeightPx = it.height }
                .navigationBarsPadding()) {
                ChartReadingActions(
                    ownsChart = SubscriptionManager.hasNatalChartAccess,
                    minutes = story.minutes,
                    onReadMore = { haptic.play(HapticFeedbackType.Selection); showChartStory = true },
                    onFullChart = {
                        haptic.play(HapticFeedbackType.Medium)
                        if (SubscriptionManager.hasNatalChartAccess) showPrintStudio = true
                        else SubscriptionManager.showNatalChartUnlock.value = true
                    },
                )
            }
        }

        if (showBigThree && westernChart != null) {
            BigThreeIntro(
                sun = westernChart.sunSign,
                moon = westernChart.moonSign,
                rising = risingSign,
                startAt = bigThreeStart,
                onDone = { BigThreeIntroSeen.mark(context); showBigThree = false; bigThreeStart = SignReadings.Point.SUN },
                onWallpaper = { BigThreeIntroSeen.mark(context); showBigThree = false; showWallpaper = true },
                onReadMore = if (chartStory != null) {
                    { BigThreeIntroSeen.mark(context); showBigThree = false; showChartStory = true }
                } else null,
            )
            androidx.activity.compose.BackHandler { BigThreeIntroSeen.mark(context); showBigThree = false }
        }

        // This screen is its own route, outside the main screen that hosts the paywalls. Without
        // a host here, "Get my chart PDF" in the studio raised a paywall nobody could see:
        // the button looked dead, and the unlock appeared later, out of nowhere, back on Main.
        com.orbitara.astrology.ui.components.PremiumOverlayDialogs()

        if (showPrintStudio && chartData != null) {
            com.orbitara.astrology.ui.profile.ChartPrintStudioSheet(
                userProfile = userProfile,
                chart = chartData,
                chartStyle = "cosmic",
                latitude = userProfile.latitude,
                longitude = userProfile.longitude,
                onDismissRequest = { showPrintStudio = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
