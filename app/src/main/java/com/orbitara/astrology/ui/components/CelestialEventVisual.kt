package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.CosmicEventsRepository.EventType
import kotlin.math.*

/**
 * An exquisite, high-art Canvas illustration for each astronomical celestial event type.
 *
 * Replaces generic stock web photographs with tailored, vector-sharp cosmic art:
 * - [EventType.SOLAR_ECLIPSE]: Sun Eclipse — obsidian moon, radiant solar corona, and the diamond ring burst.
 * - [EventType.LUNAR_ECLIPSE]: Moon Eclipse — rich copper-crimson blood moon with realistic lunar maria and Earth umbra.
 * - [EventType.METEOR_SHOWER]: Meteor Shower — deep violet night with blazing ion-trail meteors radiating from a constellation.
 * - [EventType.SUPERMOON]: Supermoon — majestic perigee full moon with atmospheric 22° diffraction halo and lunar maria.
 * - [EventType.CONJUNCTION]: Planetary Conjunction — close alignment of ringed giant and radiant evening star with harmonic resonance bridge.
 * - [EventType.OPPOSITION]: Opposition — 180° celestial axis alignment connecting the Sun, Earth, and fully illuminated peak-magnitude planet.
 * - [EventType.EQUINOX]: Equinox / Solstice — celestial equilibrium sphere divided into solar dawn and astral night with intersecting ecliptic rings.
 */
