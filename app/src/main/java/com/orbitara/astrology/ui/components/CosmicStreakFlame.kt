package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * A bespoke, living Duolingo-grade celestial flame component.
 *
 * Replaces generic flat Material icons with a multi-layered, organic sacred flame:
 * - Animated dancing flame tongues with fluid Bezier curves
 * - Multi-tiered gradient core (Solar Amber -> Luminous Gold -> White-hot Nucleus)
 * - Rising stardust ember particles with gentle sine-wave horizontal drift
 * - Radiant pulsing atmospheric aura
 */
@Composable
fun CosmicStreakFlame(
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    isActive: Boolean = true,
    emberCount: Int = 4
) {
    val infiniteTransition = rememberInfiniteTransition(label = "CosmicFlameAnimation")

    // Primary flame tongue sway & breathing
    val swayPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "FlameSway"
    )

    val flameHeightPulse by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "FlameHeightPulse"
    )

    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AuraPulse"
    )

    // Pre-calculated ember particles
    val embers = remember(emberCount) {
        List(emberCount) { index ->
            EmberParticle(
                xRatio = 0.35f + (index * 0.12f),
                speedFactor = 0.8f + (index * 0.25f),
                baseSize = 1.2f + (index % 3) * 0.6f
            )
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height

            if (!isActive) {
                // Dormant / unlit celestial ember
                drawDormantFlame(w, h)
                return@Canvas
            }

            val centerX = w / 2f
            val baseY = h * 0.92f

            // ── 1. Atmospheric Radiant Aura ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFF9E44).copy(alpha = 0.35f * auraPulse),
                        Color(0xFFFF5E36).copy(alpha = 0.12f * auraPulse),
                        Color.Transparent
                    ),
                    center = Offset(centerX, h * 0.65f),
                    radius = w * 0.85f
                )
            )

            // Dynamic flame sway offsets
            val swayX = sin(swayPhase.toDouble()).toFloat() * (w * 0.05f)
            val tipX = centerX + swayX
            val tipY = h * (0.08f + (1f - flameHeightPulse) * 0.08f)

            // ── 2. Outer Solar Flame (Vibrant Deep Amber/Orange) ──
            val outerFlamePath = Path().apply {
                moveTo(centerX, baseY)
                // Left curve up to tip
                cubicTo(
                    w * 0.05f, baseY * 0.82f,
                    w * 0.12f, h * 0.42f,
                    tipX, tipY
                )
                // Right curve down from tip
                cubicTo(
                    w * 0.88f, h * 0.42f,
                    w * 0.95f, baseY * 0.82f,
                    centerX, baseY
                )
                close()
            }

            drawPath(
                path = outerFlamePath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFB300), // Bright gold tip
                        Color(0xFFFF6D00), // Solar orange
                        Color(0xFFD84315)  // Deep ember base
                    ),
                    startY = tipY,
                    endY = baseY
                )
            )

            // ── 3. Middle Core Flame (Luminous Champagne / Solar Heart) ──
            scale(scaleX = 0.65f, scaleY = 0.72f, pivot = Offset(centerX, baseY)) {
                val midTipX = centerX - swayX * 0.5f
                val midTipY = h * 0.18f

                val midFlamePath = Path().apply {
                    moveTo(centerX, baseY)
                    cubicTo(
                        w * 0.18f, baseY * 0.78f,
                        w * 0.22f, h * 0.46f,
                        midTipX, midTipY
                    )
                    cubicTo(
                        w * 0.78f, h * 0.46f,
                        w * 0.82f, baseY * 0.78f,
                        centerX, baseY
                    )
                    close()
                }

                drawPath(
                    path = midFlamePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFF9C4), // Pale celestial light
                            Color(0xFFFFEE58), // Luminous yellow
                            Color(0xFFFF9800)  // Gold base
                        ),
                        startY = midTipY,
                        endY = baseY
                    )
                )
            }

            // ── 4. Inner White-Hot Nucleus ──
            scale(scaleX = 0.32f, scaleY = 0.40f, pivot = Offset(centerX, baseY)) {
                val innerPath = Path().apply {
                    moveTo(centerX, baseY)
                    cubicTo(
                        w * 0.28f, baseY * 0.85f,
                        w * 0.30f, h * 0.55f,
                        centerX, h * 0.35f
                    )
                    cubicTo(
                        w * 0.70f, h * 0.55f,
                        w * 0.72f, baseY * 0.85f,
                        centerX, baseY
                    )
                    close()
                }

                drawPath(
                    path = innerPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF),
                            Color(0xFFFFF59D)
                        ),
                        startY = h * 0.35f,
                        endY = baseY
                    )
                )
            }

            // ── 5. Rising Stardust Embers ──
            embers.forEachIndexed { i, ember ->
                val particleProgress = ((swayPhase * ember.speedFactor + (i * 1.5f)) % (2 * Math.PI)).toFloat() / (2 * Math.PI).toFloat()
                val emberY = baseY - (particleProgress * (baseY * 1.1f))
                val emberDrift = sin((swayPhase * 1.5f + i).toDouble()).toFloat() * (w * 0.12f)
                val emberX = (w * ember.xRatio) + emberDrift
                val emberAlpha = (sin(particleProgress * Math.PI).toFloat()).coerceIn(0f, 1f)

                drawCircle(
                    color = Color(0xFFFFE082).copy(alpha = emberAlpha * 0.85f),
                    radius = ember.baseSize.dp.toPx() * (1f - particleProgress * 0.4f),
                    center = Offset(emberX, emberY)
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
        color = Color(0xFF3E3E48)
    )
}

private data class EmberParticle(
    val xRatio: Float,
    val speedFactor: Float,
    val baseSize: Float
)
