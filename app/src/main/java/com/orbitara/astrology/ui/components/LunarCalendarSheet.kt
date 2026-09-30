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

private val WesternSigns = listOf(
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
)

/** One short, plain suggestion per Moon sign (Aries first). */
private val SignIntentions = listOf(
    "Start something new",
    "Slow down and steady yourself",
    "Talk it through, stay curious",
    "Look after the people close to you",
    "Do something that makes you feel seen",
    "Tidy up and get practical",
    "Find balance with others",
    "Go deeper, be honest with yourself",
    "Think big, plan ahead",
    "Focus on long-term goals",
    "Connect with friends and ideas",
    "Rest, reflect and dream",
)

/** Moon's elongation from the Sun (0 = new, 180 = full) at a Julian day, from the app's ephemeris. */
private fun moonElongationAt(jd: Double): Double =
    com.orbitara.astrology.data.LocalMoon.elongationDeg(jd)

private fun westernMoonSignAt(jd: Double): String {
    val lon = com.orbitara.astrology.data.PlanetaryTransitEngine.norm360(
        com.orbitara.astrology.data.PlanetaryTransitEngine.moonLongitude(jd)
    )
    return WesternSigns[kotlin.math.floor(lon / 30.0).toInt().coerceIn(0, 11)]
}

private fun jdAt(date: LocalDate, zone: java.time.ZoneId, hour: Int = 12): Double =
    com.orbitara.astrology.data.PlanetaryTransitEngine.julianDay(
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    )

/**
 * The next seven days of the Moon, computed from the ephemeris at local noon each day:
 * the real sign, the real illuminated fraction and the real phase.
 */
fun getWeekLunarTrajectory(today: LocalDate = LocalDate.now()): List<DailyMoonTrajectory> {
    val zone = java.time.ZoneId.systemDefault()
    return (0 until 7).map { offset ->
        val date = today.plusDays(offset.toLong())
        val jd = jdAt(date, zone)
        val elongation = moonElongationAt(jd)
        val fraction = (1.0 - kotlin.math.cos(Math.toRadians(elongation))) / 2.0
        val sign = westernMoonSignAt(jd)
        val symbol = when {
            elongation < 11.25 || elongation >= 348.75 -> "●"
            elongation in 168.75..191.25 -> "◯"
            elongation < 180.0 -> "☽"
            else -> "☾"
        }
        DailyMoonTrajectory(
            date = date,
            dayOfWeek = if (offset == 0) "Today"
                else date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH),
            phaseSymbol = symbol,
            moonSign = sign,
            illuminationPercent = Math.round(fraction * 100.0).toInt().coerceIn(0, 100),
            ritualAction = SignIntentions[WesternSigns.indexOf(sign).coerceIn(0, 11)]
        )
    }
}

/**
 * The next four principal phases (new, first quarter, full, last quarter), found by scanning
 * the ephemeris hour by hour for the moment the Moon's elongation crosses 0/90/180/270°.
 */
private fun computeUpcomingLunations(today: LocalDate, formatter: DateTimeFormatter): List<LunarPhaseEvent> {
    val zone = java.time.ZoneId.systemDefault()
    val targets = listOf(
        Triple(0.0, "New Moon", "A good time to set intentions"),
        Triple(90.0, "First Quarter", "Take action on what you started"),
        Triple(180.0, "Full Moon", "Things come to light; take stock"),
        Triple(270.0, "Last Quarter", "Let go of what isn't working"),
    )
    val startMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
    val hourMs = 3_600_000L
    val events = mutableListOf<Pair<Long, LunarPhaseEvent>>()
    var prevElong = moonElongationAt(com.orbitara.astrology.data.PlanetaryTransitEngine.julianDay(startMs))
    var h = 1
    while (h <= 24 * 35 && events.size < 4) {
        val ms = startMs + h * hourMs
        val elong = moonElongationAt(com.orbitara.astrology.data.PlanetaryTransitEngine.julianDay(ms))
        for ((target, name, theme) in targets) {
            val before = com.orbitara.astrology.data.PlanetaryTransitEngine.norm360(prevElong - target)
            val after = com.orbitara.astrology.data.PlanetaryTransitEngine.norm360(elong - target)
            // Elongation only increases, so a crossing shows as a wrap from just under 360 to just over 0.
            if (before > 300.0 && after < 60.0) {
                val date = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
                val jd = com.orbitara.astrology.data.PlanetaryTransitEngine.julianDay(ms)
                events += ms to LunarPhaseEvent(
                    phaseName = name,
                    dateString = date.format(formatter),
                    daysAway = java.time.temporal.ChronoUnit.DAYS.between(today, date).toInt(),
                    illumination = when (target) { 0.0 -> 0; 180.0 -> 100; else -> 50 },
                    astrologicalSign = westernMoonSignAt(jd),
                    spiritualTheme = theme,
                )
            }
        }
        prevElong = elong
        h++
    }
    return events.sortedBy { it.first }.map { it.second }.take(4)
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
        computeUpcomingLunations(today, formatter)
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
                        text = "Moon calendar",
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
                text = "The Moon this month",
                style = MaterialTheme.typography.titleLarge,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Phases and signs are calculated for your time zone.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            // No void-of-course section: the app has no void-of-course calculation, and a
            // made-up time window would be fabricated data.

            Text(
                text = "Coming up",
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
                                    fontSize = 12.sp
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
                                    text = when (event.daysAway) {
                                        0 -> "Today"
                                        1 -> "Tomorrow"
                                        else -> "${event.daysAway} days away"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LabelTertiary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "The next 7 days",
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
                                fontSize = 12.sp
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
