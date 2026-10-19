package com.orbitara.astrology.utils

import android.graphics.*
import kotlin.math.*

/** Original vector artwork: no network, stock licences, or private birth data required. */
internal object ShareArtwork {
    /** An engraved celestial bloom, composed of orbit petals and a luminous eclipse. */
    fun bloom(canvas: Canvas, cx: Float, cy: Float, radius: Float, accent: Int, seed: Long = 0) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(cx, cy, radius * 1.25f,
            intArrayOf(ShareCardKit.withAlpha(accent, 52), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 1.25f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = radius / 230f
        p.color = ShareCardKit.withAlpha(accent, 95)
        repeat(16) { i ->
            canvas.save()
            canvas.rotate(i * 22.5f + (seed % 30), cx, cy)
            canvas.drawOval(RectF(cx - radius, cy - radius * .32f, cx + radius, cy + radius * .32f), p)
            canvas.restore()
        }
        p.color = ShareCardKit.withAlpha(accent, 150)
        canvas.drawCircle(cx, cy, radius * .46f, p)
        canvas.drawCircle(cx, cy, radius * 1.06f, p)
        repeat(72) { i ->
            val a = i * Math.PI / 36
            val r = radius * if (i % 6 == 0) 1.12f else 1.09f
            canvas.drawLine(cx + cos(a).toFloat() * radius * 1.06f, cy + sin(a).toFloat() * radius * 1.06f,
                cx + cos(a).toFloat() * r, cy + sin(a).toFloat() * r, p)
        }
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(cx - radius * .12f, cy - radius * .12f, radius * .53f,
            intArrayOf(0xFFFAE4BD.toInt(), accent, 0xFF15111F.toInt()), floatArrayOf(0f, .3f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * .37f, p)
        p.shader = null
        p.color = 0xFF17121E.toInt()
        canvas.drawCircle(cx + radius * .12f, cy - radius * .07f, radius * .32f, p)
        p.color = ShareCardKit.withAlpha(accent, 220)
        repeat(5) { i ->
            val a = (i * 72 + 20) * Math.PI / 180
            val x = cx + cos(a).toFloat() * radius * 1.22f
            val y = cy + sin(a).toFloat() * radius * 1.22f
            val path = Path().apply {
                moveTo(x, y - 12); lineTo(x + 3, y - 3); lineTo(x + 12, y)
                lineTo(x + 3, y + 3); lineTo(x, y + 12); lineTo(x - 3, y + 3)
                lineTo(x - 12, y); lineTo(x - 3, y - 3); close()
            }
            canvas.drawPath(path, p)
        }
    }
}

enum class ShareFormat(val label: String, val ratio: Float) {
    STORY("Story · 9:16", 9f / 16f), POST("Post · 4:5", 4f / 5f);

    /** All renderers keep their text inside y=250..1580. Preserve that entire safe band. */
    fun apply(source: Bitmap): Bitmap = when (this) {
        STORY -> source
        POST -> {
            require(source.width == 1080 && source.height == 1920)
            Bitmap.createBitmap(source, 0, 240, 1080, 1350)
        }
    }
}
