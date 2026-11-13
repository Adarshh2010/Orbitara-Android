package com.orbitara.astrology.ui.home.today

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.orbitara.astrology.data.DailyReadingBasis

/** Sun, Moon or Rising: the page's word tabs, with a spoken label for each sign. */
@Composable
fun ReadingSignChoice(
    selected: DailyReadingBasis,
    available: Set<DailyReadingBasis>,
    onSelect: (DailyReadingBasis) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = DailyReadingBasis.entries
    TodayWordTabs(
        labels = options.map { it.label },
        selectedIndex = selected.ordinal,
        onSelect = { onSelect(options[it]) },
        modifier = modifier,
        enabled = { options[it] in available },
        description = {
            val basis = options[it]
            if (basis in available) "Read for your ${basis.label}" else "${basis.label} reading unavailable without birth chart details"
        },
    )
}
