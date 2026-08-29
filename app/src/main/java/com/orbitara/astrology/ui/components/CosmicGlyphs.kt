package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Premium, bespoke vector glyphs for the planetary bodies.
 * Drawn purely in Compose Canvas to ensure crisp rendering at any size without relying on external fonts or SVGs.
 */
@Composable
fun CosmicGlyph(
    planetName: String,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    strokeWidth: Float = 4f,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        val path = Path()

        when (planetName.lowercase()) {
            "sun" -> {
                drawCircle(color, radius = w * 0.35f, center = center, style = style)
                drawCircle(color, radius = strokeWidth * 0.7f, center = center)
            }
            "moon" -> {
                path.moveTo(w * 0.6f, h * 0.15f)
                path.cubicTo(w * 0.1f, h * 0.15f, w * 0.1f, h * 0.85f, w * 0.6f, h * 0.85f)
                path.cubicTo(w * 0.4f, h * 0.7f, w * 0.4f, h * 0.3f, w * 0.6f, h * 0.15f)
                drawPath(path, color, style = style)
            }
            "mercury" -> {
                path.moveTo(w * 0.25f, h * 0.25f)
                path.quadraticBezierTo(w * 0.5f, h * 0.5f, w * 0.75f, h * 0.25f)
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.3f, h * 0.35f, w * 0.7f, h * 0.7f))
                path.moveTo(w * 0.5f, h * 0.7f)
                path.lineTo(w * 0.5f, h * 0.95f)
                path.moveTo(w * 0.35f, h * 0.85f)
                path.lineTo(w * 0.65f, h * 0.85f)
                drawPath(path, color, style = style)
            }
            "venus" -> {
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.3f, h * 0.15f, w * 0.7f, h * 0.55f))
                path.moveTo(w * 0.5f, h * 0.55f)
                path.lineTo(w * 0.5f, h * 0.95f)
                path.moveTo(w * 0.35f, h * 0.75f)
                path.lineTo(w * 0.65f, h * 0.75f)
                drawPath(path, color, style = style)
            }
            "mars" -> {
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.2f, h * 0.4f, w * 0.65f, h * 0.85f))
                path.moveTo(w * 0.6f, h * 0.45f)
                path.lineTo(w * 0.85f, h * 0.2f)
                path.moveTo(w * 0.65f, h * 0.2f)
                path.lineTo(w * 0.85f, h * 0.2f)
                path.lineTo(w * 0.85f, h * 0.4f)
                drawPath(path, color, style = style)
            }
            "jupiter" -> {
                path.moveTo(w * 0.2f, h * 0.3f)
                path.quadraticBezierTo(w * 0.6f, h * 0.2f, w * 0.5f, h * 0.6f)
                path.quadraticBezierTo(w * 0.3f, h * 0.8f, w * 0.2f, h * 0.6f)
                path.moveTo(w * 0.7f, h * 0.15f)
                path.lineTo(w * 0.7f, h * 0.9f)
                path.moveTo(w * 0.45f, h * 0.5f)
                path.lineTo(w * 0.85f, h * 0.5f)
                drawPath(path, color, style = style)
            }
            "saturn" -> {
                path.moveTo(w * 0.4f, h * 0.15f)
                path.lineTo(w * 0.4f, h * 0.7f)
                path.moveTo(w * 0.2f, h * 0.3f)
                path.lineTo(w * 0.6f, h * 0.3f)
                path.moveTo(w * 0.4f, h * 0.7f)
                path.quadraticBezierTo(w * 0.75f, h * 0.8f, w * 0.75f, h * 0.5f)
                path.quadraticBezierTo(w * 0.7f, h * 0.3f, w * 0.9f, h * 0.4f)
                drawPath(path, color, style = style)
            }
            "uranus" -> {
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.35f, h * 0.65f, w * 0.65f, h * 0.95f))
                path.moveTo(w * 0.5f, h * 0.65f)
                path.lineTo(w * 0.5f, h * 0.1f)
                path.moveTo(w * 0.25f, h * 0.35f)
                path.lineTo(w * 0.75f, h * 0.35f)
                path.moveTo(w * 0.25f, h * 0.15f)
                path.lineTo(w * 0.25f, h * 0.55f)
                path.moveTo(w * 0.75f, h * 0.15f)
                path.lineTo(w * 0.75f, h * 0.55f)
                drawPath(path, color, style = style)
            }
            "neptune" -> {
                path.moveTo(w * 0.2f, h * 0.2f)
                path.quadraticBezierTo(w * 0.2f, h * 0.6f, w * 0.5f, h * 0.6f)
                path.quadraticBezierTo(w * 0.8f, h * 0.6f, w * 0.8f, h * 0.2f)
                path.moveTo(w * 0.5f, h * 0.15f)
                path.lineTo(w * 0.5f, h * 0.95f)
                path.moveTo(w * 0.3f, h * 0.75f)
                path.lineTo(w * 0.7f, h * 0.75f)
                drawPath(path, color, style = style)
            }
            "pluto" -> {
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.35f, h * 0.15f, w * 0.65f, h * 0.45f))
                path.moveTo(w * 0.25f, h * 0.3f)
                path.quadraticBezierTo(w * 0.5f, h * 0.65f, w * 0.75f, h * 0.3f)
                path.moveTo(w * 0.5f, h * 0.5f)
                path.lineTo(w * 0.5f, h * 0.95f)
                path.moveTo(w * 0.3f, h * 0.8f)
                path.lineTo(w * 0.7f, h * 0.8f)
                drawPath(path, color, style = style)
            }
            "rahu" -> {
                path.moveTo(w * 0.2f, h * 0.8f)
                path.quadraticBezierTo(w * 0.5f, h * 0.4f, w * 0.8f, h * 0.8f)
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.15f, h * 0.75f, w * 0.25f, h * 0.85f))
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.75f, h * 0.75f, w * 0.85f, h * 0.85f))
                drawPath(path, color, style = style)
            }
            "ketu" -> {
                path.moveTo(w * 0.2f, h * 0.2f)
                path.quadraticBezierTo(w * 0.5f, h * 0.6f, w * 0.8f, h * 0.2f)
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.15f, h * 0.15f, w * 0.25f, h * 0.25f))
                path.addOval(androidx.compose.ui.geometry.Rect(w * 0.75f, h * 0.15f, w * 0.85f, h * 0.25f))
                drawPath(path, color, style = style)
            }
            else -> {
                drawCircle(color, radius = w * 0.3f, center = center, style = style)
            }
        }
    }
}
