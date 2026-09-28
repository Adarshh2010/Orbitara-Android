package com.orbitara.astrology.ui.premium.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.ascendantLongitudeOrNull
import com.orbitara.astrology.data.getPlanetSymbol
import com.orbitara.astrology.data.plottableBodies
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.TabularFigures
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// ═══════════════════════════════════════════════════════════════════════════
//  NATAL CHART
// ═══════════════════════════════════════════════════════════════════════════

/**
 * The user's actual birth chart, in miniature.
 *
 * This is the difference between a paywall and an advertisement. The screen this replaces put
 * a generic gold circle with three coloured dots on it at the top — a decoration that would
 * have looked identical for every user on earth — and then spent four paragraphs *telling*
 * the reader that their chart is calculated from their exact birth minute. Here the chart is
 * cast from [chart] and drawn: their ascendant orients the wheel, their planets sit at their
 * own longitudes, and the glyphs are the real ones. The claim and the evidence are the same
 * object.
 *
 * ### It never invents a chart
 *
 * When [chart] is null the rings are drawn empty. That is the one behaviour this must get
 * right: the codebase deliberately deleted a `generateFallbackNatalChartData` that derived a
 * whole kundali from the sun sign, because a plausible wrong chart is indistinguishable from a
 * right one and this app sells the difference. A paywall that fabricated placements to look
 * impressive would reintroduce exactly that, on the screen where money changes hands.
 *
 * ### Placement
 *
 * Longitudes are used when present. Sign-only chart data — which is what the cached Firestore
 * copy can be — carries `longitude = 0.0` for every body, so the fallback places each planet at
 * the midpoint of its house. Both are true to the data; neither is precise beyond it.
 */
@Composable
fun NatalChartHero(
    chart: NatalChartData?,
    palette: PaywallPalette,
    progress: Float,
    modifier: Modifier = Modifier,
    /**
     * Diameter of the opaque centre disc.
     *
     * Parameterised because this composable is reused at two very different scales: as the
     * 158dp hero of the chart paywall, and as the ~64dp core of [ProSystemHero]. A disc sized
     * for the former swallows the latter whole, and a wheel with no visible annulus stops being
     * recognisable as a chart — which is the entire reason it is here.
     */
    coreSize: Dp = 38.dp,
) {
    val motion = LocalMotionPreferences.current
    val measurer = rememberTextMeasurer()

    val spin = ambientSpin(
        enabled = motion.allowAmbientMotion,
        durationMs = 96_000,
        restAngle = 0f,
    )

    // Ascendant orientation is resolved once per chart, not per frame.
    val ascendant = remember(chart) { chart?.ascendantLongitudeOrNull() }
    val bodies = remember(chart) { chart?.plottableBodies()?.take(9).orEmpty() }

    val glyphs = remember(bodies, palette) {
        bodies.map { body -> ChartGlyph(body, glyphColorFor(body, palette)) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = chartDescription(chart)
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val outer = min(size.width, size.height) / 2f - 2.dp.toPx()

            // Reveal order matters: the frame draws first, then the placements arrive. That
            // reads as a chart being cast rather than as a picture fading in.
            val frameProgress = (progress / 0.65f).coerceIn(0f, 1f)
            val bodyProgress = ((progress - 0.5f) / 0.5f).coerceIn(0f, 1f)

            drawChartFrame(
                centre = centre,
                outer = outer,
                accent = palette.accent,
                progress = frameProgress,
                spin = spin,
            )

            if (glyphs.isNotEmpty() && bodyProgress > 0f) {
                drawPlacements(
                    glyphs = glyphs,
                    ascendantLongitude = ascendant,
                    centre = centre,
                    radius = outer * 0.70f,
                    measurer = measurer,
                    alpha = bodyProgress,
                )
            }
        }

        // Centre disc. Sits above the spokes so they terminate against something solid rather
        // than converging on a single pixel, which is what makes a hand-drawn wheel look
        // finished.
        Box(
            modifier = Modifier
                .size(coreSize)
                .clip(CircleShape)
                .background(PaywallTokens.Ground)
                .border(1.dp, palette.accent.copy(alpha = 0.42f * progress), CircleShape),
        )
    }
}

private data class ChartGlyph(val body: PlanetPosition, val color: Color)

