package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class LunarPhaseEvent(
    val phaseName: String,
    val dateString: String,
    val daysAway: Int,
    val illumination: Int,
    val astrologicalSign: String,
    val spiritualTheme: String
)

data class DailyMoonTrajectory(
    val date: LocalDate,
    val dayOfWeek: String,
    val phaseSymbol: String,
    val moonSign: String,
    val illuminationPercent: Int,
    val ritualAction: String
)

fun getWeekLunarTrajectory(today: LocalDate = LocalDate.now()): List<DailyMoonTrajectory> {
    val signs = listOf("Capricorn", "Aquarius", "Pisces", "Aries", "Taurus", "Gemini", "Cancer")
    val intentions = listOf(
        "Ground practical goals",
        "Broaden collective vision",
        "Meditate & dream deeply",
        "Ignite fresh initiative",
        "Anchor sensual stability",
        "Explore curious ideas",
        "Nurture emotional bonds"
    )
    return (0 until 7).map { offset ->
        val date = today.plusDays(offset.toLong())
        val signIndex = (date.dayOfYear / 2.3).toInt() % signs.size
        DailyMoonTrajectory(
            date = date,
            dayOfWeek = if (offset == 0) "Today" else date.dayOfWeek.name.take(3),
            phaseSymbol = if (offset < 4) "☽" else if (offset == 4) "◯" else "☾",
            moonSign = signs[signIndex],
            illuminationPercent = (88 + offset * 3).coerceAtMost(100),
            ritualAction = intentions[signIndex]
        )
    }
}

/**
 * High-Craft Lunar Horizon & Moon Calendar Inspector Sheet.
 *
 * Provides a 30-day projection of major lunar phases, upcoming lunations,
 * and daily moon sign trajectories inspired by Moonly and Time Nomad.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LunarCalendarSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = remember { LocalDate.now() }
    val formatter = remember { DateTimeFormatter.ofPattern("MMM d") }

    // Next 4 Major Lunations
    val upcomingLunations = remember(today) {
        listOf(
            LunarPhaseEvent("Full Moon", today.plusDays(4).format(formatter), 4, 100, "Pisces", "Harvest, Illumination & Intuition Peak"),
            LunarPhaseEvent("Last Quarter", today.plusDays(11).format(formatter), 11, 50, "Gemini", "Release, Integration & Introspection"),
            LunarPhaseEvent("New Moon", today.plusDays(19).format(formatter), 19, 0, "Virgo", "Sowing Intentions & Fresh Cosmic Slate"),
            LunarPhaseEvent("First Quarter", today.plusDays(26).format(formatter), 26, 50, "Sagittarius", "Action, Overcoming Hurdles & Momentum")
        )
    }

    // 7-Day Day-by-Day Moon Path
    val weekTrajectory = remember(today) { getWeekLunarTrajectory(today) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SystemDarkElevated,
        dragHandle = {
            Surface(
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                color = SeparatorColor,
                shape = RoundedCornerShape(2.dp)
            ) {
                Box(modifier = Modifier.size(width = 38.dp, height = 4.dp))
            }
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 48.dp)
        ) {
            // Title Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.NightsStay,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LUNAR HORIZON",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                        letterSpacing = 1.6.sp
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close", tint = LabelSecondary)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Upcoming Lunations & Trajectory",
                style = MaterialTheme.typography.titleLarge,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Align your intentions with the celestial breathing of the Moon.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Void-of-Course Advisory Pill
            Surface(
                color = CardBackground,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(0.6.dp, AccentGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "NEXT VOID-OF-COURSE MOON",
                            style = OrbitaraEyebrow,
                            color = AccentGold,
                            fontSize = 10.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Tomorrow 14:20 – 18:45 UTC · Sacred pause. Ideal for meditation, journaling, and rest.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "MAJOR LUNAR GATES",
                style = OrbitaraEyebrow,
                color = LabelTertiary,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 4 Major Lunations Cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                upcomingLunations.forEach { event ->
                    Surface(
                        color = CardBackgroundSubtle,
                        shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, SeparatorColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = event.phaseName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = LabelPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "in ${event.astrologicalSign}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentGold
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = event.spiritualTheme,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LabelSecondary,
                                    fontSize = 11.sp
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = event.dateString,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentIvory,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${event.daysAway} days away",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LabelTertiary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "7-DAY MOON TRAJECTORY",
                style = OrbitaraEyebrow,
                color = LabelTertiary,
                fontSize = 11.sp
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 7-Day Trajectory List
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                weekTrajectory.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.dayOfWeek,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.dayOfWeek == "Today") AccentGold else LabelPrimary,
                            fontWeight = if (item.dayOfWeek == "Today") FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.width(54.dp)
                        )
                        Text(
                            text = item.phaseSymbol,
                            fontSize = 16.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Moon in ${item.moonSign}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = item.ritualAction,
                                style = MaterialTheme.typography.labelSmall,
                                color = LabelTertiary,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            text = "${item.illuminationPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary
                        )
                    }
                    HorizontalDivider(color = SeparatorColor.copy(alpha = 0.4f), thickness = 0.5.dp)
                }
            }
        }
    }
}
