package com.orbitara.astrology.utils.report

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A measured, flowing block layout engine for long-form PDF reports.
 *
 * ## The defect this replaces
 *
 * Both report renderers drew content by advancing a `cursorY` and bailing out when it ran
 * past a threshold:
 *
 *     if (cursorY > h * 0.82f) break
 *     for (item in items.take(3)) { ... }
 *
 * Neither line is a layout decision; both are silent data loss. The `break` discards whatever
 * the generator produced past the fold, and the `take(3)` discards the fourth insight before
 * it is ever measured. The reader paid for that content and has no way to know it existed.
 * Cards were also drawn at fixed heights (`triH = h * 0.125f`), so text that ran long
 * overflowed its own box and collided with the block beneath it.
 *
 * ## How this works instead
 *
 * Content is declared as a list of [Block]s. Each block can [measure] itself against a known
 * column width *before* anything is drawn, so the engine always knows whether it fits in the
 * space remaining. A block that does not fit is either split at a legal interior boundary —
 * for prose, a line boundary — or moved whole to the next page. Nothing is ever dropped, and
 * a document simply becomes as long as its content requires, which is the explicit
 * instruction for these two products: page count follows content, not the other way round.
 *
 * The engine is deliberately not a general typesetter. It has no floats, no multi-column
 * balancing, and no widow/orphan optimiser beyond [keepWithNext]. It has exactly the features
 * these two documents need, which keeps it small enough to reason about without a test
 * harness that can run Android graphics.
 */
/**
 * The list mark on Orbitara's pages: a small solid round dot, as a printed book sets a bullet.
 * Never a box, never a checkbox, never a four-point sparkle.
 */
internal fun drawStarMark(canvas: Canvas, theme: ReportTheme, cx: Float, cy: Float, r: Float, color: Int) {
    canvas.drawCircle(cx, cy, r * 0.42f, theme.fillPaint(color))
}

@Serializable
sealed class Block {

    /**
     * Height this block occupies at [width], in points.
     *
     * Must be pure: the engine calls it more than once per block (once to test the fit, again
     * after a split) and relies on the answer being stable.
     */
    abstract fun measure(theme: ReportTheme, width: Float): Float

