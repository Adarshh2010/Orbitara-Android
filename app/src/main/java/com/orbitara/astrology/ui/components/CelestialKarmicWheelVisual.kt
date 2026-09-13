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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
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
 * Handcrafted alive celestial karmic wheel & eternal soul cycle illustration.
 *
 * Rendered purely in Compose Canvas at 120 FPS:
 * - Outer 12-stage Wheel of Samsara & Lifetimes rotating gently in deep cosmic time (36s).
 * - Sacred geometry triquetra soul knot (past, present, future incarnations) counter-rotating (26s).
 * - Radiant central eternal soul star with breathing starlight halo and 4-point diffraction flares.
 * - Orbiting reincarnated stardust motes weaving through the karmic orbit.
 * - Gentle levitation floating motion mimicking zero-gravity deep celestial space.
 */
@Composable
fun CelestialKarmicWheelVisual(
    modifier: Modifier = Modifier,
    size: Dp = 136.dp,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    animated: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "karmic_wheel")

    // Slow astronomical rotation of the outer wheel of lifetimes
    val outerAngle by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 36000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "outerWheelAngle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Counter-rotation of the inner soul knot
    val knotAngle by if (animated) {
        transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 26000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "knotAngle"
        )
    } else {
        remember { mutableFloatStateOf(30f) }
    }

    // Orbit of karmic stardust nodes
    val stardustOrbit by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "stardustOrbit"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Breathing starlight halo & radiance pulse
    val auraPulse by if (animated) {
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "auraPulse"
        )
    } else {
        remember { mutableFloatStateOf(0.7f) }
    }

    // Gentle vertical levitation float
    val floatY by if (animated) {
        transition.animateFloat(
            initialValue = -3.5f,
            targetValue = 3.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "floatY"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val goldColor = if (isDark) Color(0xFFE5C07B) else Color(0xFFB8860B)
    val goldLight = if (isDark) Color(0xFFFFDF88) else Color(0xFFD4AF37)
    val goldHairline = if (isDark) Color(0x3AE5C07B) else Color(0x35B8860B)
    val starlightColor = if (isDark) AccentIvory else Color(0xFF2C2216)
    val soulFlameColor = if (isDark) Color(0xFFC49BF0) else Color(0xFF9E68D9)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, (h / 2f) + floatY.dp.toPx())
            val outerRadius = (w.coerceAtMost(h) / 2f) - 6.dp.toPx()
            val innerRadius = outerRadius * 0.72f
            val knotRadius = outerRadius * 0.44f

            // 1. Radiant soul aura backdrop
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldColor.copy(alpha = 0.16f * auraPulse),
                        soulFlameColor.copy(alpha = 0.08f * auraPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius * 1.15f
                ),
                radius = outerRadius * 1.15f,
                center = center
            )

            // 2. Outer Wheel of Samsara / 12 Karmic Stages
            rotate(outerAngle, pivot = center) {
                // Outer dual boundary track
                drawCircle(
                    color = goldColor.copy(alpha = 0.65f),
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = goldHairline,
                    radius = outerRadius - 3.5.dp.toPx(),
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx())
                )

                // 12 Karmic cycle notches & cardinal starlight markers
                for (i in 0 until 12) {
                    val angleRad = Math.toRadians((i * 30.0)).toFloat()
                    val cosA = cos(angleRad)
                    val sinA = sin(angleRad)
                    val isCardinal = (i % 3 == 0)

                    val tickLen = if (isCardinal) 5.dp.toPx() else 3.dp.toPx()
                    val tickColor = if (isCardinal) goldLight else goldColor.copy(alpha = 0.5f)
                    val strokeW = if (isCardinal) 1.5.dp.toPx() else 1.dp.toPx()

                    drawLine(
                        color = tickColor,
                        start = Offset(
                            center.x + (outerRadius - tickLen) * cosA,
                            center.y + (outerRadius - tickLen) * sinA
                        ),
                        end = Offset(
                            center.x + outerRadius * cosA,
                            center.y + outerRadius * sinA
                        ),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )

                    // Tiny celestial seed dot at cardinal points
                    if (isCardinal) {
                        drawCircle(
                            color = goldLight.copy(alpha = 0.85f * auraPulse),
                            radius = 1.5.dp.toPx(),
                            center = Offset(
                                center.x + (outerRadius + 3.dp.toPx()) * cosA,
                                center.y + (outerRadius + 3.dp.toPx()) * sinA
                            )
                        )
                    }
                }
            }

            // 3. Middle Harmonic Ring (counter-rotating)
            rotate(knotAngle, pivot = center) {
                drawCircle(
                    color = goldHairline,
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 8 Karmic path diamond notches
                for (i in 0 until 8) {
                    val angleRad = Math.toRadians((i * 45.0)).toFloat()
                    val tickCenter = Offset(
                        center.x + innerRadius * cos(angleRad),
                        center.y + innerRadius * sin(angleRad)
                    )
                    drawCircle(
                        color = if (i % 2 == 0) goldLight else goldColor.copy(alpha = 0.6f),
                        radius = if (i % 2 == 0) 1.8.dp.toPx() else 1.2.dp.toPx(),
                        center = tickCenter
                    )
                }

                // 4. Sacred Triquetra Soul Knot (Past, Present, and Future)
                val petalDist = knotRadius * 0.55f
                for (k in 0 until 3) {
                    val petAngle = Math.toRadians((k * 120.0)).toFloat()
                    val petalCenter = Offset(
                        center.x + petalDist * cos(petAngle),
                        center.y + petalDist * sin(petAngle)
                    )
                    drawCircle(
                        color = goldColor.copy(alpha = 0.45f * auraPulse),
                        radius = knotRadius * 0.7f,
                        center = petalCenter,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }

            // 5. Orbiting Reincarnated Stardust Motes
            for (s in 0 until 4) {
                val stardustAngle = Math.toRadians((stardustOrbit + s * 90.0)).toFloat()
                val orbitRadius = (innerRadius + outerRadius) / 2f
                val moteCenter = Offset(
                    center.x + orbitRadius * cos(stardustAngle),
                    center.y + (orbitRadius * 0.94f) * sin(stardustAngle)
                )
                val moteAlpha = (0.35f + 0.65f * sin(Math.toRadians((stardustOrbit * 2.5 + s * 45.0)).toFloat())).coerceIn(0.2f, 1f)

                drawCircle(
                    color = goldLight.copy(alpha = moteAlpha),
                    radius = 2.2.dp.toPx(),
                    center = moteCenter
                )
                drawCircle(
                    color = starlightColor.copy(alpha = moteAlpha * 0.6f),
                    radius = 1.1.dp.toPx(),
                    center = moteCenter
                )
            }

            // 6. Central Eternal Soul Flame / Star Core
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        starlightColor.copy(alpha = 0.95f * auraPulse),
                        goldLight.copy(alpha = 0.75f * auraPulse),
                        soulFlameColor.copy(alpha = 0.35f * auraPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = 9.dp.toPx()
                ),
                radius = 9.dp.toPx(),
                center = center
            )

            // 4-point Diamond Cardinal Diffraction Spikes
            drawDiamondSpike(center, 7.dp.toPx() * auraPulse, 1.8.dp.toPx(), goldLight)
        }
    }
}

private fun DrawScope.drawDiamondSpike(
    center: Offset,
    length: Float,
    width: Float,
    color: Color
) {
    val path = Path().apply {
        moveTo(center.x, center.y - length)
        lineTo(center.x + width, center.y)
        lineTo(center.x, center.y + length)
        lineTo(center.x - width, center.y)
        close()
    }
    drawPath(path, color = color)
}
