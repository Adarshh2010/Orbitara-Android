package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory

/**
 * Bespoke Architectural Vector Zodiac Glyphs.
 *
 * Replaces system-dependent Unicode characters (♈, ♉, etc.) with custom-crafted,
 * resolution-independent vector paths inspired by luxury horology and esoteric manuscripts.
 */
fun DrawScope.drawZodiacGlyph(
    signName: String,
    center: Offset,
    size: Float,
    color: Color,
    strokeWidth: Float
) {
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val left = center.x - size / 2f
    val top = center.y - size / 2f

    withTransform({
        translate(left, top)
    }) {
        when (signName.lowercase().trim()) {
            "aries" -> drawAries(size, size, color, stroke)
            "taurus" -> drawTaurus(size, size, color, stroke)
            "gemini" -> drawGemini(size, size, color, stroke)
            "cancer" -> drawCancer(size, size, color, stroke)
            "leo" -> drawLeo(size, size, color, stroke)
            "virgo" -> drawVirgo(size, size, color, stroke)
            "libra" -> drawLibra(size, size, color, stroke)
            "scorpio" -> drawScorpio(size, size, color, stroke)
            "sagittarius" -> drawSagittarius(size, size, color, stroke)
            "capricorn" -> drawCapricorn(size, size, color, stroke)
            "aquarius" -> drawAquarius(size, size, color, stroke)
            "pisces" -> drawPisces(size, size, color, stroke)
            else -> drawAries(size, size, color, stroke)
        }
    }
}
@Composable
fun ZodiacVectorGlyph(
    signName: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    tint: Color = AccentGold,
    strokeWidth: Dp = 2.dp,
    showGlow: Boolean = false,
    glowColor: Color = AccentGold.copy(alpha = 0.35f)
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val strokePx = strokeWidth.toPx()

            if (showGlow) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor, Color.Transparent),
                        center = Offset(w / 2f, h / 2f),
                        radius = w * 0.75f
                    )
                )
            }

            val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

            when (signName.lowercase().trim()) {
                "aries" -> drawAries(w, h, tint, stroke)
                "taurus" -> drawTaurus(w, h, tint, stroke)
                "gemini" -> drawGemini(w, h, tint, stroke)
                "cancer" -> drawCancer(w, h, tint, stroke)
                "leo" -> drawLeo(w, h, tint, stroke)
                "virgo" -> drawVirgo(w, h, tint, stroke)
                "libra" -> drawLibra(w, h, tint, stroke)
                "scorpio" -> drawScorpio(w, h, tint, stroke)
                "sagittarius" -> drawSagittarius(w, h, tint, stroke)
                "capricorn" -> drawCapricorn(w, h, tint, stroke)
                "aquarius" -> drawAquarius(w, h, tint, stroke)
                "pisces" -> drawPisces(w, h, tint, stroke)
                else -> drawAries(w, h, tint, stroke)
            }
        }
    }
}

private fun DrawScope.drawAries(w: Float, h: Float, color: Color, stroke: Stroke) {
    // Central stem splitting into dual curling horns
    val path = Path().apply {
        moveTo(w * 0.5f, h * 0.88f)
        lineTo(w * 0.5f, h * 0.40f)
        cubicTo(w * 0.45f, h * 0.22f, w * 0.28f, h * 0.18f, w * 0.18f, h * 0.26f)
        cubicTo(w * 0.10f, h * 0.35f, w * 0.12f, h * 0.48f, w * 0.22f, h * 0.52f)
    }
    val rightHorn = Path().apply {
        moveTo(w * 0.5f, h * 0.40f)
        cubicTo(w * 0.55f, h * 0.22f, w * 0.72f, h * 0.18f, w * 0.82f, h * 0.26f)
        cubicTo(w * 0.90f, h * 0.35f, w * 0.88f, h * 0.48f, w * 0.78f, h * 0.52f)
    }
    drawPath(path, color, style = stroke)
    drawPath(rightHorn, color, style = stroke)
}

private fun DrawScope.drawTaurus(w: Float, h: Float, color: Color, stroke: Stroke) {
    // Base circle
    val headRadius = w * 0.26f
    val headCenter = Offset(w * 0.5f, h * 0.62f)
    drawCircle(color, radius = headRadius, center = headCenter, style = stroke)

    // Horns crescent on top
    val horns = Path().apply {
        moveTo(w * 0.22f, h * 0.20f)
        cubicTo(w * 0.30f, h * 0.42f, w * 0.70f, h * 0.42f, w * 0.78f, h * 0.20f)
    }
    drawPath(horns, color, style = stroke)
}

