package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.*

private val ZODIAC_GLYPHS = listOf(
    "♈︎", "♉︎", "♊︎", "♋︎", "♌︎", "♍︎",
    "♎︎", "♏︎", "♐︎", "♑︎", "♒︎", "♓︎"
)

private val ZODIAC_NAMES = listOf(
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces"
)

private fun getCelestialGlyph(name: String): String = when (name.lowercase().trim()) {
    "sun" -> "☉"
    "moon" -> "☽"
    "mercury" -> "☿"
    "venus" -> "♀"
    "mars" -> "♂"
    "jupiter" -> "♃"
    "saturn" -> "♄"
    "uranus" -> "♅"
    "neptune" -> "♆"
    "pluto" -> "♇"
    "rahu", "north node" -> "☊"
    "ketu", "south node" -> "☋"
    "ascendant", "asc" -> "AC"
    else -> name.take(2).uppercase()
}

/**
 * Curated luxury metallic tones — eliminating childish neon rainbow clashes.
 * Adapts between luminous starlight metallics (Dark) and rich mineral pigments (Light).
 */
private fun getCuratedPlanetTone(name: String, isDark: Boolean = true): Color = if (isDark) {
    when (name.lowercase().trim()) {
        "sun" -> Color(0xFFE2C992)      // Champagne Gold
        "moon" -> Color(0xFFEAE6E1)     // Silver Pearl
        "mercury" -> Color(0xFFC5C3D1)  // Muted Platinum
        "venus" -> Color(0xFFE5B8AE)    // Rose Gold
        "mars" -> Color(0xFFDCA196)     // Warm Terracotta
        "jupiter" -> Color(0xFFE0B97D)  // Warm Amber
        "saturn" -> Color(0xFFB8A995)   // Muted Bronze
        "uranus" -> Color(0xFFA8C5D8)   // Celestial Ice
        "neptune" -> Color(0xFF96AFD1)  // Deep Azure
        "pluto" -> Color(0xFFA797A8)    // Smoky Quartz
        "rahu", "north node" -> Color(0xFFC2BEC7) // Stardust
        "ketu", "south node" -> Color(0xFFC2BEC7)
        "ascendant", "asc" -> Color(0xFFE2C992)
        else -> Color(0xFFD8D4CE)
    }
} else {
    when (name.lowercase().trim()) {
        "sun" -> Color(0xFF9A7B38)      // Rich Bronze Gold
        "moon" -> Color(0xFF3E4A5B)     // Deep Celestial Slate
        "mercury" -> Color(0xFF1F606A)  // Deep Oceanic Teal
        "venus" -> Color(0xFF943D4E)    // Deep Dusty Rose
        "mars" -> Color(0xFFA83824)     // Rich Terracotta Rust
        "jupiter" -> Color(0xFF8A5B10)  // Rich Solar Bronze
        "saturn" -> Color(0xFF5E4920)   // Antique Deep Bronze
        "uranus" -> Color(0xFF1E5B6A)   // Deep Aquamarine Slate
        "neptune" -> Color(0xFF1C3F73)  // Deep Azure
        "pluto" -> Color(0xFF522E4B)    // Deep Smoky Plum
        "rahu", "north node" -> Color(0xFF523D6B) // Deep Amethyst
        "ketu", "south node" -> Color(0xFF523D6B)
        "ascendant", "asc" -> Color(0xFF735620)
        else -> Color(0xFF57534E)
    }
}

/**
 * Maps ecliptic longitude onto circular astrolabe coordinates.
 * Standard astrological orientation: Ascendant at Eastern Horizon (9 o'clock),
 * counter-clockwise sign advancement.
 */
private fun wheelPoint(center: Offset, radius: Float, longitude: Double, ascLongitude: Double): Offset {
    val relativeAngle = (longitude - ascLongitude + 360.0) % 360.0
    val rad = Math.toRadians(180.0 - relativeAngle)
    return Offset(
        (center.x + radius * cos(rad)).toFloat(),
        (center.y + radius * sin(rad)).toFloat()
    )
}