/**
 * Luminaries brighter, everything else in the surface accent.
 *
 * Deliberately not [com.orbitara.astrology.data.getPlanetColor], which returns a distinct hue
 * per planet — gold, silver, red, green, orange, pink, blue-grey, purple, brown. That palette
 * is correct on the full-size chart, where a reader is identifying individual bodies and needs
 * them separable. At 158dp it is nine saturated colours in a 40dp annulus, which is the
 * "rainbow gradient" failure mode: it reads as confetti, not as a chart, and it fights the one
 * accent this screen is built on.
 */
private fun glyphColorFor(body: PlanetPosition, palette: PaywallPalette): Color =
    when (body.name.lowercase()) {
        "sun", "moon" -> PaywallTokens.TextPrimary
        else -> palette.accent.copy(alpha = 0.82f)
    }

private fun DrawScope.drawChartFrame(
    centre: Offset,
    outer: Float,
    accent: Color,
    progress: Float,
    spin: Float,
) {
    if (progress <= 0f) return

    val houseRingRadius = outer
    val zodiacRingRadius = outer * 0.84f
    val innerRingRadius = outer * 0.56f

    fun ring(radius: Float, alpha: Float, widthDp: Float) {
        val stroke = Stroke(width = widthDp.dp.toPx())
        if (progress >= 1f) {
            drawCircle(color = accent.copy(alpha = alpha), radius = radius, center = centre, style = stroke)
        } else {
            drawArc(
                color = accent.copy(alpha = alpha),
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(centre.x - radius, centre.y - radius),
                size = Size(radius * 2, radius * 2),
                style = stroke,
            )
        }
    }

    ring(houseRingRadius, 0.40f, 1.1f)
    ring(zodiacRingRadius, 0.20f, 0.8f)
    ring(innerRingRadius, 0.13f, 0.8f)

    // Twelve house cusps. Drawn between the two outer rings only — spokes running all the way
    // to the centre turn the wheel into a pie chart and bury the placements.
    val spokeAlpha = 0.16f * progress
    for (i in 0 until 12) {
        rotate(degrees = i * 30f + spin, pivot = centre) {
            drawLine(
                color = accent.copy(alpha = spokeAlpha),
                start = Offset(centre.x, centre.y - houseRingRadius),
                end = Offset(centre.x, centre.y - innerRingRadius),
                strokeWidth = 0.8.dp.toPx(),
            )
        }
    }

    // The four angles, marked heavier. This is the detail that makes it read as a real chart
    // to somebody who knows what one looks like.
    for (i in 0 until 4) {
        rotate(degrees = i * 90f + spin, pivot = centre) {
            drawLine(
                color = accent.copy(alpha = 0.34f * progress),
                start = Offset(centre.x, centre.y - houseRingRadius),
                end = Offset(centre.x, centre.y - zodiacRingRadius),
                strokeWidth = 1.4.dp.toPx(),
            )
        }
    }
}

/**
 * Places each body at its own longitude, or at its house midpoint when longitudes are absent.
 *
 * Screen angle is `180° − (longitude − ascendant)`. That puts the ascendant at nine o'clock and
 * sends increasing longitude counter-clockwise, which is the orientation of every printed
 * natal wheel — get it backwards and the chart is a mirror image of the user's, which is worse
 * than a stylised graphic because it looks authoritative and is wrong.
 */
private fun DrawScope.drawPlacements(
    glyphs: List<ChartGlyph>,
    ascendantLongitude: Double?,
    centre: Offset,
    radius: Float,
    measurer: TextMeasurer,
    alpha: Float,
) {
    val ascendant = ascendantLongitude ?: 0.0

    glyphs.forEachIndexed { index, glyph ->
        val longitude = when {
            glyph.body.longitude != 0.0 -> glyph.body.longitude
            glyph.body.house in 1..12 -> ascendant + (glyph.body.house - 1) * 30.0 + 15.0
            // Neither a longitude nor a house. Rather than stack every such body on one spoke,
            // spread them evenly — visibly an even distribution, which is honestly *not* a
            // chart, instead of a cluster that looks like a real conjunction.
            else -> ascendant + index * (360.0 / glyphs.size)
        }

        val screenDeg = 180.0 - (longitude - ascendant)
        val rad = Math.toRadians(screenDeg)
        val position = Offset(
            x = centre.x + radius * cos(rad).toFloat(),
            y = centre.y + radius * sin(rad).toFloat(),
        )

        val layout: TextLayoutResult = measurer.measure(
            text = getPlanetSymbol(glyph.body.name),
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = glyph.color.copy(alpha = glyph.color.alpha * alpha),
            ),
        )

        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                x = position.x - layout.size.width / 2f,
                y = position.y - layout.size.height / 2f,
            ),
        )
    }
}

