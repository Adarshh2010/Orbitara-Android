package com.orbitara.astrology.utils.report

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.util.Log
import com.orbitara.astrology.utils.PosterStock
import java.io.File
import java.io.FileOutputStream

/**
 * Renders any [ReportDocument] to a PDF.
 *
 * One renderer serves both paid products. The two previous renderers were ~1,700 lines each
 * and shared nothing but their bugs: each had its own page loop, its own truncation
 * thresholds, its own header and footer drawing, and its own silent `break` when content ran
 * past the fold. Page composition is not per-product work — the *content* is — so it lives
 * here once, and each product ships a builder that returns a document.
 */
object ReportPdfRenderer {

    private const val TAG = "ReportPdfRenderer"

    data class Output(val file: File, val pageCount: Int, val validation: ReportValidator.Result)

    sealed class Result {
        data class Success(val output: Output) : Result()
        /**
         * Generation failed. Carries [retryable] because the calling layer must never respond
         * to a failure by asking the user to buy the report again (§80): entitlement is
         * already spent and the correct recovery is a retry against the same purchase.
         */
        data class Failure(val reason: String, val retryable: Boolean = true) : Result()
    }

    /**
     * Lay out, verify, and write [doc].
     *
     * Validation runs *before* the file is created, so a document that fails its checks never
     * becomes a PDF a user could open. Layout is verified again afterwards against the block
     * count, which is the check that would have caught the old renderers' dropped content.
     */
    fun render(
        context: Context,
        doc: ReportDocument,
        stock: PosterStock,
        page: ReportPage = ReportPage.A4,
        minSections: Int,
        availableData: Set<String>,
    ): Result {
        val theme = ReportTheme(stock, page, romance = doc.kind == ReportDocument.Kind.COMPATIBILITY)

        val validation = ReportValidator.validate(doc, minSections, availableData)
        if (!validation.ok) {
            Log.e(TAG, "Refusing to render, validation blockers:\n${validation.summary()}")
            return Result.Failure("Report failed integrity checks: ${validation.blockers.first().message}")
        }

        val pages = try {
            flowBlocks(theme, doc.toBlocks())
        } catch (t: Throwable) {
            Log.e(TAG, "Layout failed", t)
            return Result.Failure("Layout failed: ${t.message ?: t::class.java.simpleName}")
        }

        val layoutCheck = ReportValidator.verifyLayout(doc, pages)
        if (!layoutCheck.ok) {
            Log.e(TAG, "Layout verification failed:\n${layoutCheck.summary()}")
            return Result.Failure("Layout verification failed: ${layoutCheck.blockers.first().message}")
        }

        val pdf = PdfDocument()
        return try {
            // Cover is page 1 and is composed, not flowed: it is the one page whose layout is
            // a fixed composition rather than a consequence of its content length.
            writeCoverPage(pdf, doc, theme)

            for (laid in pages) {
                val pageNumber = laid.index + 1 // cover occupies 1
                val info = PdfDocument.PageInfo.Builder(
                    page.widthPt.toInt(), page.heightPt.toInt(), pageNumber,
                ).create()
                val pdfPage = pdf.startPage(info)
                drawBodyPage(pdfPage.canvas, theme, doc, laid, pageNumber, pages.size + 2)
                pdf.finishPage(pdfPage)
            }

            writeColophonPage(pdf, doc, theme, pages.size + 2)

            // cacheDir/prints: the folder res/xml/file_paths.xml exposes to the FileProvider
            // (as the natal chart print does). The old cacheDir/reports was covered by no
            // declared path, so sharing a report PDF failed before the share sheet could open.
            val dir = File(context.cacheDir, "prints").apply { mkdirs() }
            val file = File(dir, doc.fileTitle)
            FileOutputStream(file).use { pdf.writeTo(it) }

            Result.Success(Output(file, pages.size + 2, validation))
        } catch (t: Throwable) {
            Log.e(TAG, "PDF write failed", t)
            Result.Failure("Could not write the PDF: ${t.message ?: t::class.java.simpleName}")
        } finally {
            pdf.close()
        }
    }