    /** Render at [x], [top]. Implementations must not draw outside `top..top+measure`. */
    abstract fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float)

    /**
     * Split so the first part fits in [availableHeight], or null when the block cannot be
     * divided. Returning null is normal — a card or a heading is atomic — and the engine
     * responds by moving the whole block to the next page.
     */
    open fun split(theme: ReportTheme, width: Float, availableHeight: Float): Pair<Block, Block>? = null

    /**
     * When true, this block must not be the last on a page. Headings set it so a section
     * title cannot be stranded at the foot of a page with its body overleaf.
     */
    open val keepWithNext: Boolean get() = false

    // ── Structural ────────────────────────────────────────────────────────────

    /** Vertical space. */
    @Serializable
    @SerialName("space")
    data class Space(val points: Float) : Block() {
        override fun measure(theme: ReportTheme, width: Float) = points * theme.page.scale
        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) = Unit
    }

    /** Forces the following content onto a new page. */
    @Serializable
    @SerialName("pageBreak")
    object PageBreak : Block() {
        override fun measure(theme: ReportTheme, width: Float) = 0f
        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) = Unit
    }

    /**
     * A faint engraving plate set behind the top-right of a section opener.
     *
     * Zero height, so it never moves text and never changes pagination. [flowBlocks] holds it
     * back and places it on the same page, at the same y, as the next real block (the
     * section heading), so a heading pushed overleaf by keep-with-next takes its plate with
     * it. The renderer draws plates before any other block on the page, so they sit behind
     * the text. This is the one block that deliberately draws outside `top..top+measure`.
     */
    @Serializable
    @SerialName("plate")
    data class Plate(val key: String) : Block() {
        override fun measure(theme: ReportTheme, width: Float) = 0f

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            val page = theme.page
            val aspect = ReportArt.plateAspect(key, theme.stock) ?: return
            val plateTop = (top - theme.spaceSm).coerceAtLeast(page.margin)
            val maxH = minOf(page.heightPt * 0.30f, page.contentBottom - plateTop)
            var w = page.contentWidth * (if (page == ReportPage.Compact) 0.42f else 0.32f)
            if (w * aspect > maxH) w = maxH / aspect
            if (w < page.contentWidth * 0.16f) return // no room worth drawing into
            // Faint enough that a heading drawn over it stays fully legible on both papers.
            val alpha = if (theme.onLight) 0.09f else 0.07f
            ReportArt.drawPlate(canvas, key, theme.stock, x + width - w, plateTop, w, alpha)
        }
    }

    /** A hairline rule with optional centred ornament. */
    @Serializable
    @SerialName("divider")
    data class Divider(val ornament: Boolean = false) : Block() {
        override fun measure(theme: ReportTheme, width: Float) = theme.spaceLg

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            val y = top + theme.spaceLg / 2f
            val stroke = theme.strokePaint()
            if (!ornament) {
                canvas.drawLine(x, y, x + width, y, stroke)
                return
            }
            val gap = width * 0.055f
            canvas.drawLine(x, y, x + width / 2f - gap, y, stroke)
            canvas.drawLine(x + width / 2f + gap, y, x + width, y, stroke)
            val r = theme.spaceXs * 0.9f
            val dot = theme.fillPaint(theme.accentPrimary)
            val cx = x + width / 2f
            if (theme.romance) {
                drawHeart(canvas, cx, y, r * 2.6f, dot)
                return
            }
            val path = Path().apply {
                moveTo(cx, y - r); lineTo(cx + r * 0.72f, y); lineTo(cx, y + r); lineTo(cx - r * 0.72f, y); close()
            }
            canvas.drawPath(path, dot)
        }
    }

    // ── Headings ──────────────────────────────────────────────────────────────

    /**
     * A section opener: small caps eyebrow, title, optional subtitle, and a rule.
     * [keepWithNext] is true — a title alone at the foot of a page is a layout bug.
     */
    @Serializable
    @SerialName("heading")
    data class Heading(
        val title: String,
        val eyebrow: String? = null,
        val subtitle: String? = null,
        val rule: Boolean = true,
    ) : Block() {

        override val keepWithNext: Boolean get() = true

        override fun measure(theme: ReportTheme, width: Float): Float {
            var h = 0f
            if (!eyebrow.isNullOrBlank()) h += theme.sizeMicro * 1.4f + theme.spaceSm
            h += wrapText(title, theme.sectionPaint(), width).size * theme.sizeSection * 1.14f
            if (!subtitle.isNullOrBlank()) {
                h += theme.spaceXs
                h += wrapText(subtitle, theme.paint(theme.sizeSub, theme.serifItalic, theme.subtle), width)
                    .size * theme.sizeSub * 1.34f
            }
            if (rule) h += theme.spaceMd + theme.sizeBody * 0.4f
            return h + theme.spaceMd
        }

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            var y = top
            if (!eyebrow.isNullOrBlank()) {
                val p = theme.eyebrowPaint()
                y += theme.sizeMicro * 1.1f
                canvas.drawText(fitLine(eyebrow.uppercase(), p, width), x, y, p)
                y += theme.spaceSm
            }
            val tp = theme.sectionPaint()
            y = drawLines(canvas, wrapText(title, tp, width), x, y, tp, theme.sizeSection * 1.14f)
            if (!subtitle.isNullOrBlank()) {
                val sp = theme.paint(theme.sizeSub, theme.serifItalic, theme.subtle)
                y += theme.spaceXs
                y = drawLines(canvas, wrapText(subtitle, sp, width), x, y, sp, theme.sizeSub * 1.34f)
            }
            if (rule) {
                // A short gold hairline under every title.
                y += theme.spaceMd
                canvas.drawLine(x, y, x + width * 0.16f, y,
                    theme.strokePaint(theme.accentPrimary, 0.9f * theme.page.scale))
            }
        }
    }

    /** A minor heading inside a section. */
    @Serializable
    @SerialName("subheading")
    data class SubHeading(val text: String) : Block() {
        override val keepWithNext: Boolean get() = true
        override fun measure(theme: ReportTheme, width: Float) =
            wrapText(text, theme.subPaint(), width).size * theme.sizeSub * 1.3f + theme.spaceSm

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            val p = theme.subPaint()
            drawLines(canvas, wrapText(text, p, width), x, top, p, theme.sizeSub * 1.3f)
        }
    }

    // ── Prose ─────────────────────────────────────────────────────────────────

    /**
     * A paragraph. The one block type that splits, because prose is the only content here
     * with a legal interior break: between any two lines.
     *
     * [preWrapped] carries lines across a split so the second half is not re-wrapped from a
     * string and does not re-measure differently.
     */
    @Serializable
    @SerialName("paragraph")
    data class Paragraph(
        val text: String,
        val lead: Boolean = false,
        val italic: Boolean = false,
        val color: Int? = null,
        val spaceAfter: Boolean = true,
        private val preWrapped: List<String>? = null,
    ) : Block() {

        private fun paint(theme: ReportTheme): Paint = when {
            lead -> theme.leadPaint()
            italic -> theme.italicPaint(color ?: theme.subtle)
            else -> theme.bodyPaint(color ?: theme.ink)
        }

        private fun leading(theme: ReportTheme) = if (lead) theme.leadingLead else theme.leadingBody

        private fun lines(theme: ReportTheme, width: Float): List<String> =
            preWrapped ?: wrapText(text, paint(theme), width)

        override fun measure(theme: ReportTheme, width: Float): Float =
            lines(theme, width).size * leading(theme) + if (spaceAfter) theme.spaceMd else 0f

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            drawLines(canvas, lines(theme, width), x, top, paint(theme), leading(theme))
        }

        override fun split(theme: ReportTheme, width: Float, availableHeight: Float): Pair<Block, Block>? {
            val all = lines(theme, width)
            val leading = leading(theme)
            val fits = (availableHeight / leading).toInt()
            // Never strand fewer than two lines on either side of the break.
            if (fits < 2 || all.size - fits < 2) return null
            return Paragraph(text, lead, italic, color, spaceAfter = false, preWrapped = all.take(fits)) to
                Paragraph(text, lead, italic, color, spaceAfter, preWrapped = all.drop(fits))
        }
    }

    /** A large opening quotation, set centred in italic with generous air. */
    @Serializable
    @SerialName("quote")
    data class PullQuote(val text: String, val attribution: String? = null) : Block() {

        override fun measure(theme: ReportTheme, width: Float): Float {
            val w = width * 0.84f
            val p = theme.pullQuotePaint()
            var h = theme.spaceLg + wrapText(text, p, w).size * theme.sizeLead * 1.62f + theme.spaceLg
            if (!attribution.isNullOrBlank()) h += theme.sizeSmall * 1.6f
            return h
        }

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            val w = width * 0.84f
            val inset = x + (width - w) / 2f
            val p = theme.pullQuotePaint()
            var y = top + theme.spaceLg
            val ls = wrapText(text, p, w)
            val leading = theme.sizeLead * 1.62f
            // Centre each line individually.
            for (line in ls) {
                y += leading
                val lw = p.measureText(line)
                canvas.drawText(line, x + (width - lw) / 2f, y, p)
            }
            if (!attribution.isNullOrBlank()) {
                val ap = theme.smallPaint()
                y += theme.sizeSmall * 1.6f
                val aw = ap.measureText(attribution)
                canvas.drawText(fitLine(attribution, ap, width), x + ((width - aw).coerceAtLeast(0f)) / 2f, y, ap)
            }
            // Hairlines above and below, inset from the measure.
            val stroke = theme.strokePaint(theme.accentPrimary, 0.8f * theme.page.scale)
            canvas.drawLine(inset + w * 0.36f, top + theme.spaceSm, inset + w * 0.64f, top + theme.spaceSm, stroke)
        }
    }

    // ── Lists ─────────────────────────────────────────────────────────────────

    /**
     * A list of `label -> body` pairs, the label set bold and inline. Splits between items.
     *
     * This is the workhorse of both reports: "Where this shows up -> you reply to a hard
     * message within a minute" is the shape of nearly every practical insight either document
     * makes, and setting the label inline rather than on its own line keeps a 14-item list to
     * a page and a half instead of three.
     */
    @Serializable
    @SerialName("definitions")
    data class DefinitionList(
        val items: List<Pair<String, String>>,
        val marker: Boolean = true,
    ) : Block() {

        private fun labelPaint(theme: ReportTheme) = theme.paint(theme.sizeBody, theme.serifBold, theme.ink)

        /**
         * A label wider than 45% of the measure is set on its own line(s), with the body below.
         * Setting it inline left no room on the first line, and a label wider than the column
         * ran straight past the margin.
         */
        private fun stacked(theme: ReportTheme, w: Float, label: String) =
            labelPaint(theme).measureText("$label  ") > w * 0.45f

        private fun itemHeight(theme: ReportTheme, width: Float, item: Pair<String, String>): Float {
            val indent = if (marker) theme.spaceMd else 0f
            val bodyPaint = theme.bodyPaint()
            val w = width - indent
            val body = item.second.trim()
            if (stacked(theme, w, item.first)) {
                val labelLines = wrapText(item.first, labelPaint(theme), w).size.coerceAtLeast(1)
                val bodyLines = if (body.isEmpty()) 0 else wrapText(body, bodyPaint, w).size
                return (labelLines + bodyLines) * theme.leadingBody + theme.spaceSm
            }
            // Label and body are laid out as one flowed run: measure the label, then wrap the
            // body into the remainder of the first line and full width thereafter.
            val labelW = labelPaint(theme).measureText(item.first + "  ")
            if (body.isEmpty()) return theme.leadingBody + theme.spaceSm
            val firstChunk = takeThatFits(body, bodyPaint, w - labelW)
            val rest = body.removePrefix(firstChunk).trim()
            val restLines = if (rest.isEmpty()) 0 else wrapText(rest, bodyPaint, w).size
            return (1 + restLines) * theme.leadingBody + theme.spaceSm
        }

        override fun measure(theme: ReportTheme, width: Float): Float =
            items.sumOf { itemHeight(theme, width, it).toDouble() }.toFloat() + theme.spaceSm

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            var y = top
            val indent = if (marker) theme.spaceMd else 0f
            val lp = labelPaint(theme)
            val bodyPaint = theme.bodyPaint()
            val w = width - indent
            for (item in items) {
                val baseY = y + theme.leadingBody
                if (marker) {
                    drawStarMark(canvas, theme, x + theme.spaceSm * 0.5f, baseY - theme.sizeBody * 0.34f,
                        theme.sizeBody * 0.3f, theme.accentPrimary)
                }
                val body = item.second.trim()
                if (stacked(theme, w, item.first)) {
                    y = drawLines(canvas, wrapText(item.first, lp, w), x + indent, y, lp, theme.leadingBody)
                    if (body.isNotEmpty()) {
                        y = drawLines(canvas, wrapText(body, bodyPaint, w), x + indent, y, bodyPaint, theme.leadingBody)
                    }
                    y += theme.spaceSm
                    continue
                }
                val labelW = lp.measureText(item.first + "  ")
                canvas.drawText(item.first, x + indent, baseY, lp)
                if (body.isEmpty()) { y = baseY + theme.spaceSm; continue }
                val firstChunk = takeThatFits(body, bodyPaint, w - labelW)
                if (firstChunk.isNotEmpty()) {
                    canvas.drawText(firstChunk, x + indent + labelW, baseY, bodyPaint)
                }
                val rest = body.removePrefix(firstChunk).trim()
                y = baseY
                if (rest.isNotEmpty()) {
                    y = drawLines(canvas, wrapText(rest, bodyPaint, w), x + indent, y, bodyPaint, theme.leadingBody)
                }
                y += theme.spaceSm
            }
        }

        override fun split(theme: ReportTheme, width: Float, availableHeight: Float): Pair<Block, Block>? {
            if (items.size < 2) return null
            var used = 0f
            var count = 0
            for (item in items) {
                val h = itemHeight(theme, width, item)
                if (used + h > availableHeight) break
                used += h
                count++
            }
            if (count == 0 || count == items.size) return null
            return DefinitionList(items.take(count), marker) to DefinitionList(items.drop(count), marker)
        }
    }

    /** A tick-box checklist the reader can actually use on paper. Splits between rows. */
    @Serializable
    @SerialName("checklist")
    data class Checklist(val items: List<String>, val title: String? = null) : Block() {

        private fun rowHeight(theme: ReportTheme, width: Float, item: String): Float {
            val w = width - theme.spaceLg
            return wrapText(item, theme.bodyPaint(), w).size * theme.leadingBody + theme.spaceSm
        }

        override fun measure(theme: ReportTheme, width: Float): Float {
            var h = if (title.isNullOrBlank()) 0f else theme.sizeMicro * 1.4f + theme.spaceSm
            h += items.sumOf { rowHeight(theme, width, it).toDouble() }.toFloat()
            return h + theme.spaceSm
        }

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            var y = top
            if (!title.isNullOrBlank()) {
                y += theme.sizeMicro * 1.1f
                canvas.drawText(fitLine(title.uppercase(), theme.eyebrowPaint(), width), x, y, theme.eyebrowPaint())
                y += theme.spaceSm
            }
            val bodyPaint = theme.bodyPaint()
            val markR = theme.sizeBody * 0.36f
            for (item in items) {
                val baseY = y + theme.leadingBody
                drawStarMark(canvas, theme, x + markR, baseY - theme.sizeBody * 0.34f, markR, theme.accentPrimary)
                y = drawLines(
                    canvas, wrapText(item, bodyPaint, width - theme.spaceLg),
                    x + theme.spaceLg, y, bodyPaint, theme.leadingBody,
                )
                y += theme.spaceSm
            }
        }

        override fun split(theme: ReportTheme, width: Float, availableHeight: Float): Pair<Block, Block>? {
            if (items.size < 2) return null
            val titleH = if (title.isNullOrBlank()) 0f else theme.sizeMicro * 1.4f + theme.spaceSm
            var used = titleH
            var count = 0
            for (item in items) {
                val h = rowHeight(theme, width, item)
                if (used + h > availableHeight) break
                used += h; count++
            }
            if (count == 0 || count == items.size) return null
            return Checklist(items.take(count), title) to Checklist(items.drop(count), null)
        }
    }

    // ── Boxed content ─────────────────────────────────────────────────────────

    /**
     * A tinted card. Atomic by default: a bordered box split across a page boundary reads as
     * two different boxes. When one is genuinely taller than a page the engine falls back to
     * splitting its body, which is still better than dropping it.
     */
    @Serializable
    @SerialName("callout")
    data class Callout(
        val title: String,
        val body: String,
        val eyebrow: String? = null,
        val warn: Boolean = false,
    ) : Block() {

        private fun innerWidth(theme: ReportTheme, width: Float) = width - theme.spaceMd * 2f

        override fun measure(theme: ReportTheme, width: Float): Float {
            val w = innerWidth(theme, width)
            var h = theme.spaceMd
            if (!eyebrow.isNullOrBlank()) h += theme.sizeMicro * 1.35f + theme.spaceXs
            h += wrapText(title, theme.subPaint(), w).size * theme.sizeSub * 1.28f
            h += theme.spaceXs
            h += wrapText(body, theme.bodyPaint(), w).size * theme.leadingBody
            return h + theme.spaceMd + theme.spaceMd
        }

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            val accent = if (warn) theme.accentSecondary else theme.accentPrimary
            // No box and no wash: a small gold dot in the margin sets the passage apart.
            val w = innerWidth(theme, width)
            val ix = x + theme.spaceMd
            var y = top + theme.spaceMd
            val markR = theme.sizeBody * 0.38f
            val firstLine = y + (if (!eyebrow.isNullOrBlank()) theme.sizeMicro * 1.05f else theme.sizeSub)
            drawStarMark(canvas, theme, x + markR, firstLine - theme.sizeMicro * 0.4f, markR, accent)
            if (!eyebrow.isNullOrBlank()) {
                y += theme.sizeMicro * 1.05f
                canvas.drawText(fitLine(eyebrow.uppercase(), theme.eyebrowPaint(accent), w), ix, y, theme.eyebrowPaint(accent))
                y += theme.spaceXs
            }
            val tp = theme.subPaint()
            y = drawLines(canvas, wrapText(title, tp, w), ix, y, tp, theme.sizeSub * 1.28f)
            y += theme.spaceXs
            drawLines(canvas, wrapText(body, theme.bodyPaint(), w), ix, y, theme.bodyPaint(), theme.leadingBody)
        }
    }

    /**
     * Two cards side by side — the "try this / avoid this" pairing both reports lean on.
     *
     * Falls back to stacked cards on [ReportPage.Compact], where a 140 pt column would wrap
     * every third word. This is the only place the engine changes structure by page size, and
     * it does so because two columns on a phone-width page is not a smaller version of two
     * columns, it is unreadable.
     */
    @Serializable
    @SerialName("twoUp")
    data class TwoUp(
        val leftTitle: String,
        val leftItems: List<String>,
        val rightTitle: String,
        val rightItems: List<String>,
    ) : Block() {

        private fun stacked(theme: ReportTheme) = theme.page == ReportPage.Compact

        private fun columnHeight(theme: ReportTheme, w: Float, title: String, items: List<String>): Float {
            val inner = w - theme.spaceMd * 2f
            var h = theme.spaceMd + theme.sizeMicro * 1.35f + theme.spaceSm
            for (item in items) {
                h += wrapText(item, theme.bodyPaint(), inner - theme.spaceMd).size * theme.leadingBody + theme.spaceSm
            }
            return h + theme.spaceSm
        }

        override fun measure(theme: ReportTheme, width: Float): Float {
            return if (stacked(theme)) {
                columnHeight(theme, width, leftTitle, leftItems) + theme.spaceSm +
                    columnHeight(theme, width, rightTitle, rightItems) + theme.spaceMd
            } else {
                val colW = (width - theme.spaceMd) / 2f
                maxOf(
                    columnHeight(theme, colW, leftTitle, leftItems),
                    columnHeight(theme, colW, rightTitle, rightItems),
                ) + theme.spaceMd
            }
        }

        private fun drawColumn(
            canvas: Canvas, theme: ReportTheme, x: Float, top: Float, w: Float,
            title: String, items: List<String>, accent: Int, fill: Int, height: Float,
        ) {
            val ix = x + theme.spaceMd
            val inner = w - theme.spaceMd * 2f
            var y = top + theme.spaceMd + theme.sizeMicro * 1.05f
            canvas.drawText(fitLine(title.uppercase(), theme.eyebrowPaint(accent), inner), ix, y, theme.eyebrowPaint(accent))
            y += theme.spaceSm
            val bp = theme.bodyPaint()
            for (item in items) {
                val baseY = y + theme.leadingBody
                drawStarMark(canvas, theme, ix + theme.spaceXs * 0.5f, baseY - theme.sizeBody * 0.34f,
                    theme.sizeBody * 0.3f, accent)
                y = drawLines(canvas, wrapText(item, bp, inner - theme.spaceMd), ix + theme.spaceMd, y, bp, theme.leadingBody)
                y += theme.spaceSm
            }
        }

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            if (stacked(theme)) {
                val lh = columnHeight(theme, width, leftTitle, leftItems)
                drawColumn(canvas, theme, x, top, width, leftTitle, leftItems,
                    theme.accentPrimary, theme.cardFill, lh)
                val rh = columnHeight(theme, width, rightTitle, rightItems)
                drawColumn(canvas, theme, x, top + lh + theme.spaceSm, width, rightTitle, rightItems,
                    theme.accentSecondary, theme.cardFillWarn, rh)
                return
            }
            val colW = (width - theme.spaceMd) / 2f
            val h = measure(theme, width) - theme.spaceMd
            drawColumn(canvas, theme, x, top, colW, leftTitle, leftItems,
                theme.accentPrimary, theme.cardFill, h)
            drawColumn(canvas, theme, x + colW + theme.spaceMd, top, colW, rightTitle, rightItems,
                theme.accentSecondary, theme.cardFillWarn, h)
            // One hairline between the columns; no cards.
            val mid = x + colW + theme.spaceMd / 2f
            canvas.drawLine(mid, top + theme.spaceMd, mid, top + h - theme.spaceSm,
                theme.strokePaint(blend(theme.rule, theme.paper, 0.4f)))
        }
    }

    /**
     * A label/value data table — placements, dates, scores. Splits between rows and repeats
     * its header, because a table continuing overleaf without a header is a wall of numbers.
     */
    @Serializable
    @SerialName("table")
    data class DataTable(
        val header: Pair<String, String>?,
        val rows: List<Pair<String, String>>,
        val monoValue: Boolean = false,
    ) : Block() {

        // Row heights follow their content. The previous version gave every row one line of
        // height and then drew wrapped values below it anyway, so any value longer than the
        // column printed over the rows beneath it (the "dates" page of Your 2027 was the
        // visible case). Both columns now wrap, and a row is as tall as its taller column.

        private fun labelW(width: Float) = width * 0.34f
        private fun valueX(width: Float) = width * 0.37f
        private fun valueW(width: Float) = width - valueX(width)

        private fun labelPaint(theme: ReportTheme) = theme.bodyPaint(theme.subtle)
        private fun valuePaint(theme: ReportTheme) = theme.paint(
            theme.sizeBody,
            if (monoValue) android.graphics.Typeface.MONOSPACE else theme.serif,
            theme.ink,
        )

        private fun headerH(theme: ReportTheme) =
            if (header != null) theme.sizeMicro * 1.4f + theme.spaceSm else 0f

        private fun rowH(theme: ReportTheme, width: Float, row: Pair<String, String>): Float {
            val l = wrapText(row.first, labelPaint(theme), labelW(width)).size.coerceAtLeast(1)
            val v = wrapText(row.second, valuePaint(theme), valueW(width)).size.coerceAtLeast(1)
            return maxOf(l, v) * theme.leadingBody + theme.spaceSm
        }

        override fun measure(theme: ReportTheme, width: Float): Float =
            headerH(theme) + rows.sumOf { rowH(theme, width, it).toDouble() }.toFloat() + theme.spaceSm

        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) {
            var y = top
            val vx = x + valueX(width)
            if (header != null) {
                y += theme.sizeMicro * 1.1f
                canvas.drawText(fitLine(header.first.uppercase(), theme.eyebrowPaint(theme.subtle), labelW(width)), x, y, theme.eyebrowPaint(theme.subtle))
                canvas.drawText(fitLine(header.second.uppercase(), theme.eyebrowPaint(theme.subtle), valueW(width)), vx, y, theme.eyebrowPaint(theme.subtle))
                y += theme.spaceXs
                canvas.drawLine(x, y, x + width, y, theme.strokePaint())
                y = top + headerH(theme)
            }
            val lp = labelPaint(theme)
            val vp = valuePaint(theme)
            val hair = theme.strokePaint(blend(theme.rule, theme.paper, 0.45f))
            for (row in rows) {
                val h = rowH(theme, width, row)
                drawLines(canvas, wrapText(row.first, lp, labelW(width)), x, y, lp, theme.leadingBody)
                drawLines(canvas, wrapText(row.second, vp, valueW(width)), vx, y, vp, theme.leadingBody)
                y += h
                canvas.drawLine(x, y - theme.spaceSm * 0.4f, x + width, y - theme.spaceSm * 0.4f, hair)
            }
        }

        override fun split(theme: ReportTheme, width: Float, availableHeight: Float): Pair<Block, Block>? {
            if (rows.size < 3) return null
            var used = headerH(theme)
            var fits = 0
            for (row in rows) {
                val h = rowH(theme, width, row)
                if (used + h > availableHeight) break
                used += h
                fits++
            }
            if (fits < 2 || rows.size - fits < 2) return null
            return DataTable(header, rows.take(fits), monoValue) to
                DataTable(header, rows.drop(fits), monoValue)
        }
    }

    /**
     * Starts a new page only when less than [minRemainingFraction] of the page is left.
     *
     * Chapters used to force a hard page break each, so a 120-word chapter left two thirds of
     * its page empty and a 13-page report looked unfinished. A soft break keeps a new chapter
     * from starting at the foot of a page, and otherwise lets it follow on with generous air.
     */
    @Serializable
    @SerialName("softPageBreak")
    data class SoftPageBreak(val minRemainingFraction: Float = 0.42f) : Block() {
        override fun measure(theme: ReportTheme, width: Float) = 0f
        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) = Unit
    }

    /**
     * An escape hatch for bespoke drawing — chart wheels, timelines, score arcs — that still
     * participates in pagination because it declares its height up front.
     */
    class Custom(
        private val height: Float,
        private val render: (Canvas, ReportTheme, Float, Float, Float) -> Unit,
    ) : Block() {
        override fun measure(theme: ReportTheme, width: Float) = height * theme.page.scale
        override fun draw(canvas: Canvas, theme: ReportTheme, x: Float, top: Float, width: Float) =
            render(canvas, theme, x, top, width)
    }
}

