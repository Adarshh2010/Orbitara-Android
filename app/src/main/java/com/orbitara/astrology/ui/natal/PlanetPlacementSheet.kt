package com.orbitara.astrology.ui.natal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AspectEngine
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.PlanetHouseInterpretations
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.CelestialNode
import com.orbitara.astrology.ui.components.IosGroupedCard
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun PlanetPlacementSheet(
    planet: PlanetPosition,
    onAskOracle: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val planetColor = Color(getPlanetColor(planet.name))
    val dignity = AspectEngine.getPlanetDignity(planet)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(SystemDarkGrouped)
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 36.dp)
            .padding(horizontal = 20.dp)
    ) {
        // Drag handle & close
        val isDark = OrbitaraTheme.colors.isDark
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.18f))
                    .align(Alignment.CenterVertically)
            )
            IconButton(
                onClick = {
                    haptic.play(HapticFeedbackType.Light)
                    onDismiss()
                },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = LabelTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── 1. Hero Placement Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CelestialNode(planet = planet, size = 68.dp)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = planet.name,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    if (planet.isRetrograde) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(DestructiveRed.copy(alpha = 0.18f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "RETROGRADE",
                                style = OrbitaraTechnical,
                                color = DestructiveRed,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${planet.rasiName} · ${planet.degree}" + if (planet.house in 1..12) " · House ${planet.house}" else "",
                    style = MaterialTheme.typography.titleSmall,
                    color = planetColor,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Nakshatra: ${planet.nakshatraName} (${planet.nakshatraLord})",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Dignity Badge
        val dignityEndColor = if (isDark) Color(0xFF161426) else Color(0xFFF3ECE0)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            planetColor.copy(alpha = 0.15f),
                            dignityEndColor
                        )
                    )
                )
                .border(
                    0.5.dp,
                    if (isDark) planetColor.copy(alpha = 0.35f) else planetColor.copy(alpha = 0.5f),
                    RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "DIGNITY:", style = OrbitaraEyebrow, color = LabelTertiary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = dignity,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabelPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ── 2. Deep Predictive Placement Card ──
        if (planet.house in 1..12) {
            val insight = PlanetHouseInterpretations.getInsight(planet.name, planet.house)
            val houseOverview = PlanetHouseInterpretations.getHouseOverview(planet.house)

            IosGroupedCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HOUSE ${planet.house} • ${houseOverview.sanskrit.uppercase()}",
                            style = OrbitaraEyebrow,
                            color = StardustGold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(planetColor.copy(alpha = 0.18f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "${planet.name.uppercase()} IN H${planet.house}",
                                style = OrbitaraTechnical,
                                color = planetColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = insight.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = insight.prediction,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelPrimary.copy(alpha = 0.95f),
                        lineHeight = 22.sp
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Structured Pillars (Superpower, Wealth & Career, Watch Out, Karmic Key)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDark) CardBackgroundElevated else Color(0xFFF8F4EC))
                            .padding(12.dp)
                    ) {
                        // Superpower
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "Superpower: ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = StardustGold
                            )
                            Text(
                                text = insight.superpower,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                lineHeight = 17.sp
                            )
                        }

                        // Money & Work
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "Money & Work: ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SuccessGreen
                            )
                            Text(
                                text = insight.wealthAndCareer,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                lineHeight = 17.sp
                            )
                        }

                        // Be Careful Of
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "Be Careful Of: ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = DestructiveRed
                            )
                            Text(
                                text = insight.watchOut,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                lineHeight = 17.sp
                            )
                        }

                        // Simple Advice
                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "Simple Advice: ",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AccentBlue
                            )
                            Text(
                                text = insight.karmicAdvice,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }

        // ── 3. Ask Orbitara Button ──
        Button(
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                val prompt = buildString {
                    append("Tell me in detail about my ${planet.name} in ${planet.rasiName}")
                    if (planet.house in 1..12) append(" in House ${planet.house}")
                    append(". How does this cosmic placement shape my personal evolution, career, and life direction?")
                }
                onAskOracle(prompt)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(CosmicRadius.Medium.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentGold)
        ) {
            Icon(
                imageVector = Icons.Rounded.Psychology,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Ask Orbitara About ${planet.name}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
    }
}
