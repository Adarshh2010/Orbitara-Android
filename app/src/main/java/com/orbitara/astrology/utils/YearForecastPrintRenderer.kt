package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import com.orbitara.astrology.data.YearForecast2027Data
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.sin

/**
 * Gallery-grade 8-page 2027 Celestial Year-Ahead Forecast Dossier vector PDF renderer.
 *
 * Grounded in Orbitara's brand promise (BRAND.md §1-§3):
 * - Vector output through [PdfDocument] for infinite sharpness at any print scale.
 * - Sized in PostScript points (8.5 x 11 inches).
 * - Dual paper stocks: [PosterStock.Ivory] and [PosterStock.Midnight].
 * - Full verification coordinates table proving mathematical authenticity.
 */
object YearForecastPrintRenderer {

    private val Display = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val DisplayBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    private val DisplayItalic = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    private val Sans = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    private val SansBold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    private val GOLD = Color.parseColor("#C6A76A")
    private val GOLD_BRIGHT = Color.parseColor("#E2C992")
    private val WARM_BRONZE = Color.parseColor("#8A6A25")
    private val SLATE_DARK = Color.parseColor("#14140F")

    // Page size: Letter portrait in points (8.5 x 11 inches)
    private const val PAGE_W = 612
    private const val PAGE_H = 792
    const val TOTAL_PAGES = 8

    /**
     * Renders an on-screen preview bitmap of any page (1..8) for paywall proofing.
     */
    fun renderPreview(data: YearForecast2027Data, stock: PosterStock, widthPx: Int, pageNumber: Int = 1): Bitmap {
        val w = widthPx.coerceIn(240, 1400)
        val h = (w * PAGE_H.toFloat() / PAGE_W).toInt()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawPage(canvas, data, stock, w.toFloat(), h.toFloat(), pageNumber.coerceIn(1, TOTAL_PAGES))
        return bitmap
    }

