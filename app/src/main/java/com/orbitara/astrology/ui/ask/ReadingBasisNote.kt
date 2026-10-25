package com.orbitara.astrology.ui.ask

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.ReadingTypography
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.viewmodel.ReadingBasis

/** Optional explanation from the reading's own metadata. No placement is filled in by the UI. */
@Composable
internal fun ReadingBasisNote(basis: ReadingBasis?, readingKey: String, modifier: Modifier = Modifier) {
    if (basis == null) return
    val facts = basis.evidence.filter { it.title.isNotBlank() || it.detail.isNotBlank() }
    if (facts.isEmpty() && basis.limitation.isNullOrBlank()) return
    val c = rememberTodayColors()
    var expanded by rememberSaveable(readingKey) { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Close the reading notes" else if (basis.personalised) "The astrology behind this" else "About this reading",
                style = ReadingTypography.Caption, color = c.gold)
        }
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (basis.label.isNotBlank()) Text(basis.label, style = ReadingTypography.Caption, color = c.inkSecondary)
                facts.forEach { fact ->
                    if (fact.title.isNotBlank()) Text(fact.title, style = ReadingTypography.forText(fact.title, ReadingTypography.Quote), color = c.ink)
                    if (fact.detail.isNotBlank()) Text(fact.detail, style = ReadingTypography.forText(fact.detail), color = c.inkSecondary)
                }
                basis.limitation?.takeIf(String::isNotBlank)?.let {
                    Text(it, style = ReadingTypography.forText(it, ReadingTypography.Caption), color = c.inkSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