@Composable
fun CelestialEventVisual(
    eventType: EventType,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "celestial_event_anim")

    val pulse by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(3400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(1.0f) }
    }

    val rotationPhase by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(28000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "rotation"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    val meteorProgress by if (animated) {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "meteor"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (eventType) {
                EventType.SOLAR_ECLIPSE -> drawSolarEclipse(pulse, rotationPhase)
                EventType.LUNAR_ECLIPSE -> drawLunarEclipse(pulse)
                EventType.METEOR_SHOWER -> drawMeteorShower(meteorProgress, pulse)
                EventType.SUPERMOON -> drawSupermoon(pulse)
                EventType.CONJUNCTION -> drawConjunction(pulse, rotationPhase)
                EventType.OPPOSITION -> drawOpposition(pulse)
                EventType.EQUINOX -> drawEquinox(pulse, rotationPhase)
                EventType.FULL_MOON -> drawSupermoon(pulse)
                EventType.RETROGRADE -> drawConjunction(pulse, rotationPhase)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 1. SOLAR ECLIPSE (Sun Eclipse)
// ─────────────────────────────────────────────────────────────────────────────
private fun DrawScope.drawSolarEclipse(pulse: Float, rotationPhase: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val moonRadius = min(size.width, size.height) * 0.32f
    val maxRadius = max(size.width, size.height) * 0.85f

    // Deep cosmic backdrop
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF160E2A),
                Color(0xFF0B0718),
                Color(0xFF030308)
            ),
            center = center,
            radius = maxRadius
        )
    )

    // Background starfield
    drawSubtleStarfield(center, moonRadius * 1.5f)

    // Outer diffuse solar corona aura
    val outerCoronaRadius = moonRadius * 2.3f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x70FFAF38),
                Color(0x35FF8014),
                Color(0x12FF5E00),
                Color.Transparent
            ),
            center = center,
            radius = outerCoronaRadius
        ),
        radius = outerCoronaRadius,
        center = center
    )

    // Coronal streamers (radiating plasma rays)
    val rayCount = 28
    for (i in 0 until rayCount) {
        val baseAngle = (i * (360f / rayCount) + (rotationPhase * 0.15f)) % 360f
        val rad = Math.toRadians(baseAngle.toDouble())
        val rayLengthMult = 1.3f + 0.55f * sin((i * 3.7 + rotationPhase * 0.05)).toFloat().absoluteValue
        val rayEnd = Offset(
            center.x + (moonRadius * rayLengthMult * pulse) * cos(rad).toFloat(),
            center.y + (moonRadius * rayLengthMult * pulse) * sin(rad).toFloat()
        )
        val alpha = (0.15f + 0.25f * cos((i * 2.1)).toFloat().absoluteValue)
        drawLine(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFD166).copy(alpha = alpha), Color.Transparent),
                center = center,
                radius = moonRadius * rayLengthMult * pulse
            ),
            start = Offset(
                center.x + moonRadius * 0.95f * cos(rad).toFloat(),
                center.y + moonRadius * 0.95f * sin(rad).toFloat()
            ),
            end = rayEnd,
            strokeWidth = 2.5f + (i % 3) * 1.5f,
            cap = StrokeCap.Round
        )
    }

    // Inner intense corona rim
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color.Transparent,
                Color(0x40FFAE33),
                Color(0xAAFFF3D4),
                Color(0x60FFE299),
                Color.Transparent
            ),
            center = center,
            radius = moonRadius * 1.18f
        ),
        radius = moonRadius * 1.18f,
        center = center
    )

    // Pitch-black Moon disc (new moon occulting the sun)
    drawCircle(
        color = Color(0xFF050508),
        radius = moonRadius,
        center = center
    )

    // Faint atmospheric rim illumination on opposing edge
    drawArc(
        color = Color(0x30FFDF9E),
        startAngle = 120f,
        sweepAngle = 120f,
        useCenter = false,
        topLeft = Offset(center.x - moonRadius, center.y - moonRadius),
        size = Size(moonRadius * 2f, moonRadius * 2f),
        style = Stroke(width = 1.5f)
    )

    // The iconic "Diamond Ring" effect (Baily's bead breakout flare)
    val flareAngleDeg = -42f
    val flareRad = Math.toRadians(flareAngleDeg.toDouble())
    val flarePos = Offset(
        center.x + moonRadius * cos(flareRad).toFloat(),
        center.y + moonRadius * sin(flareRad).toFloat()
    )

    // Diamond ring outer flare glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xCCFFEAA7),
                Color(0x55FFC048),
                Color.Transparent
            ),
            center = flarePos,
            radius = moonRadius * 0.55f * pulse
        ),
        radius = moonRadius * 0.55f * pulse,
        center = flarePos
    )

    // Diamond ring sharp 4-point starlight spikes
    drawDiamondStar(flarePos, size = moonRadius * 0.45f * pulse, color = Color(0xFFFFF7DD))

    // Intense diamond core
    drawCircle(
        color = Color.White,
        radius = 5.5f * pulse,
        center = flarePos
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. LUNAR ECLIPSE (Blood Moon)
// ─────────────────────────────────────────────────────────────────────────────
private fun DrawScope.drawLunarEclipse(pulse: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val moonRadius = min(size.width, size.height) * 0.33f
    val maxRadius = max(size.width, size.height) * 0.85f

    // Deep cosmic velvet background
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF1A0A16),
                Color(0xFF0F0612),
                Color(0xFF040207)
            ),
            center = center,
            radius = maxRadius
        )
    )

    // Background stars
    drawSubtleStarfield(center, moonRadius * 1.35f)

    // Earth's atmospheric refraction penumbra glow (blood red halo)
    val haloRadius = moonRadius * 1.45f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x4AE54332),
                Color(0x20B82B1E),
                Color(0x0AE54332),
                Color.Transparent
            ),
            center = center,
            radius = haloRadius
        ),
        radius = haloRadius,
        center = center
    )

    // The Blood Moon sphere — rich copper, terracotta, and burnt-ember radial gradient
    val lightOffset = Offset(center.x - moonRadius * 0.25f, center.y + moonRadius * 0.15f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFF2684B), // Warm glowing copper highlight
                Color(0xFFD4442A), // Rich carmine
                Color(0xFFA82B1B), // Burnt sienna
                Color(0xFF6B140B), // Deep umber
                Color(0xFF2E0705)  // Eclipse shadow core
            ),
            center = lightOffset,
            radius = moonRadius * 1.25f
        ),
        radius = moonRadius,
        center = center
    )

    // Lunar Maria (authentic basalt sea patterns in semi-transparent dusky charcoal)
    val mariaPaint = Color(0x381F0504)
    // Mare Imbrium
    drawOval(
        color = mariaPaint,
        topLeft = Offset(center.x - moonRadius * 0.62f, center.y - moonRadius * 0.58f),
        size = Size(moonRadius * 0.52f, moonRadius * 0.42f)
    )
    // Mare Serenitatis & Tranquillitatis
    drawOval(
        color = mariaPaint,
        topLeft = Offset(center.x - moonRadius * 0.18f, center.y - moonRadius * 0.42f),
        size = Size(moonRadius * 0.65f, moonRadius * 0.48f)
    )
    // Oceanus Procellarum
    drawOval(
        color = mariaPaint,
        topLeft = Offset(center.x - moonRadius * 0.75f, center.y - moonRadius * 0.15f),
        size = Size(moonRadius * 0.48f, moonRadius * 0.68f)
    )
    // Mare Nubium
    drawOval(
        color = mariaPaint,
        topLeft = Offset(center.x - moonRadius * 0.32f, center.y + moonRadius * 0.18f),
        size = Size(moonRadius * 0.44f, moonRadius * 0.38f)
    )

    // Earth's curved Umbra shadow sweep (deep darkness engulfing the upper-right limb)
    val umbraCenter = Offset(center.x + moonRadius * 0.48f, center.y - moonRadius * 0.42f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x99100203),
                Color(0x60260706),
                Color.Transparent
            ),
            center = umbraCenter,
            radius = moonRadius * 0.95f
        ),
        radius = moonRadius * 0.95f,
        center = umbraCenter
    )

    // Delicate backlit crescent rim catching refracted sunlight through Earth's atmosphere
    drawArc(
        brush = Brush.sweepGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xCCFF9B7B),
                Color(0xFFFFBF9E),
                Color.Transparent
            ),
            center = center
        ),
        startAngle = 100f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(center.x - moonRadius, center.y - moonRadius),
        size = Size(moonRadius * 2f, moonRadius * 2f),
        style = Stroke(width = 2.dp.toPx())
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. METEOR SHOWER (Perseids / Geminids)
// ─────────────────────────────────────────────────────────────────────────────
private fun DrawScope.drawMeteorShower(meteorProgress: Float, pulse: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val maxDim = max(size.width, size.height)

    // Midnight celestial violet gradient
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF13092A),
                Color(0xFF09041A),
                Color(0xFF03010B)
            ),
            center = Offset(size.width * 0.8f, size.height * 0.2f),
            radius = maxDim * 0.9f
        )
    )

    // Constellation / Radiant Point (upper right corner)
    val radiantCenter = Offset(size.width * 0.82f, size.height * 0.2f)
    val starNodes = listOf(
        Offset(radiantCenter.x - 30f, radiantCenter.y - 20f),
        Offset(radiantCenter.x + 15f, radiantCenter.y - 35f),
        Offset(radiantCenter.x + 40f, radiantCenter.y + 10f),
        radiantCenter,
        Offset(radiantCenter.x - 20f, radiantCenter.y + 35f),
        Offset(radiantCenter.x + 25f, radiantCenter.y + 45f)
    )

    // Constellation connecting lines
    for (i in 0 until starNodes.size - 1) {
        drawLine(
            color = Color(0x28D4AF37),
            start = starNodes[i],
            end = starNodes[i + 1],
            strokeWidth = 1.dp.toPx()
        )
    }
    // Star nodes
    for (node in starNodes) {
        drawCircle(color = Color(0x80FFE58F), radius = 2.2f, center = node)
    }

    // Dense background starfield
    drawSubtleStarfield(center, excludeRadius = 0f, count = 55)

    // Angle of meteors: flowing diagonally from upper-right (~-38°) toward lower-left
    val angleRad = Math.toRadians(142.0)
    val dirVector = Offset(cos(angleRad).toFloat(), sin(angleRad).toFloat())

    // Meteors definitions: (startOffset, length, speedFactor, primary)
    val meteors = listOf(
        Triple(
            Offset(size.width * 0.85f, size.height * 0.15f),
            maxDim * 0.52f,
            1.0f
        ),
        Triple(
            Offset(size.width * 0.70f, size.height * 0.35f),
            maxDim * 0.34f,
            0.85f
        ),
        Triple(
            Offset(size.width * 0.95f, size.height * 0.40f),
            maxDim * 0.28f,
            1.15f
        ),
        Triple(
            Offset(size.width * 0.55f, size.height * 0.10f),
            maxDim * 0.38f,
            0.95f
        ),
        Triple(
            Offset(size.width * 0.40f, size.height * 0.30f),
            maxDim * 0.25f,
            1.3f
        )
    )

    meteors.forEachIndexed { index, (origin, length, speedMult) ->
        val effectiveProgress = (meteorProgress * speedMult + index * 0.28f) % 1.0f
        val headDistance = length * effectiveProgress * 1.8f
        val headPos = Offset(
            origin.x + dirVector.x * headDistance,
            origin.y + dirVector.y * headDistance
        )
        val tailLength = length * (0.4f + 0.6f * effectiveProgress.coerceIn(0.1f, 1f))
        val tailPos = Offset(
            headPos.x - dirVector.x * tailLength,
            headPos.y - dirVector.y * tailLength
        )

        val isHero = index == 0
        val alpha = sin(effectiveProgress * Math.PI).toFloat().coerceIn(0f, 1f)

        if (alpha > 0.05f) {
            // Ionized particle tail
            val tailBrush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    (if (isHero) Color(0x609D4EDD) else Color(0x3064DFDF)).copy(alpha = alpha * 0.6f),
                    (if (isHero) Color(0xFF64DFDF) else Color(0xFF80FFDB)).copy(alpha = alpha * 0.9f),
                    Color.White.copy(alpha = alpha)
                ),
                start = tailPos,
                end = headPos
            )

            // Outer soft luminous trail
            drawLine(
                brush = tailBrush,
                start = tailPos,
                end = headPos,
                strokeWidth = if (isHero) 5.dp.toPx() else 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Inner razor-sharp core streak
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = tailPos,
                end = headPos,
                strokeWidth = if (isHero) 2.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Brilliant Meteor Head
            val headGlowRadius = (if (isHero) 12.dp.toPx() else 6.dp.toPx()) * pulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = alpha),
                        Color(0x8064DFDF).copy(alpha = alpha),
                        Color.Transparent
                    ),
                    center = headPos,
                    radius = headGlowRadius
                ),
                radius = headGlowRadius,
                center = headPos
            )

            if (isHero) {
                // Starlight sparkle at the leading edge
                drawDiamondStar(headPos, size = 16.dp.toPx() * pulse, color = Color.White.copy(alpha = alpha))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 4. SUPERMOON (Perigee Full Moon)
// ─────────────────────────────────────────────────────────────────────────────
private fun DrawScope.drawSupermoon(pulse: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val moonRadius = min(size.width, size.height) * 0.35f
    val maxRadius = max(size.width, size.height) * 0.85f

    // Cosmic deep blue velvet sky
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF0D1730),
                Color(0xFF060C1C),
                Color(0xFF02040C)
            ),
            center = center,
            radius = maxRadius
        )
    )

    // Background starfield
    drawSubtleStarfield(center, moonRadius * 1.5f)

    // Atmospheric 22° Lunar Optical Diffraction Halo (outer iridescent ring)
    val haloRadius = moonRadius * 1.65f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x35E0F2FE),
                Color(0x18B9E6FE),
                Color(0x0ADBF4FE),
                Color.Transparent
            ),
            center = center,
            radius = haloRadius
        ),
        radius = haloRadius,
        center = center
    )
    drawCircle(
        color = Color(0x30BAE6FD),
        radius = haloRadius * 0.96f,
        center = center,
        style = Stroke(width = 1.2.dp.toPx())
    )

    // Inner atmospheric moon glow
    val innerGlowRadius = moonRadius * 1.22f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x60FFFDF5),
                Color(0x30E0F2FE),
                Color.Transparent
            ),
            center = center,
            radius = innerGlowRadius
        ),
        radius = innerGlowRadius,
        center = center
    )

    // The Supermoon Disc — pearlescent silver-ivory luminous sphere
    val lightOffset = Offset(center.x - moonRadius * 0.15f, center.y - moonRadius * 0.15f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFDF5), // Pure pearl highlight
                Color(0xFFF5EFE1), // Warm ivory
                Color(0xFFDFD6C3), // Pale silver moonrock
                Color(0xFFBBB19C), // Dusky lunar basalt
                Color(0xFF918671)  // Rim shadow
            ),
            center = lightOffset,
            radius = moonRadius * 1.2f
        ),
        radius = moonRadius,
        center = center
    )

    // Realistic Lunar Maria (basalt sea basins)
    val basaltColor = Color(0x2E4A4438)
    // Mare Imbrium (Sea of Rains)
    drawOval(
        color = basaltColor,
        topLeft = Offset(center.x - moonRadius * 0.65f, center.y - moonRadius * 0.62f),
        size = Size(moonRadius * 0.58f, moonRadius * 0.48f)
    )
    // Mare Serenitatis & Tranquillitatis
    drawOval(
        color = basaltColor,
        topLeft = Offset(center.x - moonRadius * 0.20f, center.y - moonRadius * 0.45f),
        size = Size(moonRadius * 0.70f, moonRadius * 0.52f)
    )
    // Oceanus Procellarum
    drawOval(
        color = basaltColor,
        topLeft = Offset(center.x - moonRadius * 0.82f, center.y - moonRadius * 0.20f),
        size = Size(moonRadius * 0.52f, moonRadius * 0.72f)
    )
    // Mare Nubium & Humorum
    drawOval(
        color = basaltColor,
        topLeft = Offset(center.x - moonRadius * 0.40f, center.y + moonRadius * 0.15f),
        size = Size(moonRadius * 0.50f, moonRadius * 0.42f)
    )

    // Tycho Crater Ray System
    val tychoPos = Offset(center.x - moonRadius * 0.12f, center.y + moonRadius * 0.58f)
    val rayCount = 8
    for (i in 0 until rayCount) {
        val angle = i * (360f / rayCount)
        val rad = Math.toRadians(angle.toDouble())
        val rayEnd = Offset(
            tychoPos.x + moonRadius * 0.5f * cos(rad).toFloat(),
            tychoPos.y + moonRadius * 0.5f * sin(rad).toFloat()
        )
        drawLine(
            color = Color(0x35FFFFFF),
            start = tychoPos,
            end = rayEnd,
            strokeWidth = 1.2.dp.toPx()
        )
    }
    drawCircle(color = Color(0xCCFFFFFF), radius = 3.dp.toPx(), center = tychoPos)
}

