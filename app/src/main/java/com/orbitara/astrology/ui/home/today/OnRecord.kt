package com.orbitara.astrology.ui.home.today

import androidx.compose.ui.text.style.TextOverflow
import com.orbitara.astrology.ui.components.sheetMaxHeight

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
    // Earlier days only: today's reading is already on the page above. One quiet row of
    // dates; a date with a reading opens it.
    val earlier = week.filter { it != today }.reversed()
    Column(modifier = modifier.fillMaxWidth()) {
        TodayEyebrow("Timeline")
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            earlier.forEach { date ->
                val day = days[date]
                val has = day != null
                val isYesterday = date == today.minusDays(1)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .pressable(enabled = has, scaleTo = 0.94f, haptic = HapticFeedbackType.Selection) {
                            day?.let { openAt = available.indexOf(it) }
                        }
                        .semantics { contentDescription = date.format(LongDate) + if (has) "" else ", nothing kept" }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        date.format(DayInitial).uppercase(),
                        style = com.orbitara.astrology.theme.OrbitaraEyebrow.copy(fontSize = 12.sp),
                        color = if (isYesterday) c.gold else c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        date.dayOfMonth.toString(),
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 28.sp),
                        color = if (has) c.ink else c.inkMuted.copy(alpha = 0.45f),
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .size(4.dp)
                            .background(if (has) c.gold else androidx.compose.ui.graphics.Color.Transparent, CircleShape),
                    )
                }
            }
        }
    }

    openAt?.let { start ->
        OnRecordSheet(days = available, startIndex = start.coerceAtLeast(0), onDismiss = { openAt = null })
    }
}

private val LongDate = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault())

private val DayInitial = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())

/** One page per recorded day; swipe for the day before. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OnRecordSheet(days: List<TimelineDay>, startIndex: Int, onDismiss: () -> Unit) {
    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    val pager = rememberPagerState(initialPage = startIndex) { days.size }
    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = palette.card,
        scrimColor = palette.canvas.copy(alpha = if (palette.isDark) 0.72f else 0.48f),
    ) {
        // A fixed height: pages of different lengths used to resize the sheet on every swipe,
        // which read as a bounce.
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.86f),
            verticalAlignment = Alignment.Top,
        ) { page ->
            val day = days[page]
            val date = day.date
            Column(
                Modifier
                    .fillMaxWidth()
                    .sheetMaxHeight().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp, bottom = 32.dp)
                    .navigationBarsPadding(),
            ) {
                TodayEyebrow(if (day.seenHere) "On record" else "Published that day")
                Spacer(Modifier.height(8.dp))
                Text(date.format(LongDate), style = TodayCaption, color = c.inkSecondary)
                Spacer(Modifier.height(22.dp))
                if (day.headline.isNotBlank()) {
                    Text(day.headline, style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.ink)
                    Spacer(Modifier.height(16.dp))
                }
                Text(day.text, style = com.orbitara.astrology.ui.home.today.TodayReading, color = c.inkSecondary)
                Spacer(Modifier.height(28.dp))
                TodayHairline()
                Spacer(Modifier.height(14.dp))
                Text(
                    if (day.seenHere) "Exactly as it was shown to you. Kept on this device, unchanged."
                    else "Your sign's reading as published that day, unchanged.",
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
