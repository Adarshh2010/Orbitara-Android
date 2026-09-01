package com.orbitara.astrology.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.LabelPrimary

/**
 * Minimalist Planet Visual
 * Replaces the heavy 3D rendering with stark iOS-style minimalism.
 */
@Composable
fun PlanetSphereVisual(
    planetName: String,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    showAtmosphereGlow: Boolean = true, // Ignored in minimalist version
    preferPhotographicTexture: Boolean = true // Ignored
) {
    val symbol = getPlanetSymbol(planetName)
    
    Box(
        modifier = modifier
            .size(size)
            .border(width = 1.dp, color = LabelPrimary.copy(alpha = 0.2f), shape = CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            color = LabelPrimary,
            fontSize = (size.value * 0.5f).sp
        )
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
        "node", "north node" -> "☊"
        "south node" -> "☋"
        else -> "•"
    }
}