// ─────────────────────────────────────────────────────────────────────────────
// 5. PLANETARY CONJUNCTION (Alignment of Ringed Giant & Venus)
// ─────────────────────────────────────────────────────────────────────────────
private fun DrawScope.drawConjunction(pulse: Float, rotationPhase: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val maxRadius = max(size.width, size.height) * 0.85f

    // Deep cosmic indigo gradient
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF0F1738),
                Color(0xFF080D22),
                Color(0xFF030510)
            ),
            center = center,
            radius = maxRadius
        )
    )

    // Background stars
    drawSubtleStarfield(center, excludeRadius = 0f, count = 45)

    // Intersecting orbital paths (golden and cyan hairline ellipses)
    val orbit1Bounds = Size(size.width * 0.85f, size.height * 0.70f)
    val orbit1TopLeft = Offset(center.x - orbit1Bounds.width * 0.5f, center.y - orbit1Bounds.height * 0.5f)
    drawOval(
        color = Color(0x30D4AF37),
        topLeft = orbit1TopLeft,
        size = orbit1Bounds,
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 10f), 0f))
    )

    val orbit2Bounds = Size(size.width * 0.70f, size.height * 0.85f)
    val orbit2TopLeft = Offset(center.x - orbit2Bounds.width * 0.5f, center.y - orbit2Bounds.height * 0.5f)
    drawOval(
        color = Color(0x2564DFDF),
        topLeft = orbit2TopLeft,
        size = orbit2Bounds,
        style = Stroke(width = 1.dp.toPx())
    )

    // Positions of the two conjunction planets
    val planet1Pos = Offset(center.x - size.width * 0.16f, center.y + size.height * 0.05f) // Saturn / Jupiter
    val planet2Pos = Offset(center.x + size.width * 0.18f, center.y - size.height * 0.06f) // Venus

    // Harmonic Resonance Bridge connecting the two worlds
    drawLine(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0x70D4AF37),
                Color(0xAAFFFFFF),
                Color(0x7064DFDF)
            ),
            start = planet1Pos,
            end = planet2Pos
        ),
        start = planet1Pos,
        end = planet2Pos,
        strokeWidth = 1.5.dp.toPx()
    )

    // Center harmonic sparkle
    val midPos = Offset((planet1Pos.x + planet2Pos.x) * 0.5f, (planet1Pos.y + planet2Pos.y) * 0.5f)
    drawDiamondStar(midPos, size = 12.dp.toPx() * pulse, color = Color(0xCCFFEAA7))

    // ── Planet 1: Ringed Giant (Saturn aesthetic) ──
    val p1Radius = min(size.width, size.height) * 0.14f

    // Saturn outer glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x30E0B066), Color.Transparent),
            center = planet1Pos,
            radius = p1Radius * 2.2f
        ),
        radius = p1Radius * 2.2f,
        center = planet1Pos
    )

    // Back half of Saturn's Rings
    val ringSize = Size(p1Radius * 3.4f, p1Radius * 1.1f)
    val ringTopLeft = Offset(planet1Pos.x - ringSize.width * 0.5f, planet1Pos.y - ringSize.height * 0.5f)
    drawOval(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0x50D4AF37),
                Color(0x80F3E5AB),
                Color(0x50D4AF37)
            )
        ),
        topLeft = ringTopLeft,
        size = ringSize,
        style = Stroke(width = 4.dp.toPx())
    )

    // Saturn Globe with banded clouds
    drawCircle(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFF5E6C8),
                Color(0xFFE2C99B),
                Color(0xFFC7A774),
                Color(0xFFA8824D),
                Color(0xFF785628)
            ),
            start = Offset(planet1Pos.x, planet1Pos.y - p1Radius),
            end = Offset(planet1Pos.x, planet1Pos.y + p1Radius)
        ),
        radius = p1Radius,
        center = planet1Pos
    )

    // Front half of Saturn's Rings
    drawArc(
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0x70D4AF37),
                Color(0xB0FFF3D4),
                Color(0x70D4AF37)
            )
        ),
        startAngle = 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = ringTopLeft,
        size = ringSize,
        style = Stroke(width = 4.dp.toPx())
    )

    // ── Planet 2: Brilliant Evening Star (Venus) ──
    val p2Radius = min(size.width, size.height) * 0.10f

    // Venus radiant flare halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xCCFFFFFF),
                Color(0x7064DFDF),
                Color(0x2070E0D0),
                Color.Transparent
            ),
            center = planet2Pos,
            radius = p2Radius * 3.0f * pulse
        ),
        radius = p2Radius * 3.0f * pulse,
        center = planet2Pos
    )

    // Venus globe
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFE0F7FA), Color(0xFF80DEEA)),
            center = planet2Pos,
            radius = p2Radius
        ),
        radius = p2Radius,
        center = planet2Pos
    )

    // Brilliant 4-point starlight spikes on Venus
    drawDiamondStar(planet2Pos, size = p2Radius * 2.8f * pulse, color = Color.White)
}

