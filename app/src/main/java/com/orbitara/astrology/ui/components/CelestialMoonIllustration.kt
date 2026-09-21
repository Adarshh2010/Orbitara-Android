package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.OrbitaraTheme

/**
 * Authentic NASA Scientific Visualization Studio Lunar Observatory.
 *
 * Displays a real NASA Lunar Reconnaissance Orbiter high-resolution lunar phase cycle loop,
 * surrounded by an ethereal silver-starlight atmospheric halo and an astronomical bezel.
 */
@Composable
fun CelestialMoonIllustration(
    modifier: Modifier = Modifier,
    size: Dp = 180.dp
) {
    val isDark = OrbitaraTheme.colors.isDark

    val infiniteTransition = rememberInfiniteTransition(label = "lunar_halo_breath")
    val haloBreath by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_breath"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        // ── 1. Silvery Lunar Atmospheric Halo ──
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = (this.size.minDimension / 2f) * haloBreath

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFD6E4F0).copy(alpha = if (isDark) 0.28f else 0.20f),
                        Color(0xFF8FA9C4).copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        // ── 2. Real NASA Lunar Surface MP4 Video Viewport ──
        val videoSize = size * 0.76f
        Box(
            modifier = Modifier
                .size(videoSize)
                .clip(CircleShape)
                .border(
                    width = 1.2.dp,
                    brush = Brush.sweepGradient(
                        listOf(
                            Color(0xFFE8EEF5),
                            Color(0xFF9FB2C8),
                            Color(0xFFD0DCE8),
                            Color(0xFFE8EEF5)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            CosmicVideoLoopPlayer(
                videoResId = R.raw.lunar_phase_loop,
                modifier = Modifier.size(videoSize)
            )

            // Very subtle lunar edge vignette
            Box(
                modifier = Modifier
                    .size(videoSize)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.35f)
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }
    }
}
