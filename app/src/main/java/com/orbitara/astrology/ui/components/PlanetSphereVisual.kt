package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.AspectEngine
import com.orbitara.astrology.utils.LocalMotionPolicy

/**
 * Museum-grade, hybrid procedural and photographic Compose renderer for planetary bodies.
 * 
 * Replaces generic flat dots with rich, authentic celestial spheres featuring
 * realistic physical characteristics:
 * - Saturn: 3D tilted ring system with Cassini division and sphere shadow
 * - Jupiter: Alternating atmospheric storm bands & Great Red Spot
 * - Mars: Rust iron-oxide surface with polar ice cap
 * - Moon: Topographic cratered maria and lunar limb
 * - Sun: Coronal flare radiance and solar prominence
 * - Venus & Mercury: Dense swirling cloud cover and cratered hermian crust
 * - Uranus & Neptune: Aquamarine and supersonic deep azure ice atmospheres
 */
@Composable
fun PlanetSphereVisual(
    planetName: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    showAtmosphereGlow: Boolean = true,
    preferPhotographicTexture: Boolean = true
) {
    val motionPolicy = LocalMotionPolicy.current
    val infiniteTransition = rememberInfiniteTransition(label = "planet_motion")
    
    val coronalPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (motionPolicy.reduceMotion) 0 else 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "coronal_pulse"
    )

    val cleanName = planetName.lowercase().trim()
    val isSaturn = cleanName == "saturn" || cleanName == "shani"
    val usePhoto = preferPhotographicTexture && size >= 36.dp

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (usePhoto) {
            val textureRes = remember(planetName) { AspectEngine.getPlanetTextureRes(planetName) }
            val sphereSize = if (isSaturn) size * 0.68f else size * 0.82f

            // Saturn's tilted back rings (rendered behind the photographic sphere)
            if (isSaturn) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val center = Offset(w / 2f, h / 2f)
                    val r = minOf(w, h) * 0.38f
                    val ringWidth = r * 2.3f
                    val ringHeight = r * 0.72f
                    val ringRect = Rect(
                        left = center.x - ringWidth,
                        top = center.y - ringHeight,
                        right = center.x + ringWidth,
                        bottom = center.y + ringHeight
                    )
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF888892).copy(alpha = 0.6f),
                                Color(0xFFCCCCCC).copy(alpha = 0.75f),
                                Color(0xFF666670).copy(alpha = 0.5f)
                            ),
                            start = Offset(ringRect.left, ringRect.top),
                            end = Offset(ringRect.right, ringRect.bottom)
                        ),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(ringRect.left, ringRect.top),
                        size = Size(ringRect.width, ringRect.height),
                        style = Stroke(width = r * 0.38f)
                    )
                }
            }

            // Real High-Resolution Photographic NASA Texture Sphere
            Box(
                modifier = Modifier
                    .size(sphereSize)
                    .clip(CircleShape)
                    .border(0.6.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            ) {
                Image(
                    painter = painterResource(id = textureRes),
                    contentDescription = planetName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // Specular limb lighting overlay for 3D depth
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.45f)
                                ),
                                center = Offset.Zero,
                                radius = 60f
                            )
                        )
                )
            }

            // Saturn's front rings (rendered in front of sphere for true 3D occlusion)
            if (isSaturn) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height
                    val center = Offset(w / 2f, h / 2f)
                    val r = minOf(w, h) * 0.38f
                    val ringWidth = r * 2.3f
                    val ringHeight = r * 0.72f
                    val ringRect = Rect(
                        left = center.x - ringWidth,
                        top = center.y - ringHeight,
                        right = center.x + ringWidth,
                        bottom = center.y + ringHeight
                    )
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFCCCCCC).copy(alpha = 0.85f),
                                Color(0xFFFFFFFF).copy(alpha = 0.95f),
                                Color(0xFF9999A4).copy(alpha = 0.75f)
                            ),
                            start = Offset(ringRect.left, ringRect.top),
                            end = Offset(ringRect.right, ringRect.bottom)
                        ),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(ringRect.left, ringRect.top),
                        size = Size(ringRect.width, ringRect.height),
                        style = Stroke(width = r * 0.38f)
                    )
                    // Cassini Division
                    drawArc(
                        color = Color.Black.copy(alpha = 0.7f),
                        startAngle = 0f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(ringRect.left + r * 0.08f, ringRect.top + r * 0.03f),
                        size = Size(ringRect.width - r * 0.16f, ringRect.height - r * 0.06f),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        } else {
            // Procedural Canvas rendering for razor-sharp micro scales
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val center = Offset(w / 2f, h / 2f)
                val radius = minOf(w, h) * 0.38f

                when (cleanName) {
                    "sun", "surya" -> drawSunSphere(center, radius, coronalPulse, showAtmosphereGlow)
                    "moon", "chandra" -> drawMoonSphere(center, radius, showAtmosphereGlow)
                    "mars", "mangal" -> drawMarsSphere(center, radius, showAtmosphereGlow)
                    "mercury", "budha" -> drawMercurySphere(center, radius, showAtmosphereGlow)
                    "jupiter", "guru", "brihaspati" -> drawJupiterSphere(center, radius, 0f, showAtmosphereGlow)
                    "saturn", "shani" -> drawSaturnSphere(center, radius, showAtmosphereGlow)
                    "venus", "shukra" -> drawVenusSphere(center, radius, showAtmosphereGlow)
                    "uranus" -> drawUranusSphere(center, radius, showAtmosphereGlow)
                    "neptune" -> drawNeptuneSphere(center, radius, showAtmosphereGlow)
                    "rahu" -> drawNodalCrossSphere(center, radius, isNorthNode = true)
                    "ketu" -> drawNodalCrossSphere(center, radius, isNorthNode = false)
                    else -> drawGenericCelestialSphere(center, radius, planetName)
                }
            }
        }
    }
}

