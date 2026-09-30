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
import com.orbitara.astrology.data.withinSignDegreeLabel
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * Detail sheet for one of the 12 houses (bhavas) of the chart.
 *
 * Shows the house's life area, each planet in it with the usual reading for that
 * placement (only where a written reading exists), and plain guidance for an empty house.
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
    val c = rememberTodayColors()
    val overview = PlanetHouseInterpretations.getHouseOverview(house)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(SystemDarkGrouped)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(top = 12.dp, bottom = 32.dp)
            .padding(horizontal = 24.dp)
    ) {
        SheetTopBar(onClose = {
            haptic.play(HapticFeedbackType.Light)
            onDismiss()
        })

        Spacer(modifier = Modifier.height(12.dp))

        // ── The house ──
        Text(
            text = "House $house · ${overview.title}",
            style = OrbitaraHeroHeadline.copy(fontSize = 28.sp, lineHeight = 33.sp),
            color = c.ink
        )
        if (overview.sanskrit.isNotBlank()) {
            Text(
                text = overview.sanskrit,
                style = TodayCaption,
                color = c.inkMuted
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (planetsInHouse.isEmpty()) "No planets in this house"
            else "In this house: ${planetsInHouse.joinToString { it.name }}",
            style = TodayCaption,
            color = c.inkSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text(text = overview.summary, style = TodayBody, color = c.ink)
        if (overview.keyThemes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = overview.keyThemes.joinToString(" · "),
                style = TodayCaption,
                color = c.inkMuted
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        TodayHairline()

        // ── Each planet in the house ──
        if (planetsInHouse.isNotEmpty()) {
            planetsInHouse.forEach { planet ->
                val insight = PlanetHouseInterpretations.getInsight(planet.name, house)
                val hasWrittenReading = !isGenericInsight(insight, house)
                Column(modifier = Modifier.padding(vertical = 20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = planet.englishSign().takeIf { it.isNotBlank() }?.let { "${planet.name} in $it" } ?: planet.name,
                                style = OrbitaraHeroHeadline.copy(fontSize = 22.sp, lineHeight = 27.sp),
                                color = c.ink
                            )
                            val meta = listOfNotNull(
                                planet.withinSignDegreeLabel,
                                planet.nakshatraName.takeIf { it.isNotBlank() }?.let { "Birth star $it" }
                            ).joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(text = meta, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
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
                                text = "Details",
                                style = TodayCaption.copy(fontWeight = FontWeight.Medium),
                                color = c.gold
                            )
                        }
                    }

                    if (hasWrittenReading) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(text = insight.prediction, style = TodayBody, color = c.ink)
                        Spacer(modifier = Modifier.height(8.dp))
                        ReadingLine(label = "Strengths", text = insight.superpower)
                        ReadingLine(label = "Work and money", text = insight.wealthAndCareer)
                        ReadingLine(label = "Watch for", text = insight.watchOut)
                        ReadingLine(label = "Advice", text = insight.karmicAdvice)
                    }
                }
                TodayHairline()
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "These are the usual readings for each planet in this house. The rest of your chart can change how they play out.",
                style = TodayCaption,
                color = c.inkMuted
            )
        } else {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "No planets sit in your house $house. That's normal: every chart has several empty houses. An empty house is read through the sign on it and that sign's ruling planet.",
                style = TodayBody,
                color = c.inkSecondary
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        TodayPrimaryPill(
            text = "Ask about house $house",
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                val planetNames = planetsInHouse.joinToString(", ") { it.name }
                val query = if (planetsInHouse.isNotEmpty()) {
                    "What does having $planetNames in house $house (${overview.sanskrit}, ${overview.title}) of my birth chart mean for me?"
                } else {
                    "My house $house (${overview.sanskrit}, ${overview.title}) has no planets in my birth chart. How should I read it?"
                }
                onAskOracle(query)
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
