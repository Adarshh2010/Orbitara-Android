package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getPlanetSymbol
import com.orbitara.astrology.data.parseBirthTimeTo24Hour
import com.orbitara.astrology.data.westernView
import java.io.File
import java.io.FileOutputStream

/**
 * Paper size, in PostScript points (72 per inch).
 *
 * The page is declared in points rather than pixels because that is what fixes the
 * physical dimensions of a PDF: a 1296x1728pt page prints as exactly 18x24 inches at
 * any print shop, with no DPI negotiation. Rendering to [PdfDocument] also sidesteps
 * the memory wall — an 18x24 inch bitmap at 300 DPI is 5400x7200px, about 155 MB as
 * ARGB_8888, which would fail on a large share of devices. Vector output is a few
 * hundred kilobytes and stays sharp at any enlargement.
 */
enum class PosterSize(
    val label: String,
    val inches: String,
    val widthPt: Int,
    val heightPt: Int,
) {
    Small("Print", "12 x 18\"", 864, 1296),
    Medium("Gallery", "18 x 24\"", 1296, 1728),
    A2("A2", "42 x 59 cm", 1191, 1684);

    val aspect: Float get() = widthPt.toFloat() / heightPt.toFloat()
}

/**
 * Paper stock.
 *
 * [Ivory] exists for a practical printing reason, not just taste: a full-bleed
 * near-black page at 18x24 inches saturates matte stock, dries unevenly, and costs
 * noticeably more in ink wherever the buyer takes the file. Cream is what print shops
 * reproduce well and what most people actually hang, so it is the default. [Midnight]
 * is there for the buyer who only ever keeps the file on a screen.
 */
enum class PosterStock(
    val label: String,
    val blurb: String,
    val paper: Int,
    val ink: Int,
    val accent: Int,
    val subtle: Int,
) {
    Ivory(
        label = "Ivory",
        blurb = "Museum matte",
        paper = Color.parseColor("#F6F1E6"),
        ink = Color.parseColor("#14140F"),
        accent = Color.parseColor("#8A6A25"),
        subtle = Color.parseColor("#6B6558"),
    ),
    Midnight(
        label = "Midnight",
        blurb = "Deep archival",
        paper = Color.parseColor(ShareUtils.BG_DARK),
        ink = Color.WHITE,
        accent = Color.parseColor(ShareUtils.GOLD),
        subtle = Color.parseColor(ShareUtils.MUTED),
    );

    internal val chartPalette: ChartPalette
        get() = ChartPalette(frame = accent, glyph = subtle, onLight = this == Ivory)
}

/**
 * Everything the poster needs, resolved. No IO happens during drawing.
 *
 * [latitude] and [longitude] are nullable and only printed when present: an
 * unresolved birth place silently defaults to London elsewhere in the app, which is
 * tolerable for a daily horoscope but not for something a customer pays to frame.
 * The caller confirms the geocode before offering the export.
 */
data class PosterSpec(
    val name: String,
    val chart: NatalChartData,
    val style: String,
    val size: PosterSize,
    val stock: PosterStock,
    val birthDate: String,
    val birthTime: String,
    val birthPlace: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    /**
     * False when the profile carries no usable birth time, so the chart was cast for
     * noon by convention.
     *
     * The Sun and the other planets are in the right signs either way — they move too
     * slowly for twelve hours to matter. The ascendant is not: it advances through all
     * twelve signs in a day, so a noon cast puts a rising sign on the poster that is
     * right for about two hours out of twenty-four. Printing that unmarked, on a sheet
     * someone paid for and intends to frame, is the same fabrication the natal screen
     * used to commit — so the poster says so instead.
     */
    val hasExactBirthTime: Boolean = true,
    /** The birth date, for the precession offset the wheel's seasonal zodiac needs. */
    val birthLocalDate: java.time.LocalDate? = null,
)

