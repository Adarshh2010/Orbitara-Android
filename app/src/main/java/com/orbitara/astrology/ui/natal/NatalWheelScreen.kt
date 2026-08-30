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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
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
    var chartResult by remember { mutableStateOf<NatalChartResult?>(null) }
    var selectedPlanet by remember { mutableStateOf<PlanetPosition?>(null) }
    var selectedHouse by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(userProfile) {
        val result = getNatalChart(userProfile)
        if (result is NatalChartResult.Success) {
            chartResult = result
        } else {
            // High-precision offline local ephemeris fallback
            val fallbackChart = LocalNatalChart.castForProfile(userProfile)
            chartResult = NatalChartResult.Success(fallbackChart)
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
                    colors = listOf(Color(0xFF08080D), SystemDarkBackground, Color(0xFF050507))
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
            }

            if (chartData == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LabelPrimary, modifier = Modifier.size(32.dp))
                }
            } else {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn(tween(motion.duration(420))) +
                        scaleIn(tween(motion.duration(520)), initialScale = 0.96f),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(Color(0xB30B0B11))
                                .border(
                                    1.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.14f),
                                            StardustGold.copy(alpha = 0.12f),
                                            Color.White.copy(alpha = 0.05f),
                                        )
                                    ),
                                    RoundedCornerShape(28.dp)
                                )
                                .padding(top = 14.dp, bottom = 16.dp)
                        ) {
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
                            )
                        }

                        Text(
                            text = "Tap a planet or house to inspect its exact placement.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // ── Selected Planet, House Details, or Overview ──
                AnimatedContent(
                    targetState = when {
                        selectedPlanet != null -> "planet"
                        selectedHouse != null -> "house"
                        else -> "overview"
                    },
                    transitionSpec = {
                        fadeIn(tween(motion.duration(220))) + expandVertically(
                            animationSpec = tween(motion.duration(300))
                        ) togetherWith fadeOut(tween(motion.duration(160))) + shrinkVertically(
                            animationSpec = tween(motion.duration(220))
                        )
                    },
                    label = "selection_anim"
                ) { target ->
                    when (target) {
                        "planet" -> {
                            selectedPlanet?.let { planet ->
                                PlanetPlacementSheet(
                                    planet = planet,
                                    onAskOracle = onAskOracle,
                                    onDismiss = { selectedPlanet = null },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                        "house" -> {
                            selectedHouse?.let { houseNum ->
                                val residentPlanets = plottedPlanets.filter { it.house == houseNum }
                                HousePlacementSheet(
                                    house = houseNum,
                                    planetsInHouse = residentPlanets,
                                    onSelectPlanet = {
                                        selectedPlanet = it
                                        selectedHouse = null
                                    },
                                    onAskOracle = onAskOracle,
                                    onDismiss = { selectedHouse = null },
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                        else -> {
                        // ── Overview: Big 3 & Aspect Matrix ──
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
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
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
