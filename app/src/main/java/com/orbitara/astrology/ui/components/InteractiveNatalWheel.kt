package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.*

private val ZODIAC_SIGNS = listOf(
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
)

private val ZODIAC_SYMBOLS = listOf(
    "♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓"
)

/**
 * Maps ecliptic longitude to Canvas degrees with Ascendant at 9 o'clock.
 */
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
    (width * 0.34f - tier * width * 0.045f).coerceAtLeast(width * 0.215f)

/**
 * Interactive 3D Natal Chart Wheel with real-time aspect rays,
 * tap targeting, and illuminated celestial geometry.
 */
@Composable
fun InteractiveNatalWheel(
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

    // Anti-collision clustering tiers
    val clusterTiers: Map<String, Int> = remember(plottedPlanets) {
        val tiers = mutableMapOf<String, Int>()
        val placed = mutableListOf<Double>()
        plottedPlanets.sortedBy { it.longitude }.forEach { p ->
            val conflicts = placed.count { lon ->
                val d = abs(p.longitude - lon).let { if (it > 180.0) 360.0 - it else it }
                d < 8.0
            }
            tiers[p.name] = conflicts
            placed += p.longitude
        }
        tiers
    }

    // Gentle pulse animation for selected planet ray
    val infiniteTransition = rememberInfiniteTransition(label = "wheel_glow")
    val aspectPulse by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aspect_pulse"
    )

    Column(modifier = modifier.fillMaxWidth()) {

        // ── 1. The Interactive Wheel Canvas ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(plottedPlanets, clusterTiers, ascLongitude) {
                        detectTapGestures { tapOffset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val hitRadius = size.width * 0.085f

                            var closestPlanet: PlanetPosition? = null
                            var closestDistance = Float.MAX_VALUE

                            for (planet in plottedPlanets) {
                                val planetRadius = bodyOrbitRadius(
                                    size.width.toFloat(), clusterTiers[planet.name] ?: 0
                                )
                                val p = wheelPoint(center, planetRadius, planet.longitude, ascLongitude)
                                val dist = sqrt(
                                    (tapOffset.x - p.x).pow(2) + (tapOffset.y - p.y).pow(2)
                                )
                                if (dist < hitRadius && dist < closestDistance) {
                                    closestDistance = dist
                                    closestPlanet = planet
                                }
                            }

                            haptic.play(HapticFeedbackType.Selection)
                            onSelectPlanet(if (closestPlanet == selectedPlanet) null else closestPlanet)
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = size.width * 0.465f
                val innerRadius = size.width * 0.38f
                val coreRadius = size.width * 0.17f

                // ─── Center Radial Nebula ───
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            AccentPurple.copy(alpha = 0.15f),
                            AccentBlue.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerRadius
                    ),
                    radius = outerRadius,
                    center = center
                )

                // ─── 1. Outer Zodiac Rim ───
                drawCircle(
                    color = AccentGold.copy(alpha = 0.5f),
                    radius = outerRadius + 2f,
                    center = center,
                    style = Stroke(width = 1.5f)
                )
                drawCircle(
                    color = AccentIvory.copy(alpha = 0.3f),
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 1f)
                )

                // ─── 2. 12 Sign Sectors (Fire, Earth, Air, Water) ───
                val signColors = listOf(
                    Color(0xFFE57373).copy(alpha = 0.16f), // Fire (Aries, Leo, Sag)
                    Color(0xFF81C784).copy(alpha = 0.16f), // Earth (Taurus, Virgo, Cap)
                    Color(0xFFFFF176).copy(alpha = 0.16f), // Air (Gemini, Libra, Aqua)
                    Color(0xFF64B5F6).copy(alpha = 0.16f)  // Water (Cancer, Scorpio, Pisces)
                )

                for (sign in 0 until 12) {
                    val elementColor = signColors[sign % 4]
                    val startLongitude = sign * 30.0
                    val startAngle = screenAngleDeg(startLongitude, ascLongitude)

                    // Sector arc
                    drawArc(
                        color = elementColor,
                        startAngle = startAngle - 30f,
                        sweepAngle = 30f,
                        useCenter = false,
                        topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                        size = androidx.compose.ui.geometry.Size(outerRadius * 2f, outerRadius * 2f),
                        style = Stroke(width = outerRadius - innerRadius)
                    )

                    // Cusp divider line
                    val cuspPointOuter = wheelPoint(center, outerRadius + 2f, startLongitude, ascLongitude)
                    val cuspPointInner = wheelPoint(center, innerRadius, startLongitude, ascLongitude)
                    drawLine(
                        color = AccentIvory.copy(alpha = 0.35f),
                        start = cuspPointInner,
                        end = cuspPointOuter,
                        strokeWidth = 1f
                    )

                    // Zodiac Glyph
                    val midSignLongitude = startLongitude + 15.0
                    val glyphPoint = wheelPoint(center, (outerRadius + innerRadius) / 2f, midSignLongitude, ascLongitude)
                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(230, 245, 240, 225)
                            textSize = size.width * 0.038f
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        drawText(
                            ZODIAC_SYMBOLS[sign],
                            glyphPoint.x,
                            glyphPoint.y + paint.textSize * 0.35f,
                            paint
                        )
                    }
                }

                // ─── 3. 12 House Cusps & Core Ring ───
                drawCircle(
                    color = AccentGold.copy(alpha = 0.35f),
                    radius = coreRadius,
                    center = center,
                    style = Stroke(width = 1f)
                )

                for (h in 1..12) {
                    val houseDeg = (h - 1) * 30.0
                    val lineStart = wheelPoint(center, coreRadius, houseDeg, ascLongitude)
                    val lineEnd = wheelPoint(center, innerRadius, houseDeg, ascLongitude)
                    val isAngle = h in listOf(1, 4, 7, 10)

                    drawLine(
                        color = if (isAngle) AccentGold.copy(alpha = 0.7f) else SeparatorColor.copy(alpha = 0.5f),
                        start = lineStart,
                        end = lineEnd,
                        strokeWidth = if (isAngle) 1.5f else 0.8f
                    )

                    // House Number
                    val houseMidDeg = houseDeg + 15.0
                    val houseNumPoint = wheelPoint(center, coreRadius * 1.35f, houseMidDeg, ascLongitude)
                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply {
                            color = if (isAngle) android.graphics.Color.argb(200, 230, 185, 128)
                                    else android.graphics.Color.argb(120, 200, 200, 200)
                            textSize = size.width * 0.024f
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        drawText("$h", houseNumPoint.x, houseNumPoint.y + paint.textSize * 0.35f, paint)
                    }
                }

                // ─── 4. GEOMETRIC ASPECT RAYS (Center Web) ───
                allAspects.forEach { aspect ->
                    val isConnectedToSelected = selectedPlanet != null && (
                        aspect.planet1.name.equals(selectedPlanet.name, ignoreCase = true) ||
                        aspect.planet2.name.equals(selectedPlanet.name, ignoreCase = true)
                    )

                    val p1Radius = bodyOrbitRadius(size.width, clusterTiers[aspect.planet1.name] ?: 0)
                    val p2Radius = bodyOrbitRadius(size.width, clusterTiers[aspect.planet2.name] ?: 0)
                    val pt1 = wheelPoint(center, p1Radius, aspect.planet1.longitude, ascLongitude)
                    val pt2 = wheelPoint(center, p2Radius, aspect.planet2.longitude, ascLongitude)

                    val baseAspectColor = Color(aspect.type.colorHex)

                    if (selectedPlanet == null) {
                        // Subtle ambient aspect line
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.22f),
                            start = pt1,
                            end = pt2,
                            strokeWidth = 1.2f,
                            cap = StrokeCap.Round
                        )
                    } else if (isConnectedToSelected) {
                        // Glowing illuminated aspect ray
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.85f * aspectPulse),
                            start = pt1,
                            end = pt2,
                            strokeWidth = 2.4f * aspectPulse,
                            cap = StrokeCap.Round
                        )

                        // Aspect symbol badge at midpoint
                        val midX = (pt1.x + pt2.x) / 2f
                        val midY = (pt1.y + pt2.y) / 2f
                        drawCircle(
                            color = Color(0xFF0C0A1A),
                            radius = size.width * 0.024f,
                            center = Offset(midX, midY)
                        )
                        drawCircle(
                            color = baseAspectColor.copy(alpha = 0.8f),
                            radius = size.width * 0.024f,
                            center = Offset(midX, midY),
                            style = Stroke(width = 1f)
                        )
                        drawContext.canvas.nativeCanvas.apply {
                            val paint = android.graphics.Paint().apply {
                                color = android.graphics.Color.WHITE
                                textSize = size.width * 0.026f
                                textAlign = android.graphics.Paint.Align.CENTER
                                isAntiAlias = true
                            }
                            drawText(
                                aspect.type.symbol,
                                midX,
                                midY + paint.textSize * 0.35f,
                                paint
                            )
                        }
                    } else {
                        // Dimmed out non-connected ray
                        drawLine(
                            color = baseAspectColor.copy(alpha = 0.05f),
                            start = pt1,
                            end = pt2,
                            strokeWidth = 0.8f
                        )
                    }
                }

                // ─── 5. Plotted Planet Nodes ───
                plottedPlanets.forEach { planet ->
                    val isSelected = selectedPlanet?.name.equals(planet.name, ignoreCase = true)
                    val tier = clusterTiers[planet.name] ?: 0
                    val radius = bodyOrbitRadius(size.width, tier)
                    val p = wheelPoint(center, radius, planet.longitude, ascLongitude)
                    val planetColor = Color(getPlanetColor(planet.name))

                    val nodeRadius = if (isSelected) size.width * 0.038f else size.width * 0.028f

                    // Selection / focus halo
                    if (isSelected) {
                        drawCircle(
                            color = planetColor.copy(alpha = 0.35f * aspectPulse),
                            radius = nodeRadius * 1.8f * aspectPulse,
                            center = p
                        )
                        drawCircle(
                            color = AccentGold.copy(alpha = 0.8f),
                            radius = nodeRadius * 1.3f,
                            center = p,
                            style = Stroke(width = 1.5f)
                        )
                    }

                    // Body circle
                    drawCircle(
                        color = Color(0xFF0F0D1C),
                        radius = nodeRadius,
                        center = p
                    )
                    drawCircle(
                        color = planetColor,
                        radius = nodeRadius,
                        center = p,
                        style = Stroke(width = if (isSelected) 2f else 1.2f)
                    )

                    // Glyph
                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(245, 255, 255, 255)
                            textSize = if (isSelected) size.width * 0.034f else size.width * 0.026f
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        drawText(
                            getPlanetSymbol(planet.name),
                            p.x,
                            p.y + paint.textSize * 0.35f,
                            paint
                        )
                    }
                }

                // ─── 6. Ascendant Indicator (9 o'clock) ───
                val ascPoint = wheelPoint(center, outerRadius + 14f, ascLongitude, ascLongitude)
                drawContext.canvas.nativeCanvas.apply {
                    val paint = android.graphics.Paint().apply {
                        color = android.graphics.Color.argb(240, 230, 185, 128)
                        textSize = size.width * 0.028f
                        isFakeBoldText = true
                        textAlign = android.graphics.Paint.Align.CENTER
                        isAntiAlias = true
                    }
                    drawText("ASC", ascPoint.x, ascPoint.y + paint.textSize * 0.35f, paint)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── 2. Horizontal Planet Quick-Selector Row ──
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
                        .background(if (isSelected) planetColor.copy(alpha = 0.22f) else SystemDarkElevated)
                        .border(
                            width = if (isSelected) 1.5.dp else 0.5.dp,
                            color = if (isSelected) planetColor else SeparatorColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            onSelectPlanet(if (isSelected) null else planet)
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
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