// ─────────────────────────────────────────────────────────────────────────────
// 6. OPPOSITION (180° Celestial Meridian Axis)
// ─────────────────────────────────────────────────────────────────────────────
private fun DrawScope.drawOpposition(pulse: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val maxDim = max(size.width, size.height)

    // Deep cosmic backdrop
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF101228),
                Color(0xFF070815),
                Color(0xFF020308)
            ),
            center = center,
            radius = maxDim * 0.85f
        )
    )

    // Background starfield
    drawSubtleStarfield(center, excludeRadius = 0f, count = 40)

    // Celestial Meridian Axis (golden 180° alignment baseline)
    val leftEdge = Offset(0f, center.y)
    val rightEdge = Offset(size.width, center.y)
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(
                Color(0x30FFAE33),
                Color(0x80FFE58F),
                Color(0xCCFFFFFF),
                Color(0x80FF7043),
                Color(0x30FF7043)
            )
        ),
        start = leftEdge,
        end = rightEdge,
        strokeWidth = 1.2.dp.toPx()
    )

    // Meridian Degree Tick Marks
    val tickCount = 12
    for (i in 0..tickCount) {
        val x = size.width * (i.toFloat() / tickCount)
        val tickHeight = if (i == 0 || i == tickCount / 2 || i == tickCount) 12.dp.toPx() else 6.dp.toPx()
        drawLine(
            color = Color(0x40D4AF37),
            start = Offset(x, center.y - tickHeight * 0.5f),
            end = Offset(x, center.y + tickHeight * 0.5f),
            strokeWidth = 1.dp.toPx()
        )
    }

    // ── Three Aligning Bodies in Opposition ──
    val sunPos = Offset(size.width * 0.16f, center.y)
    val earthPos = Offset(size.width * 0.50f, center.y)
    val marsPos = Offset(size.width * 0.84f, center.y)

    // 1. Radiant Sun (Left)
    val sunRadius = min(size.width, size.height) * 0.12f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFF7C2), Color(0xFFFFAE33), Color(0x30FF7043), Color.Transparent),
            center = sunPos,
            radius = sunRadius * 2.5f * pulse
        ),
        radius = sunRadius * 2.5f * pulse,
        center = sunPos
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, Color(0xFFFFD166), Color(0xFFFF8C00)),
            center = sunPos,
            radius = sunRadius
        ),
        radius = sunRadius,
        center = sunPos
    )

    // 2. Earth / Observer Vantage (Center)
    val earthRadius = min(size.width, size.height) * 0.08f
    drawCircle(
        color = Color(0x303A86FF),
        radius = earthRadius * 1.5f * pulse,
        center = earthPos
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF64B5F6), Color(0xFF1976D2), Color(0xFF0D47A1)),
            center = Offset(earthPos.x - earthRadius * 0.2f, earthPos.y - earthRadius * 0.2f),
            radius = earthRadius * 1.2f
        ),
        radius = earthRadius,
        center = earthPos
    )
    drawCircle(color = Color(0x55FFFFFF), radius = earthRadius * 0.4f, center = Offset(earthPos.x - 3f, earthPos.y - 3f))

    // 3. Opposed Planet at Peak Magnitude (Right, e.g. Mars / Jupiter)
    val oppRadius = min(size.width, size.height) * 0.13f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x60FF5722),
                Color(0x30FF8A65),
                Color.Transparent
            ),
            center = marsPos,
            radius = oppRadius * 2.6f * pulse
        ),
        radius = oppRadius * 2.6f * pulse,
        center = marsPos
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFCCBC),
                Color(0xFFFF7043),
                Color(0xFFD84315),
                Color(0xFFBF360C)
            ),
            center = Offset(marsPos.x - oppRadius * 0.15f, marsPos.y),
            radius = oppRadius * 1.2f
        ),
        radius = oppRadius,
        center = marsPos
    )

    // Diamond flare on opposed planet indicating peak magnitude
    drawDiamondStar(marsPos, size = oppRadius * 1.8f * pulse, color = Color(0xCCFFE0B2))
}

