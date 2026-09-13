package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun PlacementsCarousel(
    placements: List<PlanetPosition>,
    onPlanetClick: (PlanetPosition) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        items(placements, key = { it.name }) { planet ->
            val planetColor = Color(getPlanetColor(planet.name))
            
            Column(
                modifier = Modifier
                    .width(140.dp)
                    .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                    .background(CardBackgroundElevated)
                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Large.dp))
                    .cosmicPressable {
                        onPlanetClick(planet)
                    }
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    SubtleCelestialHalo(
                        sizeDp = 64.dp,
                        haloColor = Color.White
                    )
                    CelestialNode(
                        planet = planet,
                        size = 50.dp,
                        showGlow = false,
                        showGlyph = false,
                        useDetailedSphere = true
                    )
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Text(
                    text = planet.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = planet.rasiName,
                        style = MaterialTheme.typography.bodyMedium,
                        color = planetColor,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${planet.house}H",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelTertiary
                    )
                }
                
                Spacer(modifier = Modifier.height(6.dp))
                
                Text(
                    text = String.format("%.2f°", planet.longitude % 30),
                    style = OrbitaraNumeric,
                    fontSize = 12.sp,
                    color = LabelSecondary
                )
            }
        }
    }
}
