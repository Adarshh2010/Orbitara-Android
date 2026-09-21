package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.StardustGold
import kotlin.math.cos
import kotlin.math.sin

/**
 * Authentic NASA Solar Dynamics Observatory Coronal Observatory.
 *
 * Replaces generic AI dots and canvas particles with:
 * - Real NASA SDO 304 Å extreme ultraviolet coronal prominence video loop
 * - Subtle, slow-rotating golden coronal rays
 * - Incandescent solar corona glass bezel
 * - Authentic scientific observatory attribution
 */
@Composable
fun CelestialSunIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp
) {
    val isDark = OrbitaraTheme.colors.isDark

    val infiniteTransition = rememberInfiniteTransition(label = "solar_bezel_motion")

    // Slow, serene rotation of outer corona halo rays
    val coronaRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(48000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "corona_rotation"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // ── 1. Coronal Halo Rays Canvas (Clean geometric light rays, NO dots) ──
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = this.size.minDimension / 2f
            val coreRadius = radius * 0.70f

            // Atmospheric solar glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentGold.copy(alpha = if (isDark) 0.35f else 0.25f),
                        Color(0xFFFF8F00).copy(alpha = 0.15f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Outer Coronal Rays (Solar Wind Flare Streamers)
            rotate(coronaRotation, pivot = center) {
                val rayCount = 16
                for (i in 0 until rayCount) {
                    val angle = (i * 360f / rayCount) * (Math.PI / 180f)
                    val isMajor = i % 2 == 0
                    val rayLen = if (isMajor) radius * 0.95f else radius * 0.82f
                    val innerDist = coreRadius * 1.02f

                    val startX = center.x + (innerDist * cos(angle)).toFloat()
                    val startY = center.y + (innerDist * sin(angle)).toFloat()
                    val endX = center.x + (rayLen * cos(angle)).toFloat()
                    val endY = center.y + (rayLen * sin(angle)).toFloat()

                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFFD54F).copy(alpha = if (isMajor) 0.65f else 0.35f),
                                Color(0xFFFF6F00).copy(alpha = 0.20f),
                                Color.Transparent
                            ),
                            start = Offset(startX, startY),
                            end = Offset(endX, endY)
                        ),
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = if (isMajor) 2.2f else 1.2f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // ── 2. NASA SDO Real Coronal Plasma Video Viewport ──
        val videoSize = size * 0.68f
        Box(
            modifier = Modifier
                .size(videoSize)
                .clip(CircleShape)
                .border(
                    width = 1.5.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            StardustGold,
                            Color(0xFFFFB300),
                            Color(0xFFFF6F00),
                            StardustGold
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            CosmicVideoLoopPlayer(
                videoResId = R.raw.solar_corona_loop,
                shape = CircleShape,
                modifier = Modifier.size(videoSize)
            )

            // Inner limb atmospheric vignette for seamless blending
            Box(
                modifier = Modifier
                    .size(videoSize)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xFFE65100).copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.50f)
                            )
                        )
                    )
            )
        }
    }
}
