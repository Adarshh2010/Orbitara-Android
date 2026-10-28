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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.withTransform
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.LocalMotionPreferences

/**
 * Orba: the 60-second reset.
 *
 * A plain disc holds the user's thought. Over the minute the disc and the words inside it
 * shrink together, so the worry visibly gets smaller while it can still be read. Near the end
 * the disc becomes one small point of warm light, which brightens once and goes out: the minute
 * is over. A slow breathing scale (about 5 s in, 5 s out) gives the eye something to follow and
 * is held still when the system asks for reduced motion. No particles, no rays.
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
    // The point of light it ends as: warm white at night, the gold accent by day.
    val starCore = if (palette.isDark) Color(0xFFFFF4DA) else palette.accentGold

    val baseRadiusPx = with(density) { 104.dp.toPx() }
    // The thought is laid out once, at full size, to fit inside the disc. Each frame only scales
    // it with the disc, so the words shrink smoothly instead of re-wrapping.
    val measured = remember(thoughtText, ink, density) {
        if (thoughtText.isBlank()) null else textMeasurer.measure(
            text = AnnotatedString(thoughtText.trim()),
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = ink,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
            ),
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            constraints = androidx.compose.ui.unit.Constraints(maxWidth = (baseRadiusPx * 2f * 0.7f).toInt()),
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.42f

        // How far the disc has receded: slow at first, so the words stay readable for most of
        // the minute, then on to a distant point by about 53 seconds.
        val shrink = smoothStep(0.04f, 0.88f, progress)
        val overallScale = lerp(1f, 0.03f, shrink) * breathScale
        val orbY = lerp(cy, cy * 0.5f, shrink)
        val center = Offset(cx, orbY)
        val radius = baseRadiusPx * overallScale

        // The disc gives way to the point of light between about 50 and 56 seconds.
        val discAlpha = (1f - smoothStep(0.84f, 0.92f, progress)).coerceIn(0f, 1f)
        val textAlpha = (1f - smoothStep(0.70f, 0.84f, progress)).coerceIn(0f, 1f)
        val starIn = smoothStep(0.84f, 0.93f, progress)
        val starOut = 1f - smoothStep(0.95f, 1f, progress)
        val starAlpha = (starIn * starOut).coerceIn(0f, 1f)

        if (discAlpha > 0.01f && radius > 0.5f) {
            drawCircle(color = discFill.copy(alpha = discAlpha), radius = radius, center = center)
            drawCircle(
                color = ring.copy(alpha = 0.6f * discAlpha),
                radius = radius,
                center = center,
                style = Stroke(width = 1f * density.density),
            )
            // One quiet outer ring that thins out as the disc recedes.
            drawCircle(
                color = ring.copy(alpha = 0.18f * discAlpha * (1f - shrink)),
                radius = radius * 1.35f,
                center = center,
                style = Stroke(width = 0.8f * density.density),
            )
        }

        // The thought, inside the disc, getting smaller with it.
        if (measured != null && textAlpha > 0.02f) {
            withTransform({ scale(overallScale, overallScale, pivot = center) }) {
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(center.x - measured.size.width / 2f, center.y - measured.size.height / 2f),
                    alpha = textAlpha,
                )
            }
        }

        // The point of light: a soft halo and a small bright core. It brightens once, then goes out.
        if (starAlpha > 0.01f) {
            val glow = (3f + 9f * starIn) * density.density
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(starCore.copy(alpha = 0.55f * starAlpha), starCore.copy(alpha = 0f)),
                    center = center,
                    radius = glow * 2.6f,
                ),
                radius = glow * 2.6f,
                center = center,
            )
            drawCircle(color = starCore.copy(alpha = starAlpha), radius = 2.2f * density.density, center = center)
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
