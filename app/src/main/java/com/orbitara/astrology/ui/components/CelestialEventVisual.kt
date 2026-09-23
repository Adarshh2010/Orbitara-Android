package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.CosmicEventsRepository.EventType
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * A small engraved diagram for each kind of sky event.
 *
 * Monochrome gold hairlines on a transparent ground, so it sits on the page's own canvas in
 * both light and dark themes. Each plate shows the geometry of the event (what is lined up
 * with what) rather than a painted picture: no glow, no corona blobs, no sparkle.
 *
 * When [animated] is true and the system allows motion, the plate fades in once. It never
 * loops.
 */
@Composable
fun CelestialEventVisual(
    eventType: EventType,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val gold = OrbitaraTheme.colors.accentGold
    val canvas = OrbitaraTheme.colors.canvas
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val runReveal = animated && !reduceMotion

    val reveal = remember(eventType) { Animatable(if (runReveal) 0f else 1f) }
    LaunchedEffect(eventType, runReveal) {
        if (runReveal) {
            reveal.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing))
        } else {
            reveal.snapTo(1f)
        }
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val ink = gold.copy(alpha = gold.alpha * reveal.value)
            when (eventType) {
                EventType.SOLAR_ECLIPSE -> drawSolarEclipsePlate(ink, canvas)
                EventType.LUNAR_ECLIPSE -> drawLunarEclipsePlate(ink)
                EventType.METEOR_SHOWER -> drawMeteorShowerPlate(ink)
                EventType.SUPERMOON -> drawFullMoonPlate(ink, perigee = true)
                EventType.FULL_MOON -> drawFullMoonPlate(ink, perigee = false)
                EventType.CONJUNCTION -> drawConjunctionPlate(ink)
                EventType.OPPOSITION -> drawOppositionPlate(ink)
                EventType.EQUINOX -> drawEquinoxPlate(ink)
                EventType.RETROGRADE -> drawRetrogradePlate(ink)
            }
        }
    }
}

private fun DrawScope.hairline(): Float = 1.dp.toPx()

/** Sun ringed by short engraved rays, with the Moon's disc covering it. */
private fun DrawScope.drawSolarEclipsePlate(ink: Color, canvas: Color) {
    val c = center
    val r = min(size.width, size.height) * 0.26f
    val w = hairline()
    for (i in 0 until 36) {
        val a = Math.toRadians(i * 10.0)
        val inner = r * 1.18f
        val outer = r * (if (i % 3 == 0) 1.42f else 1.30f)
        drawLine(
            color = ink.copy(alpha = ink.alpha * 0.55f),
            start = Offset(c.x + inner * cos(a).toFloat(), c.y + inner * sin(a).toFloat()),
            end = Offset(c.x + outer * cos(a).toFloat(), c.y + outer * sin(a).toFloat()),
            strokeWidth = w,
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = ink, radius = r * 1.06f, center = c, style = Stroke(width = w))
    // The Moon's disc: filled with the page colour so it reads as a cut-out in either theme.
    drawCircle(color = canvas, radius = r, center = c)
    drawCircle(color = ink, radius = r, center = c, style = Stroke(width = w * 1.2f))
}

/** Moon passing through the Earth's shadow, shown as a dashed umbra circle. */
private fun DrawScope.drawLunarEclipsePlate(ink: Color) {
    val c = center
    val r = min(size.width, size.height) * 0.22f
    val w = hairline()
    val umbraCenter = Offset(c.x - r * 0.9f, c.y)
    drawCircle(
        color = ink.copy(alpha = ink.alpha * 0.6f),
        radius = r * 1.9f,
        center = umbraCenter,
        style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f))
    )
    drawCircle(color = ink.copy(alpha = ink.alpha * 0.18f), radius = r, center = c)
    drawCircle(color = ink, radius = r, center = c, style = Stroke(width = w * 1.2f))
}

/** Meteor paths fanning out from a single radiant. */
private fun DrawScope.drawMeteorShowerPlate(ink: Color) {
    val radiant = Offset(size.width * 0.72f, size.height * 0.28f)
    val w = hairline()
    val len = min(size.width, size.height) * 0.55f
    val angles = listOf(150.0, 165.0, 185.0, 205.0, 125.0, 225.0)
    angles.forEachIndexed { i, deg ->
        val a = Math.toRadians(deg)
        val start = len * (0.18f + 0.06f * (i % 3))
        val end = len * (0.55f + 0.12f * ((i + 1) % 3))
        drawLine(
            color = ink.copy(alpha = ink.alpha * (if (i < 3) 0.85f else 0.5f)),
            start = Offset(radiant.x + start * cos(a).toFloat(), radiant.y + start * sin(a).toFloat()),
            end = Offset(radiant.x + end * cos(a).toFloat(), radiant.y + end * sin(a).toFloat()),
            strokeWidth = w,
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = ink, radius = 2.dp.toPx(), center = radiant)
    drawCircle(color = ink.copy(alpha = ink.alpha * 0.6f), radius = 6.dp.toPx(), center = radiant, style = Stroke(width = w))
}

/** Full disc of the Moon; for a supermoon, a dashed ring shows its usual size for comparison. */
private fun DrawScope.drawFullMoonPlate(ink: Color, perigee: Boolean) {
    val c = center
    val r = min(size.width, size.height) * 0.28f
    val w = hairline()
    drawCircle(color = ink.copy(alpha = ink.alpha * 0.14f), radius = r, center = c)
    drawCircle(color = ink, radius = r, center = c, style = Stroke(width = w * 1.2f))
    if (perigee) {
        drawCircle(
            color = ink.copy(alpha = ink.alpha * 0.6f),
            radius = r * 0.86f,
            center = c,
            style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f))
        )
    }
}

