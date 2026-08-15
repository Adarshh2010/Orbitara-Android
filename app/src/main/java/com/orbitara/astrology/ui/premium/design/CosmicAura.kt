package com.orbitara.astrology.ui.premium.design

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-end premium motion effect that renders a deep-space aura with rotating particles.
 * Employs a GPU-friendly matrix rotation and alpha fading to achieve a 60fps 3D feel.
 * Respects system accessibility motion preferences via LocalMotionPreferences.
 */
@Composable
fun CosmicAura(
    modifier: Modifier = Modifier,
    particleColor: Color = Color.White,
    particleCount: Int = 40,
) {
    val motion = LocalMotionPreferences.current
    val isAnimated = motion.allowAmbientMotion

    val infiniteTransition = rememberInfiniteTransition(label = "AuraTransition")

    // Slow drifting rotation
    val rotation by if (isAnimated) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(60_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "AuraRotation"
        )
    } else {
        remember { mutableFloatStateOf(45f) }
    }
    
    // Slow pulsing opacity for depth
    val pulse by if (isAnimated) {
        infiniteTransition.animateFloat(
            initialValue = 0.4f,
            targetValue = 0.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(4000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "AuraPulse"
        )
    } else {
        remember { mutableFloatStateOf(0.6f) }
    }

    // Generate static particle coordinates purely once
    val particles = remember {
        List(particleCount) {
            Particle(
                radius = Random.nextFloat() * 2f + 0.5f,
                angle = Random.nextFloat() * (2 * Math.PI).toFloat(),
                distance = Random.nextFloat() * 1.5f // Ratio of screen size
            )
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = pulse
            }
    ) {
        val center = Offset(size.width / 2, size.height / 2)
        val maxDist = maxOf(size.width, size.height)

        withTransform({
            rotate(rotation, center)
        }) {
            for (p in particles) {
                val dist = p.distance * maxDist
                val x = center.x + dist * cos(p.angle)
                val y = center.y + dist * sin(p.angle)
                
                // Depth fading - particles further out fade naturally
                val alpha = (1f - (p.distance / 1.5f)).coerceIn(0.1f, 1f)
                
                drawCircle(
                    color = particleColor.copy(alpha = alpha),
                    radius = p.radius,
                    center = Offset(x, y)
                )
            }
        }
    }
}

private data class Particle(
    val radius: Float,
    val angle: Float,
    val distance: Float
)
