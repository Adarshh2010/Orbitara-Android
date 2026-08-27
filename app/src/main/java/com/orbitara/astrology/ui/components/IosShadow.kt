package com.orbitara.astrology.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.CosmicRadius

fun Modifier.iosShadow(
    color: Color = Color.Black.copy(alpha = 0.2f),
    borderRadius: Dp = CosmicRadius.Medium.dp,
    blurRadius: Dp = 12.dp,
    offsetY: Dp = 6.dp,
    offsetX: Dp = 0.dp,
    spread: Dp = 0.dp
) = this.drawWithCache {
    val paint = Paint()
    val frameworkPaint = paint.asFrameworkPaint()
    frameworkPaint.color = Color.Transparent.toArgb()
    frameworkPaint.setShadowLayer(
        blurRadius.toPx(),
        offsetX.toPx(),
        offsetY.toPx(),
        color.toArgb()
    )

    val leftPixel = -spread.toPx()
    val topPixel = -spread.toPx()
    val radiusXPx = borderRadius.toPx()

    onDrawBehind {
        val rightPixel = size.width + spread.toPx()
        val bottomPixel = size.height + spread.toPx()

        drawIntoCanvas { canvas ->
            canvas.drawRoundRect(
                left = leftPixel,
                top = topPixel,
                right = rightPixel,
                bottom = bottomPixel,
                radiusX = radiusXPx,
                radiusY = radiusXPx,
                paint = paint
            )
        }
    }
}
