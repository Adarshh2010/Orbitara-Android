package com.orbitara.astrology.ui.tarot

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class StarParticle(
    val xRatio: Float,
    val yRatio: Float,
    val size: Float,
    val alphaSpeed: Float,
    val initialAlpha: Float,
    val color: Color
)

@Composable
fun CosmicTarotCanvas(
    modifier: Modifier = Modifier,
    particleCount: Int = 45
) {
    val infiniteTransition = rememberInfiniteTransition(label = "cosmic_canvas")
    
    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * Math.PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "time"
    )

    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(45000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val particles = remember {
        val colors = listOf(
            Color(0xFFE2C974), // Gold
            Color(0xFF8A9BFF), // Soft Blue
            Color(0xFFC0A4FF), // Soft Violet
            Color(0xFFFFFFFF)  // White
        )
        List(particleCount) {
            StarParticle(
                xRatio = Random.nextFloat(),
                yRatio = Random.nextFloat(),
                size = Random.nextFloat() * 3f + 1.5f,
                alphaSpeed = Random.nextFloat() * 1.5f + 0.5f,
                initialAlpha = Random.nextFloat(),
                color = colors[Random.nextInt(colors.size)]
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val center = Offset(width / 2f, height * 0.35f)

        // 1. Ethereal Nebula Glow Gradients
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x334E2A84), // Deep Purple
                    Color(0x1F1A0B2E), // Dark Violet
                    Color.Transparent
                ),
                center = center,
                radius = width * 0.8f
            ),
            center = center,
            radius = width * 0.8f
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x2B9D6EBE), // Mystic Magenta
                    Color(0x1A2B1947),
                    Color.Transparent
                ),
                center = Offset(width * 0.2f, height * 0.7f),
                radius = width * 0.6f
            ),
            center = Offset(width * 0.2f, height * 0.7f),
            radius = width * 0.6f
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0x26CBA344), // Warm Gold Glow
                    Color.Transparent
                ),
                center = Offset(width * 0.8f, height * 0.25f),
                radius = width * 0.5f
            ),
            center = Offset(width * 0.8f, height * 0.25f),
            radius = width * 0.5f
        )

        // 2. Sacred Geometry & Concentric Celestial Rings
        rotate(rotationAngle, center) {
            drawCircle(
                color = Color(0x1AE2C974),
                radius = width * 0.38f,
                center = center,
                style = Stroke(width = 1f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 12f)))
            )

            drawCircle(
                color = Color(0x148A9BFF),
                radius = width * 0.44f,
                center = center,
                style = Stroke(width = 1.5f)
            )

            // Starburst Rays
            val rayCount = 8
            val rayRadius = width * 0.38f
            for (i in 0 until rayCount) {
                val angle = (i * (360f / rayCount)) * (Math.PI / 180f).toFloat()
                val endX = center.x + rayRadius * cos(angle.toDouble()).toFloat()
                val endY = center.y + rayRadius * sin(angle.toDouble()).toFloat()
                drawLine(
                    color = Color(0x0DE2C974),
                    start = center,
                    end = Offset(endX, endY),
                    strokeWidth = 1f
                )
            }
        }

        // 3. Floating Shimmer Starfield Particles
        particles.forEach { p ->
            val pX = p.xRatio * width
            val waveY = sin((time * p.alphaSpeed + p.initialAlpha * 10f).toDouble()).toFloat()
            val pY = (p.yRatio * height + waveY * 15f) % height

            val alphaPulse = ((sin((time * p.alphaSpeed * 2f + p.initialAlpha * 5f).toDouble()) + 1f) / 2f).toFloat()
            val currentAlpha = (0.2f + alphaPulse * 0.8f).coerceIn(0f, 1f)

            // Star Core
            drawCircle(
                color = p.color.copy(alpha = currentAlpha),
                radius = p.size,
                center = Offset(pX, pY)
            )

            // Star Aura Glow for larger particles
            if (p.size > 2.5f) {
                drawCircle(
                    color = p.color.copy(alpha = currentAlpha * 0.3f),
                    radius = p.size * 2.5f,
                    center = Offset(pX, pY)
                )
            }
        }
    }
}
