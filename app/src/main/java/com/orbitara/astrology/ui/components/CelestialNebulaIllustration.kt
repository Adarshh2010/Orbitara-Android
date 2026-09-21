package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.StardustGold
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural Celestial Deep Universe Nebula Viewport.
 *
 * Bespoke, zero-watermark astronomical cosmos:
 * - Dual counter-rotating harmonic nebular gas vortexes
 * - Luminous protostellar core with starlight flare
 * - Sacred astronomical coordinate armillary ring
 * - Twinkling celestial starfield matrix
 */
@Composable
fun CelestialNebulaIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp
) {
    val isDark = OrbitaraTheme.colors.isDark

    val infiniteTransition = rememberInfiniteTransition(label = "procedural_nebula_motion")

    // Slow clockwise armillary rotation
    val armillaryRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(42000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "armillary_rotation"
    )

    // Counter-clockwise cosmic gas drift
    val nebulaSwirl by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nebula_swirl"
    )

    // Breathing starlight aura
    val stellarBreath by infiniteTransition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stellar_breath"
    )

    val corePulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "core_pulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // ── 1. Cosmic Atmosphere & Sacred Armillary Rings ──
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = (this.size.minDimension / 2f) * stellarBreath

            // Deep cosmic starlight glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF7E57C2).copy(alpha = if (isDark) 0.30f else 0.20f),
                        AccentGold.copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Outer Astrolabe Coordinate Ring with cardinal markers
            rotate(armillaryRotation, pivot = center) {
                drawCircle(
                    color = StardustGold.copy(alpha = 0.35f),
                    radius = this.size.minDimension / 2f * 0.95f,
                    style = Stroke(
                        width = 0.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()), 0f)
                    )
                )

                // Cardinal direction ticks
                for (i in 0 until 12) {
                    val angle = (i * 30f) * (Math.PI / 180f)
                    val isCardinal = i % 3 == 0
                    val outerR = this.size.minDimension / 2f * 0.95f
                    val tickLen = if (isCardinal) 6.dp.toPx() else 3.dp.toPx()
                    val innerR = outerR - tickLen

                    val startX = center.x + (innerR * cos(angle)).toFloat()
                    val startY = center.y + (innerR * sin(angle)).toFloat()
                    val endX = center.x + (outerR * cos(angle)).toFloat()
                    val endY = center.y + (outerR * sin(angle)).toFloat()

                    drawLine(
                        color = if (isCardinal) StardustGold else StardustGold.copy(alpha = 0.4f),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = if (isCardinal) 1.5.dp.toPx() else 0.8.dp.toPx()
                    )
                }
            }
        }

        // ── 2. Procedural Deep Universe Cosmos Portal ──
        val cosmosSize = size * 0.74f
        Box(
            modifier = Modifier
                .size(cosmosSize)
                .clip(CircleShape)
                .border(
                    width = 1.4.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            StardustGold,
                            Color(0xFFC084FC),
                            Color(0xFFFFD54F),
                            Color(0xFF818CF8),
                            StardustGold
                        )
                    ),
                    shape = CircleShape
                )
                .background(Color(0xFF07050E)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(cosmosSize)) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val cRadius = this.size.minDimension / 2f

                // Deep space background gradient
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF1E1435),
                            Color(0xFF120B22),
                            Color(0xFF07050E)
                        ),
                        center = center,
                        radius = cRadius
                    ),
                    radius = cRadius,
                    center = center
                )

                // Swirling nebular gas arms (primary violet-gold)
                rotate(nebulaSwirl, pivot = center) {
                    val gasCount = 4
                    for (i in 0 until gasCount) {
                        val angle = (i * (360f / gasCount)) * (Math.PI / 180f)
                        val gasRadius = cRadius * 0.65f
                        val gasX = center.x + (gasRadius * cos(angle) * 0.45f).toFloat()
                        val gasY = center.y + (gasRadius * sin(angle) * 0.45f).toFloat()

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    if (i % 2 == 0) Color(0xFF9C27B0).copy(alpha = 0.45f)
                                    else Color(0xFFFFB300).copy(alpha = 0.35f),
                                    Color.Transparent
                                ),
                                center = Offset(gasX, gasY),
                                radius = cRadius * 0.55f
                            ),
                            radius = cRadius * 0.55f,
                            center = Offset(gasX, gasY)
                        )
                    }
                }

                // Counter nebular gas arms (stardust amber & cyan)
                rotate(armillaryRotation * 0.8f, pivot = center) {
                    val counterCount = 3
                    for (i in 0 until counterCount) {
                        val angle = (i * (360f / counterCount) + 45f) * (Math.PI / 180f)
                        val gasRadius = cRadius * 0.50f
                        val gasX = center.x + (gasRadius * cos(angle) * 0.40f).toFloat()
                        val gasY = center.y + (gasRadius * sin(angle) * 0.40f).toFloat()

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF38BDF8).copy(alpha = 0.25f),
                                    Color.Transparent
                                ),
                                center = Offset(gasX, gasY),
                                radius = cRadius * 0.45f
                            ),
                            radius = cRadius * 0.45f,
                            center = Offset(gasX, gasY)
                        )
                    }
                }

                // Scattered Twinkling Stars
                val starPositions = listOf(
                    Offset(0.25f, 0.30f) to 1.5f,
                    Offset(0.70f, 0.22f) to 2.0f,
                    Offset(0.82f, 0.65f) to 1.8f,
                    Offset(0.35f, 0.80f) to 1.2f,
                    Offset(0.18f, 0.60f) to 2.2f,
                    Offset(0.60f, 0.78f) to 1.6f,
                    Offset(0.40f, 0.18f) to 1.4f,
                    Offset(0.85f, 0.38f) to 1.5f,
                    Offset(0.20f, 0.40f) to 1.7f
                )

                for ((relPos, starSize) in starPositions) {
                    val starCenter = Offset(relPos.x * this.size.width, relPos.y * this.size.height)
                    drawCircle(
                        color = Color.White.copy(alpha = (0.5f + 0.5f * stellarBreath).coerceIn(0.4f, 1f)),
                        radius = starSize.dp.toPx() * stellarBreath,
                        center = starCenter
                    )
                }

                // Luminous Protostellar Central Core
                val coreRadius = (cRadius * 0.30f) * corePulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White,
                            Color(0xFFFFF176).copy(alpha = 0.90f),
                            Color(0xFFFFB300).copy(alpha = 0.60f),
                            Color(0xFFAB47BC).copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = coreRadius
                    ),
                    radius = coreRadius,
                    center = center
                )

                // Radiant 4-point stellar ray from core
                rotate(armillaryRotation * 0.25f, pivot = center) {
                    val rayLen = coreRadius * 1.8f
                    drawLine(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, Color.Transparent),
                            center = center,
                            radius = rayLen
                        ),
                        start = Offset(center.x - rayLen, center.y),
                        end = Offset(center.x + rayLen, center.y),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White, Color.Transparent),
                            center = center,
                            radius = rayLen
                        ),
                        start = Offset(center.x, center.y - rayLen),
                        end = Offset(center.x, center.y + rayLen),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Vignette around the viewport border
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            Color(0xFF07050E).copy(alpha = 0.55f),
                            Color(0xFF07050E).copy(alpha = 0.90f)
                        ),
                        center = center,
                        radius = cRadius
                    ),
                    radius = cRadius,
                    center = center
                )
            }
        }
    }
}
