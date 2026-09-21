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
        val theme = ReportTheme(stock, page)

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
                val canvas = pdfPage.canvas
                canvas.drawColor(theme.paper)
                drawRunningHeader(canvas, theme, doc)
                for (p in laid.placements) {
                    p.block.draw(canvas, theme, p.x, p.y, p.width)
                }
                drawFolio(canvas, theme, pageNumber, pages.size + 1)
                pdf.finishPage(pdfPage)
            }

            writeColophonPage(pdf, doc, theme, pages.size + 2)

            val dir = File(context.cacheDir, "reports").apply { mkdirs() }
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

    /** A single page bitmap, for the in-app preview. Page 1 is the cover. */
    fun renderPreview(
        doc: ReportDocument,
        stock: PosterStock,
        page: ReportPage,
        widthPx: Int,
        pageNumber: Int,
    ): Bitmap {
        val theme = ReportTheme(stock, page)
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
            drawRunningHeader(canvas, theme, doc)
            for (p in laid.placements) p.block.draw(canvas, theme, p.x, p.y, p.width)
            drawFolio(canvas, theme, pageNumber, pages.size + 2)
        } else if (pageNumber == pages.size + 2) {
            drawColophon(canvas, doc, theme, pageNumber, pages.size + 2)
        }
        return bmp
    }

    /** Total pages including cover and colophon, without writing a file. */
    fun pageCount(doc: ReportDocument, stock: PosterStock, page: ReportPage): Int =
        flowBlocks(ReportTheme(stock, page), doc.toBlocks()).size + 2

    // ── Page furniture ────────────────────────────────────────────────────────

    private fun writeCoverPage(pdf: PdfDocument, doc: ReportDocument, theme: ReportTheme) {
        val info = PdfDocument.PageInfo.Builder(
            theme.page.widthPt.toInt(), theme.page.heightPt.toInt(), 1,
        ).create()
        val p = pdf.startPage(info)
        p.canvas.drawColor(theme.paper)
        drawCover(p.canvas, doc, theme)
        pdf.finishPage(p)
    }

    private fun drawCover(canvas: Canvas, doc: ReportDocument, theme: ReportTheme) {
        val page = theme.page
        val w = page.widthPt
        val h = page.heightPt
        val x = page.margin

        if (!theme.onLight) drawStarfield(canvas, theme)

        // Rule at the optical top, eyebrow beneath it.
        var y = h * 0.16f
        canvas.drawLine(x, y, x + w * 0.14f, y, theme.strokePaint(theme.accentPrimary, 1.6f * page.scale))
        y += theme.spaceMd + theme.sizeMicro
        canvas.drawText(doc.cover.eyebrow.uppercase(), x, y, theme.eyebrowPaint())

        // Title.
        y += theme.spaceXl
        val titlePaint = theme.paint(theme.sizeDisplay, theme.serif, theme.ink)
        val titleLines = wrapText(doc.cover.title, titlePaint, page.contentWidth)
        y = drawLines(canvas, titleLines, x, y, titlePaint, theme.sizeDisplay * 1.16f)

        // Subtitle.
        y += theme.spaceSm
        val subPaint = theme.paint(theme.sizeSub, theme.serifItalic, theme.subtle)
        y = drawLines(canvas, wrapText(doc.cover.subtitle, subPaint, page.contentWidth * 0.86f), x, y, subPaint, theme.sizeSub * 1.4f)

        // Subject block, set low so the cover reads as titled rather than centred.
        y = h * 0.72f
        canvas.drawLine(x, y, x + page.contentWidth, y, theme.strokePaint())
        y += theme.spaceMd + theme.sizeLead
        canvas.drawText(doc.cover.subjectLine, x, y, theme.paint(theme.sizeLead, theme.serifBold, theme.ink))
        y += theme.spaceSm + theme.sizeSmall
        canvas.drawText(doc.cover.dateLine, x, y, theme.smallPaint())

        // Frame note. Stating the zodiac system on the cover is a correctness requirement,
        // not a disclaimer: a sidereal reading presented without its frame silently
        // contradicts every tropical almanac the reader may check it against.
        val noteP = theme.paint(theme.sizeMicro, theme.sans, theme.subtle)
        val noteLines = wrapText(doc.frameNote, noteP, page.contentWidth * 0.82f)
        var ny = h - page.margin - noteLines.size * theme.sizeMicro * 1.45f
        ny = drawLines(canvas, noteLines, x, ny, noteP, theme.sizeMicro * 1.45f)

        drawMark(canvas, theme, x + page.contentWidth, h * 0.16f)
    }

    private fun drawRunningHeader(canvas: Canvas, theme: ReportTheme, doc: ReportDocument) {
        val page = theme.page
        val y = page.margin * 0.72f
        val p = theme.paint(theme.sizeMicro, theme.sans, blend(theme.subtle, theme.paper, 0.3f), letterSpacingEm = 0.1f)
        canvas.drawText(doc.cover.eyebrow.uppercase(), page.margin, y, p)
        val right = doc.cover.subjectLine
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
        canvas.drawText(label, (page.widthPt - lw) / 2f, page.heightPt - page.margin * 0.55f, p)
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
        canvas.drawColor(theme.paper)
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

        drawMark(canvas, theme, x + page.contentWidth, page.heightPt - page.margin * 1.6f)
        drawFolio(canvas, theme, number, total)
    }

    // ── Ornament ──────────────────────────────────────────────────────────────

    private fun drawMark(canvas: Canvas, theme: ReportTheme, rightX: Float, y: Float) {
        val p = theme.paint(theme.sizeMicro, theme.sansBold, theme.accentPrimary, letterSpacingEm = 0.26f)
        val label = "ORBITARA"
        canvas.drawText(label, rightX - p.measureText(label), y, p)
    }

    /**
     * Faint deterministic starfield for the dark stock.
     *
     * Seeded rather than random so the same report renders identically every time it is
     * generated — a keepsake that quietly rearranges its own stars between two downloads of
     * the "same" document is unsettling in a way that is hard to name and easy to notice.
     */
    private fun drawStarfield(canvas: Canvas, theme: ReportTheme) {
        val rnd = java.util.Random(20270802L)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        repeat(120) {
            val sx = rnd.nextFloat() * theme.page.widthPt
            val sy = rnd.nextFloat() * theme.page.heightPt
            val r = (0.4f + rnd.nextFloat() * 1.1f) * theme.page.scale
            paint.color = blend(theme.ink, theme.paper, 0.55f + rnd.nextFloat() * 0.35f)
            canvas.drawCircle(sx, sy, r, paint)
        }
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
        }
    }

    /** True when the platform can write PDF metadata; kept for callers that branch on it. */
    val supportsAttributes: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
}