    /**
     * Generates the complete 8-page vector PDF document.
     */
    fun exportPdf(
        context: Context,
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small
    ): File? {
        val document = PdfDocument()
        return try {
            val pageW = size.widthPt
            val pageH = size.heightPt
            for (pageNum in 1..TOTAL_PAGES) {
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create()
                val page = document.startPage(info)
                drawPage(page.canvas, data, stock, pageW.toFloat(), pageH.toFloat(), pageNum)
                document.finishPage(page)
            }
            val dir = File(context.cacheDir, "prints").apply { mkdirs() }
            val slug = data.userName.trim().lowercase()
                .replace(Regex("[^a-z0-9]+"), "-")
                .trim('-')
                .take(20)
                .ifBlank { "seeker" }
            val file = File(dir, "orbitara-2027-forecast-$slug-${size.name.lowercase()}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            file
        } catch (e: Exception) {
            android.util.Log.e("YearForecastRenderer", "PDF export failed", e)
            null
        } finally {
            document.close()
        }
    }

    fun downloadFileName(data: YearForecast2027Data, size: PosterSize = PosterSize.Small): String {
        val slug = data.userName.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(20)
            .ifBlank { "seeker" }
        return "orbitara-2027-forecast-$slug-${size.name.lowercase()}.pdf"
    }

    fun downloadPdf(
        context: Context,
        data: YearForecast2027Data,
        stock: PosterStock,
        size: PosterSize = PosterSize.Small
    ): SaveResult {
        val file = exportPdf(context, data, stock, size)
            ?: return SaveResult.Failed("The 2027 dossier couldn't be rendered. Please try again.")
        return DownloadSaver.saveToDownloads(
            context = context,
            source = file,
            displayName = downloadFileName(data, size)
        )
    }

    private fun drawPage(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float, page: Int) {
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })
        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h, seed = 2027L + page)
        drawFrame(canvas, stock, w, h)
        drawPageHeader(canvas, stock, w, h, page)
        drawPageFooter(canvas, stock, w, h, page)

        when (page) {
            1 -> drawPage1Cover(canvas, data, stock, w, h)
            2 -> drawPage2Macrocosm(canvas, data, stock, w, h)
            3 -> drawPage3Dharma(canvas, data, stock, w, h)
            4 -> drawPage4Synastry(canvas, data, stock, w, h)
            5 -> drawPage5Abundance(canvas, data, stock, w, h)
            6 -> drawPage6Vitality(canvas, data, stock, w, h)
            7 -> drawPage7Calendar(canvas, data, stock, w, h)
            8 -> drawPage8SealAndProvenance(canvas, data, stock, w, h)
        }
    }

    // ── Header & Footer ─────────────────────────────────────────────────────

    private fun drawPageHeader(canvas: Canvas, stock: PosterStock, w: Float, h: Float, page: Int) {
        if (page == 1) return
        drawOrbitaraMark(canvas, w * 0.08f, h * 0.045f, h * 0.012f, stock.accent)
        val brand = Paint().apply {
            color = stock.accent
            textSize = h * 0.009f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.35f
            isAntiAlias = true
        }
        canvas.drawText("ORBITARA", w * 0.08f + h * 0.018f, h * 0.048f, brand)

        val headerRight = Paint().apply {
            color = stock.subtle
            textSize = h * 0.008f
            textAlign = Paint.Align.RIGHT
            typeface = SansBold
            letterSpacing = 0.25f
            isAntiAlias = true
        }
        canvas.drawText("2027 CELESTIAL YEAR-AHEAD DOSSIER", w * 0.92f, h * 0.048f, headerRight)

        val divider = Paint().apply {
            color = stock.accent
            alpha = if (stock == PosterStock.Midnight) 50 else 90
            strokeWidth = 0.8f
        }
        canvas.drawLine(w * 0.08f, h * 0.058f, w * 0.92f, h * 0.058f, divider)
    }

    private fun drawPageFooter(canvas: Canvas, stock: PosterStock, w: Float, h: Float, page: Int) {
        val footerY = h * 0.955f
        val divider = Paint().apply {
            color = stock.accent
            alpha = if (stock == PosterStock.Midnight) 40 else 80
            strokeWidth = 0.6f
        }
        canvas.drawLine(w * 0.08f, footerY - h * 0.012f, w * 0.92f, footerY - h * 0.012f, divider)

        val pagePaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.008f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        canvas.drawText("— Page $page of $TOTAL_PAGES —", w * 0.5f, footerY, pagePaint)
    }

    // ── PAGE 1: Cover & Solar Return Mandala ────────────────────────────────

    private fun drawPage1Cover(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        drawOrbitaraMark(canvas, w * 0.10f, h * 0.065f, h * 0.018f, stock.accent)
        val brand = Paint().apply {
            color = stock.accent
            textSize = h * 0.012f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.40f
            isAntiAlias = true
        }
        canvas.drawText("ORBITARA", w * 0.10f + h * 0.024f, h * 0.070f, brand)

        val eyebrow = Paint().apply {
            color = stock.accent
            textSize = h * 0.009f
            textAlign = Paint.Align.RIGHT
            typeface = SansBold
            letterSpacing = 0.35f
            isAntiAlias = true
        }
        canvas.drawText("ARCHIVAL TRANSIT DOSSIER", w * 0.90f, h * 0.070f, eyebrow)

        // Title
        val titleY = h * 0.16f
        val titlePaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.038f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText("The 2027 Celestial Forecast", w / 2f, titleY, titlePaint)

        val subPaint = Paint().apply {
            color = stock.accent
            textSize = h * 0.013f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        canvas.drawText("A Sovereign Annual Blueprint for ${data.userName}", w / 2f, titleY + h * 0.028f, subPaint)

        // Solar Return Mandala
        val mandalaY = h * 0.42f
        val mandalaR = h * 0.14f
        drawSolarReturnMandala(canvas, w / 2f, mandalaY, mandalaR, stock)

        // Personal Year Badge
        val badgeY = h * 0.67f
        val badgeW = w * 0.74f
        val badgeH = h * 0.11f
        val badgeRect = RectF(w / 2f - badgeW / 2f, badgeY, w / 2f + badgeW / 2f, badgeY + badgeH)

        val cardBg = Paint().apply {
            color = if (stock == PosterStock.Midnight) Color.parseColor("#1C1B24") else Color.parseColor("#EAE3D2")
        }
        val cardBorder = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRoundRect(badgeRect, 12f, 12f, cardBg)
        canvas.drawRoundRect(badgeRect, 12f, 12f, cardBorder)

        val pyTag = Paint().apply {
            color = stock.accent
            textSize = h * 0.010f
            textAlign = Paint.Align.CENTER
            typeface = SansBold
            letterSpacing = 0.30f
            isAntiAlias = true
        }
        canvas.drawText("NUMEROLOGICAL VIBRATION • PERSONAL YEAR ${data.personalYearNumber}", w / 2f, badgeY + h * 0.026f, pyTag)

        val pyTitle = Paint().apply {
            color = stock.ink
            textSize = h * 0.016f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText(data.personalYearTheme, w / 2f, badgeY + h * 0.055f, pyTitle)

        val pySub = Paint().apply {
            color = stock.subtle
            textSize = h * 0.010f
            textAlign = Paint.Align.CENTER
            typeface = DisplayItalic
            isAntiAlias = true
        }
        canvas.drawText(data.personalYearEssence.take(65) + "...", w / 2f, badgeY + h * 0.082f, pySub)

        // Metadata Pills
        val metaY = h * 0.84f
        val metaPaint = Paint().apply {
            color = stock.subtle
            textSize = h * 0.0095f
            textAlign = Paint.Align.CENTER
            typeface = Sans
            letterSpacing = 0.12f
            isAntiAlias = true
        }
        canvas.drawText("Born: ${data.birthDate} • ${data.birthPlace}", w / 2f, metaY, metaPaint)
        canvas.drawText("Sun in ${data.sunSign}  |  Moon in ${data.moonSign}  |  Ascendant in ${data.ascendantSign}  |  Nakshatra ${data.nakshatra}", w / 2f, metaY + h * 0.022f, metaPaint)

        val authSeal = Paint().apply {
            color = stock.accent
            textSize = h * 0.0085f
            textAlign = Paint.Align.CENTER
            typeface = SansBold
            letterSpacing = 0.28f
            isAntiAlias = true
        }
        canvas.drawText("VERIFIED ASTRONOMICAL EPHEMERIS • ORBITARA ARCHIVAL SEAL", w / 2f, metaY + h * 0.052f, authSeal)
    }

    // ── PAGE 2: Macrocosm Architecture ──────────────────────────────────────

    private fun drawPage2Macrocosm(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        var cursorY = h * 0.10f
        cursorY = drawSectionHeader(canvas, "I. THE MACROCOSM", data.macroParadigmTitle, stock, w, cursorY)

        cursorY = drawWrappedText(canvas, data.macroParadigmText, stock.ink, Display, h * 0.013f, w * 0.08f, cursorY, w * 0.84f, h * 0.020f)
        cursorY += h * 0.025f

        val subhead = Paint().apply {
            color = stock.accent
            textSize = h * 0.011f
            typeface = SansBold
            letterSpacing = 0.25f
            isAntiAlias = true
        }
        canvas.drawText("KEY 2027 ASTRONOMICAL CORRIDORS", w * 0.08f, cursorY, subhead)
        cursorY += h * 0.018f

        // Draw the 4 Macro Highlights in elegant framed cards
        for (item in data.macroKeyTransits) {
            val cardH = h * 0.125f
            val cardRect = RectF(w * 0.08f, cursorY, w * 0.92f, cursorY + cardH)

            val bgPaint = Paint().apply {
                color = if (stock == PosterStock.Midnight) Color.parseColor("#15141D") else Color.parseColor("#EDE7D7")
            }
            val borderPaint = Paint().apply {
                color = stock.accent
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            canvas.drawRoundRect(cardRect, 8f, 8f, bgPaint)
            canvas.drawRoundRect(cardRect, 8f, 8f, borderPaint)

            val titleP = Paint().apply {
                color = stock.accent
                textSize = h * 0.013f
                typeface = DisplayBold
                isAntiAlias = true
            }
            canvas.drawText(item.transitName, w * 0.11f, cursorY + h * 0.030f, titleP)

            val windowP = Paint().apply {
                color = stock.subtle
                textSize = h * 0.009f
                typeface = SansBold
                letterSpacing = 0.15f
                isAntiAlias = true
            }
            canvas.drawText("Window: ${item.window}", w * 0.11f, cursorY + h * 0.048f, windowP)

            drawWrappedText(canvas, item.esotericMeaning, stock.ink, DisplayItalic, h * 0.011f, w * 0.11f, cursorY + h * 0.072f, w * 0.78f, h * 0.016f)

            cursorY += cardH + h * 0.016f
        }
    }

    // ── PAGE 3: Pillar I — Dharma & Career ───────────────────────────────────

    private fun drawPage3Dharma(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        drawPillarPage(
            canvas = canvas,
            sectionNum = "II. PILLAR I",
            title = data.dharmaTitle,
            houseFocus = data.dharmaHouseFocus,
            prose = data.dharmaProse,
            advice = data.dharmaAdvice,
            symbol = "☉",
            stock = stock,
            w = w,
            h = h
        )
    }

    // ── PAGE 4: Pillar II — Love & Synastry ──────────────────────────────────

    private fun drawPage4Synastry(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        drawPillarPage(
            canvas = canvas,
            sectionNum = "III. PILLAR II",
            title = data.synastryTitle,
            houseFocus = data.synastryHouseFocus,
            prose = data.synastryProse,
            advice = data.synastryAdvice,
            symbol = "☽",
            stock = stock,
            w = w,
            h = h
        )
    }

    // ── PAGE 5: Pillar III — Abundance ──────────────────────────────────────

    private fun drawPage5Abundance(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        drawPillarPage(
            canvas = canvas,
            sectionNum = "IV. PILLAR III",
            title = data.abundanceTitle,
            houseFocus = data.abundanceHouseFocus,
            prose = data.abundanceProse,
            advice = data.abundanceAdvice,
            symbol = "♃",
            stock = stock,
            w = w,
            h = h
        )
    }

    // ── PAGE 6: Pillar IV — Inner Temple ────────────────────────────────────

    private fun drawPage6Vitality(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        drawPillarPage(
            canvas = canvas,
            sectionNum = "V. PILLAR IV",
            title = data.vitalityTitle,
            houseFocus = data.vitalityHouseFocus,
            prose = data.vitalityProse,
            advice = data.vitalityAdvice,
            symbol = "♄",
            stock = stock,
            w = w,
            h = h
        )
    }

    private fun drawPillarPage(
        canvas: Canvas,
        sectionNum: String,
        title: String,
        houseFocus: String,
        prose: String,
        advice: String,
        symbol: String,
        stock: PosterStock,
        w: Float,
        h: Float
    ) {
        var cursorY = h * 0.10f
        cursorY = drawSectionHeader(canvas, sectionNum, title, stock, w, cursorY)

        val focusPaint = Paint().apply {
            color = stock.accent
            textSize = h * 0.0105f
            typeface = SansBold
            letterSpacing = 0.22f
            isAntiAlias = true
        }
        canvas.drawText("CELESTIAL ANCHOR: $houseFocus", w * 0.08f, cursorY, focusPaint)
        cursorY += h * 0.032f

        // Central Glyphic Emblem
        val glyphPaint = Paint().apply {
            color = stock.accent
            textSize = h * 0.045f
            textAlign = Paint.Align.CENTER
            typeface = Display
            isAntiAlias = true
        }
        canvas.drawText(symbol, w / 2f, cursorY + h * 0.035f, glyphPaint)
        cursorY += h * 0.065f

        cursorY = drawWrappedText(canvas, prose, stock.ink, Display, h * 0.014f, w * 0.08f, cursorY, w * 0.84f, h * 0.024f)
        cursorY += h * 0.045f

        // Counsel Card
        val adviceH = h * 0.14f
        val adviceRect = RectF(w * 0.08f, cursorY, w * 0.92f, cursorY + adviceH)
        val cardBg = Paint().apply {
            color = if (stock == PosterStock.Midnight) Color.parseColor("#1C1A27") else Color.parseColor("#E4DCC9")
        }
        val cardBorder = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
        }
        canvas.drawRoundRect(adviceRect, 10f, 10f, cardBg)
        canvas.drawRoundRect(adviceRect, 10f, 10f, cardBorder)

        val banner = Paint().apply {
            color = stock.accent
            textSize = h * 0.010f
            typeface = SansBold
            letterSpacing = 0.28f
            isAntiAlias = true
        }
        canvas.drawText("THE SACRED DIRECTIVE", w * 0.11f, cursorY + h * 0.032f, banner)

        drawWrappedText(canvas, advice, stock.ink, DisplayItalic, h * 0.013f, w * 0.11f, cursorY + h * 0.062f, w * 0.78f, h * 0.021f)
    }

    // ── PAGE 7: 2027 Ephemeris Calendar ─────────────────────────────────────

    private fun drawPage7Calendar(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        var cursorY = h * 0.10f
        cursorY = drawSectionHeader(canvas, "VI. THE 2027 HORIZON", "Month-by-Month Astronomical Ephemeris", stock, w, cursorY)

        val quarters = listOf(data.quarter1Timeline, data.quarter2Timeline, data.quarter3Timeline, data.quarter4Timeline)
        for (q in quarters) {
            val qH = h * 0.095f
            val qRect = RectF(w * 0.08f, cursorY, w * 0.92f, cursorY + qH)
            val bg = Paint().apply {
                color = if (stock == PosterStock.Midnight) Color.parseColor("#14131D") else Color.parseColor("#ECE5D6")
            }
            val border = Paint().apply {
                color = stock.accent
                alpha = 90
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            canvas.drawRoundRect(qRect, 6f, 6f, bg)
            canvas.drawRoundRect(qRect, 6f, 6f, border)

            drawWrappedText(canvas, q, stock.ink, Display, h * 0.0105f, w * 0.10f, cursorY + h * 0.026f, w * 0.80f, h * 0.017f)
            cursorY += qH + h * 0.014f
        }

        cursorY += h * 0.015f
        val tableHead = Paint().apply {
            color = stock.accent
            textSize = h * 0.011f
            typeface = SansBold
            letterSpacing = 0.25f
            isAntiAlias = true
        }
        canvas.drawText("NOTABLE 2027 CELESTIAL PORTALS", w * 0.08f, cursorY, tableHead)
        cursorY += h * 0.020f

        for (kd in data.keyDates2027.take(4)) {
            val dateP = Paint().apply {
                color = stock.accent
                textSize = h * 0.010f
                typeface = SansBold
                isAntiAlias = true
            }
            canvas.drawText(kd.dateString, w * 0.08f, cursorY, dateP)

            val titleP = Paint().apply {
                color = stock.ink
                textSize = h * 0.0105f
                typeface = DisplayBold
                isAntiAlias = true
            }
            canvas.drawText("— ${kd.eventTitle}", w * 0.32f, cursorY, titleP)

            cursorY += h * 0.016f
            val noteP = Paint().apply {
                color = stock.subtle
                textSize = h * 0.009f
                typeface = DisplayItalic
                isAntiAlias = true
            }
            canvas.drawText(kd.personalImpact, w * 0.08f, cursorY, noteP)
            cursorY += h * 0.022f
        }
    }

    // ── PAGE 8: Sacred Seal & Provenance ─────────────────────────────────────

    private fun drawPage8SealAndProvenance(canvas: Canvas, data: YearForecast2027Data, stock: PosterStock, w: Float, h: Float) {
        var cursorY = h * 0.10f
        cursorY = drawSectionHeader(canvas, "VII. THE SACRED SEAL", "Ephemeris Verification & Blessing", stock, w, cursorY)

        // Affirmation Card
        val affH = h * 0.13f
        val affRect = RectF(w * 0.08f, cursorY, w * 0.92f, cursorY + affH)
        val affBg = Paint().apply {
            color = if (stock == PosterStock.Midnight) Color.parseColor("#1B1A26") else Color.parseColor("#E6DFC9")
        }
        val affBorder = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        canvas.drawRoundRect(affRect, 10f, 10f, affBg)
        canvas.drawRoundRect(affRect, 10f, 10f, affBorder)

        val affTag = Paint().apply {
            color = stock.accent
            textSize = h * 0.0095f
            typeface = SansBold
            letterSpacing = 0.30f
            isAntiAlias = true
        }
        canvas.drawText("2027 SOVEREIGN AFFIRMATION", w * 0.11f, cursorY + h * 0.028f, affTag)

        drawWrappedText(canvas, data.personalAffirmation, stock.ink, DisplayItalic, h * 0.0125f, w * 0.11f, cursorY + h * 0.056f, w * 0.78f, h * 0.019f)
        cursorY += affH + h * 0.028f

        // Ephemeris Provenance Table (BRAND.md compliance: show real arithmetic)
        val provHead = Paint().apply {
            color = stock.accent
            textSize = h * 0.0105f
            typeface = SansBold
            letterSpacing = 0.25f
            isAntiAlias = true
        }
        canvas.drawText("EPHEMERIS PROVENANCE • EXACT NATAL COORDINATES", w * 0.08f, cursorY, provHead)
        cursorY += h * 0.018f

        val tableDivider = Paint().apply {
            color = stock.accent
            alpha = 80
            strokeWidth = 0.7f
        }
        canvas.drawLine(w * 0.08f, cursorY, w * 0.92f, cursorY, tableDivider)
        cursorY += h * 0.018f

        val colP = Paint().apply {
            color = stock.subtle
            textSize = h * 0.0085f
            typeface = SansBold
            letterSpacing = 0.20f
            isAntiAlias = true
        }
        canvas.drawText("BODY", w * 0.08f, cursorY, colP)
        canvas.drawText("SIGN", w * 0.38f, cursorY, colP)
        canvas.drawText("POSITION", w * 0.62f, cursorY, colP)
        canvas.drawText("HOUSE", w * 0.82f, cursorY, colP)
        cursorY += h * 0.014f
        canvas.drawLine(w * 0.08f, cursorY, w * 0.92f, cursorY, tableDivider)
        cursorY += h * 0.016f

        val rowP = Paint().apply {
            color = stock.ink
            textSize = h * 0.0095f
            typeface = Sans
            isAntiAlias = true
        }
        for (coord in data.coordinatesProvenance) {
            canvas.drawText(coord.celestialBody, w * 0.08f, cursorY, rowP)
            canvas.drawText(coord.sign, w * 0.38f, cursorY, rowP)
            canvas.drawText(coord.degreeDisplay, w * 0.62f, cursorY, rowP)
            canvas.drawText(coord.house, w * 0.82f, cursorY, rowP)
            cursorY += h * 0.018f
        }

        cursorY += h * 0.020f
        cursorY = drawWrappedText(canvas, data.blessingProse, stock.subtle, DisplayItalic, h * 0.011f, w * 0.08f, cursorY, w * 0.84f, h * 0.017f)

        // Official Archival Seal
        val sealY = h * 0.88f
        drawOrbitaraMark(canvas, w / 2f, sealY, h * 0.024f, stock.accent)
        val sealText = Paint().apply {
            color = stock.accent
            textSize = h * 0.009f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.35f
            isAntiAlias = true
        }
        canvas.drawText("ORBITARA ARCHIVAL SEAL OF TRUTH", w / 2f, sealY + h * 0.038f, sealText)
    }

    // ── Helper Drawing Functions ────────────────────────────────────────────

    private fun drawSectionHeader(canvas: Canvas, eyebrow: String, title: String, stock: PosterStock, w: Float, y: Float): Float {
        val eyePaint = Paint().apply {
            color = stock.accent
            textSize = 8.5f
            typeface = SansBold
            letterSpacing = 0.30f
            isAntiAlias = true
        }
        canvas.drawText(eyebrow, w * 0.08f, y, eyePaint)

        val titlePaint = Paint().apply {
            color = stock.ink
            textSize = 19f
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText(title, w * 0.08f, y + 20f, titlePaint)
        return y + 36f
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        color: Int,
        typeface: Typeface,
        size: Float,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float
    ): Float {
        val paint = Paint().apply {
            this.color = color
            this.typeface = typeface
            this.textSize = size
            this.isAntiAlias = true
        }
        var y = startY
        val words = text.split(" ")
        var currentLine = ""

        for (word in words) {
            val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
            if (paint.measureText(candidate) <= maxWidth) {
                currentLine = candidate
            } else {
                canvas.drawText(currentLine, x, y, paint)
                y += lineHeight
                currentLine = word
            }
        }
        if (currentLine.isNotEmpty()) {
            canvas.drawText(currentLine, x, y, paint)
            y += lineHeight
        }
        return y
    }

    private fun drawSolarReturnMandala(canvas: Canvas, cx: Float, cy: Float, r: Float, stock: PosterStock) {
        val outerPaint = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, r, outerPaint)
        canvas.drawCircle(cx, cy, r * 0.82f, outerPaint)
        canvas.drawCircle(cx, cy, r * 0.65f, outerPaint)
        canvas.drawCircle(cx, cy, r * 0.35f, outerPaint)

        // Draw 12 rays for the 12 zodiac houses
        for (i in 0 until 12) {
            val rad = Math.toRadians((i * 30.0))
            val x1 = cx + (r * 0.35f * cos(rad)).toFloat()
            val y1 = cy + (r * 0.35f * sin(rad)).toFloat()
            val x2 = cx + (r * cos(rad)).toFloat()
            val y2 = cy + (r * sin(rad)).toFloat()
            canvas.drawLine(x1, y1, x2, y2, outerPaint)
        }

        // Inner glowing core
        val corePaint = Paint().apply {
            color = stock.accent
            style = Paint.Style.FILL
            isAntiAlias = true
            alpha = if (stock == PosterStock.Midnight) 60 else 100
        }
        canvas.drawCircle(cx, cy, r * 0.18f, corePaint)

        val sunSymbol = Paint().apply {
            color = if (stock == PosterStock.Midnight) Color.WHITE else SLATE_DARK
            textSize = r * 0.22f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            isAntiAlias = true
        }
        canvas.drawText("☉", cx, cy + (r * 0.08f), sunSymbol)
    }

    private fun drawStarfield(canvas: Canvas, w: Float, h: Float, seed: Long) {
        val starPaint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
        }
        val rng = java.util.Random(seed)
        for (i in 0..140) {
            val sx = rng.nextFloat() * w
            val sy = rng.nextFloat() * h
            val sr = 0.5f + rng.nextFloat() * 1.5f
            starPaint.alpha = 25 + rng.nextInt(150)
            canvas.drawCircle(sx, sy, sr, starPaint)
        }
    }

    private fun drawFrame(canvas: Canvas, stock: PosterStock, w: Float, h: Float) {
        val margin = 24f
        val framePaint = Paint().apply {
            color = stock.accent
            alpha = if (stock == PosterStock.Midnight) 90 else 160
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
            isAntiAlias = true
        }
        canvas.drawRect(margin, margin, w - margin, h - margin, framePaint)

        // Corner ticks
        val tick = 12f
        canvas.drawLine(margin - tick, margin, margin + tick, margin, framePaint)
        canvas.drawLine(margin, margin - tick, margin, margin + tick, framePaint)
        canvas.drawLine(w - margin - tick, margin, w - margin + tick, margin, framePaint)
        canvas.drawLine(w - margin, margin - tick, w - margin, margin + tick, framePaint)
        canvas.drawLine(margin - tick, h - margin, margin + tick, h - margin, framePaint)
        canvas.drawLine(margin, h - margin - tick, margin, h - margin + tick, framePaint)
        canvas.drawLine(w - margin - tick, h - margin, w - margin + tick, h - margin, framePaint)
        canvas.drawLine(w - margin, h - margin - tick, w - margin, h - margin + tick, framePaint)
    }

    private fun drawOrbitaraMark(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        val p = Paint().apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = radius * 0.12f
            isAntiAlias = true
        }
        canvas.drawCircle(cx, cy, radius, p)
        canvas.drawCircle(cx, cy, radius * 0.45f, p)
        p.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, radius * 0.18f, p)
    }
}
