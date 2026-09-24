package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Multi-layered premium celestial streak flame with soft glowing aura,
 * golden core, white-hot nucleus, and rising stardust embers.
 * Engineered for steady, quiet elegance with NO bouncing motion.
 */
@Composable
fun CosmicStreakFlame(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    isActive: Boolean = true,
    emberCount: Int = 4,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "CosmicFlameAnimation")

    // Smooth lateral sway without vertical bouncing
    val swayPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "FlameSway",
    )

    // Gentle soft aura shimmer
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "AuraPulse",
    )

    // Pre-calculated ember particles
    val embers = remember(emberCount) {
        List(emberCount) { index ->
            EmberParticle(
                xRatio = 0.35f + (index * 0.12f),
                speedFactor = 0.8f + (index * 0.25f),
                baseSize = 1.2f + (index % 3) * 0.6f,
            )
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size).clearAndSetSemantics { }) {
            val w = this.size.width
            val h = this.size.height

            if (!isActive) {
                drawDormantFlame(w, h)
                return@Canvas
            }

            val centerX = w / 2f
            val baseY = h * 0.92f

            // ── 1. Atmospheric Radiant Aura ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFF9E44).copy(alpha = 0.30f * auraPulse),
                        Color(0xFFFF5E36).copy(alpha = 0.10f * auraPulse),
                        Color.Transparent,
                    ),
                    center = Offset(centerX, h * 0.65f),
                    radius = w * 0.85f,
                ),
            )

            // Dynamic flame sway offset (steady tip, no bouncing)
            val swayX = sin(swayPhase.toDouble()).toFloat() * (w * 0.035f)
            val tipX = centerX + swayX
            val tipY = h * 0.08f

            // ── 2. Outer Solar Flame (Vibrant Deep Amber/Orange) ──
            val outerFlamePath = Path().apply {
                moveTo(centerX, baseY)
                cubicTo(
                    w * 0.06f, baseY * 0.82f,
                    w * 0.12f, h * 0.42f,
                    tipX, tipY,
                )
                cubicTo(
                    w * 0.88f, h * 0.42f,
                    w * 0.94f, baseY * 0.82f,
                    centerX, baseY,
                )
                close()
            }

            drawPath(
                path = outerFlamePath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFB300), // Bright gold tip
                        Color(0xFFFF6D00), // Solar orange
                        Color(0xFFD84315), // Deep ember base
                    ),
                    startY = tipY,
                    endY = baseY,
                ),
            )

            // ── 3. Middle Core Flame (Luminous Champagne / Solar Heart) ──
            scale(scaleX = 0.65f, scaleY = 0.72f, pivot = Offset(centerX, baseY)) {
                val midTipX = centerX - swayX * 0.4f
                val midTipY = h * 0.18f

                val midFlamePath = Path().apply {
                    moveTo(centerX, baseY)
                    cubicTo(
                        w * 0.18f, baseY * 0.78f,
                        w * 0.22f, h * 0.46f,
                        midTipX, midTipY,
                    )
                    cubicTo(
                        w * 0.78f, h * 0.46f,
                        w * 0.82f, baseY * 0.78f,
                        centerX, baseY,
                    )
                    close()
                }

                drawPath(
                    path = midFlamePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFF9C4), // Pale celestial light
                            Color(0xFFFFEE58), // Luminous yellow
                            Color(0xFFFF9800), // Gold base
                        ),
                        startY = midTipY,
                        endY = baseY,
                    ),
                )
            }

            // ── 4. Inner White-Hot Nucleus ──
            scale(scaleX = 0.32f, scaleY = 0.40f, pivot = Offset(centerX, baseY)) {
                val innerPath = Path().apply {
                    moveTo(centerX, baseY)
                    cubicTo(
                        w * 0.28f, baseY * 0.85f,
                        w * 0.30f, h * 0.55f,
                        centerX, h * 0.35f,
                    )
                    cubicTo(
                        w * 0.70f, h * 0.55f,
                        w * 0.72f, baseY * 0.85f,
                        centerX, baseY,
                    )
                    close()
                }

                drawPath(
                    path = innerPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFFFF59D),
                        ),
                        startY = h * 0.35f,
                        endY = baseY,
                    ),
                )
            }

            // ── 5. Rising Stardust Embers ──
            embers.forEachIndexed { i, ember ->
                val particleProgress = ((swayPhase * ember.speedFactor + (i * 1.5f)) % (2 * PI)).toFloat() / (2 * PI).toFloat()
                val emberY = baseY - (particleProgress * (baseY * 1.05f))
                val emberDrift = sin((swayPhase * 1.2f + i).toDouble()).toFloat() * (w * 0.08f)
                val emberX = (w * ember.xRatio) + emberDrift
                val emberAlpha = (sin(particleProgress * PI).toFloat()).coerceIn(0f, 1f)

                drawCircle(
                    color = Color(0xFFFFE082).copy(alpha = emberAlpha * 0.75f),
                    radius = ember.baseSize.dp.toPx() * (1f - particleProgress * 0.3f),
                    center = Offset(emberX, emberY),
                )
            }
        }
    }
}

private fun DrawScope.drawDormantFlame(w: Float, h: Float) {
    val centerX = w / 2f
    val baseY = h * 0.90f
    val dormantPath = Path().apply {
        moveTo(centerX, baseY)
        cubicTo(w * 0.15f, baseY * 0.82f, w * 0.20f, h * 0.45f, centerX, h * 0.20f)
        cubicTo(w * 0.80f, h * 0.45f, w * 0.85f, baseY * 0.82f, centerX, baseY)
        close()
    }
    drawPath(
        path = dormantPath,
        color = Color(0xFF3E3E48),
    )
}

private data class EmberParticle(
    val xRatio: Float,
    val speedFactor: Float,
    val baseSize: Float,
)