    /**
     * Appends [doc] (cover, body pages and colophon) to an existing [pdf], numbering pages from
     * [firstPageNumber]. Used by the natal chart download, where the poster is page 1 and the
     * reading follows. Returns the number of pages written, or null when the document failed
     * its checks (nothing is appended in that case).
     */
    fun appendTo(
        pdf: PdfDocument,
        doc: ReportDocument,
        stock: PosterStock,
        page: ReportPage,
        firstPageNumber: Int,
        minSections: Int,
        availableData: Set<String>,
    ): Int? {
        val theme = ReportTheme(stock, page, romance = doc.kind == ReportDocument.Kind.COMPATIBILITY)
        val validation = ReportValidator.validate(doc, minSections, availableData)
        if (!validation.ok) {
            Log.e(TAG, "Refusing to append, validation blockers:\n${validation.summary()}")
            return null
        }
        val pages = runCatching { flowBlocks(theme, doc.toBlocks()) }.getOrElse {
            Log.e(TAG, "Layout failed", it); return null
        }
        if (!ReportValidator.verifyLayout(doc, pages).ok) return null
        val total = pages.size + 2
        fun start(n: Int) = pdf.startPage(
            PdfDocument.PageInfo.Builder(page.widthPt.toInt(), page.heightPt.toInt(), n).create(),
        )
        val cover = start(firstPageNumber)
        drawCover(cover.canvas, doc, theme)
        pdf.finishPage(cover)
        for (laid in pages) {
            val n = laid.index + 1
            val pg = start(firstPageNumber + laid.index)
            drawBodyPage(pg.canvas, theme, doc, laid, n, total)
            pdf.finishPage(pg)
        }
        val colophon = start(firstPageNumber + total - 1)
        drawColophon(colophon.canvas, doc, theme, total, total)
        pdf.finishPage(colophon)
        return total
    }

    /** A single page bitmap, for the in-app preview. Page 1 is the cover. */
    fun renderPreview(
        doc: ReportDocument,
        stock: PosterStock,
        page: ReportPage,
        widthPx: Int,
        pageNumber: Int,
    ): Bitmap {
        val theme = ReportTheme(stock, page, romance = doc.kind == ReportDocument.Kind.COMPATIBILITY)
        val heightPx = (widthPx * (page.heightPt / page.widthPt)).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(theme.paper)
        val scale = widthPx / page.widthPt
        canvas.scale(scale, scale)

        if (pageNumber <= 1) {
            drawCover(canvas, doc, theme)
            return bmp
        }
        val pages = flowBlocks(theme, doc.toBlocks())
        val laid = pages.getOrNull(pageNumber - 2)
        if (laid != null) {
            drawBodyPage(canvas, theme, doc, laid, pageNumber, pages.size + 2)
        } else if (pageNumber == pages.size + 2) {
            drawColophon(canvas, doc, theme, pageNumber, pages.size + 2)
        } else {
            ReportArt.drawPaper(canvas, theme)
        }
        return bmp
    }

    /** Total pages including cover and colophon, without writing a file. */
    fun pageCount(doc: ReportDocument, stock: PosterStock, page: ReportPage): Int =
        flowBlocks(ReportTheme(stock, page, romance = doc.kind == ReportDocument.Kind.COMPATIBILITY), doc.toBlocks()).size + 2

    // ── Page furniture ────────────────────────────────────────────────────────

    /**
     * One flowed page, identical for the PDF and the preview bitmap: paper, running header,
     * engraving plates (first, so they sit behind the text), content, folio.
     */
    private fun drawBodyPage(
        canvas: Canvas,
        theme: ReportTheme,
        doc: ReportDocument,
        laid: LaidOutPage,
        pageNumber: Int,
        total: Int,
    ) {
        ReportArt.drawPaper(canvas, theme)
        for (p in laid.placements) {
            if (p.block is Block.Plate) p.block.draw(canvas, theme, p.x, p.y, p.width)
        }
        drawRunningHeader(canvas, theme, doc)
        for (p in laid.placements) {
            if (p.block !is Block.Plate) p.block.draw(canvas, theme, p.x, p.y, p.width)
        }
        drawFolio(canvas, theme, pageNumber, total)
    }

