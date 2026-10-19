package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.res.ResourcesCompat
import com.orbitara.astrology.R
import com.orbitara.astrology.ui.components.sky.SkyPlate
import kotlin.math.cos
import kotlin.math.sin

/**
 * The one visual system every shared card is drawn with.
 *
 * Cards used to come from two renderers that disagreed about everything — three golds, two
 * footers, system Roboto beside system serif, a 3D avatar stamped above an ephemeris wheel.
 * Side by side in a feed they read as three apps. This file owns the parts a stranger
 * recognises before they read a word: the stock (obsidian, grain, one off-canvas orbit),
 * the type (Cormorant for the voice, DM Sans for the facts, Cinzel only for the wordmark),
 * and the frame (masthead, hairlines, footer).
 *
 * Layout respects the band that Instagram and WhatsApp Status leave uncovered on a 9:16
 * story: roughly the top 250px are the progress bar and avatar, the bottom 340px the reply
 * field. Everything that has to be read lives between [SAFE_TOP] and [SAFE_BOTTOM]; only
 * texture runs to the edges.
 */
internal object ShareCardKit {
    const val W = 1080
    const val H = 1920
    const val SAFE_TOP = 250f
    const val SAFE_BOTTOM = 1580f
    const val MARGIN = 96f
    const val CONTENT_W = W - 2 * 96 // W - 2 * MARGIN, as an Int for StaticLayout

    /** Content may run from [BODY_TOP] down to [BODY_BOTTOM]; masthead and footer own the rest. */
    const val BODY_TOP = 400f
    const val BODY_BOTTOM = 1450f

    /**
     * A card's stock: the app's own paper. Night is the obsidian page with ivory ink, Day the
     * alabaster page with sepia ink, exactly the two themes the reader sees in the app, so a card
     * in a feed looks like a page of Orbitara. Moods only change the one accent.
     */
    data class Mood(
        val base: Int,
        val accent: Int,
        val ink: Int,
        val muted: Int,
        val faint: Int,
        val dark: Boolean,
    )

    /** The theme cards are drawn in; set from the share sheet (the app's theme by default). */
    @Volatile var dark: Boolean = true

    private fun mood(darkAccent: Int, dayAccent: Int) = if (dark) {
        Mood(0xFF09090D.toInt(), darkAccent, 0xFFEDE3D0.toInt(), 0xFF9C958A.toInt(), 0x2EEDE3D0, true)
    } else {
        Mood(0xFFF8F5EE.toInt(), dayAccent, 0xFF2A2018.toInt(), 0xFF7B6C5B.toInt(), 0x332A2018, false)
    }

    val Night: Mood get() = mood(0xFFC8A96E.toInt(), 0xFF9C7A3C.toInt())
    val Tarot: Mood get() = mood(0xFFC8A96E.toInt(), 0xFF9C7A3C.toInt())
    val Love: Mood get() = mood(0xFFD9A08F.toInt(), 0xFFA4604F.toInt())
    val Ember: Mood get() = mood(0xFFE2A65C.toInt(), 0xFFB06F2C.toInt())

    /** The quiet wash of a sign's element, as at the top of Today. */
    fun elementWash(sign: String?, dark: Boolean): Int? {
        val plate = sign?.let { SkyPlate.forSign(it) } ?: return null
        val (day, night) = when (plate) {
            SkyPlate.ARIES, SkyPlate.LEO, SkyPlate.SAGITTARIUS -> 0xFFE2B49A.toInt() to 0xFF7A3B24.toInt()
            SkyPlate.TAURUS, SkyPlate.VIRGO, SkyPlate.CAPRICORN -> 0xFFC9D2B4.toInt() to 0xFF3F4A2C.toInt()
            SkyPlate.GEMINI, SkyPlate.LIBRA, SkyPlate.AQUARIUS -> 0xFFBFCCDD.toInt() to 0xFF2C3B55.toInt()
            else -> 0xFFB9D0CF.toInt() to 0xFF1E4146.toInt()
        }
        return if (dark) withAlpha(night, 77) else withAlpha(day, 82)
    }

    class Fonts(val display: Typeface, val sans: Typeface, val mark: Typeface)

    @Volatile private var cachedFonts: Fonts? = null

    fun fonts(context: Context): Fonts = (cachedFonts ?: Fonts(
        display = font(context, R.font.cormorantgaramond_regular, Typeface.SERIF),
        sans = font(context, R.font.dmsans_regular, Typeface.SANS_SERIF),
        mark = font(context, R.font.cinzel_regular, Typeface.SERIF),
    ).also { cachedFonts = it }).also { BrandLogo.prepare(context) }

