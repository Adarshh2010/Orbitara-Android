package com.orbitara.astrology.ui.ask

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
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
        TextButton(
            onClick = { expanded = !expanded },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        ) {
            Text(if (expanded) "Close the reading notes" else if (basis.personalised) "The astrology behind this" else "About this reading",
                style = ReadingTypography.Caption, color = c.gold)
        }
        if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (basis.label.isNotBlank()) Text(basis.label, style = ReadingTypography.Caption, color = c.inkSecondary)
                // Lines about a planet carry the planet; when none does, the notes stay plain text.
                val bodies = facts.map { bodyNamedIn(it.title) }
                val anyBody = bodies.any { it != null }
                facts.forEachIndexed { index, fact ->
                    FactRow(index, fact, bodies[index], anyBody)
                }
                basis.limitation?.takeIf(String::isNotBlank)?.let {
                    Text(it, style = ReadingTypography.forText(it, ReadingTypography.Caption), color = c.inkSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** The first planet a line names, when there is a picture of it. */
internal fun bodyNamedIn(title: String): String? =
    Regex("\\b(sun|moon|mercury|venus|mars|jupiter|saturn|uranus|neptune)\\b")
        .find(title.lowercase())?.value?.takeIf { com.orbitara.astrology.ui.components.hasSkyBody(it) }

@Composable
private fun FactRow(index: Int, fact: com.orbitara.astrology.viewmodel.ReadingEvidence, body: String?, indent: Boolean) {
    val c = rememberTodayColors()
    val reduce = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val shown = remember(fact) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(fact) { shown.animateTo(1f, tween(600, index * 110, CubicBezierEasing(0.22f, 0.61f, 0.2f, 1f))) }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).graphicsLayer { alpha = shown.value }) {
        if (indent) {
            Box(Modifier.width(52.dp).padding(top = 2.dp), contentAlignment = Alignment.TopStart) {
                // A birth chart's Moon is not tonight's, so it is shown whole rather than in a phase.
                if (body != null) com.orbitara.astrology.ui.components.SkyThumb(body, 34.dp, moonAngle = 180f, still = true)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (fact.title.isNotBlank()) Text(fact.title, style = ReadingTypography.forText(fact.title, ReadingTypography.Quote), color = c.ink)
            if (fact.detail.isNotBlank()) Text(fact.detail, style = ReadingTypography.forText(fact.detail), color = c.inkSecondary)
        }
    }
}
