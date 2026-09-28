package com.orbitara.astrology.ui.void_

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Orba: the 60-second reset.
 *
 * A plain disc holds the user's thought. Over the minute it shrinks, rises and fades,
 * while a slow breathing scale (about 5 s in, 5 s out) gives the eye something to follow.
 * No particles, no glow: the only motion is the disc itself, and the breath is held
 * still when the system asks for reduced motion.
 */
@OptIn(ExperimentalTextApi::class)
@Composable
fun VoidExperience(
    thoughtText: String,
    progress: Float,
    isNight: Boolean,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val palette = OrbitaraTheme.colors
    val motion = LocalMotionPreferences.current

    // One slow breath. Held still when reduced motion or a low-power device is detected.
    val breathScale: Float = if (motion.allowAmbientMotion) {
        val transition = rememberInfiniteTransition(label = "orba_breath")
        val value by transition.animateFloat(
            initialValue = 0.985f,
            targetValue = 1.015f,
            animationSpec = infiniteRepeatable(
                animation = tween(5000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "orba_breath_scale"
        )
        value
    } else {
        1f
    }

    val discFill = if (palette.isDark) palette.cardElevated else palette.card
    val ring = palette.accentGold
    val ink = palette.textPrimary

    val thoughtStyle = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        color = ink,
        lineHeight = 21.sp,
        textAlign = TextAlign.Center,
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.42f

        val easedProgress = easeOutCubic(progress)

        // Scale: 1.0 to a small distant point.
        val overallScale = lerp(1f, 0.04f, easedProgress) * breathScale

        // Drifts gently upward.
        val orbY = lerp(cy, cy * 0.45f, easedProgress)

        // The words fade first, then the disc itself in the last few seconds.
        val textAlpha = (1f - smoothStep(0.18f, 0.48f, progress)).coerceIn(0f, 1f)
        val fade = (1f - smoothStep(0.85f, 1f, progress)).coerceIn(0f, 1f)

        val baseRadius = 104f * density.density * overallScale
        val center = Offset(cx, orbY)

        if (fade > 0.01f && baseRadius > 0.5f) {
            drawCircle(
                color = discFill.copy(alpha = fade),
                radius = baseRadius,
                center = center,
            )
            drawCircle(
                color = ring.copy(alpha = 0.6f * fade),
                radius = baseRadius,
                center = center,
                style = Stroke(width = 1f * density.density),
            )
            // One quiet outer ring that thins out as the disc recedes.
            drawCircle(
                color = ring.copy(alpha = 0.18f * fade * (1f - easedProgress)),
                radius = baseRadius * 1.35f,
                center = center,
                style = Stroke(width = 0.8f * density.density),
            )
        }

        // The thought, written inside the disc.
        if (textAlpha > 0.02f && thoughtText.isNotBlank() && baseRadius > 22f) {
            val scaledFontSize = (thoughtStyle.fontSize.value * overallScale)
                .coerceIn(6f, 16f).sp
            val currentStyle = thoughtStyle.copy(
                fontSize = scaledFontSize,
                lineHeight = (scaledFontSize.value * 1.3f).sp,
                color = ink.copy(alpha = textAlpha),
            )

            val maxTextWidth = (baseRadius * 2f * 0.7f).coerceAtLeast(60f).toInt()

            val measuredText = textMeasurer.measure(
                text = AnnotatedString(thoughtText),
                style = currentStyle,
                maxLines = if (overallScale > 0.5f) 4 else 2,
                overflow = TextOverflow.Ellipsis,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxTextWidth),
            )

            drawText(
                textLayoutResult = measuredText,
                topLeft = Offset(
                    cx - (measuredText.size.width / 2f),
                    orbY - (measuredText.size.height / 2f),
                ),
            )
        }
    }
}

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun easeOutCubic(t: Float): Float {
    val t1 = 1f - t.coerceIn(0f, 1f)
    return 1f - t1 * t1 * t1
}