/**
 * Builds the print-ready natal chart poster.
 *
 * The layout is expressed entirely as fractions of the page, so one function serves
 * both the PDF page and the on-screen preview bitmap: what the customer previews is
 * geometrically the file they receive. The chart itself is drawn by
 * [ShareUtils.drawCosmicWheel] and [ShareUtils.drawVedicSquare] so the poster can
 * never disagree with the in-app chart about where a planet sits.
 */
object ChartPrintRenderer {

    /** Serif throughout. A geometric sans reads as a screenshot; print wants book faces. */
    private val Display = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    private val DisplayBold = Typeface.create(Typeface.SERIF, Typeface.BOLD)

    private val MONTHS = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /**
     * Formats the birth date for the certificate line.
     *
     * Returns null when the profile's birth date is incomplete, which is how the studio
     * knows to block the order rather than print a poster dated "0 January".
     */
    fun formatBirthDate(profile: UserProfile): String? {
        val year = profile.birthYear.toIntOrNull() ?: return null
        if (profile.birthDay !in 1..31 || profile.birthMonth !in 1..12) return null
        val month = MONTHS[profile.birthMonth - 1]
        return "${profile.birthDay} $month $year"
    }

    /**
     * Formats the birth time for the certificate line — "2:30 PM", or "" when unknown.
     *
     * Profiles store the machine format ("14:30"); legacy profiles from before that
     * change store the display format ("2:30 PM"). Both normalise through
     * [parseBirthTimeTo24Hour] first, so one code path serves both and the poster never
     * prints whatever happens to be in the field.
     */
    fun formatBirthTime(profile: UserProfile): String {
        val normalised = parseBirthTimeTo24Hour(profile.birthTime) ?: return ""
        val hour24 = normalised.substringBefore(':').toIntOrNull() ?: return ""
        val minute = normalised.substringAfter(':')
        val meridiem = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return "$hour12:$minute $meridiem"
    }

    /**
     * Small on-screen proof of the poster.
     *
     * [widthPx] stays modest (the studio sheet asks for roughly 700px) because this
     * is the one place a bitmap is allocated; the exported file never is.
     */
    fun renderPreview(spec: PosterSpec, widthPx: Int): Bitmap {
        val w = widthPx.coerceIn(240, 1400)
        val h = (w / spec.size.aspect).toInt()
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        drawPoster(Canvas(bitmap), spec, w.toFloat(), h.toFloat())
        return bitmap
    }

    /**
     * Writes the print-ready PDF and returns the file, or null if writing failed.
     *
     * Lands in `cacheDir/prints`, which `file_paths.xml` exposes to the FileProvider.
     * This is the staging copy; [downloadPdf] is what puts it in Downloads.
     */
    fun exportPdf(context: Context, spec: PosterSpec, reading: NatalReading? = null): File? {
        // Each attempt is a fresh PdfDocument, so a reading that throws half-way through a page
        // can never leave the file in a broken state. Order: the reading as built, then the
        // library-written reading, and only as a last resort the chart cover alone.
        if (reading != null) {
            exportOnce(context, spec, reading.document, reading.availableData)?.let { return it }
            reading.libraryDocument?.let { lib ->
                exportOnce(context, spec, lib, reading.availableData)?.let { return it }
            }
            android.util.Log.w("ChartPrintRenderer", "Natal reading could not be written; chart page only")
        }
        return exportOnce(context, spec, null, emptySet())
    }

