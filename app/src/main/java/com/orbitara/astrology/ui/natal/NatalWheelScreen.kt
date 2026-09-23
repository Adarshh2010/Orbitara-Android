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

    LaunchedEffect(userProfile) {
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(OrbitaraTheme.colors.canvas, OrbitaraTheme.colors.card)
                )
            )
            .systemBarsPadding()
    ) {
        NatalChartBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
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
                        tint = LabelPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Your natal chart",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )
                    Text(
                        text = "360° sidereal wheel · Lahiri",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary
                    )
                }

                // Aligned Download Button in Top Bar
                Surface(
                    color = OrbitaraTheme.colors.cardElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, AccentGold.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            showPrintStudio = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "Download Chart",
                            tint = AccentGold,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = "DOWNLOAD",
                            style = OrbitaraEyebrow,
                            color = AccentGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (chartData == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (chartResult == null) {
                        CircularProgressIndicator(color = LabelPrimary, modifier = Modifier.size(32.dp))
                    } else {
                        Text(
                            text = if (chartResult == NatalChartResult.UnresolvedBirthPlace)
                                "We couldn't find your birth place on the map. Check its spelling in Profile and your chart will draw."
                            else
                                "Add your birth date and place in Profile and your chart will draw here.",
                            color = OrbitaraTheme.colors.textSecondary,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp),
                        )
                    }
                }
            } else {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(motion.duration(420))) +
                        scaleIn(tween(motion.duration(520)), initialScale = 0.96f),
                ) {
                    Column {
                        // ── Astrolabe Wheel vs Vedic Kundali Toggle (Zero-Emoji Scientific Control) ──
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(OrbitaraTheme.colors.cardElevated.copy(alpha = 0.7f))
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("cosmic" to "ASTROLABE WHEEL", "vedic" to "VEDIC KUNDALI").forEach { (style, label) ->
                                val selected = chartPerspective == style
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (selected) OrbitaraTheme.colors.accentGold.copy(alpha = 0.16f) else Color.Transparent)
                                        .border(
                                            if (selected) 0.8.dp else 0.dp,
                                            if (selected) OrbitaraTheme.colors.accentGold.copy(alpha = 0.5f) else Color.Transparent,
                                            RoundedCornerShape(9.dp)
                                        )
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Selection)
                                            chartPerspective = style
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = OrbitaraEyebrow.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            letterSpacing = 1.1.sp,
                                            color = if (selected) OrbitaraTheme.colors.accentGold else OrbitaraTheme.colors.textSecondary
                                        )
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(OrbitaraTheme.colors.card)
                                .border(
                                    0.8.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.12f),
                                            AccentGold.copy(alpha = 0.25f),
                                            Color.White.copy(alpha = 0.05f),
                                        )
                                    ),
                                    RoundedCornerShape(24.dp)
                                )
                                .padding(vertical = 10.dp)
                        ) {
                            if (chartPerspective == "vedic") {
                                NorthIndianKundaliChart(
                                    chartData = chartData,
                                    ascendantIsApproximate = userProfile.hasUnknownBirthTime()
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

                        // Aligned Download Chart Card Action
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Surface(
                                color = OrbitaraTheme.colors.card,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(0.8.dp, AccentGold.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptic.play(HapticFeedbackType.Selection)
                                        showPrintStudio = true
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(AccentGold.copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.FileDownload,
                                                contentDescription = null,
                                                tint = AccentGold,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "Download High-Res Natal Chart",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = LabelPrimary
                                            )
                                            Text(
                                                text = "PDF print studio · Lahiri 360° sidereal wheel",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontSize = 11.sp,
                                                color = LabelSecondary
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                                        contentDescription = null,
                                        tint = LabelTertiary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // ── Overview: Major Celestial Aspects ──
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = "THE BIG THREE",
                                style = OrbitaraEyebrow,
                                color = LabelTertiary
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            val sun = plottedPlanets.firstOrNull { it.name.equals("Sun", ignoreCase = true) }
                            val moon = plottedPlanets.firstOrNull { it.name.equals("Moon", ignoreCase = true) }
                            val ascendant = chartData.planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (sun != null) {
                                    BigThreeCard(
                                        title = "SUN",
                                        planet = sun,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedPlanet = sun }
                                    )
                                }
                                if (moon != null) {
                                    BigThreeCard(
                                        title = "MOON",
                                        planet = moon,
                                        modifier = Modifier.weight(1f),
                                        onClick = { selectedPlanet = moon }
                                    )
                                }
                                if (ascendant != null) {
                                    BigThreeCard(
                                        title = "ASC",
                                        planet = ascendant,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            selectedPlanet = ascendant
                                            selectedHouse = null
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(32.dp))

                            Text(
                                text = "MAJOR CELESTIAL ASPECTS (${allAspects.size})",
                                style = OrbitaraEyebrow,
                                color = LabelTertiary
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            IosGroupedCard {
                                allAspects.take(6).forEachIndexed { index, aspect ->
                                    val aspectColor = Color(aspect.type.colorHex)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pressable(haptic = HapticFeedbackType.Selection) {
                                                selectedPlanet = aspect.planet1
                                            }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(aspectColor.copy(alpha = 0.2f))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "${aspect.type.symbol} ${aspect.type.label}",
                                                style = OrbitaraTechnical,
                                                color = aspectColor,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${aspect.planet1.name} · ${aspect.planet2.name}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = LabelPrimary
                                            )
                                            Text(
                                                text = aspect.type.nature,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = LabelSecondary,
                                                fontSize = 11.sp
                                            )
                                        }
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.1f°", aspect.orb),
                                            style = OrbitaraTechnical,
                                            color = LabelTertiary
                                        )
                                    }
                                    if (index < 5 && index < allAspects.size - 1) {
                                        IosRowDivider()
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(64.dp))
                        }
                    }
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

@Composable
private fun NatalChartBackdrop(modifier: Modifier = Modifier) {
    val motion = LocalMotionPolicy.current
    val drift = if (motion.allowAmbientParticles) {
        val transition = rememberInfiniteTransition(label = "natal_backdrop")
        transition.animateFloat(
            initialValue = -0.08f,
            targetValue = 0.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(14_000),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "natal_backdrop_drift",
        ).value
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val radius = size.maxDimension * 0.72f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    StardustGold.copy(alpha = 0.075f),
                    Color.Transparent,
                ),
                center = Offset(size.width * (0.76f + drift), size.height * 0.17f),
                radius = radius,
            ),
            radius = radius,
            center = Offset(size.width * (0.76f + drift), size.height * 0.17f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF564A8A).copy(alpha = 0.09f),
                    Color.Transparent,
                ),
                center = Offset(size.width * (0.08f - drift), size.height * 0.58f),
                radius = radius * 0.8f,
            ),
            radius = radius * 0.8f,
            center = Offset(size.width * (0.08f - drift), size.height * 0.58f),
        )
    }
}

@Composable
private fun BigThreeCard(
    title: String,
    planet: PlanetPosition,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val planetColor = Color(getPlanetColor(planet.name))

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SystemDarkElevated)
            .border(0.8.dp, OrbitaraTheme.colors.separator, RoundedCornerShape(16.dp))
            .cosmicPressable {
                onClick()
            }
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CelestialNode(planet = planet, size = 44.dp, showGlow = false, showGlyph = false, useDetailedSphere = true)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = OrbitaraEyebrow,
                color = planetColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = planet.rasiName,
                style = MaterialTheme.typography.labelMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = planet.degree,
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
                fontSize = 10.sp
            )
        }
    }
}
