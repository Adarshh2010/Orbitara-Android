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
     * Supports US Letter, Print (12x18"), Gallery (18x24"), and A2 sizes scale-independently.
     */
    fun exportPdf(
        context: Context,
        data: CompatibilityReportData,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): File? {
        val document = PdfDocument()
        return try {
            val pageW = size.widthPt
            val pageH = size.heightPt
            for (pageNum in 1..4) {
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                val page = document.startPage(info)
                val w = pageW.toFloat()
                val h = pageH.toFloat()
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
            val file = File(dir, "orbitara-compatibility-$slug-${size.name.lowercase()}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            file
        } catch (e: Exception) {
            android.util.Log.e("CompatPrintRenderer", "PDF export failed", e)
            null
        } finally {
            document.close()
        }
    }

    fun downloadFileName(data: CompatibilityReportData, size: PosterSize = PosterSize.Small): String {
        val slug = data.partnerName.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(20)
            .ifBlank { "report" }
        return "orbitara-compatibility-$slug-${size.name.lowercase()}.pdf"
    }

    fun downloadPdf(
        context: Context,
        data: CompatibilityReportData,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small,
    ): SaveResult {
        val file = exportPdf(context, data, stock, size)
            ?: return SaveResult.Failed("The report couldn't be rendered. Please try again.")
        return DownloadSaver.saveToDownloads(
            context = context,
            source = file,
            displayName = downloadFileName(data, size),
        )
    }

    // ── Page 1: Title & Sacred Union Mandala ────────────────────────────────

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

        // "SYNASTRY REPORT" eyebrow top-right
        val eyebrow = Paint().apply {
            color = stock.accent
            textSize = h * 0.0095f
            textAlign = Paint.Align.RIGHT
            typeface = DisplayBold
            letterSpacing = 0.42f
            isAntiAlias = true
        }
        canvas.drawText("RELATIONSHIP BOND REPORT", w * 0.90f, h * 0.060f, eyebrow)

        // ── Vesica Piscis Sacred Union Mandala ──
        val orbY = h * 0.205f
        val sphereR = h * 0.056f
        val orbGap = w * 0.11f
        val leftCx = w / 2f - orbGap / 2f
        val rightCx = w / 2f + orbGap / 2f

        val ringStroke = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0014f
            alpha = 180
            isAntiAlias = true
        }
        val haloFill = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            style = Paint.Style.FILL
            alpha = 45
            isAntiAlias = true
        }

        // Left sphere (Seeker) & Right sphere (Partner) with Celestial Halo
        canvas.drawCircle(leftCx, orbY, sphereR, ringStroke)
        canvas.drawCircle(leftCx, orbY, sphereR * 0.72f, haloFill)
        canvas.drawCircle(rightCx, orbY, sphereR, ringStroke)
        canvas.drawCircle(rightCx, orbY, sphereR * 0.72f, haloFill)

        // Inner delicate halo rings
        val innerHaloStroke = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0006f
            alpha = 110
            isAntiAlias = true
        }
        canvas.drawCircle(leftCx, orbY, sphereR * 0.86f, innerHaloStroke)
        canvas.drawCircle(rightCx, orbY, sphereR * 0.86f, innerHaloStroke)

        // Monogram Initial Letters (Personalized & Gallery-Grade)
        val userInitial = data.userName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "✦"
        val partnerInitial = data.partnerName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "✦"
        val initialPaint = Paint().apply {
            color = stock.ink
            textSize = sphereR * 0.76f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        val initialYOffset = sphereR * 0.27f
        canvas.drawText(userInitial, leftCx, orbY + initialYOffset, initialPaint)
        canvas.drawText(partnerInitial, rightCx, orbY + initialYOffset, initialPaint)

        // Sun sign monikers below each orb
        val signPillPaint = Paint().apply {
            color = stock.accent
            textSize = h * 0.0090f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.28f
            isAntiAlias = true
        }
        canvas.drawText(data.userSign.uppercase(), leftCx, orbY + sphereR * 1.34f, signPillPaint)
        canvas.drawText(data.partnerSign.uppercase(), rightCx, orbY + sphereR * 1.34f, signPillPaint)

        // Overlapping Vesica Piscis Lens
        val lensPath = Path().apply {
            addCircle(leftCx, orbY, sphereR, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(lensPath)
        val lensFill = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            style = Paint.Style.FILL
            alpha = 75
            isAntiAlias = true
        }
        canvas.drawCircle(rightCx, orbY, sphereR, lensFill)
        canvas.restore()

        // Astronomical 30-degree tick marks on the spheres
        val tickPaint = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0008f
            alpha = 140
            isAntiAlias = true
        }
        for (i in 0 until 12) {
            val rad = Math.toRadians((i * 30.0))
            val cosR = kotlin.math.cos(rad).toFloat()
            val sinR = kotlin.math.sin(rad).toFloat()
            canvas.drawLine(
                leftCx + cosR * sphereR * 0.92f, orbY + sinR * sphereR * 0.92f,
                leftCx + cosR * sphereR * 1.06f, orbY + sinR * sphereR * 1.06f,
                tickPaint
            )
            canvas.drawLine(
                rightCx + cosR * sphereR * 0.92f, orbY + sinR * sphereR * 0.92f,
                rightCx + cosR * sphereR * 1.06f, orbY + sinR * sphereR * 1.06f,
                tickPaint
            )
        }

        // Central vertical harmonic chord of the Vesica Piscis
        val chordPaint = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0012f
            alpha = 200
            isAntiAlias = true
        }
        val lensHalfH = sphereR * 0.85f
        canvas.drawLine(w / 2f, orbY - lensHalfH, w / 2f, orbY + lensHalfH, chordPaint)

        // Center sacred diamond node & sparkling star
        val diamondR = h * 0.007f
        val diamond = Path().apply {
            moveTo(w / 2f, orbY - diamondR)
            lineTo(w / 2f + diamondR * 0.75f, orbY)
            lineTo(w / 2f, orbY + diamondR)
            lineTo(w / 2f - diamondR * 0.75f, orbY)
            close()
        }
        val nodePaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawPath(diamond, nodePaint)
        val centerStarPaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) Color.WHITE else stock.paper
            textSize = h * 0.0075f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText("✦", w / 2f, orbY + h * 0.0026f, centerStarPaint)

        // ── Names ──
        val namePaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.034f
            textAlign = Paint.Align.CENTER
            typeface = Display
            letterSpacing = 0.04f
            isAntiAlias = true
        }
        val fullNames = "${data.userName}  &  ${data.partnerName}"
        while (namePaint.measureText(fullNames) > w * 0.80f && namePaint.textSize > h * 0.018f) {
            namePaint.textSize -= h * 0.001f
        }
        canvas.drawText(fullNames, w / 2f, h * 0.335f, namePaint)

        // Signs
        val signPaint = Paint().apply {
            color = stock.accent
            textSize = h * 0.0125f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.35f
            isAntiAlias = true
        }
        canvas.drawText(
            "${data.userSign.uppercase()}   ✦   ${data.partnerSign.uppercase()}",
            w / 2f, h * 0.370f, signPaint
        )

        // Ornamental gold divider with center diamond
        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 140
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.12f, h * 0.400f, w / 2f - w * 0.015f, h * 0.400f, rule)
        canvas.drawLine(w / 2f + w * 0.015f, h * 0.400f, w / 2f + w * 0.12f, h * 0.400f, rule)
        val centerRosette = Paint().apply {
            color = stock.accent
            textSize = h * 0.008f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText("✦", w / 2f, h * 0.403f, centerRosette)

        // ── Precision Astrolabe Resonance Dial (Score Rings) ──
        val ringCy = h * 0.545f
        val ringRadius = h * 0.098f
        val ringStrokeVal = h * 0.0075f

        // Outer astronomical dial ring with 12 zodiac ticks
        val outerDialPaint = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0005f
            alpha = 90
            isAntiAlias = true
        }
        val dialR = ringRadius + h * 0.016f
        canvas.drawCircle(w / 2f, ringCy, dialR, outerDialPaint)
        for (i in 0 until 12) {
            val rad = Math.toRadians(i * 30.0)
            val cosR = kotlin.math.cos(rad).toFloat()
            val sinR = kotlin.math.sin(rad).toFloat()
            canvas.drawLine(
                w / 2f + cosR * (dialR - h * 0.004f), ringCy + sinR * (dialR - h * 0.004f),
                w / 2f + cosR * (dialR + h * 0.004f), ringCy + sinR * (dialR + h * 0.004f),
                outerDialPaint
            )
        }

        // Concentric facet arcs
        data.reading.facets.forEachIndexed { index, facet ->
            val inset = index * (ringStrokeVal + h * 0.0035f)
            val r = ringRadius - inset
            if (r <= ringStrokeVal) return@forEachIndexed
            val colour = FACET_COLOURS[index % FACET_COLOURS.size]

            val bgArc = Paint().apply {
                color = colour
                alpha = 35
                style = Paint.Style.STROKE
                strokeWidth = ringStrokeVal
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            val rect = RectF(w / 2f - r, ringCy - r, w / 2f + r, ringCy + r)
            canvas.drawArc(rect, 135f, 270f, false, bgArc)

            val fraction = ((facet.score - 50) / 48f).coerceIn(0f, 1f)
            val fgArc = Paint().apply {
                color = colour
                style = Paint.Style.STROKE
                strokeWidth = ringStrokeVal
                strokeCap = Paint.Cap.ROUND
                isAntiAlias = true
            }
            canvas.drawArc(rect, 135f, 270f * fraction, false, fgArc)
        }

        // Score number in center with distinct modern numeral font and rose/accent % symbol
        val ModernNum = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        val scoreNumber = data.reading.overall.toString()
        val numPaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.052f
            textAlign = Paint.Align.CENTER
            typeface = ModernNum
            letterSpacing = -0.02f
            isAntiAlias = true
        }
        val pctPaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            textSize = h * 0.022f
            textAlign = Paint.Align.LEFT
            typeface = ModernNum
            isAntiAlias = true
        }
        val numW = numPaint.measureText(scoreNumber)
        val pctW = pctPaint.measureText("%")
        val combinedCenter = w / 2f - pctW / 2f
        canvas.drawText(scoreNumber, combinedCenter, ringCy + h * 0.018f, numPaint)
        canvas.drawText("%", combinedCenter + numW / 2f + 4f, ringCy + h * 0.006f, pctPaint)

        // Cute romantic resonance line (sweet, heartfelt cosmic connection)
        val cuteLine = when {
            data.reading.overall >= 88 -> "Two souls written in the same celestial rhythm."
            data.reading.overall >= 78 -> "A gravitational pull that feels effortlessly like home."
            data.reading.overall >= 68 -> "A sparkling connection of warmth, devotion, and shared magic."
            data.reading.overall >= 58 -> "Different cosmic rhythms weaving one beautiful, sweet story."
            else -> "Two unique worlds meeting with deep curiosity and soul resonance."
        }
        val cutePaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) stock.accent else ROSE_SOFT
            textSize = h * 0.0135f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        canvas.drawText(cuteLine, w / 2f, ringCy + h * 0.054f, cutePaint)

        // ── Aspect & Resonance Badge ──
        val aspectY = h * 0.720f
        val aspectPillW = w * 0.52f
        val aspectPillH = h * 0.034f
        val aspectRect = RectF(w / 2f - aspectPillW / 2f, aspectY, w / 2f + aspectPillW / 2f, aspectY + aspectPillH)
        val pillBg = Paint().apply {
            color = stock.accent
            style = Paint.Style.FILL
            alpha = 24
            isAntiAlias = true
        }
        val pillBorder = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0006f
            alpha = 110
            isAntiAlias = true
        }
        canvas.drawRoundRect(aspectRect, aspectPillH / 2f, aspectPillH / 2f, pillBg)
        canvas.drawRoundRect(aspectRect, aspectPillH / 2f, aspectPillH / 2f, pillBorder)

        val aspectLabel = Paint().apply {
            color = stock.accent
            textSize = h * 0.0105f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.30f
            isAntiAlias = true
        }
        canvas.drawText(
            "${data.reading.aspect.uppercase()}   ✦   ${data.reading.verdict.uppercase()}",
            w / 2f, aspectY + aspectPillH * 0.65f, aspectLabel
        )

        // Title line in elegant Roman serif
        val titlePaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.0165f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        canvas.drawText(data.titleLine, w / 2f, h * 0.815f, titlePaint)

        // Birth dates at bottom
        val datePaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.0095f
            textAlign = Paint.Align.CENTER
            typeface = Display
            letterSpacing = 0.14f
            isAntiAlias = true
        }
        val dates = listOf(data.userBirthDate, data.partnerBirthDate)
            .filter { it.isNotBlank() }
            .joinToString("   ✦   ")
        if (dates.isNotBlank()) {
            canvas.drawText(dates, w / 2f, h * 0.875f, datePaint)
        }

        drawPageNumber(canvas, 1, 4, stock, w, h)
    }

    // ── Page 2: The Bond, Measured ───────────────────────────────────────────

    private fun drawPage2(canvas: Canvas, data: CompatibilityReportData, stock: PosterStock, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 88L)
        drawFrame(canvas, stock, w, h)

        // Section heading with ornamental wing lines
        val heading = Paint().apply {
            color = stock.accent
            textSize = h * 0.0135f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.45f
            isAntiAlias = true
        }
        canvas.drawText("THE BOND, MEASURED", w / 2f, h * 0.075f, heading)

        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 140
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.14f, h * 0.092f, w / 2f - w * 0.02f, h * 0.092f, rule)
        canvas.drawLine(w / 2f + w * 0.02f, h * 0.092f, w / 2f + w * 0.14f, h * 0.092f, rule)
        val centerRosette = Paint().apply {
            color = stock.accent
            textSize = h * 0.008f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText("✦", w / 2f, h * 0.095f, centerRosette)

        // Four luxury facet cards
        val facetLabels = listOf("Passion", "Trust", "Communication", "Longevity")
        val facetHeadings = CompatibilityPoetry.allFacets.map { it.heading }
        val startY = h * 0.125f
        val facetHeight = h * 0.200f
        val cardMarginX = w * 0.08f
        val cardW = w - cardMarginX * 2f
        val cardH = facetHeight - h * 0.015f
        val cardRadius = h * 0.008f

        data.reading.facets.forEachIndexed { index, facet ->
            val y = startY + index * facetHeight
            val colour = FACET_COLOURS[index % FACET_COLOURS.size]

            // Luxury containment card
            val cardRect = RectF(cardMarginX, y, cardMarginX + cardW, y + cardH)
            val cardFill = Paint().apply {
                color = stock.accent
                style = Paint.Style.FILL
                alpha = if (stock == PosterStock.Midnight) 18 else 12
                isAntiAlias = true
            }
            val cardBorder = Paint().apply {
                color = stock.accent
                style = Paint.Style.STROKE
                strokeWidth = h * 0.0005f
                alpha = 60
                isAntiAlias = true
            }
            canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardFill)
            canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardBorder)

            // Mini circular gauge on the left
            val arcRadius = h * 0.022f
            val arcStroke = h * 0.0035f
            val arcCx = cardMarginX + w * 0.065f
            val arcCy = y + cardH * 0.35f

            val bgArc = Paint().apply {
                color = colour
                alpha = 35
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

            // Score inside mini arc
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
                textSize = h * 0.0135f
                textAlign = Paint.Align.LEFT
                typeface = DisplayBold
                isAntiAlias = true
            }
            canvas.drawText(
                facetHeadings.getOrElse(index) { facetLabels[index] },
                cardMarginX + w * 0.13f, y + h * 0.028f, fHeading
            )

            // Score percentage badge on top-right of card
            val pctPaint = Paint().apply {
                color = colour
                textSize = h * 0.012f
                textAlign = Paint.Align.RIGHT
                typeface = DisplayBold
                isAntiAlias = true
            }
            canvas.drawText("${facet.score}%", cardMarginX + cardW - w * 0.035f, y + h * 0.028f, pctPaint)

            // Engine note
            val notePaint = Paint().apply {
                color = stock.subtle
                textSize = h * 0.0105f
                textAlign = Paint.Align.LEFT
                typeface = DisplayItalic
                isAntiAlias = true
            }
            canvas.drawText(facet.note, cardMarginX + w * 0.13f, y + h * 0.048f, notePaint)

            // Deep-dive prose inside card
            val prose = Paint().apply {
                color = stock.ink
                textSize = h * 0.0115f
                textAlign = Paint.Align.LEFT
                typeface = Display
                isAntiAlias = true
            }
            drawWrappedText(
                canvas,
                data.facetProse.getOrElse(index) { "" },
                cardMarginX + w * 0.035f, y + h * 0.078f, cardW - w * 0.07f, prose,
                lineSpacing = h * 0.017f
            )
        }

        drawPageNumber(canvas, 2, 4, stock, w, h)
    }

    // ── Page 3: Highlights & Elemental Synergy ───────────────────────────────

    private fun drawPage3(canvas: Canvas, data: CompatibilityReportData, stock: PosterStock, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 99L)
        drawFrame(canvas, stock, w, h)

        val heading = Paint().apply {
            color = stock.accent
            textSize = h * 0.0135f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.45f
            isAntiAlias = true
        }
        canvas.drawText("THE DEEPER STORY", w / 2f, h * 0.075f, heading)

        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 140
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.14f, h * 0.092f, w / 2f - w * 0.02f, h * 0.092f, rule)
        canvas.drawLine(w / 2f + w * 0.02f, h * 0.092f, w / 2f + w * 0.14f, h * 0.092f, rule)
        val centerRosette = Paint().apply {
            color = stock.accent
            textSize = h * 0.008f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText("✦", w / 2f, h * 0.095f, centerRosette)

        var cursorY = h * 0.130f

        // ── Aspect narrative ──
        val sectionLabel = Paint().apply {
            color = stock.accent
            textSize = h * 0.0105f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.32f
            isAntiAlias = true
        }
        canvas.drawText("✦  THE ${data.reading.aspect.uppercase()}", w * 0.10f, cursorY, sectionLabel)
        cursorY += h * 0.022f

        val bodyPaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.0118f
            textAlign = Paint.Align.LEFT
            typeface = Display
            isAntiAlias = true
        }
        cursorY = drawWrappedText(canvas, data.aspectNarrative, w * 0.10f, cursorY, w * 0.80f, bodyPaint, lineSpacing = h * 0.0175f)
        cursorY += h * 0.024f

        // ── Element story ──
        canvas.drawText("✦  ELEMENTAL HARMONY", w * 0.10f, cursorY, sectionLabel)
        cursorY += h * 0.022f

        // Visual Elemental Harmony Bar Matrix
        val elements = listOf(
            "Fire" to Color.parseColor("#E57373"),
            "Earth" to Color.parseColor("#81C784"),
            "Air" to Color.parseColor("#FFD54F"),
            "Water" to Color.parseColor("#64B5F6")
        )
        val barW = (w * 0.80f - 30f) / 4f
        val barH = h * 0.008f
        elements.forEachIndexed { i, (elem, colorInt) ->
            val bx = w * 0.10f + i * (barW + 10f)
            val barRect = RectF(bx, cursorY, bx + barW, cursorY + barH)
            val elemPaint = Paint().apply {
                this.color = colorInt
                alpha = 200
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            canvas.drawRoundRect(barRect, barH / 2f, barH / 2f, elemPaint)
            val elemLabel = Paint().apply {
                this.color = stock.subtle
                textSize = h * 0.0085f
                textAlign = Paint.Align.CENTER
                typeface = DisplayBold
                letterSpacing = 0.15f
                isAntiAlias = true
            }
            canvas.drawText(elem.uppercase(), bx + barW / 2f, cursorY + barH + h * 0.012f, elemLabel)
        }
        cursorY += barH + h * 0.022f

        cursorY = drawWrappedText(canvas, data.elementStory, w * 0.10f, cursorY, w * 0.80f, bodyPaint, lineSpacing = h * 0.0175f)
        cursorY += h * 0.024f

        // ── AI Insight ──
        if (data.aiInsight.isNotBlank() && data.aiInsight != data.aspectNarrative) {
            canvas.drawText("✦  CELESTIAL INSIGHT", w * 0.10f, cursorY, sectionLabel)
            cursorY += h * 0.022f
            val insightPaint = Paint().apply {
                color = stock.ink
                textSize = h * 0.0118f
                textAlign = Paint.Align.LEFT
                typeface = DisplayItalic
                isAntiAlias = true
            }
            cursorY = drawWrappedText(canvas, data.aiInsight, w * 0.10f, cursorY, w * 0.80f, insightPaint, lineSpacing = h * 0.0175f)
            cursorY += h * 0.024f
        }

        // ── Hold / Watch boxes ──
        val boxTop = cursorY.coerceAtMost(h * 0.73f)
        val boxWidth = w * 0.385f
        val boxHeight = h * 0.165f
        val boxRadius = h * 0.009f

        // "What to hold onto" box
        val boxPaint = Paint().apply {
            color = stock.accent
            alpha = if (stock == PosterStock.Midnight) 22 else 14
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val boxBorder = Paint().apply {
            color = stock.accent
            alpha = 75
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0006f
            isAntiAlias = true
        }
        val holdRect = RectF(w * 0.09f, boxTop, w * 0.09f + boxWidth, boxTop + boxHeight)
        canvas.drawRoundRect(holdRect, boxRadius, boxRadius, boxPaint)
        canvas.drawRoundRect(holdRect, boxRadius, boxRadius, boxBorder)

        val boxLabel = Paint().apply {
            color = stock.accent
            textSize = h * 0.0095f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.28f
            isAntiAlias = true
        }
        canvas.drawText("WHAT TO HOLD ONTO", w * 0.11f, boxTop + h * 0.022f, boxLabel)
        val boxBody = Paint().apply {
            color = stock.ink
            textSize = h * 0.0105f
            textAlign = Paint.Align.LEFT
            typeface = Display
            isAntiAlias = true
        }
        drawWrappedText(canvas, data.holdOnto, w * 0.11f, boxTop + h * 0.044f, boxWidth - w * 0.04f, boxBody, lineSpacing = h * 0.0155f)

        // "What to watch for" box
        val watchRect = RectF(w * 0.09f + boxWidth + w * 0.05f, boxTop, w * 0.91f, boxTop + boxHeight)
        canvas.drawRoundRect(watchRect, boxRadius, boxRadius, boxPaint)
        canvas.drawRoundRect(watchRect, boxRadius, boxRadius, boxBorder)
        canvas.drawText("WHAT TO WATCH FOR", w * 0.09f + boxWidth + w * 0.07f, boxTop + h * 0.022f, boxLabel)
        drawWrappedText(canvas, data.watchFor, w * 0.09f + boxWidth + w * 0.07f, boxTop + h * 0.044f, boxWidth - w * 0.04f, boxBody, lineSpacing = h * 0.0155f)

        drawPageNumber(canvas, 3, 4, stock, w, h)
    }

    // ── Page 4: Closing & Archival Certification ─────────────────────────────

    private fun drawPage4(canvas: Canvas, data: CompatibilityReportData, stock: PosterStock, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 111L)
        drawFrame(canvas, stock, w, h)

        // The Orbitara Celestial Seal of Union
        val sealCy = h * 0.20f
        val sealR = h * 0.055f

        // Concentric astronomical rings
        val sealRing = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0008f
            alpha = 140
            isAntiAlias = true
        }
        canvas.drawCircle(w / 2f, sealCy, sealR, sealRing)
        sealRing.alpha = 80
        canvas.drawCircle(w / 2f, sealCy, sealR * 0.68f, sealRing)
        sealRing.alpha = 40
        canvas.drawCircle(w / 2f, sealCy, sealR * 1.35f, sealRing)

        // 8-directional star rays
        val rayPaint = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 100
            isAntiAlias = true
        }
        for (i in 0 until 8) {
            val rad = Math.toRadians(i * 45.0)
            val cosR = kotlin.math.cos(rad).toFloat()
            val sinR = kotlin.math.sin(rad).toFloat()
            canvas.drawLine(
                w / 2f + cosR * sealR * 0.68f, sealCy + sinR * sealR * 0.68f,
                w / 2f + cosR * sealR * 1.35f, sealCy + sinR * sealR * 1.35f,
                rayPaint
            )
        }

        // Central diamond seal
        val nodePaint = Paint().apply {
            color = if (stock == PosterStock.Midnight) ROSE else stock.accent
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val diamondR = h * 0.008f
        val diamond = Path().apply {
            moveTo(w / 2f, sealCy - diamondR)
            lineTo(w / 2f + diamondR * 0.75f, sealCy)
            lineTo(w / 2f, sealCy + diamondR)
            lineTo(w / 2f - diamondR * 0.75f, sealCy)
            close()
        }
        canvas.drawPath(diamond, nodePaint)

        // Closing blessing
        val blessingPaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.015f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        drawWrappedText(canvas, data.closingBlessing, w / 2f, h * 0.38f, w * 0.68f, blessingPaint, lineSpacing = h * 0.024f, centered = true)

        // Ornamental gold divider
        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0006f
            alpha = 140
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.10f, h * 0.62f, w / 2f - w * 0.02f, h * 0.62f, rule)
        canvas.drawLine(w / 2f + w * 0.02f, h * 0.62f, w / 2f + w * 0.10f, h * 0.62f, rule)
        val centerRosette = Paint().apply {
            color = stock.accent
            textSize = h * 0.008f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText("✦", w / 2f, h * 0.623f, centerRosette)

        // Methodology
        val methPaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.0092f
            textAlign = Paint.Align.CENTER
            typeface = Display
            letterSpacing = 0.05f
            isAntiAlias = true
        }
        drawWrappedText(canvas, data.methodology, w / 2f, h * 0.66f, w * 0.72f, methPaint, lineSpacing = h * 0.0145f, centered = true)

        // ── Archival Folio Verification Stamp ──
        val stampW = w * 0.52f
        val stampH = h * 0.048f
        val stampTop = h * 0.78f
        val stampRect = RectF(w / 2f - stampW / 2f, stampTop, w / 2f + stampW / 2f, stampTop + stampH)
        val stampBorder = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0006f
            alpha = 100
            isAntiAlias = true
        }
        canvas.drawRoundRect(stampRect, h * 0.004f, h * 0.004f, stampBorder)

        val stampTitle = Paint().apply {
            color = stock.accent
            textSize = h * 0.0075f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.32f
            isAntiAlias = true
        }
        canvas.drawText("ORBITARA ARCHIVAL BOND VERIFICATION", w / 2f, stampTop + h * 0.018f, stampTitle)

        val stampHash = Paint().apply {
            color = stock.subtle
            textSize = h * 0.007f
            textAlign = Paint.Align.CENTER
            typeface = Display
            letterSpacing = 0.22f
            isAntiAlias = true
        }
        val userHash = (data.userName.hashCode() and 0xFFFF).toString(16).uppercase().padStart(4, '0')
        val partnerHash = (data.partnerName.hashCode() and 0xFFFF).toString(16).uppercase().padStart(4, '0')
        canvas.drawText("REF: ORB-BOND-$userHash-$partnerHash · CLASS I ALIGNMENT", w / 2f, stampTop + h * 0.034f, stampHash)

        // Orbitara lockup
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
        val baselineY = h * 0.89f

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
        canvas.drawText("orbitara.app", w / 2f, h * 0.925f, urlPaint)

        drawPageNumber(canvas, 4, 4, stock, w, h)
    }

    private fun drawFrame(canvas: Canvas, stock: PosterStock, w: Float, h: Float) {
        val outerInset = w * 0.045f
        val innerInset = w * 0.052f

        val outerPaint = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0009f
            alpha = 140
            isAntiAlias = true
        }
        val innerPaint = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0004f
            alpha = 80
            isAntiAlias = true
        }
        // Outer hairline
        canvas.drawRect(outerInset, outerInset, w - outerInset, h - outerInset, outerPaint)
        // Inner fine hairline
        canvas.drawRect(innerInset, innerInset, w - innerInset, h - innerInset, innerPaint)

        // Corner rosette diamonds (✦)
        val rosettePaint = Paint().apply {
            color = stock.accent
            textSize = h * 0.009f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            alpha = 180
            isAntiAlias = true
        }
        canvas.drawText("✦", outerInset, outerInset - h * 0.004f, rosettePaint)
        canvas.drawText("✦", w - outerInset, outerInset - h * 0.004f, rosettePaint)
        canvas.drawText("✦", outerInset, h - outerInset + h * 0.012f, rosettePaint)
        canvas.drawText("✦", w - outerInset, h - outerInset + h * 0.012f, rosettePaint)

        // Subtle archival technical legend in margins
        val legendPaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.0065f
            textAlign = Paint.Align.LEFT
            typeface = Display
            letterSpacing = 0.35f
            alpha = 120
            isAntiAlias = true
        }
        canvas.drawText("ORBITARA · RELATIONSHIP ARCHIVE", outerInset + h * 0.012f, outerInset - h * 0.004f, legendPaint)
        legendPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("CELESTIAL HARMONICS FOLIO", w - outerInset - h * 0.012f, outerInset - h * 0.004f, legendPaint)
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
