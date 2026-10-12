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
@Composable
fun OnRecordStrip(today: LocalDate, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val revision by ReadingRecord.revision.collectAsState()
    var days by remember { mutableStateOf<List<ReadingRecord.Day>>(emptyList()) }
    LaunchedEffect(revision, today) {
        val todayKey = today.toString()
        days = withContext(Dispatchers.IO) {
            // Today included, so the record is visible from the first morning rather than only
            // from the second: it starts the moment a reading is shown.
            ReadingRecord.days(context).filter { it.dateKey <= todayKey }
        }
    }
    if (days.isEmpty()) return

    var openAt by remember { mutableStateOf<Int?>(null) }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            TodayEyebrow("On record")
            Spacer(Modifier.width(10.dp))
            Text("Earlier readings, word for word", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            days.take(14).forEachIndexed { index, day ->
                val date = runCatching { LocalDate.parse(day.dateKey) }.getOrNull() ?: return@forEachIndexed
                DateStamp(date = date, onClick = { openAt = index })
            }
        }
    }

    openAt?.let { start ->
        OnRecordSheet(days = days, startIndex = start, onDismiss = { openAt = null })
    }
}

private val StampDay = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())
private val StampMonth = DateTimeFormatter.ofPattern("MMM", Locale.getDefault())
private val LongDate = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault())

/** A small printed date: weekday in tracked caps, the day in serif, the month beneath. */
@Composable
private fun DateStamp(date: LocalDate, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .pressable(scaleTo = 0.96f, haptic = HapticFeedbackType.Selection, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Reading from ${date.format(LongDate)}" }
            .border(0.8.dp, c.hairline, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .width(34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            date.format(StampDay).uppercase(),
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
private fun OnRecordSheet(days: List<ReadingRecord.Day>, startIndex: Int, onDismiss: () -> Unit) {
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
            val date = runCatching { LocalDate.parse(day.dateKey) }.getOrNull()
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp, bottom = 32.dp)
                    .navigationBarsPadding(),
            ) {
                TodayEyebrow("On record")
                Spacer(Modifier.height(8.dp))
                Text(date?.format(LongDate) ?: day.dateKey, style = TodayCaption, color = c.inkSecondary)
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
                    "Exactly as it was shown that day. Kept on this device; nothing is rewritten afterwards.",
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