    private fun writeCoverPage(pdf: PdfDocument, doc: ReportDocument, theme: ReportTheme) {
        val info = PdfDocument.PageInfo.Builder(
            theme.page.widthPt.toInt(), theme.page.heightPt.toInt(), 1,
        ).create()
        val p = pdf.startPage(info)
        drawCover(p.canvas, doc, theme)
        pdf.finishPage(p)
    }

    /**
     * The cover, composed as a printed title page: everything centred on the measure, the
     * reader's engraving as the hero, and the facts set small and quiet beneath it.
     *
     * Laid out from both ends — the title block from the top, the subject, facts, wordmark and
     * frame note from the bottom — and the plate is fitted into whatever is left between them,
     * so a long title or a Compact page shrinks the plate rather than colliding with it.
     */
    private fun drawCover(canvas: Canvas, doc: ReportDocument, theme: ReportTheme) {
        val page = theme.page
        val w = page.widthPt
        val h = page.heightPt
        val cx = w / 2f
        val measure = page.contentWidth
        val cover = doc.cover

        ReportArt.drawPaper(canvas, theme)
        drawFrame(canvas, theme)

        // ── Top: eyebrow, title, subtitle ──
        var y = h * 0.105f
        val eyebrowP = theme.eyebrowPaint().apply { textAlign = Paint.Align.CENTER }
        canvas.drawText(fitLine(cover.eyebrow.uppercase(), eyebrowP, measure), cx, y, eyebrowP)
        y += theme.spaceMd
        val coverRule = theme.strokePaint(theme.accentPrimary, 0.8f * page.scale)
        if (theme.romance) {
            val gap = theme.spaceSm * 1.2f
            canvas.drawLine(cx - w * 0.06f, y, cx - gap, y, coverRule)
            canvas.drawLine(cx + gap, y, cx + w * 0.06f, y, coverRule)
            drawHeart(canvas, cx, y, theme.spaceSm * 1.3f, theme.fillPaint(theme.accentPrimary))
        } else {
            canvas.drawLine(cx - w * 0.04f, y, cx + w * 0.04f, y, coverRule)
        }
        y += theme.spaceSm

        val titleP = theme.displayPaint(theme.sizeDisplay, theme.ink, Paint.Align.CENTER)
        val titleLead = theme.sizeDisplay * 1.08f
        for (line in wrapText(cover.title, titleP, measure * 0.92f)) {
            y += titleLead
            canvas.drawText(line, cx, y, titleP)
        }

        if (cover.subtitle.isNotBlank()) {
            y += theme.spaceSm
            val subP = theme.paint(theme.sizeLead, theme.serifItalic, theme.subtle, align = Paint.Align.CENTER)
            for (line in wrapText(cover.subtitle, subP, measure * 0.78f)) {
                y += theme.sizeLead * 1.45f
                canvas.drawText(line, cx, y, subP)
            }
        }
        val heroTop = y + theme.spaceLg

        // ── Bottom, upward: frame note, wordmark, stats, subject ──
        val noteP = theme.paint(theme.sizeMicro, theme.sans, theme.subtle, align = Paint.Align.CENTER)
        val noteLead = theme.sizeMicro * 1.45f
        val noteLines = wrapText(doc.frameNote, noteP, measure * 0.80f)
        val noteBottom = h - page.margin * 0.95f
        var ny = noteBottom - noteLines.size * noteLead
        val noteTop = ny
        for (line in noteLines) {
            ny += noteLead
            canvas.drawText(line, cx, ny, noteP)
        }

        val markBase = noteTop - theme.spaceMd
        drawMark(canvas, theme, cx, markBase, centred = true)

        var bottom = markBase - theme.sizeMicro - theme.spaceLg
        val stats = cover.stats.filter { it.first.isNotBlank() || it.second.isNotBlank() }.take(5)
        if (stats.isNotEmpty()) {
            val statsH = theme.sizeMicro * 1.2f + theme.spaceXs + theme.sizeSub * 1.15f
            drawCoverStats(canvas, theme, stats, bottom - statsH, statsH)
            bottom -= statsH + theme.spaceLg
        }

        val dateP = theme.paint(theme.sizeSmall, theme.sans, theme.subtle, letterSpacingEm = 0.04f, align = Paint.Align.CENTER)
        if (cover.dateLine.isNotBlank()) {
            canvas.drawText(fitLine(cover.dateLine, dateP, measure * 0.9f), cx, bottom, dateP)
            bottom -= theme.sizeSmall + theme.spaceSm
        }
        val nameP = theme.displayPaint(theme.sizeTitle, theme.ink, Paint.Align.CENTER)
        val nameLines = wrapText(cover.subjectLine, nameP, measure * 0.9f)
        val nameLead = theme.sizeTitle * 1.12f
        var nameBase = bottom - (nameLines.size - 1) * nameLead
        val nameTop = nameBase - theme.sizeTitle
        for (line in nameLines) {
            canvas.drawText(line, cx, nameBase, nameP)
            nameBase += nameLead
        }

        // ── Hero plate(s), fitted into the space between ──
        // drawCoverPlates skips the plate when there is not enough room, so a long title and a
        // long name can never be joined by an engraving drawn over both.
        val heroBottom = nameTop - theme.spaceLg
        drawCoverPlates(canvas, theme, cover.plates, heroTop, heroBottom)
    }

