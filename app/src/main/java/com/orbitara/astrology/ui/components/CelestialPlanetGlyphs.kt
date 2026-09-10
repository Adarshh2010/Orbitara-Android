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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bespoke Canvas-rendered planetary celestial bodies for Orbitara.
 *
 * Replaces plain text or generic emojis with high-craft vector representations:
 * Sun, Moon, Mars, Mercury, Jupiter, Venus, Saturn, Rahu, Ketu.
 */
@Composable
fun CelestialPlanetCanvas(
    planetName: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    animated: Boolean = true
) {
    val infiniteTransition = rememberInfiniteTransition(label = "planet_anim")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "planet_rot"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "planet_glow"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val rot = if (animated) rotation else 0f
            val pulse = if (animated) glowPulse else 1f

            when (planetName.trim().lowercase()) {
                "sun", "surya" -> drawSun(cx, cy, w, rot, pulse)
                "moon", "chandra" -> drawMoon(cx, cy, w, pulse)
                "mars", "mangal" -> drawMars(cx, cy, w, pulse)
                "mercury", "budh" -> drawMercury(cx, cy, w, rot)
                "jupiter", "guru", "brihaspati" -> drawJupiter(cx, cy, w, pulse)
                "venus", "shukra" -> drawVenus(cx, cy, w, rot, pulse)
                "saturn", "shani" -> drawSaturn(cx, cy, w, rot)
                "rahu" -> drawNode(cx, cy, w, isNorth = true, pulse)
                "ketu" -> drawNode(cx, cy, w, isNorth = false, pulse)
                else -> drawGenericOrb(cx, cy, w, pulse)
            }
        }
    }
}

/** Sun: Golden solar sphere with 8 radiant undulating corona flares */
private fun DrawScope.drawSun(cx: Float, cy: Float, size: Float, rot: Float, pulse: Float) {
    val r = size * 0.28f
    // Radiant ambient halo
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFA000).copy(alpha = 0.45f * pulse), Color.Transparent),
            center = Offset(cx, cy),
            radius = size * 0.48f
        )
    )

    // Corona rays
    rotate(rot * 0.2f, pivot = Offset(cx, cy)) {
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            val startDist = r * 1.15f
            val endDist = r * (1.45f + 0.1f * sin(i * 1.5).toFloat())
            drawLine(
                color = Color(0xFFFFD54F),
                start = Offset(cx + (cos(angle) * startDist).toFloat(), cy + (sin(angle) * startDist).toFloat()),
                end = Offset(cx + (cos(angle) * endDist).toFloat(), cy + (sin(angle) * endDist).toFloat()),
                strokeWidth = size * 0.05f,
                cap = StrokeCap.Round
            )
        }
    }

    // Solar body
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFF8E1), Color(0xFFFFB300), Color(0xFFF57F17)),
            center = Offset(cx - r * 0.2f, cy - r * 0.2f),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )
}

/** Moon: Silver crescent with luminous pearl edge and earthshine */
private fun DrawScope.drawMoon(cx: Float, cy: Float, size: Float, pulse: Float) {
    val r = size * 0.36f

    // Soft celestial moonlight aura
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFE0E0E0).copy(alpha = 0.30f * pulse), Color.Transparent),
            center = Offset(cx, cy),
            radius = size * 0.48f
        )
    )

    // Crescent moon geometry
    val moonPath = Path().apply {
        addArc(Rect(cx - r, cy - r, cx + r, cy + r), 30f, 240f)
        arcTo(Rect(cx - r * 0.45f, cy - r, cx + r * 1.15f, cy + r), 270f, -180f, false)
        close()
    }

    drawPath(
        path = moonPath,
        brush = Brush.linearGradient(
            listOf(Color(0xFFFFFFFF), Color(0xFFECEFF1), Color(0xFFB0BEC5)),
            start = Offset(cx - r, cy - r),
            end = Offset(cx + r, cy + r)
        )
    )
}

/** Mars: Crimson warrior sphere with atmospheric polar cap */
private fun DrawScope.drawMars(cx: Float, cy: Float, size: Float, pulse: Float) {
    val r = size * 0.34f

    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFF5722).copy(alpha = 0.35f * pulse), Color.Transparent),
            center = Offset(cx, cy),
            radius = size * 0.46f
        )
    )

    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFF8A65), Color(0xFFE64A19), Color(0xFFBF360C)),
            center = Offset(cx - r * 0.3f, cy - r * 0.3f),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )

    // Subtle polar ice cap
    drawCircle(
        color = Color(0xAAFFFFFF),
        radius = r * 0.22f,
        center = Offset(cx + r * 0.25f, cy - r * 0.55f)
    )
}

/** Mercury: Swift opalescent orb with celestial winged orbital arc */
private fun DrawScope.drawMercury(cx: Float, cy: Float, size: Float, rot: Float) {
    val r = size * 0.28f

    // Orbital ring
    rotate(degrees = 35f, pivot = Offset(cx, cy)) {
        drawOval(
            color = Color(0xFF80DEEA).copy(alpha = 0.5f),
            topLeft = Offset(cx - size * 0.44f, cy - size * 0.16f),
            size = androidx.compose.ui.geometry.Size(size * 0.88f, size * 0.32f),
            style = Stroke(width = size * 0.04f)
        )
    }

    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFE0F7FA), Color(0xFF80CBC4), Color(0xFF00796B)),
            center = Offset(cx - r * 0.2f, cy - r * 0.2f),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )
}

