package com.orbitara.astrology.ui.compatibility

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.CompatibilityFacet
import com.orbitara.astrology.data.CompatibilityPoetry
import com.orbitara.astrology.data.match.MatchStory
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.ReadingTypography
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.FullBleedDialogBars
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * One of the four numbers, read in full (iOS: CompatibilityFacetReading): the score, its own
 * passage, and the chapters of the couple's story that speak to it, set like the match read.
 */
@Composable
internal fun MatchFacetReader(facet: CompatibilityFacet, story: MatchStory.Story?, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = onClose)
        FullBleedDialogBars()
        val c = rememberTodayColors()
        val love = rememberLovePalette(c)
        val prose = CompatibilityPoetry.allFacets.firstOrNull { it.heading.startsWith(facet.label, ignoreCase = true) }
        val title = prose?.heading?.substringAfter(':', facet.label)?.trim() ?: facet.label
        StoryBook(
            eyebrow = story?.let { "${it.userSign} × ${it.partnerSign} · ${facet.label}" } ?: facet.label,
            minutes = 3,
            chapters = facetChapters(facet.label, story),
            accent = love.rose,
            onClose = onClose,
            cover = { _ ->
                Spacer(Modifier.height(18.dp))
                Text(title, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 40.sp, lineHeight = 45.sp, letterSpacing = (-0.4).sp),
                    color = c.ink, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${facet.score}", style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 52.sp, lineHeight = 56.sp), color = love.rose)
                    Text("%", style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 21.sp), color = love.rose, modifier = Modifier.padding(bottom = 10.dp, start = 2.dp))
                }
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)).background(love.track)) {
                    Box(Modifier.fillMaxWidth(facet.score.coerceIn(0, 100) / 100f).height(4.dp).background(love.rose))
                }
                Spacer(Modifier.height(22.dp))
                Text(facet.note, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp), color = c.ink)
                prose?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it.forScore(facet.score), style = ReadingTypography.Body, color = c.ink)
                }
            },
            ending = {
                story?.let {
                    Text(it.closing, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp), color = c.ink)
                    Spacer(Modifier.height(18.dp))
                }
                Text(
                    "Back to our match", style = TodayCaption.copy(fontSize = 15.sp), color = c.inkSecondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp).pressable(onClick = onClose).padding(14.dp),
                )
            },
        )
    }
}

/** Which chapters of the story belong to this number, matched on their titles. */
private fun facetChapters(label: String, story: MatchStory.Story?): List<MatchStory.Chapter> {
    val wanted = when {
        label.startsWith("passion", true) || label.startsWith("attraction", true) -> listOf("why you notice", "the chemistry")
        label.startsWith("communication", true) -> listOf("who leads")
        label.startsWith("trust", true) -> listOf("when it gets hard")
        else -> listOf("what you bring out")
    }
    return story?.chapters.orEmpty().filter { chapter -> wanted.any { chapter.title.lowercase().startsWith(it) } }
}
