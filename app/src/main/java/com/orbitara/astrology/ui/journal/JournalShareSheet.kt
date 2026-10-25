package com.orbitara.astrology.ui.journal

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.ui.components.ShareStudio
import com.orbitara.astrology.ui.home.today.*
import com.orbitara.astrology.utils.JournalShareCard

internal const val JOURNAL_SHARE_LIMIT = 280

/** Cuts at a word and a Unicode code point boundary without stripping the writer's punctuation. */
internal fun journalShareExcerpt(content: String, limit: Int = JOURNAL_SHARE_LIMIT): String {
    val clean = content.trim().replace(Regex("\\s+"), " ")
    if (clean.codePointCount(0, clean.length) <= limit) return clean
    val end = clean.offsetByCodePoints(0, limit)
    val space = clean.lastIndexOf(' ', end)
    return clean.substring(0, if (space > end / 2) space else end).trimEnd()
}

@Composable
internal fun JournalShareSheet(entry: JournalEntry, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    var words by rememberSaveable(entry.id) { mutableStateOf(journalShareExcerpt(entry.content)) }
    var showDate by rememberSaveable(entry.id) { mutableStateOf(false) }
    ShareStudio(
        title = "A little of you, shared",
        subtitle = "YOUR JOURNAL, YOUR CHOICE",
        cardType = "journal",
        caption = "A little moment from my journal.",
        renderKey = listOf(entry.id, words, showDate),
        onDismiss = onDismiss,
        canRender = words.isNotBlank(),
        render = { JournalShareCard.render(context, words, entry.date, entry.mood, showDate) },
        editor = {
            Spacer(Modifier.height(14.dp))
            TodayEyebrow("CHOOSE YOUR WORDS")
            Spacer(Modifier.height(8.dp))
            BasicTextField(
                value = words,
                onValueChange = { next ->
                    val count = next.codePointCount(0, next.length)
                    words = if (count <= JOURNAL_SHARE_LIMIT) next else next.substring(0, next.offsetByCodePoints(0, JOURNAL_SHARE_LIMIT))
                },
                textStyle = TodayBody.copy(color = c.ink),
                cursorBrush = SolidColor(c.gold),
                modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp).padding(vertical = 8.dp),
            )
            Text("${words.codePointCount(0, words.length)} / $JOURNAL_SHARE_LIMIT characters\nYour original entry stays as you wrote it", style = TodayCaption, color = c.inkSecondary)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Include the date", style = TodayCaption, color = c.inkSecondary, modifier = Modifier.weight(1f))
                Switch(checked = showDate, onCheckedChange = { showDate = it }, colors = SwitchDefaults.colors(checkedTrackColor = c.gold))
            }
            TodayHairline()
            Text("Only the words in this preview go on your card.", style = TodayCaption, color = c.inkSecondary, modifier = Modifier.padding(vertical = 10.dp))
        },
    )
}
