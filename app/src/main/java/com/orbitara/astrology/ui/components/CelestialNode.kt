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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.DestructiveRed
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * A beautiful, dimensional, code-based visualization of a celestial body.
 * Replaces the old stock-image based PlanetBadge3D.
 * Uses bespoke canvas vector glyphs (CosmicGlyph) surrounded by an animated radial aura
 * and a premium glassmorphic enclosure.
 */
@Composable
fun CelestialNode(
    planet: PlanetPosition,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    showGlow: Boolean = true,
    showGlyph: Boolean = true,
) {
    val planetColor = Color(getPlanetColor(planet.name))
    
    // Ambient breathing motion for the celestial node
    val infiniteTransition = rememberInfiniteTransition(label = "celestial_node_anim")
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                if (showGlow) {
                    val radius = (size.toPx() / 2f) * 1.5f * auraPulse
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                planetColor.copy(alpha = 0.35f),
                                planetColor.copy(alpha = 0.1f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Outer glass enclosure
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF141224).copy(alpha = 0.8f),
                            SystemDarkElevated.copy(alpha = 0.95f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            planetColor.copy(alpha = 0.8f),
                            Color.White.copy(alpha = 0.2f),
                            planetColor.copy(alpha = 0.4f)
                        )
                    ),
                    shape = CircleShape
                )
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            // Inner core that houses the glyph
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                planetColor.copy(alpha = 0.4f),
                                Color.Transparent
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (showGlyph) {
                    CosmicGlyph(
                        planetName = planet.name,
                        size = size * 0.45f,
                        color = planetColor.copy(alpha = 0.9f),
                        strokeWidth = (size.value * 0.05f).coerceAtLeast(3f)
                    )
                }
            }
        }

        // Retrograde Indicator (Top Left)
        if (planet.isRetrograde) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-2).dp, y = (-2).dp)
                    .size((size * 0.32f).coerceAtLeast(18.dp))
                    .clip(CircleShape)
                    .background(DestructiveRed)
                    .border(0.8.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "℞",
                    fontSize = (size.value * 0.16f).coerceIn(9f, 13f).sp,
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = OrbitaraSansFamily
                )
            }
        }
    }
}
