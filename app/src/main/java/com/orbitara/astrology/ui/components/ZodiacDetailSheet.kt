package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*

@Composable
fun ZodiacDetailSheet(
    sign: ZodiacSign,
    isUserSign: Boolean = false,
    onDismiss: () -> Unit,
    onAskAboutSign: (String) -> Unit = {},
) {
    val isDark = OrbitaraTheme.colors.isDark

    // Full-screen overlay
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Bottom sheet card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.80f)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(SystemDarkElevated)
                .border(0.5.dp, SeparatorColor, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {} // prevent dismiss on sheet tap
                )
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 10.dp, bottom = 32.dp),
        ) {
            // Apple Grabber Bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isDark) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.18f)),
            )

            Spacer(modifier = Modifier.height(20.dp))

            val rulingPlanet = when (sign.name.lowercase()) {
                "aries" -> "Mars"
                "taurus" -> "Venus"
                "gemini" -> "Mercury"
                "cancer" -> "Moon"
                "leo" -> "Sun"
                "virgo" -> "Mercury"
                "libra" -> "Venus"
                "scorpio" -> "Mars"
                "sagittarius" -> "Jupiter"
                "capricorn" -> "Saturn"
                "aquarius" -> "Saturn"
                "pisces" -> "Jupiter"
                else -> "Sun"
            }

            // Symbol + Name header with 3D Ruling Planet Sphere
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    PlanetSphereVisual(
                        planetName = rulingPlanet,
                        size = 48.dp,
                        showAtmosphereGlow = true
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = sign.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ZodiacVectorGlyph(
                            signName = sign.name,
                            size = 22.dp,
                            tint = AccentGold,
                            showGlow = true
                        )
                    }
                    Text(
                        text = "${sign.dateRange} · Ruled by $rulingPlanet",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelTertiary,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isUserSign) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isDark) Color.White.copy(alpha = 0.12f) else AccentGold.copy(alpha = 0.18f))
                            .border(0.5.dp, if (isDark) SeparatorColor else AccentGold.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "YOUR SIGN",
                            style = OrbitaraEyebrow,
                            color = if (isDark) LabelPrimary else AccentGold,
                            fontSize = 9.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Sacred Constellation Starfield Map
            ConstellationMapVisual(
                signName = sign.name,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Element + Life Theme
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfoChip(label = "Element", value = sign.element, modifier = Modifier.weight(1f))
                InfoChip(label = "Lucky", value = sign.luckyElement.substringBefore(" —"), modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Personality
            DetailSection("PERSONALITY")
            Text(
                text = sign.personality,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 22.sp,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Life Theme
            DetailSection("LIFE THEME")
            Text(
                text = sign.lifeTheme,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 22.sp,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Career Alignment
            DetailSection("CAREER ALIGNMENT")
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                sign.careers.forEach { career ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDark) CardBackgroundElevated else Color(0xFFF3ECE0))
                            .border(0.5.dp, if (isDark) SeparatorColor else Color(0xFFD6CEBF), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = career,
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelPrimary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Insights
            if (sign.insights.isNotEmpty()) {
                DetailSection("INSIGHTS")
                sign.insights.forEach { insight ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${insight.percentage}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(48.dp),
                        )
                        Text(
                            text = insight.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Famous People
            if (sign.famousPeople.isNotEmpty()) {
                DetailSection("FAMOUS ${sign.name.uppercase()}")
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sign.famousPeople.forEach { person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardBackgroundElevated)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(CardBackgroundSubtle),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = person.firstOrNull()?.toString().orEmpty(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LabelPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = person,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Ask about this sign CTA
            // Apple Pill Action CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                    .background(Color(0xFF0A84FF))
                    .clickable {
                        onAskAboutSign("What does ${sign.name} energy reveal about personality and destiny?")
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Ask about ${sign.name} energy",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SystemDarkGrouped)
            .border(0.5.dp, SeparatorColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 9.sp,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun DetailSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = LabelTertiary,
        letterSpacing = 1.5.sp,
        fontSize = 10.sp,
    )
    Spacer(modifier = Modifier.height(8.dp))
}
