package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.pressable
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
    // One line, in words: the question and its two answers, with no button chrome.
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        FeedbackWord(if (sent) "Thank you for telling us" else "Was this reading useful?", c.inkSecondary)
        if (!sent) {
            FeedbackWord("Yes, it helped", c.gold) { sent = true; onFeedback(true) }
            FeedbackWord("Not this time", c.inkSecondary) { sent = true; onFeedback(false) }
        }
    }
}

@Composable
private fun FeedbackWord(text: String, color: androidx.compose.ui.graphics.Color, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.pressable(role = Role.Button, onClick = onClick) else Modifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = ReadingTypography.Caption, color = color)
    }
}
