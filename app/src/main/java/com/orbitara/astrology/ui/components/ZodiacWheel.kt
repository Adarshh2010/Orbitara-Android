package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.data.zodiacSigns
import com.orbitara.astrology.theme.*
import kotlin.math.*

@Composable
fun ZodiacWheel(
    onSignSelected: (ZodiacSign) -> Unit,
    modifier: Modifier = Modifier,
) {
    var rotationAngle by remember { mutableStateOf(0f) }
    val animatedRotation = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    // Calculate current selected sign based on rotation angle (pointing to the top / 270 deg)
    val selectedIndex = remember(rotationAngle) {
        // Normalise angle to 0..360
        val normalized = (rotationAngle % 360f + 360f) % 360f
        // The top is 270 degrees. To align 0 degrees (Aries) at the top,
        // we offset by 90 degrees or map accordingly.
        // Each sector is 30 degrees (360 / 12).
        val segmentWidth = 30f
        // Offset rotation so Aries is at the top when rotation is 0
        val targetAngle = (270f - normalized + 360f) % 360f
        val index = (targetAngle / segmentWidth).roundToInt() % 12
        index.coerceIn(0, 11)
    }

    val currentSign = zodiacSigns[selectedIndex]

    LaunchedEffect(currentSign) {
        onSignSelected(currentSign)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(260.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            // Calculate angle relative to center of the wheel
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val currentPos = change.position
                            val prevPos = currentPos - dragAmount

                            val currentAngle = atan2(currentPos.y - centerY, currentPos.x - centerX)
                            val prevAngle = atan2(prevPos.y - centerY, prevPos.x - centerX)

                            val angleDiff = Math.toDegrees((currentAngle - prevAngle).toDouble()).toFloat()
                            rotationAngle += angleDiff
                        }
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // 1. Draw outer wheel border
                drawCircle(
                    color = SeparatorColor.copy(alpha = 0.4f),
                    radius = radius - 8.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 2. Draw inner dial ring
                drawCircle(
                    color = AccentIvory.copy(alpha = 0.1f),
                    radius = radius - 45.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 3. Draw radial division lines and symbols
                zodiacSigns.forEachIndexed { index, sign ->
                    val angleDeg = index * 30f + rotationAngle
                    val angleRad = Math.toRadians(angleDeg.toDouble()).toFloat()

                    // Radial divider line
                    val lineStartX = center.x + (radius - 45.dp.toPx()) * cos(angleRad)
                    val lineStartY = center.y + (radius - 45.dp.toPx()) * sin(angleRad)
                    val lineEndX = center.x + (radius - 8.dp.toPx()) * cos(angleRad)
                    val lineEndY = center.y + (radius - 8.dp.toPx()) * sin(angleRad)

                    drawLine(
                        color = SeparatorColor.copy(alpha = 0.2f),
                        start = Offset(lineStartX, lineStartY),
                        end = Offset(lineEndX, lineEndY),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Draw symbol (centered in its segment, offset by 15 degrees from divider)
                    val labelAngleRad = Math.toRadians((angleDeg + 15f).toDouble()).toFloat()
                    val symbolRadius = radius - 26.dp.toPx()
                    val symX = center.x + symbolRadius * cos(labelAngleRad)
                    val symY = center.y + symbolRadius * sin(labelAngleRad)

                    // Draw text symbol using native canvas
                    val isHighlighted = index == selectedIndex
                    val highlightArgb = AccentGold.toArgb()
                    val unhighlightArgb = LabelTertiary.copy(alpha = 0.6f).toArgb()
                    drawContext.canvas.nativeCanvas.apply {
                        val paint = android.graphics.Paint().apply {
                            color = if (isHighlighted) highlightArgb else unhighlightArgb
                            textSize = 20.dp.toPx()
                            textAlign = android.graphics.Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        // Center baseline vertically
                        val fontMetrics = paint.fontMetrics
                        val yOffset = (fontMetrics.descent - fontMetrics.ascent) / 2f - fontMetrics.descent
                        drawText(sign.symbol, symX, symY + yOffset, paint)
                    }
                }

                // 4. Draw pointer indicator at the top (270 degrees)
                val pointerLength = 12.dp.toPx()
                val pointerPath = android.graphics.Path().apply {
                    moveTo(center.x, center.y - radius + 15.dp.toPx())
                    lineTo(center.x - 6.dp.toPx(), center.y - radius - 2.dp.toPx())
                    lineTo(center.x + 6.dp.toPx(), center.y - radius - 2.dp.toPx())
                    close()
                }
                drawContext.canvas.nativeCanvas.drawPath(
                    pointerPath,
                    android.graphics.Paint().apply {
                        color = AccentGold.toArgb()
                        style = android.graphics.Paint.Style.FILL
                        isAntiAlias = true
                    }
                )
            }

            // Central core text
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = currentSign.symbol,
                    fontSize = 32.sp,
                    color = AccentIvory,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = currentSign.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = currentSign.element,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Details of selected sign
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardBackground)
                .padding(16.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "NATURAL DESTINY",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentBlue,
                    letterSpacing = 1.5.sp,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = currentSign.careers.joinToString(" · "),
                    style = MaterialTheme.typography.titleMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = currentSign.personality,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
