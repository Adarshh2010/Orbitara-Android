package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ChartMath
import com.orbitara.astrology.data.ChartRevealFacts
import com.orbitara.astrology.data.RevealPlacement
import com.orbitara.astrology.data.RevealPoint
import com.orbitara.astrology.data.ZodiacFrame
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * The reveal's drawing. One instrument, one gold hairline.
 *
 * The hairline is a polyline of HAIRLINE_POINTS points that is never replaced, only reshaped:
 * the rule under the birth details, the birth latitude on the globe, the day-count line, the
 * sidereal dial, the ecliptic, the zodiac ring, and finally the rule again. Every shape indexes
 * its points the same way (left to right for lines, ecliptic longitude for rings), so a morph
 * between two shapes is a per-point interpolation with no reordering and no cut.
 *
 * Static geometry (graticule, equator, outline) is built once per size and per birth place in a
 * drawWithCache block; animated values are read only inside the draw lambda.
 */

internal const val HAIRLINE_POINTS = 181
/** Ring radius as a fraction of half the instrument's side. */
internal const val RING_FACTOR = 0.80f
/** The ecliptic seen obliquely in the Horizon scene: vertical radius over horizontal. */
internal const val ECLIPTIC_SQUASH = 0.42f
/** Marker radius, in dp, on the small Big Three emblem. */
internal const val EmblemMarkerDp = 2.6f

internal data class RevealInk(val ink: Color, val gold: Color, val muted: Color, val canvas: Color)

@Composable
internal fun rememberRevealInk(): RevealInk {
    val c = OrbitaraTheme.colors
    return remember(c) { RevealInk(c.textPrimary, c.accentGold, c.textSecondary, c.canvas) }
}

internal fun window(ms: Float, start: Float, duration: Float): Float =
    ((ms - start) / duration).coerceIn(0f, 1f)

internal fun ease(x: Float): Float = FastOutSlowInEasing.transform(x.coerceIn(0f, 1f))
internal fun easeOut(x: Float): Float = LinearOutSlowInEasing.transform(x.coerceIn(0f, 1f))

/** The only overshoot in the film: 1.00 → 1.02 → 1.00. */
internal fun settle(x: Float): Float = if (x <= 0f || x >= 1f) 1f else 1f + 0.02f * sin(PI * x).toFloat()

private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun lerp(a: Offset, b: Offset, t: Float) = Offset(lerp(a.x, b.x, t), lerp(a.y, b.y, t))

/**
 * A point on the ecliptic ring. Longitude increases counter-clockwise on screen and [rotation]
 * sits at nine o'clock: the chart-wheel convention, with the eastern horizon on the left.
 */
internal fun ringPoint(center: Offset, rx: Float, ry: Float, longitude: Double, rotation: Double): Offset {
    val a = Math.toRadians(180.0 - (longitude - rotation))
    return Offset(center.x + rx * cos(a).toFloat(), center.y + ry * sin(a).toFloat())
}

/** Longitude in the drawing frame (tropical); the zodiac ticks carry the frame offset instead. */
internal fun ChartRevealFacts.drawLongitude(p: RevealPlacement): Double = when (frame) {
    ZodiacFrame.Western -> p.longitude
    ZodiacFrame.Vedic -> ChartMath.norm360(p.longitude + (ayanamsa ?: 0.0))
}

/** Where 0° of the reveal's zodiac falls in the drawing frame. */
internal fun ChartRevealFacts.zodiacOffset(): Double = when (frame) {
    ZodiacFrame.Western -> 0.0
    ZodiacFrame.Vedic -> ayanamsa ?: 0.0
}

/** Shortest signed rotation to [target], so the ring never spins the long way round. */
internal fun shortestRotation(target: Double): Double = ChartMath.norm360(target + 180.0) - 180.0

/** The reusable hairline: two shape buffers, one path. */
internal class Hairline {
    val a = FloatArray(HAIRLINE_POINTS * 2)
    val b = FloatArray(HAIRLINE_POINTS * 2)
    private val path = Path()

    fun rule(out: FloatArray, left: Float, right: Float, y: Float) {
        for (i in 0 until HAIRLINE_POINTS) {
            out[i * 2] = lerp(left, right, i / (HAIRLINE_POINTS - 1f)); out[i * 2 + 1] = y
        }
    }