private fun DrawScope.drawGemini(w: Float, h: Float, color: Color, stroke: Stroke) {
    val path = Path().apply {
        // Top horizontal beam
        moveTo(w * 0.20f, h * 0.20f)
        cubicTo(w * 0.40f, h * 0.26f, w * 0.60f, h * 0.26f, w * 0.80f, h * 0.20f)
        // Bottom horizontal beam
        moveTo(w * 0.20f, h * 0.80f)
        cubicTo(w * 0.40f, h * 0.74f, w * 0.60f, h * 0.74f, w * 0.80f, h * 0.80f)
        // Left pillar
        moveTo(w * 0.38f, h * 0.23f)
        lineTo(w * 0.38f, h * 0.77f)
        // Right pillar
        moveTo(w * 0.62f, h * 0.23f)
        lineTo(w * 0.62f, h * 0.77f)
    }
    drawPath(path, color, style = stroke)
}

private fun DrawScope.drawCancer(w: Float, h: Float, color: Color, stroke: Stroke) {
    // Two interlocking spiral seeds (69)
    val r = w * 0.14f
    drawCircle(color, radius = r, center = Offset(w * 0.34f, h * 0.38f), style = stroke)
    drawCircle(color, radius = r, center = Offset(w * 0.66f, h * 0.62f), style = stroke)

    val topArm = Path().apply {
        moveTo(w * 0.34f, h * 0.24f)
        cubicTo(w * 0.62f, h * 0.24f, w * 0.78f, h * 0.36f, w * 0.78f, h * 0.46f)
    }
    val bottomArm = Path().apply {
        moveTo(w * 0.66f, h * 0.76f)
        cubicTo(w * 0.38f, h * 0.76f, w * 0.22f, h * 0.64f, w * 0.22f, h * 0.54f)
    }
    drawPath(topArm, color, style = stroke)
    drawPath(bottomArm, color, style = stroke)
}

private fun DrawScope.drawLeo(w: Float, h: Float, color: Color, stroke: Stroke) {
    // Left eye circle
    val eyeR = w * 0.12f
    val eyeCenter = Offset(w * 0.28f, h * 0.64f)
    drawCircle(color, radius = eyeR, center = eyeCenter, style = stroke)

    val mane = Path().apply {
        moveTo(w * 0.28f, h * 0.52f)
        cubicTo(w * 0.28f, h * 0.20f, w * 0.60f, h * 0.16f, w * 0.68f, h * 0.36f)
        cubicTo(w * 0.74f, h * 0.52f, w * 0.64f, h * 0.82f, w * 0.84f, h * 0.80f)
    }
    drawPath(mane, color, style = stroke)
}

private fun DrawScope.drawVirgo(w: Float, h: Float, color: Color, stroke: Stroke) {
    val path = Path().apply {
        // Triple arches of Maiden
        moveTo(w * 0.16f, h * 0.75f)
        cubicTo(w * 0.16f, h * 0.30f, w * 0.36f, h * 0.30f, w * 0.36f, h * 0.75f)
        moveTo(w * 0.36f, h * 0.45f)
        cubicTo(w * 0.36f, h * 0.30f, w * 0.56f, h * 0.30f, w * 0.56f, h * 0.75f)
        moveTo(w * 0.56f, h * 0.45f)
        cubicTo(w * 0.56f, h * 0.30f, w * 0.74f, h * 0.30f, w * 0.74f, h * 0.62f)
        // Inward cross-loop loop
        cubicTo(w * 0.74f, h * 0.88f, w * 0.52f, h * 0.88f, w * 0.62f, h * 0.66f)
        lineTo(w * 0.84f, h * 0.90f)
    }
    drawPath(path, color, style = stroke)
}

private fun DrawScope.drawLibra(w: Float, h: Float, color: Color, stroke: Stroke) {
    // Upper arch
    val arch = Path().apply {
        moveTo(w * 0.16f, h * 0.48f)
        lineTo(w * 0.34f, h * 0.48f)
        cubicTo(w * 0.36f, h * 0.26f, w * 0.64f, h * 0.26f, w * 0.66f, h * 0.48f)
        lineTo(w * 0.84f, h * 0.48f)
    }
    // Bottom straight baseline
    val base = Path().apply {
        moveTo(w * 0.16f, h * 0.74f)
        lineTo(w * 0.84f, h * 0.74f)
    }
    drawPath(arch, color, style = stroke)
    drawPath(base, color, style = stroke)
}

