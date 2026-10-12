package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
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
    // Earlier days only: today's reading is already on the page above.
    val earlier = week.filter { it != today }
    var expanded by remember { mutableStateOf(false) }
    val shown = if (expanded) earlier else earlier.take(3)
    Column(modifier = modifier.fillMaxWidth()) {
        TodayEyebrow("Timeline")
        Spacer(Modifier.height(6.dp))
        Text(
            "Your readings from the past week. Tap a day to read it again.",
            style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp), color = c.inkSecondary,
        )
        Spacer(Modifier.height(14.dp))
        shown.forEachIndexed { index, date ->
            val day = days[date]
            TimelineRow(
                date = date,
                today = today,
                day = day,
                isFirst = index == 0,
                isLast = index == shown.lastIndex,
                onOpen = { day?.let { openAt = available.indexOf(it) } },
            )
        }
        if (earlier.size > 3) {
            Text(
                if (expanded) "Show less" else "Show the whole week",
                style = TodayCaption.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = c.gold,
                modifier = Modifier
                    .padding(start = 26.dp, top = 4.dp)
                    .pressable(haptic = HapticFeedbackType.Selection) { expanded = !expanded }
                    .padding(vertical = 8.dp),
            )
        }
    }

    openAt?.let { start ->
        OnRecordSheet(days = available, startIndex = start.coerceAtLeast(0), onDismiss = { openAt = null })
    }
}

private val StampMonth = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
private val LongDate = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault())

private val RowDate = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())

/**
 * One earlier day: its date in words, that day's headline, and where the words come from. A
 * thin line with a dot on the left joins the days, newest at the top.
 */
@Composable
private fun TimelineRow(date: LocalDate, today: LocalDate, day: TimelineDay?, isFirst: Boolean, isLast: Boolean, onOpen: () -> Unit) {
    val c = rememberTodayColors()
    val label = when (date) {
        today.minusDays(1) -> "Yesterday · ${date.format(RowDate)}"
        else -> date.format(RowDate)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .pressable(enabled = day != null, scaleTo = 0.99f, haptic = HapticFeedbackType.Selection, onClick = onOpen)
            .semantics { contentDescription = if (day != null) "Reading from ${date.format(LongDate)}" else "No reading for ${date.format(LongDate)}" },
    ) {
        // The rail: a line through every day, a dot on this one.
        Box(Modifier.width(26.dp).fillMaxHeight()) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isFirst) 9.dp else 0.dp, bottom = if (isLast) 0.dp else 0.dp)
                    .width(0.8.dp)
                    .fillMaxHeight(if (isLast) 0.12f else 1f)
                    .background(c.hairline),
            )
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .size(10.dp)
                    .background(if (day != null) c.gold else OrbitaraTheme.colors.canvas, CircleShape)
                    .border(1.dp, if (day != null) c.gold else c.hairline, CircleShape),
            )
        }
        Column(Modifier.weight(1f).padding(bottom = 18.dp)) {
            Text(label, style = TodayCaption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium), color = c.inkMuted)
            Spacer(Modifier.height(3.dp))
            if (day != null) {
                Text(
                    day.headline.ifBlank { day.text },
                    style = OrbitaraRitual.copy(fontSize = 20.sp, lineHeight = 26.sp), color = c.ink, maxLines = 2,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    if (day.seenHere) "You read this · tap to read again" else "Your sign's reading that day · tap to read",
                    style = TodayCaption.copy(fontSize = 12.sp), color = c.gold,
                )
            } else {
                Text("No reading saved for this day", style = TodayBody.copy(fontSize = 15.sp), color = c.inkMuted)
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