/**
 * What a screen reader hears instead of the wheel.
 *
 * The hero is the product preview, so describing it as "chart illustration" would hide the
 * only concrete evidence on the screen from exactly the users who cannot see it. This names
 * the three placements a reader would look for first.
 */
private fun chartDescription(chart: NatalChartData?): String {
    if (chart == null) return "Your natal chart wheel, waiting for your birth details"
    val parts = mutableListOf<String>()
    chart.ascendant.takeIf { it.isNotBlank() }?.let { parts += "$it rising" }
    chart.sunSign.takeIf { it.isNotBlank() }?.let { parts += "Sun in $it" }
    chart.moonSign.takeIf { it.isNotBlank() }?.let { parts += "Moon in $it" }
    val bodies = chart.plottableBodies().size
    return if (parts.isEmpty()) {
        "Your natal chart wheel with $bodies placements"
    } else {
        "Your natal chart wheel: ${parts.joinToString(", ")}, with $bodies placements plotted"
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  COMPATIBILITY
// ═══════════════════════════════════════════════════════════════════════════

/**
 * Two charts, and the space between them.
 *
 * The subject of a compatibility purchase is a *pair*, so the hero is two identities rather
 * than one ornament — each disc carries the real initial of the person it stands for, and the
 * arc between them is the thing being bought. [youInitial] and [themInitial] come from the
 * profile and the match being run, so a user looking at this sees themselves and the specific
 * person they just checked, not two anonymous circles.
 *
 * The two discs breathe in opposite phase. That is the one bit of motion here, and it is doing
 * work: it makes the pair read as two independent bodies in relation rather than as a single
 * symmetrical decoration.
 */
@Composable
fun CompatibilityHero(
    youInitial: String,
    themInitial: String,
    palette: PaywallPalette,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val measurer = rememberTextMeasurer()

    val breath = ambientBreath(enabled = motion.allowAmbientMotion)

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription =
                    "Two connected birth charts: yours and theirs, read against each other"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val extent = min(size.width, size.height) / 2f
            val discRadius = extent * 0.36f
            val separation = extent * 0.42f

            val youCentre = Offset(centre.x - separation, centre.y)
            val themCentre = Offset(centre.x + separation, centre.y)

            // The connection, drawn first so the discs sit on top of it.
            if (progress > 0.25f) {
                val linkProgress = ((progress - 0.25f) / 0.75f).coerceIn(0f, 1f)
                drawSynastryLink(
                    from = youCentre,
                    to = themCentre,
                    lift = extent * 0.34f,
                    you = PaywallPalette.CounterpartBlue,
                    them = palette.accent,
                    progress = linkProgress,
                )
            }

            drawIdentityDisc(
                centre = youCentre,
                radius = discRadius * (0.94f + 0.06f * breath),
                accent = PaywallPalette.CounterpartBlue,
                initial = youInitial,
                measurer = measurer,
                progress = progress,
            )
            drawIdentityDisc(
                centre = themCentre,
                // Counter-phase: when one expands the other contracts.
                radius = discRadius * (1f - 0.06f * breath),
                accent = palette.accent,
                initial = themInitial,
                measurer = measurer,
                progress = progress,
            )
        }
    }
}

/**
 * A pair of arcs bowing away from the straight line between two charts.
 *
 * Two curves rather than one straight connector, meeting at the midpoint. A straight line
 * between two circles reads as a diagram of a network; two arcs read as an orbit shared,
 * which is the actual claim.
 */
