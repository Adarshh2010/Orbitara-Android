package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberDeviceTilt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * One continuous sky behind every onboarding step.
 *
 * The world never resets. [stage] moves a camera through it: the planet travels its orbit, the
 * star layers parallax at different depths, the nebula drifts, the moon waxes and a
 * constellation draws itself segment by segment until the user's sky is complete at
 * [skyStage]. [impulse] is bumped each time the user presses Continue, and the world answers
 * with a brief pulse that rises from where the button sits and lights the orbit — the button is
 * physically connected to the sky.
 *
 * Everything animates in the draw phase: the composable reads its animation states only inside
 * the Canvas lambda, so the sky redraws every frame without recomposing anything.
 *
 * Reduce Motion: the camera snaps between positions, ambient drift and the pulse are off, and
 * the same information (the moon, the constellation, the planet's position) is still shown.
 * Purely decorative, so it is removed from the accessibility tree.
 */
@Composable
fun CelestialEnvironment(
    stage: Int,
    stageCount: Int,
    impulse: Int,
    modifier: Modifier = Modifier,
    skyStage: Int = stageCount - 1,
) {
    val motion = LocalMotionPreferences.current
    val reduce = motion.reduceMotion
    val ambient = motion.allowAmbientMotion
    val isDark = OrbitaraTheme.colors.isDark

    // Camera position along the journey. Read only inside the draw lambda.
    val journey: State<Float> = animateFloatAsState(
        targetValue = stage.toFloat(),
        animationSpec = if (reduce) snap() else OrbitaraMotion.celestial(),
        label = "celestial_journey",
    )

    // One slow, periodic clock for drift and twinkle. Every use of it completes a whole number
    // of cycles per period, so the restart at the end of the loop is invisible.
    val drift: State<Float> = if (ambient) {
        rememberInfiniteTransition(label = "celestial_drift").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(DRIFT_PERIOD_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "drift",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val pulse = remember { Animatable(0f) }
    LaunchedEffect(impulse, reduce) {
        if (impulse == 0 || reduce) return@LaunchedEffect
        pulse.snapTo(1f)
        pulse.animateTo(0f, tween(1100, easing = OrbitaraMotion.EaseEnter))
    }

    val tilt = rememberDeviceTilt(enabled = ambient)
    val stars = remember { buildStars(seed = 2071) }

    Canvas(modifier = modifier.clearAndSetSemantics { }) {
        val j = journey.value
        val d = drift.value
        val imp = pulse.value
        val t = tilt.value
        val journeyP = if (stageCount > 1) (j / (stageCount - 1)).coerceIn(0f, 1f) else 0f
        val skyP = (j / max(1, skyStage).toFloat()).coerceIn(0f, 1f)
        val travel = abs(stage - j).coerceIn(0f, 1f)

        val canvas = if (isDark) SystemDarkBackground else Color(0xFFFAF7F2)
        val ink = if (isDark) AccentIvory else Color(0xFF1C1917)
        val gold = AccentGold
        val blue = AccentBlue

        val camX = j * size.width * 0.07f
        val camY = j * size.height * 0.022f

        drawRect(canvas)
        drawMoon(isDark, canvas, ink, skyP, camX)
        drawDepth(isDark, blue, journeyP)
        drawStars(stars, isDark, ink, gold, camX, camY, d, t.roll, t.pitch, ambient)
        drawConstellation(isDark, ink, gold, skyP, camX, camY, t.roll, t.pitch)
        drawOrbitAndPlanet(isDark, gold, j, journeyP, travel, imp)
        drawGroundVignette(isDark, canvas)
    }
}

// ─── Scene layers ────────────────────────────────────────────────────────────────────────────

private const val DRIFT_PERIOD_MS = 360_000
private const val TWO_PI = (2.0 * PI).toFloat()

private class Star(
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val depth: Float,
    val phase: Float,
    val warm: Boolean,
) {
    /** Whole cycles of horizontal drift per clock period — depth-ordered, and loop-safe. */
    val driftCycles: Float = when {
        depth < 0.4f -> 1f
        depth < 0.8f -> 2f
        else -> 3f
    }
}

private fun buildStars(seed: Int): List<Star> {
    val rnd = Random(seed)
    fun layer(count: Int, depth: Float, rMin: Float, rMax: Float) = List(count) {
        Star(
            x = rnd.nextFloat(),
            y = rnd.nextFloat(),
            radiusDp = rMin + rnd.nextFloat() * (rMax - rMin),
            depth = depth,
            phase = rnd.nextFloat() * TWO_PI,
            warm = rnd.nextFloat() < 0.18f,
        )
    }
    return layer(110, 0.25f, 0.45f, 1.0f) +
        layer(46, 0.55f, 0.8f, 1.5f) +
        layer(14, 1f, 1.3f, 2.2f)
}

/** A small, original asterism that completes as the user's sky assembles. */
private val CONSTELLATION_POINTS = listOf(
    0.13f to 0.17f, 0.23f to 0.115f, 0.33f to 0.175f, 0.30f to 0.275f,
    0.19f to 0.30f, 0.41f to 0.245f, 0.48f to 0.14f,
)
private val CONSTELLATION_SEGMENTS = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 0, 2 to 5, 5 to 6)

/**
 * One still, barely-there gradient for depth — the sky is darker overhead than at the horizon.
 * Replaces two drifting coloured blobs (the "aurora" look nearly every generated app ships with).
 */
private fun DrawScope.drawDepth(isDark: Boolean, blue: Color, p: Float) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, blue.copy(alpha = if (isDark) 0.05f + 0.02f * p else 0.03f)),
        ),
    )
}

