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
 * ORBA — Pixelthoughts-inspired star-shrink & cosmic dissolution experience.
 *
 * 1. Background stars gently drift through deep space.
 * 2. The central glowing star holds the user's thought.
 * 3. As the 60s progress passes, it shrinks and rises into the vast cosmos.
 * 4. In the final phase (90%-100%), the thought star blends into the starfield,
 *    emits a soft stardust burst, and merges with the rest of the universe.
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

    // Moving Star field — drifting white & cosmic dots on dark sky
    val stars = remember {
        val rng = Random(42)
        List(110) {
            MovingStarPoint(
                baseX = rng.nextFloat(),
                baseY = rng.nextFloat(),
                speedX = (rng.nextFloat() - 0.5f) * 0.04f,
                speedY = -(rng.nextFloat() * 0.03f + 0.01f), // slow gentle upward drift
                brightness = rng.nextFloat() * 0.6f + 0.3f,
                radius = rng.nextFloat() * 1.4f + 0.5f,
                twinkleSpeed = rng.nextFloat() * 15f + 8f,
                twinkleOffset = rng.nextFloat() * 100f,
            )
        }
    }

    // Stardust burst particles generated when the star dissolves (at progress > 0.90)
    val burstParticles = remember {
        val rng = Random(1337)
        List(35) {
            val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
            val speed = rng.nextFloat() * 60f + 20f
            BurstParticle(
                angle = angle,
                speed = speed,
                radius = rng.nextFloat() * 2f + 1f,
                alphaFactor = rng.nextFloat() * 0.5f + 0.5f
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

        // Scale: 1.0 → 0.02 (tiny distant star pixel)
        val overallScale = lerp(1f, 0.02f, easedProgress) * breathScale

        // Y position drifts gently upward into the cosmos
        val orbY = lerp(cy, cy * 0.32f, easedProgress)

        // Text opacity fades as star shrinks (~35% through)
        val textAlpha = (1f - smoothStep(0.18f, 0.48f, progress)).coerceIn(0f, 1f)

        // Star glow fades as it recedes
        val glowFade = (1f - progress * 0.75f).coerceIn(0f, 1f)

        // Orb radius — base 110px equivalent at density
        val baseRadius = 110f * density.density * overallScale

        // ── 1. Draw moving background stars ──
        stars.forEach { star ->
            // Update position with drift and wrap around screen
            val curX = (star.baseX + star.speedX * progress * 3f).mod(1f)
            val curY = (star.baseY + star.speedY * progress * 3f).mod(1f)

            val sx = curX * w
            val sy = curY * h
            val twinkle = (sin((progress * star.twinkleSpeed + star.twinkleOffset)) * 0.35f + 0.65f)
                .coerceIn(0.15f, 1f)
            val alpha = (star.brightness * twinkle).coerceIn(0f, 1f)

            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = star.radius * density.density,
                center = Offset(sx, sy),
            )
        }

        // ── 2. Draw the Central Thought Star ──
        if (baseRadius > 0.8f) {
            // Dissolution factor at the very end (0.92 -> 1.0)
            val dissolutionAlpha = if (progress >= 0.92f) {
                (1f - (progress - 0.92f) / 0.08f).coerceIn(0f, 1f)
            } else 1f

            // Outer tomato glow
            val outerGlowRadius = baseRadius * 1.8f * glowPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowTomato.copy(alpha = 0.45f * glowFade * glowPulse * dissolutionAlpha),
                        glowTomato.copy(alpha = 0.12f * glowFade * dissolutionAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(cx, orbY),
                    radius = outerGlowRadius,
                ),
                radius = outerGlowRadius,
                center = Offset(cx, orbY),
            )

            // Inner orange glow
            val innerGlowRadius = baseRadius * 1.4f * glowPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glowOrange.copy(alpha = 0.55f * glowFade * glowPulse * dissolutionAlpha),
                        glowOrange.copy(alpha = 0.15f * glowFade * dissolutionAlpha),
                        Color.Transparent,
                    ),
                    center = Offset(cx, orbY),
                    radius = innerGlowRadius,
                ),
                radius = innerGlowRadius,
                center = Offset(cx, orbY),
            )

            // Core star body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        starWhite.copy(alpha = dissolutionAlpha),
                        starBodyColor.copy(alpha = dissolutionAlpha),
                        starBodyInner.copy(alpha = dissolutionAlpha),
                    ),
                    center = Offset(cx - baseRadius * 0.12f, orbY - baseRadius * 0.08f),
                    radius = baseRadius,
                ),
                radius = baseRadius,
                center = Offset(cx, orbY),
            )
        }

        // ── 3. Draw Stardust Burst Dissolution Effect (0.92 -> 1.0) ──
        if (progress >= 0.92f) {
            val burstProgress = ((progress - 0.92f) / 0.08f).coerceIn(0f, 1f)
            val burstAlpha = (1f - burstProgress)

            burstParticles.forEach { p ->
                val dist = p.speed * burstProgress * density.density
                val px = cx + cos(p.angle) * dist
                val py = orbY + sin(p.angle) * dist

                drawCircle(
                    color = Color(0xFFFFD700).copy(alpha = (p.alphaFactor * burstAlpha).coerceIn(0f, 1f)),
                    radius = p.radius * (1f + burstProgress * 0.5f) * density.density,
                    center = Offset(px, py),
                )
            }
        }

        // ── 4. Draw thought text inside the star ──
        if (textAlpha > 0.02f && thoughtText.isNotBlank() && baseRadius > 22f) {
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

private data class MovingStarPoint(
    val baseX: Float,
    val baseY: Float,
    val speedX: Float,
    val speedY: Float,
    val brightness: Float,
    val radius: Float,
    val twinkleSpeed: Float,
    val twinkleOffset: Float,
)

private data class BurstParticle(
    val angle: Float,
    val speed: Float,
    val radius: Float,
    val alphaFactor: Float,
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
