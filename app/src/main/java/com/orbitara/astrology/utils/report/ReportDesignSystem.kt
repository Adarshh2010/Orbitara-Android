package com.orbitara.astrology.utils.report

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.orbitara.astrology.utils.PosterStock

/**
 * Page geometry, palette and type scale shared by every Orbitara long-form report.
 *
 * ## Why this exists
 *
 * Both paid reports previously exported at `PosterSize.Small` — 864 x 1296 pt, which is a
 * 12 x 18 inch *poster*. That stock is correct for the single-page natal chart print it was
 * written for and wrong for a 28-page document: a reader who prints one gets pages that do
 * not fit any printer they own, and a reader who opens it on a phone gets a page whose
 * aspect ratio forces them to pan sideways on every line. Reports now default to A4, with
 * US Letter and a phone-first Compact option, because the two products are documents.
 *
 * ## The type scale
 *
 * Sizes are expressed in points at a nominal A4 height and scaled by [ReportPage.scale] so a
 * Compact page is not merely A4 shrunk — the ratio of body size to page width is held near
 * 60-70 characters per line at every size, which is the range long-form text stays readable
 * in. The body is 12 pt on A4 (the size a printed book page uses) and headings step up from it:
 * 12 / 14 / 18 / 24 / 30 / 48, so headings differ from body by enough to register
 * as a different level without a jump that looks like a mistake.
 */
enum class ReportPage(
    val label: String,
    val blurb: String,
    val widthPt: Float,
    val heightPt: Float,
) {
    /** ISO A4, 210 x 297 mm. The default: prints everywhere outside North America. */
    A4("A4", "210 x 297 mm", 595f, 842f),

    /** US Letter, 8.5 x 11 in. */
    Letter("US Letter", "8.5 x 11 in", 612f, 792f),

    /**
     * Phone-first. 4.5 x 8 in at a 9:16 ratio, so a page fills a modern handset screen with
     * no pinch-zoom and no horizontal panning. Prints two-up on A4 if the reader wants paper.
     */
    Compact("Compact", "Phone reading", 324f, 576f);

    /** Scale factor against A4 height, used to keep the type scale proportional. */
    val scale: Float get() = heightPt / A4.heightPt

    /** Outer margin. Slightly tighter on Compact, where every point of measure counts. */
    val margin: Float
        get() = when (this) {
            Compact -> widthPt * 0.075f
            else -> widthPt * 0.095f
        }

    /** Top of the live text area, below the running header. */
    val contentTop: Float get() = margin + heightPt * 0.028f

    /** Bottom of the live text area, above the folio. */
    val contentBottom: Float get() = heightPt - margin - heightPt * 0.022f

    val contentWidth: Float get() = widthPt - margin * 2f
    val contentHeight: Float get() = contentBottom - contentTop

    companion object {
        fun fromNameOrDefault(name: String?): ReportPage =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: A4
    }
}

/**
 * Colour and paint set for a report, derived from the existing [PosterStock] so the two paid
 * PDFs match the natal chart print the user may already own.
 *
 * [accentSecondary] is the only value not taken from the stock: the reports need a second
 * accent for the "avoid / watch for" side of every paired card, and reusing the primary there
 * would make a caution read as an endorsement.
 */