/** ── THE SUN ── */
private fun DrawScope.drawSunSphere(center: Offset, radius: Float, pulse: Float, glow: Boolean) {
    if (glow) {
        // Outer coronal aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF).copy(alpha = 0.35f * pulse),
                    Color(0xFFE8E8EE).copy(alpha = 0.12f * pulse),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 1.8f
            ),
            center = center,
            radius = radius * 1.8f
        )
    }

    // Solar photosphere core
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFF0F0F5),
                Color(0xFFD4D4DE)
            ),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.1f
        ),
        center = center,
        radius = radius
    )

    // Solar limb edge
    drawCircle(
        color = Color(0xFFFFFFFF),
        radius = radius,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
}

/** ── THE MOON ── */
private fun DrawScope.drawMoonSphere(center: Offset, radius: Float, glow: Boolean) {
    if (glow) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF).copy(alpha = 0.20f),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 1.4f
            ),
            center = center,
            radius = radius * 1.4f
        )
    }

    // Lunar spherical ground
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE8E8EC),
                Color(0xFFC0C0C8),
                Color(0xFF707078)
            ),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.2f
        ),
        center = center,
        radius = radius
    )

    // Cratered basaltic maria (Sea of Tranquility & Ocean of Storms)
    drawCircle(
        color = Color(0xFF505058).copy(alpha = 0.45f),
        radius = radius * 0.32f,
        center = Offset(center.x + radius * 0.18f, center.y - radius * 0.12f)
    )
    drawCircle(
        color = Color(0xFF484850).copy(alpha = 0.35f),
        radius = radius * 0.22f,
        center = Offset(center.x - radius * 0.15f, center.y + radius * 0.22f)
    )
    drawCircle(
        color = Color(0xFF585862).copy(alpha = 0.30f),
        radius = radius * 0.15f,
        center = Offset(center.x + radius * 0.28f, center.y + radius * 0.24f)
    )

    // Spherical limb edge
    drawCircle(
        color = Color(0xFFFFFFFF).copy(alpha = 0.6f),
        radius = radius,
        center = center,
        style = Stroke(width = 0.8.dp.toPx())
    )
}

