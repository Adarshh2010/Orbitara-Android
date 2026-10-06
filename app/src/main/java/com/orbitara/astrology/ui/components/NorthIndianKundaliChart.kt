package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.orbitara.astrology.theme.CardBackgroundElevated
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SeparatorColor
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.KundaliChartLayout
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CardBackground
import com.orbitara.astrology.theme.DestructiveRed
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.deviceTiltParallax
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * A North Indian kundali, drawn the way one is actually drawn.
 *
 * Houses are fixed compartments — house 1 is the top-centre diamond and the rest run
 * counter-clockwise — and the numbers written into them are rashis, rotating with the
 * ascendant. Planets appear as the conventional two-letter Vedic abbreviations, ordered by
 * degree within the sign, with retrogression marked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NorthIndianKundaliChart(
    chartData: NatalChartData?,
    modifier: Modifier = Modifier,
    showKey: Boolean = true,
    ascendantIsApproximate: Boolean = false,
    /**
     * When set, a tapped house is reported here instead of opening the built-in inspector, so
     * the caller can apply the same free/Pro rules the wheel uses.
     */
    onHouseSelected: ((Int) -> Unit)? = null,
) {
    var selectedHouse by remember { mutableStateOf<Int?>(null) }
    val haptic = rememberHapticFeedback()

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            color = CardBackgroundElevated,
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = OrbitaraIcons.Info,
                    contentDescription = null,
                    tint = LabelTertiary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Tap any house to read it",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        KundaliSquare(
            chartData = chartData,
            selectedHouse = selectedHouse,
            onHouseTapped = { house ->
                haptic.play(HapticFeedbackType.Light)
                if (onHouseSelected != null) onHouseSelected(house) else selectedHouse = house
            }
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "This is where everything was when you were born. The 1st house is your rising sign. The rest is what you are working with.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (showKey && chartData != null) {
            KundaliKey(chart = chartData, ascendantIsApproximate = ascendantIsApproximate)
        }

        val house = selectedHouse
        val chart = chartData
        if (house != null && chart != null) {
            VedicHouseInspectorSheet(
                houseNumber = house,
                chartData = chart,
                onDismiss = { selectedHouse = null }
            )
        }
    }
}

