package com.orbitara.astrology.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.home.today.*
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

@Composable
internal fun JournalSpotlightReader(
    entries: List<JournalEntry>,
    initialId: String,
    justSaved: Boolean,
    onClose: () -> Unit,
    onEdit: (JournalEntry) -> Unit,
    onDelete: (JournalEntry) -> Unit,
    onAsk: (JournalEntry) -> Unit,
) {
    val c = rememberTodayColors()
    val p = OrbitaraTheme.colors
    val pageIds = remember(entries) { entries.map { it.id } }
    val pager = rememberPagerState(initialPage = pageIds.indexOf(initialId).coerceAtLeast(0), pageCount = { entries.size })
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var shareEntry by remember { mutableStateOf<JournalEntry?>(null) }
    var selectedId by rememberSaveable(initialId) { mutableStateOf(initialId) }
    var previousIds by remember { mutableStateOf(pageIds) }

    LaunchedEffect(pageIds) {
        if (previousIds == pageIds) return@LaunchedEffect
        val selected = journalPageSelection(selectedId, previousIds, pageIds) ?: return@LaunchedEffect
        pager.scrollToPage(pageIds.indexOf(selected))
        previousIds = pageIds
        selectedId = selected
    }
    LaunchedEffect(pager, pageIds) {
        snapshotFlow { pager.settledPage }.collect { settled ->
            if (previousIds == pageIds) pageIds.getOrNull(settled)?.let { selectedId = it }
        }
    }

    val current = entries.firstOrNull { it.id == selectedId } ?: entries.getOrNull(pager.currentPage) ?: entries.first()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(p.canvas).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(OrbitaraIcons.Close, "Close Spotlight", Modifier.size(20.dp), tint = c.ink) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    TodayEyebrow("SPOTLIGHT", color = c.gold)
                    Text("Your words deserve a little light.", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
                }
                Box {
                    IconButton(onClick = { menu = true }) { Text("More", style = TodayCaption, color = c.gold) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = p.card) {
                        if (!current.isSavedReading) {
                            DropdownMenuItem(text = { Text("Edit this page", color = c.ink) }, onClick = { menu = false; onEdit(current) })
                            DropdownMenuItem(text = { Text("Talk it through", color = c.ink) }, onClick = { menu = false; onAsk(current) })
                        }
                        DropdownMenuItem(text = { Text("Delete entry", color = c.ink) }, onClick = { menu = false; onDelete(current) })
                    }
                }
            }
            HorizontalPager(
                state = pager,
                key = { entries[it].id },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 18.dp),
                pageSpacing = 12.dp,
            ) { page ->
                val entry = entries[page]
                JournalReaderPage(entry, justSaved && entry.id == initialId, Modifier.fillMaxSize())
            }
            if (current.isSavedReading) {
                TextButton(onClick = { onAsk(current) }, modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)) {
                    Text("Ask a follow-up", style = TodayCaption, color = c.gold)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(enabled = pager.currentPage > 0, onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } }) {
                    Icon(OrbitaraIcons.ChevronLeft, "Previous entry", Modifier.size(19.dp), tint = if (pager.currentPage > 0) c.ink else c.hairline)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${pager.currentPage + 1} of ${entries.size}", style = TodayCaption.copy(fontSize = 12.sp), color = c.gold)
                    Text(if (entries.size > 1) "Your story so far" else "The beginning of your story", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
                }
                IconButton(enabled = pager.currentPage < entries.lastIndex, onClick = { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(entries.lastIndex)) } }) {
                    Icon(OrbitaraIcons.ChevronRight, "Next entry", Modifier.size(19.dp), tint = if (pager.currentPage < entries.lastIndex) c.ink else c.hairline)
                }
            }
            JournalPrimaryAction("Make a share card", OrbitaraIcons.Share, onClick = { shareEntry = current }, modifier = Modifier.padding(horizontal = 26.dp))
            Text("Choose the words you want to share.", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 13.dp))
        }
        // Render the preview in this dialog's window so it stays above the reader.
        shareEntry?.let { entry -> JournalShareSheet(entry, onDismiss = { shareEntry = null }) }
    }
}

@Composable
internal fun JournalReaderPage(entry: JournalEntry, justSaved: Boolean, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val p = OrbitaraTheme.colors
    val accent = journalMoodAccent(entry.mood, p.isDark)
    val shape = RoundedCornerShape(28.dp)
    Box(modifier.clip(shape).background(p.card).background(Brush.verticalGradient(listOf(accent.copy(alpha = .13f), p.card))).border(.8.dp, accent.copy(alpha = .22f), shape)) {
        JournalConstellationArt(Modifier.matchParentSize())
        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp)) {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    TodayEyebrow(entry.date.format(DateTimeFormatter.ofPattern("d MMMM yyyy")), color = accent)
                    Text(entry.date.format(DateTimeFormatter.ofPattern("EEEE, h:mm a")), style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
                }
                JournalMoodLabel(entry, accent)
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(28.dp))
                if (justSaved) {
                    Row(Modifier.background(accent.copy(alpha = .1f), CircleShape).padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(OrbitaraIcons.Check, null, Modifier.size(12.dp), tint = accent)
                        Text("A moment, kept.", style = TodayCaption.copy(fontSize = 12.sp), color = c.ink)
                    }
                    Spacer(Modifier.height(22.dp))
                }
                if (entry.astrologicalContext.isNotBlank()) {
                    Text(entry.astrologicalContext, style = JournalDisplay.copy(fontSize = 24.sp, lineHeight = 29.sp), color = c.inkSecondary)
                    Spacer(Modifier.height(22.dp))
                    Box(Modifier.width(30.dp).height(1.dp).background(accent.copy(alpha = .6f)))
                    Spacer(Modifier.height(24.dp))
                }
                SelectionContainer {
                    Text(entry.content, style = com.orbitara.astrology.theme.ReadingTypography.forText(entry.content, JournalReading.copy(fontSize = 24.sp, lineHeight = 36.sp)), color = c.ink)
                }
                Spacer(Modifier.height(28.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(OrbitaraIcons.Edit, null, Modifier.size(13.dp), tint = accent)
                Spacer(Modifier.width(7.dp))
                Text(if (entry.id.startsWith("ask:")) "A reading you wanted to keep" else "Written by you. For you.", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
            }
        }
    }
}