    /** Fit one centred plate, or a facing pair, into [top]..[bottom]. */
    private fun drawCoverPlates(canvas: Canvas, theme: ReportTheme, keys: List<String>, top: Float, bottom: Float) {
        val page = theme.page
        val room = bottom - top
        if (room < page.heightPt * 0.08f) return
        val plates = keys.filter { ReportArt.hasPlate(it) }.take(2)
        if (plates.isEmpty()) return
        val alpha = if (theme.onLight) 0.42f else 0.22f
        val w = page.widthPt

        if (plates.size == 1) {
            val aspect = ReportArt.plateAspect(plates[0], theme.stock) ?: return
            var pw = w * 0.70f
            if (pw * aspect > room) pw = room / aspect
            val ph = pw * aspect
            ReportArt.drawPlate(canvas, plates[0], theme.stock, (w - pw) / 2f, top + (room - ph) / 2f, pw, alpha)
            return
        }

        val a0 = ReportArt.plateAspect(plates[0], theme.stock)
        val a1 = ReportArt.plateAspect(plates[1], theme.stock)
        if (a0 == null || a1 == null) {
            // One of the pair is missing: a lone plate reads better than a lopsided pair.
            val k = if (a0 != null) plates[0] else if (a1 != null) plates[1] else return
            drawCoverPlates(canvas, theme, listOf(k), top, bottom)
            return
        }
        val gap = w * 0.03f
        var pw = (page.widthPt - page.margin * 1.2f - gap) / 2f
        val tallest = maxOf(a0, a1)
        if (pw * tallest > room) pw = room / tallest
        val left = (w - (pw * 2f + gap)) / 2f
        val h0 = pw * a0
        val h1 = pw * a1
        // Bottom-aligned on a shared baseline, the right-hand plate mirrored so the two face.
        val base = top + (room + maxOf(h0, h1)) / 2f
        ReportArt.drawPlate(canvas, plates[0], theme.stock, left, base - h0, pw, alpha)
        ReportArt.drawPlate(canvas, plates[1], theme.stock, left + pw + gap, base - h1, pw, alpha, mirror = true)
    }

    /** Label over value, in equal columns separated by hairlines. */
    private fun drawCoverStats(
        canvas: Canvas,
        theme: ReportTheme,
        stats: List<Pair<String, String>>,
        top: Float,
        height: Float,
    ) {
        val page = theme.page
        val total = page.contentWidth * (if (stats.size <= 2) 0.6f else 0.9f)
        val left = (page.widthPt - total) / 2f
        val col = total / stats.size
        val labelP = theme.paint(theme.sizeMicro, theme.sans, theme.subtle, letterSpacingEm = 0.2f, align = Paint.Align.CENTER)
        val valueSize = if (page == ReportPage.Compact) theme.sizeSub * 0.92f else theme.sizeSub
        val valueP = theme.displayPaint(valueSize, theme.ink, Paint.Align.CENTER)
        val hair = theme.strokePaint(theme.rule, 0.6f * page.scale)
        for ((i, stat) in stats.withIndex()) {
            val cx = left + col * i + col / 2f
            val labelBase = top + theme.sizeMicro
            canvas.drawText(fitText(stat.first.uppercase(), labelP, col - theme.spaceSm), cx, labelBase, labelP)
            canvas.drawText(
                fitText(stat.second, valueP, col - theme.spaceSm),
                cx, labelBase + theme.spaceXs + valueSize * 1.05f, valueP,
            )
            if (i > 0) {
                val lx = left + col * i
                canvas.drawLine(lx, top - theme.spaceXs, lx, top + height, hair)
            }
        }
    }