/** ── SATURN (With Tilted 3D Ring System & Cassini Division) ── */
private fun DrawScope.drawSaturnSphere(center: Offset, radius: Float, glow: Boolean) {
    val ringWidth = radius * 2.3f
    val ringHeight = radius * 0.72f
    val ringRect = Rect(
        left = center.x - ringWidth,
        top = center.y - ringHeight,
        right = center.x + ringWidth,
        bottom = center.y + ringHeight
    )

    // 1. Back section of rings (drawn behind planet sphere)
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF888892).copy(alpha = 0.6f),
                Color(0xFFCCCCCC).copy(alpha = 0.75f),
                Color(0xFF666670).copy(alpha = 0.5f)
            ),
            start = Offset(ringRect.left, ringRect.top),
            end = Offset(ringRect.right, ringRect.bottom)
        ),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(ringRect.left, ringRect.top),
        size = Size(ringRect.width, ringRect.height),
        style = Stroke(width = radius * 0.38f)
    )

    // 2. Saturn Gas Ball Sphere
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF2F0E8),
                Color(0xFFD0CCC0),
                Color(0xFF8A867A)
            ),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.15f
        ),
        center = center,
        radius = radius
    )

    // Atmospheric equatorial cloud bands on ball
    drawLine(
        color = Color(0xFF706C62).copy(alpha = 0.35f),
        start = Offset(center.x - radius * 0.9f, center.y - radius * 0.15f),
        end = Offset(center.x + radius * 0.9f, center.y - radius * 0.15f),
        strokeWidth = radius * 0.14f
    )
    drawLine(
        color = Color(0xFF625E54).copy(alpha = 0.25f),
        start = Offset(center.x - radius * 0.85f, center.y + radius * 0.15f),
        end = Offset(center.x + radius * 0.85f, center.y + radius * 0.15f),
        strokeWidth = radius * 0.12f
    )

    // 3. Front section of rings (drawn in front of sphere for true 3D occlusion)
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFCCCCCC).copy(alpha = 0.85f),
                Color(0xFFFFFFFF).copy(alpha = 0.95f),
                Color(0xFF9999A4).copy(alpha = 0.75f)
            ),
            start = Offset(ringRect.left, ringRect.top),
            end = Offset(ringRect.right, ringRect.bottom)
        ),
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(ringRect.left, ringRect.top),
        size = Size(ringRect.width, ringRect.height),
        style = Stroke(width = radius * 0.38f)
    )

    // Cassini Division (delicate dark gap in the rings)
    drawArc(
        color = Color(0xFF000000).copy(alpha = 0.65f),
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(ringRect.left + radius * 0.08f, ringRect.top + radius * 0.03f),
        size = Size(ringRect.width - radius * 0.16f, ringRect.height - radius * 0.06f),
        style = Stroke(width = 1.dp.toPx())
    )
}

/** ── JUPITER (Banded Gas Giant with Great Red Spot) ── */
private fun DrawScope.drawJupiterSphere(center: Offset, radius: Float, phase: Float, glow: Boolean) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE8E2D6),
                Color(0xFFC4B8A6),
                Color(0xFF7A6E5E)
            ),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.15f
        ),
        center = center,
        radius = radius
    )

    // Parallel turbulent storm belts
    val bandHeights = listOf(-0.55f, -0.25f, 0.05f, 0.35f, 0.65f)
    val bandColors = listOf(
        Color(0xFF6E5C48).copy(alpha = 0.40f),
        Color(0xFF8A745E).copy(alpha = 0.50f),
        Color(0xFF5E4E3E).copy(alpha = 0.45f),
        Color(0xFF8A745E).copy(alpha = 0.50f),
        Color(0xFF6E5C48).copy(alpha = 0.35f)
    )

    bandHeights.forEachIndexed { i, relY ->
        val y = center.y + (radius * relY)
        val halfW = kotlin.math.sqrt((radius * radius - (y - center.y) * (y - center.y)).coerceAtLeast(0f))
        if (halfW > 1f) {
            drawLine(
                color = bandColors[i],
                start = Offset(center.x - halfW, y),
                end = Offset(center.x + halfW, y),
                strokeWidth = radius * 0.14f
            )
        }
    }

    // The Great Red Spot (Anticyclonic storm oval)
    val spotCenter = Offset(center.x + radius * 0.24f, center.y + radius * 0.28f)
    drawOval(
        color = Color(0xFFA86E56).copy(alpha = 0.65f),
        topLeft = Offset(spotCenter.x - radius * 0.18f, spotCenter.y - radius * 0.11f),
        size = Size(radius * 0.36f, radius * 0.22f)
    )

    // Limb outline
    drawCircle(
        color = Color(0xFFFFFFFF).copy(alpha = 0.5f),
        radius = radius,
        center = center,
        style = Stroke(width = 0.8.dp.toPx())
    )
}

