package com.orbitara.astrology.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.AccentPurple
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * Museum-grade 3D planetary sphere visual.
 *
 * Provides realistic spherical lighting, atmospheric limb scattering, and bespoke
 * celestial badge rendering for non-physical astrological points (Ascendant, Nodes, Chiron).
 */
@Composable
fun PlanetSphereVisual(
    planetName: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    showAtmosphereGlow: Boolean = true,
    preferPhotographicTexture: Boolean = true
) {
    val drawableRes = getPlanetDrawable(planetName)
    val symbol = getPlanetSymbol(planetName)
    val auraColor = getPlanetAuraColor(planetName)

    if (preferPhotographicTexture && drawableRes != null) {
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            // ── 1. Atmospheric Limb Glow & Corona ──
            if (showAtmosphereGlow) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        auraColor.copy(alpha = 0.45f),
                                        auraColor.copy(alpha = 0.15f),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = this.size.minDimension * 0.72f
                                )
                            )
                        }
                )
            }

            // ── 2. Photographic Surface with 3D Spherical Shading ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (showAtmosphereGlow) size * 0.08f else 0.dp)
                    .clip(CircleShape)
            ) {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = planetName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                // 3D Spherical terminator shadow and specular rim light
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = this.size.width
                    val h = this.size.height

                    // Specular highlight (top-left)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            center = Offset(w * 0.32f, h * 0.30f),
                            radius = w * 0.45f
                        )
                    )

                    // Terminator shadow (bottom-right limb darkening)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.65f)
                            ),
                            center = Offset(w * 0.35f, h * 0.35f),
                            radius = w * 0.68f
                        )
                    )

                    // Atmospheric edge refraction ring
                    drawCircle(
                        color = auraColor.copy(alpha = 0.35f),
                        radius = (w / 2f) - 0.75.dp.toPx(),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
    } else {
        // ── 3. Bespoke Celestial Alchemical Badge for Points & Asteroids ──
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SystemDarkElevated,
                            Color(0xFF0C0C12)
                        )
                    )
                )
                .border(
                    width = 0.85.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            auraColor.copy(alpha = 0.85f),
                            AccentGold.copy(alpha = 0.30f)
                        )
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxR = (this.size.minDimension / 2f) - 2.dp.toPx()
                // Inner concentric hairline
                drawCircle(
                    color = auraColor.copy(alpha = 0.25f),
                    radius = maxR * 0.75f,
                    style = Stroke(width = 0.75.dp.toPx())
                )
            }

            Text(
                text = symbol,
                color = AccentIvory,
                fontWeight = FontWeight.Light,
                fontSize = (size.value * 0.46f).sp
            )
        }
    }
}

private fun getPlanetDrawable(name: String): Int? {
    return when (name.lowercase()) {
        "sun" -> com.orbitara.astrology.R.drawable.planet_sun
        "moon" -> com.orbitara.astrology.R.drawable.planet_moon
        "mercury" -> com.orbitara.astrology.R.drawable.planet_mercury
        "venus" -> com.orbitara.astrology.R.drawable.planet_venus
        "mars" -> com.orbitara.astrology.R.drawable.planet_mars
        "jupiter" -> com.orbitara.astrology.R.drawable.planet_jupiter
        "saturn" -> com.orbitara.astrology.R.drawable.planet_saturn
        "uranus" -> com.orbitara.astrology.R.drawable.planet_uranus
        "neptune" -> com.orbitara.astrology.R.drawable.planet_neptune
        "pluto" -> com.orbitara.astrology.R.drawable.planet_pluto
        "rahu" -> com.orbitara.astrology.R.drawable.transit_rahu
        "ketu" -> com.orbitara.astrology.R.drawable.transit_ketu
        else -> null
    }
}

private fun getPlanetAuraColor(name: String): Color {
    return when (name.lowercase()) {
        "sun" -> Color(0xFFFFB300)
        "moon" -> Color(0xFFE0E0E6)
        "mercury" -> Color(0xFF81D4FA)
        "venus" -> Color(0xFFFFD54F)
        "mars" -> Color(0xFFFF5722)
        "jupiter" -> Color(0xFFFFB74D)
        "saturn" -> Color(0xFFD7CCC8)
        "uranus" -> Color(0xFF80DEEA)
        "neptune" -> Color(0xFF4FC3F7)
        "pluto" -> Color(0xFFB39DDB)
        "rahu" -> Color(0xFF9575CD)
        "ketu" -> Color(0xFFEF5350)
        "ascendant", "asc" -> AccentGold
        "midheaven", "mc" -> AccentBlue
        "chiron" -> AccentPurple
        else -> AccentGold
    }
}

private fun getPlanetSymbol(name: String): String {
    return when (name.lowercase()) {
        "sun" -> "☉"
        "moon" -> "☽"
        "mercury" -> "☿"
        "venus" -> "♀"
        "mars" -> "♂"
        "jupiter" -> "♃"
        "saturn" -> "♄"
        "uranus" -> "♅"
        "neptune" -> "♆"
        "pluto" -> "♇"
        "node", "north node", "rahu" -> "☊"
        "south node", "ketu" -> "☋"
        "chiron" -> "⚷"
        "lilith" -> "⚸"
        "ascendant", "asc" -> "ASC"
        "midheaven", "mc" -> "MC"
        else -> "•"
    }
}
