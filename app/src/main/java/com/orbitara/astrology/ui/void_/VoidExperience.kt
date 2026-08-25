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
 * ORBA — Luminous Celestial Orb inspired by the interaction philosophy of Pixel Thoughts.
 * 
 * Draws a breathing glowing celestial sphere that holds the user's thought and
 * gradually recedes into the infinite starry expanse over 60 seconds.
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

    // Infinite breathing transition (6s cycle: 3s inhale, 3s exhale)
    val infiniteTransition = rememberInfiniteTransition(label = "orb_breath")
    val breathScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    // Star field — 35 serene twinkling stars
    val stars = remember {
        val rng = Random(108)
        List(35) {
            StarPoint(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                brightness = rng.nextFloat() * 0.45f + 0.15f,
                radius = rng.nextFloat() * 1.5f + 0.5f,
                driftAngle = rng.nextFloat() * 360f,
                driftSpeed = rng.nextFloat() * 0.02f + 0.005f,
            )
        }
    }

    val coreOrbColor = if (isNight) Color(0xFFFFFBEB) else Color(0xFFFFFFFF)
    val warmGlowColor = if (isNight) Color(0xFFFDE68A) else Color(0xFFE0E7FF)
    val outerAuraColor = if (isNight) Color(0x30F59E0B) else Color(0x256366F1)
    val starColor = if (isNight) Color(0xFFE2E8F0) else Color(0xFFCBD5E1)

    val thoughtStyle = TextStyle(
        fontFamily = OrbitaraSerifFamily,
        fontSize = 17.sp,
        fontWeight = FontWeight.Normal,
        color = coreOrbColor,
        lineHeight = 24.sp,
        textAlign = TextAlign.Center,
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.42f // Centered slightly above vertical middle

        // ── 60-second progression math ──
        val easedProgress = easeOutCubic(progress)

        // Scale decreases smoothly from 1.0 down to 0.04 (tiny distant star)
        val overallScale = lerp(1f, 0.04f, easedProgress) * breathScale

        // Y position drifts gently upward into the upper sky
        val orbY = lerp(cy, cy * 0.45f, easedProgress)

        // Text opacity fades out as orb becomes too small to read (~after 35s)
        val textAlpha = (1f - smoothStep(0.28f, 0.65f, progress)).coerceIn(0f, 1f)

        // Orb radius calculations
        val baseRadius = 85f * density.density * overallScale
        val outerAuraRadius = baseRadius * 2.8f * glowPulse
        val innerGlowRadius = baseRadius * 1.6f * glowPulse

        // ── Draw background stars ──
        stars.forEach { star ->
            val starProgress = progress * star.driftSpeed
            val sx = (star.x + cos(star.driftAngle) * starProgress * 0.02f) * w
            val sy = (star.y + sin(star.driftAngle) * starProgress * 0.02f) * h
            val twinkle = (sin((progress * 40f + star.x * 10f)) * 0.25f + 0.75f).coerceIn(0.2f, 1f)
            val alpha = (star.brightness * twinkle * (0.6f + progress * 0.4f)).coerceIn(0f, 1f)

            drawCircle(
                color = starColor.copy(alpha = alpha),
                radius = star.radius * density.density,
                center = Offset(sx, sy),
            )
        }

        // ── Draw multi-layered luminous Orb aura ──
        if (outerAuraRadius > 1f) {
            // Outer diffuse aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        outerAuraColor.copy(alpha = (outerAuraColor.alpha * (1f - progress * 0.6f)).coerceIn(0f, 1f)),
                        Color.Transparent,
                    ),
                    center = Offset(cx, orbY),
                    radius = outerAuraRadius,
                ),
                radius = outerAuraRadius,
                center = Offset(cx, orbY),
            )

            // Inner warm luminous glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        warmGlowColor.copy(alpha = (0.55f * (1f - progress * 0.5f)).coerceIn(0f, 1f)),
                        Color.Transparent,
                    ),
                    center = Offset(cx, orbY),
                    radius = innerGlowRadius,
                ),
                radius = innerGlowRadius,
                center = Offset(cx, orbY),
            )
        }

        // ── Core Glowing Sphere ──
        val coreRadius = (baseRadius * 0.85f).coerceAtLeast(2.5f * density.density)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    coreOrbColor.copy(alpha = (0.95f * (1f - progress * 0.2f)).coerceIn(0f, 1f)),
                    warmGlowColor.copy(alpha = 0.75f),
                    Color.Transparent
                ),
                center = Offset(cx, orbY),
                radius = coreRadius,
            ),
            radius = coreRadius,
            center = Offset(cx, orbY),
        )

        // ── Draw Thought Text inside / anchored to the luminous Orb ──
        if (textAlpha > 0.02f && thoughtText.isNotBlank()) {
            val scaledFontSize = (thoughtStyle.fontSize.value * overallScale).coerceAtLeast(9f).sp
            val currentStyle = thoughtStyle.copy(
                fontSize = scaledFontSize,
                lineHeight = (scaledFontSize.value * 1.35f).sp,
                color = thoughtStyle.color.copy(alpha = textAlpha),
            )

            val maxTextWidth = (w * 0.70f * overallScale).coerceAtLeast(120f).toInt()

            val measuredText = textMeasurer.measure(
                text = AnnotatedString(thoughtText),
                style = currentStyle,
                maxLines = if (overallScale > 0.6f) 5 else 2,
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
    val driftAngle: Float,
    val driftSpeed: Float,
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