private fun DrawScope.drawScorpio(w: Float, h: Float, color: Color, stroke: Stroke) {
    val path = Path().apply {
        // Triple arches
        moveTo(w * 0.16f, h * 0.75f)
        cubicTo(w * 0.16f, h * 0.30f, w * 0.36f, h * 0.30f, w * 0.36f, h * 0.75f)
        moveTo(w * 0.36f, h * 0.45f)
        cubicTo(w * 0.36f, h * 0.30f, w * 0.56f, h * 0.30f, w * 0.56f, h * 0.75f)
        moveTo(w * 0.56f, h * 0.45f)
        cubicTo(w * 0.56f, h * 0.30f, w * 0.76f, h * 0.30f, w * 0.76f, h * 0.68f)
        // Stinger arrow tail
        lineTo(w * 0.88f, h * 0.78f)
    }
    // Arrow barb
    val arrow = Path().apply {
        moveTo(w * 0.80f, h * 0.78f)
        lineTo(w * 0.88f, h * 0.78f)
        lineTo(w * 0.88f, h * 0.68f)
    }
    drawPath(path, color, style = stroke)
    drawPath(arrow, color, style = stroke)
}

private fun DrawScope.drawSagittarius(w: Float, h: Float, color: Color, stroke: Stroke) {
    // Ascending diagonal arrow
    val arrow = Path().apply {
        moveTo(w * 0.22f, h * 0.78f)
        lineTo(w * 0.78f, h * 0.22f)
        // Arrow head
        moveTo(w * 0.56f, h * 0.22f)
        lineTo(w * 0.78f, h * 0.22f)
        lineTo(w * 0.78f, h * 0.44f)
        // Crossbar
        moveTo(w * 0.36f, h * 0.46f)
        lineTo(w * 0.54f, h * 0.64f)
    }
    drawPath(arrow, color, style = stroke)
}

private fun DrawScope.drawCapricorn(w: Float, h: Float, color: Color, stroke: Stroke) {
    val path = Path().apply {
        // V-crest
        moveTo(w * 0.18f, h * 0.32f)
        lineTo(w * 0.34f, h * 0.72f)
        lineTo(w * 0.52f, h * 0.32f)
        // Looping aquatic tail
        cubicTo(w * 0.65f, h * 0.32f, w * 0.74f, h * 0.48f, w * 0.68f, h * 0.65f)
        cubicTo(w * 0.62f, h * 0.82f, w * 0.48f, h * 0.80f, w * 0.48f, h * 0.68f)
        cubicTo(w * 0.48f, h * 0.54f, w * 0.84f, h * 0.56f, w * 0.84f, h * 0.78f)
    }
    drawPath(path, color, style = stroke)
}

private fun DrawScope.drawAquarius(w: Float, h: Float, color: Color, stroke: Stroke) {
    // Dual undulating waves
    val wave1 = Path().apply {
        moveTo(w * 0.16f, h * 0.40f)
        lineTo(w * 0.32f, h * 0.28f)
        lineTo(w * 0.48f, h * 0.40f)
        lineTo(w * 0.64f, h * 0.28f)
        lineTo(w * 0.80f, h * 0.40f)
        lineTo(w * 0.88f, h * 0.34f)
    }
    val wave2 = Path().apply {
        moveTo(w * 0.16f, h * 0.68f)
        lineTo(w * 0.32f, h * 0.56f)
        lineTo(w * 0.48f, h * 0.68f)
        lineTo(w * 0.64f, h * 0.56f)
        lineTo(w * 0.80f, h * 0.68f)
        lineTo(w * 0.88f, h * 0.62f)
    }
    drawPath(wave1, color, style = stroke)
    drawPath(wave2, color, style = stroke)
}

private fun DrawScope.drawPisces(w: Float, h: Float, color: Color, stroke: Stroke) {
    val leftFish = Path().apply {
        moveTo(w * 0.34f, h * 0.20f)
        cubicTo(w * 0.18f, h * 0.36f, w * 0.18f, h * 0.64f, w * 0.34f, h * 0.80f)
    }
    val rightFish = Path().apply {
        moveTo(w * 0.66f, h * 0.20f)
        cubicTo(w * 0.82f, h * 0.36f, w * 0.82f, h * 0.64f, w * 0.66f, h * 0.80f)
    }
    val cord = Path().apply {
        moveTo(w * 0.18f, h * 0.50f)
        lineTo(w * 0.82f, h * 0.50f)
    }
    drawPath(leftFish, color, style = stroke)
    drawPath(rightFish, color, style = stroke)
    drawPath(cord, color, style = stroke)
}