    /** One render. Returns null when writing failed or when [doc] was supplied but refused. */
    private fun exportOnce(
        context: Context,
        spec: PosterSpec,
        doc: com.orbitara.astrology.utils.report.ReportDocument?,
        availableData: Set<String>,
    ): File? {
        val document = PdfDocument()
        return try {
            val info = PdfDocument.PageInfo
                .Builder(spec.size.widthPt, spec.size.heightPt, 1)
                .create()
            val page = document.startPage(info)
            drawPoster(
                page.canvas,
                spec,
                spec.size.widthPt.toFloat(),
                spec.size.heightPt.toFloat(),
            )
            document.finishPage(page)

            // The written reading follows the chart cover, on A4 pages in the same paper stock,
            // so the file is one keepsake: the chart, then what every part of it means.
            if (doc != null) {
                com.orbitara.astrology.utils.report.ReportPdfRenderer.appendTo(
                    pdf = document,
                    doc = doc,
                    stock = spec.stock,
                    page = com.orbitara.astrology.utils.report.ReportPage.A4,
                    firstPageNumber = 2,
                    minSections = com.orbitara.astrology.data.reports.NatalReportBuilder.MIN_SECTIONS,
                    availableData = availableData,
                ) ?: return null
            }

            val dir = File(context.cacheDir, "prints").apply { mkdirs() }
            val file = File(dir, "orbitara-natal-chart-${spec.size.name.lowercase()}.pdf")
            FileOutputStream(file).use { document.writeTo(it) }
            file
        } catch (e: Throwable) {
            android.util.Log.e("ChartPrintRenderer", "PDF export failed for ${spec.size.name}", e)
            null
        } finally {
            document.close()
        }
    }

    /**
     * The written reading that follows the chart cover in the downloaded PDF.
     *
     * [libraryDocument] is the same reading written from Orbitara's placement library, kept as
     * a fallback when [document] (personal prose) is refused at render time.
     */
    data class NatalReading(
        val document: com.orbitara.astrology.utils.report.ReportDocument,
        val availableData: Set<String>,
        val libraryDocument: com.orbitara.astrology.utils.report.ReportDocument? = null,
    )

    /**
     * The name the file carries into the user's Downloads folder.
     *
     * The owner's name is in it because this is a keepsake someone may download for
     * several people in their family; `orbitara-natal-chart.pdf` three times over is
     * indistinguishable in a file manager.
     */
    fun downloadFileName(spec: PosterSpec): String {
        val slug = spec.name.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(28)
            .ifBlank { "chart" }
        return "orbitara-natal-chart-$slug-${spec.size.name.lowercase()}.pdf"
    }

    /**
     * Renders the PDF and saves it to the user's Downloads folder.
     *
     * Downloading rather than sharing is deliberate: the user paid for the file, so it
     * has to still be there tomorrow in a file manager, not live only as long as a
     * chooser dialog. Blocking IO — callers run it off the main thread.
     */
    fun downloadPdf(context: Context, spec: PosterSpec, reading: NatalReading? = null): SaveResult =
        downloadPdfKeepingFile(context, spec, reading).result

    /**
     * What a download attempt produced, including the staging copy.
     *
     * [stagedFile] is the render in `cacheDir/prints`, non-null whenever the PDF was produced at
     * all — including on a successful save to Downloads.
     */
    data class DownloadOutcome(val result: SaveResult, val stagedFile: File?)

    /**
     * [downloadPdf], but the caller keeps the rendered file.
     *
     * Exists because sharing and saving want the same bytes and `SaveResult.Saved` carries only a
     * `MediaStore` uri. The UI previously held a `File` on the *fallback* branch alone, so a
     * download that succeeded could be opened but not shared — and sharing a freshly bought chart
     * is the thing people most want to do with it. Rendering a second time to obtain the file
     * would mean drawing a 1296×1728pt page twice for one tap.
     */
    fun downloadPdfKeepingFile(context: Context, spec: PosterSpec, reading: NatalReading? = null): DownloadOutcome {
        val file = exportPdf(context, spec, reading)
            ?: return DownloadOutcome(
                result = SaveResult.Failed("The chart couldn't be rendered. Please try again."),
                stagedFile = null,
            )
        return DownloadOutcome(
            result = DownloadSaver.saveToDownloads(
                context = context,
                source = file,
                displayName = downloadFileName(spec),
            ),
            stagedFile = file,
        )
    }

