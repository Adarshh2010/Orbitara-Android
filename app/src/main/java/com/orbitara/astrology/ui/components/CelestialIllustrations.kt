package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Editorial Astrological & Astronomical Line-Art Illustrations.
 *
 * Inspired by modern premium celestial branding (clean lines, tranquil astronomical
 * geometry, stargazing camps, sacred astrolabes, and constellation paths).
 * Drawn entirely via Compose Canvas for pixel-perfect clarity on all screen densities
 * and 100% theme adaptability across Solar Parchment and Celestial Obsidian.
 */

@Composable
fun CelestialNightSanctuaryIllustration(
    modifier: Modifier = Modifier,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    accentColor: Color = OrbitaraTheme.colors.accentGold,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "star_twinkle")
    val starAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle"
    )

    val strokeColor = if (isDark) Color(0xFFECE5D8) else Color(0xFF23201D)
    val secondaryStroke = strokeColor.copy(alpha = 0.45f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // ── 1. Gentle Horizon Dunes ──
            val dunePath = Path().apply {
                moveTo(0f, h * 0.72f)
                cubicTo(
                    w * 0.28f, h * 0.62f,
                    w * 0.42f, h * 0.78f,
                    w * 0.70f, h * 0.66f
                )
                cubicTo(
                    w * 0.85f, h * 0.60f,
                    w * 0.94f, h * 0.68f,
                    w, h * 0.65f
                )
            }
            drawPath(
                path = dunePath,
                color = secondaryStroke,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            val backDunePath = Path().apply {
                moveTo(0f, h * 0.64f)
                cubicTo(
                    w * 0.22f, h * 0.56f,
                    w * 0.55f, h * 0.68f,
                    w, h * 0.58f
                )
            }
            drawPath(
                path = backDunePath,
                color = secondaryStroke.copy(alpha = 0.25f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // ── 2. Stargazing Tent (Center Ground) ──
            val tentCenterX = w * 0.52f
            val tentBaseY = h * 0.88f
            val tentPeakY = h * 0.68f
            val tentWidth = w * 0.36f

            val tentPath = Path().apply {
                moveTo(tentCenterX - tentWidth * 0.5f, tentBaseY)
                lineTo(tentCenterX, tentPeakY)
                lineTo(tentCenterX + tentWidth * 0.5f, tentBaseY)
                close()
            }
            drawPath(
                path = tentPath,
                color = strokeColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            // Tent flap / door opening
            val flapPath = Path().apply {
                moveTo(tentCenterX, tentPeakY)
                lineTo(tentCenterX - tentWidth * 0.12f, tentBaseY)
                moveTo(tentCenterX, tentPeakY)
                lineTo(tentCenterX + tentWidth * 0.14f, tentBaseY)
            }
            drawPath(
                path = flapPath,
                color = secondaryStroke,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )

            // Guy-lines / peg ropes
            drawLine(
                color = secondaryStroke.copy(alpha = 0.4f),
                start = Offset(tentCenterX - tentWidth * 0.5f, tentBaseY),
                end = Offset(tentCenterX - tentWidth * 0.65f, tentBaseY + 4.dp.toPx()),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = secondaryStroke.copy(alpha = 0.4f),
                start = Offset(tentCenterX + tentWidth * 0.5f, tentBaseY),
                end = Offset(tentCenterX + tentWidth * 0.65f, tentBaseY + 4.dp.toPx()),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // ── 3. Crescent Moon (Top Left) ──
            val moonCenter = Offset(w * 0.22f, h * 0.30f)
            val moonRadius = w * 0.11f
            val moonPath = Path().apply {
                // Outer arc
                addArc(
                    oval = androidx.compose.ui.geometry.Rect(
                        left = moonCenter.x - moonRadius,
                        top = moonCenter.y - moonRadius,
                        right = moonCenter.x + moonRadius,
                        bottom = moonCenter.y + moonRadius
                    ),
                    startAngleDegrees = 110f,
                    sweepAngleDegrees = 200f
                )
                // Inner hollow arc
                cubicTo(
                    moonCenter.x + moonRadius * 0.3f, moonCenter.y - moonRadius * 0.3f,
                    moonCenter.x + moonRadius * 0.3f, moonCenter.y + moonRadius * 0.6f,
                    moonCenter.x + moonRadius * cos(Math.toRadians(110.0)).toFloat(),
                    moonCenter.y + moonRadius * sin(Math.toRadians(110.0)).toFloat()
                )
            }
            drawPath(
                path = moonPath,
                color = strokeColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // ── 4. Twinkling 4-Point Stars (Celestial Embellishment) ──
            drawFourPointStar(
                center = Offset(w * 0.44f, h * 0.24f),
                radius = 7.dp.toPx(),
                color = accentColor.copy(alpha = starAlpha),
                strokeWidth = 1.8.dp.toPx()
            )
            drawFourPointStar(
                center = Offset(w * 0.72f, h * 0.28f),
                radius = 9.dp.toPx(),
                color = strokeColor.copy(alpha = 0.85f),
                strokeWidth = 2.dp.toPx()
            )
            drawFourPointStar(
                center = Offset(w * 0.85f, h * 0.38f),
                radius = 5.dp.toPx(),
                color = accentColor.copy(alpha = starAlpha * 0.8f),
                strokeWidth = 1.5.dp.toPx()
            )
            drawFourPointStar(
                center = Offset(w * 0.58f, h * 0.40f),
                radius = 4.5.dp.toPx(),
                color = secondaryStroke,
                strokeWidth = 1.2.dp.toPx()
            )

            // Fine celestial stardust dots
            drawCircle(color = strokeColor.copy(alpha = 0.6f), radius = 1.5.dp.toPx(), center = Offset(w * 0.36f, h * 0.42f))
            drawCircle(color = accentColor.copy(alpha = 0.7f), radius = 1.8.dp.toPx(), center = Offset(w * 0.78f, h * 0.18f))
            drawCircle(color = strokeColor.copy(alpha = 0.5f), radius = 1.2.dp.toPx(), center = Offset(w * 0.16f, h * 0.52f))
        }
    }
}

/**
 * Sacred Geometric Astrolabe Illustration.
 * Perfect for natal charts, transit modules, and high-conversion paywall headers.
 */
@Composable
fun SacredAstrolabeIllustration(
    modifier: Modifier = Modifier,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    accentColor: Color = OrbitaraTheme.colors.accentGold,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "astrolabe_spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(45000, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val strokeColor = if (isDark) Color(0xFFF0EBE1) else Color(0xFF1F1C18)
    val mutedStroke = strokeColor.copy(alpha = 0.35f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = (minOf(size.width, size.height) / 2f) * 0.85f

            // Outer boundary ring
            drawCircle(
                color = strokeColor,
                radius = baseRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Inner coordinate ring
            drawCircle(
                color = mutedStroke,
                radius = baseRadius * 0.75f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Center celestial pivot
            drawCircle(
                color = accentColor,
                radius = 4.dp.toPx(),
                center = center
            )
            drawCircle(
                color = strokeColor,
                radius = 8.dp.toPx(),
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Astrolabe Cardinal Axes (Crosshair)
            drawLine(
                color = mutedStroke,
                start = Offset(center.x - baseRadius, center.y),
                end = Offset(center.x + baseRadius, center.y),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = mutedStroke,
                start = Offset(center.x, center.y - baseRadius),
                end = Offset(center.x, center.y + baseRadius),
                strokeWidth = 1.dp.toPx()
            )

            // Elliptical planetary orbit lines
            val radX = baseRadius * 0.88f
            val radY = baseRadius * 0.42f
            drawOval(
                color = accentColor.copy(alpha = 0.5f),
                topLeft = Offset(center.x - radX, center.y - radY),
                size = androidx.compose.ui.geometry.Size(radX * 2f, radY * 2f),
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
            )

            // Orbiting planetary marker dot
            val orbAngle = Math.toRadians(rotation.toDouble())
            val px = center.x + (radX * cos(orbAngle)).toFloat()
            val py = center.y + (radY * sin(orbAngle)).toFloat()
            drawCircle(
                color = accentColor,
                radius = 3.5.dp.toPx(),
                center = Offset(px, py)
            )
        }
    }
}

/**
 * Empty State Astrological Compass & Telescope Illustration.
 */
@Composable
fun EmptyStateCelestialIllustration(
    modifier: Modifier = Modifier,
    isDark: Boolean = OrbitaraTheme.colors.isDark,
    accentColor: Color = OrbitaraTheme.colors.accentGold,
) {
    val strokeColor = if (isDark) Color(0xFFE8E0D5) else Color(0xFF262320)
    val mutedStroke = strokeColor.copy(alpha = 0.4f)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Starry backdrop arc
            drawArc(
                color = mutedStroke.copy(alpha = 0.25f),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.1f, h * 0.1f),
                size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.8f),
                style = Stroke(width = 1.2.dp.toPx())
            )

            // Minimalist Telescope Body
            val scopeStart = Offset(w * 0.30f, h * 0.72f)
            val scopeEnd = Offset(w * 0.70f, h * 0.28f)
            drawLine(
                color = strokeColor,
                start = scopeStart,
                end = scopeEnd,
                strokeWidth = 3.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Lens ring at objective end
            drawCircle(
                color = accentColor,
                radius = 5.dp.toPx(),
                center = scopeEnd,
                style = Stroke(width = 2.dp.toPx())
            )

            // Tripod legs
            val pivot = Offset(w * 0.48f, h * 0.52f)
            drawLine(
                color = strokeColor,
                start = pivot,
                end = Offset(w * 0.32f, h * 0.88f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = strokeColor,
                start = pivot,
                end = Offset(w * 0.58f, h * 0.88f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = mutedStroke,
                start = pivot,
                end = Offset(w * 0.45f, h * 0.90f),
                strokeWidth = 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Crescent Moon at the telescope's focus
            val moonCenter = Offset(w * 0.78f, h * 0.20f)
            val moonRad = 12.dp.toPx()
            val moonPath = Path().apply {
                addArc(
                    oval = androidx.compose.ui.geometry.Rect(
                        left = moonCenter.x - moonRad,
                        top = moonCenter.y - moonRad,
                        right = moonCenter.x + moonRad,
                        bottom = moonCenter.y + moonRad
                    ),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 190f
                )
                cubicTo(
                    moonCenter.x + moonRad * 0.2f, moonCenter.y - moonRad * 0.2f,
                    moonCenter.x + moonRad * 0.2f, moonCenter.y + moonRad * 0.5f,
                    moonCenter.x, moonCenter.y + moonRad
                )
            }
            drawPath(
                path = moonPath,
                color = accentColor,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
            )

            // Radiating focus stars
            drawFourPointStar(
                center = Offset(w * 0.86f, h * 0.35f),
                radius = 4.dp.toPx(),
                color = strokeColor.copy(alpha = 0.7f),
                strokeWidth = 1.2.dp.toPx()
            )
            drawCircle(
                color = accentColor.copy(alpha = 0.6f),
                radius = 1.5.dp.toPx(),
                center = Offset(w * 0.65f, h * 0.16f)
            )
        }
    }
}

/**
 * Helper to draw a sleek 4-point astrological diamond star.
 */
private fun DrawScope.drawFourPointStar(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float,
) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        cubicTo(center.x, center.y, center.x, center.y, center.x + radius, center.y)
        cubicTo(center.x, center.y, center.x, center.y, center.x, center.y + radius)
        cubicTo(center.x, center.y, center.x, center.y, center.x - radius, center.y)
        cubicTo(center.x, center.y, center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path = path, color = color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