    /** The birth latitude on an orthographic globe centred on the birth place. */
    fun parallel(out: FloatArray, c: Offset, r: Float, latitude: Double) {
        val phi = Math.toRadians(latitude)
        for (i in 0 until HAIRLINE_POINTS) {
            val dl = Math.toRadians(-90.0 + 180.0 * i / (HAIRLINE_POINTS - 1))
            out[i * 2] = c.x + r * (cos(phi) * sin(dl)).toFloat()
            out[i * 2 + 1] = c.y - r * (cos(phi) * sin(phi) * (1 - cos(dl))).toFloat()
        }
    }

    fun ring(out: FloatArray, c: Offset, rx: Float, ry: Float, rotation: Double) {
        for (i in 0 until HAIRLINE_POINTS) {
            val p = ringPoint(c, rx, ry, 360.0 * i / (HAIRLINE_POINTS - 1), rotation)
            out[i * 2] = p.x; out[i * 2 + 1] = p.y
        }
    }

    /** Draws the morph a→b at [t], over the index range [from, to] of the line. */
    fun DrawScope.drawMorph(t: Float, color: Color, width: Float, from: Float = 0f, to: Float = 1f) {
        val first = (from * (HAIRLINE_POINTS - 1)).toInt().coerceIn(0, HAIRLINE_POINTS - 1)
        val last = (to * (HAIRLINE_POINTS - 1)).toInt().coerceIn(first, HAIRLINE_POINTS - 1)
        if (last <= first || color.alpha <= 0f) return
        path.reset()
        for (i in first..last) {
            val x = lerp(a[i * 2], b[i * 2], t)
            val y = lerp(a[i * 2 + 1], b[i * 2 + 1], t)
            if (i == first) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
    }
}

/** Every label the instrument prints, measured once per facts and theme. */
internal class RevealLabels(private val measurer: TextMeasurer, facts: ChartRevealFacts) {
    private val small = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 10.sp, fontFeatureSettings = "tnum, lnum")
    private val tiny = small.copy(fontSize = 9.sp, letterSpacing = 1.sp)
    private fun m(text: String?, style: TextStyle = small): TextLayoutResult? =
        text?.takeIf { it.isNotBlank() }?.let { measurer.measure(it, style) }

    val latitude = facts.latitude?.let { m("${ChartMath.fixed(abs(it), 2)}°${if (it < 0) "S" else "N"}") }
    val longitude = facts.longitude?.let { m("${ChartMath.fixed(abs(it), 2)}°${if (it < 0) "W" else "E"}") }
    val j2000 = m("J2000.0")
    val birth = m(if (facts.knownTime) "birth" else "birth (noon)")
    val days = facts.daysFromJ2000?.let { m("D = ${ChartMath.fixed(it, 2)} days") }
    val quarter = listOf("0°", "90°", "180°", "270°").map { m(it)!! }
    val gmst = facts.gmst?.takeIf { facts.knownTime }?.let { m("GMST ${ChartMath.fixed(it, 2)}°") }
    val lst = facts.lst?.takeIf { facts.knownTime }?.let { m("LST ${ChartMath.fixed(it, 2)}°") }
    val epsilon = facts.obliquity?.let { m("ε ${ChartMath.fixed(it, 2)}°") }
    val ascendant = facts.ascendantTropical?.let { m("ASC ${ChartMath.fixed(it, 2)}°") }
    val sun = facts.sun?.let { m(if (facts.exactMoment) "Sun ${ChartMath.fixed(facts.drawLongitude(it), 1)}°" else "Sun in ${it.sign}") }
    val moon = facts.moon?.let { m(if (facts.exactMoment) "Moon ${ChartMath.fixed(facts.drawLongitude(it), 1)}°" else "Moon in ${it.sign}") }
    val signs = ChartMath.SIGNS.map { m(it.take(3).uppercase(), tiny)!! }
    val markers = RevealPoint.entries.map { m(if (it == RevealPoint.Rising) "ASC" else it.label, tiny) }
}

/** Static paths for one instrument size and one birth place. */
internal class RevealPaths(val center: Offset, val radius: Float, facts: ChartRevealFacts) {
    val outline = Path().apply { addOval(Rect(center, radius)) }
    val graticule: List<Path>
    val meridian: Path
    val equator: Path

