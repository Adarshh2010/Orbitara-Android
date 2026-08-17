package com.orbitara.astrology.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.data.ascendantLongitudeOrNull
import com.orbitara.astrology.data.getPlanetSymbol
import com.orbitara.astrology.data.plottableBodies
import com.orbitara.astrology.theme.*
import kotlin.math.*

private val RASHI_SYMBOLS = listOf(
    "♈", "♉", "♊", "♋", "♌", "♍", "♎", "♏", "♐", "♑", "♒", "♓"
)

/**
 * Where an ecliptic longitude sits on the drawn wheel, in Canvas degrees.
 *
 * ### Why this function has to exist
 *
 * The wheel previously had no concept of it. Sign sectors were drawn at `i * 30f - 90f` and
 * the glyphs came from `RASHI_SYMBOLS[i]` in fixed order, so Aries was pinned to the same
 * place on the dial for every user and the ascendant was used *only* as a line of text in the
 * middle. That is the whole reason the chart reads as fake: a natal wheel that does not turn
 * with the chart is a decoration with a birth date printed on it. Two people born a year
 * apart got an identical dial.
 *
 * ### The convention
 *
 * Ascendant on the left, at 9 o'clock, and the zodiac running counter-clockwise from there.
 * This is the standard layout for a natal wheel, and it is what makes the four angles land
 * where a reader expects: 1st cusp left, 4th at the bottom, 7th (Descendant) right, 10th
 * (MC) at the top.
 *
 * Canvas measures 0° along +x and increases *clockwise*, because y grows downward. The zodiac
 * increases counter-clockwise, so the mapping subtracts:
 *
 *     screen = 180 - (longitude - ascendant)
 *
 * Checks: at the ascendant it gives 180° → left. Ascendant+90 gives 90° → bottom (4th cusp).
 * Ascendant+180 gives 0° → right (Descendant). Ascendant+270 gives -90° → top (MC).
 */
private fun screenAngleDeg(longitude: Double, ascLongitude: Double): Float =
    (180.0 - (longitude - ascLongitude)).toFloat()

/** Cartesian point at [radius] for an ecliptic [longitude], through [screenAngleDeg]. */
private fun wheelPoint(
    center: Offset,
    radius: Float,
    longitude: Double,
    ascLongitude: Double,
): Offset {
    val rad = Math.toRadians(screenAngleDeg(longitude, ascLongitude).toDouble())
    return Offset(
        center.x + radius * cos(rad).toFloat(),
        center.y + radius * sin(rad).toFloat(),
    )
}

/**
 * The ascendant's longitude in degrees.
 *
 * Resolution lives in [ascendantLongitudeOrNull] so the printed poster and the share card
 * orient their wheel from exactly the same value this one does. They used not to: the
 * printed wheel was still pinning 0° Aries to the top of the dial for every user.
 *
 * Null is kept distinct from 0.0, because 0.0 is 0° Aries — a real ascendant. Returning it
 * as a failure value rotated the entire dial to an ascendant the user does not have and
 * labelled it "ASC".
 */
private fun NatalChartData.ascendantLongitude(): Double? = ascendantLongitudeOrNull()

/**
 * Returns the angle the UI is allowed to present as personal chart data.
 *
 * A noon-cast chart still contains a numerical ascendant, so checking the chart alone cannot
 * distinguish a real birth angle from a convention. Keeping this decision as a small pure
 * function makes the trust boundary regression-testable without screenshot heuristics.
 */
internal fun displayedAscendantLongitude(
    natalChart: NatalChartData,
    showTimeDependentData: Boolean,
): Double? = natalChart.ascendantLongitude().takeIf { showTimeDependentData }

/**
 * Radius a body sits at for a given conjunction [tier], for a wheel [width] px wide.
 *
 * Floored just outside the core so an unusually tight stellium cannot push its later bodies
 * into the middle of the dial, where they would read as belonging to no sign at all.
 */
private fun bodyOrbitRadius(width: Float, tier: Int): Float =
    (width * 0.34f - tier * width * 0.045f).coerceAtLeast(width * 0.215f)

/**
 * A beautiful interactive Cosmic Wheel that renders the user's natal chart.
 * Draws a 12-house zodiac circle and plots planets at their exact longitude positions.
 */
