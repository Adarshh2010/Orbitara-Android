package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Handcrafted alive Solar Dial & Calendar Astrolabe illustration.
 *
 * Rendered in 120 FPS Compose Canvas:
 * - 12-ray undulating solar corona with gentle rotational physics.
 * - Outer calendar ring with astronomical month partition notches.
 * - Radiant solar core with breathing radial diffusion and orbiting stardust nodes.
 */
@Composable
fun CelestialSolarDialVisual(
    modifier: Modifier = Modifier,
    size: Dp = 110.dp,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    animated: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "solar_dial_clock")

    val rotateAngle by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rotateAngle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val pulsePhase by if (animated) {
        transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulsePhase"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val goldPrimary = if (isDark) AccentGold else Color(0xFFB8860B)
    val goldSecondary = if (isDark) Color(0xFFC8A96E) else Color(0xFF986801)
    val coreColor = if (isDark) AccentIvory else Color(0xFF5A4832)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val outerRadius = w * 0.44f

            // ── 1. Solar Corona Ambient Glow ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldPrimary.copy(alpha = 0.20f * pulsePhase),
                        goldPrimary.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius * 1.15f
                ),
                radius = outerRadius * 1.15f,
                center = center
            )

            // ── 2. Outer Calendar Month Ring with 12 Divisions ──
            drawCircle(
                color = goldSecondary.copy(alpha = 0.40f),
                radius = outerRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            rotate(degrees = rotateAngle * 0.5f, pivot = center) {
                for (i in 0 until 12) {
                    val deg = i * 30f
                    val rad = Math.toRadians(deg.toDouble())
                    val tickLen = 4.dp.toPx()
                    val startR = outerRadius
                    val endR = outerRadius - tickLen

                    val startX = (center.x + startR * cos(rad)).toFloat()
                    val startY = (center.y + startR * sin(rad)).toFloat()
                    val endX = (center.x + endR * cos(rad)).toFloat()
                    val endY = (center.y + endR * sin(rad)).toFloat()

                    drawLine(
                        color = goldPrimary.copy(alpha = 0.55f),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // ── 3. 12 Undulating Solar Flare Rays ──
            rotate(degrees = -rotateAngle, pivot = center) {
                val rayCount = 12
                val innerRayR = outerRadius * 0.48f
                val outerRayR = outerRadius * 0.86f * pulsePhase
                for (i in 0 until rayCount) {
                    val deg = i * (360f / rayCount)
                    val rad = Math.toRadians(deg.toDouble())

                    val startX = (center.x + innerRayR * cos(rad)).toFloat()
                    val startY = (center.y + innerRayR * sin(rad)).toFloat()
                    val endX = (center.x + outerRayR * cos(rad)).toFloat()
                    val endY = (center.y + outerRayR * sin(rad)).toFloat()

                    val isMajorRay = i % 2 == 0
                    drawLine(
                        color = if (isMajorRay) goldPrimary.copy(alpha = 0.55f) else goldSecondary.copy(alpha = 0.30f),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = if (isMajorRay) 1.2.dp.toPx() else 0.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // ── 4. Inner Solar Orbit Ring ──
            val sunOrbitRadius = outerRadius * 0.45f
            drawCircle(
                color = goldSecondary.copy(alpha = 0.35f),
                radius = sunOrbitRadius,
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // Orbiting solar flare node
            val nodeAngleRad = Math.toRadians((rotateAngle * 1.5f).toDouble())
            val nodeX = (center.x + sunOrbitRadius * cos(nodeAngleRad)).toFloat()
            val nodeY = (center.y + sunOrbitRadius * sin(nodeAngleRad)).toFloat()

            drawCircle(
                color = goldPrimary,
                radius = 2.dp.toPx(),
                center = Offset(nodeX, nodeY)
            )

            // ── 5. Luminous Solar Core ──
            val coreRadius = outerRadius * 0.28f * pulsePhase
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldPrimary.copy(alpha = 0.85f),
                        goldSecondary.copy(alpha = 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius * 1.2f
                ),
                radius = coreRadius * 1.2f,
                center = center
            )
            drawCircle(
                color = coreColor,
                radius = outerRadius * 0.16f,
                center = center
            )
        }
    }
}
