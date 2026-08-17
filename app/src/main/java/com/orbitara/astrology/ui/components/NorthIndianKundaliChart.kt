package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.KundaliChartLayout
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.DestructiveRed
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * A North Indian kundali, drawn the way one is actually drawn.
 *
 * Houses are fixed compartments — house 1 is the top-centre diamond and the rest run
 * counter-clockwise — and the numbers written into them are rashis, rotating with the
 * ascendant. Planets appear as the conventional two-letter Vedic abbreviations, ordered by
 * degree within the sign, with retrogression marked.
 *
 * Four things were wrong with the previous version, all of them visible to anyone who can
 * read a kundali:
 *
 * - The ascendant was drawn twice. The ephemeris returns it inside the planet array, so it
 *   was plotted in house 1 as a body with an arrow glyph *and* labelled separately above
 *   the same compartment — where the label landed 18dp outside the diamond.
 * - Bodies used tropical glyphs (☉ ☽ ♂). Those belong on a Western wheel; a kundali is
 *   written in abbreviations.
 * - Sign numbers were placed 14dp below each compartment's centre, which is outside the
 *   compartment for eight of the twelve, and every planet in a house was concatenated onto
 *   one unbounded line that ran straight through the frame.
 * - An unrecognised ascendant fell back to Aries, so a chart with no usable ascendant was
 *   labelled completely and incorrectly rather than left unlabelled.
 *
 * Geometry, abbreviations and sign arithmetic live in [KundaliChartLayout] so the share
 * card and the printed poster draw the same chart from the same rules.
 */
@Composable
fun NorthIndianKundaliChart(
    chartData: NatalChartData?,
    modifier: Modifier = Modifier,
    showKey: Boolean = true,
    ascendantIsApproximate: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        KundaliSquare(
            chartData = chartData,
            showTimeDependentData = !ascendantIsApproximate,
        )

        // A kundali is only self-explanatory to someone who already reads one. Without a
        // key, "Su Mo Ke" is a chart the user cannot check against anything — and the
        // placement list that spells the names out sits behind another tap.
        if (showKey && chartData != null) {
            KundaliKey(chart = chartData, ascendantIsApproximate = ascendantIsApproximate)
        }
    }
}