// ─────────────────────────────────────────────────────────────────────────────
// 7. EQUINOX / SOLSTICE (Celestial Equilibrium of Light & Dark)
// ─────────────────────────────────────────────────────────────────────────────
private fun DrawScope.drawEquinox(pulse: Float, rotationPhase: Float) {
    val center = Offset(size.width * 0.5f, size.height * 0.5f)
    val globeRadius = min(size.width, size.height) * 0.32f
    val maxDim = max(size.width, size.height)

    // Deep cosmos background
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF10142A),
                Color(0xFF070918),
                Color(0xFF02030A)
            ),
            center = center,
            radius = maxDim * 0.85f
        )
    )

    // Starfield in the astral quadrants
    drawSubtleStarfield(center, globeRadius * 1.3f, count = 40)

    // Left Hemisphere: Solar Dawn (Warm Gold / Amber)
    drawArc(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF3D4),
                Color(0xFFFFB84D),
                Color(0xFFE65100),
                Color(0xFFBF360C)
            ),
            center = Offset(center.x - globeRadius * 0.3f, center.y),
            radius = globeRadius * 1.2f
        ),
        startAngle = 90f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(center.x - globeRadius, center.y - globeRadius),
        size = Size(globeRadius * 2f, globeRadius * 2f)
    )

    // Right Hemisphere: Astral Night (Deep Indigo / Violet Starry Void)
    drawArc(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFF262C66),
                Color(0xFF141944),
                Color(0xFF0A0D28)
            ),
            center = Offset(center.x + globeRadius * 0.3f, center.y),
            radius = globeRadius * 1.2f
        ),
        startAngle = 270f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(center.x - globeRadius, center.y - globeRadius),
        size = Size(globeRadius * 2f, globeRadius * 2f)
    )

    // Crescent Moon resting in the night hemisphere
    val moonCenter = Offset(center.x + globeRadius * 0.42f, center.y - globeRadius * 0.15f)
    val moonR = globeRadius * 0.18f
    drawCircle(color = Color(0xFFEDE7F6), radius = moonR, center = moonCenter)
    drawCircle(color = Color(0xFF141944), radius = moonR * 0.85f, center = Offset(moonCenter.x - moonR * 0.45f, moonCenter.y - moonR * 0.2f))

    // Golden Solar Rays radiating outward from the Day hemisphere
    val rayCount = 10
    for (i in 0 until rayCount) {
        val angle = 105f + i * (150f / rayCount)
        val rad = Math.toRadians(angle.toDouble())
        val rayEnd = Offset(
            center.x + globeRadius * (1.3f + 0.15f * sin((i + rotationPhase * 0.1)).toFloat()) * cos(rad).toFloat(),
            center.y + globeRadius * (1.3f + 0.15f * sin((i + rotationPhase * 0.1)).toFloat()) * sin(rad).toFloat()
        )
        drawLine(
            color = Color(0x35FFAE33),
            start = Offset(center.x + globeRadius * cos(rad).toFloat(), center.y + globeRadius * sin(rad).toFloat()),
            end = rayEnd,
            strokeWidth = 1.5.dp.toPx()
        )
    }

    // Razor-sharp Terminator Line dividing Day & Night
    drawLine(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xCCFFFFFF),
                Color(0xFFFFD166),
                Color(0xCCFFFFFF),
                Color.Transparent
            )
        ),
        start = Offset(center.x, center.y - globeRadius),
        end = Offset(center.x, center.y + globeRadius),
        strokeWidth = 1.5.dp.toPx()
    )

    // Celestial Equator (Horizontal Golden Ring)
    val eqBounds = Size(globeRadius * 2.3f, globeRadius * 0.65f)
    val eqTopLeft = Offset(center.x - eqBounds.width * 0.5f, center.y - eqBounds.height * 0.5f)
    drawOval(
        color = Color(0x60D4AF37),
        topLeft = eqTopLeft,
        size = eqBounds,
        style = Stroke(width = 1.2.dp.toPx())
    )

    // Ecliptic Ring (tilted at Earth's 23.4° axial obliquity)
    rotate(degrees = 23.4f, pivot = center) {
        drawOval(
            color = Color(0x6064DFDF),
            topLeft = eqTopLeft,
            size = eqBounds,
            style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f))
        )
    }

    // Golden Equinox Equilibrium Star Node at the intersection
    drawDiamondStar(center, size = 16.dp.toPx() * pulse, color = Color(0xFFFFF2B2))
    drawCircle(color = Color.White, radius = 3.5.dp.toPx() * pulse, center = center)
}

