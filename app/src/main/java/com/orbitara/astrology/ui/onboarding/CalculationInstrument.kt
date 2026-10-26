package com.orbitara.astrology.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.*
import com.orbitara.astrology.R
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.LocalMotionPreferences
import org.json.JSONArray
import kotlin.math.*

/** Fixed geographic unit vectors; projection rotates these instead of recalculating trig per frame. */
private fun coastlineVectors(json: String): List<FloatArray> {
    val rings = JSONArray(json)
    return List(rings.length()) { i ->
        val ring = rings.getJSONArray(i)
        FloatArray(ring.length() * 3).also { points ->
            repeat(ring.length()) { j ->
                val pair = ring.getJSONArray(j)
                val lon = Math.toRadians(pair.getDouble(0))
                val lat = Math.toRadians(pair.getDouble(1))
                points[j * 3] = (cos(lat) * sin(lon)).toFloat()
                points[j * 3 + 1] = sin(lat).toFloat()
                points[j * 3 + 2] = (cos(lat) * cos(lon)).toFloat()
            }
        }
    }
}

/** A persistent astrolabe. Geography is real; the instrument is a schematic, not an orbital simulation. */
@Composable
internal fun CalculationInstrument(scene: Int, progress: () -> Float, metadata: ChartCalculation?,
    shown: NatalChartData?, knownTime: Boolean, modifier: Modifier,
) {
    val c = OrbitaraTheme.colors
    val reduced = LocalMotionPreferences.current.reduceMotion
    val waitingPhase = if (shown == null && LocalMotionPreferences.current.allowAmbientMotion) {
        rememberInfiniteTransition(label = "waiting_for_chart").animateFloat(0f, 1f,
            infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "calculation_trace")
    } else remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val coastlines = remember(context) {
        context.resources.openRawResource(R.raw.calculation_coastlines).bufferedReader().use { coastlineVectors(it.readText()) }
    }
    val graticule = remember {
        fun trace(latitude: Double?, longitude: Double?) = FloatArray(91 * 3).also { points ->
            for (step in 0..90) {
                val lat = latitude ?: (-PI / 2 + step * PI / 90)
                val lon = longitude ?: (-PI + step * PI / 45)
                points[step * 3] = (cos(lat) * sin(lon)).toFloat()
                points[step * 3 + 1] = sin(lat).toFloat()
                points[step * 3 + 2] = (cos(lat) * cos(lon)).toFloat()
            }
        }
        (-60..60 step 30).map { trace(Math.toRadians(it.toDouble()), null) } +
            (-180 until 180 step 60).map { trace(null, Math.toRadians(it.toDouble())) }
    }
    val sun = ImageBitmap.imageResource(R.drawable.planet_sun)
    val moon = ImageBitmap.imageResource(R.drawable.real_moon_hd)
    val desaturate = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.15f) }) }
    val annotation = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        textAlign = android.graphics.Paint.Align.CENTER
    } }
    val coastPath = remember { Path() }
    Canvas(modifier.clearAndSetSemantics {}) {
        val local = if (reduced) 1f else CalculationFilmTiming.inScene(progress(), scene)
        val blend = if (reduced || scene == 0) 1f else filmArrival(local, 0f, .30f)
        val finale = if (scene == 5) filmArrival(local, 0f, .54f) else 0f
        val center = this.center
        val radius = min(size.width * .37f, size.height * .39f)
        val ink = c.accentGold
        val fine = .55.dp.toPx()
        fun point(angle: Double, r: Float) = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * r
        fun ring(r: Float, alpha: Float, width: Float = fine) {
            drawCircle(ink.copy(alpha = alpha.coerceIn(0f, 1f)), r, center, style = Stroke(width))
        }
        fun disc(bitmap: ImageBitmap, pos: Offset, r: Float, opacity: Float, filter: ColorFilter? = null) {
            if (opacity <= 0f || r <= 0f) return
            clipPath(Path().apply { addOval(Rect(pos - Offset(r, r), Size(r * 2, r * 2))) }) {
                drawImage(bitmap, dstOffset = IntOffset((pos.x - r).roundToInt(), (pos.y - r).roundToInt()),
                    dstSize = IntSize((r * 2).roundToInt().coerceAtLeast(1), (r * 2).roundToInt().coerceAtLeast(1)),
                    alpha = opacity, colorFilter = filter)
            }
        }
        fun rule(from: Offset, to: Offset, alpha: Float, arrival: Float = 1f) {
            drawLine(ink.copy(alpha = alpha.coerceIn(0f, 1f)), from, from + (to - from) * arrival,
                fine, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx())))
        }
        // The calibrated rim is retained through the first five chapters. No disappearing picture frame.
        val rimAlpha = 1f - finale
        ring(radius, .46f * rimAlpha, .7.dp.toPx())
        ring(radius * 1.045f, .16f * rimAlpha)
        ring(radius * .88f, .15f * rimAlpha)
        repeat(120) { i ->
            val angle = i * PI / 60 - PI / 2
            val major = i % 10 == 0
            val medium = i % 5 == 0
            val length = (if (major) 7 else if (medium) 4 else 2).dp.toPx()
            drawLine(ink.copy(alpha = (if (major) .55f else .23f) * rimAlpha),
                point(angle, radius * .985f), point(angle, radius * .985f - length), fine)
        }
        annotation.textSize = 8.dp.toPx()
        annotation.color = c.textMuted.copy(alpha = .8f * rimAlpha).toArgb()
        repeat(4) { i ->
            val p = point(i * PI / 2 - PI / 2, radius * 1.16f)
            drawContext.canvas.nativeCanvas.drawText("${i * 90}°", p.x, p.y - (annotation.ascent() + annotation.descent()) / 2, annotation)
        }
        if (scene < 5 && !reduced) {
            val scan = if (shown == null && scene == 1 && local >= .99f) waitingPhase.value else local
            val orbit = radius * 1.09f
            drawArc(ink.copy(alpha = .42f), scan * 360f - 90f, 28f, false,
                center - Offset(orbit, orbit), Size(orbit * 2, orbit * 2),
                style = Stroke(.8.dp.toPx(), cap = StrokeCap.Round))
        }

        fun drawChapter(chapter: Int, time: Float, opacity: Float) {
            if (opacity <= .001f) return
            // Arrive early enough to leave a genuine reading pause before the next transformation.
            val settle = filmArrival(time, .04f, .52f)
            val faint = ink.copy(alpha = .20f * opacity)
            when (chapter) {
                0 -> {
                    val globeR = radius * .83f
                    val yaw = -Math.toRadians(metadata?.birthLongitude ?: 0.0) + (1f - settle) * 1.15
                    val tilt = Math.toRadians(metadata?.birthLatitude ?: 15.0) + (1f - settle) * .13
                    val sy = sin(yaw).toFloat(); val cy = cos(yaw).toFloat()
                    val st = sin(tilt).toFloat(); val ct = cos(tilt).toFloat()
                    fun project(x: Float, y: Float, z: Float): Triple<Float, Float, Float> {
                        val rx = x * cy + z * sy
                        val rz = z * cy - x * sy
                        return Triple(center.x + rx * globeR, center.y - (y * ct - rz * st) * globeR, y * st + rz * ct)
                    }
                    // Projection uses primitive arithmetic and one reused path, without per-vertex objects.
                    fun trace(points: FloatArray, alpha: Float, width: Float) {
                        coastPath.reset()
                        var visible = false
                        for (j in points.indices step 3) {
                            val rx = points[j] * cy + points[j + 2] * sy
                            val rz = points[j + 2] * cy - points[j] * sy
                            val x = center.x + rx * globeR
                            val y = center.y - (points[j + 1] * ct - rz * st) * globeR
                            val front = points[j + 1] * st + rz * ct >= 0f
                            if (front) { if (visible) coastPath.lineTo(x, y) else coastPath.moveTo(x, y) }
                            visible = front
                        }
                        drawPath(coastPath, ink.copy(alpha = alpha * opacity), style = Stroke(width, cap = StrokeCap.Round))
                    }
                    graticule.forEach { trace(it, .12f, fine) }
                    coastlines.forEach { trace(it, .53f, .65.dp.toPx()) }
                    ring(globeR, .30f * opacity)
                    if (metadata?.birthLatitude != null && metadata.birthLongitude != null) {
                        val lat = Math.toRadians(metadata.birthLatitude); val lon = Math.toRadians(metadata.birthLongitude)
                        val (x, y, _) = project((cos(lat) * sin(lon)).toFloat(), sin(lat).toFloat(), (cos(lat) * cos(lon)).toFloat())
                        val pin = Offset(x, y)
                        drawCircle(c.canvas, 5.dp.toPx(), pin)
                        drawCircle(ink.copy(alpha = opacity), 2.dp.toPx(), pin)
                        drawCircle(ink.copy(alpha = .6f * opacity), 5.dp.toPx(), pin, style = Stroke(fine))
                        rule(pin, Offset(center.x + globeR * .72f, pin.y), .45f * opacity, settle)
                        val pulse = filmArrival(time, .18f, .50f)
                        drawCircle(ink.copy(alpha = (1 - pulse) * .45f * opacity),
                            (6 + pulse * 18).dp.toPx(), pin, style = Stroke(fine))
                    }
                }
                1 -> {
                    val hours = metadata?.birthJulianDay?.let { ((it + .5) % 1 + 1) % 1 * 24 } ?: 0.0
                    val travel = (1f - settle) * 2 * PI
                    val hourAngle = (hours % 12) * PI / 6 - PI / 2 - travel
                    val minuteAngle = (hours % 1) * 2 * PI - PI / 2 - travel * 1.65
                    ring(radius * .62f, .12f * opacity)
                    repeat(24) { index ->
                        val angle = index * PI / 12 - PI / 2
                        drawLine(faint, point(angle, radius * .57f), point(angle, radius * .62f), fine)
                    }
                    drawLine(ink.copy(alpha = .75f * opacity), point(hourAngle + PI, radius * .10f), point(hourAngle, radius * .46f), 1.3.dp.toPx(), StrokeCap.Round)
                    drawLine(ink.copy(alpha = .60f * opacity), point(minuteAngle + PI, radius * .12f), point(minuteAngle, radius * .76f), .65.dp.toPx(), StrokeCap.Round)
                    drawCircle(c.canvas, 3.dp.toPx(), center)
                    ring(3.dp.toPx(), .65f * opacity)
                    drawCircle(ink.copy(alpha = opacity), 1.dp.toPx(), center)
                }
                2, 3 -> {
                    val body = shown?.getPlanet(if (chapter == 2) "Sun" else "Moon")
                    val longitude = body?.longitude?.takeIf { it.isFinite() }
                    val r = radius * (.38f + settle * .09f)
                    disc(if (chapter == 2) sun else moon, center, r, opacity, if (chapter == 2) desaturate else null)
                    if (longitude != null) {
                        val sweep = (((longitude % 360) + 360) % 360).toFloat()
                        val readingAngle = Math.toRadians((sweep * settle - 90).toDouble())
                        drawArc(ink.copy(alpha = .65f * opacity), -90f, sweep * settle, false,
                            center - Offset(radius * .83f, radius * .83f), Size(radius * 1.66f, radius * 1.66f), style = Stroke(.8.dp.toPx()))
                        drawLine(faint, point(readingAngle, radius * .60f), point(readingAngle, radius * .83f), fine)
                        val mark = point(readingAngle, radius * .83f)
                        drawCircle(c.canvas, 4.dp.toPx(), mark)
                        drawCircle(ink.copy(alpha = opacity), 2.dp.toPx(), mark)
                        drawCircle(ink.copy(alpha = .4f * opacity), 4.dp.toPx(), mark, style = Stroke(fine))
                        if (chapter == 2) {
                            // Orthogonal projections of the actual longitude correspond to the x/y equation.
                            val xFoot = Offset(mark.x, center.y)
                            val yFoot = Offset(center.x, mark.y)
                            val reveal = filmArrival(time, .18f, .28f)
                            rule(mark, xFoot, .45f * opacity, reveal)
                            rule(mark, yFoot, .45f * opacity, reveal)
                            drawLine(faint, point(PI, radius * .78f), point(0.0, radius * .78f), fine)
                            drawLine(faint, point(-PI / 2, radius * .78f), point(PI / 2, radius * .78f), fine)
                            annotation.textSize = 9.dp.toPx()
                            annotation.color = c.accentGold.copy(alpha = opacity * reveal).toArgb()
                            // The dial places zero at the top: its positive x axis points up, y points right.
                            drawContext.canvas.nativeCanvas.drawText("y", center.x + radius * .70f, center.y + 12.dp.toPx(), annotation)
                            drawContext.canvas.nativeCanvas.drawText("x", center.x - 10.dp.toPx(), center.y - radius * .68f, annotation)
                        } else {
                            val solarLongitude = shown.getPlanet("Sun")?.longitude?.takeIf { it.isFinite() }
                            if (solarLongitude != null) {
                                val solar = ((solarLongitude % 360 + 360) % 360).toFloat()
                                val shortest = ((sweep - solar + 540) % 360) - 180
                                val reveal = filmArrival(time, .18f, .32f)
                                val solarMark = point(Math.toRadians((solar - 90).toDouble()), radius * .70f)
                                drawCircle(ink.copy(alpha = .65f * opacity), 2.dp.toPx(), solarMark)
                                drawArc(ink.copy(alpha = .65f * opacity), solar - 90, shortest * reveal, false,
                                    center - Offset(radius * .70f, radius * .70f), Size(radius * 1.4f, radius * 1.4f),
                                    style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round))
                            }
                        }
                    }
                }
                4 -> {
                    ring(radius * .70f, .18f * opacity)
                    repeat(12) { i ->
                        val angle = i * PI / 6 - PI / 2
                        drawLine(faint, point(angle, radius * .70f), point(angle, radius * .88f), fine)
                    }
                    val bodies = shown?.planets.orEmpty().filter {
                        it.longitude.isFinite() && (knownTime || it.name !in listOf("Ascendant", "Rising"))
                    }
                    bodies.forEachIndexed { index, body ->
                        val angle = Math.toRadians(body.longitude - 90)
                        val arrive = filmArrival(time, index * .025f, .42f)
                        val tip = point(angle, radius * .70f)
                        drawLine(ink.copy(alpha = .2f * opacity), center, center + (tip - center) * arrive, fine)
                        drawCircle(c.canvas, 4.dp.toPx(), tip)
                        drawCircle(ink.copy(alpha = .8f * opacity * arrive), 2.dp.toPx(), tip)
                        if (body.name == "Ascendant" && knownTime) {
                            val start = floor(((body.longitude % 360 + 360) % 360) / 30).toFloat() * 30 - 90
                            drawArc(ink.copy(alpha = .8f * opacity), start, 30f * arrive, false,
                                center - Offset(radius * .88f, radius * .88f), Size(radius * 1.76f, radius * 1.76f),
                                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                            annotation.textSize = 8.dp.toPx()
                            annotation.color = c.accentGold.copy(alpha = opacity * arrive).toArgb()
                            val label = point(angle, radius * .49f)
                            drawContext.canvas.nativeCanvas.drawText("ASC", label.x, label.y, annotation)
                        }
                    }
                    drawLine(faint, point(PI, radius * .87f), point(0.0, radius * .87f), fine)
                    drawCircle(ink.copy(alpha = opacity), 1.5.dp.toPx(), center)
                }
            }
        }
        if (scene < 5) {
            if (scene > 0) drawChapter(scene - 1, 1f, 1f - blend)
            drawChapter(scene, local, blend)
        } else {
            drawChapter(4, 1f, 1f - finale)
            // The chart's own coordinates open out into the final three placements.
            listOf("Sun", "Moon", "Ascendant").forEachIndexed { index, name ->
                val body = shown?.getPlanet(name)?.takeIf { it.longitude.isFinite() && (name != "Ascendant" || knownTime) }
                val target = Offset(size.width * (.16f + index * .34f), center.y)
                val origin = body?.let { point(Math.toRadians(it.longitude - 90), radius * .70f) } ?: center
                val arrive = if (reduced) 1f else filmArrival(local, index * .065f, .43f)
                val pos = origin + (target - origin) * arrive
                val r = radius * (.035f + .20f * arrive)
                val opacity = if (reduced) 1f else filmArrival(local, .05f + index * .065f, .23f)
                if (opacity > 0) {
                    if (body != null) rule(origin, pos, .18f * (1 - arrive), arrive)
                    drawCircle(c.canvas, r * 1.5f, pos)
                    drawCircle(ink.copy(alpha = .24f * opacity), r * 1.5f, pos, style = Stroke(fine))
                    when (index) {
                        0 -> disc(sun, pos, r, opacity, desaturate)
                        1 -> disc(moon, pos, r, opacity)
                        else -> {
                            drawLine(ink.copy(alpha = opacity), pos - Offset(r, 0f), pos + Offset(r, 0f), fine)
                            drawArc(ink.copy(alpha = opacity * if (knownTime) 1f else .3f), 180f, 180f, false,
                                pos - Offset(r * .7f, r * .7f), Size(r * 1.4f, r * 1.4f), style = Stroke(.9.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}
