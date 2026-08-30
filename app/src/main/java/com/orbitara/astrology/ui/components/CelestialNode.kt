package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * Compact, museum-grade celestial node for the natal wheel and astrolabe.
 * Designed for astronomical precision: clean vector glyphs, restrained hairline borders,
 * and zero cluttered bubble overlaps.
 */
@Composable
fun CelestialNode(
    planet: PlanetPosition,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    showGlow: Boolean = false,
    showGlyph: Boolean = true,
    useDetailedSphere: Boolean = true
) {
    val planetColor = Color(getPlanetColor(planet.name))

    val infiniteTransition = rememberInfiniteTransition(label = "node_glow")
    val selectedPulse by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "node_pulse"
    )

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                if (showGlow) {
                    // Subtle, whisper-thin focus halo
                    drawCircle(
                        color = planetColor.copy(alpha = 0.25f * selectedPulse),
                        radius = (size.toPx() / 2f) + 4.dp.toPx()
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (useDetailedSphere) {
            PlanetSphereVisual(
                planetName = planet.name,
                size = size,
                showAtmosphereGlow = showGlow,
                preferPhotographicTexture = true
            )
        } else {
            // Core enclosure
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(SystemDarkElevated)
                    .border(
                        width = if (showGlow) 1.2.dp else 0.6.dp,
                        color = if (showGlow) planetColor.copy(alpha = selectedPulse) else planetColor.copy(alpha = 0.45f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (showGlyph) {
                    CosmicGlyph(
                        planetName = planet.name,
                        size = size * 0.54f,
                        color = if (showGlow) planetColor else planetColor.copy(alpha = 0.85f),
                        strokeWidth = (size.value * 0.055f).coerceIn(1.2f, 2.4f)
                    )
                }
            }
        }

        // Refined Retrograde Micro-badge (Top Right)
        if (planet.isRetrograde) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size((size * 0.38f).coerceIn(10.dp, 13.dp))
                    .clip(CircleShape)
                    .background(Color(0xFF1B1B22))
                    .border(0.5.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "℞",
                    fontSize = 8.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontFamily = OrbitaraSansFamily
                )
            }
        }
    }
}