/** ── MARS (Red Planet with White Polar Ice Cap & Basalt Plains) ── */
private fun DrawScope.drawMarsSphere(center: Offset, radius: Float, glow: Boolean) {
    // Rust iron-oxide ground
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE28864),
                Color(0xFFB85634),
                Color(0xFF5E2412)
            ),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.15f
        ),
        center = center,
        radius = radius
    )

    // Dark volcanic basalt patches (Syrtis Major)
    drawCircle(
        color = Color(0xFF38140A).copy(alpha = 0.35f),
        radius = radius * 0.38f,
        center = Offset(center.x + radius * 0.15f, center.y + radius * 0.12f)
    )

    // North Polar Ice Cap (Bright frozen CO2 & water ice)
    drawArc(
        color = Color(0xFFFFFFFF).copy(alpha = 0.85f),
        startAngle = 210f,
        sweepAngle = 120f,
        useCenter = true,
        topLeft = Offset(center.x - radius * 0.32f, center.y - radius * 0.98f),
        size = Size(radius * 0.64f, radius * 0.40f)
    )

    // Spherical limb
    drawCircle(
        color = Color(0xFFFFFFFF).copy(alpha = 0.4f),
        radius = radius,
        center = center,
        style = Stroke(width = 0.8.dp.toPx())
    )
}

/** ── VENUS (Dense Pearlescent Atmosphere) ── */
private fun DrawScope.drawVenusSphere(center: Offset, radius: Float, glow: Boolean) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFAF6EE),
                Color(0xFFE4D8C0),
                Color(0xFF9E8E72)
            ),
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.28f),
            radius = radius * 1.2f
        ),
        center = center,
        radius = radius
    )
    drawCircle(
        color = Color(0xFFFFFFFF).copy(alpha = 0.6f),
        radius = radius,
        center = center,
        style = Stroke(width = 0.8.dp.toPx())
    )
}

/** ── MERCURY (Cratered Hermian Crust) ── */
private fun DrawScope.drawMercurySphere(center: Offset, radius: Float, glow: Boolean) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFD8D8E0),
                Color(0xFFA8A8B4),
                Color(0xFF585864)
            ),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.15f
        ),
        center = center,
        radius = radius
    )
    drawCircle(
        color = Color(0xFF404048).copy(alpha = 0.4f),
        radius = radius * 0.22f,
        center = Offset(center.x - radius * 0.12f, center.y - radius * 0.08f)
    )
}

/** ── URANUS (Aquamarine Ice Giant with Faint Vertical Ring) ── */
private fun DrawScope.drawUranusSphere(center: Offset, radius: Float, glow: Boolean) {
    // Pale cyan / ice-silver sphere
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE0F4F8),
                Color(0xFF9ED2DC),
                Color(0xFF427A88)
            ),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.15f
        ),
        center = center,
        radius = radius
    )

    // Vertical faint ring system (Uranus has 98° axial tilt)
    drawOval(
        color = Color(0xFFFFFFFF).copy(alpha = 0.35f),
        topLeft = Offset(center.x - radius * 0.25f, center.y - radius * 1.4f),
        size = Size(radius * 0.5f, radius * 2.8f),
        style = Stroke(width = 1.dp.toPx())
    )
}

/** ── NEPTUNE (Supersonic Azure Giant) ── */
private fun DrawScope.drawNeptuneSphere(center: Offset, radius: Float, glow: Boolean) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF8ABEF8),
                Color(0xFF4285F4),
                Color(0xFF174EA6)
            ),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.15f
        ),
        center = center,
        radius = radius
    )
    drawLine(
        color = Color(0xFFFFFFFF).copy(alpha = 0.30f),
        start = Offset(center.x - radius * 0.7f, center.y - radius * 0.1f),
        end = Offset(center.x + radius * 0.7f, center.y - radius * 0.1f),
        strokeWidth = radius * 0.1f
    )
}

/** ── RAHU & KETU (Architectural Nodal Gyroscopes) ── */
private fun DrawScope.drawNodalCrossSphere(center: Offset, radius: Float, isNorthNode: Boolean) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFF8E8E93),
                Color(0xFF242428)
            ),
            center = center,
            radius = radius
        ),
        center = center,
        radius = radius
    )
    // Precision crosshairs
    val crossLen = radius * 0.65f
    drawLine(
        color = Color.White,
        start = Offset(center.x - crossLen, center.y),
        end = Offset(center.x + crossLen, center.y),
        strokeWidth = 1.2.dp.toPx()
    )
    drawLine(
        color = Color.White,
        start = Offset(center.x, center.y - crossLen),
        end = Offset(center.x, center.y + crossLen),
        strokeWidth = 1.2.dp.toPx()
    )
}

/** ── GENERIC FALLBACK ── */
private fun DrawScope.drawGenericCelestialSphere(center: Offset, radius: Float, name: String) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFB0B0B8),
                Color(0xFF505058)
            ),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.2f
        ),
        center = center,
        radius = radius
    )
}
