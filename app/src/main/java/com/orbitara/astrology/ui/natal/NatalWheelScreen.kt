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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.DimensionalAstrolabe
import com.orbitara.astrology.ui.components.NorthIndianKundaliChart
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

@Composable
fun NatalWheelScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskOracle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPolicy.current
    val initialChartResult = remember(userProfile) {
        NatalChartCache.get(userProfile)?.let { NatalChartResult.Success(it) }
    }
    var chartResult by remember(userProfile) { mutableStateOf<NatalChartResult?>(initialChartResult) }
    var selectedPlanet by remember { mutableStateOf<PlanetPosition?>(null) }
    var selectedHouse by remember { mutableStateOf<Int?>(null) }
    var chartPerspective by remember { mutableStateOf("cosmic") }
    var showPrintStudio by remember { mutableStateOf(false) }
    var loadAttempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(userProfile, loadAttempt) {
        if (chartResult !is NatalChartResult.Success) {
            val result = getNatalChart(userProfile)
            if (result is NatalChartResult.Success) {
                chartResult = result
            } else {
                val fallbackChart = LocalNatalChart.castForProfile(userProfile)
                // Only a chart cast from their own details; otherwise keep the reason.
                chartResult = if (fallbackChart.planets.isNotEmpty()) NatalChartResult.Success(fallbackChart) else result
            }
        }
    }

    val chartData = (chartResult as? NatalChartResult.Success)?.chart
    val plottedPlanets = remember(chartData) { chartData?.plottableBodies().orEmpty() }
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
    val ascendantBody = remember(chartData) {
        chartData?.planets?.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
    }
    val birthTimeUnknown = remember(userProfile) { userProfile.hasUnknownBirthTime() }
    val c = rememberTodayColors()
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    // The rows below point at a body on the wheel. The North Indian chart has no planet
    // selection of its own, so switch to the wheel and bring it into view.
    val showOnWheel: (PlanetPosition) -> Unit = { planet ->
        chartPerspective = "cosmic"
        selectedHouse = null
        selectedPlanet = planet
        scope.launch { scrollState.animateScrollTo(0) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        EngravedSky(
            plate = SkyPlate.ORION,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.6f,
            scrollPx = { scrollState.value },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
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
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = c.ink,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (chartData != null) {
                    IconButton(
                        onClick = {
                            haptic.play(HapticFeedbackType.Selection)
                            showPrintStudio = true
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Save or print your chart",
                            tint = c.inkSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                TodayEyebrow(text = "Vedic chart · sidereal")
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Your birth chart",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = c.ink
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Drawn in the sidereal zodiac with the Lahiri ayanamsa, the way Indian (Jyotish) astrology reads a chart. Your signs here can be one sign earlier than your Western sign.",
                    style = TodayCaption,
                    color = c.inkSecondary
                )
                if (chartData != null && birthTimeUnknown) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Your birth time isn't saved, so the ascendant and houses are approximate. Add it in Profile to fix them.",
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
                        CircularProgressIndicator(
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
                            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp),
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
            } else {
                // Chart style: the 360° sidereal wheel or the North Indian square chart.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    listOf("cosmic" to "Wheel", "vedic" to "North Indian").forEach { (style, label) ->
                        val selected = chartPerspective == style
                        Column(
                            modifier = Modifier
                                .pressable { chartPerspective = style }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                style = TodayBody.copy(
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (selected) c.ink else c.inkMuted
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .height(1.5.dp)
                                    .background(if (selected) c.gold else Color.Transparent)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    if (chartPerspective == "vedic") {
                        NorthIndianKundaliChart(
                            chartData = chartData,
                            ascendantIsApproximate = birthTimeUnknown
                        )
                    } else {
                        DimensionalAstrolabe(
                            natalChart = chartData,
                            selectedPlanet = selectedPlanet,
                            onSelectPlanet = {
                                selectedPlanet = it
                                if (it != null) selectedHouse = null
                            },
                            selectedHouse = selectedHouse,
                            onSelectHouse = {
                                selectedHouse = it
                                if (it != null) selectedPlanet = null
                            },
                            onAskOracle = onAskOracle,
                            showInlineDetail = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))

                Column(modifier = Modifier.padding(horizontal = 24.dp)) {
                    val sun = plottedPlanets.firstOrNull { it.name.equals("Sun", ignoreCase = true) }
                    val moon = plottedPlanets.firstOrNull { it.name.equals("Moon", ignoreCase = true) }
                    val keyPlacements = listOfNotNull(
                        ascendantBody?.let { Triple("Ascendant (lagna)", it, birthTimeUnknown) },
                        moon?.let { Triple("Moon sign (rashi)", it, false) },
                        sun?.let { Triple("Sun sign", it, false) },
                    ).filter { it.second.rasiName.isNotBlank() }

                    if (keyPlacements.isNotEmpty()) {
                        TodayEyebrow(text = "Ascendant, Moon and Sun")
                        Spacer(modifier = Modifier.height(12.dp))
                        TodayHairline()
                        keyPlacements.forEach { (label, body, approximate) ->
                            KeyPlacementRow(
                                label = label,
                                body = body,
                                approximate = approximate,
                                onClick = { showOnWheel(body) }
                            )
                            TodayHairline()
                        }
                    }

                    if (closeAngles.isNotEmpty()) {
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
                                    .pressable { showOnWheel(aspect.planet1) }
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

                    Spacer(modifier = Modifier.height(64.dp))
                }
            }
        }

        if (showPrintStudio && chartData != null) {
            com.orbitara.astrology.ui.profile.ChartPrintStudioSheet(
                userProfile = userProfile,
                chart = chartData,
                chartStyle = chartPerspective,
                latitude = userProfile.latitude,
                longitude = userProfile.longitude,
                onDismissRequest = { showPrintStudio = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * One key placement as a line of type: what it is on the left, the sign and its real degree
 * on the right. Tapping it points at the body on the wheel.
 */
@Composable
private fun KeyPlacementRow(
    label: String,
    body: PlanetPosition,
    approximate: Boolean,
    onClick: () -> Unit
) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = TodayCaption,
            color = c.inkSecondary,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = body.rasiName,
                style = TodayBody.copy(fontFamily = OrbitaraSerifFamily, fontSize = 20.sp, lineHeight = 24.sp),
                color = c.ink
            )
            val meta = listOfNotNull(
                body.withinSignDegreeLabel,
                if (approximate) "approximate" else null
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = TodayCaption.copy(fontSize = 12.sp),
                    color = c.inkMuted
                )
            }
        }
    }
}
