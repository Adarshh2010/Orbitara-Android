package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.orbitara.astrology.data.CompatibilityPoetry
import com.orbitara.astrology.data.CompatibilityReportData
import java.io.File
import java.io.FileOutputStream

/**
 * Multi-page compatibility report PDF, gallery-grade.
 *
 * Follows the same architecture as [ChartPrintRenderer]: vector output through
 * [PdfDocument], fractional coordinates for scale independence, [PosterStock] for
 * Ivory/Midnight, and the Orbitara mark lockup at the close.
 *
 * Four pages:
 *  1. Title — names, score, aspect, connected orbs
 *  2. The Bond — four facets with arcs and deep-dive prose
 *  3. Synastry Highlights — element story, AI insight, hold/watch
 *  4. Closing — blessing, methodology, wordmark
 */
object CompatibilityPrintRenderer {

    private val Display = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val DisplayBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    private val DisplayItalic = Typeface.create(Typeface.SERIF, Typeface.ITALIC)

    /** The rose accent used on the love/compatibility surfaces, matching EnergyLove. */
    private val ROSE = Color.parseColor("#E84393")
    private val ROSE_SOFT = Color.parseColor("#C0365F")

    /**
     * The facet colours match the Compose ring: love pink, gold, blue, green.
     * These are the same values as `facetColours` in CompatibilityMatcher, expressed
     * as Android graphics colours for the Canvas API.
     */
    private val FACET_COLOURS = intArrayOf(
        ROSE,
        Color.parseColor("#C6A76A"),  // StardustGold
        Color.parseColor("#5B8DEF"),  // AccentBlue
        Color.parseColor("#34C759"),  // SuccessGreen
    )

    // Page size: Letter portrait in points (8.5 x 11 inches).
    private const val PAGE_W = 612
    private const val PAGE_H = 792

    // ── Public API ───────────────────────────────────────────────────────────

    /**
     * Small on-screen proof of any report page (1..4), for the paywall preview carousel.
     */
    fun renderPreview(data: CompatibilityReportData, stock: PosterStock, widthPx: Int, pageNumber: Int = 1): Bitmap {
        val w = widthPx.coerceIn(240, 1400)
        val h = (w * PAGE_H.toFloat() / PAGE_W).toInt()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        when (pageNumber.coerceIn(1, 4)) {
            1 -> drawPage1(canvas, data, stock, w.toFloat(), h.toFloat())
            2 -> drawPage2(canvas, data, stock, w.toFloat(), h.toFloat())
            3 -> drawPage3(canvas, data, stock, w.toFloat(), h.toFloat())
            4 -> drawPage4(canvas, data, stock, w.toFloat(), h.toFloat())
        }
        return bitmap
    }

