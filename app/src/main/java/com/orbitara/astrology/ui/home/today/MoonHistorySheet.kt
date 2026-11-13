package com.orbitara.astrology.ui.home.today

import com.orbitara.astrology.ui.components.sheetMaxHeight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraTheme
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The last seven nights of the Moon, each computed on the device for 9 PM local on that
 * evening — the same calculation as tonight's card, so the row for tonight matches it exactly.
 * Newest first. Opens from the Moon card; the question at the bottom goes straight to Ask.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoonHistorySheet(
    latitude: Double,
    longitude: Double,
    onDismiss: () -> Unit,
    onAskImpact: (String) -> Unit,
) {
    val c = rememberTodayColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Computed before the sheet opens, not after: a placeholder that swapped for taller rows
    // made the sheet re-animate to its new height, which read as a bounce. Seven local
    // ephemeris calls take a few milliseconds.
    val nights = remember(latitude, longitude) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        (0L until 7L).map { back ->
            val date = today.minusDays(back)
            val evening = date.atTime(21, 0).atZone(zone).toInstant()
            date to LocalMoon.at(latitude, longitude, zone, evening)
        }
    }

    ModalBottomSheet(
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OrbitaraTheme.colors.canvas,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .sheetMaxHeight().verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    TodayEyebrow("The Moon this week")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "The last 7 nights",
                        style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 36.sp),
                        color = c.ink,
                    )
                }
                // Tonight's real phase, still. The looping video that sat here redrew inside a
                // sheet that was still animating in, which read as the sheet bouncing.
                nights.firstOrNull()?.second?.let { tonight ->
                    MoonPhaseDisc(
                        illuminatedFraction = tonight.illuminatedFraction.toFloat(),
                        isWaxing = tonight.isWaxing,
                        size = 64.dp,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))

            run {
                nights.forEachIndexed { index, (date, sky) ->
                    NightRow(date = date, sky = sky, label = nightLabel(index, date))
                    if (index < nights.lastIndex) TodayHairline()
                }
                Spacer(Modifier.height(22.dp))
                TodayPrimaryPill(
                    text = "Ask how this week's Moon affects me",
                    onClick = {
                        val tonight = nights.first().second
                        onAskImpact(
                            "This week the Moon went from ${nights.last().second.phaseName.lowercase()} " +
                                "to ${tonight.phaseName.lowercase()}. How has that affected me, and what comes next?"
                        )
                    },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun NightRow(date: LocalDate, sky: LocalMoonSky, label: String) {
    val c = rememberTodayColors()
    val detail = buildString {
        append("${sky.illuminatedPercent}% lit")
        if (sky.moonSignWestern.isNotBlank()) append(" · in ${sky.moonSignWestern}")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label: ${sky.phaseName}, $detail"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MoonPhaseDisc(
            illuminatedFraction = sky.illuminatedFraction.toFloat(),
            isWaxing = sky.isWaxing,
            size = 44.dp,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
            Text(sky.phaseName, style = TodayBody.copy(fontWeight = FontWeight.Medium), color = c.ink)
        }
        Text(detail, style = TodayCaption, color = c.inkSecondary)
    }
}

private fun nightLabel(index: Int, date: LocalDate): String = when (index) {
    0 -> "Tonight"
    1 -> "Last night"
    else -> date.format(DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault()))
}
