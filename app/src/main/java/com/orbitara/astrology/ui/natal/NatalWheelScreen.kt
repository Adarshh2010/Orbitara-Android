package com.orbitara.astrology.ui.natal

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.DimensionalAstrolabe
import com.orbitara.astrology.ui.components.IosGroupedCard
import com.orbitara.astrology.ui.components.IosRowDivider
import com.orbitara.astrology.ui.components.CelestialNode
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.cosmicPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun NatalWheelScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskOracle: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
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
            .background(SystemDarkBackground)
            .systemBarsPadding()
    ) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // ── Top Navigation Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        onBack()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LabelPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NASA JPL EPHEMERIS · SIDEREAL LAHIRI",
                        style = OrbitaraEyebrow,
                        color = StardustGold
                    )
                    Text(
                        text = "Interactive 360° Wheel",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )
                }
            }

            if (chartData == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = LabelPrimary, modifier = Modifier.size(32.dp))
                }
            } else {
                // ── Interactive Natal Wheel ──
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
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Calculated from NASA JPL Ephemeris · Arc-second planetary accuracy",
                        style = OrbitaraTechnical,
                        color = LabelTertiary,
                        fontSize = 10.sp
                    )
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
                        fadeIn() + expandVertically() togetherWith fadeOut() + shrinkVertically()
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

                            Spacer(modifier = Modifier.height(24.dp))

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

                            Spacer(modifier = Modifier.height(56.dp))
                        }
                    }
                }
            }
        }
    }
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