/** The square itself. Split out so the key below it does not have to share its scope. */
@Composable
private fun KundaliSquare(
    chartData: NatalChartData?,
    showTimeDependentData: Boolean,
) {
    val textMeasurer = rememberTextMeasurer()
    val description = if (chartData != null && !showTimeDependentData) {
        "North Indian kundali. Rising sign and house placements are withheld because the birth time is unknown."
    } else chartData?.let { KundaliChartLayout.describe(it) }
        ?: "North Indian kundali. Chart not available."

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(SystemDarkElevated)
            .padding(14.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // The kundali is square by definition; centre it in whatever box it is given.
            val side = minOf(size.width, size.height)
            val originX = (size.width - side) / 2f
            val originY = (size.height - side) / 2f

            fun at(point: KundaliChartLayout.Pt) =
                Offset(originX + point.x * side, originY + point.y * side)

            val ascendantRashi = chartData
                ?.let { KundaliChartLayout.ascendantRashi(it) }
                ?.takeIf { showTimeDependentData }

            // Lagna wash, drawn first so the frame sits on top of it. This marks house 1
            // now that the stray "As" label — which landed outside the diamond anyway — is
            // gone. A reader of North Indian charts already knows the top diamond is the
            // lagna; one who does not is told in the key below the square.
            if (ascendantRashi != null) {
                val lagna = Path().apply {
                    val vertices = KundaliChartLayout.housePolygons[0]
                    val first = at(vertices.first())
                    moveTo(first.x, first.y)
                    vertices.drop(1).forEach { lineTo(at(it).x, at(it).y) }
                    close()
                }
                drawPath(path = lagna, color = AccentBlue.copy(alpha = 0.10f))
            }

            // Frame: the outer square carries more weight than the internal divisions, the
            // way it does in print.
            val frameColor = SeparatorColor.copy(alpha = 0.85f)
            val innerColor = SeparatorColor.copy(alpha = 0.6f)
            val frameWidth = (side * 0.0055f).coerceAtLeast(1.4.dp.toPx())
            val innerWidth = (side * 0.0035f).coerceAtLeast(1f)

            drawRect(
                color = frameColor,
                topLeft = Offset(originX, originY),
                size = Size(side, side),
                style = Stroke(width = frameWidth),
            )

            val divisions = listOf(
                // Both diagonals.
                Offset(originX, originY) to Offset(originX + side, originY + side),
                Offset(originX + side, originY) to Offset(originX, originY + side),
                // Inner diamond joining the side midpoints.
                at(KundaliChartLayout.Pt(0.5f, 0f)) to at(KundaliChartLayout.Pt(1f, 0.5f)),
                at(KundaliChartLayout.Pt(1f, 0.5f)) to at(KundaliChartLayout.Pt(0.5f, 1f)),
                at(KundaliChartLayout.Pt(0.5f, 1f)) to at(KundaliChartLayout.Pt(0f, 0.5f)),
                at(KundaliChartLayout.Pt(0f, 0.5f)) to at(KundaliChartLayout.Pt(0.5f, 0f)),
            )
            divisions.forEach { (start, end) ->
                drawLine(
                    color = innerColor,
                    start = start,
                    end = end,
                    strokeWidth = innerWidth,
                    cap = StrokeCap.Square,
                )
            }

            if (chartData == null) return@Canvas

            val bodiesByHouse = if (showTimeDependentData) {
                KundaliChartLayout.chartBodies(chartData).groupBy { it.house }
            } else {
                emptyMap()
            }
            val signFontPx = side * 0.038f
            val glyphFontPx = side * 0.045f
            val density: Density = this

            for (house in 1..12) {
                val index = house - 1

                // Rashi number, hard against the outer boundary. Omitted entirely when the
                // ascendant is unknown rather than guessed at.
                if (ascendantRashi != null) {
                    val rashi = KundaliChartLayout.signInHouse(ascendantRashi, house)
                    val layout = textMeasurer.measure(
                        text = AnnotatedString(rashi.toString()),
                        style = TextStyle(
                            color = if (house == 1) AccentBlue else LabelSecondary,
                            fontSize = signFontPx.toSp(),
                            fontWeight = if (house == 1) FontWeight.Bold else FontWeight.Medium,
                        ),
                    )
                    val anchor = at(KundaliChartLayout.signAnchors[index])
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(
                            x = anchor.x - layout.size.width / 2f,
                            y = anchor.y - layout.size.height / 2f,
                        ),
                    )
                }

                val occupants = bodiesByHouse[house].orEmpty()
                if (occupants.isEmpty()) continue

                placeGlyphs(
                    house = house,
                    reserveSignSlot = ascendantRashi != null,
                    bodies = occupants,
                    side = side,
                    originX = originX,
                    originY = originY,
                    baseFontPx = glyphFontPx,
                    measure = { body, fontPx ->
                        textMeasurer.measure(
                            text = planetLabel(body, fontPx, density),
                            style = TextStyle(
                                color = Color(getPlanetColor(body.name)),
                                fontSize = with(density) { fontPx.toSp() },
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    },
                ).forEach { placed ->
                    drawText(textLayoutResult = placed.layout, topLeft = placed.topLeft)
                }
            }
        }
    }
}

/**
 * The abbreviation key and the one thing a reader needs to know to orient themselves.
 *
 * Deliberately plain wrapping text rather than a chip row: it has to survive a large
 * system font scale, and only the bodies actually in this chart are listed, so it stays
 * short.
 */
@Composable
private fun KundaliKey(chart: NatalChartData, ascendantIsApproximate: Boolean) {
    if (ascendantIsApproximate) {
        Text(
            text = "Birth time unknown. Rising sign and house placements are withheld; " +
                "use the placement list for the noon-estimated planetary positions.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp),
        )
        return
    }

    val bodies = KundaliChartLayout.chartBodies(chart)
        .distinctBy { it.name }
        .sortedBy { TRADITIONAL_ORDER.indexOf(it.name.lowercase()).let { i -> if (i < 0) 99 else i } }
    if (bodies.isEmpty()) return

    val key = bodies.joinToString("   ") {
        "${KundaliChartLayout.vedicAbbreviation(it.name)} ${it.name}"
    }
    val ascendant = KundaliChartLayout.ascendantRashi(chart)

    Column(modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp)) {
        Text(
            // The lagna is only stated flatly when it was cast from a known birth time.
            // Without one the chart is cast for noon — a standard convention, and right for
            // every planet's sign, but the ascendant and therefore all twelve house
            // positions are only as right as noon happens to be. Naming the sign without
            // that caveat would make the one uncertain placement read as the most certain.
            text = when {
                ascendant == null ->
                    "House 1 is the top diamond. Houses run anticlockwise. Sign numbers are " +
                        "not shown because this chart has no ascendant."

                else ->
                    "House 1 is the top diamond — your " +
                        "${KundaliChartLayout.signLabel(ascendant)} lagna. Houses run " +
                        "anticlockwise; the numbers are signs, 1 Aries to 12 Pisces."
            },
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = key,
            style = MaterialTheme.typography.bodySmall,
            color = LabelTertiary,
        )
        if (bodies.any { it.isRetrograde }) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "A superscript R marks a retrograde planet.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
            )
        }
    }
}