    /**
     * The whole poster, in one pass.
     *
     * Every coordinate is a fraction of [w] or [h]. That is what lets a 700px preview
     * and a 1296pt page be the same drawing rather than two layouts that drift apart,
     * and it is why all three [PosterSize] options need no special cases.
     */
    private fun drawPoster(canvas: Canvas, spec: PosterSpec, w: Float, h: Float) {
        val stock = spec.stock
        canvas.drawRect(0f, 0f, w, h, Paint().apply { color = stock.paper })

        if (stock == PosterStock.Midnight) drawStarfield(canvas, w, h)
        drawFrame(canvas, stock, w, h)

        // ── Header ──
        val eyebrow = Paint().apply {
            color = stock.accent
            textSize = h * 0.0135f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.42f
            isAntiAlias = true
        }
        canvas.drawText("THE NATAL CHART", w / 2f, h * 0.070f, eyebrow)

        val namePaint = Paint().apply {
            color = stock.ink
            textSize = h * 0.038f
            textAlign = Paint.Align.CENTER
            typeface = Display
            isAntiAlias = true
        }
        val name = spec.name.trim().ifBlank { "Explorer" }
        // Shrink rather than wrap: a two-line name would push the wheel off its centre.
        while (namePaint.measureText(name) > w * 0.80f && namePaint.textSize > h * 0.020f) {
            namePaint.textSize = namePaint.textSize - h * 0.001f
        }
        canvas.drawText(name, w / 2f, h * 0.112f, namePaint)

        val rule = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0012f
            isAntiAlias = true
        }
        canvas.drawLine(w / 2f - w * 0.045f, h * 0.142f, w / 2f + w * 0.045f, h * 0.142f, rule)

        // ── The chart ──
        val radius = w * 0.310f
        val centerY = h * 0.400f
        val bodySpec = if (spec.style == "vedic") {
            ShareUtils.drawVedicSquare(canvas, spec.chart, w / 2f, centerY, radius, stock.chartPalette)
            spec
        } else {
            // The same wheel as the app, in the same zodiac, so the print and the screen agree.
            val western = spec.chart.westernView(spec.birthLocalDate)
            val base = if (stock == PosterStock.Midnight) NatalWheelRenderer.Colors.dark() else NatalWheelRenderer.Colors.light()
            val colors = base.copy(ink = stock.ink, subtle = stock.subtle, accent = stock.accent)
            val layout = NatalWheelRenderer.layout(western, w / 2f, centerY, radius / 1.06f)
            NatalWheelRenderer.draw(canvas, layout, colors, labelTypeface = Display)
            spec.copy(chart = western)
        }

