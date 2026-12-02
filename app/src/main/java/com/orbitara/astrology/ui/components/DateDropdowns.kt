package com.orbitara.astrology.ui.components

import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CardBackgroundSubtle
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.utils.HapticFeedbackType

/** Month names for every date picker in the app. */
val DATE_MONTHS = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/**
 * The app's one way to choose a date: Month, Day and Year boxes, each opening a short list.
 *
 * Used wherever a date is asked for (onboarding, Your Person, Compatibility, editing birth
 * details), so it is always the same gesture. [day], [month] are 0 when unset; [year] null.
 * [years] runs newest first.
 */
@Composable
fun DateDropdowns(
    day: Int,
    month: Int,
    year: Int?,
    onDay: (Int) -> Unit,
    onMonth: (Int) -> Unit,
    onYear: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    years: List<Int> = remember { (java.time.LocalDate.now().year downTo 1930).toList() },
) {
    val yearIndex = year?.let { years.indexOf(it) + 1 }?.takeIf { it > 0 } ?: 0
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OrbitaraDropdown(
            selectedIndex = month.coerceIn(0, 12),
            items = listOf("Month") + DATE_MONTHS,
            onSelect = onMonth,
            modifier = Modifier.weight(1.15f),
        )
        OrbitaraDropdown(
            selectedIndex = day.coerceIn(0, 31),
            items = listOf("Day") + (1..31).map { it.toString() },
            onSelect = onDay,
            modifier = Modifier.weight(0.85f),
        )
        OrbitaraDropdown(
            selectedIndex = yearIndex,
            items = listOf("Year") + years.map { it.toString() },
            onSelect = { i -> onYear(if (i > 0) years[i - 1] else null) },
            modifier = Modifier.weight(1f),
        )
    }
}

/** One box of [DateDropdowns], or any short choice: the value, a chevron, a list in a sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitaraDropdown(
    selectedIndex: Int,
    items: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSheet by remember { mutableStateOf(false) }
    val rule = com.orbitara.astrology.ui.home.today.rememberTodayColors().hairline
    // items[0] is the placeholder; an empty list would have nothing to show or pick.
    if (items.isEmpty()) return

    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .iosPressable(hapticType = HapticFeedbackType.Selection) { showSheet = true }
                .heightIn(min = 48.dp)
                .drawBehind {
                    drawLine(rule, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 0.8.dp.toPx())
                },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Clamped: the list can be rebuilt for a frame while the index is caller state.
            val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
            Text(
                text = items[safeIndex],
                style = com.orbitara.astrology.ui.home.today.TodayBody,
                color = if (safeIndex > 0) LabelPrimary else LabelTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (showSheet) OrbitaraIcons.ChevronUp else OrbitaraIcons.ChevronDown,
                contentDescription = null,
                tint = LabelTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
            onDismissRequest = { showSheet = false },
            containerColor = SystemDarkElevated,
            dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
                Text(
                    text = items[0],
                    style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    color = LabelPrimary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                )
                val listState = rememberLazyListState(
                    initialFirstVisibleItemIndex = if (selectedIndex > 3) (selectedIndex - 3).coerceAtMost(items.size - 2) else 0,
                )
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(count = items.size - 1, key = { items[it + 1] }, contentType = { "dropdown_item" }) { idx ->
                        val index = idx + 1
                        val isSelected = selectedIndex == index
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) AccentGold.copy(alpha = 0.15f) else Color.Transparent)
                                .clickable {
                                    onSelect(index)
                                    showSheet = false
                                }
                                .padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = items[index],
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) AccentGold else LabelPrimary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