/** Longest whole-word prefix of [text] that fits [room]. */
private fun takeThatFits(text: String, paint: Paint, room: Float): String {
    if (room <= 0f) return ""
    val words = text.split(Regex("\\s+"))
    val sb = StringBuilder()
    for (w in words) {
        val candidate = if (sb.isEmpty()) w else "$sb $w"
        if (paint.measureText(candidate) > room) break
        sb.clear(); sb.append(candidate)
    }
    return sb.toString()
}

/**
 * One laid-out page: the blocks that landed on it and where each one goes.
 *
 * The flow pass produces these, and only then does anything touch a Canvas. Splitting layout
 * from rendering is what makes the page count knowable before the PDF is opened — which is
 * how the QA check can assert "no section was dropped" without rasterising anything.
 */
data class LaidOutPage(
    val index: Int,
    val placements: List<Placement>,
) {
    data class Placement(val block: Block, val x: Float, val y: Float, val width: Float, val height: Float)
}

/**
 * Flow [blocks] into pages.
 *
 * The loop is small and the invariant is the point: every iteration either places a block,
 * splits it and places the first half, or starts a new page. There is no branch that discards
 * one, and [guardAgainstStall] turns the one pathological case — an atomic block taller than
 * a whole page that also refuses to split — into a block drawn oversized on its own page
 * rather than an infinite loop or a silent drop.
 */