/** The square itself. Split out so the key below it does not have to share its scope. */
@Composable
private fun KundaliSquare(
    chartData: NatalChartData?,
    selectedHouse: Int? = null,
    onHouseTapped: ((Int) -> Unit)? = null,
) {
    val textMeasurer = rememberTextMeasurer()
    val description = chartData?.let { KundaliChartLayout.describe(it) }
        ?: "North Indian kundali. Chart not available."

    val colors = OrbitaraTheme.colors
    val isDark = colors.isDark

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .deviceTiltParallax(depthX = 6.dp, depthY = 6.dp, rotationMaxDeg = 2.5f)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.cardElevated)
            .border(0.5.dp, colors.separator, RoundedCornerShape(12.dp))
            .padding(14.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(chartData) {
                    if (onHouseTapped != null) {
                        detectTapGestures { offset ->
                            val side = minOf(size.width, size.height)
                            if (side <= 0) return@detectTapGestures
                            val originX = (size.width - side) / 2f
                            val originY = (size.height - side) / 2f
                            if (offset.x >= originX && offset.x <= originX + side &&
                                offset.y >= originY && offset.y <= originY + side
                            ) {
                                val normX = (offset.x - originX) / side
                                val normY = (offset.y - originY) / side
                                val hitHouse = KundaliChartLayout.houseAtPoint(normX, normY)
                                if (hitHouse != null) {
                                    onHouseTapped(hitHouse)
                                }
                            }
                        }
                    }
                }
        ) {
            val side = minOf(size.width, size.height)
            if (side <= 0f) return@Canvas
            val originX = (size.width - side) / 2f
            val originY = (size.height - side) / 2f

            fun at(point: KundaliChartLayout.Pt) =
                Offset(originX + point.x * side, originY + point.y * side)

            val ascendantRashi = chartData?.let { KundaliChartLayout.ascendantRashi(it) }
            val centerOffset = Offset(originX + side * 0.5f, originY + side * 0.5f)

            // ── 1. Sacred Central Brahma Sthana Amber Radiant Glow ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = if (isDark) listOf(
                        AccentGold.copy(alpha = 0.16f),
                        AccentGold.copy(alpha = 0.05f),
                        Color.Transparent
                    ) else listOf(
                        Color(0xFF9A7B38).copy(alpha = 0.14f),
                        Color(0xFF9A7B38).copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = centerOffset,
                    radius = side * 0.46f
                ),
                center = centerOffset,
                radius = side * 0.46f
            )

            // ── 2. Lagna (House 1 / Ascendant) Royal Aura ──
            if (ascendantRashi != null) {
                val lagna = Path().apply {
                    val vertices = KundaliChartLayout.housePolygons[0]
                    val first = at(vertices[0])
                    moveTo(first.x, first.y)
                    for (i in 1 until vertices.size) {
                        val pt = at(vertices[i])
                        lineTo(pt.x, pt.y)
                    }
                    close()
                }
                // Ambient luminous fill radiating downward
                drawPath(
                    path = lagna,
                    brush = Brush.verticalGradient(
                        colors = if (isDark) listOf(
                            AccentBlue.copy(alpha = 0.24f),
                            AccentBlue.copy(alpha = 0.08f)
                        ) else listOf(
                            Color(0xFF38567A).copy(alpha = 0.16f),
                            Color(0xFF38567A).copy(alpha = 0.04f)
                        ),
                        startY = originY,
                        endY = originY + side * 0.5f
                    )
                )
                // Luminous subtle Lagna contour
                drawPath(
                    path = lagna,
                    color = if (isDark) AccentBlue.copy(alpha = 0.42f) else Color(0xFF38567A).copy(alpha = 0.55f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // ── 3. Selected House Dynamic Interactive Radiance ──
            if (selectedHouse != null && selectedHouse in 1..12) {
                val selectedPoly = Path().apply {
                    val vertices = KundaliChartLayout.housePolygons[selectedHouse - 1]
                    val first = at(vertices[0])
                    moveTo(first.x, first.y)
                    for (i in 1 until vertices.size) {
                        val pt = at(vertices[i])
                        lineTo(pt.x, pt.y)
                    }
                    close()
                }
                drawPath(
                    path = selectedPoly,
                    brush = Brush.radialGradient(
                        colors = if (isDark) listOf(
                            AccentGold.copy(alpha = 0.35f),
                            AccentGold.copy(alpha = 0.14f)
                        ) else listOf(
                            Color(0xFF8C6826).copy(alpha = 0.22f),
                            Color(0xFF8C6826).copy(alpha = 0.07f)
                        ),
                        center = centerOffset,
                        radius = side * 0.5f
                    )
                )
                drawPath(
                    path = selectedPoly,
                    color = if (isDark) AccentGold.copy(alpha = 0.85f) else Color(0xFF735620).copy(alpha = 0.90f),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }

            val frameColor = if (isDark) AccentGold.copy(alpha = 0.78f) else Color(0xFF735620)
            val frameInnerGlow = if (isDark) AccentGold.copy(alpha = 0.20f) else Color(0xFF8C6826).copy(alpha = 0.28f)
            val innerColor = if (isDark) AccentGold.copy(alpha = 0.55f) else Color(0xFF8C6826).copy(alpha = 0.80f)
            val lineBloomColor = if (isDark) AccentGold.copy(alpha = 0.18f) else Color(0xFF8C6826).copy(alpha = 0.10f)
            val frameWidth = (side * 0.0055f).coerceAtLeast(1.5.dp.toPx())
            val innerWidth = (side * 0.0035f).coerceAtLeast(1f)

            // ── 4. Outer Sacred Vedic Dual Frame ──
            drawRect(
                color = frameColor,
                topLeft = Offset(originX, originY),
                size = Size(side, side),
                style = Stroke(width = frameWidth),
            )

            // Delicate inner inset framing ring
            val frameInset = side * 0.012f
            drawRect(
                color = frameInnerGlow,
                topLeft = Offset(originX + frameInset, originY + frameInset),
                size = Size(side - (frameInset * 2f), side - (frameInset * 2f)),
                style = Stroke(width = 0.7.dp.toPx()),
            )

            // Sacred Diamond Corner Rosettes
            val cornerSize = (side * 0.022f).coerceAtLeast(4.dp.toPx())
            val corners = listOf(
                Offset(originX, originY),
                Offset(originX + side, originY),
                Offset(originX + side, originY + side),
                Offset(originX, originY + side)
            )
            corners.forEach { corner ->
                val rosette = Path().apply {
                    moveTo(corner.x, corner.y - cornerSize)
                    lineTo(corner.x + cornerSize, corner.y)
                    lineTo(corner.x, corner.y + cornerSize)
                    lineTo(corner.x - cornerSize, corner.y)
                    close()
                }
                drawPath(rosette, if (isDark) AccentGold.copy(alpha = 0.70f) else Color(0xFF735620).copy(alpha = 0.85f))
            }

            // ── 5. Sacred Geometric Lines (Dual-Pass Bloom + Hairline) ──
            // Diagonals Bloom Pass
            drawLine(
                color = lineBloomColor,
                start = Offset(originX, originY),
                end = Offset(originX + side, originY + side),
                strokeWidth = innerWidth * 2.8f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = lineBloomColor,
                start = Offset(originX + side, originY),
                end = Offset(originX, originY + side),
                strokeWidth = innerWidth * 2.8f,
                cap = StrokeCap.Round
            )

            // Diagonals Crisp Pass
            drawLine(
                color = innerColor,
                start = Offset(originX, originY),
                end = Offset(originX + side, originY + side),
                strokeWidth = innerWidth,
                cap = StrokeCap.Square
            )
            drawLine(
                color = innerColor,
                start = Offset(originX + side, originY),
                end = Offset(originX, originY + side),
                strokeWidth = innerWidth,
                cap = StrokeCap.Square
            )

            // Inner diamond joining the side midpoints
            val midTop = at(KundaliChartLayout.Pt(0.5f, 0f))
            val midRight = at(KundaliChartLayout.Pt(1f, 0.5f))
            val midBottom = at(KundaliChartLayout.Pt(0.5f, 1f))
            val midLeft = at(KundaliChartLayout.Pt(0f, 0.5f))

            // Inner diamond Bloom Pass
            drawLine(color = lineBloomColor, start = midTop, end = midRight, strokeWidth = innerWidth * 2.8f, cap = StrokeCap.Round)
            drawLine(color = lineBloomColor, start = midRight, end = midBottom, strokeWidth = innerWidth * 2.8f, cap = StrokeCap.Round)
            drawLine(color = lineBloomColor, start = midBottom, end = midLeft, strokeWidth = innerWidth * 2.8f, cap = StrokeCap.Round)
            drawLine(color = lineBloomColor, start = midLeft, end = midTop, strokeWidth = innerWidth * 2.8f, cap = StrokeCap.Round)

            // Inner diamond Crisp Pass
            drawLine(color = innerColor, start = midTop, end = midRight, strokeWidth = innerWidth, cap = StrokeCap.Square)
            drawLine(color = innerColor, start = midRight, end = midBottom, strokeWidth = innerWidth, cap = StrokeCap.Square)
            drawLine(color = innerColor, start = midBottom, end = midLeft, strokeWidth = innerWidth, cap = StrokeCap.Square)
            drawLine(color = innerColor, start = midLeft, end = midTop, strokeWidth = innerWidth, cap = StrokeCap.Square)

            if (chartData == null) return@Canvas

            val bodiesByHouse = KundaliChartLayout.chartBodies(chartData).groupBy { it.house }
            val signFontPx = side * 0.038f
            val glyphFontPx = side * 0.045f
            val density: Density = this

            for (house in 1..12) {
                val index = house - 1

                // Rashi number, hard against the outer boundary. Omitted entirely when the
                // ascendant is unknown rather than guessed at.
                if (ascendantRashi != null) {
                    val rashi = KundaliChartLayout.signInHouse(ascendantRashi, house)
                    val rashiColor = when {
                        house == 1 -> if (isDark) AccentBlue else Color(0xFF38567A)
                        isDark -> LabelSecondary
                        else -> Color(0xFF57534E)
                    }
                    val layout = textMeasurer.measure(
                        text = AnnotatedString(rashi.toString()),
                        style = TextStyle(
                            color = rashiColor,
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
                                color = getAdaptivePlanetColor(body.name, isDark),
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

                ascendantIsApproximate ->
                    "House 1 is the top diamond. Houses run anticlockwise; the numbers are " +
                        "signs, 1 Aries to 12 Pisces. Without your birth time this chart is " +
                        "cast for noon, so the lagna shown " +
                        "(${KundaliChartLayout.signLabel(ascendant)}) and the house " +
                        "positions are approximate."

                else ->
                    "House 1 is the top diamond. Your " +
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

internal fun getAdaptivePlanetColor(name: String, isDark: Boolean): Color {
    if (isDark) return Color(getPlanetColor(name))
    return when (name.lowercase().trim()) {
        "sun" -> Color(0xFF9A7B38)       // Deep Amber Bronze
        "moon" -> Color(0xFF3A4454)      // Deep Celestial Slate Silver
        "mars" -> Color(0xFFA83824)      // Terracotta Rust
        "mercury" -> Color(0xFF1F606A)   // Deep Oceanic Slate Teal
        "jupiter" -> Color(0xFF8A5B10)   // Rich Solar Bronze
        "venus" -> Color(0xFF943D4E)     // Deep Dusty Rose
        "saturn" -> Color(0xFF5E4920)    // Antique Deep Bronze
        "rahu" -> Color(0xFF523D6B)      // Deep Royal Amethyst
        "ketu" -> Color(0xFF6B4B2E)      // Deep Umber Bronze
        "uranus" -> Color(0xFF1E5B6A)    // Deep Aquamarine Slate
        "neptune" -> Color(0xFF1C3F73)   // Deep Azure Cobalt
        "pluto" -> Color(0xFF522E4B)     // Deep Plum Obsidian
        "ascendant" -> Color(0xFF1C1917) // Obsidian Mineral Ink
        else -> Color(0xFF57534E)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VedicHouseInspectorSheet(
    houseNumber: Int,
    chartData: NatalChartData,
    onDismiss: () -> Unit,
) {
    val info = KundaliChartLayout.getHouseInfo(houseNumber)
    val ascendant = KundaliChartLayout.ascendantRashi(chartData)
    val rashi = ascendant?.let { KundaliChartLayout.signInHouse(it, houseNumber) }
    val rashiName = rashi?.let { KundaliChartLayout.signLabel(it) } ?: "Unknown"
    
    val occupants = chartData.planets.filter { it.house == houseNumber && !it.name.equals("Ascendant", ignoreCase = true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CardBackground,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "House $houseNumber • ${info.sanskritName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AccentGold,
                    )
                    Text(
                        text = info.englishTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Rasi & Natural Karaka Card
            Surface(
                color = CardBackgroundElevated,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "SIGN · VEDIC (SIDEREAL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            // English first, the Sanskrit rashi as secondary depth.
                            text = com.orbitara.astrology.data.reports.NatalSigns.withSanskrit(rashiName),
                            style = MaterialTheme.typography.bodyLarge,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "NATURAL SIGNIFICATOR",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = info.naturalKaraka,
                            style = MaterialTheme.typography.bodyLarge,
                            color = AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Significance
            Text(
                text = "ASTROLOGICAL SIGNIFICANCE",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = info.significance,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 22.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Life Domains (Tags)
            Text(
                text = "PRIMARY LIFE DOMAINS",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (domain in info.primaryDomains.take(2)) {
                    Surface(
                        color = CardBackgroundElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = domain,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            if (info.primaryDomains.size > 2) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (domain in info.primaryDomains.drop(2)) {
                        Surface(
                            color = CardBackgroundElevated,
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = domain,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Occupying Planets
            Text(
                text = "OCCUPYING PLANETS (${occupants.size})",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (occupants.isEmpty()) {
                Surface(
                    color = CardBackgroundElevated.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No direct planetary occupants in this house. Its results are guided by the lord of $rashiName.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelTertiary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                for (planet in occupants) {
                    OccupantPlanetRow(planet = planet)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun OccupantPlanetRow(planet: PlanetPosition) {
    val isRetro = planet.isRetrograde
    val isDark = OrbitaraTheme.colors.isDark
    val degreeText = if (planet.degree.isNotBlank()) planet.degree else "Direct"
    Surface(
        color = CardBackgroundElevated,
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(getAdaptivePlanetColor(planet.name, isDark), RoundedCornerShape(5.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isRetro) "${planet.name} (Retrograde)" else planet.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isRetro) DestructiveRed else LabelPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = degreeText,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary
            )
        }
    }
}
