package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.border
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
        Row(verticalAlignment = Alignment.Bottom) {
            TodayEyebrow("Your last 7 days")
            Spacer(Modifier.width(10.dp))
            Text("Each day's reading, word for word", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            week.forEach { date ->
                val day = days[date]
                DateStamp(
                    date = date,
                    isToday = date == today,
                    available = day != null,
                    onClick = { day?.let { openAt = available.indexOf(it) } },
                )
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

/** A small printed date: weekday in tracked caps, the day in serif, the month beneath. */
@Composable
private fun DateStamp(date: LocalDate, isToday: Boolean, available: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .alpha(if (available) 1f else 0.38f)
            .pressable(enabled = available, scaleTo = 0.96f, haptic = HapticFeedbackType.Selection, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (available) "Reading from ${date.format(LongDate)}" else "No reading for ${date.format(LongDate)}" }
            .border(if (isToday) 1.2.dp else 0.8.dp, if (isToday) c.gold else c.hairline, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .width(34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            if (isToday) "TODAY" else date.format(StampDay).uppercase(),
            style = com.orbitara.astrology.theme.OrbitaraEyebrow.copy(fontSize = 9.sp),
            color = c.inkMuted,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            date.dayOfMonth.toString(),
            style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 28.sp),
            color = c.ink,
        )
        Text(date.format(StampMonth), style = TodayCaption.copy(fontSize = 11.sp, lineHeight = 14.sp), color = c.inkMuted)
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
