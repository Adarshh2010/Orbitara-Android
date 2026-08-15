package com.orbitara.astrology.ui.premium.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.cos
import kotlin.math.sin

/**
 * The ground every purchase surface sits on.
 *
 * One vertical wash and one drifting radial glow, in the surface's own [PaywallPalette.glow].
 * That is the entire background. The screens this replaces each ran two large radial
 * gradients orbiting on a 35-second loop plus a blurred bloom behind the hero plus a shimmer
 * sweep on the CTA — three simultaneous infinite transitions, each recomposing and redrawing
 * a full-screen layer every frame, for decoration nobody was looking at. On a mid-range
 * Android that is the difference between a paywall that feels expensive and one that stutters
 * while you read the price.
 *
 * ### Why it is drawn, not composed
 *
 * Everything here is a single [drawBehind] on one node. Nested `Box`es with gradient
 * backgrounds and `Modifier.blur` each add a layer the compositor has to allocate and blend;
 * two overlapping full-screen blurs on a 1080p phone is several megabytes of offscreen buffer
 * per frame. A radial gradient with a soft alpha falloff produces the same soft bloom with no
 * offscreen pass at all.
 *
 * ### Motion
 *
 * The drift is gated on [com.orbitara.astrology.utils.MotionPreferences.allowAmbientMotion],
 * checked *before* `rememberInfiniteTransition` is created. An infinite transition that is
 * created and then ignored still invalidates its scope every frame forever, so gating the
 * value instead of the creation would honour the accessibility setting visually while still
 * burning the battery it was set to save.
 */
@Composable
fun CosmicBackground(
    palette: PaywallPalette,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current

    // Screenshot tests and @Preview must render the same still frame every time.
    val animate = motion.allowAmbientMotion && !LocalInspectionMode.current

    val phase = if (animate) {
        val transition = rememberInfiniteTransition(label = "cosmic_drift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2 * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                // Deliberately slow. At 48 seconds a full cycle the movement is below the
                // threshold at which the eye tracks it, which is what makes the screen feel
                // alive rather than animated.
                animation = tween(48_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "phase",
        ).value
    } else {
        // A fixed phase that places the glow high and slightly left — where the hero is —
        // so the still version is the composition the moving one passes through, not a
        // corner case of it.
        remember { mutableFloatStateOf(0.8f) }.floatValue
    }

    // No semantics, deliberately: a Box whose only modifier is drawBehind contributes no
    // semantics node, so TalkBack skips it without needing an explicit suppression.
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to PaywallTokens.GroundElevated,
                        0.55f to PaywallTokens.Ground,
                        1f to PaywallTokens.Ground,
                    )
                )
                drawDriftingGlow(palette.glow, phase)
            }
    )
}

/**
 * One soft radial bloom, positioned on a slow Lissajous path.
 *
 * The horizontal and vertical components use different multiples of the phase, so the glow
 * traces an open figure rather than a circle — a circular orbit is recognisably a loop within
 * a few seconds of watching, and once recognised it reads as a spinner.
 */
private fun DrawScope.drawDriftingGlow(glow: Color, phase: Float) {
    val centre = Offset(
        x = size.width * (0.5f + 0.18f * cos(phase)),
        y = size.height * (0.24f + 0.10f * sin(phase * 0.7f)),
    )
    val radius = size.width * 1.05f

    drawCircle(
        brush = Brush.radialGradient(
            // Four stops rather than two: a two-stop radial gradient has a visible edge
            // where it meets the ground, which on a dark background reads as a grey disc.
            0f to glow.copy(alpha = 0.55f),
            0.35f to glow.copy(alpha = 0.26f),
            0.7f to glow.copy(alpha = 0.07f),
            1f to Color.Transparent,
            center = centre,
            radius = radius,
        ),
        radius = radius,
        center = centre,
    )
}

/**
 * The concentric ring system every hero is built on.
 *
 * Three hairline rings at different radii, rotating at different rates and directions, with
 * optional nodes riding the outermost. This is the one piece of ambient motion the design
 * keeps, because it is the piece that carries meaning: an orbit is what the product *is*.
 *
 * Drawn on a single Canvas with `rotate` applied per ring inside the draw scope, rather than
 * as three `Modifier.rotate` layers. Modifier rotation forces each ring into its own graphics
 * layer; rotating inside the draw pass is a matrix concat with no allocation.
 *
 * @param progress 0..1 reveal, for the entrance. Rings draw as partial arcs below 1, which is
 *   what makes the hero appear to be *cast* rather than faded in.
 */
@Composable
fun OrbitalRings(
    palette: PaywallPalette,
    modifier: Modifier = Modifier,
    progress: Float = 1f,
    nodes: List<Float> = DefaultNodeAngles,
) {
    val motion = LocalMotionPreferences.current
    val animate = motion.allowAmbientMotion && !LocalInspectionMode.current

    val spin = if (animate) {
        val transition = rememberInfiniteTransition(label = "orbit")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(64_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "spin",
        ).value
    } else {
        // A non-zero rest angle, so the dashed rings do not line their gaps up with the
        // node positions and look like a broken circle.
        14f
    }

    Box(
        modifier = modifier
            .drawBehind {
                val centre = Offset(size.width / 2f, size.height / 2f)
                val outer = size.minDimension / 2f

                drawRing(centre, outer, spin, palette.accent.copy(alpha = 0.34f), 1.1f, progress)
                drawRing(centre, outer * 0.78f, -spin * 0.62f, palette.accent.copy(alpha = 0.2f), 0.9f, progress)
                drawRing(centre, outer * 0.54f, spin * 0.38f, palette.accent.copy(alpha = 0.12f), 0.8f, progress)

                if (progress > 0.6f) {
                    val nodeAlpha = ((progress - 0.6f) / 0.4f).coerceIn(0f, 1f)
                    nodes.forEach { angle ->
                        val rad = Math.toRadians((angle + spin).toDouble())
                        drawCircle(
                            color = palette.accent.copy(alpha = 0.9f * nodeAlpha),
                            radius = 2.6.dp.toPx(),
                            center = Offset(
                                x = centre.x + outer * cos(rad).toFloat(),
                                y = centre.y + outer * sin(rad).toFloat(),
                            ),
                        )
                    }
                }
            }
    )
}

/** Node positions that read as planetary rather than evenly spaced. */
private val DefaultNodeAngles = listOf(-64f, 28f, 152f, 214f)

private fun DrawScope.drawRing(
    centre: Offset,
    radius: Float,
    rotation: Float,
    color: Color,
    widthDp: Float,
    progress: Float,
) {
    if (progress <= 0f || radius <= 0f) return
    val stroke = Stroke(width = widthDp.dp.toPx())
    if (progress >= 1f) {
        drawCircle(color = color, radius = radius, center = centre, style = stroke)
        return
    }
    // Partial sweep during the entrance. Starting at -90° means the arc grows from the top,
    // which reads as drawing rather than as an arbitrary wedge.
    drawArc(
        color = color,
        startAngle = -90f + rotation,
        sweepAngle = 360f * progress,
        useCenter = false,
        topLeft = Offset(centre.x - radius, centre.y - radius),
        size = androidx.compose.ui.geometry.Size(radius * 2, radius * 2),
        style = stroke,
    )
}
