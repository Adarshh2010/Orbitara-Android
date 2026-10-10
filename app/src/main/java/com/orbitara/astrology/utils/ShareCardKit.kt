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
     * A card's stock. Every mood shares the obsidian base and ivory ink; what changes is the
     * light behind it and the single accent, so a love card and a tarot card are visibly
     * siblings rather than four themes.
     */
    data class Mood(
        val base: Int,
        val glow: Int,
        val accent: Int,
        val ink: Int = 0xFFF5EFE6.toInt(),
        val muted: Int = 0xFF9C958A.toInt(),
        val faint: Int = 0x2EF5EFE6,
    )

    val Night = Mood(base = 0xFF09090D.toInt(), glow = 0xFF2B2740.toInt(), accent = 0xFFC8A96E.toInt())
    val Tarot = Mood(base = 0xFF0B0910.toInt(), glow = 0xFF35234A.toInt(), accent = 0xFFC8A96E.toInt())
    val Love = Mood(base = 0xFF0D090B.toInt(), glow = 0xFF46202B.toInt(), accent = 0xFFE2A897.toInt())
    val Ember = Mood(base = 0xFF0D0A08.toInt(), glow = 0xFF4A2C12.toInt(), accent = 0xFFE9AD62.toInt())

    class Fonts(val display: Typeface, val sans: Typeface, val mark: Typeface)

    @Volatile private var cachedFonts: Fonts? = null

    fun fonts(context: Context): Fonts = cachedFonts ?: Fonts(
        display = font(context, R.font.cormorantgaramond_regular, Typeface.SERIF),
        sans = font(context, R.font.dmsans_regular, Typeface.SANS_SERIF),
        mark = font(context, R.font.cinzel_regular, Typeface.SERIF),
    ).also { cachedFonts = it }

    private fun font(context: Context, id: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: fallback

    fun newCard(): Pair<Bitmap, Canvas> {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        return bitmap to Canvas(bitmap)
    }

    // ── Stock ────────────────────────────────────────────────────────────────

    /**
     * Base, light, orbit, dust, grain, vignette — in that order.
     *
     * [seed] keeps the texture deterministic per card type, so the same reading shared twice
     * is the same image, and different card types don't wear an identical star pattern.
     */
    fun paintStock(canvas: Canvas, mood: Mood, seed: Long) {
        canvas.drawColor(mood.base)

        // Key light, upper right; a weaker fill low left. Two lights read as a lit object;
        // one centred glow reads as a template.
        radial(canvas, W * 0.82f, H * 0.16f, W * 1.05f, withAlpha(mood.glow, 235))
        radial(canvas, W * 0.05f, H * 0.92f, W * 0.85f, withAlpha(mood.glow, 120))

        drawOrbit(canvas, mood, seed)

        val rng = java.util.Random(seed)
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        repeat(64) {
            val r = 0.7f + rng.nextFloat() * rng.nextFloat() * 2.2f
            star.alpha = 26 + rng.nextInt(120)
            canvas.drawCircle(rng.nextFloat() * W, rng.nextFloat() * H, r, star)
        }
        // A handful of brighter stars with a soft halo: the eye needs a few points of
        // emphasis or the dust reads as noise.
        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            maskFilter = BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL)
        }
        repeat(5) {
            val x = rng.nextFloat() * W
            val y = rng.nextFloat() * H
            halo.alpha = 70
            canvas.drawCircle(x, y, 5f, halo)
            star.alpha = 220
            canvas.drawCircle(x, y, 1.8f, star)
        }

        drawGrain(canvas, seed)

        val vignette = Paint().apply {
            shader = RadialGradient(
                W / 2f, H * 0.46f, H * 0.78f,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, 0xA6000000.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), vignette)
    }

    private fun radial(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, r, intArrayOf(color, withAlpha(color, 0)), null, Shader.TileMode.CLAMP)
        }
        canvas.drawCircle(cx, cy, r, p)
    }

    /**
     * The signature: one tilted orbit, mostly off-canvas, with a single body on it. It is the
     * brand mark at architectural scale, and it is what makes a card recognisable as ours in a
     * feed when the wordmark is too small to read.
     */
    private fun drawOrbit(canvas: Canvas, mood: Mood, seed: Long) {
        val cx = W * 0.70f
        val cy = H * 0.40f
        val rx = W * 0.98f
        val ry = W * 0.40f
        val tilt = -22f
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = mood.accent
            strokeWidth = 1.6f
            alpha = 46
        }
        canvas.save()
        canvas.rotate(tilt, cx, cy)
        canvas.drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), line)
        line.alpha = 22
        line.strokeWidth = 1.2f
        canvas.drawOval(RectF(cx - rx * 0.74f, cy - ry * 0.74f, cx + rx * 0.74f, cy + ry * 0.74f), line)
        canvas.restore()

        // Body on the outer orbit, placed by seed so each card type carries it somewhere new.
        val theta = Math.toRadians(200.0 + (seed % 7) * 9.0)
        val ex = (rx * cos(theta)).toFloat()
        val ey = (ry * sin(theta)).toFloat()
        val rad = Math.toRadians(tilt.toDouble())
        val bx = cx + (ex * cos(rad) - ey * sin(rad)).toFloat()
        val by = cy + (ex * sin(rad) + ey * cos(rad)).toFloat()
        if (bx in 40f..(W - 40f) && by in 40f..(H - 40f)) {
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mood.accent
                alpha = 90
                maskFilter = BlurMaskFilter(22f, BlurMaskFilter.Blur.NORMAL)
            }
            canvas.drawCircle(bx, by, 16f, glow)
            val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = mood.accent }
            canvas.drawCircle(bx, by, 7f, body)
        }
    }

    /**
     * Film grain. Flat digital gradients are the single loudest tell of a generated image;
     * a few percent of monochrome noise makes the stock read as printed.
     */
    private fun drawGrain(canvas: Canvas, seed: Long) {
        val rng = java.util.Random(seed * 31 + 7)
        val count = 22_000
        val light = FloatArray(count)
        val dark = FloatArray(count)
        for (i in 0 until count step 2) {
            light[i] = rng.nextFloat() * W; light[i + 1] = rng.nextFloat() * H
            dark[i] = rng.nextFloat() * W; dark[i + 1] = rng.nextFloat() * H
        }
        val p = Paint().apply { strokeWidth = 1.6f }
        p.color = Color.WHITE; p.alpha = 13
        canvas.drawPoints(light, p)
        p.color = Color.BLACK; p.alpha = 40
        canvas.drawPoints(dark, p)
    }

    // ── Frame ────────────────────────────────────────────────────────────────

    /** Masthead: the orbit mark and wordmark left, a small-caps context label right. */
    fun masthead(canvas: Canvas, f: Fonts, mood: Mood, label: String) {
        val y = SAFE_TOP + 52f
        drawMark(canvas, MARGIN + 13f, y - 11f, 13f, mood.accent)
        val word = textPaint(f.mark, 30f, mood.accent, spacing = 0.34f)
        canvas.drawText("ORBITARA", MARGIN + 42f, y, word)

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
        canvas.drawText(text.uppercase(), x, y, p)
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
