package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.serifDisplayLarge
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sacred Esoteric Numerology Seal.
 *
 * Renders an animated geometric mandala seal embodying Pythagorean numerological
 * archetypes with counter-rotating geometry rings and ambient celestial resonance.
 */
@Composable
fun SacredNumerologySeal(
    number: String,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    primaryColor: Color = AccentGold,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "NumerologySealTransition")
    
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SealRotation"
    )

    val counterRotation by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "SealCounterRotation"
    )

    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "SealPulse"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            if (this.size.minDimension <= 1f) return@Canvas
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = (this.size.minDimension / 2f) * 0.92f
            if (radius <= 1f) return@Canvas

            // 1. Ambient Glow Halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.25f * breathingScale),
                        primaryColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = (radius * 1.3f).coerceAtLeast(1f)
                ),
                radius = radius * 1.25f,
                center = center
            )

            // 2. Outer Astrological Calibration Ring with 12 ticks
            drawCircle(
                color = primaryColor.copy(alpha = 0.35f),
                radius = radius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            val tickCount = 12
            val tickRadiusOuter = radius
            val tickRadiusInner = radius - 4.dp.toPx()
            for (i in 0 until tickCount) {
                val angleRad = Math.toRadians((i * (360f / tickCount) + rotation).toDouble())
                val p1 = Offset(
                    (center.x + tickRadiusOuter * cos(angleRad)).toFloat(),
                    (center.y + tickRadiusOuter * sin(angleRad)).toFloat()
                )
                val p2 = Offset(
                    (center.x + tickRadiusInner * cos(angleRad)).toFloat(),
                    (center.y + tickRadiusInner * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = primaryColor.copy(alpha = 0.5f),
                    start = p1,
                    end = p2,
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // 3. Counter-rotating Sacred Geometric Hexagram / Octagram
            val innerRadius = radius * 0.76f
            val numVertices = 8
            val polygonPath = Path()
            for (i in 0 until numVertices) {
                val angleRad = Math.toRadians((i * (360f / numVertices) + counterRotation).toDouble())
                val x = (center.x + innerRadius * cos(angleRad)).toFloat()
                val y = (center.y + innerRadius * sin(angleRad)).toFloat()
                if (i == 0) polygonPath.moveTo(x, y) else polygonPath.lineTo(x, y)
            }
            polygonPath.close()
            drawPath(
                path = polygonPath,
                color = primaryColor.copy(alpha = 0.30f),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Intersecting secondary polygon
            val polygonPath2 = Path()
            for (i in 0 until numVertices) {
                val angleRad = Math.toRadians((i * (360f / numVertices) + counterRotation + 22.5f).toDouble())
                val x = (center.x + innerRadius * 0.90f * cos(angleRad)).toFloat()
                val y = (center.y + innerRadius * 0.90f * sin(angleRad)).toFloat()
                if (i == 0) polygonPath2.moveTo(x, y) else polygonPath2.lineTo(x, y)
            }
            polygonPath2.close()
            drawPath(
                path = polygonPath2,
                color = primaryColor.copy(alpha = 0.18f),
                style = Stroke(width = 0.8.dp.toPx())
            )

            // 4. Epicenter Core Dark Disc with Gold Hairline
            val coreRadius = (radius * 0.54f).coerceAtLeast(1f)
            drawCircle(
                color = Color(0xFF0D0F14),
                radius = coreRadius,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryColor.copy(alpha = 0.20f), Color.Transparent),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.70f),
                radius = coreRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // 5. Sacred Archetype Digit
        Text(
            text = number,
            style = MaterialTheme.typography.serifDisplayLarge,
            color = AccentIvory,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 36.sp
        )
    }
}
