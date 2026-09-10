package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentPurple
import kotlin.math.sin

/**
 * High-end holographic biometric palmistry wireframe and reticle.
 *
 * Replaces the generic flat Material BackHand icon with an authentic,
 * sacred chiromancy diagram featuring:
 * - Precise anatomical palm contour and finger silhouettes
 * - The 4 sacred palm lines (Heart, Head, Life, Fate)
 * - 7 planetary mount nodes (Jupiter, Saturn, Sun, Mercury, Venus, Mars, Moon)
 * - Subtle pulsating laser resonance
 */
@Composable
fun BiometricHandReticle(
    modifier: Modifier = Modifier,
    size: Dp = 160.dp,
    laserScanProgress: Float? = null,
    isScanning: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "HandReticleAnim")

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseAlpha"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            val laserY = laserScanProgress?.let { it * h }

            // ── 0. Concentric Palm Center Sonar Rings ──
            val palmCenter = Offset(w * 0.52f, h * 0.58f)
            val sonarR1 = (w * 0.16f) * (0.8f + 0.2f * pulseAlpha)
            val sonarR2 = (w * 0.28f) * (0.85f + 0.15f * pulseAlpha)

            drawCircle(
                color = AccentGold.copy(alpha = 0.14f * pulseAlpha),
                radius = sonarR1,
                center = palmCenter,
                style = Stroke(width = 0.8.dp.toPx())
            )
            drawCircle(
                color = AccentBlue.copy(alpha = 0.10f * pulseAlpha),
                radius = sonarR2,
                center = palmCenter,
                style = Stroke(width = 0.8.dp.toPx())
            )

            // ── 1. Sacred Palm Contour Wireframe ──
            val handContour = Path().apply {
                // Wrist base
                moveTo(w * 0.35f, h * 0.95f)
                // Left heel (Mount of Venus base)
                cubicTo(w * 0.20f, h * 0.85f, w * 0.12f, h * 0.70f, w * 0.15f, h * 0.58f)
                // Thumb
                cubicTo(w * 0.08f, h * 0.50f, w * 0.05f, h * 0.42f, w * 0.14f, h * 0.35f)
                cubicTo(w * 0.20f, h * 0.30f, w * 0.26f, h * 0.38f, w * 0.28f, h * 0.45f)
                // Thumb crotch to Index finger
                cubicTo(w * 0.28f, h * 0.38f, w * 0.27f, h * 0.18f, w * 0.34f, h * 0.12f)
                cubicTo(w * 0.39f, h * 0.08f, w * 0.44f, h * 0.14f, w * 0.43f, h * 0.32f)
                // Middle finger
                cubicTo(w * 0.44f, h * 0.20f, w * 0.46f, h * 0.04f, w * 0.53f, h * 0.02f)
                cubicTo(w * 0.58f, h * 0.02f, w * 0.60f, h * 0.18f, w * 0.59f, h * 0.32f)
                // Ring finger
                cubicTo(w * 0.60f, h * 0.20f, w * 0.63f, h * 0.08f, w * 0.70f, h * 0.06f)
                cubicTo(w * 0.75f, h * 0.06f, w * 0.76f, h * 0.22f, w * 0.74f, h * 0.36f)
                // Pinky finger
                cubicTo(w * 0.76f, h * 0.28f, w * 0.82f, h * 0.20f, w * 0.88f, h * 0.22f)
                cubicTo(w * 0.93f, h * 0.25f, w * 0.91f, h * 0.38f, w * 0.86f, h * 0.48f)
                // Outer palm edge (Mount of Moon)
                cubicTo(w * 0.90f, h * 0.62f, w * 0.88f, h * 0.78f, w * 0.78f, h * 0.88f)
                // Right wrist
                cubicTo(w * 0.72f, h * 0.93f, w * 0.65f, h * 0.95f, w * 0.65f, h * 0.95f)
            }

            drawPath(
                path = handContour,
                color = AccentGold.copy(alpha = 0.38f * pulseAlpha),
                style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // ── 2. The 4 Sacred Chiromancy Lines ──
            // Heart Line (Top Palm curve)
            val heartLine = Path().apply {
                moveTo(w * 0.84f, h * 0.52f)
                cubicTo(w * 0.65f, h * 0.48f, w * 0.45f, h * 0.42f, w * 0.35f, h * 0.36f)
            }
            drawPath(
                path = heartLine,
                color = Color(0xFFFF5252).copy(alpha = 0.75f * pulseAlpha),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Head Line (Middle Palm intellect curve)
            val headLine = Path().apply {
                moveTo(w * 0.28f, h * 0.46f)
                cubicTo(w * 0.45f, h * 0.52f, w * 0.65f, h * 0.58f, w * 0.82f, h * 0.66f)
            }
            drawPath(
                path = headLine,
                color = AccentBlue.copy(alpha = 0.75f * pulseAlpha),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Life Line (Arc around Thumb / Venus Mount)
            val lifeLine = Path().apply {
                moveTo(w * 0.28f, h * 0.46f)
                cubicTo(w * 0.38f, h * 0.55f, w * 0.42f, h * 0.72f, w * 0.38f, h * 0.88f)
            }
            drawPath(
                path = lifeLine,
                color = Color(0xFF69F0AE).copy(alpha = 0.80f * pulseAlpha),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Fate Line (Vertical axis)
            val fateLine = Path().apply {
                moveTo(w * 0.52f, h * 0.90f)
                cubicTo(w * 0.52f, h * 0.70f, w * 0.51f, h * 0.52f, w * 0.50f, h * 0.38f)
            }
            drawPath(
                path = fateLine,
                color = AccentGold.copy(alpha = 0.75f * pulseAlpha),
                style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
            )

            // ── 3. The 7 Planetary Mount Nodes ──
            val mounts = listOf(
                Offset(w * 0.36f, h * 0.34f), // Mount of Jupiter
                Offset(w * 0.50f, h * 0.33f), // Mount of Saturn
                Offset(w * 0.65f, h * 0.34f), // Mount of Apollo / Sun
                Offset(w * 0.80f, h * 0.40f), // Mount of Mercury
                Offset(w * 0.28f, h * 0.65f), // Mount of Venus
                Offset(w * 0.78f, h * 0.72f), // Mount of Moon
                Offset(w * 0.50f, h * 0.92f)  // Bracelets of Health/Destiny
            )

            mounts.forEachIndexed { i, mount ->
                val isLitByLaser = laserY != null && kotlin.math.abs(laserY - mount.y) < 25.dp.toPx()
                val nodeColor = if (isLitByLaser) Color.White else AccentGold

                // Resonant bloom halo when laser intersects mount
                if (isLitByLaser) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AccentBlue.copy(alpha = 0.55f),
                                Color.Transparent
                            ),
                            center = mount,
                            radius = 12.dp.toPx()
                        ),
                        radius = 12.dp.toPx(),
                        center = mount
                    )
                }

                drawCircle(
                    color = nodeColor.copy(alpha = if (isLitByLaser) 0.95f else 0.45f * pulseAlpha),
                    radius = (if (isLitByLaser) 3.5.dp else 2.dp).toPx(),
                    center = mount
                )
                drawCircle(
                    color = nodeColor.copy(alpha = 0.25f),
                    radius = (if (isLitByLaser) 6.dp else 4.dp).toPx(),
                    style = Stroke(width = 0.8.dp.toPx()),
                    center = mount
                )
            }
        }
    }
}