@Suppress("unused")
private fun DrawScope.drawNebula(isDark: Boolean, gold: Color, blue: Color, p: Float, d: Float, roll: Float, pitch: Float) {
    val w = size.width
    val h = size.height
    val sway = sin(d * TWO_PI * 3f)

    val warmCenter = Offset(
        w * (0.80f - 0.32f * p) + sway * w * 0.02f + roll * 14f * density,
        h * (0.20f + 0.12f * p) + pitch * 10f * density
    )
    val warmRadius = w * 0.9f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(gold.copy(alpha = if (isDark) 0.10f else 0.15f), Color.Transparent),
            center = warmCenter,
            radius = warmRadius,
        ),
        radius = warmRadius,
        center = warmCenter,
    )

    val coolCenter = Offset(
        w * (0.10f + 0.26f * p) + roll * 10f * density,
        h * (0.80f - 0.20f * p) - sway * h * 0.015f + pitch * 8f * density
    )
    val coolRadius = w * 0.95f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(blue.copy(alpha = if (isDark) 0.09f else 0.06f), Color.Transparent),
            center = coolCenter,
            radius = coolRadius,
        ),
        radius = coolRadius,
        center = coolCenter,
    )
}

private fun DrawScope.drawStars(
    stars: List<Star>,
    isDark: Boolean,
    ink: Color,
    gold: Color,
    camX: Float,
    camY: Float,
    d: Float,
    roll: Float,
    pitch: Float,
    ambient: Boolean,
) {
    val w = size.width
    val h = size.height
    for (s in stars) {
        var x = s.x * w - camX * s.depth - d * w * s.driftCycles + roll * 42f * s.depth * density
        x = ((x % w) + w) % w
        var y = s.y * h + camY * s.depth + pitch * 34f * s.depth * density
        y = ((y % h) + h) % h

        // Steady light. Twinkling points are the single most common tell of a generated app;
        // depth here comes from parallax alone.
        val twinkle = 0.85f
        val base = if (isDark) 0.22f + 0.58f * s.depth else 0.08f + 0.20f * s.depth
        val color = if (s.warm) gold else ink
        val r = s.radiusDp * density
        val c = Offset(x, y)

        drawCircle(color.copy(alpha = (base * twinkle).coerceIn(0f, 1f)), radius = r, center = c)
    }
}

private fun DrawScope.drawConstellation(
    isDark: Boolean,
    ink: Color,
    gold: Color,
    skyP: Float,
    camX: Float,
    camY: Float,
    roll: Float,
    pitch: Float,
) {
    val w = size.width
    val h = size.height
    fun point(i: Int): Offset {
        val (px, py) = CONSTELLATION_POINTS[i]
        return Offset(
            px * w - camX * 0.35f + roll * 18f * density,
            py * h + camY * 0.35f + pitch * 14f * density
        )
    }

    val revealed = skyP * CONSTELLATION_SEGMENTS.size
    val lineAlpha = if (isDark) 0.34f else 0.26f
    CONSTELLATION_SEGMENTS.forEachIndexed { i, (a, b) ->
        val f = (revealed - i).coerceIn(0f, 1f)
        if (f > 0f) {
            val start = point(a)
            val target = point(b)
            val end = Offset(start.x + (target.x - start.x) * f, start.y + (target.y - start.y) * f)
            drawLine(
                color = gold.copy(alpha = lineAlpha * f),
                start = start,
                end = end,
                strokeWidth = 0.8f * density,
                cap = StrokeCap.Round,
            )
        }
    }

    val pointAlpha = (if (isDark) 0.35f else 0.25f) + 0.45f * skyP
    for (i in CONSTELLATION_POINTS.indices) {
        val c = point(i)
        drawCircle(gold.copy(alpha = pointAlpha * 0.25f), radius = 4.5f * density, center = c)
        drawCircle(ink.copy(alpha = pointAlpha), radius = 1.5f * density, center = c)
    }
}

