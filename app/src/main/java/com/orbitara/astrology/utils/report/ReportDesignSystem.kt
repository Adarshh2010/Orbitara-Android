package com.orbitara.astrology.utils.report

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
 * in. Every size below is a multiple of the 11 pt body: the scale is 11 / 13 / 15 / 19 / 26 /
 * 40, a rounded major-third progression, so headings differ from body by enough to register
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
    val accentPrimary: Int = stock.accent,
    val accentSecondary: Int = if (stock == PosterStock.Ivory) 0xFF9C4A57.toInt() else 0xFFD98FA0.toInt(),
) {
    val paper: Int get() = stock.paper
    val ink: Int get() = stock.ink
    val subtle: Int get() = stock.subtle
    val onLight: Boolean get() = stock == PosterStock.Ivory

    /** Hairline rules and box borders. Deliberately low contrast; structure, not decoration. */
    val rule: Int get() = blend(ink, paper, if (onLight) 0.78f else 0.72f)

    /** Fill for callout and card backgrounds. */
    val cardFill: Int get() = blend(accentPrimary, paper, 0.94f)
    val cardFillWarn: Int get() = blend(accentSecondary, paper, 0.94f)

    // ── Type ──────────────────────────────────────────────────────────────────
    //
    // Serif for anything the reader reads in sentences, sans for anything they scan:
    // eyebrows, folios, labels, table headers. The split is doing work — it lets a
    // reader's eye find the structure of a page without reading a word of it.

    val serif: Typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    val serifBold: Typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    val serifItalic: Typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
    val sans: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    val sansBold: Typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    private val s: Float get() = page.scale

    val sizeDisplay: Float get() = 40f * s
    val sizeTitle: Float get() = 26f * s
    val sizeSection: Float get() = 19f * s
    val sizeSub: Float get() = 15f * s
    val sizeLead: Float get() = 13f * s
    val sizeBody: Float get() = 11f * s
    val sizeSmall: Float get() = 9.5f * s
    val sizeMicro: Float get() = 8f * s

    /** Body leading. 1.52 em — long-form prose needs more air than UI text. */
    val leadingBody: Float get() = sizeBody * 1.52f
    val leadingLead: Float get() = sizeLead * 1.5f

    val spaceXs: Float get() = 4f * s
    val spaceSm: Float get() = 8f * s
    val spaceMd: Float get() = 14f * s
    val spaceLg: Float get() = 22f * s
    val spaceXl: Float get() = 34f * s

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
        paint(sizeMicro, sansBold, color, letterSpacingEm = 0.18f)
    fun sectionPaint(): Paint = paint(sizeSection, serifBold, ink)
    fun subPaint(): Paint = paint(sizeSub, serifBold, ink)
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