fun flowBlocks(theme: ReportTheme, blocks: List<Block>): List<LaidOutPage> {
    val page = theme.page
    val pages = mutableListOf<LaidOutPage>()
    var current = mutableListOf<LaidOutPage.Placement>()
    var y = page.contentTop
    val x = page.margin
    val width = page.contentWidth

    fun closePage() {
        pages.add(LaidOutPage(pages.size + 1, current.toList()))
        current = mutableListOf()
        y = page.contentTop
    }

    val queue = ArrayDeque(blocks)
    var guardAgainstStall = 0

    // Plates wait here until the next real block is placed, then land on that block's page.
    val pendingPlates = mutableListOf<Block.Plate>()
    fun place(block: Block, px: Float, py: Float, pw: Float, ph: Float) {
        for (plate in pendingPlates) current.add(LaidOutPage.Placement(plate, px, py, pw, 0f))
        pendingPlates.clear()
        current.add(LaidOutPage.Placement(block, px, py, pw, ph))
    }

    while (queue.isNotEmpty()) {
        val block = queue.removeFirst()

        if (block is Block.Plate) {
            pendingPlates.add(block)
            continue
        }

        if (block is Block.PageBreak) {
            if (current.isNotEmpty()) closePage()
            continue
        }

        if (block is Block.SoftPageBreak) {
            val left = page.contentBottom - y
            if (current.isNotEmpty() && left < page.contentHeight * block.minRemainingFraction) {
                closePage()
            } else if (current.isNotEmpty()) {
                y += theme.spaceXl
            }
            continue
        }

        // Space at the very top of a page is a leftover from the previous one; drop it so
        // pages start on a consistent line rather than drifting down by a variable gap.
        if (block is Block.Space && current.isEmpty()) continue

        val h = block.measure(theme, width)
        val remaining = page.contentBottom - y

        if (h <= remaining) {
            // A keep-with-next block that would be last on the page moves with its follower.
            if (block.keepWithNext && queue.isNotEmpty()) {
                val next = queue.first()
                val nextH = next.measure(theme, width)
                val minNext = minOf(nextH, theme.leadingBody * 2f)
                if (h + minNext > remaining && current.isNotEmpty()) {
                    closePage()
                    queue.addFirst(block)
                    continue
                }
            }
            place(block, x, y, width, h)
            y += h
            guardAgainstStall = 0
            continue
        }

        // Does not fit. Try to split at a legal interior boundary.
        val usable = remaining - theme.spaceSm
        if (usable > theme.leadingBody * 2f) {
            val parts = block.split(theme, width, usable)
            if (parts != null) {
                val (head, tail) = parts
                val headH = head.measure(theme, width)
                place(head, x, y, width, headH)
                closePage()
                queue.addFirst(tail)
                guardAgainstStall = 0
                continue
            }
        }

        if (current.isEmpty()) {
            // Taller than an entire empty page and unsplittable. Place it anyway — an
            // oversized card is a cosmetic fault; dropping it is a content fault, and the
            // instruction for these documents is explicit that content wins.
            place(block, x, y, width, h)
            closePage()
            guardAgainstStall = 0
            continue
        }

        closePage()
        queue.addFirst(block)
        if (++guardAgainstStall > 4) {
            // Defensive: cannot happen given the branch above, but a layout engine that can
            // hang is worse than one that occasionally sets a block badly.
            val forced = queue.removeFirst()
            place(forced, x, page.contentTop, width, forced.measure(theme, width))
            closePage()
            guardAgainstStall = 0
        }
    }

    // A trailing plate with nothing after it still has to be accounted for by verifyLayout.
    for (plate in pendingPlates) current.add(LaidOutPage.Placement(plate, x, y, width, 0f))
    pendingPlates.clear()
    if (current.isNotEmpty()) closePage()
    return pages
}
