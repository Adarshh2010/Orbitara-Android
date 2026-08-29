package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.utils.LocalMotionPolicy
import kotlin.math.cos
import kotlin.math.sin

/**
 * Living Cosmic Motion primitives.
 *
 * Provides organic, slow, meditative celestial motion and breathing radiance across Orbitara,
 * transforming static dark screens into an active, living celestial sanctuary.
 */

/**
 * A slow, meditative ambient breathing aura that pulses gently behind hero cards and brand elements.
 */
@Composable
fun LivingCosmicAura(
    modifier: Modifier = Modifier,
    primaryColor: Color = LabelPrimary,
    secondaryColor: Color = LabelSecondary,
    auraSize: Dp = 320.dp,
    cycleDurationMs: Int = 7500,
) {
    val motionPolicy = LocalMotionPolicy.current
    if (motionPolicy.reduceMotion) return

    val infiniteTransition = rememberInfiniteTransition(label = "living_aura")

    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(cycleDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_scale"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(cycleDurationMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_alpha"
    )

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(cycleDurationMs * 4, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_rotation"
    )

    Box(
        modifier = modifier.size(auraSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = pulseScale
                    scaleY = pulseScale
                    rotationZ = rotationAngle
                    alpha = pulseAlpha
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.28f),
                        secondaryColor.copy(alpha = 0.12f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                center = center,
                radius = radius
            )
        }
    }
}

/**
 * Concentric, slowly rotating orbital resonance rings with micro-nodes.
 */
@Composable
fun OrbitalResonancePulse(
    modifier: Modifier = Modifier,
    ringColor: Color = AccentGold,
    sizeDp: Dp = 180.dp,
    cycleDurationMs: Int = 18000,
) {
    val motionPolicy = LocalMotionPolicy.current
    if (motionPolicy.reduceMotion) return

    val infiniteTransition = rememberInfiniteTransition(label = "orbital_resonance")

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(cycleDurationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )

    val counterAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween((cycleDurationMs * 1.5).toInt(), easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_angle"
    )

    val breathePulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe_pulse"
    )

    Canvas(
        modifier = modifier
            .size(sizeDp)
            .graphicsLayer {
                scaleX = breathePulse
                scaleY = breathePulse
            }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerRadius = size.minDimension * 0.46f
        val midRadius = size.minDimension * 0.34f
        val innerRadius = size.minDimension * 0.22f

        // Outer ring
        drawCircle(
            color = ringColor.copy(alpha = 0.12f),
            center = center,
            radius = outerRadius,
            style = Stroke(width = 1.dp.toPx())
        )

        // Mid ring
        drawCircle(
            color = LabelSecondary.copy(alpha = 0.12f),
            center = center,
            radius = midRadius,
            style = Stroke(width = 0.75.dp.toPx())
        )

        // Inner ring
        drawCircle(
            color = ringColor.copy(alpha = 0.16f),
            center = center,
            radius = innerRadius,
            style = Stroke(width = 1.dp.toPx())
        )

        // Outer node
        val radOuter = Math.toRadians(orbitAngle.toDouble())
        val nodeOuterX = center.x + (outerRadius * cos(radOuter)).toFloat()
        val nodeOuterY = center.y + (outerRadius * sin(radOuter)).toFloat()
        drawCircle(
            color = ringColor.copy(alpha = 0.8f),
            radius = 3.5.dp.toPx(),
            center = Offset(nodeOuterX, nodeOuterY)
        )
        drawCircle(
            color = ringColor.copy(alpha = 0.25f),
            radius = 7.dp.toPx(),
            center = Offset(nodeOuterX, nodeOuterY)
        )

        // Mid node (counter-rotating)
        val radMid = Math.toRadians(counterAngle.toDouble())
        val nodeMidX = center.x + (midRadius * cos(radMid)).toFloat()
        val nodeMidY = center.y + (midRadius * sin(radMid)).toFloat()
        drawCircle(
            color = LabelSecondary.copy(alpha = 0.75f),
            radius = 2.5.dp.toPx(),
            center = Offset(nodeMidX, nodeMidY)
        )
    }
}

/**
 * Floating subtle cosmic filaments and stardust drifting peacefully across screen surfaces.
 */
@Composable
fun ConnectingCosmicDust(
    modifier: Modifier = Modifier,
    particleCount: Int = 18,
) {
    val motionPolicy = LocalMotionPolicy.current
    if (motionPolicy.reduceMotion) return

    val infiniteTransition = rememberInfiniteTransition(label = "cosmic_dust")

    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift_phase"
    )

    // Deterministic random positions
    val particles = remember(particleCount) {
        val random = java.util.Random(1337)
        List(particleCount) {
            DustParticle(
                xFraction = random.nextFloat(),
                yFraction = random.nextFloat(),
                radius = 1f + random.nextFloat() * 1.8f,
                speedMultiplier = 0.5f + random.nextFloat() * 1.2f,
                alpha = 0.15f + random.nextFloat() * 0.35f,
                colorTint = when (random.nextInt(3)) {
                    0 -> AccentGold
                    1 -> LabelSecondary
                    else -> Color.White
                }
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        particles.forEach { p ->
            val driftX = (sin(driftPhase * p.speedMultiplier + p.xFraction * 10f) * 16.dp.toPx())
            val driftY = (cos(driftPhase * p.speedMultiplier + p.yFraction * 10f) * 14.dp.toPx())

            val currentX = (p.xFraction * size.width + driftX).coerceIn(0f, size.width)
            val currentY = (p.yFraction * size.height + driftY).coerceIn(0f, size.height)

            val currentAlpha = (p.alpha * (0.6f + 0.4f * sin(driftPhase + p.xFraction * 5f))).coerceIn(0.05f, 0.7f)

            drawCircle(
                color = p.colorTint.copy(alpha = currentAlpha),
                radius = p.radius.dp.toPx(),
                center = Offset(currentX, currentY)
            )
        }
    }
}

private data class DustParticle(
    val xFraction: Float,
    val yFraction: Float,
    val radius: Float,
    val speedMultiplier: Float,
    val alpha: Float,
    val colorTint: Color,
)