// ─────────────────────────────────────────────────────────────────────────────
// Shared Vector Art Drawing Helpers
// ─────────────────────────────────────────────────────────────────────────────

private fun DrawScope.drawDiamondStar(center: Offset, size: Float, color: Color) {
    val half = size * 0.5f
    val path = Path().apply {
        moveTo(center.x, center.y - size)
        quadraticBezierTo(center.x, center.y, center.x + half, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y + size)
        quadraticBezierTo(center.x, center.y, center.x - half, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y - size)
        close()
    }
    drawPath(path = path, color = color)

    val crossPath = Path().apply {
        moveTo(center.x - size, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y + half)
        quadraticBezierTo(center.x, center.y, center.x + size, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y - half)
        quadraticBezierTo(center.x, center.y, center.x - size, center.y)
        close()
    }
    drawPath(path = crossPath, color = color)
}

private fun DrawScope.drawSubtleStarfield(center: Offset, excludeRadius: Float, count: Int = 36) {
    val starCoords = listOf(
        Pair(0.08f, 0.12f), Pair(0.15f, 0.28f), Pair(0.22f, 0.09f), Pair(0.31f, 0.22f),
        Pair(0.12f, 0.72f), Pair(0.19f, 0.88f), Pair(0.28f, 0.78f), Pair(0.06f, 0.54f),
        Pair(0.88f, 0.14f), Pair(0.79f, 0.26f), Pair(0.92f, 0.32f), Pair(0.85f, 0.08f),
        Pair(0.75f, 0.76f), Pair(0.82f, 0.89f), Pair(0.91f, 0.68f), Pair(0.68f, 0.85f),
        Pair(0.48f, 0.06f), Pair(0.55f, 0.12f), Pair(0.45f, 0.92f), Pair(0.52f, 0.88f),
        Pair(0.05f, 0.38f), Pair(0.95f, 0.48f), Pair(0.38f, 0.08f), Pair(0.62f, 0.07f),
        Pair(0.18f, 0.45f), Pair(0.82f, 0.55f), Pair(0.25f, 0.62f), Pair(0.75f, 0.38f),
        Pair(0.11f, 0.94f), Pair(0.89f, 0.94f), Pair(0.04f, 0.82f), Pair(0.96f, 0.18f),
        Pair(0.34f, 0.94f), Pair(0.66f, 0.94f), Pair(0.42f, 0.15f), Pair(0.58f, 0.15f)
    )

    for (i in 0 until min(count, starCoords.size)) {
        val (normX, normY) = starCoords[i]
        val pos = Offset(size.width * normX, size.height * normY)
        val dist = (pos - center).getDistance()
        if (dist > excludeRadius) {
            val starRadius = if (i % 5 == 0) 1.8.dp.toPx() else 1.0.dp.toPx()
            val alpha = if (i % 3 == 0) 0.85f else if (i % 2 == 0) 0.55f else 0.35f
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = starRadius,
                center = pos
            )
        }
    }
}