        drawPosterBody(canvas, bodySpec, w, h)
    }

    /**
     * Everything below the wheel: the big three, then the birth record.
     *
     * The birth record is the reason this is a keepsake rather than an enlarged
     * screenshot — a named person, an exact minute, a place and its coordinates. It is
     * also the part that has to be right, which is why the coordinate line is omitted
     * entirely rather than guessed at when the geocode did not resolve.
     */
    private fun drawPosterBody(canvas: Canvas, spec: PosterSpec, w: Float, h: Float) {
        val stock = spec.stock

        val label = Paint().apply {
            color = stock.subtle
            textSize = h * 0.0130f
            textAlign = Paint.Align.CENTER
            typeface = DisplayBold
            letterSpacing = 0.30f
            isAntiAlias = true
        }
        val value = Paint().apply {
            color = stock.ink
            textSize = h * 0.0215f
            textAlign = Paint.Align.CENTER
            typeface = Display
            isAntiAlias = true
        }

        // The rising sign is the one placement a noon cast gets wrong, so it is the one
        // that carries the mark. Everything else on this poster is exact either way.
        val risingLabel = if (spec.hasExactBirthTime) "RISING" else "RISING (APPROX.)"
        val bigThree = listOf(
            "${getPlanetSymbol("Sun")}  SUN" to spec.chart.sunSign,
            "${getPlanetSymbol("Moon")}  MOON" to spec.chart.moonSign,
            "${getPlanetSymbol("Ascendant")}  $risingLabel" to spec.chart.ascendant,
        )
        // Its own paint, and shrunk across all three tiles together: "RISING (APPROX.)"
        // is three times the width of "SUN", and three different label sizes across one
        // row would read as a layout accident. Measured rather than assumed, because the
        // three page sizes and the on-screen preview all reach this at different point
        // sizes. Kept separate from [label] so the "BORN" heading below does not shrink
        // in sympathy with a caption it has nothing to do with.
        val tileLabel = Paint(label)
        val labelBudget = w / 3f * 0.92f
        while (
            bigThree.any { tileLabel.measureText(it.first) > labelBudget } &&
            tileLabel.textSize > h * 0.0075f
        ) {
            tileLabel.textSize = tileLabel.textSize - h * 0.0004f
        }

        bigThree.forEachIndexed { index, (key, sign) ->
            val x = w * (index + 0.5f) / 3f
            canvas.drawText(key, x, h * 0.695f, tileLabel)
            canvas.drawText(sign.ifBlank { "—" }, x, h * 0.731f, value)
        }

        // Directly beneath the tile it explains, in the gap between the big three and the
        // hairline. The buyer is told once, plainly, on the artefact itself — not only in
        // the app they bought it from and may never open again.
        if (!spec.hasExactBirthTime) {
            val caption = Paint().apply {
                color = stock.subtle
                textSize = h * 0.0115f
                textAlign = Paint.Align.CENTER
                typeface = Display
                letterSpacing = 0.14f
                alpha = 205
                isAntiAlias = true
            }
            canvas.drawText(
                "BIRTH TIME UNRECORDED — CHART CAST FOR NOON",
                w / 2f,
                h * 0.762f,
                caption,
            )
        }

        val hairline = Paint().apply {
            color = stock.accent
            strokeWidth = h * 0.0008f
            alpha = 150
            isAntiAlias = true
        }
        canvas.drawLine(w * 0.30f, h * 0.788f, w * 0.70f, h * 0.788f, hairline)

        canvas.drawText("BORN", w / 2f, h * 0.822f, label)

        val record = Paint().apply {
            color = stock.ink
            textSize = h * 0.0180f
            textAlign = Paint.Align.CENTER
            typeface = Display
            isAntiAlias = true
        }
        val whenLine = listOf(spec.birthDate, spec.birthTime)
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")
        if (whenLine.isNotBlank()) canvas.drawText(whenLine, w / 2f, h * 0.852f, record)

        val place = spec.birthPlace.trim()
        if (place.isNotBlank()) {
            val placePaint = Paint().apply {
                color = stock.subtle
                textSize = h * 0.0160f
                textAlign = Paint.Align.CENTER
                typeface = Display
                isAntiAlias = true
            }
            while (placePaint.measureText(place) > w * 0.78f && placePaint.textSize > h * 0.009f) {
                placePaint.textSize = placePaint.textSize - h * 0.0005f
            }
            canvas.drawText(place, w / 2f, h * 0.879f, placePaint)
        }

        val coordinates = formatCoordinates(spec.latitude, spec.longitude)
        if (coordinates != null) {
            val coordPaint = Paint().apply {
                color = stock.subtle
                textSize = h * 0.0125f
                textAlign = Paint.Align.CENTER
                typeface = Display
                letterSpacing = 0.10f
                alpha = 200
                isAntiAlias = true
            }
            canvas.drawText(coordinates, w / 2f, h * 0.903f, coordPaint)
        }

        val wordmark = Paint().apply {
            color = stock.accent
            textSize = h * 0.0125f
            textAlign = Paint.Align.LEFT
            typeface = DisplayBold
            letterSpacing = 0.52f
            isAntiAlias = true
        }

        // Sign the print with the full lockup, not the wordmark alone. This is the one
        // surface the brand renders at true poster resolution, and it is drawn as vector
        // into the PDF, so the mark stays crisp at any enlargement.
        //
        // measureText includes the trailing letter-spacing after the final A; leaving it
        // in would push the lockup visibly left of centre at this tracking.
        val wordmarkWidth = wordmark.measureText("ORBITARA") - wordmark.textSize * wordmark.letterSpacing
        val markDiameter = h * 0.021f
        val markGap = h * 0.009f
        val lockupWidth = markDiameter + markGap + wordmarkWidth
        val lockupLeft = w / 2f - lockupWidth / 2f
        val baselineY = h * 0.937f

        drawOrbitaraMark(
            canvas = canvas,
            centerX = lockupLeft + markDiameter / 2f,
            // Optically centred on the capitals rather than the baseline: Playfair caps
            // sit about 0.7 of the type size above it.
            centerY = baselineY - wordmark.textSize * 0.35f,
            diameter = markDiameter,
            markColor = stock.accent,
        )

        canvas.drawText("ORBITARA", lockupLeft + markDiameter + markGap, baselineY, wordmark)
    }

    /**
     * The Orbitara mark, in the identical proportions as the Compose [OrbitaraMark] and
     * `ic_launcher_foreground.xml`: two concentric rings, an axis diagonal at 135/-45 with
     * a node at each end, the core node at the centre, and two orbit nodes on the opposite
     * diagonal at 45/225.
     *
     * Ratios are expressed against the diameter so the three implementations can be
     * diffed against each other: stroke 0.044, orbit-node radius 0.055, axis-node radius
     * 0.0514, core radius 0.026. The axis nodes are deliberately ~7% smaller than the
     * orbit nodes — that asymmetry is authored into the launcher vector (3.825 against
     * 4.091 in its 108pt viewport) and reads as the accent nodes being siblings of the
     * core rather than a third pair of planets.
     */
    private fun drawOrbitaraMark(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        diameter: Float,
        markColor: Int,
    ) {
        val outerRadius = diameter * 0.44f
        // 0.2681 = 0.44 x (19.5 / 32), the launcher vector's authored inner/outer ratio.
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

    /** "18.52° N  ·  73.86° E", or null when the birth place never resolved. */
    private fun formatCoordinates(latitude: Double?, longitude: Double?): String? {
        if (latitude == null || longitude == null) return null
        val ns = if (latitude >= 0) "N" else "S"
        val ew = if (longitude >= 0) "E" else "W"
        // Locale.US pins the decimal point. Coordinates are a technical notation, and a
        // device set to a comma-decimal locale would otherwise print "18,52" on paper.
        return String.format(
            java.util.Locale.US,
            "%.2f° %s  ·  %.2f° %s",
            kotlin.math.abs(latitude), ns, kotlin.math.abs(longitude), ew,
        )
    }

    /**
     * Gallery frame: a hairline rule inset from the trim.
     *
     * Print-on-demand houses trim with a few millimetres of drift, so the rule sits
     * well inside the edge where a shifted cut cannot clip it unevenly.
     */
    private fun drawFrame(canvas: Canvas, stock: PosterStock, w: Float, h: Float) {
        val inset = w * 0.055f
        val paint = Paint().apply {
            color = stock.accent
            style = Paint.Style.STROKE
            strokeWidth = h * 0.0009f
            alpha = 130
            isAntiAlias = true
        }
        canvas.drawRect(inset, inset, w - inset, h - inset, paint)
    }

    /**
     * Starfield for the dark stock, seeded so a reprint of the same chart is identical
     * to the copy already hanging on the wall.
     */
    private fun drawStarfield(canvas: Canvas, w: Float, h: Float) {
        val rng = java.util.Random(42L)
        val paint = Paint().apply {
            color = Color.WHITE
            isAntiAlias = true
        }
        repeat(190) {
            paint.alpha = 30 + rng.nextInt(120)
            canvas.drawCircle(
                rng.nextFloat() * w,
                rng.nextFloat() * h,
                h * 0.0006f + rng.nextFloat() * h * 0.0011f,
                paint,
            )
        }
    }
}
