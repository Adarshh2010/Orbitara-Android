package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AspectEngine
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.data.getPlanetSymbol
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.DestructiveRed
import com.orbitara.astrology.theme.OrbitaraSansFamily

/**
 * High-fidelity 3D Glass Planet Badge.
 * Renders authentic photographic planetary textures with 3D sphere lighting,
 * atmospheric outer halo, and glassmorphic bezel.
 */
@Composable
fun PlanetBadge3D(
    planet: PlanetPosition,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    showGlow: Boolean = true,
    showGlyph: Boolean = true,
) {
    val planetColor = Color(getPlanetColor(planet.name))
    val textureRes = AspectEngine.getPlanetTextureRes(planet.name)

    // Breathing glow animation
    val infiniteTransition = rememberInfiniteTransition(label = "planet_badge_anim")
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_pulse"
    )

    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                if (showGlow) {
                    val radius = (size.toPx() / 2f) * 1.35f * haloPulse
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                planetColor.copy(alpha = 0.45f),
                                planetColor.copy(alpha = 0.15f),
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
        // Outer glass bezel
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.25f),
                            Color(0xFF141224).copy(alpha = 0.85f),
                            planetColor.copy(alpha = 0.3f)
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            AccentGold.copy(alpha = 0.7f),
                            Color.White.copy(alpha = 0.4f),
                            planetColor.copy(alpha = 0.6f)
                        )
                    ),
                    shape = CircleShape
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            // Planet Texture Circle
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            ) {
                Image(
                    painter = painterResource(id = textureRes),
                    contentDescription = planet.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // 3D Sphere Spherical Lighting Overlay (Specular Highlight + Ambient Shadow)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.4f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.65f)
                                ),
                                center = Offset(x = 0.35f, y = 0.3f), // top-left light source
                                radius = size.value * 1.5f
                            )
                        )
                )

                // Atmospheric rim light
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 1.dp,
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    planetColor.copy(alpha = 0.5f)
                                )
                            ),
                            shape = CircleShape
                        )
                )
            }
        }

        // Planet Symbol Chip (Bottom Right)
        if (showGlyph) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
                    .size((size * 0.36f).coerceAtLeast(20.dp))
                    .clip(CircleShape)
                    .background(Color(0xFF0F0D1C))
                    .border(1.dp, AccentGold.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = getPlanetSymbol(planet.name),
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentGold,
                    fontSize = (size.value * 0.18f).coerceIn(10f, 15f).sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Retrograde Badge (Top Left)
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
