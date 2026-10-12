package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.orbitara.astrology.theme.OrbitaraRitual
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ReadingRecord
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.HapticFeedbackType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import androidx.compose.ui.draw.alpha
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * "On record": the earlier days' readings, word for word, under today's.
 *
 * A row of dated stamps, newest on the left. Tapping one opens that morning's reading
 * exactly as it was shown: the date, the headline and the words. No scores, colours or
 * numbers. Renders nothing until the first reading has been shown and recorded.
 */
/** One day on the timeline: what was shown on this device, the sign's published reading, or nothing. */
internal data class TimelineDay(val date: LocalDate, val headline: String, val text: String, val seenHere: Boolean)

@Composable
fun OnRecordStrip(today: LocalDate, modifier: Modifier = Modifier, signName: String? = null) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val revision by ReadingRecord.revision.collectAsState()
    val week = remember(today) { (0L until 7L).map { today.minusDays(it) } }
    var days by remember { mutableStateOf<Map<LocalDate, TimelineDay>>(emptyMap()) }
    LaunchedEffect(revision, today, signName) {
        val seen = withContext(Dispatchers.IO) { ReadingRecord.days(context) }
            .mapNotNull { d -> runCatching { LocalDate.parse(d.dateKey) }.getOrNull()?.let { it to d } }
            .toMap()
        days = week.mapNotNull { date -> seen[date]?.let { date to TimelineDay(date, it.headline, it.text, seenHere = true) } }.toMap()
        // Days not opened here: the sign's reading as published that day, fetched read-only.
        if (signName != null) {
            val missing = week.filter { it !in seen && it != today }
            val published = withContext(Dispatchers.IO) {
                missing.map { date ->
                    async { com.orbitara.astrology.data.DailyHoroscopeRepository.published(signName, date)?.let { date to it } }
                }.awaitAll().filterNotNull()
            }
            days = days + published.associate { (date, r) -> date to TimelineDay(date, r.headline, r.text, seenHere = false) }
        }
    }
    if (days.isEmpty() && signName == null) return

    val available = week.mapNotNull { days[it] }
    var openAt by remember { mutableStateOf<Int?>(null) }
    Column(modifier = modifier.fillMaxWidth()) {
        TodayEyebrow("Timeline")
        Spacer(Modifier.height(4.dp))
        Text("Each day's reading, word for word", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted, maxLines = 1)
        Spacer(Modifier.height(16.dp))
        TimelineLine(
            week = week.reversed(),
            today = today,
            has = { it in days },
            onOpen = { date -> days[date]?.let { openAt = available.indexOf(it) } },
        )
        // The newest earlier reading, as a line of text to tap into.
        available.firstOrNull { it.date != today }?.let { latest ->
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(scaleTo = 0.99f, haptic = HapticFeedbackType.Selection) { openAt = available.indexOf(latest) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (latest.date == today.minusDays(1)) "Yesterday" else latest.date.format(LongDate),
                        style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted,
                    )
                    Text(
                        latest.headline.ifBlank { latest.text },
                        style = OrbitaraRitual.copy(fontSize = 20.sp, lineHeight = 26.sp), color = c.ink, maxLines = 2,
                    )
                }
                Text("Read", style = TodayCaption.copy(fontWeight = FontWeight.Medium), color = c.gold, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }

    openAt?.let { start ->
        OnRecordSheet(days = available, startIndex = start.coerceAtLeast(0), onDismiss = { openAt = null })
    }
}

private val StampDay = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val StampMonth = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
private val LongDate = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault())

/**
 * Seven days on one hairline, oldest on the left. A filled dot is a day with a reading to open;
 * a hollow one is a day with none; today is the gold ring at the end.
 */
@Composable
private fun TimelineLine(week: List<LocalDate>, today: LocalDate, has: (LocalDate) -> Boolean, onOpen: (LocalDate) -> Unit) {
    val c = rememberTodayColors()
    Box(Modifier.fillMaxWidth()) {
        // The line runs through the dots, from the first day to the last.
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 27.dp)
                .height(0.8.dp)
                .background(c.hairline),
        )
        Row(Modifier.fillMaxWidth()) {
            week.forEach { date ->
                val isToday = date == today
                val available = has(date)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .pressable(enabled = available, scaleTo = 0.94f, haptic = HapticFeedbackType.Selection) { onOpen(date) }
                        .semantics {
                            contentDescription = if (available) "Reading from ${date.format(LongDate)}" else "No reading for ${date.format(LongDate)}"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (isToday) "TODAY" else date.format(StampDay).uppercase(),
                        style = com.orbitara.astrology.theme.OrbitaraEyebrow.copy(fontSize = 9.sp),
                        color = if (isToday) c.gold else c.inkMuted,
                        maxLines = 1, softWrap = false,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                        when {
                            isToday -> {
                                Box(Modifier.size(16.dp).border(1.2.dp, c.gold, CircleShape))
                                Box(Modifier.size(8.dp).background(c.gold, CircleShape))
                            }
                            available -> Box(Modifier.size(9.dp).background(c.ink, CircleShape))
                            else -> Box(Modifier.size(9.dp).background(OrbitaraTheme.colors.canvas, CircleShape).border(1.dp, c.hairline, CircleShape))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        date.dayOfMonth.toString(),
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 20.sp, lineHeight = 24.sp),
                        color = when {
                            isToday -> c.ink
                            available -> c.ink
                            else -> c.inkMuted.copy(alpha = 0.55f)
                        },
                    )
                }
            }
        }
    }
}

/** One page per recorded day; swipe for the day before. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnRecordSheet(days: List<TimelineDay>, startIndex: Int, onDismiss: () -> Unit) {
    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    val pager = rememberPagerState(initialPage = startIndex) { days.size }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.card,
        scrimColor = palette.canvas.copy(alpha = if (palette.isDark) 0.72f else 0.48f),
    ) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) { page ->
            val day = days[page]
            val date = day.date
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp, bottom = 32.dp)
                    .navigationBarsPadding(),
            ) {
                TodayEyebrow(if (day.seenHere) "On record" else "Published that day")
                Spacer(Modifier.height(8.dp))
                Text(date.format(LongDate), style = TodayCaption, color = c.inkSecondary)
                Spacer(Modifier.height(22.dp))
                if (day.headline.isNotBlank()) {
                    Text(day.headline, style = OrbitaraHeroHeadline.copy(fontSize = 32.sp, lineHeight = 38.sp), color = c.ink)
                    Spacer(Modifier.height(16.dp))
                }
                Text(day.text, style = TodayBody.copy(fontSize = 17.sp, lineHeight = 27.sp), color = c.inkSecondary)
                Spacer(Modifier.height(28.dp))
                TodayHairline()
                Spacer(Modifier.height(14.dp))
                Text(
                    if (day.seenHere) "Exactly as it was shown to you that day. Kept on this device; nothing is rewritten afterwards."
                    else "Your sign's reading as it was published that day. You didn't open Orbitara then, so this is the shared reading, unchanged.",
                    style = TodayCaption,
                    color = c.inkMuted,
                )
                if (days.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${page + 1} of ${days.size} · swipe for other days",
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.inkMuted,
                    )
                }
            }
        }
    }
}
