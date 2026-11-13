package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraTheme

/**
 * A small engraved planet medallion for the natal wheel, placement sheets and carousels.
 *
 * Monochrome gold on the theme's card colour: a hairline ring, a fine inner ring and the
 * planet's glyph. No glow, no pulse, no photographic sphere, so it reads the same in light
 * and dark themes and costs nothing per frame.
 *
 * [showGlow] is kept for callers and now means "selected": the outer ring is drawn a little
 * heavier and at full strength. [useDetailedSphere] now draws the fine inner ring and always
 * shows the glyph, so the medallion is never an empty circle.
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
    val colors = OrbitaraTheme.colors
    val gold = colors.accentGold
    val ringWidth = if (showGlow) 1.2.dp else 0.75.dp
    val ringColor = if (showGlow) gold else gold.copy(alpha = 0.55f)
    val drawGlyph = showGlyph || useDetailedSphere

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(colors.card)
                .border(width = ringWidth, color = ringColor, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (useDetailedSphere) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(size * 0.1f)
                        .border(width = 0.5.dp, color = gold.copy(alpha = 0.28f), shape = CircleShape)
                )
            }
            if (drawGlyph) {
                CosmicGlyph(
                    planetName = planet.name,
                    size = size * 0.5f,
                    color = gold,
                    strokeWidth = (size.value * 0.055f).coerceIn(1.2f, 2.4f)
                )
            }
        }

        // Retrograde mark, top right.
        if (planet.isRetrograde) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
                    .size((size * 0.38f).coerceIn(10.dp, 13.dp))
                    .clip(CircleShape)
                    .background(colors.canvas)
                    .border(0.5.dp, gold.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "\u211E",
                    fontSize = 12.sp,
                    color = gold,
                    fontWeight = FontWeight.Bold,
                    fontFamily = OrbitaraSansFamily
                )
            }
        }
    }
}