    init {
        val lat0 = Math.toRadians(facts.latitude ?: 0.0)
        val lon0 = Math.toRadians(facts.longitude ?: 0.0)
        fun project(lat: Double, lon: Double): Offset? {
            val dl = lon - lon0
            val cosC = sin(lat0) * sin(lat) + cos(lat0) * cos(lat) * cos(dl)
            if (cosC < 0) return null
            return Offset(
                center.x + radius * (cos(lat) * sin(dl)).toFloat(),
                center.y - radius * (cos(lat0) * sin(lat) - sin(lat0) * cos(lat) * cos(dl)).toFloat(),
            )
        }
        fun trace(points: List<Pair<Double, Double>>): Path? {
            val path = Path()
            var drawing = false
            var any = false
            points.forEach { (lat, lon) ->
                val p = project(lat, lon)
                if (p == null) { drawing = false } else {
                    if (drawing) path.lineTo(p.x, p.y) else path.moveTo(p.x, p.y)
                    drawing = true; any = true
                }
            }
            return path.takeIf { any }
        }
        val parallels = (-75..75 step 15).mapNotNull { lat ->
            trace((0..120).map { Math.toRadians(lat.toDouble()) to Math.toRadians(-180.0 + it * 3.0) })
        }
        val meridians = (0 until 360 step 15).mapNotNull { lon ->
            trace((0..60).map { Math.toRadians(-90.0 + it * 3.0) to Math.toRadians(lon.toDouble()) })
        }
        graticule = parallels + meridians
        meridian = Path().apply { moveTo(center.x, center.y - radius); lineTo(center.x, center.y + radius) }

        // The equator, tilted from the ecliptic by the real obliquity, seen with the same squash.
        val eps = Math.toRadians(facts.obliquity ?: 23.4393)
        equator = Path().apply {
            for (i in 0..120) {
                val t = 2 * PI * i / 120
                val x = radius * cos(t); val y = radius * ECLIPTIC_SQUASH * sin(t)
                val rx = (x * cos(eps) - y * sin(eps)).toFloat()
                val ry = (x * sin(eps) + y * cos(eps)).toFloat()
                if (i == 0) moveTo(center.x + rx, center.y + ry) else lineTo(center.x + rx, center.y + ry)
            }
        }
    }
}

/** Draws [path] up to [fraction] of its length, PathMeasure line drawing. */
internal fun DrawScope.drawPartial(path: Path, fraction: Float, measure: PathMeasure, scratch: Path, color: Color, width: Float) {
    if (fraction <= 0f || color.alpha <= 0f) return
    measure.setPath(path, false)
    val length = measure.length
    if (fraction >= 1f || length <= 0f) { drawPath(path, color, style = Stroke(width)); return }
    scratch.reset()
    measure.getSegment(0f, length * fraction, scratch, true)
    drawPath(scratch, color, style = Stroke(width, cap = StrokeCap.Round))
}

private fun DrawScope.label(layout: TextLayoutResult?, color: Color, anchor: Offset, alpha: Float, alignX: Float = .5f, alignY: Float = .5f) {
    if (layout == null || alpha <= 0.001f) return
    drawText(layout, color, Offset(anchor.x - layout.size.width * alignX, anchor.y - layout.size.height * alignY), alpha.coerceIn(0f, 1f))
}

/**
 * The resolved zodiac ring: an ink circle, twelve 30° ticks, the horizon axis and the three
 * placements lifted just outside the ring. Shared by the film's last frame, the hand-off and
 * the Big Three emblem, so all three draw the identical object.
 */