private fun DrawScope.drawMoon(isDark: Boolean, canvas: Color, ink: Color, skyP: Float, camX: Float) {
    val w = size.width
    val r = w * 0.017f
    val c = Offset(w * 0.86f - camX * 0.2f, size.height * 0.105f)
    drawCircle(ink.copy(alpha = if (isDark) 0.10f else 0.06f), radius = r * 2.6f, center = c)
    drawCircle(ink.copy(alpha = if (isDark) 0.85f else 0.50f), radius = r, center = c)
    // The shadow slides off as the sky completes: a thin crescent waxing to full.
    val shadowShift = r * 2.25f * (0.14f + skyP)
    drawCircle(canvas, radius = r * 1.03f, center = Offset(c.x - shadowShift, c.y))
}

private fun DrawScope.drawOrbitAndPlanet(
    isDark: Boolean,
    gold: Color,
    j: Float,
    journeyP: Float,
    travel: Float,
    pulse: Float,
) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.5f, h * (0.31f + 0.03f * sin(journeyP * PI.toFloat())))
    val rx = w * 0.72f
    val ry = w * 0.17f
    val tiltDeg = -14f
    val tiltRad = tiltDeg * PI.toFloat() / 180f

    fun onOrbit(deg: Float): Offset {
        val a = deg * PI.toFloat() / 180f
        val x = rx * cos(a)
        val y = ry * sin(a)
        return Offset(
            center.x + x * cos(tiltRad) - y * sin(tiltRad),
            center.y + x * sin(tiltRad) + y * cos(tiltRad),
        )
    }

    rotate(tiltDeg, pivot = center) {
        drawOval(
            color = gold.copy(alpha = (if (isDark) 0.15f else 0.20f) + 0.25f * pulse),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 0.9f * density),
        )
    }

    val angle = -200f + j * 26f

    // A short luminous wake, strongest while the planet is actually travelling.
    val trailStrength = 0.2f + 0.8f * travel
    for (k in 1..22) {
        val f = k / 22f
        val p = onOrbit(angle - 30f * f)
        drawCircle(
            color = gold.copy(alpha = 0.22f * (1f - f) * trailStrength),
            radius = (1.8f - 1.2f * f) * density,
            center = p,
        )
    }

    val pos = onOrbit(angle)
    val depthScale = 1f + 0.22f * sin(angle * PI.toFloat() / 180f)
    val r = w * 0.04f * depthScale
    // Small and quiet; on Continue the orbit and planet brighten slightly — no burst.
    val glowR = r * 2.2f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                gold.copy(alpha = (if (isDark) 0.12f else 0.08f) + 0.10f * pulse),
                Color.Transparent,
            ),
            center = pos,
            radius = glowR,
        ),
        radius = glowR,
        center = pos,
    )
    val light = Offset(pos.x - r * 0.38f, pos.y - r * 0.38f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(lerp(gold, Color.White, 0.5f), gold, lerp(gold, Color.Black, 0.45f)),
            center = light,
            radius = r * 1.5f,
        ),
        radius = r,
        center = pos,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = if (isDark) 0.5f else 0.28f)),
            center = light,
            radius = r * 1.7f,
        ),
        radius = r,
        center = pos,
    )
    rotate(-18f, pivot = pos) {
        drawOval(
            color = gold.copy(alpha = if (isDark) 0.5f else 0.6f),
            topLeft = Offset(pos.x - r * 1.75f, pos.y - r * 0.42f),
            size = Size(r * 3.5f, r * 0.84f),
            style = Stroke(width = 0.9f * density),
        )
    }
}

/** The world's answer to Continue: a soft pulse rising from where the button sits. */
private fun DrawScope.drawPulse(gold: Color, pulse: Float) {
    if (pulse <= 0.001f) return
    val w = size.width
    val h = size.height
    val t = 1f - pulse
    val origin = Offset(w * 0.5f, h * 0.885f)

    drawCircle(
        color = gold.copy(alpha = 0.20f * pulse),
        radius = w * (0.05f + 0.38f * t),
        center = origin,
        style = Stroke(width = 1f * density),
    )
    for (i in 0 until 16) {
        val a = i / 16f * TWO_PI + 0.3f
        val spread = 0.7f + 0.3f * ((i * 37) % 10) / 10f
        val dist = w * (0.05f + 0.30f * t) * spread
        val p = Offset(
            origin.x + cos(a) * dist,
            origin.y + sin(a) * dist * 0.55f - t * h * 0.06f,
        )
        drawCircle(gold.copy(alpha = 0.55f * pulse), radius = (1.9f - t) * density, center = p)
    }
}

/** Keeps the lower half calm so inputs and the CTA always read cleanly over the sky. */
private fun DrawScope.drawGroundVignette(isDark: Boolean, canvas: Color) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, canvas.copy(alpha = if (isDark) 0.6f else 0.45f)),
            startY = size.height * 0.5f,
            endY = size.height,
        ),
    )
}