/** Jupiter: Grand sovereign gas giant with golden horizontal atmospheric bands */
private fun DrawScope.drawJupiter(cx: Float, cy: Float, size: Float, pulse: Float) {
    val r = size * 0.38f

    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFB74D).copy(alpha = 0.30f * pulse), Color.Transparent),
            center = Offset(cx, cy),
            radius = size * 0.48f
        )
    )

    // Base body
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFE0B2), Color(0xFFFFB74D), Color(0xFFE65100)),
            center = Offset(cx - r * 0.25f, cy - r * 0.25f),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )

    // Jupiter's iconic atmospheric bands
    drawLine(
        color = Color(0x66BF360C),
        start = Offset(cx - r * 0.85f, cy - r * 0.22f),
        end = Offset(cx + r * 0.85f, cy - r * 0.22f),
        strokeWidth = size * 0.05f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color(0x55BF360C),
        start = Offset(cx - r * 0.90f, cy + r * 0.18f),
        end = Offset(cx + r * 0.90f, cy + r * 0.18f),
        strokeWidth = size * 0.06f,
        cap = StrokeCap.Round
    )

    // Great Red Spot
    drawCircle(
        color = Color(0xCCB71C1C),
        radius = r * 0.18f,
        center = Offset(cx + r * 0.32f, cy + r * 0.24f)
    )
}

/** Venus: Rose-gold morning star with 4-point radiant diamond flare */
private fun DrawScope.drawVenus(cx: Float, cy: Float, size: Float, rot: Float, pulse: Float) {
    val r = size * 0.30f

    // Radiant diamond sparkle
    val flareR = size * 0.46f * pulse
    val flarePath = Path().apply {
        moveTo(cx, cy - flareR)
        lineTo(cx + size * 0.05f, cy)
        lineTo(cx + flareR, cy)
        lineTo(cx, cy + size * 0.05f)
        lineTo(cx, cy + flareR)
        lineTo(cx - size * 0.05f, cy)
        lineTo(cx - flareR, cy)
        lineTo(cx, cy - size * 0.05f)
        close()
    }
    drawPath(flarePath, color = Color(0xFFFF80AB).copy(alpha = 0.35f))

    // Body
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFF0F5), Color(0xFFFF80AB), Color(0xFFC2185B)),
            center = Offset(cx - r * 0.2f, cy - r * 0.2f),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )
}

/** Saturn: Shani Dev golden-bronze planet encircled by 3D dual-band rings */
private fun DrawScope.drawSaturn(cx: Float, cy: Float, size: Float, rot: Float) {
    val r = size * 0.26f

    // Back half of planetary ring
    rotate(degrees = -25f, pivot = Offset(cx, cy)) {
        val ringRect = Rect(cx - size * 0.46f, cy - size * 0.14f, cx + size * 0.46f, cy + size * 0.14f)
        drawArc(
            brush = Brush.linearGradient(
                listOf(Color(0xFFFFD54F), Color(0xFFBCAAA4)),
                start = Offset(cx - size * 0.46f, cy),
                end = Offset(cx + size * 0.46f, cy)
            ),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            style = Stroke(width = size * 0.08f)
        )
    }

    // Saturn planet sphere
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFFF9C4), Color(0xFFFFD54F), Color(0xFF8D6E63)),
            center = Offset(cx - r * 0.2f, cy - r * 0.2f),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )

    // Front half of planetary ring (draws over planet body to give true depth)
    rotate(degrees = -25f, pivot = Offset(cx, cy)) {
        val ringRect = Rect(cx - size * 0.46f, cy - size * 0.14f, cx + size * 0.46f, cy + size * 0.14f)
        // Dark spacer
        drawArc(
            color = Color(0xFF0F1014),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            style = Stroke(width = size * 0.11f)
        )
        // Outer ring band
        drawArc(
            brush = Brush.linearGradient(
                listOf(Color(0xFFFFE082), Color(0xFFD7CCC8)),
                start = Offset(cx - size * 0.46f, cy),
                end = Offset(cx + size * 0.46f, cy)
            ),
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            style = Stroke(width = size * 0.08f)
        )
    }
}

/** Rahu & Ketu: Nodal celestial dragon arcs */
private fun DrawScope.drawNode(cx: Float, cy: Float, size: Float, isNorth: Boolean, pulse: Float) {
    val r = size * 0.32f
    val color = if (isNorth) Color(0xFF7E57C2) else Color(0xFFFF7043)

    drawCircle(
        color = color.copy(alpha = 0.25f * pulse),
        radius = size * 0.44f,
        center = Offset(cx, cy)
    )

    drawArc(
        color = color,
        startAngle = if (isNorth) 180f else 0f,
        sweepAngle = 180f,
        useCenter = false,
        style = Stroke(width = size * 0.08f, cap = StrokeCap.Round)
    )

    drawCircle(
        color = Color.White,
        radius = r * 0.25f,
        center = Offset(cx, cy)
    )
}

/** Fallback celestial orb */
private fun DrawScope.drawGenericOrb(cx: Float, cy: Float, size: Float, pulse: Float) {
    val r = size * 0.32f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFE5C378), Color(0xFF9E9E9E)),
            center = Offset(cx - r * 0.2f, cy - r * 0.2f),
            radius = r
        ),
        radius = r,
        center = Offset(cx, cy)
    )
}