internal fun DrawScope.drawResolvedRing(
    center: Offset,
    radius: Float,
    facts: ChartRevealFacts,
    ink: RevealInk,
    ry: Float = radius,
    circleAlpha: Float = .30f,
    tick: (Int) -> Float = { 1f },
    lift: (Int) -> Float = { 1f },
    axisAlpha: Float = .35f,
    axisExtent: Float = 1.06f,
    labels: RevealLabels? = null,
    labelAlpha: Float = 1f,
    markerRadius: Float = 3.2f * density,
) {
    val rotation = facts.ringRotation
    val fine = .7f * density
    drawOval(ink.ink.copy(alpha = circleAlpha), Offset(center.x - radius, center.y - ry), Size(radius * 2, ry * 2), style = Stroke(fine))
    if (facts.rising != null && axisAlpha > 0f) {
        drawLine(ink.ink.copy(alpha = axisAlpha), Offset(center.x - radius * axisExtent, center.y), Offset(center.x + radius * axisExtent, center.y), .8f * density)
    }
    val offset = facts.zodiacOffset()
    for (k in 0 until 12) {
        val t = tick(k)
        if (t <= 0f) continue
        val boundary = offset + k * 30.0
        val outer = ringPoint(center, radius, ry, boundary, rotation)
        val inner = ringPoint(center, radius * (1f - .12f * t * settle(t)), ry * (1f - .12f * t * settle(t)), boundary, rotation)
        drawLine(ink.ink.copy(alpha = .55f * min(1f, t * 2f)), outer, inner, fine)
        if (labels != null) {
            val mid = ringPoint(center, radius * .80f, ry * .80f, boundary + 15.0, rotation)
            label(labels.signs[k], ink.muted, mid, labelAlpha * ease(t))
        }
    }
    RevealPoint.entries.forEachIndexed { i, point ->
        val p = facts.placement(point) ?: return@forEachIndexed
        if (point == RevealPoint.Rising && !facts.knownTime) return@forEachIndexed
        val l = lift(i)
        val lon = if (facts.exactMoment) facts.drawLongitude(p) else facts.zodiacOffset() + p.signIndex * 30.0 + 15.0
        val on = ringPoint(center, radius, ry, lon, rotation)
        val dir = (on - center).let { d -> val len = sqrt(d.x * d.x + d.y * d.y).coerceAtLeast(1f); Offset(d.x / len, d.y / len) }
        val pos = on + dir * (radius * .14f * ease(l))
        if (l > 0f) drawLine(ink.gold.copy(alpha = .5f * ease(l)), on, pos, fine)
        val r = markerRadius * settle(l)
        drawCircle(ink.canvas, r + 1.5f * density, pos)
        if (point == RevealPoint.Moon) {
            drawCircle(ink.ink, r, pos, style = Stroke(1.1f * density))
        } else {
            drawCircle(ink.gold, r, pos)
        }
        if (labels != null) {
            label(labels.markers[i], ink.ink, pos + dir * (12f * density), labelAlpha * ease(l))
        }
    }
}