/** Two bodies close together on the ecliptic. */
private fun DrawScope.drawConjunctionPlate(ink: Color) {
    val c = center
    val w = hairline()
    val unit = min(size.width, size.height)
    drawLine(
        color = ink.copy(alpha = ink.alpha * 0.5f),
        start = Offset(size.width * 0.08f, c.y + unit * 0.08f),
        end = Offset(size.width * 0.92f, c.y - unit * 0.08f),
        strokeWidth = w,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
    )
    val a = Offset(c.x - unit * 0.07f, c.y + unit * 0.01f)
    val b = Offset(c.x + unit * 0.08f, c.y - unit * 0.02f)
    drawCircle(color = ink.copy(alpha = ink.alpha * 0.18f), radius = unit * 0.10f, center = a)
    drawCircle(color = ink, radius = unit * 0.10f, center = a, style = Stroke(width = w * 1.2f))
    drawCircle(color = ink, radius = unit * 0.05f, center = b)
}

/** Sun, Earth and planet on one line: the planet sits opposite the Sun. */
private fun DrawScope.drawOppositionPlate(ink: Color) {
    val y = center.y
    val w = hairline()
    val unit = min(size.width, size.height)
    drawLine(color = ink.copy(alpha = ink.alpha * 0.6f), start = Offset(size.width * 0.06f, y), end = Offset(size.width * 0.94f, y), strokeWidth = w)
    for (i in 0..12) {
        val x = size.width * (0.06f + 0.88f * i / 12f)
        val t = if (i % 6 == 0) unit * 0.05f else unit * 0.025f
        drawLine(color = ink.copy(alpha = ink.alpha * 0.45f), start = Offset(x, y - t), end = Offset(x, y + t), strokeWidth = w)
    }
    val sun = Offset(size.width * 0.18f, y)
    val earth = Offset(size.width * 0.50f, y)
    val planet = Offset(size.width * 0.82f, y)
    drawCircle(color = ink, radius = unit * 0.09f, center = sun, style = Stroke(width = w * 1.2f))
    drawCircle(color = ink, radius = unit * 0.015f, center = sun)
    drawCircle(color = ink, radius = unit * 0.035f, center = earth)
    drawCircle(color = ink.copy(alpha = ink.alpha * 0.18f), radius = unit * 0.07f, center = planet)
    drawCircle(color = ink, radius = unit * 0.07f, center = planet, style = Stroke(width = w * 1.2f))
}

/** The celestial sphere with the equator and the ecliptic crossing at the equinox point. */
private fun DrawScope.drawEquinoxPlate(ink: Color) {
    val c = center
    val r = min(size.width, size.height) * 0.32f
    val w = hairline()
    drawCircle(color = ink, radius = r, center = c, style = Stroke(width = w * 1.2f))
    val eq = Size(r * 2f, r * 0.55f)
    val tl = Offset(c.x - eq.width / 2f, c.y - eq.height / 2f)
    drawOval(color = ink.copy(alpha = ink.alpha * 0.7f), topLeft = tl, size = eq, style = Stroke(width = w))
    rotate(degrees = 23.4f, pivot = c) {
        drawOval(
            color = ink.copy(alpha = ink.alpha * 0.7f),
            topLeft = tl,
            size = eq,
            style = Stroke(width = w, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f))
        )
    }
    drawLine(color = ink.copy(alpha = ink.alpha * 0.4f), start = Offset(c.x, c.y - r), end = Offset(c.x, c.y + r), strokeWidth = w)
    drawCircle(color = ink, radius = 2.5.dp.toPx(), center = Offset(c.x - r, c.y))
    drawCircle(color = ink, radius = 2.5.dp.toPx(), center = Offset(c.x + r, c.y))
}

/** The apparent loop a planet traces against the stars while retrograde. */
private fun DrawScope.drawRetrogradePlate(ink: Color) {
    val w = hairline()
    val h = size.height
    val wd = size.width
    val path = Path().apply {
        moveTo(wd * 0.08f, h * 0.62f)
        cubicTo(wd * 0.30f, h * 0.58f, wd * 0.46f, h * 0.40f, wd * 0.58f, h * 0.42f)
        cubicTo(wd * 0.70f, h * 0.44f, wd * 0.64f, h * 0.62f, wd * 0.50f, h * 0.58f)
        cubicTo(wd * 0.38f, h * 0.54f, wd * 0.46f, h * 0.36f, wd * 0.62f, h * 0.34f)
        cubicTo(wd * 0.76f, h * 0.32f, wd * 0.86f, h * 0.36f, wd * 0.92f, h * 0.38f)
    }
    drawPath(path = path, color = ink, style = Stroke(width = w * 1.2f, cap = StrokeCap.Round))
    drawCircle(color = ink, radius = 2.5.dp.toPx(), center = Offset(wd * 0.92f, h * 0.38f))
}
