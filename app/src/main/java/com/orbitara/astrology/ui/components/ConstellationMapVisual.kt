package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentPurple
import kotlin.math.sin

/**
 * Astronomical Constellation Map Visual.
 *
 * Renders real constellation stars, magnitude-based star nodes with diffraction spikes,
 * and animated connecting celestial hairlines over an atmospheric nebula ground.
 */
@Composable
fun ConstellationMapVisual(
    signName: String,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp
) {
    val constellation = remember(signName) { getConstellationData(signName) }

    val infiniteTransition = rememberInfiniteTransition(label = "ConstellationTwinkle")
    val twinklePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "StarTwinkle"
    )

    // Animated line draw progress on first view
    val lineProgress = remember { Animatable(0f) }
    LaunchedEffect(signName) {
        lineProgress.snapTo(0f)
        lineProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF161528),
                        Color(0xFF0D0C18),
                        Color(0xFF080710)
                    )
                )
            )
            .border(0.75.dp, AccentGold.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            val w = this.size.width
            val h = this.size.height

            // ── 1. Faint Background Nebula Cloud ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentPurple.copy(alpha = 0.18f),
                        AccentBlue.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * 0.65f
                )
            )

            // Convert normalized coordinates (0..1) to canvas space
            val starPoints = constellation.stars.map { star ->
                Offset(star.x * w, star.y * h)
            }

            // ── 2. Connecting Constellation Hairlines ──
            val progress = lineProgress.value
            constellation.lines.forEach { (fromIdx, toIdx) ->
                if (fromIdx in starPoints.indices && toIdx in starPoints.indices) {
                    val p1 = starPoints[fromIdx]
                    val p2 = starPoints[toIdx]

                    val currentP2 = Offset(
                        x = p1.x + (p2.x - p1.x) * progress,
                        y = p1.y + (p2.y - p1.y) * progress
                    )

                    drawLine(
                        color = AccentGold.copy(alpha = 0.45f * progress),
                        start = p1,
                        end = currentP2,
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()), 0f)
                    )
                }
            }

            // ── 3. Star Nodes & Diffraction Crosshairs ──
            constellation.stars.forEachIndexed { i, star ->
                val pt = starPoints[i]
                val twinkle = (sin(twinklePhase.toDouble() + (i * 1.8)).toFloat() * 0.25f) + 0.75f
                val baseRadius = (star.magnitudeSize * 1.5f).dp.toPx()

                // Star Glow Halo
                drawCircle(
                    color = star.tint.copy(alpha = 0.25f * twinkle),
                    radius = baseRadius * 2.5f,
                    center = pt
                )

                // Diffraction spikes for major alpha stars
                if (star.isAlpha) {
                    val spikeLen = baseRadius * 3.2f * twinkle
                    drawLine(
                        color = star.tint.copy(alpha = 0.65f * twinkle),
                        start = Offset(pt.x - spikeLen, pt.y),
                        end = Offset(pt.x + spikeLen, pt.y),
                        strokeWidth = 0.9.dp.toPx()
                    )
                    drawLine(
                        color = star.tint.copy(alpha = 0.65f * twinkle),
                        start = Offset(pt.x, pt.y - spikeLen),
                        end = Offset(pt.x, pt.y + spikeLen),
                        strokeWidth = 0.9.dp.toPx()
                    )
                }

                // Core Star Node
                drawCircle(
                    color = star.tint.copy(alpha = 0.95f),
                    radius = baseRadius,
                    center = pt
                )
                drawCircle(
                    color = Color.White,
                    radius = baseRadius * 0.55f,
                    center = pt
                )
            }
        }
    }
}

private data class ConstellationStar(
    val x: Float,
    val y: Float,
    val magnitudeSize: Float,
    val isAlpha: Boolean = false,
    val tint: Color = AccentGold
)

private data class ConstellationData(
    val stars: List<ConstellationStar>,
    val lines: List<Pair<Int, Int>>
)

