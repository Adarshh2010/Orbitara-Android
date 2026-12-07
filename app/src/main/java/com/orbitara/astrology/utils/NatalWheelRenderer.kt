package com.orbitara.astrology.utils

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.orbitara.astrology.data.AspectEngine
import com.orbitara.astrology.data.AspectType
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.ascendantLongitudeOrNull
import com.orbitara.astrology.data.plottableBodies
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * The Orbitara natal wheel, drawn with plain android.graphics so the same drawing serves the
 * app screen (through Compose's native canvas), the printed poster and the share card.
 *
 * It follows the conventions a serious astrologer expects on a chart, the ones used by the
 * classic chart services:
 *  - Ascendant on the left (9 o'clock), signs running counter-clockwise.
 *  - An outer zodiac band with a glyph per sign and a ruler of 1°, 5° and 10° ticks.
 *  - Whole-sign houses from the rising sign, numbered on an inner ring, with the horizon
 *    (AC–DC) drawn as the one bold axis.
 *  - Each planet as a glyph with its degree, joined by a short leader to a tick at its exact
 *    position on the ruler, so a crowded stellium spreads out without losing precision.
 *  - Aspect lines in the centre: calm blue for trines and sextiles, warm red for squares and
 *    oppositions, thicker when tighter.
 *
 * Layout is computed once by [layout]; drawing and hit-testing both read the same result, so
 * a tap lands on exactly what is drawn.
 */
object NatalWheelRenderer {

    // ── Proportions, as fractions of the outer radius ──
    private const val R_OUTER = 1.00f
    private const val R_ZODIAC_IN = 0.855f
    private const val R_PLANET = 0.745f
    private const val R_DEGREE = 0.645f
    private const val R_HOUSE_OUT = 0.575f
    private const val R_HOUSE_IN = 0.455f
    private const val R_ASPECT = 0.455f

    /** Minimum angular gap between two planet glyphs on the planet ring, in degrees. */
    private const val MIN_SEPARATION = 8.4

    data class Colors(
        val ink: Int,
        val subtle: Int,
        val faint: Int,
        val accent: Int,
        val fire: Int,
        val earth: Int,
        val air: Int,
        val water: Int,
        val harmonious: Int,
        val tense: Int,
        val bandFill: Int,
        val selectedFill: Int,
    ) {
        companion object {
            fun dark() = Colors(
                ink = 0xFFF1EADD.toInt(),
                subtle = 0xFFA79F92.toInt(),
                faint = 0x33EDE3D0,
                accent = 0xFFC8A96E.toInt(),
                fire = 0xFFD9896C.toInt(),
                earth = 0xFFA9B77F.toInt(),
                air = 0xFF9DB6D6.toInt(),
                water = 0xFF86B3B8.toInt(),
                harmonious = 0xFF7EA6D6.toInt(),
                tense = 0xFFD9786C.toInt(),
                bandFill = 0x14EDE3D0,
                selectedFill = 0x33C8A96E,
            )

            fun light() = Colors(
                ink = 0xFF1C1917.toInt(),
                subtle = 0xFF6B6356.toInt(),
                faint = 0x2A1C1917,
                accent = 0xFF8A6A25.toInt(),
                fire = 0xFFA4502F.toInt(),
                earth = 0xFF5E6E36.toInt(),
                air = 0xFF3F6592.toInt(),
                water = 0xFF2F6E73.toInt(),
                harmonious = 0xFF3F6BA3.toInt(),
                tense = 0xFFA8463B.toInt(),
                bandFill = 0x0F1C1917,
                selectedFill = 0x2A8A6A25,
            )
        }
    }

    data class PlacedBody(
        val body: PlanetPosition,
        /** Exact ecliptic longitude. */
        val longitude: Double,
        /** Where the glyph sits after spreading out a crowd, in degrees of longitude. */
        val displayLongitude: Double,
        val glyphX: Float,
        val glyphY: Float,
        val hitRadius: Float,
    )

    data class Layout(
        val cx: Float,
        val cy: Float,
        val radius: Float,
        val orientation: Double,
        val hasAscendant: Boolean,
        val ascendantLongitude: Double?,
        /** 0..11 sign index of the 1st house, or null with no ascendant. */
        val firstHouseSign: Int?,
        val bodies: List<PlacedBody>,
        val aspects: List<Triple<String, String, AspectType>>,
        val aspectOrbs: Map<Pair<String, String>, Double>,
    ) {
        /** Screen angle (radians) for an ecliptic longitude. */
        fun angle(longitude: Double): Double = Math.toRadians(180.0 - (longitude - orientation))

        fun point(r: Float, longitude: Double): Pair<Float, Float> {
            val a = angle(longitude)
            return (cx + r * cos(a)).toFloat() to (cy + r * sin(a)).toFloat()
        }

        /** The planet under a tap, if any. */
        fun bodyAt(x: Float, y: Float): PlanetPosition? = bodies
            .map { it to ((it.glyphX - x) * (it.glyphX - x) + (it.glyphY - y) * (it.glyphY - y)) }
            .filter { (b, d2) -> d2 <= b.hitRadius * b.hitRadius }
            .minByOrNull { it.second }
            ?.first?.body

        /** The house (1..12) under a tap in the house ring, if any. */
        fun houseAt(x: Float, y: Float): Int? {
            val first = firstHouseSign ?: return null
            val dx = x - cx
            val dy = y - cy
            val r = kotlin.math.sqrt(dx * dx + dy * dy) / radius
            if (r < R_HOUSE_IN * 0.6f || r > R_HOUSE_OUT) return null
            val screenDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble()))
            val longitude = norm(180.0 - screenDeg + orientation)
            val sign = floor(longitude / 30.0).toInt().coerceIn(0, 11)
            return ((sign - first + 12) % 12) + 1
        }
    }

    private val SIGN_GLYPHS = listOf("♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓")
        .map { "$it︎" }

    /** Text presentation of a planet glyph (never the emoji form). */
    fun glyphFor(name: String): String = when (name.trim().lowercase()) {
        "sun" -> "☉"
        "moon" -> "☽"
        "mercury" -> "☿"
        "venus" -> "♀"
        "mars" -> "♂"
        "jupiter" -> "♃"
        "saturn" -> "♄"
        "uranus" -> "♅"
        "neptune" -> "♆"
        "pluto" -> "♇"
        "rahu", "north node" -> "☊"
        "ketu", "south node" -> "☋"
        else -> "•"
    } + "︎"

    private fun norm(d: Double): Double = ((d % 360.0) + 360.0) % 360.0

    private fun elementColor(signIndex: Int, c: Colors): Int = when (signIndex % 4) {
        0 -> c.fire
        1 -> c.earth
        2 -> c.air
        else -> c.water
    }

    // ─────────────────────────────────────────────────────────────── layout

    fun layout(chart: NatalChartData, cx: Float, cy: Float, radius: Float): Layout {
        val asc = chart.ascendantLongitudeOrNull()
        val orientation = asc ?: 0.0
        val bodies = chart.plottableBodies().filter { it.longitude.isFinite() && it.longitude != 0.0 }

        // Spread crowded glyphs apart, keeping their order. Iterative relaxation around the
        // circle: each too-close pair is nudged apart symmetrically until nothing overlaps.
        val sorted = bodies.sortedBy { norm(it.longitude) }
        val pos = sorted.map { norm(it.longitude) }.toMutableList()
        if (pos.size > 1) {
            var pass = 0
            var moved = true
            while (moved && pass++ < 80) {
                moved = false
                for (i in pos.indices) {
                    val j = (i + 1) % pos.size
                    var gap = pos[j] - pos[i]
                    if (j == 0) gap += 360.0
                    if (gap < MIN_SEPARATION) {
                        val push = (MIN_SEPARATION - gap) / 2.0 + 0.05
                        pos[i] = pos[i] - push
                        pos[j] = pos[j] + push
                        moved = true
                    }
                }
            }
        }

        val tmp = Layout(cx, cy, radius, orientation, asc != null, asc, null, emptyList(), emptyList(), emptyMap())
        val placed = sorted.mapIndexed { i, b ->
            val (gx, gy) = tmp.point(radius * R_PLANET, pos[i])
            PlacedBody(b, norm(b.longitude), pos[i], gx, gy, radius * 0.075f)
        }

        val aspects = runCatching {
            AspectEngine.calculateAspects(bodies)
                .filter { it.type != AspectType.CONJUNCTION }
                .filter { setOf(it.planet1.name.lowercase(), it.planet2.name.lowercase()) != setOf("rahu", "ketu") }
        }.getOrDefault(emptyList())

        return Layout(
            cx = cx,
            cy = cy,
            radius = radius,
            orientation = orientation,
            hasAscendant = asc != null,
            ascendantLongitude = asc,
            firstHouseSign = asc?.let { floor(norm(it) / 30.0).toInt().coerceIn(0, 11) },
            bodies = placed,
            aspects = aspects.map { Triple(it.planet1.name, it.planet2.name, it.type) },
            aspectOrbs = aspects.associate { (it.planet1.name to it.planet2.name) to it.orb },
        )
    }

    // ─────────────────────────────────────────────────────────────── drawing

    /**
     * Draws the wheel.
     *
     * @param reveal 0..1 draw-in progress for the rings, glyphs and aspect web. 1 is complete.
     * @param selected name of a planet to spotlight: its aspects stay bright, others dim.
     * @param locked names drawn with a small lock dot (tappable, but read in full with Pro).
     * @param discs pictures of the real bodies from [PlanetDiscs]; a body without one keeps its sign.
     */
    fun draw(
        canvas: Canvas,
        layout: Layout,
        colors: Colors,
        reveal: Float = 1f,
        selected: String? = null,
        locked: Set<String> = emptySet(),
        typeface: Typeface = Typeface.DEFAULT,
        labelTypeface: Typeface = Typeface.SERIF,
        discs: Map<String, android.graphics.Bitmap> = emptyMap(),
    ) {
        val R = layout.radius
        val cx = layout.cx
        val cy = layout.cy
        val t = reveal.coerceIn(0f, 1f)
        fun stage(from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
        val ringsT = stage(0f, 0.45f)
        val signsT = stage(0.15f, 0.55f)
        val bodiesT = stage(0.35f, 0.85f)
        val aspectsT = stage(0.6f, 1f)

        val hair = R * 0.0055f
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = hair; color = colors.subtle }
        val faint = Paint(line).apply { color = colors.faint }
        fun oval(r: Float) = RectF(cx - r, cy - r, cx + r, cy + r)

        // ── Zodiac band fill, alternating very softly ──
        val band = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        for (s in 0 until 12) {
            if (s % 2 != 0) continue
            val startLon = s * 30.0
            val path = Path()
            val sweep = -30f * ringsT
            val startDeg = (180.0 - (startLon - layout.orientation)).toFloat()
            path.arcTo(oval(R * R_OUTER), startDeg, sweep)
            path.arcTo(oval(R * R_ZODIAC_IN), startDeg + sweep, -sweep)
            path.close()
            band.color = colors.bandFill
            canvas.drawPath(path, band)
        }

        // ── Rings (drawn in as sweeps) ──
        val sweepAll = 360f * ringsT
        listOf(R_OUTER to line, R_ZODIAC_IN to line, R_HOUSE_OUT to faint, R_HOUSE_IN to line).forEach { (r, p) ->
            canvas.drawArc(oval(R * r), 180f, sweepAll, false, p)
        }

        // ── Degree ruler on the inner edge of the band ──
        if (ringsT > 0f) {
            val tick = Paint(line).apply { strokeWidth = hair * 0.8f }
            val maxDeg = (360 * ringsT).toInt()
            for (d in 0 until maxDeg) {
                val len = when {
                    d % 10 == 0 -> 0.050f
                    d % 5 == 0 -> 0.032f
                    else -> 0.016f
                }
                val (x1, y1) = layout.point(R * R_ZODIAC_IN, d.toDouble())
                val (x2, y2) = layout.point(R * (R_ZODIAC_IN + len), d.toDouble())
                tick.alpha = if (d % 30 == 0) 255 else if (d % 10 == 0) 190 else 120
                canvas.drawLine(x1, y1, x2, y2, tick)
            }
            // Sign boundaries across the band.
            for (s in 0 until 12) {
                val (x1, y1) = layout.point(R * R_ZODIAC_IN, s * 30.0)
                val (x2, y2) = layout.point(R * R_OUTER, s * 30.0)
                canvas.drawLine(x1, y1, x2, y2, line)
            }
        }

        // ── Sign glyphs ──
        if (signsT > 0f) {
            val sp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = R * 0.082f
                this.typeface = typeface
            }
            for (s in 0 until 12) {
                val (x, y) = layout.point(R * ((R_OUTER + R_ZODIAC_IN) / 2f + 0.01f), s * 30.0 + 15.0)
                sp.color = elementColor(s, colors)
                sp.alpha = (255 * signsT).toInt()
                canvas.drawText(SIGN_GLYPHS[s], x, y + sp.textSize * 0.36f, sp)
            }
        }

        // ── Houses (whole-sign), numbers and the horizon ──
        val first = layout.firstHouseSign
        if (first != null && ringsT > 0f) {
            val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = R * 0.050f
                color = colors.subtle
                this.typeface = labelTypeface
                alpha = (230 * signsT).toInt()
            }
            for (h in 0 until 12) {
                val cuspLon = ((first + h) % 12) * 30.0
                val (x1, y1) = layout.point(R * R_HOUSE_IN, cuspLon)
                val (x2, y2) = layout.point(R * R_ZODIAC_IN, cuspLon)
                canvas.drawLine(x1, y1, x2, y2, faint)
                val (nx, ny) = layout.point(R * ((R_HOUSE_IN + R_HOUSE_OUT) / 2f), cuspLon + 15.0)
                canvas.drawText((h + 1).toString(), nx, ny + np.textSize * 0.36f, np)
            }
            layout.ascendantLongitude?.let { asc ->
                val axis = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = hair * 2.4f; color = colors.accent
                    alpha = (255 * ringsT).toInt()
                }
                // The horizon steps aside where a planet and its degree sit on it, so nothing is struck through.
                fun horizon(lon: Double) {
                    val crowded = layout.bodies.any { b ->
                        val d = abs(((b.displayLongitude - lon) % 360.0 + 540.0) % 360.0 - 180.0)
                        d < 5.5
                    }
                    val gaps = if (crowded) listOf(R_HOUSE_IN to R_DEGREE - 0.04f, R_PLANET + 0.065f to 1.06f)
                    else listOf(R_HOUSE_IN to 1.06f)
                    gaps.forEach { (from, to) ->
                        val (x1, y1) = layout.point(R * from, lon)
                        val (x2, y2) = layout.point(R * to, lon)
                        canvas.drawLine(x1, y1, x2, y2, axis)
                    }
                }
                horizon(asc)
                horizon(asc + 180.0)
                val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textAlign = Paint.Align.CENTER; textSize = R * 0.042f; color = colors.accent
                    this.typeface = Typeface.create(labelTypeface, Typeface.BOLD); letterSpacing = 0.08f
                    alpha = (255 * signsT).toInt()
                }
                val (lx, ly) = layout.point(R * 1.12f, asc)
                canvas.drawText("AC", lx, ly + lp.textSize * 0.36f, lp)
                val (rx, ry) = layout.point(R * 1.12f, asc + 180.0)
                canvas.drawText("DC", rx, ry + lp.textSize * 0.36f, lp)
            }
        }

        // ── Aspect web ──
        if (aspectsT > 0f) {
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            val byName = layout.bodies.associateBy { it.body.name }
            layout.aspects.forEach { (a, b, type) ->
                val pa = byName[a] ?: return@forEach
                val pb = byName[b] ?: return@forEach
                val orb = layout.aspectOrbs[a to b] ?: 4.0
                val tight = (1.0 - (orb / type.maxOrb)).coerceIn(0.15, 1.0).toFloat()
                val harmonious = type == AspectType.TRINE || type == AspectType.SEXTILE
                ap.color = if (harmonious) colors.harmonious else colors.tense
                ap.strokeWidth = hair * (0.8f + 1.8f * tight)
                if (type == AspectType.SEXTILE) ap.pathEffect = android.graphics.DashPathEffect(floatArrayOf(R * 0.02f, R * 0.014f), 0f)
                else ap.pathEffect = null
                val involved = selected == null || selected.equals(a, true) || selected.equals(b, true)
                ap.alpha = ((if (involved) 70 + 150 * tight else 22f) * aspectsT).toInt().coerceIn(0, 255)
                val (x1, y1) = layout.point(R * R_ASPECT, pa.longitude)
                val (x2, y2) = layout.point(R * R_ASPECT, pb.longitude)
                canvas.drawLine(x1, y1, x2, y2, ap)
            }
        }

        // ── Planets ──
        if (bodiesT > 0f) {
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = R * 0.092f
                this.typeface = typeface
            }
            val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = R * 0.040f
                this.typeface = labelTypeface
            }
            val leader = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = hair }
            val exact = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = hair * 2.2f }
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val n = layout.bodies.size.coerceAtLeast(1)
            layout.bodies.forEachIndexed { i, pb ->
                val local = ((bodiesT * (n + 3) - i) / 4f).coerceIn(0f, 1f)
                if (local <= 0f) return@forEachIndexed
                val alpha = (255 * local).toInt()
                val isSel = selected != null && selected.equals(pb.body.name, true)
                val dim = selected != null && !isSel

                // Exact position: a bold tick on the ruler and a dot on the aspect ring.
                exact.color = colors.ink; exact.alpha = alpha
                val (ex1, ey1) = layout.point(R * R_ZODIAC_IN, pb.longitude)
                val (ex2, ey2) = layout.point(R * (R_ZODIAC_IN - 0.035f), pb.longitude)
                canvas.drawLine(ex1, ey1, ex2, ey2, exact)
                dot.color = colors.ink; dot.alpha = (alpha * 0.9f).toInt()
                val (ax, ay) = layout.point(R * R_ASPECT, pb.longitude)
                canvas.drawCircle(ax, ay, R * 0.009f, dot)

                // Leader from the exact tick to the displaced glyph.
                leader.color = colors.subtle; leader.alpha = (alpha * 0.7f).toInt()
                val (lx2, ly2) = layout.point(R * (R_PLANET + 0.055f), pb.displayLongitude)
                canvas.drawLine(ex2, ey2, lx2, ly2, leader)

                val picture = PlanetDiscs.has(pb.body.name) && pb.body.name.trim().lowercase() in discs
                if (isSel) {
                    dot.color = colors.selectedFill; dot.alpha = 255
                    if (!picture) canvas.drawCircle(pb.glyphX, pb.glyphY, R * 0.072f, dot)
                    val ring = Paint(leader).apply { color = colors.accent; strokeWidth = hair * 1.6f; this.alpha = 255 }
                    canvas.drawCircle(pb.glyphX, pb.glyphY, R * if (picture) 0.060f else 0.072f, ring)
                }

                val shown = if (dim) (alpha * 0.45f).toInt() else alpha
                if (picture) {
                    // The body itself, a little smaller than a sign so neighbours never touch.
                    PlanetDiscs.draw(canvas, discs, pb.body.name, pb.glyphX, pb.glyphY, R * 0.045f, shown)
                } else {
                    gp.color = if (isSel) colors.accent else colors.ink
                    gp.alpha = shown
                    canvas.drawText(glyphFor(pb.body.name), pb.glyphX, pb.glyphY + gp.textSize * 0.36f, gp)
                }

                // Degree within the sign, and retrograde, under the glyph.
                val within = ((pb.longitude % 30.0) + 30.0) % 30.0
                val label = buildString {
                    append(within.toInt()); append("°")
                    if (pb.body.isRetrograde && pb.body.name.lowercase() !in setOf("rahu", "ketu")) append(" ℞")
                }
                val (dx, dyy) = layout.point(R * R_DEGREE, pb.displayLongitude)
                dp.color = colors.subtle
                dp.alpha = if (dim) (alpha * 0.45f).toInt() else alpha
                canvas.drawText(label, dx, dyy + dp.textSize * 0.36f, dp)

                if (pb.body.name in locked) {
                    dot.color = colors.accent; dot.alpha = (alpha * 0.85f).toInt()
                    val a = layout.angle(pb.displayLongitude)
                    val lxp = pb.glyphX + (R * 0.062f * cos(a - 0.9)).toFloat()
                    val lyp = pb.glyphY + (R * 0.062f * sin(a - 0.9)).toFloat()
                    canvas.drawCircle(lxp, lyp, R * 0.011f, dot)
                }
            }
        }
    }
}