/**
 * Museum-Grade Handcrafted 360° Astrolabe Wheel & Non-Congested Planet Details.
 *
 * Built from scratch with:
 * - Handcrafted vector celestial glyphs (☉ ☽ ☿ ♀ ♂ ♃ ♄) in a cohesive champagne metallic palette
 * - Non-overlapping multi-track orbital collision resolution
 * - Living brass rim sweep sheen & animated aspect chords
 * - Self-contained, non-overflowing iOS inspector card below the wheel
 * - Responsive 12-house and planet exploration modes
 */
@Composable
fun DimensionalAstrolabe(
    natalChart: NatalChartData,
    selectedPlanet: PlanetPosition?,
    onSelectPlanet: (PlanetPosition?) -> Unit,
    selectedHouse: Int? = null,
    onSelectHouse: (Int?) -> Unit = {},
    onAskOracle: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    showInlineDetail: Boolean = true,
) {
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPolicy.current
    val colors = OrbitaraTheme.colors
    val isDark = colors.isDark
    var inspectorMode by remember { mutableIntStateOf(if (selectedHouse != null) 1 else 0) }

    val ascLongitude = remember(natalChart) { natalChart.ascendantLongitudeOrNull() ?: 0.0 }
    val plottedPlanets = remember(natalChart) { natalChart.plottableBodies() }

    // Intelligent 3-track anti-collision radial layout
    val planetRadiiOffsets: Map<String, Float> = remember(plottedPlanets) {
        val offsets = mutableMapOf<String, Float>()
        val sorted = plottedPlanets.sortedBy { it.longitude }
        for (i in sorted.indices) {
            val current = sorted[i]
            val usedTracks = mutableSetOf<Float>()
            for (j in 0 until i) {
                val other = sorted[j]
                var d = abs(current.longitude - other.longitude)
                if (d > 180.0) d = 360.0 - d
                if (d < 26.0) {
                    offsets[other.name]?.let { usedTracks.add(it) }
                }
            }
            val candidateTracks = listOf(0f, 20f, -20f)
            val chosen = candidateTracks.firstOrNull { it !in usedTracks }
                ?: if (i % 2 == 0) 20f else -20f
            offsets[current.name] = chosen
        }
        offsets
    }

    // Subtle Astrolabe Metallic Sweep Sheen Animation
    val infiniteTransition = rememberInfiniteTransition(label = "AstrolabeMotion")
    val sweepSheenAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SweepSheen"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // =========================================================
        // 1. THE 360° SACRED ASTROLABE WHEEL (CANVAS + NODES)
        // =========================================================
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val sizePx = constraints.maxWidth.toFloat()
            val center = Offset(sizePx / 2f, sizePx / 2f)

            val outerRadius = sizePx * 0.435f
            val zodiacInnerRadius = sizePx * 0.355f
            val planetTrackRadius = sizePx * 0.255f
            val houseInnerRadius = sizePx * 0.155f
            val hubRadius = sizePx * 0.035f

            Canvas(modifier = Modifier.fillMaxSize()) {
                // ── Background Adaptive Glass Disc (Obsidian in Dark, Solar Parchment in Light) ──
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (isDark) listOf(
                            Color(0xFF14131C),
                            Color(0xFF0C0B12),
                            Color(0xFF060609)
                        ) else listOf(
                            Color(0xFFFFFDF8),
                            Color(0xFFF7F2E7),
                            Color(0xFFEFE7D5)
                        ),
                        center = center,
                        radius = outerRadius
                    ),
                    radius = outerRadius,
                    center = center
                )

                // ── Shimmering Astrolabe Brass Outer Rim ──
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = if (isDark) listOf(
                            AccentGold.copy(alpha = 0.85f),
                            AccentIvory.copy(alpha = 0.30f),
                            AccentGold.copy(alpha = 0.75f),
                            AccentGold.copy(alpha = 0.25f),
                            AccentGold.copy(alpha = 0.85f)
                        ) else listOf(
                            Color(0xFF8C6826).copy(alpha = 0.90f),
                            Color(0xFF735620).copy(alpha = 0.40f),
                            Color(0xFF9A7B38).copy(alpha = 0.85f),
                            Color(0xFF8C6826).copy(alpha = 0.35f),
                            Color(0xFF8C6826).copy(alpha = 0.90f)
                        ),
                        center = center
                    ),
                    radius = outerRadius,
                    center = center,
                    style = Stroke(1.2.dp.toPx())
                )

                // Secondary Concentric Rim Wire
                drawCircle(
                    color = if (isDark) AccentGold.copy(alpha = 0.20f) else Color(0xFF8C6826).copy(alpha = 0.30f),
                    radius = outerRadius - 2.dp.toPx(),
                    center = center,
                    style = Stroke(0.5.dp.toPx())
                )

                // Zodiac Ring Divider
                drawCircle(
                    color = if (isDark) AccentGold.copy(alpha = 0.35f) else Color(0xFF8C6826).copy(alpha = 0.50f),
                    radius = zodiacInnerRadius,
                    center = center,
                    style = Stroke(0.8.dp.toPx())
                )

                // Planet Orbital Guideline
                drawCircle(
                    color = if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF1C1917).copy(alpha = 0.08f),
                    radius = planetTrackRadius,
                    center = center,
                    style = Stroke(0.6.dp.toPx())
                )

                // House Boundary Ring
                drawCircle(
                    color = if (isDark) AccentGold.copy(alpha = 0.22f) else Color(0xFF8C6826).copy(alpha = 0.40f),
                    radius = houseInnerRadius,
                    center = center,
                    style = Stroke(0.6.dp.toPx())
                )

                // ── Aspect Rays (Harmonic Sacred Geometry) ──
                if (selectedPlanet != null) {
                    plottedPlanets.filter { it.name != selectedPlanet.name }.forEach { other ->
                        var diff = abs(selectedPlanet.longitude - other.longitude)
                        if (diff > 180.0) diff = 360.0 - diff

                        val aspectColor = when {
                            abs(diff - 180.0) <= 8.0 -> if (isDark) Color(0xFFDCA196) else Color(0xFFA83824) // Opposition
                            abs(diff - 90.0) <= 7.0  -> if (isDark) Color(0xFFE0B97D) else Color(0xFF8A5B10) // Square
                            abs(diff - 120.0) <= 8.0 -> if (isDark) Color(0xFF96AFD1) else Color(0xFF1C3F73) // Trine
                            abs(diff - 60.0) <= 6.0  -> if (isDark) Color(0xFF8AE0AA) else Color(0xFF2E7D4E) // Sextile
                            diff <= 8.0              -> if (isDark) AccentGold else Color(0xFF735620)         // Conjunction
                            else -> null
                        }

                        if (aspectColor != null) {
                            val p1 = wheelPoint(center, houseInnerRadius, selectedPlanet.longitude, ascLongitude)
                            val p2 = wheelPoint(center, houseInnerRadius, other.longitude, ascLongitude)

                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        aspectColor.copy(alpha = 0.30f),
                                        aspectColor.copy(alpha = 0.90f),
                                        aspectColor.copy(alpha = 0.30f)
                                    ),
                                    start = p1,
                                    end = p2
                                ),
                                start = p1,
                                end = p2,
                                strokeWidth = 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )

                            drawCircle(
                                color = aspectColor,
                                radius = 2.dp.toPx(),
                                center = p2
                            )
                        }
                    }
                } else {
                    // Ambient Whisper Geometry: Subtle harmonious trines & sextiles
                    for (i in 0 until plottedPlanets.size.coerceAtMost(5)) {
                        for (j in i + 1 until plottedPlanets.size.coerceAtMost(5)) {
                            val p1 = plottedPlanets[i]
                            val p2 = plottedPlanets[j]
                            var diff = abs(p1.longitude - p2.longitude)
                            if (diff > 180.0) diff = 360.0 - diff
                            if (abs(diff - 120.0) <= 8.0 || abs(diff - 60.0) <= 6.0) {
                                val pt1 = wheelPoint(center, houseInnerRadius, p1.longitude, ascLongitude)
                                val pt2 = wheelPoint(center, houseInnerRadius, p2.longitude, ascLongitude)
                                drawLine(
                                    color = if (isDark) AccentGold.copy(alpha = 0.07f) else Color(0xFF8C6826).copy(alpha = 0.12f),
                                    start = pt1,
                                    end = pt2,
                                    strokeWidth = 0.6.dp.toPx()
                                )
                            }
                        }
                    }
                }

                // ── 12 Zodiac Houses, Degree Ticks & Astronomical Glyphs ──
                val glyphPaint = android.graphics.Paint().apply {
                    color = if (isDark) {
                        android.graphics.Color.argb(220, 226, 201, 146) // AccentGold
                    } else {
                        android.graphics.Color.argb(230, 115, 86, 32) // #735620 Warm Rich Bronze
                    }
                    textSize = (sizePx * 0.038f).coerceAtLeast(11f)
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }

                for (sign in 0 until 12) {
                    val startLongitude = sign * 30.0
                    val cuspPointOuter = wheelPoint(center, outerRadius, startLongitude, ascLongitude)
                    val cuspPointInner = wheelPoint(center, zodiacInnerRadius, startLongitude, ascLongitude)
                    val houseCuspInner = wheelPoint(center, houseInnerRadius, startLongitude, ascLongitude)

                    // Sign Boundary Ray
                    drawLine(
                        color = if (isDark) AccentGold.copy(alpha = 0.35f) else Color(0xFF8C6826).copy(alpha = 0.50f),
                        start = cuspPointInner,
                        end = cuspPointOuter,
                        strokeWidth = 0.8f
                    )

                    // Inner House Radial Divider
                    drawLine(
                        color = if (isDark) Color.White.copy(alpha = 0.05f) else Color(0xFF1C1917).copy(alpha = 0.07f),
                        start = houseCuspInner,
                        end = cuspPointInner,
                        strokeWidth = 0.5f
                    )

                    // 5° and 15° Intermediate Degree Ticks
                    for (deg in 5 until 30 step 5) {
                        val tickLon = startLongitude + deg
                        val tickLen = if (deg == 15) 5.dp.toPx() else 3.dp.toPx()
                        val tickOuter = wheelPoint(center, outerRadius, tickLon, ascLongitude)
                        val tickInner = wheelPoint(center, outerRadius - tickLen, tickLon, ascLongitude)
                        drawLine(
                            color = if (isDark) AccentGold.copy(alpha = if (deg == 15) 0.40f else 0.18f) else Color(0xFF8C6826).copy(alpha = if (deg == 15) 0.45f else 0.22f),
                            start = tickInner,
                            end = tickOuter,
                            strokeWidth = 0.5f
                        )
                    }

                    // Zodiac Glyph
                    val midSignLongitude = startLongitude + 15.0
                    val glyphPoint = wheelPoint(center, (outerRadius + zodiacInnerRadius) / 2f, midSignLongitude, ascLongitude)
                    if (!glyphPoint.x.isNaN() && !glyphPoint.y.isNaN()) {
                        drawContext.canvas.nativeCanvas.drawText(
                            ZODIAC_GLYPHS[sign % 12],
                            glyphPoint.x,
                            glyphPoint.y + glyphPaint.textSize * 0.35f,
                            glyphPaint
                        )
                    }
                }

                // ── Delicate Lead Lines for Staggered Planets ──
                plottedPlanets.forEach { planet ->
                    val offsetVal = planetRadiiOffsets[planet.name] ?: 0f
                    if (offsetVal != 0f) {
                        val pEcliptic = wheelPoint(center, planetTrackRadius, planet.longitude, ascLongitude)
                        val pNode = wheelPoint(center, planetTrackRadius + offsetVal.dp.toPx(), planet.longitude, ascLongitude)
                        drawLine(
                            color = if (isDark) AccentGold.copy(alpha = 0.30f) else Color(0xFF8C6826).copy(alpha = 0.45f),
                            start = pNode,
                            end = pEcliptic,
                            strokeWidth = 0.6.dp.toPx()
                        )
                        drawCircle(
                            color = if (isDark) AccentGold.copy(alpha = 0.60f) else Color(0xFF8C6826).copy(alpha = 0.75f),
                            radius = 1.2.dp.toPx(),
                            center = pEcliptic
                        )
                    }
                }

                // ── Astrolabe Center Pivot (Earth / Observer Hub) ──
                drawCircle(
                    color = if (isDark) Color(0xFF0F0E17) else Color(0xFFF7F2E7),
                    radius = hubRadius,
                    center = center
                )
                drawCircle(
                    color = if (isDark) AccentGold.copy(alpha = 0.45f) else Color(0xFF735620).copy(alpha = 0.75f),
                    radius = hubRadius,
                    center = center,
                    style = Stroke(0.8.dp.toPx())
                )
                drawCircle(
                    color = if (isDark) AccentGold else Color(0xFF735620),
                    radius = 2.dp.toPx(),
                    center = center
                )
            }

            // ── Handcrafted Vector Planet Tokens (Non-overlapping, Touch Target 44dp) ──
            val density = LocalDensity.current
            val tokenSizeDp = 24.dp
            val hitTargetDp = 38.dp
            val hitTargetPx = with(density) { hitTargetDp.toPx() }

            plottedPlanets.forEach { planet ->
                val offsetVal = planetRadiiOffsets[planet.name] ?: 0f
                val offsetPx = with(density) { offsetVal.dp.toPx() }
                val radius = planetTrackRadius + offsetPx
                val p = wheelPoint(center, radius, planet.longitude, ascLongitude)

                val maxOffset = (sizePx - hitTargetPx).coerceAtLeast(0f)
                val rawX = (p.x - (hitTargetPx / 2f)).takeIf { !it.isNaN() && !it.isInfinite() } ?: 0f
                val rawY = (p.y - (hitTargetPx / 2f)).takeIf { !it.isNaN() && !it.isInfinite() } ?: 0f
                val safeX = rawX.coerceIn(0f, maxOffset)
                val safeY = rawY.coerceIn(0f, maxOffset)

                val isSelected = selectedPlanet?.name.equals(planet.name, ignoreCase = true)
                val anySelected = selectedPlanet != null
                val planetColor = getCuratedPlanetTone(planet.name, isDark)

                val tokenScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.22f else 1.0f,
                    animationSpec = if (motion.reduceMotion) snap() else tween(
                        durationMillis = 200,
                        easing = FastOutSlowInEasing
                    ),
                    label = "tokenScale"
                )

                val tokenAlpha by animateFloatAsState(
                    targetValue = if (anySelected && !isSelected) 0.45f else 1.0f,
                    animationSpec = tween(250),
                    label = "tokenAlpha"
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(hitTargetDp)
                        .offset {
                            IntOffset(x = safeX.roundToInt(), y = safeY.roundToInt())
                        }
                        .clickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) {
                            haptic.play(HapticFeedbackType.Selection)
                            onSelectPlanet(if (isSelected) null else planet)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = tokenScale
                                scaleY = tokenScale
                            }
                            .size(tokenSizeDp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF13121C).copy(alpha = tokenAlpha) else Color(0xFFFFFFFF).copy(alpha = tokenAlpha))
                            .border(
                                width = if (isSelected) 1.2.dp else 0.7.dp,
                                color = if (isSelected) (if (isDark) AccentGold else Color(0xFF735620)) else planetColor.copy(alpha = (if (isDark) 0.55f else 0.75f) * tokenAlpha),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = getCelestialGlyph(planet.name),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) (if (isDark) AccentGold else Color(0xFF735620)) else planetColor.copy(alpha = tokenAlpha),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )

                        // Micro Retrograde indicator
                        if (planet.isRetrograde) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 1.dp, y = (-1).dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isDark) Color(0xFF201D2E) else Color(0xFFF1ECE1))
                                    .border(0.4.dp, if (isDark) Color.White.copy(alpha = 0.6f) else Color(0xFF1C1917).copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "℞",
                                    fontSize = 6.sp,
                                    color = if (isDark) Color.White else Color(0xFF1C1917),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // =========================================================
        // 2. SLEEK INTERACTIVE PLANET / HOUSE INSPECTOR CARD
        // =========================================================
        if (showInlineDetail) {
            AnimatedContent(
                targetState = selectedPlanet,
                transitionSpec = {
                    (fadeIn(tween(250)) + slideInVertically(tween(250)) { it / 4 })
                        .togetherWith(fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 })
                },
                label = "AstrolabeInspector"
            ) { planet ->
                if (planet != null) {
                    val pColor = getCuratedPlanetTone(planet.name, isDark)
                    val insight = PlanetHouseInterpretations.getInsight(planet.name, planet.house)
                    val dignity = AspectEngine.getPlanetDignity(planet)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(CardBackgroundElevated)
                            .border(0.7.dp, pColor.copy(alpha = if (isDark) 0.45f else 0.65f), RoundedCornerShape(18.dp))
                            .padding(14.dp)
                    ) {
                        Column {
                            // Top Row: Glyph + Title + Degree + Close Button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(pColor.copy(alpha = if (isDark) 0.15f else 0.12f))
                                            .border(0.8.dp, pColor.copy(alpha = if (isDark) 0.5f else 0.65f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = getCelestialGlyph(planet.name),
                                            fontSize = 15.sp,
                                            color = pColor,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "${planet.name.uppercase()} IN ${planet.rasiName.uppercase()}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = LabelPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "${planet.degree} · House ${planet.house} · ${dignity.split("(").firstOrNull()?.trim() ?: "Direct"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = pColor,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        haptic.play(HapticFeedbackType.Light)
                                        onSelectPlanet(null)
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss",
                                        tint = LabelSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Core Interpretation
                            Text(
                                text = insight.prediction.ifBlank { insight.title },
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (onAskOracle != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f))
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Medium)
                                            onAskOracle("Tell me more about ${planet.name} in ${planet.rasiName} in my ${planet.house}th house.")
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = if (isDark) AccentGold else Color(0xFF735620),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Ask Orba about ${planet.name}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDark) AccentGold else Color(0xFF735620),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Quiet luxury breathing space when no planet is selected — zero visual contention
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // =========================================================
        // 3. MINIMALIST SEGMENTED TOGGLE (PLANETS / HOUSES)
        // =========================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (inspectorMode == 0) "CELESTIAL PLACEMENTS" else "ASTROLOGICAL HOUSES",
                style = OrbitaraEyebrow,
                color = LabelTertiary,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.04f))
                    .padding(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (inspectorMode == 0) (if (isDark) AccentGold.copy(alpha = 0.20f) else Color(0xFF9A7B38).copy(alpha = 0.15f)) else Color.Transparent)
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            inspectorMode = 0
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "PLANETS",
                        style = OrbitaraTechnical,
                        color = if (inspectorMode == 0) (if (isDark) AccentGold else Color(0xFF735620)) else LabelSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (inspectorMode == 1) (if (isDark) AccentGold.copy(alpha = 0.20f) else Color(0xFF9A7B38).copy(alpha = 0.15f)) else Color.Transparent)
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            inspectorMode = 1
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "HOUSES",
                        style = OrbitaraTechnical,
                        color = if (inspectorMode == 1) (if (isDark) AccentGold else Color(0xFF735620)) else LabelSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Horizontal Capsule Selector Bar
        if (inspectorMode == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                plottedPlanets.forEach { planet ->
                    val isSelected = selectedPlanet?.name.equals(planet.name, ignoreCase = true)
                    val planetColor = getCuratedPlanetTone(planet.name, isDark)

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) CardBackgroundElevated else if (isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.03f))
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) (if (isDark) AccentGold else Color(0xFF735620)) else if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                onSelectPlanet(if (isSelected) null else planet)
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = getCelestialGlyph(planet.name),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) (if (isDark) AccentGold else Color(0xFF735620)) else planetColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = planet.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) LabelPrimary else LabelSecondary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }
        } else {
            val isPro = SubscriptionManager.isProUser.value || SubscriptionManager.hasNatalChartAccess
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (h in 1..12) {
                    val isLocked = h > 5 && !isPro
                    val isSelected = selectedHouse == h
                    val houseTitle = AspectEngine.getHouseDomainTitle(h).split(",").firstOrNull()?.trim() ?: "House $h"

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) CardBackgroundElevated else if (isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.03f))
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) (if (isDark) AccentGold else Color(0xFF735620)) else if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                if (isLocked) {
                                    haptic.play(HapticFeedbackType.Warning)
                                    SubscriptionManager.showPaywall(PaywallContext.FeatureGate("House $h Analysis"))
                                } else {
                                    haptic.play(HapticFeedbackType.Selection)
                                    onSelectHouse(if (isSelected) null else h)
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isLocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Pro required",
                                    tint = if (isDark) StardustGold else Color(0xFF9A7B38),
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                            }
                            Text(
                                text = "H$h",
                                style = OrbitaraTechnical,
                                color = if (isSelected) (if (isDark) AccentGold else Color(0xFF735620)) else if (isLocked) (if (isDark) StardustGold else Color(0xFF9A7B38)) else LabelPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = houseTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) (if (isDark) AccentGold else Color(0xFF735620)) else if (isLocked) LabelTertiary else LabelSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
