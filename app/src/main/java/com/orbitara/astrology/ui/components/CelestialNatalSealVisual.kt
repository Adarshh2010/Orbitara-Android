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
 * Handcrafted alive celestial natal chart mandala seal illustration.
 *
 * Rendered purely in Compose Canvas at 120 FPS:
 * - 12-House astrological mandala wheel rotating slowly in astronomical synchrony (44s).
 * - Sacred geometric aspect chords (trine & sextile alignments) connecting houses with pulsing starlight alpha.
 * - Counter-rotating inner degree dial (28s) with 24 precision azimuth notches.
 * - Radiant central solar core with breathing corona flares and 4 cardinal diffraction diamond spikes.
 */
@Composable
fun CelestialNatalSealVisual(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    animated: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "natal_seal")

    // Slow rotation of outer 12-house mandala ring
    val outerAngle by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 44000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "outerMandalaAngle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    // Counter-rotation of inner aspect harmonic ring
    val innerAngle by if (animated) {
        transition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "innerAspectAngle"
        )
    } else {
        remember { mutableFloatStateOf(15f) }
    }

    // Sacred chord shimmer pulse (2.6s cadence)
    val chordPulse by if (animated) {
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "chordPulse"
        )
    } else {
        remember { mutableFloatStateOf(0.7f) }
    }

    val goldPrimary = if (isDark) Color(0xFFE5C07B) else Color(0xFFB8860B)
    val goldLight = if (isDark) Color(0xFFFFE8A3) else Color(0xFFD4AF37)
    val goldHairline = if (isDark) Color(0x35E5C07B) else Color(0x30B8860B)
    val starlightColor = if (isDark) AccentIvory else Color(0xFF2E2214)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val outerRadius = (w.coerceAtMost(h) / 2f) - 4.dp.toPx()
            val innerRadius = outerRadius * 0.70f
            val coreRadius = outerRadius * 0.28f

            // 1. Radiant backdrop aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldPrimary.copy(alpha = 0.15f * chordPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerRadius * 1.1f
                ),
                radius = outerRadius * 1.1f,
                center = center
            )

            // 2. 12-House Astrological Mandala Ring
            rotate(outerAngle, pivot = center) {
                // Outer dual boundary track
                drawCircle(
                    color = goldPrimary.copy(alpha = 0.7f),
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = goldHairline,
                    radius = outerRadius - 3.dp.toPx(),
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx())
                )

                // 12 House divider radial spokes & rim notches
                for (i in 0 until 12) {
                    val angleRad = Math.toRadians((i * 30.0)).toFloat()
                    val cosA = cos(angleRad)
                    val sinA = sin(angleRad)
                    val isAngleHouse = (i % 3 == 0) // Houses 1, 4, 7, 10 (Angular cusps)

                    val startR = if (isAngleHouse) innerRadius else innerRadius + (outerRadius - innerRadius) * 0.45f
                    drawLine(
                        color = if (isAngleHouse) goldLight else goldHairline,
                        start = Offset(center.x + startR * cosA, center.y + startR * sinA),
                        end = Offset(center.x + outerRadius * cosA, center.y + outerRadius * sinA),
                        strokeWidth = if (isAngleHouse) 1.2.dp.toPx() else 0.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Degree tick marks on the rim
                    for (t in 1..2) {
                        val subAngle = Math.toRadians((i * 30.0 + t * 10.0)).toFloat()
                        val tickLen = 2.5.dp.toPx()
                        drawLine(
                            color = goldHairline,
                            start = Offset(
                                center.x + (outerRadius - tickLen) * cos(subAngle),
                                center.y + (outerRadius - tickLen) * sin(subAngle)
                            ),
                            end = Offset(
                                center.x + outerRadius * cos(subAngle),
                                center.y + outerRadius * sin(subAngle)
                            ),
                            strokeWidth = 0.7.dp.toPx()
                        )
                    }

                    // Tiny gold gemstone node at angular house cusps
                    if (isAngleHouse) {
                        drawCircle(
                            color = goldLight.copy(alpha = 0.9f * chordPulse),
                            radius = 1.5.dp.toPx(),
                            center = Offset(
                                center.x + (outerRadius + 2.dp.toPx()) * cosA,
                                center.y + (outerRadius + 2.dp.toPx()) * sinA
                            )
                        )
                    }
                }
            }

            // 3. Counter-rotating Aspect Chords (Trine & Sextile alignments)
            rotate(innerAngle, pivot = center) {
                drawCircle(
                    color = goldPrimary.copy(alpha = 0.5f),
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Trine aspect triangle (120-degree chord geometry)
                val trinePath = Path().apply {
                    for (k in 0..2) {
                        val a = Math.toRadians((k * 120.0)).toFloat()
                        val pt = Offset(
                            center.x + innerRadius * cos(a),
                            center.y + innerRadius * sin(a)
                        )
                        if (k == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                    close()
                }
                drawPath(
                    path = trinePath,
                    color = goldLight.copy(alpha = 0.35f * chordPulse),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Inverted trine forming the sacred 6-point celestial star
                val invertedTrine = Path().apply {
                    for (k in 0..2) {
                        val a = Math.toRadians((k * 120.0 + 60.0)).toFloat()
                        val pt = Offset(
                            center.x + innerRadius * cos(a),
                            center.y + innerRadius * sin(a)
                        )
                        if (k == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                    }
                    close()
                }
                drawPath(
                    path = invertedTrine,
                    color = goldPrimary.copy(alpha = 0.25f * chordPulse),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }

            // 4. Inner Radiant Core (Birth Moment Sun / Zenith Star)
            drawCircle(
                color = goldHairline,
                radius = coreRadius,
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        starlightColor.copy(alpha = 0.95f * chordPulse),
                        goldLight.copy(alpha = 0.70f * chordPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = 8.dp.toPx()
                ),
                radius = 8.dp.toPx(),
                center = center
            )

            // 4-Point Cardinal Starlight Diamond
            drawNatalDiamond(center, 5.5.dp.toPx() * chordPulse, 1.5.dp.toPx(), goldLight)
        }
    }
}

private fun DrawScope.drawNatalDiamond(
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
