package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import kotlin.math.cos
import kotlin.math.sin

/**
 * Handcrafted alive Oracle Mirror & Astrological Pendulum illustration
 * for the Ask Astrologer consultation empty state.
 */
@Composable
fun GeneralOracleVisual(
    modifier: Modifier = Modifier,
    size: Dp = 100.dp
) {
    val transition = rememberInfiniteTransition(label = "oracle_clock")

    val dialAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 26000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dialAngle"
    )

    val swayAngle by transition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "swayAngle"
    )

    val pulseGlow by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseGlow"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val outerR = w * 0.44f

            // ── 1. Sacred Geometry Ambient Halo ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentGold.copy(alpha = 0.20f * pulseGlow),
                        AccentGold.copy(alpha = 0.04f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = outerR * 1.2f
                ),
                radius = outerR * 1.2f,
                center = center
            )

            // ── 2. Rotating Astrolabe Bezel ──
            drawCircle(
                color = AccentGold.copy(alpha = 0.45f),
                radius = outerR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            rotate(degrees = dialAngle, pivot = center) {
                for (i in 0 until 12) {
                    val deg = i * 30f
                    val rad = Math.toRadians(deg.toDouble())
                    val pX = (center.x + outerR * cos(rad)).toFloat()
                    val pY = (center.y + outerR * sin(rad)).toFloat()
                    drawCircle(color = AccentGold.copy(alpha = 0.5f), radius = 1.2.dp.toPx(), center = Offset(pX, pY))
                }
            }

            // ── 3. Sacred Hexagram Interlocking Hairlines ──
            rotate(degrees = -dialAngle * 0.5f, pivot = center) {
                drawCircle(
                    color = AccentGold.copy(alpha = 0.25f),
                    radius = outerR * 0.65f,
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }

            // ── 4. Swaying Celestial Pendulum ──
            val pivotTop = Offset(center.x, center.y - outerR * 0.7f)
            val pendulumLen = outerR * 1.15f
            val radSway = Math.toRadians((swayAngle + 90f).toDouble())
            val bobX = (pivotTop.x + pendulumLen * cos(radSway)).toFloat()
            val bobY = (pivotTop.y + pendulumLen * sin(radSway)).toFloat()

            drawLine(
                color = AccentGold.copy(alpha = 0.65f),
                start = pivotTop,
                end = Offset(bobX, bobY),
                strokeWidth = 0.9.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Crystal Pendulum Bob
            val bobCenter = Offset(bobX, bobY)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AccentIvory, AccentGold, Color.Transparent),
                    center = bobCenter,
                    radius = 6.dp.toPx()
                ),
                radius = 6.dp.toPx(),
                center = bobCenter
            )
            drawCircle(color = AccentIvory, radius = 2.dp.toPx(), center = bobCenter)
        }
    }
}

/**
 * Handcrafted alive Twin-Flame Love Orbit illustration
 * for the "Who Holds Your Heart?" consultation empty state.
 */
@Composable
fun TwinFlameLoveVisual(
    modifier: Modifier = Modifier,
    size: Dp = 100.dp
) {
    val transition = rememberInfiniteTransition(label = "twin_flame_clock")

    val orbitAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    val pulsePhase by transition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulsePhase"
    )

    val roseColor = Color(0xFFFF2D55)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val orbitRadius = w * 0.35f

            // ── 1. Romantic Twin-Resonance Halo ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        roseColor.copy(alpha = 0.22f * pulsePhase),
                        AccentGold.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = orbitRadius * 1.3f
                ),
                radius = orbitRadius * 1.3f,
                center = center
            )

            // ── 2. Intertwined Elliptical Orbit Rings ──
            drawOval(
                color = roseColor.copy(alpha = 0.35f),
                topLeft = Offset(center.x - orbitRadius * 1.05f, center.y - orbitRadius * 0.55f),
                size = androidx.compose.ui.geometry.Size(orbitRadius * 2.1f, orbitRadius * 1.1f),
                style = Stroke(width = 1.dp.toPx())
            )
            rotate(degrees = 90f, pivot = center) {
                drawOval(
                    color = AccentGold.copy(alpha = 0.35f),
                    topLeft = Offset(center.x - orbitRadius * 1.05f, center.y - orbitRadius * 0.55f),
                    size = androidx.compose.ui.geometry.Size(orbitRadius * 2.1f, orbitRadius * 1.1f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // ── 3. Twin Planetary Bodies (You & Your Person) ──
            val rad1 = Math.toRadians(orbitAngle.toDouble())
            val x1 = (center.x + orbitRadius * cos(rad1)).toFloat()
            val y1 = (center.y + (orbitRadius * 0.55f) * sin(rad1)).toFloat()

            val rad2 = Math.toRadians((orbitAngle + 180f).toDouble())
            val x2 = (center.x + orbitRadius * cos(rad2)).toFloat()
            val y2 = (center.y + (orbitRadius * 0.55f) * sin(rad2)).toFloat()

            // Star 1 (Rose Venus Star)
            drawCircle(color = roseColor.copy(alpha = 0.3f), radius = 6.dp.toPx(), center = Offset(x1, y1))
            drawCircle(color = roseColor, radius = 3.5.dp.toPx() * pulsePhase, center = Offset(x1, y1))
            drawCircle(color = AccentIvory, radius = 1.5.dp.toPx(), center = Offset(x1, y1))

            // Star 2 (Gold Solar Star)
            drawCircle(color = AccentGold.copy(alpha = 0.3f), radius = 6.dp.toPx(), center = Offset(x2, y2))
            drawCircle(color = AccentGold, radius = 3.5.dp.toPx() * pulsePhase, center = Offset(x2, y2))
            drawCircle(color = AccentIvory, radius = 1.5.dp.toPx(), center = Offset(x2, y2))

            // Gravitational connection ray
            drawLine(
                color = AccentGold.copy(alpha = 0.25f * pulsePhase),
                start = Offset(x1, y1),
                end = Offset(x2, y2),
                strokeWidth = 0.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}
