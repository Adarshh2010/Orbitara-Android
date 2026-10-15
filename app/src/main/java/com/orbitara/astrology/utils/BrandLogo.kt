package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import com.orbitara.astrology.R

/**
 * The real Orbitara logo (drawable-nodpi/orbitara_logo_white.png, cut from the approved logo
 * file) for everything drawn on a plain Canvas: printed charts and report PDFs. Loaded once at
 * app start; a 320x248 PNG, so the cost is nothing measurable.
 */
object BrandLogo {
    @Volatile
    private var bitmap: Bitmap? = null

    fun prepare(context: Context) {
        if (bitmap != null) return
        bitmap = runCatching { BitmapFactory.decodeResource(context.resources, R.drawable.orbitara_logo_white) }.getOrNull()
    }

    /** Draws the logo tinted [color], fitted into a [box]-sized square centred on ([cx], [cy]). */
    fun draw(canvas: Canvas, cx: Float, cy: Float, box: Float, color: Int) {
        val bmp = bitmap ?: return
        val scale = box / maxOf(bmp.width, bmp.height)
        val w = bmp.width * scale
        val h = bmp.height * scale
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(bmp, null, RectF(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f), paint)
    }
}
