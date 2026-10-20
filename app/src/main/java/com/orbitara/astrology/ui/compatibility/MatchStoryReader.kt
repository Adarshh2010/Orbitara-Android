package com.orbitara.astrology.ui.compatibility

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.orbitara.astrology.data.match.MatchStory
import com.orbitara.astrology.theme.OrbitaraNoteFamily
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.FullBleedDialogBars
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import kotlinx.coroutines.launch

/** The free match read, full screen. Opening or finishing it never spends a report. */
@Composable
internal fun MatchStoryReader(story: MatchStory.Story, hasReport: Boolean, onClose: () -> Unit, onReport: () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = onClose)
        FullBleedDialogBars()
        MatchStoryContent(story, hasReport, onClose, onReport)
    }
}

/**
 * Read like a small book: the two signs engraved side by side, chapters set in serif with a
 * line at the end of each that opens the next, a thin bar that fills as you read, and the
 * folded part of the story waiting at the end.
 */
@Composable
internal fun MatchStoryContent(story: MatchStory.Story, hasReport: Boolean, onClose: () -> Unit, onReport: () -> Unit) {
    val c = rememberTodayColors()
    val love = rememberLovePalette(c)
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var contents by rememberSaveable { mutableStateOf(false) }
    val total = story.chapters.size + 2
    val chapter by remember { derivedStateOf { list.firstVisibleItemIndex.coerceIn(0, story.chapters.size) } }
    val progress by remember {
        derivedStateOf {
            val info = list.layoutInfo
            val first = info.visibleItemsInfo.firstOrNull()
            val within = if (first != null && first.size > 0) (-first.offset).toFloat() / first.size else 0f
            if (info.visibleItemsInfo.lastOrNull()?.index == total - 1 && !list.canScrollForward) 1f
            else ((list.firstVisibleItemIndex + within.coerceIn(0f, 1f)) / (total - 1)).coerceIn(0f, 1f)
        }
    }
    val body = TextStyle(fontFamily = OrbitaraNoteFamily, fontSize = 18.sp, lineHeight = 30.sp)
    val cta = if (hasReport) "Read our full report" else "Unlock our full report"

    Column(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas).systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TodayEyebrow("The two of you")
                Text(
                    if (chapter == 0) "${story.minutes} min read · ${story.chapters.size} chapters"
                    else "Chapter $chapter of ${story.chapters.size}",
                    style = TodayCaption, color = c.inkMuted,
                )
            }
            Box {
                androidx.compose.material3.TextButton(onClick = { contents = true }) {
                    Text("Chapters", style = TodayCaption.copy(fontSize = 14.sp), color = c.gold)
                }
                DropdownMenu(expanded = contents, onDismissRequest = { contents = false }) {
                    DropdownMenuItem(text = { Text("The beginning") }, onClick = { contents = false; scope.launch { list.scrollToItem(0) } })
                    story.chapters.forEachIndexed { index, ch ->
                        DropdownMenuItem(text = { Text("${index + 1}. ${ch.title}") }, onClick = {
                            contents = false
                            scope.launch { list.scrollToItem(index + 1) }
                        })
                    }
                }
            }
            Box(Modifier.size(48.dp).pressable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(OrbitaraIcons.Close, "Close reading", tint = c.inkSecondary, modifier = Modifier.size(18.dp))
            }
        }
        // Reading progress: a hairline that fills with rose as the story goes on.
        Box(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 24.dp).padding(top = 6.dp).height(2.dp).clip(RoundedCornerShape(2.dp)).background(c.hairline)) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(love.rose))
        }

        LazyColumn(
            state = list,
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 40.dp),
        ) {
            item(key = "cover") {
                Column {
                    CouplePlates(story)
                    Spacer(Modifier.height(18.dp))
                    TodayEyebrow(story.eyebrow)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        story.title,
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 42.sp, lineHeight = 48.sp, letterSpacing = (-0.6).sp),
                        color = c.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.height(20.dp))
                    story.lead.split("\n\n").forEach { para ->
                        Text(para, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp), color = c.ink)
                        Spacer(Modifier.height(12.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    StartRow(first = story.chapters.firstOrNull()?.title) { scope.launch { list.animateScrollToItem(1) } }
                    Spacer(Modifier.height(8.dp))
                }
            }
            itemsIndexed(story.chapters, key = { index, _ -> "chapter-$index" }) { index, ch ->
                Column {
                    Spacer(Modifier.height(36.dp))
                    TodayHairline()
                    Spacer(Modifier.height(22.dp))
                    Text(
                        "Chapter ${ROMAN.getOrElse(index) { "${index + 1}" }}",
                        style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.6.sp), color = c.inkMuted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        ch.title,
                        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 35.sp, letterSpacing = (-0.3).sp),
                        color = c.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                    ch.blocks.forEach { block -> StoryBlock(block, body) }
                    ch.next?.let { next ->
                        Spacer(Modifier.height(28.dp))
                        Text(
                            next,
                            style = OrbitaraRitual.copy(fontSize = 17.sp, lineHeight = 24.sp),
                            color = c.gold,
                            modifier = Modifier.fillMaxWidth().pressable(scaleTo = 0.99f) { scope.launch { list.animateScrollToItem(index + 2) } }.padding(vertical = 10.dp),
                        )
                    }
                }
            }
            item(key = "ending") {
                Column {
                    Spacer(Modifier.height(36.dp))
                    TodayHairline()
                    Spacer(Modifier.height(26.dp))
                    Text(story.closing, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp), color = c.ink)
                    Spacer(Modifier.height(32.dp))
                    FoldedReportCard(you = story.you, them = story.them, cta = cta, note = null, onUnlock = onReport, teaser = true, firstChapter = story.chapters.size + 1)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Back to our match", style = TodayCaption.copy(fontSize = 14.sp), color = c.inkSecondary,
                        modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp).pressable(onClick = onClose).padding(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StartRow(first: String?, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Row(
        Modifier.fillMaxWidth().pressable(scaleTo = 0.99f, onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Start reading", style = TodayCaption.copy(fontSize = 14.sp), color = c.gold)
            if (first != null) Text(first, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 19.sp), color = c.ink)
        }
        Icon(OrbitaraIcons.ChevronRight, contentDescription = null, tint = c.gold, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun StoryBlock(block: MatchStory.Block, body: TextStyle) {
    val c = rememberTodayColors()
    when (block) {
        is MatchStory.Block.Lead -> {
            Spacer(Modifier.height(14.dp))
            Text(block.text, style = OrbitaraRitual.copy(fontSize = 20.sp, lineHeight = 27.sp), color = c.inkSecondary)
        }
        is MatchStory.Block.Para -> {
            Spacer(Modifier.height(16.dp))
            Text(block.text, style = body, color = c.ink)
        }
        is MatchStory.Block.Heading -> {
            Spacer(Modifier.height(26.dp))
            TodayEyebrow(block.text, color = c.inkMuted, modifier = Modifier.semantics { heading() })
        }
        is MatchStory.Block.Facts -> {
            Spacer(Modifier.height(18.dp))
            StoryFacts(block.rows)
        }
        is MatchStory.Block.Pull -> {
            Spacer(Modifier.height(32.dp))
            PullQuote(block.text)
            Spacer(Modifier.height(4.dp))
        }
        is MatchStory.Block.Score -> {
            Spacer(Modifier.height(24.dp))
            ScoreBlock(block)
        }
        is MatchStory.Block.Recognise -> {
            Spacer(Modifier.height(26.dp))
            TodayEyebrow(block.title, color = c.inkMuted)
            Spacer(Modifier.height(6.dp))
            block.items.forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("—", style = body, color = c.gold, modifier = Modifier.width(26.dp))
                    Text(item, style = body, color = c.ink, modifier = Modifier.weight(1f))
                }
            }
        }
        is MatchStory.Block.Sky -> {
            Spacer(Modifier.height(30.dp))
            TodayHairline()
            Spacer(Modifier.height(16.dp))
            TodayEyebrow(block.title)
            Spacer(Modifier.height(8.dp))
            Text(block.text, style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 26.sp), color = c.inkSecondary)
            Spacer(Modifier.height(16.dp))
            TodayHairline()
        }
    }
}
