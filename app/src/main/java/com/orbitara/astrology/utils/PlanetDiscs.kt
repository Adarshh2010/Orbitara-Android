package com.orbitara.astrology.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF

/**
 * Small still pictures of the real bodies, for the chart wheels: NASA surface maps lit from the
 * upper left, the full Moon, Saturn with its rings. The points with no body to show (the nodes,
 * Pluto, Chiron) keep their signs.
 */
object PlanetDiscs {
    private val names = setOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn", "uranus", "neptune")

    @Volatile private var cache: Map<String, Bitmap>? = null

    fun has(name: String): Boolean = name.trim().lowercase() in names

    /** Loads once, about 80 KB in all. Safe to call from any thread. */
    fun load(context: Context): Map<String, Bitmap> = cache ?: synchronized(this) {
        cache ?: names.mapNotNull { n ->
            runCatching {
                context.assets.open("planets/disc/$n.webp").use { BitmapFactory.decodeStream(it) }
            }.getOrNull()?.let { n to it }
        }.toMap().also { if (it.isNotEmpty()) cache = it }
    }

    /** How wide the picture lands, in disc widths: Saturn's rings take half a disc more, its globe a little less. */
    fun width(name: String): Float = if (name.trim().lowercase() == "saturn") 1.5f else 1f

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Draws [name] as a disc of [radius] centred on x, y (Saturn's rings reach [width] times further). False when there is no picture for it. */
    fun draw(canvas: Canvas, discs: Map<String, Bitmap>, name: String, x: Float, y: Float, radius: Float, alpha: Int = 255): Boolean {
        val key = name.trim().lowercase()
        val bmp = discs[key] ?: return false
        val r = radius * width(key)
        synchronized(paint) {
            paint.alpha = alpha.coerceIn(0, 255)
            canvas.drawBitmap(bmp, null, RectF(x - r, y - r, x + r, y + r), paint)
        }
        return true
    }
}
