package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val ZODIAC_SYMBOLS = listOf(
    "♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓"
)

private fun screenAngleDeg(longitude: Double, ascLongitude: Double): Float =
    (180.0 - (longitude - ascLongitude)).toFloat()

private fun wheelPoint(
    center: Offset,
    radius: Float,
    longitude: Double,
    ascLongitude: Double,
): Offset {
    val rad = Math.toRadians(screenAngleDeg(longitude, ascLongitude).toDouble())
    return Offset(
        center.x + radius * cos(rad).toFloat(),
        center.y + radius * sin(rad).toFloat(),
    )
}

/**
 * Museum-Grade Astronomical Dimensional Astrolabe.
 *
 * Implements clean, non-overlapping planetary geometry:
 * - Crisp outer ecliptic ring with degree markings and traditional zodiac glyphs
 * - Single harmonious planetary track with delicate collision offset lead-lines
 * - Whisper-soft inner aspect chords (illuminates only connected aspects on select)
 * - Restrained, compact 28dp celestial nodes
 */
@Composable
fun DimensionalAstrolabe(
    natalChart: NatalChartData,
    selectedPlanet: PlanetPosition?,
    onSelectPlanet: (PlanetPosition?) -> Unit,
    selectedHouse: Int? = null,
    onSelectHouse: (Int?) -> Unit = {},
    modifier: Modifier = Modifier,
    showInlineDetail: Boolean = false,
) {
    val haptic = rememberHapticFeedback()
    var inspectorMode by remember { mutableStateOf(if (selectedHouse != null) 1 else 0) }
    val ascendantLongitude = remember(natalChart) { natalChart.ascendantLongitudeOrNull() }
    val ascLongitude = ascendantLongitude ?: 0.0
    val plottedPlanets = remember(natalChart) { natalChart.plottableBodies() }
    val allAspects = remember(plottedPlanets) { AspectEngine.calculateAspects(plottedPlanets) }

    // Smart clustering: sort planets by degree and alternate radius for close conjunctions
    val planetRadiiOffsets: Map<String, Float> = remember(plottedPlanets) {
        val offsets = mutableMapOf<String, Float>()
        val sorted = plottedPlanets.sortedBy { it.longitude }
        for (i in sorted.indices) {
            val current = sorted[i]
            val prev = if (i > 0) sorted[i - 1] else null
            val diff = if (prev != null) {
                val d = Math.abs(current.longitude - prev.longitude)
                if (d > 180.0) 360.0 - d else d
            } else 999.0

            if (diff < 12.0) {
                val prevOffset = offsets[prev?.name] ?: 0f
                offsets[current.name] = if (prevOffset == 0f) -24f else 0f
            } else {
                offsets[current.name] = 0f
            }
        }
        offsets
    }

    val infiniteTransition = rememberInfiniteTransition(label = "astrolabe_glow")
    val aspectPulse by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aspect_pulse"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(4.dp)
        ) {
            val sizePx = constraints.maxWidth.toFloat()
            val center = Offset(sizePx / 2f, sizePx / 2f)

            val outerRadius = sizePx * 0.47f
            val zodiacInnerRadius = sizePx * 0.385f
            val planetTrackRadius = sizePx * 0.315f
            val aspectDiscRadius = sizePx * 0.23f
            val hubRadius = sizePx * 0.05f

            // ── Base Chart (Canvas) ──
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Background Disc
                drawCircle(
                    color = CardBackgroundSubtle,
                    radius = outerRadius,
                    center = center
                )

                // Ecliptic Outer Ring
                drawCircle(
                    color = SeparatorColor,
                    radius = outerRadius,
                    center = center,
                    style = Stroke(1.dp.toPx())
                )

                // Zodiac Divider Ring
                drawCircle(
                    color = SeparatorOpaque,
                    radius = zodiacInnerRadius,
                    center = center,
                    style = Stroke(0.8.dp.toPx())
                )

                // Planetary Orbit Track
                drawCircle(
                    color = SeparatorColor.copy(alpha = 0.4f),
                    radius = planetTrackRadius,
                    center = center,
                    style = Stroke(0.5.dp.toPx())
                )

                // Inner Aspect Disc
                drawCircle(
                    color = SystemDarkBackground,
                    radius = aspectDiscRadius,
                    center = center
                )
                drawCircle(
                    color = SeparatorColor,
                    radius = aspectDiscRadius,
                    center = center,
                    style = Stroke(0.75.dp.toPx())
                )

                // 12 Zodiac Sectors & Degree Ticks
                for (sign in 0 until 12) {
                    val startLongitude = sign * 30.0
                    val cuspPointOuter = wheelPoint(center, outerRadius, startLongitude, ascLongitude)
                    val cuspPointInner = wheelPoint(center, zodiacInnerRadius, startLongitude, ascLongitude)

                    // Sector divider
                    drawLine(
                        color = SeparatorOpaque.copy(alpha = 0.6f),
                        start = cuspPointInner,
                        end = cuspPointOuter,
                        strokeWidth = 0.8f
                    )

                    // 5-degree intermediate ticks along the outer rim
                    for (deg in 5 until 30 step 5) {
                        val tickLon = startLongitude + deg
                        val tickLen = if (deg == 15) 5.dp.toPx() else 3.dp.toPx()
                        val tickOuter = wheelPoint(center, outerRadius, tickLon, ascLongitude)
                        val tickInner = wheelPoint(center, outerRadius - tickLen, tickLon, ascLongitude)
                        drawLine(
                            color = SeparatorColor.copy(alpha = 0.5f),
                            start = tickInner,
                            end = tickOuter,
                            strokeWidth = 0.5f
                        )
                    }

                    // Zodiac Glyph
                    val midSignLongitude = startLongitude + 15.0
                    val glyphPoint = wheelPoint(center, (outerRadius + zodiacInnerRadius) / 2f, midSignLongitude, ascLongitude)
                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(160, 200, 180, 150)
                            textSize = size.width * 0.034f
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        drawText(ZODIAC_SYMBOLS[sign], glyphPoint.x, glyphPoint.y + paint.textSize * 0.36f, paint)
                    }
                }

                // Lead lines for clustered planets
                plottedPlanets.forEach { planet ->
                    val offsetVal = planetRadiiOffsets[planet.name] ?: 0f
                    if (offsetVal != 0f) {
                        val pEcliptic = wheelPoint(center, planetTrackRadius, planet.longitude, ascLongitude)
                        val pNode = wheelPoint(center, planetTrackRadius + offsetVal.dp.toPx(), planet.longitude, ascLongitude)
                        drawLine(
                            color = SeparatorOpaque.copy(alpha = 0.6f),
                            start = pNode,
                            end = pEcliptic,
                            strokeWidth = 0.75f
                        )
                    }
                }

                // Geometric Aspect Chords inside the Aspect Disc
                allAspects.forEach { aspect ->
                    val isConnectedToSelected = selectedPlanet != null && (
                        aspect.planet1.name.equals(selectedPlanet.name, ignoreCase = true) ||
                        aspect.planet2.name.equals(selectedPlanet.name, ignoreCase = true)
                    )

                    val pt1 = wheelPoint(center, aspectDiscRadius, aspect.planet1.longitude, ascLongitude)
                    val pt2 = wheelPoint(center, aspectDiscRadius, aspect.planet2.longitude, ascLongitude)

                    val baseAspectColor = Color(aspect.type.colorHex)

                    if (selectedPlanet == null) {
                        // Quiet, subtle background geometric lines
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.14f),
                            start = pt1, end = pt2,
                            strokeWidth = 0.75.dp.toPx()
                        )
                    } else if (isConnectedToSelected) {
                        // Smooth illumination when connected planet is selected
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.85f * aspectPulse),
                            start = pt1, end = pt2,
                            strokeWidth = 1.8.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    } else {
                        // Faded whisper for non-connected lines
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.03f),
                            start = pt1, end = pt2,
                            strokeWidth = 0.5f
                        )
                    }
                }

                // Astrolabe Center Hub (Observer / Earth Origin)
                drawCircle(
                    color = CardBackgroundElevated,
                    radius = hubRadius,
                    center = center
                )
                drawCircle(
                    color = SeparatorColor,
                    radius = hubRadius,
                    center = center,
                    style = Stroke(0.8.dp.toPx())
                )
                drawCircle(
                    color = LabelPrimary.copy(alpha = 0.8f),
                    radius = 2.5.dp.toPx(),
                    center = center
                )
            }

            // ── Planet Nodes (Compact, Non-Overlapping Composables) ──
            val density = LocalDensity.current
            val nodeSizeDp = 28.dp
            val nodeSizePx = with(density) { nodeSizeDp.toPx() }
            plottedPlanets.forEach { planet ->
                val offsetVal = planetRadiiOffsets[planet.name] ?: 0f
                val offsetPx = with(density) { offsetVal.dp.toPx() }
                val radius = planetTrackRadius + offsetPx
                val p = wheelPoint(center, radius, planet.longitude, ascLongitude)

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset {
                            IntOffset(
                                x = (p.x - (nodeSizePx / 2f)).roundToInt(),
                                y = (p.y - (nodeSizePx / 2f)).roundToInt()
                            )
                        }
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) {
                            haptic.play(HapticFeedbackType.Selection)
                            onSelectPlanet(if (planet == selectedPlanet) null else planet)
                        }
                ) {
                    val isSelected = selectedPlanet?.name.equals(planet.name, ignoreCase = true)
                    val nodeScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.22f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nodeScale"
                    )
                    Box(
                        modifier = Modifier.scale(nodeScale),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            SubtleCelestialHalo(
                                sizeDp = nodeSizeDp * 1.5f,
                                haloColor = Color.White
                            )
                        }
                        CelestialNode(
                            planet = planet,
                            size = if (isSelected) nodeSizeDp * 1.2f else nodeSizeDp,
                            showGlow = isSelected,
                            showGlyph = !isSelected,
                            useDetailedSphere = isSelected
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // ── Active Selection Detail Banner ──
        if (showInlineDetail) {
            AnimatedVisibility(
                visible = selectedPlanet != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                selectedPlanet?.let { p ->
                    val pColor = Color(getPlanetColor(p.name))
                    val connectedCount = allAspects.count {
                        it.planet1.name.equals(p.name, ignoreCase = true) || it.planet2.name.equals(p.name, ignoreCase = true)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                            .background(SystemDarkElevated)
                            .border(0.5.dp, pColor.copy(alpha = 0.5f), RoundedCornerShape(CosmicRadius.Medium.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = getPlanetSymbol(p.name),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = pColor,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${p.name} in ${p.rasiName} · ${p.degree}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "House ${p.house} · $connectedCount active aspects",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LabelTertiary
                                    )
                                }
                            }
                            Text(
                                text = "Tap to dismiss",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabelTertiary,
                                fontSize = 10.sp,
                                modifier = Modifier.clickable { onSelectPlanet(null) }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Segmented Mode Header (Planets vs Houses) ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (inspectorMode == 0) "CELESTIAL BODIES (${plottedPlanets.size})"
                       else "12 HOUSES (BHAVAS)",
                style = OrbitaraEyebrow,
                color = LabelTertiary
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(SystemDarkElevated)
                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(8.dp))
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (inspectorMode == 0) StardustGold.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            inspectorMode = 0
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "PLANETS",
                        style = OrbitaraTechnical,
                        color = if (inspectorMode == 0) StardustGold else LabelSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (inspectorMode == 1) StardustGold.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            inspectorMode = 1
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "HOUSES",
                        style = OrbitaraTechnical,
                        color = if (inspectorMode == 1) StardustGold else LabelSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (inspectorMode == 0) {
            // ── Horizontal Planet Placements Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                plottedPlanets.forEach { planet ->
                    val isSelected = selectedPlanet?.name.equals(planet.name, ignoreCase = true)
                    val planetColor = Color(getPlanetColor(planet.name))

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                            .background(if (isSelected) planetColor.copy(alpha = 0.15f) else SystemDarkElevated)
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) planetColor else SeparatorColor,
                                shape = RoundedCornerShape(CosmicRadius.Small.dp)
                            )
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                onSelectPlanet(if (isSelected) null else planet)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = getPlanetSymbol(planet.name),
                                style = MaterialTheme.typography.labelSmall,
                                color = planetColor,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = planet.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) LabelPrimary else LabelSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (planet.degree.isNotBlank()) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = planet.degree.split(" ").firstOrNull() ?: "",
                                    style = OrbitaraTechnical,
                                    color = LabelTertiary,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // ── Horizontal 12 Houses (Bhavas) Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (h in 1..12) {
                    val isSelected = selectedHouse == h
                    val planetsInH = plottedPlanets.filter { it.house == h }
                    val hasPlanets = planetsInH.isNotEmpty()
                    val overview = PlanetHouseInterpretations.getHouseOverview(h)

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                            .background(if (isSelected) StardustGold.copy(alpha = 0.2f) else SystemDarkElevated)
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) StardustGold else if (hasPlanets) SeparatorColor else SeparatorOpaque.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(CosmicRadius.Small.dp)
                            )
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                onSelectHouse(if (isSelected) null else h)
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "H$h",
                                style = OrbitaraTechnical,
                                color = if (isSelected) StardustGold else LabelPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = overview.sanskrit.split(" ").firstOrNull() ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) StardustGold else LabelSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            if (hasPlanets) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = planetsInH.joinToString("") { getPlanetSymbol(it.name) },
                                    style = OrbitaraTechnical,
                                    color = StardustGold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
