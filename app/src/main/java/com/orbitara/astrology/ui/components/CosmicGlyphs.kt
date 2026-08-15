package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import kotlin.math.floor

/**
 * Drawn cosmic marks used in place of keyboard emoji.
 *
 * Emoji render as the platform's cartoon glyph set — a different visual
 * language from everything else in the app, un-tintable, and the single strongest
 * "this was generated" signal a premium surface can carry. These are vector marks:
 * they take the app's own accent colours, scale to any size, and animate.
 *
 * Note this is deliberately separate from the astrological glyphs (Aries, Sun, Moon,
 * Mars and friends). Those are the domain's real notation, render as monochrome text
 * rather than colour emoji, and stay.
 */

/**
 * Four-point star with a soft bloom — the app's signature accent mark. Replaces the
 * four-pointed-star and sparkle characters used previously.
 *
 * @param glow strength of the surrounding bloom, 0f for a flat mark.
 */
@Composable
fun SparkMark(
    modifier: Modifier = Modifier,
    size: Dp = 16.dp,
    color: Color = AccentGold,
    glow: Float = 0.5f,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f

        if (glow > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.35f * glow), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(cx, cy),
                    radius = w * 0.5f
                ),
                radius = w * 0.5f,
                center = androidx.compose.ui.geometry.Offset(cx, cy)
            )
        }

        // Concave four-point star: long vertical/horizontal spikes pulled in at the
        // waist, which is what gives it the "sparkle" read rather than a plus sign.
        val spike = w * 0.5f
        val waist = w * 0.13f
        val path = Path().apply {
            moveTo(cx, cy - spike)
            quadraticTo(cx + waist, cy - waist, cx + spike, cy)
            quadraticTo(cx + waist, cy + waist, cx, cy + spike)
            quadraticTo(cx - waist, cy + waist, cx - spike, cy)
            quadraticTo(cx - waist, cy - waist, cx, cy - spike)
            close()
        }
        drawPath(path, color = color)
    }
}

/**
 * Star rating row. Replaces the hard-coded run of star characters, which had no
 * half-star and drifted off the app's icon set.
 */
@Composable
fun StarRating(
    rating: Float,
    modifier: Modifier = Modifier,
    starSize: Dp = 14.dp,
    color: Color = AccentGold,
    max: Int = 5,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val full = floor(rating).toInt()
        val hasHalf = (rating - full) >= 0.25f
        repeat(max) { index ->
            val icon = when {
                index < full -> Icons.Rounded.Star
                index == full && hasHalf -> Icons.Rounded.StarHalf
                else -> Icons.Rounded.StarOutline
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(starSize)
            )
        }
    }
}