class ReportTheme(
    val stock: PosterStock,
    val page: ReportPage,
    /**
     * The rose palette used by the compatibility report: ivory-blush paper with deep rose ink
     * on the light stock, deep plum with blush text on the dark one, plus small heart motifs.
     */
    val romance: Boolean = false,
    val accentPrimary: Int = when {
        romance && stock == PosterStock.Ivory -> ROSE_ACCENT
        romance -> PLUM_ACCENT
        stock == PosterStock.Ivory -> IVORY_ACCENT
        else -> NIGHT_ACCENT
    },
    /** The "care" accent: a muted brick on Ivory, a dusty rose on Midnight. Never bright. */
    val accentSecondary: Int = when {
        romance && stock == PosterStock.Ivory -> 0xFF7A4A6E.toInt()
        romance -> 0xFFC9A3CF.toInt()
        stock == PosterStock.Ivory -> 0xFF8E4B40.toInt()
        else -> 0xFFC28E84.toInt()
    },
) {
    // The report palette is tuned for long reading and differs slightly from the poster's
    // PosterStock values: warmer paper, softer ink, never pure black or pure white.
    val onLight: Boolean get() = stock == PosterStock.Ivory
    val paper: Int get() = when {
        romance -> if (onLight) ROSE_PAPER else PLUM_PAPER
        else -> if (onLight) IVORY_PAPER else NIGHT_PAPER
    }
    val ink: Int get() = when {
        romance -> if (onLight) ROSE_INK else PLUM_INK
        else -> if (onLight) IVORY_INK else NIGHT_INK
    }
    val subtle: Int get() = when {
        romance -> if (onLight) ROSE_SUBTLE else PLUM_SUBTLE
        else -> if (onLight) IVORY_SUBTLE else NIGHT_SUBTLE
    }

    /** Hairline rules. Deliberately low contrast; structure, not decoration. */
    val rule: Int get() = blend(ink, paper, if (onLight) 0.80f else 0.76f)

    /** Barely-there wash behind callouts and cards; the hairline does the marking. */
    val cardFill: Int get() = blend(accentPrimary, paper, if (onLight) 0.965f else 0.955f)
    val cardFillWarn: Int get() = blend(accentSecondary, paper, if (onLight) 0.965f else 0.955f)

    // ── Type ──────────────────────────────────────────────────────────────────
    //
    // Serif for anything the reader reads in sentences, sans for anything they scan:
    // eyebrows, folios, labels, table headers. The split is doing work — it lets a
    // reader's eye find the structure of a page without reading a word of it.

    /** Newsreader (platform serif if unavailable): the reading text. */
    val serif: Typeface = ReportArt.body()
    val serifBold: Typeface = Typeface.create(serif, Typeface.BOLD)
    val serifItalic: Typeface = Typeface.create(serif, Typeface.ITALIC)

    /** Cormorant Garamond (platform serif if unavailable): titles, headings, pull quotes. */
    val display: Typeface = ReportArt.display()

    /** DM Sans (platform sans if unavailable): eyebrows, labels, folios. */
    val sans: Typeface = ReportArt.sans()
    val sansBold: Typeface = Typeface.create(sans, Typeface.BOLD)

    private val s: Float get() = page.scale

    // Display sizes run a step larger than the old serif scale: Cormorant's small x-height
    // sets optically smaller than the body serif at the same point size.
    // A keepsake scale, not a document scale: big display lines that pull the reader in,
    // generous reading text, and air between everything.
    val sizeDisplay: Float get() = 58f * s
    val sizeTitle: Float get() = 34f * s
    val sizeSection: Float get() = 32f * s
    val sizeSub: Float get() = 20f * s
    val sizeLead: Float get() = 15.5f * s
    val sizeBody: Float get() = 12.5f * s
    val sizeSmall: Float get() = 10.5f * s
    val sizeMicro: Float get() = 9f * s

    /** Body leading. 1.55 em: long-form prose needs more air than UI text. */
    val leadingBody: Float get() = sizeBody * 1.55f
    val leadingLead: Float get() = sizeLead * 1.5f

    val spaceXs: Float get() = 4f * s
    val spaceSm: Float get() = 9f * s
    val spaceMd: Float get() = 16f * s
    val spaceLg: Float get() = 26f * s
    val spaceXl: Float get() = 42f * s

    fun paint(
        size: Float,
        face: Typeface = serif,
        color: Int = ink,
        letterSpacingEm: Float = 0f,
        align: Paint.Align = Paint.Align.LEFT,
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.textSize = size
        this.typeface = face
        this.color = color
        this.letterSpacing = letterSpacingEm
        this.textAlign = align
        isSubpixelText = true
    }

    fun bodyPaint(color: Int = ink): Paint = paint(sizeBody, serif, color)
    fun leadPaint(): Paint = paint(sizeLead, serif, blend(ink, paper, 0.06f))
    fun eyebrowPaint(color: Int = accentPrimary): Paint =
        paint(sizeMicro, sans, color, letterSpacingEm = 0.22f)
    fun sectionPaint(): Paint = paint(sizeSection, display, ink)
    fun subPaint(): Paint = paint(sizeSub, display, ink)
    fun pullQuotePaint(): Paint = paint(sizeLead * 1.42f, display, blend(ink, accentPrimary, 0.35f))
    fun displayPaint(size: Float, color: Int = ink, align: Paint.Align = Paint.Align.LEFT): Paint =
        paint(size, display, color, align = align)
    fun smallPaint(color: Int = subtle): Paint = paint(sizeSmall, sans, color)
    fun italicPaint(color: Int = subtle): Paint = paint(sizeBody, serifItalic, color)

    fun strokePaint(color: Int = rule, width: Float = 0.7f * page.scale): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            this.color = color
        }

    fun fillPaint(color: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
    }

    companion object {
        private val IVORY_PAPER = 0xFFF5EFE3.toInt()
        private val IVORY_INK = 0xFF1C1915.toInt()
        private val IVORY_SUBTLE = 0xFF6A6152.toInt()
        private val IVORY_ACCENT = 0xFF8A6A25.toInt()
        private val NIGHT_PAPER = 0xFF0E0F14.toInt()
        private val NIGHT_INK = 0xFFEDE6D8.toInt()
        private val NIGHT_SUBTLE = 0xFF9C958A.toInt()
        private val NIGHT_ACCENT = 0xFFC9A45C.toInt()

        // Romance (compatibility report). Light: ivory paper, deep rose ink, soft pink accent.
        private val ROSE_PAPER = 0xFFFBF2EE.toInt()
        private val ROSE_INK = 0xFF4B1D2B.toInt()
        private val ROSE_SUBTLE = 0xFF8C5D69.toInt()
        private val ROSE_ACCENT = 0xFFB9566F.toInt()

        // Dark: deep plum/wine paper, blush text.
        private val PLUM_PAPER = 0xFF22101B.toInt()
        private val PLUM_INK = 0xFFF5DEE4.toInt()
        private val PLUM_SUBTLE = 0xFFC29DA8.toInt()
        private val PLUM_ACCENT = 0xFFE59AAE.toInt()

        /** Mix [a] toward [b] by [t] in 0..1. */
        fun blend(a: Int, b: Int, t: Float): Int {
            val u = t.coerceIn(0f, 1f)
            return Color.argb(
                255,
                (Color.red(a) * (1 - u) + Color.red(b) * u).toInt(),
                (Color.green(a) * (1 - u) + Color.green(b) * u).toInt(),
                (Color.blue(a) * (1 - u) + Color.blue(b) * u).toInt(),
            )
        }
    }
}

