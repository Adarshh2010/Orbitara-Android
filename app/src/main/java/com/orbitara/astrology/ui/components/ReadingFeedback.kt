package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.theme.ReadingTypography
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/** Optional product feedback. No question, answer, name or birth data leaves this component. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReadingFeedback(
    kind: AnalyticsManager.ReadingKind,
    readingKey: String,
    modifier: Modifier = Modifier,
    onFeedback: (Boolean) -> Unit = { AnalyticsManager.logReadingFeedback(kind, it) },
) {
    val c = rememberTodayColors()
    var sent by rememberSaveable(kind.name, readingKey) { mutableStateOf(false) }
    Column(modifier) {
        Text(if (sent) "Thank you for telling us" else "Was this reading useful?",
            style = ReadingTypography.Caption, color = c.inkSecondary)
        if (!sent) FlowRow(horizontalArrangement = Arrangement.Start) {
            TextButton(onClick = { if (!sent) { sent = true; onFeedback(true) } }) {
                Text("Yes, it helped", style = ReadingTypography.Caption, color = c.gold)
            }
            TextButton(onClick = { if (!sent) { sent = true; onFeedback(false) } }) {
                Text("Not this time", style = ReadingTypography.Caption, color = c.inkSecondary)
            }
        }
    }
}
