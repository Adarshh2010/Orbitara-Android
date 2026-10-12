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
    // Earlier days only: today's reading is already on the page above. One row of dates, one
    // reading beneath it: the week fits in the space of a single entry.
    val earlier = week.filter { it != today }.reversed()
    var picked by remember(today) { mutableStateOf(today.minusDays(1)) }
    Column(modifier = modifier.fillMaxWidth()) {
        TodayEyebrow("Timeline")
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            earlier.forEach { date ->
                val selected = date == picked
                val has = date in days
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .pressable(scaleTo = 0.95f, haptic = HapticFeedbackType.Selection) { picked = date }
                        .semantics { contentDescription = date.format(LongDate) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        date.format(DayInitial).uppercase(),
                        style = com.orbitara.astrology.theme.OrbitaraEyebrow.copy(fontSize = 9.sp),
                        color = if (selected) c.gold else c.inkMuted, maxLines = 1, softWrap = false,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        date.dayOfMonth.toString(),
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 20.sp, lineHeight = 24.sp),
                        color = when {
                            selected -> c.ink
                            has -> c.inkSecondary
                            else -> c.inkMuted.copy(alpha = 0.5f)
                        },
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.width(18.dp).height(2.dp).background(if (selected) c.gold else androidx.compose.ui.graphics.Color.Transparent))
                }
            }
        }
        TodayHairline()
        Spacer(Modifier.height(14.dp))
        val day = days[picked]
        Column(
            Modifier
                .fillMaxWidth()
                .pressable(enabled = day != null, scaleTo = 0.99f, haptic = HapticFeedbackType.Selection) {
                    day?.let { openAt = available.indexOf(it) }
                },
        ) {
            Text(
                (if (picked == today.minusDays(1)) "Yesterday" else picked.format(RowDate)).uppercase(),
                style = com.orbitara.astrology.theme.OrbitaraEyebrow.copy(fontSize = 10.sp), color = c.inkMuted,
            )
            Spacer(Modifier.height(5.dp))
            if (day != null) {
                Text(day.headline.ifBlank { day.text }, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 27.sp), color = c.ink, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                Text(day.text, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp), color = c.inkSecondary, maxLines = 2)
                if (!day.seenHere) {
                    Spacer(Modifier.height(4.dp))
                    Text("The shared reading for your sign", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
                }
            } else {
                Text("Nothing kept for this day", style = TodayBody.copy(fontSize = 15.sp), color = c.inkMuted)
            }
        }
    }

    openAt?.let { start ->
        OnRecordSheet(days = available, startIndex = start.coerceAtLeast(0), onDismiss = { openAt = null })
    }
}

private val StampMonth = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
private val LongDate = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault())

private val RowDate = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())
private val DayInitial = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())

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
                        "${page + 1} of ${days.size}",
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.inkMuted,
                    )
                }
            }
        }
    }
}