private fun getConstellationData(signName: String): ConstellationData {
    return when (signName.lowercase()) {
        "aries" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.18f, 0.55f, 2.2f),
                ConstellationStar(0.42f, 0.35f, 3.4f, isAlpha = true, tint = Color(0xFFFFCC80)), // Hamal
                ConstellationStar(0.68f, 0.45f, 2.8f), // Sheratan
                ConstellationStar(0.85f, 0.58f, 2.0f)  // Mesarthim
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3)
        )

        "taurus" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.82f, 0.32f, 3.6f, isAlpha = true, tint = Color(0xFFFF8A65)), // Aldebaran (Red Giant)
                ConstellationStar(0.62f, 0.48f, 2.6f),
                ConstellationStar(0.45f, 0.42f, 2.4f),
                ConstellationStar(0.25f, 0.22f, 2.8f), // Elnath
                ConstellationStar(0.20f, 0.65f, 2.2f), // Tianguan
                ConstellationStar(0.48f, 0.68f, 2.0f),
                ConstellationStar(0.35f, 0.48f, 2.1f)  // Pleiades anchor
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 1 to 5, 2 to 4, 2 to 6)
        )

        "gemini" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.25f, 0.25f, 3.2f, isAlpha = true, tint = Color(0xFFE0F7FA)), // Castor
                ConstellationStar(0.35f, 0.20f, 3.5f, isAlpha = true, tint = Color(0xFFFFE082)), // Pollux
                ConstellationStar(0.32f, 0.45f, 2.4f),
                ConstellationStar(0.48f, 0.42f, 2.4f),
                ConstellationStar(0.40f, 0.72f, 2.6f), // Alhena
                ConstellationStar(0.62f, 0.65f, 2.2f),
                ConstellationStar(0.75f, 0.78f, 2.2f)
            ),
            lines = listOf(0 to 2, 1 to 3, 2 to 3, 2 to 4, 3 to 5, 5 to 6)
        )

        "cancer" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.50f, 0.48f, 2.8f, isAlpha = true), // Asellus Australis
                ConstellationStar(0.50f, 0.32f, 2.4f), // Asellus Borealis
                ConstellationStar(0.22f, 0.22f, 2.2f),
                ConstellationStar(0.78f, 0.75f, 2.6f), // Al Tarf
                ConstellationStar(0.32f, 0.78f, 2.4f)  // Acubens
            ),
            lines = listOf(0 to 1, 1 to 2, 0 to 3, 0 to 4)
        )

        "leo" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.78f, 0.72f, 3.8f, isAlpha = true, tint = Color(0xFFE1F5FE)), // Regulus
                ConstellationStar(0.68f, 0.45f, 2.6f),
                ConstellationStar(0.55f, 0.32f, 3.0f), // Algieba
                ConstellationStar(0.52f, 0.18f, 2.2f),
                ConstellationStar(0.40f, 0.20f, 2.4f),
                ConstellationStar(0.38f, 0.35f, 2.2f),
                ConstellationStar(0.35f, 0.58f, 2.6f), // Zosma
                ConstellationStar(0.18f, 0.45f, 3.2f)  // Denebola
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 2, 2 to 6, 6 to 7, 7 to 0)
        )

        "scorpio" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.35f, 0.38f, 3.8f, isAlpha = true, tint = Color(0xFFFF7043)), // Antares
                ConstellationStar(0.22f, 0.25f, 2.6f), // Graffias
                ConstellationStar(0.18f, 0.38f, 2.4f), // Dschubba
                ConstellationStar(0.20f, 0.50f, 2.2f),
                ConstellationStar(0.45f, 0.52f, 2.6f),
                ConstellationStar(0.55f, 0.68f, 2.8f), // Sargas
                ConstellationStar(0.70f, 0.72f, 2.4f),
                ConstellationStar(0.82f, 0.58f, 3.2f)  // Shaula
            ),
            lines = listOf(1 to 2, 2 to 3, 2 to 0, 0 to 4, 4 to 5, 5 to 6, 6 to 7)
        )

        "sagittarius" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.50f, 0.32f, 3.0f), // Kaus Borealis
                ConstellationStar(0.42f, 0.48f, 2.8f), // Kaus Media
                ConstellationStar(0.45f, 0.70f, 3.4f, isAlpha = true), // Kaus Australis
                ConstellationStar(0.68f, 0.65f, 2.6f), // Ascella
                ConstellationStar(0.72f, 0.42f, 3.2f), // Nunki
                ConstellationStar(0.28f, 0.52f, 2.2f),
                ConstellationStar(0.85f, 0.38f, 2.0f)
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 0, 1 to 5, 4 to 6)
        )

        else -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.20f, 0.30f, 2.4f),
                ConstellationStar(0.38f, 0.22f, 2.8f),
                ConstellationStar(0.55f, 0.45f, 3.6f, isAlpha = true),
                ConstellationStar(0.72f, 0.35f, 2.6f),
                ConstellationStar(0.82f, 0.65f, 2.4f),
                ConstellationStar(0.45f, 0.72f, 2.8f)
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 2)
        )
    }
}