    private fun font(context: Context, id: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback

    fun newCard(): Pair<Bitmap, Canvas> {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        return bitmap to Canvas(bitmap)
    }

    // ── Stock ────────────────────────────────────────────────────────────────

    /**
     * The page, then the art: an optional element wash at the top (as on Today), a small
     * companion constellation at the foot, the card's own engraved constellation, and a few
     * percent of grain so the stock reads as printed. No glows, no vignette, no invented dust:
     * every star on a card is a real star.
     */
    fun paintStock(
        canvas: Canvas,
        mood: Mood,
        seed: Long,
        context: Context? = null,
        plate: SkyPlate? = null,
        plateTop: Float = 300f,
        plateWidth: Float = W * 0.84f,
        plateLeft: Float = (W - plateWidth) / 2f,
        intensity: Float = 1f,
        foot: SkyPlate? = null,
        wash: Int? = null,
    ) {
        canvas.drawColor(mood.base)
        wash?.let { color ->
            val p = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, H.toFloat(),
                    intArrayOf(color, withAlpha(color, (Color.alpha(color) * 0.35f).toInt()), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.42f, 0.75f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), p)
        }
        if (context != null) {
            foot?.let {
                // Below the footer, in the band a story's reply bar covers anyway.
                ShareSky.draw(canvas, context, it, left = -W * 0.06f, top = BODY_BOTTOM + 170f, width = W * 0.52f,
                    ink = mood.ink, dark = mood.dark, intensity = 0.4f)
            }
            plate?.let {
                ShareSky.draw(canvas, context, it, left = plateLeft, top = plateTop, width = plateWidth,
                    ink = mood.ink, dark = mood.dark, intensity = intensity)
            }
        }
        drawGrain(canvas, seed, mood.dark)
    }

    /** Film grain: a few percent of monochrome noise, so flat paper reads as printed. */
    private fun drawGrain(canvas: Canvas, seed: Long, dark: Boolean) {
        val rng = java.util.Random(seed * 31 + 7)
        val count = 22_000
        val light = FloatArray(count)
        val shade = FloatArray(count)
        for (i in 0 until count step 2) {
            light[i] = rng.nextFloat() * W; light[i + 1] = rng.nextFloat() * H
            shade[i] = rng.nextFloat() * W; shade[i + 1] = rng.nextFloat() * H
        }
        val p = Paint().apply { strokeWidth = 1.6f }
        if (dark) {
            p.color = Color.WHITE; p.alpha = 12
            canvas.drawPoints(light, p)
        }
        p.color = Color.BLACK; p.alpha = if (dark) 40 else 10
        canvas.drawPoints(shade, p)
    }

    // ── Frame ────────────────────────────────────────────────────────────────

    /** Masthead: the orbit mark and wordmark left, a small-caps context label right. */
    fun masthead(canvas: Canvas, f: Fonts, mood: Mood, label: String) {
        val y = SAFE_TOP + 52f
        // The real logo, never a redrawn mark.
        BrandLogo.draw(canvas, MARGIN + 20f, y - 11f, 46f, mood.accent)
        val word = textPaint(f.mark, 30f, mood.accent, spacing = 0.34f)
        canvas.drawText("ORBITARA", MARGIN + 56f, y, word)

        if (label.isNotBlank()) {
            val right = textPaint(f.sans, 22f, mood.muted, spacing = 0.2f).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText(ellipsize(label.uppercase(), right, CONTENT_W - 300f), W - MARGIN, y - 2f, right)
        }
        hairline(canvas, mood, y + 34f)
    }

    /** Footer: an invitation the recipient can act on, and where to go. Inside the safe band. */
    fun footer(canvas: Canvas, f: Fonts, mood: Mood, cta: String) {
        val rule = BODY_BOTTOM + 40f
        hairline(canvas, mood, rule)
        val y = rule + 62f
        val left = textPaint(f.display, 36f, mood.ink)
        canvas.drawText(cta, MARGIN, y, left)
        val right = textPaint(f.sans, 24f, mood.accent, spacing = 0.08f).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("myorbitara.app", W - MARGIN, y - 4f, right)
    }

