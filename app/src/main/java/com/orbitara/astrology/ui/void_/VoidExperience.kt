package com.orbitara.astrology.ui.void_

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * ORBA — Pixelthoughts-inspired star-shrink experience.
 *
 * Draws the iconic glowing celestial star (grey body with tomato/orange glow)
 * that holds the user's thought in bold text, and gradually shrinks it over
 * 60 seconds until it becomes a tiny distant star in the night sky.
 *
 * Background: dark navy sky with twinkling white stars.
 * Star: #DDD body with box-shadow tomato outer + orange inner glow.
 * Text: bold Lato-style (DM Sans Bold) inside the star, dark text.
 *
 * Inspired by pixelthoughts.co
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

    // Infinite breathing transition (6s cycle)
    val infiniteTransition = rememberInfiniteTransition(label = "orb_breath")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.97f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    // Star field — twinkling white dots on dark sky
    val stars = remember {
        val rng = Random(42)
        List(80) {
            StarPoint(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                brightness = rng.nextFloat() * 0.6f + 0.2f,
                radius = rng.nextFloat() * 1.2f + 0.4f,
                twinkleSpeed = rng.nextFloat() * 20f + 10f,
                twinkleOffset = rng.nextFloat() * 100f,
            )
        }
    }

    // Pixelthoughts colour palette
    val starBodyColor = Color(0xFFDDDDDD)
    val starBodyInner = Color(0xFFCCCCCC)
    val glowTomato = Color(0xFFFF6347)
    val glowOrange = Color(0xFFFFA500)
    val starWhite = Color(0xFFEEEEEE)

    val thoughtStyle = TextStyle(
        fontFamily = OrbitaraSansFamily,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF111111),
        lineHeight = 20.sp,
        textAlign = TextAlign.Center,
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.42f

        // ── 60-second progression math ──
        val easedProgress = easeOutCubic(progress)

        // Scale: 1.0 → 0.02 (tiny distant pixel)
        val overallScale = lerp(1f, 0.02f, easedProgress) * breathScale

        // Y position drifts gently upward
        val orbY = lerp(cy, cy * 0.35f, easedProgress)

        // Text opacity fades as star shrinks (~35% through)
        val textAlpha = (1f - smoothStep(0.2f, 0.55f, progress)).coerceIn(0f, 1f)

        // Star glow fades as it recedes
        val glowFade = (1f - progress * 0.7f).coerceIn(0f, 1f)

        // Orb radius — base 150px equivalent at density
        val baseRadius = 110f * density.density * overallScale

        // ── Draw background stars ──
        stars.forEach { star ->
            val sx = star.x * w
            val sy = star.y * h
            val twinkle = (sin((progress * star.twinkleSpeed + star.twinkleOffset)) * 0.3f + 0.7f)
                .coerceIn(0.15f, 1f)
            val alpha = (star.brightness * twinkle).coerceIn(0f, 1f)

            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = star.radius * density.density,
                center = Offset(sx, sy),
            )
        }

        // Only draw the star if radius > 1 pixel
        if (baseRadius > 1f) {
            // ── Outer tomato glow ──
            val outerGlowRadius = baseRadius * 1.8f * glowPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowTomato.copy(alpha = 0.4f * glowFade * glowPulse),
                        glowTomato.copy(alpha = 0.12f * glowFade),
                        Color.Transparent,
                    ),
                    center = Offset(cx, orbY),
                    radius = outerGlowRadius,
                ),
                radius = outerGlowRadius,
                center = Offset(cx, orbY),
            )

            // ── Inner orange glow ──
            val innerGlowRadius = baseRadius * 1.4f * glowPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowOrange.copy(alpha = 0.5f * glowFade * glowPulse),
                        glowOrange.copy(alpha = 0.15f * glowFade),
                        Color.Transparent,
                    ),
                    center = Offset(cx, orbY),
                    radius = innerGlowRadius,
                ),
                radius = innerGlowRadius,
                center = Offset(cx, orbY),
            )

            // ── Core star body (grey circle with subtle 3D shading) ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        starWhite,
                        starBodyColor,
                        starBodyInner,
                    ),
                    center = Offset(cx - baseRadius * 0.12f, orbY - baseRadius * 0.08f),
                    radius = baseRadius,
                ),
                radius = baseRadius,
                center = Offset(cx, orbY),
            )

            // Subtle inner shadow for 3D depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x18000000),
                    ),
                    center = Offset(cx + baseRadius * 0.25f, orbY + baseRadius * 0.25f),
                    radius = baseRadius * 0.85f,
                ),
                radius = baseRadius,
                center = Offset(cx, orbY),
            )
        }

        // ── Draw thought text inside the star ──
        if (textAlpha > 0.02f && thoughtText.isNotBlank() && baseRadius > 20f) {
            val scaledFontSize = (thoughtStyle.fontSize.value * overallScale)
                .coerceIn(6f, 16f).sp
            val currentStyle = thoughtStyle.copy(
                fontSize = scaledFontSize,
                lineHeight = (scaledFontSize.value * 1.25f).sp,
                color = thoughtStyle.color.copy(alpha = textAlpha),
            )

            // Text fits within 70% of star diameter
            val maxTextWidth = (baseRadius * 2f * 0.7f).coerceAtLeast(60f).toInt()

            val measuredText = textMeasurer.measure(
                text = AnnotatedString(thoughtText),
                style = currentStyle,
                maxLines = if (overallScale > 0.5f) 4 else 2,
                constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxTextWidth),
            )

            val textX = cx - (measuredText.size.width / 2f)
            val textY = orbY - (measuredText.size.height / 2f)

            drawText(
                textLayoutResult = measuredText,
                topLeft = Offset(textX, textY),
            )
        }
    }
}

private data class StarPoint(
    val x: Float,
    val y: Float,
    val brightness: Float,
    val radius: Float,
    val twinkleSpeed: Float,
    val twinkleOffset: Float,
)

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
