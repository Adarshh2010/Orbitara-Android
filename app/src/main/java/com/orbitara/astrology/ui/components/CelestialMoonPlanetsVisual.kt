package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * An exquisite, high-art celestial illustration of a luminous Moon,
 * concentric orbital trajectories, and orbiting planets (Saturn, Mars, Venus).
 *
 * Drawn purely in Compose Canvas:
 * - 100% vector-sharp on every screen density.
 * - Perfectly self-contained within bounds (zero half-clipped or cut-off orbs).
 * - Gentle ambient orbital motion and shimmering starlight aura.
 */
@Composable
fun CelestialMoonPlanetsVisual(
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
    isDark: Boolean = true,
    animated: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "celestial_motion")
    val orbitAngle by if (animated) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 24000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbitAngle"
        )
    } else {
        remember { mutableFloatStateOf(45f) }
    }

    val pulseGlow by if (animated) {
        transition.animateFloat(
            initialValue = 0.82f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseGlow"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val goldColor = if (isDark) Color(0xFFE5C07B) else Color(0xFFB8860B)
    val moonIvory = if (isDark) Color(0xFFF7EEDD) else Color(0xFF5A4832)
    val marsColor = Color(0xFFE06C75)
    val saturnRingColor = if (isDark) Color(0xFFD19A66) else Color(0xFF986801)
    val starlightColor = if (isDark) Color(0xFFFFF9E6) else Color(0xFF3B2F1F)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)

            // ── 1. Diffuse Celestial Ambient Glow (Soft and contained within circle) ──
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldColor.copy(alpha = 0.18f * pulseGlow),
                        goldColor.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = center
            )

            // ── 2. Primary Outer Orbital Ellipse (Tilted -24 degrees) ──
            rotate(degrees = -24f, pivot = center) {
                drawOval(
                    color = goldColor.copy(alpha = 0.28f),
                    topLeft = Offset(center.x - w * 0.42f, center.y - h * 0.26f),
                    size = Size(w * 0.84f, h * 0.52f),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)
                    )
                )

                // Secondary Inner Orbital Ellipse
                drawOval(
                    color = goldColor.copy(alpha = 0.20f),
                    topLeft = Offset(center.x - w * 0.30f, center.y - h * 0.18f),
                    size = Size(w * 0.60f, h * 0.36f),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }

            // ── 3. Central Luminous Crescent Moon ──
            val moonRadius = w * 0.165f
            val moonCenter = Offset(center.x - w * 0.02f, center.y)

            // Outer Moon Glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        moonIvory.copy(alpha = 0.30f * pulseGlow),
                        Color.Transparent
                    ),
                    center = moonCenter,
                    radius = moonRadius * 1.6f
                ),
                radius = moonRadius * 1.6f,
                center = moonCenter
            )

            // Crescent Shape using Path Difference
            val crescentPath = Path().apply {
                // Outer circle arc
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        center = moonCenter,
                        radius = moonRadius
                    )
                )
            }
            val shadowCutter = Path().apply {
                // Inner cut to carve crescent
                addOval(
                    androidx.compose.ui.geometry.Rect(
                        center = Offset(moonCenter.x + moonRadius * 0.50f, moonCenter.y - moonRadius * 0.18f),
                        radius = moonRadius * 0.88f
                    )
                )
            }
            val carvedMoon = Path().apply {
                op(crescentPath, shadowCutter, PathOperation.Difference)
            }

            drawPath(
                path = carvedMoon,
                brush = Brush.linearGradient(
                    colors = listOf(
                        starlightColor,
                        moonIvory,
                        goldColor.copy(alpha = 0.85f)
                    ),
                    start = Offset(moonCenter.x - moonRadius, moonCenter.y - moonRadius),
                    end = Offset(moonCenter.x + moonRadius, moonCenter.y + moonRadius)
                )
            )

            // ── 4. Planet 1: Saturn with Ring System (Upper Right Orbit) ──
            val saturnRad = Math.toRadians((orbitAngle.toDouble() - 40.0) % 360.0)
            val saturnOrbitRx = w * 0.38f
            val saturnOrbitRy = h * 0.23f
            val saturnX = center.x + (saturnOrbitRx * cos(saturnRad) * cos(Math.toRadians(-24.0)) -
                    saturnOrbitRy * sin(saturnRad) * sin(Math.toRadians(-24.0))).toFloat()
            val saturnY = center.y + (saturnOrbitRx * cos(saturnRad) * sin(Math.toRadians(-24.0)) +
                    saturnOrbitRy * sin(saturnRad) * cos(Math.toRadians(-24.0))).toFloat()
            val saturnPos = Offset(saturnX, saturnY)
            val saturnRadius = w * 0.038f

            // Saturn Ring
            rotate(degrees = -18f, pivot = saturnPos) {
                drawOval(
                    color = saturnRingColor.copy(alpha = 0.75f),
                    topLeft = Offset(saturnPos.x - saturnRadius * 2.1f, saturnPos.y - saturnRadius * 0.65f),
                    size = Size(saturnRadius * 4.2f, saturnRadius * 1.3f),
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
            // Saturn Body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(saturnRingColor, goldColor.copy(alpha = 0.9f)),
                    center = Offset(saturnPos.x - saturnRadius * 0.3f, saturnPos.y - saturnRadius * 0.3f),
                    radius = saturnRadius
                ),
                radius = saturnRadius,
                center = saturnPos
            )

            // ── 5. Planet 2: Mars / Terracotta Planet (Lower Left Orbit) ──
            val marsRad = Math.toRadians((orbitAngle.toDouble() + 140.0) % 360.0)
            val marsOrbitRx = w * 0.27f
            val marsOrbitRy = h * 0.16f
            val marsX = center.x + (marsOrbitRx * cos(marsRad) * cos(Math.toRadians(-24.0)) -
                    marsOrbitRy * sin(marsRad) * sin(Math.toRadians(-24.0))).toFloat()
            val marsY = center.y + (marsOrbitRx * cos(marsRad) * sin(Math.toRadians(-24.0)) +
                    marsOrbitRy * sin(marsRad) * cos(Math.toRadians(-24.0))).toFloat()
            val marsPos = Offset(marsX, marsY)
            val marsRadius = w * 0.026f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(marsColor, marsColor.copy(alpha = 0.6f)),
                    center = marsPos,
                    radius = marsRadius
                ),
                radius = marsRadius,
                center = marsPos
            )
            // Mars subtle aura
            drawCircle(
                color = marsColor.copy(alpha = 0.25f),
                radius = marsRadius * 1.8f,
                center = marsPos
            )

            // ── 6. Planet 3: Glistening Starlight Venus (Upper Left) ──
            val venusRad = Math.toRadians((orbitAngle.toDouble() * 1.3 + 220.0) % 360.0)
            val venusOrbitRx = w * 0.40f
            val venusOrbitRy = h * 0.24f
            val venusX = center.x + (venusOrbitRx * cos(venusRad) * cos(Math.toRadians(-24.0)) -
                    venusOrbitRy * sin(venusRad) * sin(Math.toRadians(-24.0))).toFloat()
            val venusY = center.y + (venusOrbitRx * cos(venusRad) * sin(Math.toRadians(-24.0)) +
                    venusOrbitRy * sin(venusRad) * cos(Math.toRadians(-24.0))).toFloat()
            val venusPos = Offset(venusX, venusY)
            val venusRadius = w * 0.022f

            drawCircle(color = starlightColor, radius = venusRadius, center = venusPos)
            drawStarlightNode(venusPos, w * 0.045f, starlightColor.copy(alpha = 0.7f * pulseGlow))

            // ── 7. Constellation Stardust Nodes (Sparkling Diamonds) ──
            drawStarlightNode(Offset(center.x + w * 0.28f, center.y - h * 0.26f), w * 0.032f, goldColor.copy(alpha = 0.65f))
            drawStarlightNode(Offset(center.x - w * 0.32f, center.y + h * 0.20f), w * 0.026f, goldColor.copy(alpha = 0.55f))
            drawStarlightNode(Offset(center.x + w * 0.12f, center.y + h * 0.32f), w * 0.024f, goldColor.copy(alpha = 0.50f))
            drawStarlightNode(Offset(center.x - w * 0.16f, center.y - h * 0.34f), w * 0.028f, goldColor.copy(alpha = 0.60f))
        }
    }
}

/** Draws a 4-point radiant celestial stardust flare node (•) */
private fun DrawScope.drawStarlightNode(center: Offset, rayLength: Float, color: Color) {
    // Horizontal Ray
    drawLine(
        color = color,
        start = Offset(center.x - rayLength, center.y),
        end = Offset(center.x + rayLength, center.y),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Vertical Ray
    drawLine(
        color = color,
        start = Offset(center.x, center.y - rayLength),
        end = Offset(center.x, center.y + rayLength),
        strokeWidth = 1.2.dp.toPx(),
        cap = StrokeCap.Round
    )
    // Core Bright Point
    drawCircle(
        color = Color.White.copy(alpha = color.alpha),
        radius = 1.5.dp.toPx(),
        center = center
    )
}