/** Static resources for one frame of the film: built in the cache block, reused every frame. */
internal class RevealScenePainter(
    val facts: ChartRevealFacts,
    val ink: RevealInk,
    val paths: RevealPaths,
    val labels: RevealLabels,
    /** The rule under the birth details, in canvas coordinates. */
    val rule: Rect,
) {
    val hair = Hairline()
    private val measure = PathMeasure()
    private val scratch = Path()
    private val layerPaint = Paint()
    val center get() = paths.center
    val radius get() = paths.radius

    private fun dayLine(): Pair<Float, Float> = (center.x - radius * 1.08f) to (center.x + radius * 1.08f)

    /** x for a day count relative to J2000 on the day-count line. */
    private fun dayX(d: Double): Float {
        val birth = facts.daysFromJ2000 ?: 0.0
        val pad = max(abs(birth) * .14, 180.0)
        val lo = min(birth, 0.0) - pad
        val hi = max(birth, 0.0) + pad
        val (l, r) = dayLine()
        return lerp(l, r, ((d - lo) / (hi - lo)).toFloat())
    }

    private fun DrawScope.shapeRule(out: FloatArray) = hair.rule(out, rule.left, rule.right, rule.center.y)
    private fun DrawScope.shapeParallel(out: FloatArray) = hair.parallel(out, center, radius, facts.latitude ?: 0.0)
    private fun DrawScope.shapeLine(out: FloatArray) { val (l, r) = dayLine(); hair.rule(out, l, r, center.y) }

    private fun DrawScope.drawGlobe(progress: Float, alpha: Float) {
        if (alpha <= 0f || !facts.hasCoordinates) return
        val fine = .6f * density
        drawPartial(paths.outline, ease(progress / .7f), measure, scratch, ink.ink.copy(alpha = .30f * alpha), fine)
        paths.graticule.forEachIndexed { i, p ->
            val local = ease((progress - i * .012f) / .6f)
            drawPartial(p, local, measure, scratch, ink.ink.copy(alpha = .16f * alpha), fine)
        }
        drawPartial(paths.meridian, ease((progress - .2f) / .6f), measure, scratch, ink.gold.copy(alpha = .40f * alpha), fine)
    }

    private fun DrawScope.drawPin(position: Offset, t: Float, alpha: Float = 1f) {
        if (t <= 0f || alpha <= 0f) return
        val drop = (1f - easeOut(t)) * -18f * density
        val p = position + Offset(0f, drop)
        val s = settle(t)
        drawCircle(ink.canvas, 6f * density * s, p)
        drawCircle(ink.gold.copy(alpha = alpha * ease(t)), 5.5f * density * s, p, style = Stroke(.9f * density))
        drawCircle(ink.ink.copy(alpha = alpha * ease(t)), 2.2f * density * s, p)
    }

    fun DrawScope.drawCoordinates(ms: Float, globe: Float) {
        val grow = ease(window(ms, 1300f, 800f))
        val descend = ease((globe - .30f) / .45f)
        shapeRule(hair.a); shapeParallel(hair.b)
        with(hair) { drawMorph(descend, ink.gold, 1.1f * density, .5f - .5f * grow, .5f + .5f * grow) }
        drawGlobe(globe, 1f)
        drawPin(center, (globe - .70f) / .30f)
        val a = ease((globe - .75f) / .25f)
        label(labels.latitude, ink.muted, Offset(center.x + radius * .98f, hair.b[(HAIRLINE_POINTS - 1) * 2 + 1] - 9f * density), a, alignX = 1f)
        label(labels.longitude, ink.muted, Offset(center.x + 6f * density, center.y - radius - 8f * density), a, alignX = 0f)
    }

    fun DrawScope.drawDays(ms: Float) {
        drawGlobe(1f, 1f - ease(window(ms, 0f, 600f)))
        val m = ease(window(ms, 0f, 900f))
        shapeParallel(hair.a); shapeLine(hair.b)
        with(hair) { drawMorph(m, ink.gold, 1.1f * density) }
        val birthD = facts.daysFromJ2000 ?: return
        val y = center.y
        val fine = .7f * density
        // Years, from the birth tick towards J2000, sweeping in.
        val ticks = ease(window(ms, 700f, 900f))
        val years = (abs(birthD) / 365.25).toInt()
        val step = if (years > 60) 5 else 1
        val dir = if (birthD < 0) -1.0 else 1.0
        var k = step
        while (k <= years) {
            val f = k.toFloat() / years.coerceAtLeast(1)
            val a = ((ticks - (1f - f) * .6f) / .4f).coerceIn(0f, 1f)
            if (a > 0f) {
                val x = dayX(dir * k * 365.25)
                drawLine(ink.ink.copy(alpha = .28f * a), Offset(x, y - 3f * density), Offset(x, y + 3f * density), fine)
            }
            k += step
        }
        val labelsIn = ease(window(ms, 900f, 500f))
        val j = Offset(dayX(0.0), y)
        drawLine(ink.ink.copy(alpha = .7f * labelsIn), j - Offset(0f, 8f * density), j + Offset(0f, 8f * density), fine)
        label(labels.j2000, ink.muted, j + Offset(0f, 18f * density), labelsIn)
        val b = Offset(dayX(birthD), y)
        drawPin(lerp(center, b, ease(window(ms, 200f, 900f))), 1f)
        label(labels.birth, ink.muted, b + Offset(0f, 18f * density), labelsIn)
        // The count itself, once the ledger reaches it.
        val count = ease(window(ms, 3900f, 600f))
        if (count > 0f) {
            val top = y - 20f * density
            drawLine(ink.gold.copy(alpha = .6f * count), Offset(min(b.x, j.x), top), Offset(min(b.x, j.x) + abs(j.x - b.x) * count, top), fine)
            label(labels.days, ink.ink, Offset((b.x + j.x) / 2f, top - 11f * density), count)
        }
    }

    fun DrawScope.drawTurn(ms: Float) {
        val m = ease(window(ms, 0f, 900f))
        shapeLine(hair.a); hair.ring(hair.b, center, radius, radius, 0.0)
        with(hair) { drawMorph(m, ink.gold, 1.1f * density) }
        facts.daysFromJ2000?.let { drawPin(Offset(dayX(it), center.y), 1f, 1f - ease(window(ms, 0f, 400f))) }
        drawDial(alpha = ease(window(ms, 500f, 700f)), rotation = 0.0, ry = radius)
        val gmst = facts.gmst?.takeIf { facts.knownTime }
        val lst = facts.lst?.takeIf { facts.knownTime }
        val lon = facts.longitude
        if (gmst != null && lst != null && lon != null) {
            val s1 = ease(window(ms, 900f, 1700f))
            val r1 = radius * .86f
            drawArc(ink.gold, 180f, (-gmst * s1).toFloat(), false, center - Offset(r1, r1), Size(r1 * 2, r1 * 2), style = Stroke(2f * density, cap = StrokeCap.Round))
            label(labels.gmst, ink.gold, ringPoint(center, radius * .60f, radius * .60f, gmst, 0.0), ease(window(ms, 2300f, 500f)))
            val s2 = ease(window(ms, 2600f, 1000f))
            val r2 = radius * .74f
            drawArc(ink.ink.copy(alpha = .6f), (180.0 - gmst).toFloat(), (-lon * s2).toFloat(), false, center - Offset(r2, r2), Size(r2 * 2, r2 * 2), style = Stroke(1.4f * density, cap = StrokeCap.Round))
            drawLstMarker(lst, 0.0, radius, window(ms, 3600f, 600f))
        }
        drawCircle(ink.ink, 2f * density, center)
    }

    private fun DrawScope.drawDial(alpha: Float, rotation: Double, ry: Float) {
        if (alpha <= 0f) return
        for (h in 0 until 24) {
            val outer = ringPoint(center, radius * .97f, ry * .97f, h * 15.0, rotation)
            val inner = ringPoint(center, radius * (if (h % 6 == 0) .89f else .93f), ry * (if (h % 6 == 0) .89f else .93f), h * 15.0, rotation)
            drawLine(ink.ink.copy(alpha = .35f * alpha), outer, inner, .7f * density)
        }
        labels.quarter.forEachIndexed { i, l -> label(l, ink.muted, ringPoint(center, radius * 1.13f, ry * 1.13f, i * 90.0, rotation), alpha) }
    }

    private fun DrawScope.drawLstMarker(lst: Double, rotation: Double, ry: Float, t: Float, alpha: Float = 1f) {
        if (t <= 0f || alpha <= 0f) return
        val a = ease(t) * alpha
        val inner = ringPoint(center, radius * .66f, ry * .66f, lst, rotation)
        val outer = ringPoint(center, radius * 1.05f, ry * 1.05f, lst, rotation)
        drawLine(ink.gold.copy(alpha = a), inner, outer, density)
        drawCircle(ink.gold.copy(alpha = a), 3f * density * settle(t), ringPoint(center, radius, ry, lst, rotation))
        label(labels.lst, ink.ink, ringPoint(center, radius * 1.26f, ry * 1.26f, lst, rotation), a)
    }

    fun DrawScope.drawHorizon(ms: Float) {
        val known = facts.knownTime && facts.ascendantTropical != null
        val turn = ease(window(ms, 0f, 1200f))
        val rotation = if (known) shortestRotation(facts.ringRotation) * turn else 0.0
        val ry = lerp(radius, radius * ECLIPTIC_SQUASH, turn)
        hair.ring(hair.a, center, radius, ry, rotation)
        with(hair) { drawMorph(0f, ink.gold, 1.1f * density) }
        drawDial(alpha = 1f - ease(window(ms, 0f, 500f)), rotation = rotation, ry = ry)
        facts.lst?.takeIf { facts.knownTime }?.let { drawLstMarker(it, rotation, ry, 1f, 1f - ease(window(ms, 600f, 600f))) }
        val eq = ease(window(ms, 800f, 800f))
        drawPartial(paths.equator, eq, measure, scratch, ink.ink.copy(alpha = .38f), .7f * density)
        label(labels.epsilon, ink.muted, Offset(center.x - radius * .62f, center.y - radius * .40f), ease(window(ms, 1400f, 600f)))
        if (known) {
            drawHorizonLine(ease(window(ms, 1600f, 1200f)), 1f)
            val asc = ease(window(ms, 2800f, 500f))
            val p = ringPoint(center, radius, ry, facts.ringRotation, rotation)
            if (asc > 0f) {
                drawLine(ink.gold.copy(alpha = asc), p - Offset(0f, 7f * density), p + Offset(0f, 7f * density), 1.2f * density)
                label(labels.ascendant, ink.ink, p + Offset(6f * density, -16f * density), asc, alignX = 0f)
            }
        }
        listOf(facts.sun to labels.sun, facts.moon to labels.moon).forEachIndexed { i, (placement, text) ->
            placement ?: return@forEachIndexed
            val d = window(ms, 3000f + i * 250f, 650f)
            if (d <= 0f) return@forEachIndexed
            val p = ringPoint(center, radius, ry, facts.drawLongitude(placement), rotation) + Offset(0f, (1f - easeOut(d)) * -40f * density)
            val r = 3.2f * density * settle(d)
            drawCircle(ink.canvas, r + 1.5f * density, p)
            if (i == 0) drawCircle(ink.gold.copy(alpha = ease(d)), r, p) else drawCircle(ink.ink.copy(alpha = ease(d)), r, p, style = Stroke(1.1f * density))
            label(text, ink.ink, p + Offset(0f, if (i == 0) -14f * density else 14f * density), ease(window(ms, 3400f + i * 250f, 400f)))
        }
        if (facts.frame == ZodiacFrame.Vedic && facts.ayanamsa != null) {
            val shift = facts.ayanamsa * ease(window(ms, 4200f, 1000f))
            val a = ease(window(ms, 3800f, 400f))
            for (k in 0 until 12) {
                val outer = ringPoint(center, radius, ry, k * 30.0 + shift, rotation)
                val inner = ringPoint(center, radius * .9f, ry * .9f, k * 30.0 + shift, rotation)
                drawLine(ink.ink.copy(alpha = .5f * a), outer, inner, .7f * density)
            }
        }
    }

    /**
     * The horizon, wiped in from the east behind a soft mask, with the sky below it dimmed.
     * Drawn in its own layer so the DstIn mask touches nothing else on the instrument.
     */
    private fun DrawScope.drawHorizonLine(wipe: Float, alpha: Float) {
        if (wipe <= 0f || alpha <= 0f) return
        val left = center.x - radius * 1.18f
        val right = center.x + radius * 1.18f
        val edge = lerp(left, right, wipe)
        val feather = 24f * density
        // Below the horizon, the sky is out of view: veil it as the line passes.
        drawRect(ink.canvas.copy(alpha = .55f * alpha), Offset(left, center.y + .5f * density), Size(max(0f, edge - left), radius * .62f))
        val bounds = Rect(left - feather, center.y - 4f * density, right + feather, center.y + 4f * density)
        drawIntoCanvas { it.saveLayer(bounds, layerPaint) }
        drawLine(ink.ink.copy(alpha = .85f * alpha), Offset(left, center.y), Offset(right, center.y), .8f * density)
        drawRect(
            Brush.horizontalGradient(
                0f to Color.Black, ((edge - left) / (right - left + feather)).coerceIn(0f, 1f) to Color.Black,
                ((edge - left + feather) / (right - left + feather)).coerceIn(0f, 1f) to Color.Transparent,
                startX = left, endX = right + feather,
            ),
            bounds.topLeft, bounds.size, blendMode = BlendMode.DstIn,
        )
        drawIntoCanvas { it.restore() }
    }

    fun DrawScope.drawResolve(ms: Float) {
        val open = ease(window(ms, 0f, 900f))
        val ry = lerp(radius * ECLIPTIC_SQUASH, radius, open)
        hair.ring(hair.a, center, radius, ry, facts.ringRotation)
        // Same order as the Horizon frame it continues from: hairline, equator, veil, then the ring.
        with(hair) { drawMorph(0f, ink.gold, 1.1f * density) }
        val fade = 1f - ease(window(ms, 0f, 600f))
        drawPartial(paths.equator, 1f, measure, scratch, ink.ink.copy(alpha = .38f * fade), .7f * density)
        if (facts.rising != null && facts.knownTime && fade > 0f) {
            drawRect(ink.canvas.copy(alpha = .55f * fade), Offset(center.x - radius * 1.18f, center.y + .5f * density), Size(radius * 2.36f, radius * .62f))
        }
        drawResolvedRing(
            center = center, radius = radius, ry = ry, facts = facts, ink = ink,
            circleAlpha = .30f * open,
            tick = { k -> window(ms, 700f + k * 180f, 260f) },
            lift = { i -> window(ms, 2600f + i * 300f, 700f) },
            axisAlpha = lerp(.85f, .35f, open),
            axisExtent = lerp(1.18f, 1.06f, open),
            labels = labels,
        )
    }

    /** The final frame of the film, identical to the hand-off's first. */
    fun DrawScope.drawResolvedFrame() = drawResolve(Float.MAX_VALUE / 4)
}
