package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import com.orbitara.astrology.ui.components.sky.SkyCharts
import com.orbitara.astrology.ui.components.sky.SkyPlate

/**
 * The app's engraved sky, drawn on a plain Canvas for share cards: the real stars and
 * constellation lines around a constellation (Yale Bright Star catalogue), Hevelius's figure for
 * it (1690) placed on its own stars, and the constellation's lines a little stronger. The same
 * print the reader sees behind Today, so a card in a feed looks like the app.
 */
internal object ShareSky {

    private val plates = HashMap<Int, Bitmap>()

    private fun plate(context: Context, id: Int): Bitmap? = synchronized(plates) {
        plates[id] ?: runCatching {
            BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
        }.getOrNull()?.also { plates[id] = it }
    }

    /**
     * Draws [plate] with its left edge at [left], its top at [top], [width] wide. [unit] is one
     * density-independent pixel at card scale (a 1080-wide card is about 2.6 per dp).
     */
    fun draw(
        canvas: Canvas,
        context: Context,
        plate: SkyPlate,
        left: Float,
        top: Float,
        width: Float,
        ink: Int,
        dark: Boolean,
        intensity: Float = 1f,
        unit: Float = 2.6f,
    ) {
        val chart = SkyCharts.loadNow(context)[plate.key] ?: return
        val k = intensity.coerceIn(0f, 1.6f)
        fun x(u: Float) = left + u * width
        fun y(v: Float) = top + v * width

        // 1. The rest of the sky.
        val field = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            strokeWidth = 0.7f * unit
            alpha = (255 * (if (dark) 0.15f else 0.13f) * k).toInt().coerceIn(0, 255)
        }
        val l = chart.lines
        var i = 0
        while (i + 3 < l.size) {
            canvas.drawLine(x(l[i]), y(l[i + 1]), x(l[i + 2]), y(l[i + 3]), field)
            i += 4
        }

        // 2. The engraving, tinted to the ink.
        plate(context, if (dark) plate.night else plate.day)?.let { image ->
            val h = width * image.height / image.width
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN)
                alpha = (255 * (if (dark) 0.24f else 0.27f) * k).toInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(image, null, RectF(left, top, left + width, top + h), paint)
        }

        // 3. The constellation's own lines.
        val own = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            strokeWidth = 1.1f * unit
            strokeCap = Paint.Cap.ROUND
            alpha = (255 * (if (dark) 0.44f else 0.40f) * k).toInt().coerceIn(0, 255)
        }
        val o = chart.own
        var j = 0
        while (j + 3 < o.size) {
            canvas.drawLine(x(o[j]), y(o[j + 1]), x(o[j + 2]), y(o[j + 3]), own)
            j += 4
        }

        // 4. Stars, sized and lit by magnitude.
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
        val s = chart.stars
        var n = 0
        while (n + 2 < s.size) {
            val m = s[n + 2]
            val r = maxOf(0.55f, (5.6f - m) * 0.42f) * unit
            star.alpha = (255 * (0.30f + 0.45f * ((5.2f - m) / 4f).coerceIn(0f, 1f)) * k).toInt().coerceIn(0, 255)
            canvas.drawCircle(x(s[n]), y(s[n + 1]), r, star)
            n += 3
        }
    }
}
