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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import kotlin.math.cos
import kotlin.math.sin

/**
 * Handcrafted alive animated micro-illustrations for the 5 onboarding focus dimensions.
 * Rendered in 120 FPS Compose Canvas with infinite transitions and interactive selection bloom.
 */
@Composable
fun CosmicFocusVisual(
    focusOption: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val transition = rememberInfiniteTransition(label = "focus_visual_clock")

    val rotateAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotateAngle"
    )

    val pulsePhase by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsePhase"
    )

    val goldColor = if (isSelected) AccentGold else AccentGold.copy(alpha = 0.65f)
    val secondaryColor = if (isSelected) AccentIvory else Color(0xFFC8A96E)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)

            // Selection aura bloom
            if (isSelected) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            goldColor.copy(alpha = 0.28f * pulsePhase),
                            goldColor.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = w * 0.58f
                    ),
                    radius = w * 0.58f,
                    center = center
                )
            }

            when {
                // 1. Love & that one person: Venusian twin-star infinity orbit
                focusOption.contains("Love", ignoreCase = true) -> {
                    val heartColor = if (isSelected) Color(0xFFFF4B6E) else Color(0xFFE57373)
                    val r = w * 0.22f
                    // Left and right celestial orbs with connector ribbon
                    val offsetDistance = r * 0.75f
                    val leftCenter = Offset(center.x - offsetDistance, center.y)
                    val rightCenter = Offset(center.x + offsetDistance, center.y)

                    // Intertwined gravitational ring
                    drawCircle(
                        color = goldColor.copy(alpha = 0.45f),
                        radius = r * 0.95f,
                        center = leftCenter,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = goldColor.copy(alpha = 0.45f),
                        radius = r * 0.95f,
                        center = rightCenter,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Left Venus Star
                    drawCircle(color = heartColor, radius = 3.dp.toPx() * pulsePhase, center = leftCenter)
                    drawCircle(color = AccentIvory, radius = 1.5.dp.toPx(), center = leftCenter)

                    // Right Solar Star
                    drawCircle(color = goldColor, radius = 3.dp.toPx() * pulsePhase, center = rightCenter)
                    drawCircle(color = AccentIvory, radius = 1.5.dp.toPx(), center = rightCenter)
                }

                // 2. Money, wealth & security: Jupiterian abundance seal with rotating cog rays
                focusOption.contains("Money", ignoreCase = true) || focusOption.contains("wealth", ignoreCase = true) -> {
                    val r = w * 0.32f
                    drawCircle(
                        color = goldColor.copy(alpha = 0.5f),
                        radius = r,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )

                    rotate(degrees = rotateAngle * 0.5f, pivot = center) {
                        for (i in 0 until 8) {
                            val deg = i * 45f
                            val rad = Math.toRadians(deg.toDouble())
                            val pX = (center.x + r * cos(rad)).toFloat()
                            val pY = (center.y + r * sin(rad)).toFloat()
                            drawCircle(color = secondaryColor, radius = 1.2.dp.toPx(), center = Offset(pX, pY))
                        }
                    }

                    // Central diamond seal
                    val path = Path().apply {
                        val dSize = 5.dp.toPx() * pulsePhase
                        moveTo(center.x, center.y - dSize)
                        lineTo(center.x + dSize, center.y)
                        lineTo(center.x, center.y + dSize)
                        lineTo(center.x - dSize, center.y)
                        close()
                    }
                    drawPath(path, color = goldColor)
                }

                // 3. Figuring out my life path: Polaris navigation compass
                focusOption.contains("life path", ignoreCase = true) || focusOption.contains("path", ignoreCase = true) -> {
                    val r = w * 0.30f
                    drawCircle(
                        color = goldColor.copy(alpha = 0.35f),
                        radius = r,
                        center = center,
                        style = Stroke(width = 0.9.dp.toPx())
                    )

                    rotate(degrees = -rotateAngle * 0.75f, pivot = center) {
                        // Compass needle rays
                        for (i in 0 until 4) {
                            val deg = i * 90f
                            val rad = Math.toRadians(deg.toDouble())
                            val endX = (center.x + r * 0.85f * cos(rad)).toFloat()
                            val endY = (center.y + r * 0.85f * sin(rad)).toFloat()
                            drawLine(
                                color = goldColor,
                                start = center,
                                end = Offset(endX, endY),
                                strokeWidth = 1.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Center star
                    drawCircle(color = AccentIvory, radius = 2.5.dp.toPx() * pulsePhase, center = center)
                }

                // 4. Calming my overactive mind: Lunar serenity breathing ripples
                focusOption.contains("mind", ignoreCase = true) || focusOption.contains("Calm", ignoreCase = true) -> {
                    val r = w * 0.28f
                    val wave1 = (pulsePhase - 0.7f) / 0.45f // 0f..1f
                    drawCircle(
                        color = Color(0xFF7182FB).copy(alpha = 0.45f * (1f - wave1)),
                        radius = r * (0.6f + 0.5f * wave1),
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = goldColor.copy(alpha = 0.55f),
                        radius = r * 0.6f,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(color = AccentIvory, radius = 3.dp.toPx(), center = center)
                }

                // 5. Work, ambition & next steps: Solar crest & ascending rays
                else -> {
                    val r = w * 0.30f
                    // Ascending chevron horizon
                    val crestPath = Path().apply {
                        moveTo(center.x - r, center.y + r * 0.4f)
                        lineTo(center.x, center.y - r * 0.6f)
                        lineTo(center.x + r, center.y + r * 0.4f)
                    }
                    drawPath(
                        crestPath,
                        color = goldColor,
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Sun ascending above crest
                    val sunCenter = Offset(center.x, center.y - r * 0.15f)
                    drawCircle(
                        color = goldColor.copy(alpha = 0.9f),
                        radius = 4.dp.toPx() * pulsePhase,
                        center = sunCenter
                    )
                    drawCircle(color = AccentIvory, radius = 2.dp.toPx(), center = sunCenter)
                }
            }
        }
    }
}