/** Package-level alias so blocks can call `blend(...)` without the companion prefix. */
internal fun blend(a: Int, b: Int, t: Float): Int = ReportTheme.blend(a, b, t)

/**
 * Break [text] into lines that fit [maxWidth] under [paint].
 *
 * Words longer than the measure (a URL, an unbroken name) are hard-split rather than allowed
 * to overhang the margin, because an overhanging line in a PDF is clipped by the page edge
 * and the characters are simply gone.
 */
fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
    if (text.isBlank()) return emptyList()
    val out = mutableListOf<String>()
    for (paragraph in text.split("\n")) {
        if (paragraph.isBlank()) { out.add(""); continue }
        var line = StringBuilder()
        for (word in paragraph.trim().split(Regex("\\s+"))) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line = StringBuilder(candidate)
                continue
            }
            if (line.isNotEmpty()) { out.add(line.toString()); line = StringBuilder() }
            if (paint.measureText(word) <= maxWidth) {
                line = StringBuilder(word)
            } else {
                // Hard-split an unbreakable token.
                var chunk = StringBuilder()
                for (ch in word) {
                    if (paint.measureText(chunk.toString() + ch) > maxWidth && chunk.isNotEmpty()) {
                        out.add(chunk.toString()); chunk = StringBuilder()
                    }
                    chunk.append(ch)
                }
                line = chunk
            }
        }
        if (line.isNotEmpty()) out.add(line.toString())
    }
    return out
}

/**
 * [text] shortened with an ellipsis until it fits [maxWidth] under [paint].
 *
 * Every single-line label in the reports (eyebrows, table headers, running header, folio)
 * goes through this. A single-line drawText never wraps, so an over-long label used to run
 * over whatever sat to its right, or past the page edge.
 */
fun fitLine(text: String, paint: Paint, maxWidth: Float): String {
    if (maxWidth <= 0f) return ""
    if (paint.measureText(text) <= maxWidth) return text
    var t = text
    while (t.length > 1 && paint.measureText("${t.trimEnd()}…") > maxWidth) t = t.dropLast(1)
    return "${t.trimEnd()}…"
}

/** Draw pre-wrapped [lines] from baseline-top [top], returning the y after the last line. */
fun drawLines(
    canvas: Canvas,
    lines: List<String>,
    x: Float,
    top: Float,
    paint: Paint,
    leading: Float,
): Float {
    var y = top
    for (line in lines) {
        y += leading
        if (line.isNotEmpty()) canvas.drawText(line, x, y, paint)
    }
    return y
}

/**
 * A small heart centred on ([cx], [cy]), [size] wide, drawn as two cubic lobes meeting at a
 * point. Used only by the romance palette, as a quiet ornament on rules and folios.
 */
fun drawHeart(canvas: Canvas, cx: Float, cy: Float, size: Float, paint: Paint) {
    val w = size / 2f
    val h = size * 0.9f
    val top = cy - h * 0.42f
    val path = Path().apply {
        moveTo(cx, top + h * 0.28f)
        cubicTo(cx, top, cx - w, top, cx - w, top + h * 0.32f)
        cubicTo(cx - w, top + h * 0.6f, cx - w * 0.3f, top + h * 0.78f, cx, top + h)
        cubicTo(cx + w * 0.3f, top + h * 0.78f, cx + w, top + h * 0.6f, cx + w, top + h * 0.32f)
        cubicTo(cx + w, top, cx, top, cx, top + h * 0.28f)
        close()
    }
    canvas.drawPath(path, paint)
}
