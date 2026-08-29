package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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

private fun bodyOrbitRadius(width: Float, tier: Int): Float =
    (width * 0.35f - tier * width * 0.05f).coerceAtLeast(width * 0.15f)

/**
 * 3D Dimensional Astrolabe with real Composable CelestialNodes.
 */
@Composable
fun DimensionalAstrolabe(
    natalChart: NatalChartData,
    selectedPlanet: PlanetPosition?,
    onSelectPlanet: (PlanetPosition?) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val ascendantLongitude = remember(natalChart) { natalChart.ascendantLongitudeOrNull() }
    val ascLongitude = ascendantLongitude ?: 0.0
    val plottedPlanets = remember(natalChart) { natalChart.plottableBodies() }
    val allAspects = remember(plottedPlanets) { AspectEngine.calculateAspects(plottedPlanets) }

    // Clustering tiers
    val clusterTiers: Map<String, Int> = remember(plottedPlanets) {
        val tiers = mutableMapOf<String, Int>()
        val placed = mutableListOf<Double>()
        plottedPlanets.sortedBy { it.longitude }.forEach { p ->
            val conflicts = placed.count { lon ->
                val d = Math.abs(p.longitude - lon).let { if (it > 180.0) 360.0 - it else it }
                d < 12.0
            }
            tiers[p.name] = conflicts
            placed += p.longitude
        }
        tiers
    }

    val infiniteTransition = rememberInfiniteTransition(label = "astrolabe_glow")
    val aspectPulse by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aspect_pulse"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(8.dp)
        ) {
            val sizePx = constraints.maxWidth.toFloat()
            val center = Offset(sizePx / 2f, sizePx / 2f)
            
            // ── Base Chart (Canvas) ──
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerRadius = sizePx * 0.465f
                val innerRadius = sizePx * 0.38f
                val coreRadius = sizePx * 0.12f

                // Nebula
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AccentIndigo.copy(alpha = 0.15f),
                            AccentBlue.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerRadius
                    ),
                    radius = outerRadius,
                    center = center
                )

                // Rings
                drawCircle(color = SeparatorColor, radius = outerRadius, center = center, style = Stroke(1.dp.toPx()))
                drawCircle(color = SeparatorOpaque, radius = innerRadius, center = center, style = Stroke(1.dp.toPx()))
                drawCircle(color = SeparatorColor, radius = coreRadius, center = center, style = Stroke(1.dp.toPx()))

                // 12 Sectors
                for (sign in 0 until 12) {
                    val startLongitude = sign * 30.0
                    val cuspPointOuter = wheelPoint(center, outerRadius, startLongitude, ascLongitude)
                    val cuspPointInner = wheelPoint(center, coreRadius, startLongitude, ascLongitude)
                    drawLine(
                        color = SeparatorOpaque.copy(alpha = 0.5f),
                        start = cuspPointInner,
                        end = cuspPointOuter,
                        strokeWidth = 1f
                    )

                    val midSignLongitude = startLongitude + 15.0
                    val glyphPoint = wheelPoint(center, (outerRadius + innerRadius) / 2f, midSignLongitude, ascLongitude)
                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(120, 255, 255, 255)
                            textSize = size.width * 0.038f
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        drawText(ZODIAC_SYMBOLS[sign], glyphPoint.x, glyphPoint.y + paint.textSize * 0.35f, paint)
                    }
                }

                // Aspects
                allAspects.forEach { aspect ->
                    val isConnectedToSelected = selectedPlanet != null && (
                        aspect.planet1.name.equals(selectedPlanet.name, ignoreCase = true) ||
                        aspect.planet2.name.equals(selectedPlanet.name, ignoreCase = true)
                    )

                    val p1Radius = bodyOrbitRadius(sizePx, clusterTiers[aspect.planet1.name] ?: 0)
                    val p2Radius = bodyOrbitRadius(sizePx, clusterTiers[aspect.planet2.name] ?: 0)
                    val pt1 = wheelPoint(center, p1Radius, aspect.planet1.longitude, ascLongitude)
                    val pt2 = wheelPoint(center, p2Radius, aspect.planet2.longitude, ascLongitude)

                    val baseAspectColor = Color(aspect.type.colorHex)

                    if (selectedPlanet == null) {
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.15f),
                            start = pt1, end = pt2, strokeWidth = 1f
                        )
                    } else if (isConnectedToSelected) {
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.9f * aspectPulse),
                            start = pt1, end = pt2,
                            strokeWidth = 3f * aspectPulse,
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.05f),
                            start = pt1, end = pt2, strokeWidth = 0.5f
                        )
                    }
                }
            }

            // ── Planet Nodes (Composables) ──
            plottedPlanets.forEach { planet ->
                val tier = clusterTiers[planet.name] ?: 0
                val radius = bodyOrbitRadius(sizePx, tier)
                val p = wheelPoint(center, radius, planet.longitude, ascLongitude)
                
                // Convert canvas center to Compose layout coordinates
                val nodeSizeDp = 44.dp
                
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset { 
                            IntOffset(
                                x = (p.x - (nodeSizeDp.toPx() / 2f)).roundToInt(),
                                y = (p.y - (nodeSizeDp.toPx() / 2f)).roundToInt()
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
                    CelestialNode(
                        planet = planet,
                        size = nodeSizeDp,
                        showGlow = isSelected,
                        showGlyph = true
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Quick Selector ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            plottedPlanets.forEach { planet ->
                val isSelected = selectedPlanet?.name.equals(planet.name, ignoreCase = true)
                val planetColor = Color(getPlanetColor(planet.name))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) planetColor.copy(alpha = 0.15f) else SystemDarkElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 0.5.dp,
                            color = if (isSelected) planetColor else SeparatorColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            onSelectPlanet(if (isSelected) null else planet)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = getPlanetSymbol(planet.name),
                            style = MaterialTheme.typography.labelMedium,
                            color = planetColor,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = planet.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) LabelPrimary else LabelSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