private fun DrawScope.drawSynastryLink(
    from: Offset,
    to: Offset,
    lift: Float,
    you: Color,
    them: Color,
    progress: Float,
) {
    val midX = (from.x + to.x) / 2f
    val midY = (from.y + to.y) / 2f
    val stroke = Stroke(width = 1.2.dp.toPx())

    val upper = Path().apply {
        moveTo(from.x, from.y)
        quadraticTo(midX, midY - lift, to.x, to.y)
    }
    val lower = Path().apply {
        moveTo(from.x, from.y)
        quadraticTo(midX, midY + lift, to.x, to.y)
    }

    drawPath(
        path = upper,
        brush = Brush.horizontalGradient(
            listOf(you.copy(alpha = 0.55f * progress), them.copy(alpha = 0.55f * progress)),
            startX = from.x,
            endX = to.x,
        ),
        style = stroke,
    )
    drawPath(
        path = lower,
        brush = Brush.horizontalGradient(
            listOf(you.copy(alpha = 0.28f * progress), them.copy(alpha = 0.28f * progress)),
            startX = from.x,
            endX = to.x,
        ),
        style = stroke,
    )

    // The point of contact. Small, and the brightest thing in the hero — it is what the
    // report is about.
    drawCircle(
        color = Color.White.copy(alpha = 0.85f * progress),
        radius = 2.4.dp.toPx(),
        center = Offset(midX, midY),
    )
}

private fun DrawScope.drawIdentityDisc(
    centre: Offset,
    radius: Float,
    accent: Color,
    initial: String,
    measurer: TextMeasurer,
    progress: Float,
) {
    if (progress <= 0f || radius <= 0f) return

    drawCircle(
        brush = Brush.radialGradient(
            0f to accent.copy(alpha = 0.20f * progress),
            1f to Color.Transparent,
            center = centre,
            radius = radius,
        ),
        radius = radius,
        center = centre,
    )
    drawCircle(
        color = accent.copy(alpha = 0.55f * progress),
        radius = radius,
        center = centre,
        style = Stroke(width = 1.1.dp.toPx()),
    )
    // A short inner arc, so each disc reads as a chart rather than as an avatar bubble.
    drawArc(
        color = accent.copy(alpha = 0.3f * progress),
        startAngle = -120f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(centre.x - radius * 0.66f, centre.y - radius * 0.66f),
        size = Size(radius * 1.32f, radius * 1.32f),
        style = Stroke(width = 0.9.dp.toPx()),
    )

    val layout = measurer.measure(
        text = initial.take(1).uppercase(),
        style = TextStyle(
            fontFamily = OrbitaraSansFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = PaywallTokens.TextPrimary.copy(alpha = 0.92f * progress),
        ),
    )
    drawText(
        textLayoutResult = layout,
        topLeft = Offset(
            x = centre.x - layout.size.width / 2f,
            y = centre.y - layout.size.height / 2f,
        ),
    )
}

// ═══════════════════════════════════════════════════════════════════════════
//  PRO
// ═══════════════════════════════════════════════════════════════════════════

/**
 * The Orbitara system: one chart at the centre, the subscription's surfaces orbiting it.
 *
 * Pro is not a single artefact, so the hero cannot be a single object. Each node on the outer
 * ring stands for one thing the subscription actually contains, and they are spaced unevenly
 * and rotate slowly, which is what stops a ring of dots from reading as a loading spinner —
 * the failure mode of nearly every "ecosystem" graphic.
 *
 * The centre carries [chart] when the user has one, for the same reason the chart paywall does:
 * a Pro subscriber's readings are computed against their own placements, and showing them is a
 * stronger argument than any sentence about personalisation.
 */