    /**
     * Writes the four-page PDF and returns the cache file, or null on failure.
     */
    fun exportPdf(context: Context, data: CompatibilityReportData, stock: PosterStock): File? {
        val document = PdfDocument()
        return try {
            for (pageNum in 1..4) {
                val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create()
                val page = document.startPage(info)
                val w = PAGE_W.toFloat()
                val h = PAGE_H.toFloat()
                when (pageNum) {
                    1 -> drawPage1(page.canvas, data, stock, w, h)
                    2 -> drawPage2(page.canvas, data, stock, w, h)
                    3 -> drawPage3(page.canvas, data, stock, w, h)
                    4 -> drawPage4(page.canvas, data, stock, w, h)
                }
                document.finishPage(page)
            }
            val dir = File(context.cacheDir, "prints").apply { mkdirs() }
            val slug = data.partnerName.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(20)
                .ifBlank { "report" }
            val file = File(dir, "orbitara-compatibility-$slug.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            file
        } catch (e: Exception) {
            android.util.Log.e("CompatPrintRenderer", "PDF export failed", e)
            null
        } finally {
            document.close()
        }
    }

    fun downloadFileName(data: CompatibilityReportData): String {
        val slug = data.partnerName.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(20)
            .ifBlank { "report" }
        return "orbitara-compatibility-$slug.pdf"
    }

    fun downloadPdf(context: Context, data: CompatibilityReportData, stock: PosterStock): SaveResult {
        val file = exportPdf(context, data, stock)
            ?: return SaveResult.Failed("The report couldn't be rendered. Please try again.")
        return DownloadSaver.saveToDownloads(
            context = context,
            source = file,
            displayName = downloadFileName(data),
        )
    }

    // ── Page 1: Title ────────────────────────────────────────────────────────

    private fun drawPage1(canvas: Canvas, data: CompatibilityReportData, stock: PosterStock, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 77L)
        drawFrame(canvas, stock, w, h)

        // Orbitara lockup top-left
        drawOrbitaraMark(canvas, w * 0.10f, h * 0.055f, h * 0.018f, stock.accent)
        val wordmark = Paint().apply {
            color = stock.accent
            textSize = h * 0.012f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.42f
            isAntiAlias = true
        }
        canvas.drawText("ORBITARA", w * 0.10f + h * 0.024f, h * 0.060f, wordmark)

        // "COMPATIBILITY" eyebrow top-right
        val eyebrow = Paint().apply {
            color = stock.accent
            textSize = h * 0.010f
            textAlign = Paint.Align.RIGHT
            typeface = DisplayBold
            letterSpacing = 0.42f
            isAntiAlias = true
        }
        canvas.drawText("COMPATIBILITY", w * 0.90f, h * 0.060f, eyebrow)

        // ── Connected orbs (decorative) ──
        val orbY = h * 0.22f
        val orbRadius = h * 0.045f
        val orbGap = w * 0.18f
        val orbPaint = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.002f
            isAntiAlias = true
        }
        val orbFill = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            style = Paint.Style.FILL
            alpha = 60
            isAntiAlias = true
        }
        // Left orb
        canvas.drawCircle(w / 2f - orbGap / 2f, orbY, orbRadius, orbPaint)
        canvas.drawCircle(w / 2f - orbGap / 2f, orbY, orbRadius * 0.6f, orbFill)
        // Right orb
        canvas.drawCircle(w / 2f + orbGap / 2f, orbY, orbRadius, orbPaint)
        canvas.drawCircle(w / 2f + orbGap / 2f, orbY, orbRadius * 0.6f, orbFill)
        // Connection line
        val linePaint = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.001f
            alpha = 100
            isAntiAlias = true
        }
        canvas.drawLine(
            w / 2f - orbGap / 2f + orbRadius, orbY,
            w / 2f + orbGap / 2f - orbRadius, orbY,
            linePaint
        )
        // Centre heart node
        val heartPaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawCircle(w / 2f, orbY, h * 0.008f, heartPaint)

        // ── Names ──
        val namePaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.036f
            textAlign = Paint.Align.CENTER
            typeface = Display
            isAntiAlias = true
        }
        val fullNames = "${data.userName}  &  ${data.partnerName}"
        while (namePaint.measureText(fullNames) > w * 0.80f && namePaint.textSize > h * 0.018f) {
            namePaint.textSize -= h * 0.001f
        }
        canvas.drawText(fullNames, w / 2f, h * 0.35f, namePaint)

        // Signs
        val signPaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.014f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.30f
            isAntiAlias = true
        }
        canvas.drawText(
            "${data.userSign.uppercase()}  ✦  ${data.partnerSign.uppercase()}",
            w / 2f, h * 0.385f, signPaint
        )

        // Hairline
        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0008f
            alpha = 150
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.06f, h * 0.42f, w / 2f + w * 0.06f, h * 0.42f, rule)

        // ── Score ring ──
        val ringCy = h * 0.56f
        val ringRadius = h * 0.10f
        val ringStroke = h * 0.008f
        data.reading.facets.forEachIndexed { index, facet ->
            val inset = index * (ringStroke + h * 0.004f)
            val r = ringRadius - inset
            if (r <= ringStroke) return@forEachIndexed
            val colour = FACET_COLOURS[index % FACET_COLOURS.size]
            // Background arc
            val bgArc = Paint().apply {
                color = colour
                alpha = 33
                style = Paint.Style.STROKE
                strokeWidth = ringStroke
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            val rect = RectF(w / 2f - r, ringCy - r, w / 2f + r, ringCy + r)
            canvas.drawArc(rect, 135f, 270f, false, bgArc)
            // Score arc
            val fraction = ((facet.score - 50) / 48f).coerceIn(0f, 1f)
            val fgArc = Paint().apply {
                color = colour
                style = Paint.Style.STROKE
                strokeWidth = ringStroke
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            canvas.drawArc(rect, 135f, 270f * fraction, false, fgArc)
        }

        // Score number in the middle
        val scorePaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.050f
            textAlign = Paint.Align.CENTER
            typeface = Display
            isAntiAlias = true
        }
        canvas.drawText("${data.reading.overall}%", w / 2f, ringCy + h * 0.018f, scorePaint)

        // Verdict
        val verdictPaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            textSize = h * 0.010f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.40f
            isAntiAlias = true
        }
        canvas.drawText(data.reading.verdict.uppercase(), w / 2f, ringCy + h * 0.045f, verdictPaint)

        // ── Aspect ──
        val aspectLabel = Paint().apply {
            color = stock.accent
            textSize = h * 0.011f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.35f
            isAntiAlias = true
        }
        canvas.drawText(data.reading.aspect.uppercase(), w / 2f, h * 0.74f, aspectLabel)

        val aspectNote = Paint().apply {
            color = stock.subtle
            textSize = h * 0.013f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        drawWrappedText(canvas, data.reading.aspectNote, w / 2f, h * 0.77f, w * 0.72f, aspectNote)

        // Title line
        val titlePaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.018f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        canvas.drawText(data.titleLine, w / 2f, h * 0.88f, titlePaint)

        // Birth dates
        val datePaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.010f
            textAlign = Paint.Align.CENTER
            typeface = Display
            letterSpacing = 0.10f
            isAntiAlias = true
        }
        val dates = listOf(data.userBirthDate, data.partnerBirthDate)
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")
        if (dates.isNotBlank()) {
            canvas.drawText(dates, w / 2f, h * 0.92f, datePaint)
        }

        // Page number
        drawPageNumber(canvas, 1, 4, stock, w, h)
    }

    // ── Page 2: The Bond ─────────────────────────────────────────────────────

    private fun drawPage2(canvas: Canvas, data: CompatibilityReportData, stock: PosterStock, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 88L)
        drawFrame(canvas, stock, w, h)

        // Section heading
        val heading = Paint().apply {
            color = stock.accent
            textSize = h * 0.013f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.42f
            isAntiAlias = true
        }
        canvas.drawText("THE BOND, MEASURED", w / 2f, h * 0.075f, heading)

        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 120
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.04f, h * 0.095f, w / 2f + w * 0.04f, h * 0.095f, rule)

        // Four facets
        val facetLabels = listOf("Passion", "Trust", "Communication", "Longevity")
        val facetHeadings = CompatibilityPoetry.allFacets.map { it.heading }
        val startY = h * 0.14f
        val facetHeight = h * 0.195f

        data.reading.facets.forEachIndexed { index, facet ->
            val y = startY + index * facetHeight
            val colour = FACET_COLOURS[index % FACET_COLOURS.size]

            // Mini arc gauge
            val arcRadius = h * 0.022f
            val arcStroke = h * 0.004f
            val arcCx = w * 0.12f
            val arcCy = y + h * 0.020f

            val bgArc = Paint().apply {
                color = colour
                alpha = 40
                style = Paint.Style.STROKE
                strokeWidth = arcStroke
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            val arcRect = RectF(arcCx - arcRadius, arcCy - arcRadius, arcCx + arcRadius, arcCy + arcRadius)
            canvas.drawArc(arcRect, 0f, 360f, false, bgArc)

            val fraction = facet.score.toFloat() / 100f
            val fgArc = Paint().apply {
                color = colour
                style = Paint.Style.STROKE
                strokeWidth = arcStroke
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            canvas.drawArc(arcRect, -90f, 360f * fraction, false, fgArc)

            // Score inside arc
            val arcScore = Paint().apply {
                color = colour
                textSize = h * 0.012f
                textAlign = Paint.Align.CENTER
                typeface = DisplayBold
                isAntiAlias = true
            }
            canvas.drawText("${facet.score}", arcCx, arcCy + h * 0.004f, arcScore)

            // Facet heading
            val fHeading = Paint().apply {
                color = stock.ink
                textSize = h * 0.014f
                textAlign = Paint.Align.LEFT
                typeface = DisplayBold
                isAntiAlias = true
            }
            canvas.drawText(
                facetHeadings.getOrElse(index) { facetLabels[index] },
                w * 0.20f, y + h * 0.008f, fHeading
            )

            // Score percentage to the right
            val pctPaint = Paint().apply {
                color = colour
                textSize = h * 0.012f
                textAlign = Paint.Align.RIGHT
                typeface = DisplayBold
                isAntiAlias = true
            }
            canvas.drawText("${facet.score}%", w * 0.88f, y + h * 0.008f, pctPaint)

            // Engine note
            val notePaint = Paint().apply {
                color = stock.subtle
                textSize = h * 0.011f
                textAlign = Paint.Align.LEFT
                typeface = DisplayItalic
                isAntiAlias = true
            }
            canvas.drawText(facet.note, w * 0.20f, y + h * 0.032f, notePaint)

            // Deep-dive prose
            val prose = Paint().apply {
                color = stock.ink
                textSize = h * 0.012f
                textAlign = Paint.Align.LEFT
                typeface = Display
                isAntiAlias = true
            }
            drawWrappedText(
                canvas,
                data.facetProse.getOrElse(index) { "" },
                w * 0.12f, y + h * 0.060f, w * 0.76f, prose,
                lineSpacing = h * 0.018f
            )

            // Separator between facets
            if (index < data.reading.facets.lastIndex) {
                val sepPaint = Paint().apply {
                    color = stock.accent
                    alpha = 60
                    strokeWidth = h * 0.0004f
                    isAntiAlias = true
                }
                canvas.drawLine(w * 0.12f, y + facetHeight - h * 0.015f, w * 0.88f, y + facetHeight - h * 0.015f, sepPaint)
            }
        }

        drawPageNumber(canvas, 2, 4, stock, w, h)
    }

    // ── Page 3: Highlights & Insight ─────────────────────────────────────────

    private fun drawPage3(canvas: Canvas, data: CompatibilityReportData, stock: PosterStock, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 99L)
        drawFrame(canvas, stock, w, h)

        val heading = Paint().apply {
            color = stock.accent
            textSize = h * 0.013f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.42f
            isAntiAlias = true
        }
        canvas.drawText("THE DEEPER STORY", w / 2f, h * 0.075f, heading)

        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 120
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.04f, h * 0.095f, w / 2f + w * 0.04f, h * 0.095f, rule)

        var cursorY = h * 0.14f

        // ── Aspect narrative ──
        val sectionLabel = Paint().apply {
            color = stock.accent
            textSize = h * 0.010f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.30f
            isAntiAlias = true
        }
        canvas.drawText("THE ${data.reading.aspect.uppercase()}", w * 0.12f, cursorY, sectionLabel)
        cursorY += h * 0.025f

        val bodyPaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.012f
            textAlign = Paint.Align.LEFT
            typeface = Display
            isAntiAlias = true
        }
        cursorY = drawWrappedText(canvas, data.aspectNarrative, w * 0.12f, cursorY, w * 0.76f, bodyPaint, lineSpacing = h * 0.018f)
        cursorY += h * 0.025f

        // ── Element story ──
        canvas.drawText("ELEMENTAL BALANCE", w * 0.12f, cursorY, sectionLabel)
        cursorY += h * 0.025f
        cursorY = drawWrappedText(canvas, data.elementStory, w * 0.12f, cursorY, w * 0.76f, bodyPaint, lineSpacing = h * 0.018f)
        cursorY += h * 0.025f

        // ── AI Insight ──
        if (data.aiInsight.isNotBlank() && data.aiInsight != data.aspectNarrative) {
            canvas.drawText("YOUR READING", w * 0.12f, cursorY, sectionLabel)
            cursorY += h * 0.025f
            val insightPaint = Paint().apply {
                color = stock.ink
                textSize = h * 0.012f
                textAlign = Paint.Align.LEFT
                typeface = DisplayItalic
                isAntiAlias = true
            }
            cursorY = drawWrappedText(canvas, data.aiInsight, w * 0.12f, cursorY, w * 0.76f, insightPaint, lineSpacing = h * 0.018f)
            cursorY += h * 0.025f
        }

        // ── Hold / Watch boxes ──
        val boxTop = cursorY.coerceAtMost(h * 0.72f)
        val boxWidth = w * 0.37f
        val boxHeight = h * 0.16f
        val boxRadius = h * 0.010f

        // "What to hold onto" box
        val boxPaint = Paint().apply {
            color = stock.accent
            alpha = 25
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val boxBorder = Paint().apply {
            color = stock.accent
            alpha = 80
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0006f
            isAntiAlias = true
        }
        val holdRect = RectF(w * 0.08f, boxTop, w * 0.08f + boxWidth, boxTop + boxHeight)
        canvas.drawRoundRect(holdRect, boxRadius, boxRadius, boxPaint)
        canvas.drawRoundRect(holdRect, boxRadius, boxRadius, boxBorder)

        val boxLabel = Paint().apply {
            color = stock.accent
            textSize = h * 0.009f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.25f
            isAntiAlias = true
        }
        canvas.drawText("WHAT TO HOLD ONTO", w * 0.10f, boxTop + h * 0.020f, boxLabel)
        val boxBody = Paint().apply {
            color = stock.ink
            textSize = h * 0.010f
            textAlign = Paint.Align.LEFT
            typeface = Display
            isAntiAlias = true
        }
        drawWrappedText(canvas, data.holdOnto, w * 0.10f, boxTop + h * 0.040f, boxWidth - w * 0.04f, boxBody, lineSpacing = h * 0.015f)

        // "What to watch for" box
        val watchRect = RectF(w * 0.08f + boxWidth + w * 0.04f, boxTop, w * 0.92f, boxTop + boxHeight)
        canvas.drawRoundRect(watchRect, boxRadius, boxRadius, boxPaint)
        canvas.drawRoundRect(watchRect, boxRadius, boxRadius, boxBorder)
        canvas.drawText("WHAT TO WATCH FOR", w * 0.08f + boxWidth + w * 0.06f, boxTop + h * 0.020f, boxLabel)
        drawWrappedText(canvas, data.watchFor, w * 0.08f + boxWidth + w * 0.06f, boxTop + h * 0.040f, boxWidth - w * 0.04f, boxBody, lineSpacing = h * 0.015f)

        drawPageNumber(canvas, 3, 4, stock, w, h)
    }

    // ── Page 4: Closing ──────────────────────────────────────────────────────

    private fun drawPage4(canvas: Canvas, data: CompatibilityReportData, stock: PosterStock, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 111L)
        drawFrame(canvas, stock, w, h)

        // Decorative orb cluster
        val orbY = h * 0.22f
        val orbPaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            alpha = 35
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawCircle(w / 2f, orbY, h * 0.06f, orbPaint)
        orbPaint.alpha = 20
        canvas.drawCircle(w / 2f, orbY, h * 0.10f, orbPaint)
        orbPaint.alpha = 10
        canvas.drawCircle(w / 2f, orbY, h * 0.14f, orbPaint)
        val orbRing = Paint().apply {
            color = stock.accent
            alpha = 60
            style = Paint.Style.STROKE
            strokeWidth = h * 0.001f
            isAntiAlias = true
        }
        canvas.drawCircle(w / 2f, orbY, h * 0.06f, orbRing)

        // Closing blessing
        val blessingPaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.014f
            textAlign = Paint.Align.CENTER
            typeface = Display
            isAntiAlias = true
        }
        drawWrappedText(canvas, data.closingBlessing, w / 2f, h * 0.42f, w * 0.68f, blessingPaint, lineSpacing = h * 0.022f, centered = true)

        // Hairline
        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 120
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.05f, h * 0.68f, w / 2f + w * 0.05f, h * 0.68f, rule)

        // Methodology
        val methPaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.009f
            textAlign = Paint.Align.CENTER
            typeface = Display
            letterSpacing = 0.05f
            isAntiAlias = true
        }
        drawWrappedText(canvas, data.methodology, w / 2f, h * 0.72f, w * 0.72f, methPaint, lineSpacing = h * 0.014f, centered = true)

        // ── Orbitara lockup ──
        val lockupWord = Paint().apply {
            color = stock.accent
            textSize = h * 0.0125f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.52f
            isAntiAlias = true
        }
        val wordmarkWidth = lockupWord.measureText("ORBITARA") - lockupWord.textSize * lockupWord.letterSpacing
        val markDiam = h * 0.021f
        val markGap = h * 0.009f
        val lockupWidth = markDiam + markGap + wordmarkWidth
        val lockupLeft = w / 2f - lockupWidth / 2f
        val baselineY = h * 0.90f

        drawOrbitaraMark(canvas, lockupLeft + markDiam / 2f, baselineY - lockupWord.textSize * 0.35f, markDiam, stock.accent)
        canvas.drawText("ORBITARA", lockupLeft + markDiam + markGap, baselineY, lockupWord)

        // "orbitara.app" below
        val urlPaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.009f
            textAlign = Paint.Align.CENTER
            typeface = Display
            letterSpacing = 0.20f
            alpha = 180
            isAntiAlias = true
        }
        canvas.drawText("orbitara.app", w / 2f, h * 0.935f, urlPaint)

        drawPageNumber(canvas, 4, 4, stock, w, h)
    }

    // ── Shared Utilities ─────────────────────────────────────────────────────

    /**
     * Wraps [text] within [maxWidth], drawing each line at [lineSpacing] intervals.
     * Returns the Y position after the last line drawn.
     */
    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        paint: Paint,
        lineSpacing: Float = paint.textSize * 1.5f,
        centered: Boolean = false,
    ): Float {
        val words = text.split(' ')
        var currentLine = StringBuilder()
        var y = startY

        for (word in words) {
            val test = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(test) > maxWidth && currentLine.isNotEmpty()) {
                val line = currentLine.toString()
                if (centered) {
                    canvas.drawText(line, x, y, paint)
                } else {
                    canvas.drawText(line, x, y, paint)
                }
                currentLine = StringBuilder(word)
                y += lineSpacing
            } else {
                currentLine = StringBuilder(test)
            }
        }
        if (currentLine.isNotEmpty()) {
            canvas.drawText(currentLine.toString(), x, y, paint)
            y += lineSpacing
        }
        return y
    }

    private fun drawPageNumber(canvas: Canvas, current: Int, total: Int, stock: PosterStock, w: Float, h: Float) {
        val paint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.009f
            textAlign = Paint.Align.CENTER
            typeface = Display
            alpha = 150
            isAntiAlias = true
        }
        canvas.drawText("$current / $total", w / 2f, h * 0.97f, paint)
    }

    private fun drawFrame(canvas: Canvas, stock: PosterStock, w: Float, h: Float) {
        val inset = w * 0.055f
        val paint = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0007f
            alpha = 100
            isAntiAlias = true
        }
        canvas.drawRect(inset, inset, w - inset, h - inset, paint)
    }

    private fun drawStarfield(canvas: Canvas, w: Float, h: Float, seed: Long) {
        val rng = java.util.Random(seed)
        val paint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
        }
        repeat(140) {
            paint.alpha = 20 + rng.nextInt(90)
            canvas.drawCircle(
                rng.nextFloat() * w,
                rng.nextFloat() * h,
                h * 0.0005f + rng.nextFloat() * h * 0.0009f,
                paint,
            )
        }
    }

    /**
     * The Orbitara mark — identical proportions to [ChartPrintRenderer]'s.
     */
    private fun drawOrbitaraMark(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        diameter: Float,
        markColor: Int,
    ) {
        val outerRadius = diameter * 0.44f
        val innerRadius = diameter * 0.2681f

        val ring = Paint().apply {
            color = markColor
            style = Paint.Style.STROKE
            strokeWidth = diameter * 0.044f
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
        }
        val node = Paint().apply {
            color = markColor
            style = Paint.Style.FILL
            isAntiAlias = true
        }

        fun onCircle(degrees: Double, radius: Float): Pair<Float, Float> {
            val rad = Math.toRadians(degrees)
            return Pair(
                centerX + (radius * kotlin.math.cos(rad)).toFloat(),
                centerY - (radius * kotlin.math.sin(rad)).toFloat(),
            )
        }

        canvas.drawCircle(centerX, centerY, outerRadius, ring)
        canvas.drawCircle(centerX, centerY, innerRadius, ring)

        val (x1, y1) = onCircle(135.0, innerRadius)
        val (x2, y2) = onCircle(-45.0, innerRadius)
        canvas.drawLine(x1, y1, x2, y2, ring)

        val nodeRadius = diameter * 0.055f
        val axisNodeRadius = nodeRadius * 0.935f
        canvas.drawCircle(x1, y1, axisNodeRadius, node)
        canvas.drawCircle(x2, y2, axisNodeRadius, node)
        canvas.drawCircle(centerX, centerY, diameter * 0.026f, node)

        val (ox1, oy1) = onCircle(45.0, outerRadius)
        val (ox2, oy2) = onCircle(225.0, outerRadius)
        canvas.drawCircle(ox1, oy1, nodeRadius, node)
        canvas.drawCircle(ox2, oy2, nodeRadius, node)
    }
}
