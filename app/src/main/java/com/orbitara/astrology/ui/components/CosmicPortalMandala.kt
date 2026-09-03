package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentPurple
import kotlin.math.cos
import kotlin.math.sin

/**
 * Museum-grade sacred geometry mandala and cosmic portal vortex.
 *
 * Replaces generic loading spinners and 3-dot animations with an intricate,
 * 60fps hardware-accelerated astrological invocation mandala featuring:
 * - Concentric armillary astrolabe rings
 * - 8-pointed golden sacred geometry star
 * - Dynamic spiral stardust particles
 * - Breathing celestial singularity core
 */
@Composable
fun CosmicPortalMandala(
    modifier: Modifier = Modifier,
    size: Dp = 140.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "PortalMandala")

    val outerRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OuterRing"
    )

    val innerRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "InnerRing"
    )

    val corePulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CorePulse"
    )

    val coreGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "CoreGlowAlpha"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = (this.size.minDimension / 2f) - 4.dp.toPx()

            // ── 1. Cosmic Background Warp Glow ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentGold.copy(alpha = 0.30f * coreGlowAlpha),
                        AccentPurple.copy(alpha = 0.15f * coreGlowAlpha),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * 1.1f
                )
            )

            // ── 2. Outer Astrolabe Ring & Celestial Degree Marks ──
            drawCircle(
                color = AccentGold.copy(alpha = 0.40f),
                radius = maxR,
                style = Stroke(width = 1.dp.toPx())
            )

            rotate(outerRotation, pivot = center) {
                // 24 celestial ticks around the outer perimeter
                for (i in 0 until 24) {
                    val angleRad = Math.toRadians((i * 15.0))
                    val isMajor = i % 6 == 0 // Cardinal axes
                    val tickLen = if (isMajor) 7.dp.toPx() else 3.5.dp.toPx()
                    val strokeW = if (isMajor) 1.5.dp.toPx() else 0.8.dp.toPx()
                    val color = if (isMajor) AccentGold else AccentIvory.copy(alpha = 0.45f)

                    val startX = center.x + (maxR - tickLen) * cos(angleRad).toFloat()
                    val startY = center.y + (maxR - tickLen) * sin(angleRad).toFloat()
                    val endX = center.x + maxR * cos(angleRad).toFloat()
                    val endY = center.y + maxR * sin(angleRad).toFloat()

                    drawLine(
                        color = color,
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = strokeW
                    )
                }
            }

            // ── 3. Middle Concentric Sacred Rings ──
            val r2 = maxR * 0.76f
            drawCircle(
                color = AccentBlue.copy(alpha = 0.40f),
                radius = r2,
                style = Stroke(
                    width = 0.9.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()), 0f)
                )
            )

            val r3 = maxR * 0.54f
            drawCircle(
                color = AccentPurple.copy(alpha = 0.50f),
                radius = r3,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // ── 4. Counter-Rotating 8-Pointed Sacred Geometry Star ──
            rotate(innerRotation, pivot = center) {
                val starPath = Path().apply {
                    val starOuterR = r3 * corePulse
                    val starInnerR = starOuterR * 0.40f

                    for (step in 0 until 16) {
                        val r = if (step % 2 == 0) starOuterR else starInnerR
                        val rad = Math.toRadians((step * 22.5) - 90.0)
                        val px = center.x + r * cos(rad).toFloat()
                        val py = center.y + r * sin(rad).toFloat()
                        if (step == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }

                drawPath(
                    path = starPath,
                    color = AccentGold.copy(alpha = 0.25f)
                )
                drawPath(
                    path = starPath,
                    color = AccentGold.copy(alpha = 0.80f),
                    style = Stroke(width = 1.dp.toPx())
                )

                // 8 Satellite orbital nodes
                for (i in 0 until 8) {
                    val rad = Math.toRadians((i * 45.0) + (outerRotation * 0.4))
                    val px = center.x + r2 * cos(rad).toFloat()
                    val py = center.y + r2 * sin(rad).toFloat()
                    drawCircle(
                        color = if (i % 2 == 0) AccentGold else AccentIvory,
                        radius = 2.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            // ── 5. Radiant Celestial Core (Singularity Seed) ──
            val coreR = maxR * 0.16f * corePulse
            drawCircle(
                color = AccentGold.copy(alpha = 0.90f * coreGlowAlpha),
                radius = coreR,
                center = center
            )
            drawCircle(
                color = AccentIvory,
                radius = coreR * 0.55f,
                center = center
            )
        }
    }
}