@Composable
fun ProSystemHero(
    chart: NatalChartData?,
    palette: PaywallPalette,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val spin = ambientSpin(
        enabled = motion.allowAmbientMotion,
        durationMs = 72_000,
        restAngle = 12f,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "Your chart at the centre of the Orbitara system, with " +
                    "daily readings, relationships and questions orbiting it"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val extent = min(size.width, size.height) / 2f - 2.dp.toPx()

            val frame = (progress / 0.6f).coerceIn(0f, 1f)

            // Two orbits at different rates and directions.
            drawOrbit(centre, extent, palette.accent.copy(alpha = 0.26f), 1.0f, frame, spin)
            drawOrbit(centre, extent * 0.72f, palette.accent.copy(alpha = 0.15f), 0.8f, frame, -spin * 0.7f)

            if (progress > 0.45f) {
                val nodeAlpha = ((progress - 0.45f) / 0.55f).coerceIn(0f, 1f)
                // Uneven spacing, so the ring is a system rather than a dial.
                listOf(-72f, 6f, 88f, 168f, 232f).forEachIndexed { index, base ->
                    val onOuter = index % 2 == 0
                    val radius = if (onOuter) extent else extent * 0.72f
                    val angle = Math.toRadians((base + spin * if (onOuter) 1f else -0.7f).toDouble())
                    drawCircle(
                        color = palette.accent.copy(alpha = 0.9f * nodeAlpha),
                        radius = (if (onOuter) 3f else 2.2f).dp.toPx(),
                        center = Offset(
                            x = centre.x + radius * cos(angle).toFloat(),
                            y = centre.y + radius * sin(angle).toFloat(),
                        ),
                    )
                }
            }
        }

        // The real chart, small, at the core.
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (chart != null) {
                NatalChartHero(
                    chart = chart,
                    palette = palette,
                    progress = progress,
                    coreSize = 16.dp,
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    palette.accent.copy(alpha = 0.24f * progress),
                                    Color.Transparent,
                                )
                            )
                        )
                        .border(1.dp, palette.accent.copy(alpha = 0.4f * progress), CircleShape)
                )
            }
        }
    }
}

