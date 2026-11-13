package com.orbitara.astrology.ui.natal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.readings.ChartStory
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.compatibility.RestOfStoryCard
import com.orbitara.astrology.ui.compatibility.StoryBook
import com.orbitara.astrology.ui.compatibility.StoryCoverText
import com.orbitara.astrology.ui.compatibility.StoryStartRow
import com.orbitara.astrology.ui.components.FullBleedDialogBars
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * "Read more about you", full screen: the Sun's engraving on the cover, the big three as
 * chapters, and the rest of the chart (the birth chart report) waiting at the end.
 */
@Composable
internal fun ChartStoryReader(
    story: ChartStory.Story,
    ownsReport: Boolean,
    onReport: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = onClose)
        FullBleedDialogBars()
        ChartStoryContent(story, ownsReport, onReport, onClose)
    }
}

@Composable
internal fun ChartStoryContent(story: ChartStory.Story, ownsReport: Boolean, onReport: () -> Unit, onClose: () -> Unit) {
    val c = rememberTodayColors()
    StoryBook(
        readingKind = com.orbitara.astrology.data.AnalyticsManager.ReadingKind.Chart,
        eyebrow = "All about you",
        minutes = story.minutes,
        chapters = story.chapters,
        accent = c.gold,
        onClose = onClose,
        cover = { start ->
            Box(Modifier.fillMaxWidth().height(170.dp).clipToBounds()) {
                EngravedSky(plate = SkyPlate.forSign(story.sun), placement = SkyPlacement.Vignette, intensity = 0.95f, grain = false)
            }
            Spacer(Modifier.height(18.dp))
            StoryCoverText(eyebrow = story.eyebrow, title = story.title, lead = story.lead)
            StoryStartRow(first = story.chapters.firstOrNull()?.title, onClick = start)
            Spacer(Modifier.height(8.dp))
        },
        ending = {
            Text(story.closing, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp), color = c.ink)
            Spacer(Modifier.height(32.dp))
            RestOfStoryCard(
                eyebrow = "The rest of your chart",
                headline = "Written only for ${story.name ?: "you"}",
                lines = listOf(
                    "Your Venus: how you love, and what you need back",
                    "Your Mars: what you will always fight for",
                    "How your planets talk to each other",
                    "A letter written only to you",
                ),
                cta = if (ownsReport) "Open my birth chart report" else "See my full birth chart",
                note = null,
                onUnlock = { onClose(); onReport() },
                plate = SkyPlate.forSign(story.moon ?: story.sun) ?: SkyPlate.CYGNUS,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Back to my chart", style = TodayCaption.copy(fontSize = 15.sp), color = c.inkSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp).pressable(onClick = onClose).padding(14.dp),
            )
        },
    )
}