    /** Trim [text] with an ellipsis until it fits [room]; cover facts are one line each. */
    private fun fitText(text: String, paint: Paint, room: Float): String {
        if (paint.measureText(text) <= room) return text
        var t = text
        while (t.length > 1 && paint.measureText("$t…") > room) t = t.dropLast(1)
        return "${t.trimEnd()}…"
    }

    /** A single hairline frame inset from the trim, as on a printed title page. */
    private fun drawFrame(canvas: Canvas, theme: ReportTheme) {
        val page = theme.page
        val inset = page.margin * 0.42f
        canvas.drawRect(
            inset, inset, page.widthPt - inset, page.heightPt - inset,
            theme.strokePaint(blend(theme.accentPrimary, theme.paper, 0.45f), 0.6f * page.scale),
        )
    }

    private fun drawRunningHeader(canvas: Canvas, theme: ReportTheme, doc: ReportDocument) {
        val page = theme.page
        val y = page.margin * 0.72f
        val p = theme.paint(theme.sizeMicro, theme.sans, blend(theme.subtle, theme.paper, 0.3f), letterSpacingEm = 0.1f)
        // Two labels on one line: each gets under half the measure, so they can never meet.
        val half = page.contentWidth / 2f - theme.spaceMd
        canvas.drawText(fitLine(doc.cover.eyebrow.uppercase(), p, half), page.margin, y, p)
        val right = fitLine(doc.cover.subjectLine, p, half)
        val rw = p.measureText(right)
        canvas.drawText(right, page.widthPt - page.margin - rw, y, p)
        canvas.drawLine(
            page.margin, y + theme.spaceXs, page.widthPt - page.margin, y + theme.spaceXs,
            theme.strokePaint(blend(theme.rule, theme.paper, 0.4f)),
        )
    }

    private fun drawFolio(canvas: Canvas, theme: ReportTheme, current: Int, total: Int) {
        val page = theme.page
        val p = theme.paint(theme.sizeMicro, theme.sans, theme.subtle)
        val label = "$current / $total"
        val lw = p.measureText(label)
        val baseY = page.heightPt - page.margin * 0.55f
        canvas.drawText(label, (page.widthPt - lw) / 2f, baseY, p)
        if (theme.romance) {
            // A small heart either side of the folio.
            val r = theme.sizeMicro * 0.75f
            val heartY = baseY - theme.sizeMicro * 0.36f
            val fill = theme.fillPaint(blend(theme.accentPrimary, theme.paper, 0.25f))
            drawHeart(canvas, (page.widthPt - lw) / 2f - theme.spaceSm - r / 2f, heartY, r, fill)
            drawHeart(canvas, (page.widthPt + lw) / 2f + theme.spaceSm + r / 2f, heartY, r, fill)
        }
    }

    /**
     * Closing page: what was computed, what was assumed, and the interpretive disclaimer.
     *
     * This page is the honest counterpart to a document that spends 25 pages being specific.
     * A reader who wants to know whether their birth time was used, or why no Moon aspects
     * appear, can find out — which is what makes the specificity elsewhere credible.
     */
    private fun writeColophonPage(pdf: PdfDocument, doc: ReportDocument, theme: ReportTheme, number: Int) {
        val page = theme.page
        val info = PdfDocument.PageInfo.Builder(page.widthPt.toInt(), page.heightPt.toInt(), number).create()
        val p = pdf.startPage(info)
        drawColophon(p.canvas, doc, theme, number, number)
        pdf.finishPage(p)
    }

