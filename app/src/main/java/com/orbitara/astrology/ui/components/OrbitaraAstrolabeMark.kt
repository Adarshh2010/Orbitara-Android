package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentPurple
import kotlin.math.cos
import kotlin.math.sin

/**
 * Flagship Brand Emblem: The Orbital Astrolabe.
 *
 * An authentic sacred-geometry armillary astrolabe mark for splash and welcome screens:
 * - Concentric precision gold rings with cardinal coordinate ticks
 * - Counter-rotating planetary nodes (Sun disk & Lunar crescent)
 * - Breathing inner singularity seed with radiant aura
 */
@Composable
fun OrbitaraAstrolabeMark(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    color: Color? = null
) {
    val infiniteTransition = rememberInfiniteTransition(label = "AstrolabeMark")

    val outerRot by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "OuterRing"
    )

    val innerRot by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "InnerRing"
    )

    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AuraPulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = (this.size.minDimension / 2f) - 4.dp.toPx()

            // ── 1. Radiant Atmospheric Glow ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentGold.copy(alpha = 0.35f * auraPulse),
                        AccentPurple.copy(alpha = 0.15f * auraPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * 1.25f
                )
            )

            // ── 2. Outer Meridian Ring with Celestial Ticks ──
            drawCircle(
                color = AccentGold.copy(alpha = 0.70f),
                radius = maxR,
                style = Stroke(width = 1.2.dp.toPx())
            )

            rotate(outerRot, pivot = center) {
                for (i in 0 until 12) {
                    val rad = Math.toRadians(i * 30.0)
                    val tickLen = if (i % 3 == 0) 6.dp.toPx() else 3.5.dp.toPx()
                    val r1 = maxR - tickLen
                    val r2 = maxR
                    val p1 = Offset(center.x + r1 * cos(rad).toFloat(), center.y + r1 * sin(rad).toFloat())
                    val p2 = Offset(center.x + r2 * cos(rad).toFloat(), center.y + r2 * sin(rad).toFloat())
                    drawLine(
                        color = if (i % 3 == 0) AccentGold else AccentIvory.copy(alpha = 0.5f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (i % 3 == 0) 1.5.dp.toPx() else 0.8.dp.toPx()
                    )
                }

                // Solar Node on outer ring (0 degrees)
                drawCircle(
                    color = AccentGold,
                    radius = 3.5.dp.toPx(),
                    center = Offset(center.x + maxR, center.y)
                )
                drawCircle(
                    color = Color.White,
                    radius = 1.8.dp.toPx(),
                    center = Offset(center.x + maxR, center.y)
                )
            }

            // ── 3. Middle Armillary Ring (Angled Ellipse Axis) ──
            val rMid = maxR * 0.72f
            drawCircle(
                color = AccentGold.copy(alpha = 0.35f),
                radius = rMid,
                style = Stroke(width = 0.9.dp.toPx())
            )

            rotate(innerRot, pivot = center) {
                // Lunar Node on inner ring (180 degrees)
                val nodeX = center.x - rMid
                val nodeY = center.y
                drawCircle(
                    color = AccentIvory,
                    radius = 2.8.dp.toPx(),
                    center = Offset(nodeX, nodeY)
                )

                // Equinoctial Crosshairs
                drawLine(
                    color = AccentGold.copy(alpha = 0.25f),
                    start = Offset(center.x - rMid * 0.9f, center.y),
                    end = Offset(center.x + rMid * 0.9f, center.y),
                    strokeWidth = 0.75.dp.toPx()
                )
                drawLine(
                    color = AccentGold.copy(alpha = 0.25f),
                    start = Offset(center.x, center.y - rMid * 0.9f),
                    end = Offset(center.x, center.y + rMid * 0.9f),
                    strokeWidth = 0.75.dp.toPx()
                )
            }

            // ── 4. Central Singularity Core (8-Point Solar Star) ──
            val starR = maxR * 0.28f * (0.92f + auraPulse * 0.08f)
            val starPath = Path().apply {
                for (step in 0 until 16) {
                    val r = if (step % 2 == 0) starR else starR * 0.38f
                    val rad = Math.toRadians((step * 22.5) - 90.0)
                    val px = center.x + r * cos(rad).toFloat()
                    val py = center.y + r * sin(rad).toFloat()
                    if (step == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path = starPath, color = AccentGold)
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = center)
        }
    }
}