@Composable
fun CosmicWheel(
    natalChart: NatalChartData,
    modifier: Modifier = Modifier,
    showTimeDependentData: Boolean = true,
) {
    var selectedPlanet by remember { mutableStateOf<PlanetPosition?>(null) }

    // The outer glow ring used to rotate once every 60 seconds on an infinite transition.
    //
    // Removed, because of what it cost to render. `glowRotation` was read inside this
    // composable's Canvas, so every frame invalidated the *entire* draw scope — and that scope
    // redraws a complete astrological instrument: a sweep gradient, seventy-two degree ticks and
    // twelve sign cusps at two trig calls each, seven freshly allocated android.graphics.Paint
    // objects, and around twenty-six native drawText calls that re-shape text every time.
    //
    // A full revolution per minute is six degrees per second. Nobody can see it. The app was
    // paying to re-render its most expensive view at up to 120fps for motion below the
    // threshold of perception, and it is the reason the Profile chart tab stuttered and the
    // device warmed up. The ring is still drawn — just once, at rest.
    // The rotation of the whole dial. Everything below is drawn relative to it.
    //
    // When it is null the chart never established an ascendant, so the dial falls back to
    // 0° Aries at the left. The sign ring is absolute and stays correct either way; what is
    // suppressed below is everything that would be a claim about the ascendant — the horizon
    // line, the "ASC" label and the house numbers, none of which exist without it.
    // A noon convention produces a valid numerical ascendant, but not the user's ascendant.
    // The caller knows whether a real birth time exists, so it must be able to suppress every
    // downstream claim derived from Earth's rotation: orientation, angles, houses and Rising.
    val ascendantLongitude = remember(natalChart, showTimeDependentData) {
        displayedAscendantLongitude(natalChart, showTimeDependentData)
    }
    val ascLongitude = ascendantLongitude ?: 0.0
    val fontScale = LocalDensity.current.fontScale

    // The Ascendant is drawn as an angle marker, not as a body on the orbit ring — it is a
    // point on the horizon, not a planet, and plotting it alongside the Moon invites the
    // reading that it moves like one. Same for the Midheaven, which some ephemeris responses
    // include in the same array.
    val plottedPlanets = remember(natalChart) { natalChart.plottableBodies() }

    // Stacking tier per body, for conjunctions.
    //
    // Planets within a few degrees land on top of each other and become one illegible blob —
    // and conjunctions are exactly the placements a reader most wants to see. Each body after
    // the first in a tight cluster is pushed inward by one ring, so a stellium reads as a
    // stack instead of a smudge.
    //
    // Sorted by longitude so tier assignment is stable and does not depend on the order the
    // API happened to return the planets in.
    val clusterTiers: Map<String, Int> = remember(plottedPlanets) {
        val tiers = mutableMapOf<String, Int>()
        val placed = mutableListOf<Double>()
        plottedPlanets.sortedBy { it.longitude }.forEach { p ->
            val conflicts = placed.count { lon ->
                val d = abs(p.longitude - lon).let { if (it > 180.0) 360.0 - it else it }
                d < 8.0
            }
            tiers[p.name] = conflicts
            placed += p.longitude
        }
        tiers
    }

    var isReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(50) // Slight delay for smoother entrance
        isReady = true
    }

    val entranceScale by animateFloatAsState(
        targetValue = if (isReady) 1f else 0.85f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 50f),
        label = "wheelScale"
    )
    val entranceAlpha by animateFloatAsState(
        targetValue = if (isReady) 1f else 0f,
        // 420ms, down from 800. This is the fade that stands between the user and their own birth
        // chart, so it is content arriving rather than decoration playing — and 800ms is long
        // enough to read as the app being slow rather than as a considered entrance. On the shared
        // scale, which tops out here precisely because anything longer is a wait.
        animationSpec = tween(CosmicMotion.Deliberate, easing = LinearOutSlowInEasing),
        label = "wheelAlpha"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        // ── The Wheel ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = entranceScale
                        scaleY = entranceScale
                        alpha = entranceAlpha
                    }
                    .pointerInput(plottedPlanets, clusterTiers, ascLongitude) {
                        detectTapGestures { tapOffset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val hitRadius = size.width * 0.075f

                            var closestPlanet: PlanetPosition? = null
                            var closestDistance = Float.MAX_VALUE

                            for (planet in plottedPlanets) {
                                val planetRadius = bodyOrbitRadius(
                                    size.width.toFloat(), clusterTiers[planet.name] ?: 0
                                )
                                val p = wheelPoint(center, planetRadius, planet.longitude, ascLongitude)
                                val dist = sqrt(
                                    (tapOffset.x - p.x).pow(2) + (tapOffset.y - p.y).pow(2)
                                )
                                if (dist < hitRadius && dist < closestDistance) {
                                    closestDistance = dist
                                    closestPlanet = planet
                                }
                            }

                            selectedPlanet = if (closestPlanet == selectedPlanet) null else closestPlanet
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerRadius = size.width * 0.46f
                val innerRadius = size.width * 0.38f
                val planetOrbitRadius = size.width * 0.34f
                val coreRadius = size.width * 0.18f

                // ─── Background Glow ───
                val sweepGlow = Brush.sweepGradient(
                    colors = listOf(
                        AccentBlue.copy(alpha = 0.05f),
                        AccentPurple.copy(alpha = 0.1f),
                        AccentBlue.copy(alpha = 0.05f)
                    ),
                    center = center
                )
                drawCircle(
                    brush = sweepGlow,
                    radius = outerRadius,
                    center = center
                )

                // ─── 1. Outer Zodiac Boundary (Traditional Double Line) ───
                drawCircle(
                    color = AccentIvory.copy(alpha = 0.8f),
                    radius = outerRadius + 2f,
                    center = center,
                    style = Stroke(width = 1.5f)
                )
                drawCircle(
                    color = AccentIvory.copy(alpha = 0.6f),
                    radius = outerRadius,
                    center = center,
                    style = Stroke(width = 0.8f)
                )
                
                // Inner rim of zodiac band
                drawCircle(
                    color = AccentIvory.copy(alpha = 0.4f),
                    radius = innerRadius,
                    center = center,
                    style = Stroke(width = 1f)
                )

                // ─── 2. Colored Sign Sectors ───
                val bandWidth = outerRadius - innerRadius
                val midRad = innerRadius + bandWidth / 2f
                val signColors = listOf(
                    Color(0xFFE57373).copy(alpha = 0.15f), // Fire (Aries, Leo, Sag)
                    Color(0xFF81C784).copy(alpha = 0.15f), // Earth (Taurus, Virgo, Cap)
                    Color(0xFFFFF176).copy(alpha = 0.15f), // Air (Gemini, Libra, Aqua)
                    Color(0xFF64B5F6).copy(alpha = 0.15f)  // Water (Cancer, Scorpio, Pisces)
                )
                
                for (sign in 0 until 12) {
                    val elementColor = signColors[sign % 4]
                    val startLongitude = sign * 30.0
                    val angle2 = screenAngleDeg(startLongitude + 30.0, ascLongitude) // Canvas draws clockwise, so end longitude is start angle
                    
                    drawArc(
                        color = elementColor,
                        startAngle = angle2,
                        sweepAngle = 30f,
                        useCenter = false,
                        topLeft = Offset(center.x - midRad, center.y - midRad),
                        size = androidx.compose.ui.geometry.Size(midRad * 2, midRad * 2),
                        style = Stroke(width = bandWidth)
                    )
                }

                // ─── 3. Degree ticks ───
                for (deg in 0 until 360 step 5) {
                    val isMajor = deg % 10 == 0
                    val tickLength = if (isMajor) bandWidth * 0.25f else bandWidth * 0.12f
                    val outer = wheelPoint(center, outerRadius, deg.toDouble(), ascLongitude)
                    val inner = wheelPoint(center, outerRadius - tickLength, deg.toDouble(), ascLongitude)
                    drawLine(
                        color = AccentIvory.copy(alpha = if (isMajor) 0.5f else 0.3f),
                        start = inner,
                        end = outer,
                        strokeWidth = if (isMajor) 1f else 0.5f
                    )
                }

                // ─── 4. Sign boundaries ───
                for (sign in 0 until 12) {
                    val cuspLongitude = sign * 30.0
                    drawLine(
                        color = AccentIvory.copy(alpha = 0.35f),
                        start = wheelPoint(center, coreRadius, cuspLongitude, ascLongitude),
                        end = wheelPoint(center, outerRadius, cuspLongitude, ascLongitude),
                        strokeWidth = 1f
                    )
                }

                // ─── 5. Sign glyphs and house numbers ───
                val signPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.argb(230, 245, 230, 211) // AccentIvory
                    // Root cause from the accessibility review: nativeCanvas.drawText ignores
                    // Compose typography scaling unless textSize is explicitly scaled.
                    textSize = (size.width * 0.035f) * fontScale
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }
                val housePaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.argb(140, 245, 230, 211)
                    textSize = (size.width * 0.024f) * fontScale
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }

                val ascSignIndex = ascendantLongitude?.let { (floor(it / 30.0).toInt() % 12 + 12) % 12 }
                for (sign in 0 until 12) {
                    val midLongitude = sign * 30.0 + 15.0

                    // Sign glyph
                    val glyphAt = wheelPoint(center, midRad, midLongitude, ascLongitude)
                    drawContext.canvas.nativeCanvas.drawText(
                        RASHI_SYMBOLS[sign],
                        glyphAt.x,
                        glyphAt.y + signPaint.textSize / 3f,
                        signPaint
                    )

                    // House number
                    if (ascSignIndex != null) {
                        val houseNumber = ((sign - ascSignIndex) + 12) % 12 + 1
                        val houseAt = wheelPoint(
                            center, innerRadius - (size.width * 0.035f), midLongitude, ascLongitude
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            houseNumber.toString(),
                            houseAt.x,
                            houseAt.y + housePaint.textSize / 3f,
                            housePaint
                        )
                    }
                }

                // ─── 6. Inner core circle ───
                drawCircle(
                    color = SystemDarkBackground,
                    radius = coreRadius,
                    center = center
                )
                drawCircle(
                    color = AccentIvory.copy(alpha = 0.25f),
                    radius = coreRadius,
                    center = center,
                    style = Stroke(width = 1f)
                )

                // ─── 7. Aspect Lines (The Core) ───
                for (i in plottedPlanets.indices) {
                    for (j in i + 1 until plottedPlanets.size) {
                        val p1 = plottedPlanets[i]
                        val p2 = plottedPlanets[j]

                        var diff = abs(p1.longitude - p2.longitude)
                        if (diff > 180.0) diff = 360.0 - diff

                        var aspectColor: Color? = null
                        if (abs(diff - 180.0) <= 8.0) {
                            aspectColor = Color(0xFFE57373) // Opposition
                        } else if (abs(diff - 90.0) <= 8.0) {
                            aspectColor = Color(0xFFE57373) // Square
                        } else if (abs(diff - 120.0) <= 8.0) {
                            aspectColor = Color(0xFF81C784) // Trine
                        } else if (abs(diff - 60.0) <= 6.0) {
                            aspectColor = Color(0xFF64B5F6) // Sextile
                        }

                        if (aspectColor != null) {
                            val startP = wheelPoint(center, coreRadius, p1.longitude, ascLongitude)
                            val endP = wheelPoint(center, coreRadius, p2.longitude, ascLongitude)
                            val gradient = Brush.linearGradient(
                                colors = listOf(aspectColor.copy(alpha = 0.1f), aspectColor.copy(alpha = 0.6f), aspectColor.copy(alpha = 0.1f)),
                                start = startP,
                                end = endP
                            )
                            drawLine(
                                brush = gradient,
                                start = startP,
                                end = endP,
                                strokeWidth = size.width * 0.0025f
                            )
                        }
                    }
                }

                // ─── 8. The four angles (Horizon/Meridian) ───
                if (ascendantLongitude != null) {
                    val horizonAlpha = 0.7f
                    // ASC (1st) and DESC (7th)
                    drawLine(
                        color = AccentIvory.copy(alpha = horizonAlpha),
                        start = wheelPoint(center, coreRadius, ascLongitude, ascLongitude),
                        end = wheelPoint(center, outerRadius, ascLongitude, ascLongitude),
                        strokeWidth = 1.5f
                    )
                    drawLine(
                        color = AccentIvory.copy(alpha = horizonAlpha),
                        start = wheelPoint(center, coreRadius, ascLongitude + 180.0, ascLongitude),
                        end = wheelPoint(center, outerRadius, ascLongitude + 180.0, ascLongitude),
                        strokeWidth = 1f
                    )
                    // MC (10th) and IC (4th)
                    listOf(90.0, 270.0).forEach { offset ->
                        drawLine(
                            color = AccentIvory.copy(alpha = horizonAlpha),
                            start = wheelPoint(center, coreRadius, ascLongitude + offset, ascLongitude),
                            end = wheelPoint(center, outerRadius, ascLongitude + offset, ascLongitude),
                            strokeWidth = 1f
                        )
                    }

                    // "ASC" Label
                    val ascPaint = android.graphics.Paint().apply {
                        color = android.graphics.Color.argb(230, 245, 230, 211)
                        textSize = (size.width * 0.024f) * fontScale
                        textAlign = android.graphics.Paint.Align.LEFT
                        isAntiAlias = true
                        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    }
                    val ascLabelAt = wheelPoint(center, outerRadius, ascLongitude, ascLongitude)
                    drawContext.canvas.nativeCanvas.drawText(
                        "ASC",
                        ascLabelAt.x + size.width * 0.01f,
                        ascLabelAt.y - size.width * 0.01f,
                        ascPaint
                    )
                }

                // ─── 9. Plot planets ───
                val planetPaint = android.graphics.Paint().apply {
                    textSize = (size.width * 0.042f) * fontScale
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }

                for (planet in plottedPlanets) {
                    val tier = clusterTiers[planet.name] ?: 0
                    val bodyRadius = bodyOrbitRadius(size.width, tier)
                    val bodyAt = wheelPoint(center, bodyRadius, planet.longitude, ascLongitude)
                    val px = bodyAt.x
                    val py = bodyAt.y

                    val isSelected = selectedPlanet?.name == planet.name
                    val planetColor = Color(getPlanetColor(planet.name))

                    val radius = if (isSelected) size.width * 0.022f else size.width * 0.016f
                    val glowBrush = Brush.radialGradient(
                        colors = listOf(
                            (if (isSelected) AccentIvory else planetColor).copy(alpha = 0.9f),
                            (if (isSelected) AccentIvory else planetColor).copy(alpha = 0.3f),
                            Color.Transparent
                        ),
                        center = Offset(px, py),
                        radius = radius * 2.5f
                    )
                    drawCircle(
                        brush = glowBrush,
                        radius = radius * 2.5f,
                        center = Offset(px, py)
                    )
                    drawCircle(
                        color = if (isSelected) AccentIvory else planetColor,
                        radius = radius * 0.6f,
                        center = Offset(px, py)
                    )

                    // Connecting line from inner core
                    drawLine(
                        color = planetColor.copy(alpha = 0.25f),
                        start = wheelPoint(center, coreRadius, planet.longitude, ascLongitude),
                        end = Offset(px, py),
                        strokeWidth = 0.6f
                    )

                    // Planet symbol
                    val symbol = getPlanetSymbol(planet.name)
                    planetPaint.color = android.graphics.Color.argb(
                        if (isSelected) 255 else 220,
                        if (isSelected) 245 else ((getPlanetColor(planet.name) shr 16) and 0xFF).toInt(),
                        if (isSelected) 230 else ((getPlanetColor(planet.name) shr 8) and 0xFF).toInt(),
                        if (isSelected) 211 else (getPlanetColor(planet.name) and 0xFF).toInt()
                    )

                    val symbolAt = wheelPoint(
                        center, bodyRadius - size.width * 0.045f, planet.longitude, ascLongitude
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        symbol,
                        symbolAt.x,
                        symbolAt.y + planetPaint.textSize / 3f,
                        planetPaint
                    )

                    // Retrograde indicator
                    if (planet.isRetrograde) {
                        val retroPaint = android.graphics.Paint().apply {
                            color = android.graphics.Color.argb(200, 229, 115, 115) // Subtle red
                            textSize = (size.width * 0.02f) * fontScale
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        drawContext.canvas.nativeCanvas.drawText(
                            "℞",
                            symbolAt.x + size.width * 0.022f,
                            symbolAt.y - size.width * 0.01f,
                            retroPaint
                        )
                    }
                }
            }
        }

        // ── Planet Detail Tooltip ──
        AnimatedVisibility(
            visible = selectedPlanet != null,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(200))
        ) {
            selectedPlanet?.let { planet ->
                PlanetDetailCard(
                    planet = planet,
                    showHouse = showTimeDependentData && ascendantLongitude != null,
                )
            }
        }

        // ── Key Stats Row ──
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ChartStatChip(label = "Sun", value = natalChart.sunSign, symbol = "☉")
            ChartStatChip(label = "Moon", value = natalChart.moonSign, symbol = "☽")
            if (showTimeDependentData && ascendantLongitude != null) {
                ChartStatChip(label = "Rising", value = natalChart.ascendant, symbol = "↑")
            }
        }

        // These three come from the sidereal (Lahiri) chart, while the profile header and the
        // daily horoscope use the Western tropical sign derived from the birth date. The two
        // systems sit about one sign apart, so the Profile screen was showing "Pisces Sun" in
        // the header and "Sun — Aquarius" in this row, on top of each other, with nothing
        // saying why. That reads as a broken app rather than as two traditions, and a user
        // who notices it has no reason to trust any number on the screen afterwards.
        //
        // Naming the system is the fix. It is also the only honest option: the chart really is
        // sidereal and the header really is tropical, and silently switching one to match the
        // other would change either the kundali or every daily horoscope lookup.
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Sidereal · Lahiri ayanamsa (Vedic)",
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PlanetDetailCard(planet: PlanetPosition, showHouse: Boolean) {
    val planetColor = Color(getPlanetColor(planet.name))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackgroundElevated)
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = getPlanetSymbol(planet.name),
                    fontSize = 22.sp,
                    color = planetColor,
                    modifier = Modifier.padding(end = 10.dp)
                )
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = planet.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (planet.isRetrograde) {
                            Text(
                                text = " ℞ Retrograde",
                                style = MaterialTheme.typography.bodySmall,
                                color = DestructiveRed,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                    Text(
                        // House omitted when it is 0 — the "unknown" sentinel set by
                        // AstrologyApiClient.toNatalChart when the ephemeris returned no
                        // ascendant. Printing "House 0" would be a visible defect; printing a
                        // guessed house would be an invisible one.
                        text = buildString {
                            append(planet.rasiName)
                            append(" \u00B7 ")
                            append(planet.degree)
                            if (showHouse && planet.house in 1..12) {
                                append(" \u00B7 House ")
                                append(planet.house)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = planetColor,
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Nakshatra: ${planet.nakshatraName}",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 11.sp
            )
            if (planet.rasiLord.isNotBlank()) {
                Text(
                    text = "Rasi Lord: ${planet.rasiLord} · Nakshatra Lord: ${planet.nakshatraLord}",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelTertiary,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = getPlanetInsight(planet),
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                lineHeight = 17.sp,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ChartStatChip(label: String, value: String, symbol: String) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardBackground)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = symbol,
            fontSize = 16.sp,
            color = AccentIvory
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = LabelPrimary,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LabelTertiary,
            fontSize = 9.sp
        )
    }
}

/**
 * Returns a short, insightful interpretation for each planet in its sign.
 */
private fun getPlanetInsight(planet: PlanetPosition): String {
    val retro = if (planet.isRetrograde) " Since ${planet.name} is retrograde here, its energy is deeply internalized." else ""
    return when (planet.name.lowercase()) {
        "sun" -> "Your Sun in ${planet.rasiName} defines your core identity and life force. It reveals your deepest sense of self and how you radiate confidence.$retro"
        "moon" -> "Your Moon in ${planet.rasiName} governs your emotional landscape and subconscious mind. This is your inner world and instinctive reactions.$retro"
        "mars" -> "Mars in ${planet.rasiName} drives your ambition, courage, and physical energy. It shows how you take action and assert yourself.$retro"
        "mercury" -> "Mercury in ${planet.rasiName} shapes how you think, communicate, and process information. It's your intellectual signature.$retro"
        "jupiter" -> "Jupiter in ${planet.rasiName} reveals where you find growth, wisdom, and abundance. It's your natural path to expansion.$retro"
        "venus" -> "Venus in ${planet.rasiName} defines your approach to love, beauty, and pleasure. It reveals what and whom you're attracted to.$retro"
        "saturn" -> "Saturn in ${planet.rasiName} represents your life lessons, discipline, and karmic debts. It shows where you must work hardest.$retro"
        "rahu" -> "Rahu in ${planet.rasiName} points to your deepest desires and obsessions in this lifetime. It's the direction your soul is being pulled toward."
        "ketu" -> "Ketu in ${planet.rasiName} represents your past-life mastery and spiritual detachment. It shows what comes naturally but must be released."
        "ascendant" -> "Your Ascendant in ${planet.rasiName} is the mask you show the world. It defines your physical appearance, first impressions, and outer personality."
        else -> "${planet.name} in ${planet.rasiName} at ${planet.degree} influences your ${planet.nakshatraName} nakshatra energy.$retro"
    }
}