    /** The brand mark in miniature: a ring with a body riding it. */
    fun drawMark(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = r * 0.16f
            this.color = color
        }
        canvas.drawCircle(cx, cy, r, ring)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        val a = Math.toRadians(-40.0)
        canvas.drawCircle(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat(), r * 0.32f, dot)
    }

    fun hairline(canvas: Canvas, mood: Mood, y: Float, from: Float = MARGIN, to: Float = W - MARGIN) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mood.faint; strokeWidth = 1.5f }
        canvas.drawLine(from, y, to, y, p)
    }

    /** Small-caps label. Returns the baseline it drew at so callers can stack beneath it. */
    fun eyebrow(canvas: Canvas, f: Fonts, text: String, x: Float, y: Float, color: Int, align: Paint.Align = Paint.Align.LEFT): Float {
        val p = textPaint(f.sans, 23f, color, spacing = 0.22f).apply { textAlign = align }
        val available = when (align) {
            Paint.Align.LEFT -> W - MARGIN - x
            Paint.Align.RIGHT -> x - MARGIN
            Paint.Align.CENTER -> 2f * minOf(x - MARGIN, W - MARGIN - x)
        }.coerceAtLeast(1f)
        // Uppercase changes glyph widths: measure the exact string that will be painted.
        canvas.drawText(ellipsize(text.uppercase(), p, available), x, y, p)
        return y
    }

    /** A thin meter: hairline track, accent fill, a bead at the value. */
    fun meter(canvas: Canvas, mood: Mood, x: Float, y: Float, width: Float, value: Float, color: Int = mood.accent) {
        val v = value.coerceIn(0f, 1f)
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = mood.faint; strokeWidth = 2f }
        canvas.drawLine(x, y, x + width, y, track)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            strokeWidth = 3f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(x, y, x + width * v, y, fill)
        canvas.drawCircle(x + width * v, y, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    }

    // ── Type ─────────────────────────────────────────────────────────────────

    fun textPaint(face: Typeface, size: Float, color: Int, spacing: Float = 0f): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = face
            textSize = size
            this.color = color
            letterSpacing = spacing
        }

    fun layout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        spacing: Float = 1.0f,
        maxLines: Int = Int.MAX_VALUE,
    ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(align)
        .setLineSpacing(0f, spacing)
        .setIncludePad(false)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .setBreakStrategy(if (android.os.Build.VERSION.SDK_INT >= 29) {
            android.graphics.text.LineBreaker.BREAK_STRATEGY_HIGH_QUALITY
        } else {
            android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY
        })
        .setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE)
        .build()

    /**
     * The largest size between [maxSize] and [minSize] at which [text] fits [maxHeight]
     * within [maxLines]. At the floor the text is ellipsized rather than overflowing: a
     * card's layout is fixed, and an overdrawn footer is worse than a trimmed sentence.
     */
    fun fit(
        text: CharSequence,
        face: Typeface,
        color: Int,
        width: Int,
        maxHeight: Float,
        maxSize: Float,
        minSize: Float,
        maxLines: Int,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        spacing: Float = 1.0f,
        letterSpacing: Float = 0f,
    ): StaticLayout {
        var size = maxSize
        while (size > minSize) {
            val l = layout(text, textPaint(face, size, color, letterSpacing), width, align, spacing)
            if (l.height <= maxHeight && l.lineCount <= maxLines) return l
            size -= 2f
        }
        val paint = textPaint(face, minSize, color, letterSpacing)
        val lineH = minSize * spacing * 1.18f
        val allowed = minOf(maxLines, (maxHeight / lineH).toInt().coerceAtLeast(1))
        return layout(text, paint, width, align, spacing, allowed)
    }

    /** Draws a layout with its top at [top]; returns the y just below it. */
    fun draw(canvas: Canvas, layout: StaticLayout, x: Float, top: Float): Float {
        canvas.save()
        canvas.translate(x, top)
        layout.draw(canvas)
        canvas.restore()
        return top + layout.height
    }

    fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) end--
        return text.substring(0, end).trimEnd() + "…"
    }

    // ── Copy ─────────────────────────────────────────────────────────────────

    /**
     * Strips the markdown and list furniture model answers arrive with. On a card a stray
     * `**` is the one detail that says "pasted from a chatbot".
     */
    fun plain(text: String): String = text
        .replace(Regex("\\*\\*|__|`"), "")
        .replace(Regex("(?m)^\\s*(#{1,6}|[-*•]|\\d+[.)])\\s+"), "")
        .replace("*", "")
        .replace(Regex("\\s+"), " ")
        .trim()

    /**
     * The line worth enlarging: the first sentence, if it is short enough to be a headline.
     * Returns the headline and whatever follows it.
     */
    fun splitLead(text: String, maxLead: Int = 150): Pair<String, String> {
        val clean = plain(text)
        val end = Regex("[.!?](\\s|$)").find(clean)?.range?.first
        if (end != null && end + 1 <= maxLead && end >= 12) {
            return clean.substring(0, end + 1).trim() to clean.substring(end + 1).trim()
        }
        if (clean.length <= maxLead) return clean to ""
        val cut = clean.lastIndexOf(' ', maxLead).takeIf { it > 40 } ?: maxLead
        return clean.substring(0, cut).trim() + "…" to clean.substring(cut).trim()
    }

    private val SIGN_GLYPHS = mapOf(
        "aries" to "♈", "taurus" to "♉", "gemini" to "♊", "cancer" to "♋",
        "leo" to "♌", "virgo" to "♍", "libra" to "♎", "scorpio" to "♏",
        "sagittarius" to "♐", "capricorn" to "♑", "aquarius" to "♒", "pisces" to "♓",
    )

    /**
     * Zodiac glyph forced to text presentation. Without U+FE0E most Android builds draw the
     * purple emoji tile, which cannot take the card's colour and looks like a sticker.
     */
    fun signGlyph(sign: String?): String =
        SIGN_GLYPHS[sign.orEmpty().trim().lowercase()]?.let { "$it︎" }.orEmpty()

    fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or (alpha.coerceIn(0, 255) shl 24)

    /** Vertical gradient paint, for numerals that need to feel lit rather than flat. */
    fun litInk(paint: Paint, top: Float, bottom: Float, from: Int, to: Int) {
        paint.shader = LinearGradient(0f, top, 0f, bottom, from, to, Shader.TileMode.CLAMP)
    }
}