    private fun drawColophon(canvas: Canvas, doc: ReportDocument, theme: ReportTheme, number: Int, total: Int) {
        val page = theme.page
        ReportArt.drawPaper(canvas, theme)
        drawFrame(canvas, theme)
        drawRunningHeader(canvas, theme, doc)

        val x = page.margin
        var y = page.contentTop + theme.spaceXl

        canvas.drawText("HOW THIS WAS MADE", x, y, theme.eyebrowPaint())
        y += theme.spaceLg

        val bodyP = theme.bodyPaint()
        for (line in doc.provenance) {
            val lines = wrapText(line, bodyP, page.contentWidth)
            y = drawLines(canvas, lines, x, y, bodyP, theme.leadingBody)
            y += theme.spaceSm
        }

        y += theme.spaceMd
        canvas.drawLine(x, y, x + page.contentWidth, y, theme.strokePaint())
        y += theme.spaceMd

        val disclaimer =
            "This reading is offered for reflection and self-understanding. It is not medical, " +
                "psychological, legal, or financial advice, and it does not predict certainties about " +
                "health, employment, relationships, or any other life outcome. Where it describes a " +
                "tendency, it describes a tendency — what you do with it is yours."
        val dp = theme.paint(theme.sizeSmall, theme.serifItalic, theme.subtle)
        y = drawLines(canvas, wrapText(disclaimer, dp, page.contentWidth), x, y, dp, theme.sizeSmall * 1.5f)

        // A last faint plate in the space that remains, never over the text or the mark.
        val markY = page.heightPt - page.margin * 1.6f
        val plateKey = if (ReportArt.plateAspect("lyra", theme.stock) != null) "lyra" else "orion"
        val aspect = ReportArt.plateAspect(plateKey, theme.stock)
        if (aspect != null) {
            val top = y + theme.spaceXl
            val room = markY - theme.sizeMicro - theme.spaceLg - top
            var pw = page.contentWidth * 0.46f
            if (pw * aspect > room) pw = room / aspect
            if (pw > page.contentWidth * 0.18f) {
                val ph = pw * aspect
                ReportArt.drawPlate(
                    canvas, plateKey, theme.stock, (page.widthPt - pw) / 2f, top + (room - ph) / 2f, pw,
                    if (theme.onLight) 0.20f else 0.12f,
                )
            }
        }

        drawMark(canvas, theme, x + page.contentWidth, markY)
        drawFolio(canvas, theme, number, total)
    }

    // ── Ornament ──────────────────────────────────────────────────────────────

    /** The ORBITARA wordmark: right-aligned to [x], or centred on it when [centred]. */
    private fun drawMark(canvas: Canvas, theme: ReportTheme, x: Float, y: Float, centred: Boolean = false) {
        val p = theme.paint(theme.sizeMicro * 1.1f, theme.display, theme.accentPrimary, letterSpacingEm = 0.42f)
        val label = "ORBITARA"
        val lw = p.measureText(label)
        canvas.drawText(label, if (centred) x - lw / 2f else x - lw, y, p)
    }

    /**
     * Filename per §63, sanitised for every filesystem the file may touch.
     *
     * Reserved Windows device names are excluded too: a report for someone named Con or Prn
     * would otherwise produce a file that cannot be saved on a Windows machine, which is
     * exactly the kind of defect that only shows up in the hands of the one user it affects.
     */
    fun fileName(kind: ReportDocument.Kind, primary: String, secondary: String? = null): String {
        fun clean(s: String): String {
            val base = s.trim()
                .replace(Regex("[^A-Za-z0-9 _-]"), "")
                .replace(Regex("\\s+"), "_")
                .trim('_')
                .take(28)
            val reserved = setOf(
                "CON", "PRN", "AUX", "NUL",
                "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
                "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9",
            )
            return when {
                base.isBlank() -> "Report"
                base.uppercase() in reserved -> "${base}_"
                else -> base
            }
        }
        return when (kind) {
            ReportDocument.Kind.COMPATIBILITY ->
                "Orbitara_Compatibility_${clean(primary)}_${clean(secondary ?: "Partner")}.pdf"
            ReportDocument.Kind.YEAR_AHEAD ->
                "Orbitara_Your_2027_${clean(primary)}.pdf"
            ReportDocument.Kind.NATAL ->
                "Orbitara_Birth_Chart_${clean(primary)}.pdf"
        }
    }

    /** True when the platform can write PDF metadata; kept for callers that branch on it. */
    val supportsAttributes: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}