private fun DrawScope.drawOrbit(
    centre: Offset,
    radius: Float,
    color: Color,
    widthDp: Float,
    progress: Float,
    rotation: Float,
) {
    if (progress <= 0f) return
    val stroke = Stroke(width = widthDp.dp.toPx())
    if (progress >= 1f) {
        drawCircle(color = color, radius = radius, center = centre, style = stroke)
    } else {
        drawArc(
            color = color,
            startAngle = -90f + rotation,
            sweepAngle = 360f * progress,
            useCenter = false,
            topLeft = Offset(centre.x - radius, centre.y - radius),
            size = Size(radius * 2, radius * 2),
            style = stroke,
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  TAROT
// ═══════════════════════════════════════════════════════════════════════════

/**
 * A three-card spread, mid-reveal.
 *
 * Tarot is the one product here whose value is an *interaction*, not an artefact — the thing
 * being sold is the turn. So the hero is caught at the moment the centre card lifts and
 * rotates into view while the two beside it stay face-down. A row of three finished cards would
 * show the deck; this shows the reading.
 *
 * Deliberately does not print a specific card face. Naming one would either invent a reading
 * the user has not drawn, or promise a card they will not get — and the app's own tarot engine
 * is the only thing entitled to decide what they pull. The revealed card shows the Orbitara
 * back-mark geometry lit from behind instead: unmistakably a card, committed to nothing.
 */
@Composable
fun TarotSpreadHero(
    palette: PaywallPalette,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val breath = ambientBreath(enabled = motion.allowAmbientMotion, durationMs = 4200)

    // The lift settles at the entrance and then only breathes. A card that flips forever is a
    // distraction sitting directly above the price.
    val lift = progress
    val hover = if (motion.allowAmbientMotion) breath else 0.5f

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = "A three-card tarot spread with the centre card revealing"
            },
        contentAlignment = Alignment.Center,
    ) {
        // Side cards, face down, tilted outward.
        TarotCard(
            palette = palette,
            revealed = false,
            modifier = Modifier
                .size(width = 44.dp, height = 68.dp)
                .rotate(-14f * lift)
                .offsetByDp(x = { -34f * lift }, y = { 6f }),
            progress = progress,
        )
        TarotCard(
            palette = palette,
            revealed = false,
            modifier = Modifier
                .size(width = 44.dp, height = 68.dp)
                .rotate(14f * lift)
                .offsetByDp(x = { 34f * lift }, y = { 6f }),
            progress = progress,
        )
        // The one turning over, lifted and slightly larger.
        TarotCard(
            palette = palette,
            revealed = true,
            modifier = Modifier
                .size(width = 54.dp, height = 84.dp)
                .offsetByDp(x = { 0f }, y = { -10f - 3f * hover }),
            progress = progress,
        )
    }
}

@Composable
private fun TarotCard(
    palette: PaywallPalette,
    revealed: Boolean,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (revealed) {
                    Brush.verticalGradient(
                        listOf(
                            palette.accent.copy(alpha = 0.26f * progress),
                            PaywallTokens.GroundElevated,
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        listOf(
                            PaywallTokens.GroundElevated,
                            PaywallTokens.Ground,
                        )
                    )
                }
            )
            .border(
                width = if (revealed) 1.dp else 0.8.dp,
                color = palette.accent.copy(alpha = (if (revealed) 0.62f else 0.24f) * progress),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val r = min(size.width, size.height) * 0.24f
            val alpha = (if (revealed) 0.9f else 0.3f) * progress

            drawCircle(
                color = palette.accent.copy(alpha = alpha * 0.5f),
                radius = r,
                center = centre,
                style = Stroke(width = 0.9.dp.toPx()),
            )
            drawCircle(
                color = palette.accent.copy(alpha = alpha),
                radius = 1.6.dp.toPx(),
                center = Offset(centre.x, centre.y - r),
            )
            if (revealed) {
                // Four rays, only on the turned card, so "revealed" is legible at 54dp.
                for (i in 0 until 4) {
                    rotate(degrees = 45f + i * 90f, pivot = centre) {
                        drawLine(
                            color = palette.accent.copy(alpha = alpha * 0.45f),
                            start = Offset(centre.x, centre.y - r * 1.5f),
                            end = Offset(centre.x, centre.y - r * 2.3f),
                            strokeWidth = 0.8.dp.toPx(),
                        )
                    }
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  QUESTIONS
// ═══════════════════════════════════════════════════════════════════════════

/**
 * The question balance, as the thing being topped up.
 *
 * Questions are a utility rather than a keepsake, so this is the one hero that shows a *number*.
 * It shows the user's real current balance, which is the honest framing for the screen: they
 * are here because it is low, and seeing it is more persuasive and less manipulative than any
 * headline about unlocking guidance.
 */
@Composable
fun QuestionBalanceHero(
    balance: Int,
    palette: PaywallPalette,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics { contentDescription = if (balance == 1) "You have 1 question" else "You have $balance questions" },
        contentAlignment = Alignment.Center,
    ) {
        OrbitalRings(
            palette = palette,
            progress = (progress / 0.7f).coerceIn(0f, 1f),
            modifier = Modifier.fillMaxSize(),
            nodes = if (motion.allowAmbientMotion) listOf(-58f, 46f, 196f) else listOf(-58f),
        )
        Text(
            text = balance.toString(),
            // Tabular figures: the balance changes after a purchase, and proportional digits
            // make the number shift width as it does, nudging the rings off centre.
            style = MaterialTheme.typography.displayMedium.copy(
                fontFeatureSettings = TabularFigures,
            ),
            color = PaywallTokens.TextPrimary,
            fontWeight = FontWeight.Bold,
        )
    }
}

// ═══════════════════════════════════════════════════════════════════════════
//  SHARED MOTION HELPERS
// ═══════════════════════════════════════════════════════════════════════════

/**
 * A slow, continuous rotation, or a fixed rest angle.
 *
 * Centralised so every hero shares one gate. The [enabled] check happens before
 * `rememberInfiniteTransition` is called, not on the value it returns: a created-but-ignored
 * infinite transition keeps invalidating its composition scope every frame for as long as the
 * screen lives, so gating the value would satisfy the accessibility setting while still
 * spending the battery it exists to protect.
 */
@Composable
private fun ambientSpin(enabled: Boolean, durationMs: Int, restAngle: Float): Float {
    if (!enabled || LocalInspectionMode.current) return restAngle
    val transition = rememberInfiniteTransition(label = "hero_spin")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "spin",
    )
    return spin
}

/** A 0..1 ease in and out, for gentle scale changes. Returns a mid value when disabled. */
@Composable
private fun ambientBreath(enabled: Boolean, durationMs: Int = 3600): Float {
    if (!enabled || LocalInspectionMode.current) return 0.5f
    val transition = rememberInfiniteTransition(label = "hero_breath")
    val value by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breath",
    )
    return value
}

/**
 * Offset from animated float dp values, using the lambda overload.
 *
 * The lambda form is not a style preference here: the non-lambda `offset(x, y)` reads its
 * arguments at *composition* time, so a value that changes every frame — which the tarot hero's
 * hover does — recomposes the card on every frame. The lambda form is read during layout, so an
 * animating offset skips recomposition entirely and only re-places the node.
 */
private fun Modifier.offsetByDp(x: () -> Float, y: () -> Float): Modifier =
    this.offset { IntOffset(x().dp.roundToPx(), y().dp.roundToPx()) }