/** The order the nine grahas are conventionally listed in. */
private val TRADITIONAL_ORDER = listOf(
    "sun", "moon", "mars", "mercury", "jupiter", "venus", "saturn", "rahu", "ketu",
    "uranus", "neptune", "pluto",
)

/**
 * "Ma", or "Ma" with a superscript R when retrograde.
 *
 * Retrogression was not shown at all before, which is not a cosmetic omission — half of
 * what a reader does with a kundali depends on it, and the data was already in
 * [PlanetPosition.isRetrograde], unused.
 */
private fun planetLabel(body: PlanetPosition, fontPx: Float, density: Density): AnnotatedString =
    buildAnnotatedString {
        append(KundaliChartLayout.vedicAbbreviation(body.name))
        if (body.isRetrograde) {
            withStyle(
                SpanStyle(
                    color = DestructiveRed,
                    fontSize = with(density) { (fontPx * 0.66f).toSp() },
                    baselineShift = BaselineShift.Superscript,
                    fontWeight = FontWeight.Bold,
                )
            ) {
                append("R")
            }
        }
    }

private class PlacedGlyph(val layout: TextLayoutResult, val topLeft: Offset)

/**
 * Fits a house's planets inside its compartment.
 *
 * The twelve compartments are three different shapes at four different orientations, and
 * a house can hold anything from one body to six. Rather than hand-tune a text box for
 * each, every candidate row asks [KundaliChartLayout.rowSpan] how much width the
 * compartment actually offers at the height it is about to occupy, and the first
 * combination of glyph size and glyphs-per-row that fits wins. A stellium in a corner
 * triangle shrinks; a lone planet in a kendra diamond stays full size.
 */
private fun placeGlyphs(
    house: Int,
    reserveSignSlot: Boolean,
    bodies: List<PlanetPosition>,
    side: Float,
    originX: Float,
    originY: Float,
    baseFontPx: Float,
    measure: (PlanetPosition, Float) -> TextLayoutResult,
): List<PlacedGlyph> {
    val anchor = KundaliChartLayout.planetAnchors[house - 1]
    val padding = side * 0.014f

    fun attempt(rows: List<List<PlanetPosition>>, fontPx: Float, relaxed: Boolean): List<PlacedGlyph>? {
        val gap = fontPx * 0.30f
        val rowHeight = fontPx * 1.22f
        val blockTop = originY + anchor.y * side - rowHeight * rows.size / 2f
        val placed = ArrayList<PlacedGlyph>(bodies.size)

        rows.forEachIndexed { rowIndex, row ->
            val layouts = row.map { measure(it, fontPx) }
            val rowWidth = layouts.sumOf { it.size.width }.toFloat() + gap * (layouts.size - 1)
            val centerY = blockTop + rowHeight * (rowIndex + 0.5f)

            // Ask the compartment how much room it offers where this row will land.
            val span = KundaliChartLayout.availableRow(
                house = house,
                yTop = (centerY - rowHeight * 0.44f - originY) / side,
                yBottom = (centerY + rowHeight * 0.44f - originY) / side,
                reserveSignSlot = reserveSignSlot,
            ) ?: if (relaxed) 0f..1f else return null

            val low = originX + span.start * side + padding
            val high = originX + span.endInclusive * side - padding
            if (high - low < rowWidth && !relaxed) return null

            val half = rowWidth / 2f
            val centerX = if (high - low < rowWidth) {
                (low + high) / 2f
            } else {
                (originX + anchor.x * side).coerceIn(low + half, high - half)
            }

            var cursor = centerX - half
            layouts.forEach { layout ->
                placed += PlacedGlyph(
                    layout = layout,
                    topLeft = Offset(cursor, centerY - layout.size.height / 2f),
                )
                cursor += layout.size.width + gap
            }
        }
        return placed
    }

    val splits = KundaliChartLayout.rowSplitCandidates(bodies.size)
    for (scale in GLYPH_SCALES) {
        val fontPx = baseFontPx * scale
        for (perRow in splits) {
            val rows = KundaliChartLayout.splitIntoRows(house, bodies, perRow)
            attempt(rows, fontPx, relaxed = false)?.let { return it }
        }
    }
    // Nothing fit cleanly — an unusually crowded corner triangle. Draw it at the smallest
    // size, centred in whatever room there is, rather than dropping planets from the chart.
    return attempt(
        KundaliChartLayout.splitIntoRows(house, bodies, 2),
        baseFontPx * GLYPH_SCALES.last(),
        relaxed = true,
    ).orEmpty()
}

private val GLYPH_SCALES = floatArrayOf(1f, 0.92f, 0.84f, 0.76f, 0.68f, 0.6f, 0.52f)
