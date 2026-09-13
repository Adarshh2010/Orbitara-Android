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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import kotlin.math.cos
import kotlin.math.sin

/**
 * Handcrafted alive celestial mood resonance aura illustration.
 *
 * Dynamically evolves its color, halo bloom, orbital rings, and starlight particles
 * in response to the user's alignment score (0 to 10):
 * - 0–3: Deep reflective indigo/cobalt nebula with quiet, intimate wavelets.
 * - 4–7: Harmonious violet-gold twilight aura with dual orbital rings.
 * - 8–10: Radiant solar champagne gold with blossoming coronal flares and sparkling stardust.
 */
@Composable
fun CelestialResonanceAuraVisual(
    displayedScore: Float, // 0f..10f
    modifier: Modifier = Modifier,
    size: Dp = 120.dp
) {
    val transition = rememberInfiniteTransition(label = "aura_clock")

    val pulsePhase by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraPulse"
    )

    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auraOrbit"
    )

    // Interpolate primary aura color based on score
    val fraction = (displayedScore / 10f).coerceIn(0f, 1f)
    val auraColor = when {
        fraction < 0.4f -> lerp(Color(0xFF3F51B5), AccentBlue, fraction / 0.4f)
        fraction < 0.75f -> lerp(AccentBlue, Color(0xFFC8A96E), (fraction - 0.4f) / 0.35f)
        else -> lerp(Color(0xFFC8A96E), AccentGold, (fraction - 0.75f) / 0.25f)
    }

    val coreGlowColor = when {
        fraction < 0.5f -> Color(0xFF7986CB)
        else -> AccentIvory
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)

            // Scaled radius based on user alignment level
            val baseRadius = (w * 0.26f) + (w * 0.12f * fraction)
            val outerHaloRadius = baseRadius * 1.5f * pulsePhase

            // ── 1. Diffuse Ambient Atmospheric Halo ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        auraColor.copy(alpha = 0.28f * (0.8f + 0.4f * fraction)),
                        auraColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerHaloRadius
                ),
                radius = outerHaloRadius,
                center = center
            )

            // ── 2. Concentric Harmonic Ring 1 ──
            drawCircle(
                color = auraColor.copy(alpha = 0.45f + 0.2f * fraction),
                radius = baseRadius * pulsePhase,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // ── 3. Concentric Harmonic Ring 2 (Expanding at higher alignment) ──
            if (fraction >= 0.3f) {
                val ring2Radius = baseRadius * (1.25f + 0.15f * fraction)
                drawCircle(
                    color = auraColor.copy(alpha = 0.25f + 0.25f * fraction),
                    radius = ring2Radius,
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }

            // ── 4. Coronal Flower Flare Ring (at high alignment >= 0.75) ──
            if (fraction >= 0.75f) {
                rotate(degrees = orbitAngle * 0.5f, pivot = center) {
                    val flareCount = 12
                    val flareR = baseRadius * 1.42f
                    for (i in 0 until flareCount) {
                        val deg = i * (360f / flareCount)
                        val rad = Math.toRadians(deg.toDouble())
                        val pX = (center.x + flareR * cos(rad)).toFloat()
                        val pY = (center.y + flareR * sin(rad)).toFloat()
                        drawCircle(
                            color = AccentGold.copy(alpha = 0.45f),
                            radius = 1.2.dp.toPx(),
                            center = Offset(pX, pY)
                        )
                    }
                }
            }

            // ── 5. Orbiting Starlight Node ──
            val orbitalSpeedMultiplier = 1f + fraction * 0.8f
            val nodeAngleRad = Math.toRadians((orbitAngle * orbitalSpeedMultiplier).toDouble())
            val orbitDist = baseRadius * pulsePhase
            val nodeX = (center.x + orbitDist * cos(nodeAngleRad)).toFloat()
            val nodeY = (center.y + orbitDist * sin(nodeAngleRad)).toFloat()

            drawCircle(
                color = auraColor.copy(alpha = 0.35f),
                radius = 4.dp.toPx(),
                center = Offset(nodeX, nodeY)
            )
            drawCircle(
                color = AccentIvory,
                radius = 2.dp.toPx(),
                center = Offset(nodeX, nodeY)
            )

            // ── 6. Luminous Inner Core ──
            val coreRadius = (w * 0.12f) + (w * 0.04f * fraction)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreGlowColor.copy(alpha = 0.95f),
                        auraColor.copy(alpha = 0.6f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius * pulsePhase
                ),
                radius = coreRadius * pulsePhase,
                center = center
            )
            drawCircle(
                color = AccentIvory,
                radius = 3.dp.toPx(),
                center = center
            )
        }
    }
}
