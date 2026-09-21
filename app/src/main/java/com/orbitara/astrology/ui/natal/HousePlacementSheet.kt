package com.orbitara.astrology.ui.natal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Star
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
import com.orbitara.astrology.data.PlanetHouseInterpretations
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.data.getPlanetSymbol
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.CelestialNode
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.IosGroupedCard
import com.orbitara.astrology.ui.components.IosRowDivider
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Interactive Deep-Dive Sheet for any of the 12 Bhavas (Houses)
 * tapped on the 360° Astrolabe Wheel.
 *
 * Displays:
 * - Sanskrit Bhava Identity & Core Life Domain
 * - All occupying planets with their rich, research-backed predictions
 * - Guidance for empty/autonomous houses
 */
@Composable
fun HousePlacementSheet(
    house: Int,
    planetsInHouse: List<PlanetPosition>,
    onSelectPlanet: (PlanetPosition) -> Unit,
    onAskOracle: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val overview = PlanetHouseInterpretations.getHouseOverview(house)
    val isDark = OrbitaraTheme.colors.isDark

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

        // ── 1. Hero House Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                StardustGold.copy(alpha = 0.35f),
                                CardBackgroundElevated
                            )
                        )
                    )
                    .border(1.dp, StardustGold.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "H$house",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = StardustGold
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "HOUSE $house • LIFE AREA",
                    style = OrbitaraEyebrow,
                    color = StardustGold
                )
                Text(
                    text = overview.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = LabelPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (planetsInHouse.isEmpty()) "Open House (Guided by ruling planet)"
                    else "${planetsInHouse.size} ${if (planetsInHouse.size == 1) "Planet" else "Planets"} Present: ${planetsInHouse.joinToString { it.name }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (planetsInHouse.isEmpty()) LabelTertiary else AccentBlue
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── 2. Life Domain Summary ──
        IosGroupedCard {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "LIFE DOMAIN SIGNIFICATION",
                    style = OrbitaraEyebrow,
                    color = LabelTertiary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = overview.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelPrimary.copy(alpha = 0.9f),
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    overview.keyThemes.forEach { theme ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isDark) Color(0xFF222230) else Color(0xFFF3ECE0)
                                )
                                .border(
                                    0.5.dp,
                                    if (isDark) OrbitaraTheme.colors.separator else Color(0xFFD6CEBF),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 9.dp, vertical = 4.5.dp)
                        ) {
                            Text(
                                text = theme,
                                style = OrbitaraTechnical,
                                color = LabelPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ── 3. Occupying Planets & Their Deep Predictions ──
        if (planetsInHouse.isNotEmpty()) {
            Text(
                text = "PLANETARY INFLUENCES IN HOUSE $house",
                style = OrbitaraEyebrow,
                color = StardustGold
            )
            Spacer(modifier = Modifier.height(8.dp))

            planetsInHouse.forEachIndexed { index, planet ->
                val insight = PlanetHouseInterpretations.getInsight(planet.name, house)
                val planetColor = Color(getPlanetColor(planet.name))

                IosGroupedCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CelestialNode(planet = planet, size = 38.dp, showGlyph = false, useDetailedSphere = true)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "${planet.name} in ${planet.rasiName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = planetColor
                                    )
                                    Text(
                                        text = "${planet.degree} · Nakshatra: ${planet.nakshatraName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelTertiary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    onSelectPlanet(planet)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Inspect Ray",
                                    style = OrbitaraTechnical,
                                    color = StardustGold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = insight.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LabelPrimary
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = insight.prediction,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelPrimary.copy(alpha = 0.95f),
                            lineHeight = 22.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Four Pillars
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isDark) CardBackgroundElevated else Color(0xFFF8F4EC))
                                .padding(10.dp)
                        ) {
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
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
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
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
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
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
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
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
                if (index < planetsInHouse.size - 1) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        } else {
            // Empty House Guidance
            IosGroupedCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = StardustGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Quiet Domain (No Heavy Planetary Friction)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = LabelPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No planets sit directly in your House $house. In Indian astrology, an empty house is actually a blessing—it means this life area develops smoothly and peacefully without heavy karmic drama or conflicting planetary pulls. Your results here depend naturally on your own daily choices.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Simple Advice: You have full freedom to build this life area through your own steady, patient effort.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StardustGold,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── Curiosity Dossier Teaser ──
        val teaserBg = if (isDark) Color(0xFF161824) else Color(0xFFFAF6EE)
        val teaserBorder = if (isDark) StardustGold.copy(alpha = 0.35f) else StardustGold.copy(alpha = 0.60f)
        val teaserGold = if (isDark) StardustGold else OrbitaraTheme.colors.accentGold

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(teaserBg)
                .border(1.dp, teaserBorder, RoundedCornerShape(14.dp))
                .clickable {
                    haptic.play(HapticFeedbackType.Medium)
                    com.orbitara.astrology.data.SubscriptionManager.showPaywall(
                        com.orbitara.astrology.data.PaywallContext.DestinyBlueprint(house)
                    )
                }
                .padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(teaserGold.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = teaserGold,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UNLOCK FULL HOUSE $house TIMELINE",
                        style = OrbitaraEyebrow,
                        color = teaserGold,
                        fontSize = 10.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "View your personalized karmic dates and transit roadmap",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = teaserGold,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ── 4. Ask action ──
        GoldenButton(
            text = "Ask about House $house",
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                val planetNames = planetsInHouse.joinToString(", ") { it.name }
                val query = if (planetsInHouse.isNotEmpty()) {
                    "What does having $planetNames in my ${house}th House (${overview.sanskrit}) mean for my career, wealth, and destiny?"
                } else {
                    "How can I maximize the power of my ${house}th House (${overview.sanskrit} - ${overview.title}) in my chart?"
                }
                onAskOracle(query)
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
