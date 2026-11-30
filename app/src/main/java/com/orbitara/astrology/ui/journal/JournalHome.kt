package com.orbitara.astrology.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.ActivityIndicator
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.rememberSkyPlate
import com.orbitara.astrology.ui.home.today.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal val JournalDisplay = ReadingTypography.Title.copy(fontSize = 30.sp, lineHeight = 35.sp)
internal val JournalReading = ReadingTypography.Body.copy(fontSize = 21.sp, lineHeight = 33.sp)

@Composable
internal fun JournalHomeContent(
    entries: List<JournalEntry>,
    today: LocalDate,
    theme: JournalTheme,
    prompt: String,
    hasDraft: Boolean,
    loading: Boolean = false,
    loadError: Boolean = false,
    openingComposer: Boolean = false,
    onTheme: (JournalTheme) -> Unit,
    onAnotherPrompt: () -> Unit,
    onWrite: () -> Unit,
    onRead: (JournalEntry, JournalPageFilter) -> Unit,
    onOptions: (JournalEntry, JournalPageFilter) -> Unit,
    onShare: (JournalEntry) -> Unit,
    onRetry: () -> Unit,
    orphanedDraftIds: List<String> = emptyList(),
    onRecoverDraft: (String) -> Unit = {},
    openSavedReadings: Boolean = false,
    onSavedReadingsOpened: () -> Unit = {},
) {
    val c = rememberTodayColors()
    val p = OrbitaraTheme.colors
    var allEntries by rememberSaveable { mutableStateOf(false) }
    var filter by remember { mutableStateOf(JournalPageFilter()) }
    val showingSavedReadings = allEntries && filter.kind == JournalEntryKind.READINGS
    val matches = remember(entries, filter) { filter.entriesIn(entries) }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(openSavedReadings) {
        if (openSavedReadings) {
            allEntries = true
            filter = JournalPageFilter(kind = JournalEntryKind.READINGS)
            listState.requestScrollToItem(0)
            onSavedReadingsOpened()
        }
    }
    com.orbitara.astrology.ui.main.OnTabReselected(com.orbitara.astrology.ui.main.MainDestination.Journal) { listState.animateScrollToItem(0) }
    Box(Modifier.fillMaxSize().background(p.canvas)) {
        EngravedSky(plate = rememberSkyPlate("journal_top"), placement = SkyPlacement.HeaderEnd, intensity = .16f)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 18.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Journal", style = JournalDisplay.copy(fontSize = 40.sp, lineHeight = 46.sp), color = c.ink, modifier = Modifier.weight(1f))
                IconButton(onClick = onWrite, enabled = !loading && !loadError && !openingComposer) {
                    Icon(OrbitaraIcons.Edit, "Write a journal entry", Modifier.size(21.dp), tint = c.ink)
                }
            }
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ActivityIndicator(color = c.gold, modifier = Modifier.size(24.dp)) }
                loadError -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("Your journal couldn't open", style = JournalDisplay, color = c.ink)
                    Text("Your saved words are still there. Try again after unlocking your device.", style = TodayBody, color = c.inkSecondary)
                    TodayPrimaryPill("Try again", onClick = onRetry)
                }
                else -> LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = com.orbitara.astrology.ui.main.mainDockClearance())) {
                    items(if (showingSavedReadings) emptyList() else orphanedDraftIds, key = { "orphan_$it" }) { id ->
                        TextButton(onClick = { onRecoverDraft(id) }, enabled = !openingComposer,
                            modifier = Modifier.padding(horizontal = 18.dp)) {
                            Text("Recover an unfinished edit")
                        }
                    }
                    if (!showingSavedReadings) item("daily_prompt") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 30.dp)) {
                            Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = TodayCaption, color = c.inkSecondary)
                            Spacer(Modifier.height(18.dp))
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                JournalTheme.entries.forEach { choice ->
                                    Column(Modifier.selectable(theme == choice, role = Role.Tab, onClick = { onTheme(choice) }).heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
                                        Text(choice.label, style = TodayCaption.copy(fontSize = 13.sp), color = if (theme == choice) c.ink else c.inkSecondary)
                                        Spacer(Modifier.height(7.dp))
                                        Box(Modifier.width(24.dp).height(1.dp).background(if (theme == choice) c.gold else Color.Transparent))
                                    }
                                }
                            }
                            Spacer(Modifier.height(24.dp))
                            // The question alone: no line above it explaining the theme.
                            Text(prompt, style = JournalDisplay.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.ink)
                            Spacer(Modifier.height(22.dp))
                            TodayPrimaryPill(
                                text = if (openingComposer) "Opening" else if (hasDraft) "Continue draft" else "Write an entry",
                                onClick = onWrite, enabled = !openingComposer, modifier = Modifier.fillMaxWidth(),
                            )
                            Text("Another question", style = TodayCaption.copy(fontSize = 13.sp), color = c.gold,
                                modifier = Modifier.heightIn(min = 48.dp).clickable(onClick = onAnotherPrompt).wrapContentHeight())
                        }
                    }
                    item("pages_title") {
                        Column(Modifier.padding(horizontal = 24.dp)) {
                            TodayHairline()
                            Row(Modifier.fillMaxWidth().padding(top = 25.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Your pages", style = JournalDisplay.copy(fontSize = 30.sp, lineHeight = 37.sp), color = c.ink, modifier = Modifier.weight(1f))
                                if (entries.isNotEmpty()) Text("${entries.size} ${if (entries.size == 1) "entry" else "entries"}", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
                            }
                        }
                    }
                    if (entries.isEmpty() && !showingSavedReadings) {
                        item("first_page") {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp)) {
                                Text("A thought, a day, something to remember.", style = JournalReading, color = c.inkSecondary)
                                Spacer(Modifier.height(10.dp))
                                Text("Your saved words will appear here.", style = TodayCaption, color = c.inkSecondary)
                            }
                        }
                    } else {
                        item("view_choice") {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 16.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                                listOf("Spotlight", "All entries").forEachIndexed { index, label ->
                                    val active = allEntries == (index == 1)
                                    Column(Modifier.selectable(active, role = Role.Tab, onClick = { allEntries = index == 1 }).heightIn(min = 44.dp), verticalArrangement = Arrangement.Center) {
                                        Text(label, style = TodayCaption.copy(fontSize = 13.sp), color = if (active) c.ink else c.inkSecondary)
                                        Spacer(Modifier.height(7.dp))
                                        Box(Modifier.height(1.dp).width(22.dp).background(if (active) c.gold else Color.Transparent))
                                    }
                                }
                            }
                        }
                        if (allEntries) {
                            item("journal_filter") {
                                JournalFilterBar(filter, onChange = { filter = it })
                            }
                            if (matches.isEmpty()) item("no_journal_results") {
                                val message = if (showingSavedReadings && filter.query.isBlank()) {
                                    "When you save an answer in Ask, it appears here."
                                } else "No entries match your search."
                                Text(message, style = TodayBody, color = c.inkSecondary,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp))
                            }
                            items(matches, key = { "entry_${it.id}" }, contentType = { "entry" }) { entry ->
                                JournalEntryRow(entry, { onRead(entry, filter) }, { onOptions(entry, filter) })
                            }
                        } else item("spotlight") {
                            JournalSpotlightCarousel(entries, { onRead(it, JournalPageFilter()) }, onShare)
                        }
                    }
                    item("page_end") {
                        com.orbitara.astrology.ui.home.today.PageEndMark(Modifier.padding(top = 56.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalFilterBar(filter: JournalPageFilter, onChange: (JournalPageFilter) -> Unit) {
    val c = rememberTodayColors()
    var showTypes by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 6.dp)) {
        OutlinedTextField(
            value = filter.query,
            onValueChange = { onChange(filter.copy(query = it)) },
            label = { Text("Search journal") },
            leadingIcon = { Icon(OrbitaraIcons.Search, null) },
            trailingIcon = if (filter.query.isNotEmpty()) {
                { IconButton(onClick = { onChange(filter.copy(query = "")) }) {
                    Icon(OrbitaraIcons.Close, "Clear journal search")
                } }
            } else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            modifier = Modifier.fillMaxWidth(),
        )
        Box {
            TextButton(onClick = { showTypes = true }) {
                Text("Entry type · ${filter.kind.label}", color = c.inkSecondary)
            }
            DropdownMenu(expanded = showTypes, onDismissRequest = { showTypes = false }) {
                JournalEntryKind.entries.forEach { kind ->
                    DropdownMenuItem(text = { Text(kind.label) }, onClick = {
                        showTypes = false
                        onChange(filter.copy(kind = kind))
                    })
                }
            }
        }
    }
}

@Composable
private fun JournalSpotlightCarousel(entries: List<JournalEntry>, onRead: (JournalEntry) -> Unit, onShare: (JournalEntry) -> Unit) {
    val c = rememberTodayColors()
    val pager = rememberPagerState(pageCount = { entries.size })
    val scope = rememberCoroutineScope()
    val reduceMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val singleCard = LocalDensity.current.fontScale >= 1.4f
    fun move(offset: Int) {
        val next = (pager.currentPage + offset).coerceIn(0, entries.lastIndex)
        scope.launch {
            if (reduceMotion) pager.scrollToPage(next) else pager.animateScrollToPage(next)
        }
    }
    Column {
        HorizontalPager(
            state = pager,
            key = { entries[it].id },
            contentPadding = PaddingValues(start = 24.dp, end = if (singleCard) 24.dp else 36.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val entry = entries[page]
            JournalSpotlightCard(entry, { onRead(entry) }, { onShare(entry) })
        }
        if (entries.size > 1) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { move(-1) }, enabled = pager.currentPage > 0) {
                    Icon(OrbitaraIcons.ChevronLeft, "Previous Spotlight entry")
                }
                Text("${pager.currentPage + 1} of ${entries.size}", style = TodayCaption,
                    color = c.inkSecondary, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = { move(1) }, enabled = pager.currentPage < entries.lastIndex) {
                    Icon(OrbitaraIcons.ChevronRight, "Next Spotlight entry")
                }
            }
        }
    }
}

@Composable
internal fun JournalSpotlightCard(entry: JournalEntry, onRead: () -> Unit, onShare: () -> Unit) {
    val c = rememberTodayColors()
    val p = OrbitaraTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(p.card).border(.8.dp, c.hairline, shape).clickable(onClick = onRead).padding(start = 22.dp, end = 16.dp, top = 22.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.date.format(DateTimeFormatter.ofPattern("d MMMM yyyy")), style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary, modifier = Modifier.weight(1f))
            JournalMoodLabel(entry)
        }
        Spacer(Modifier.height(22.dp))
        Text(entry.content, style = com.orbitara.astrology.theme.ReadingTypography.forText(entry.content, JournalReading.copy(fontSize = 21.sp, lineHeight = 31.sp)), color = c.ink, maxLines = 6, overflow = TextOverflow.Clip)
        Row(Modifier.fillMaxWidth().padding(top = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Read this moment", style = TodayCaption.copy(fontSize = 12.sp), color = c.gold, modifier = Modifier.weight(1f))
            IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) { Icon(OrbitaraIcons.Share, "Make a share card", Modifier.size(17.dp), tint = c.inkSecondary) }
        }
    }
}

@Composable
private fun JournalEntryRow(entry: JournalEntry, onRead: () -> Unit, onOptions: () -> Unit) {
    val c = rememberTodayColors()
    Row(Modifier.fillMaxWidth().clickable(onClick = onRead).padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(43.dp)) {
            Text(entry.date.dayOfMonth.toString().padStart(2, '0'), style = JournalDisplay.copy(fontSize = 30.sp), color = c.inkSecondary)
            Text(entry.date.format(DateTimeFormatter.ofPattern("MMM")), style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(entry.content, style = com.orbitara.astrology.theme.ReadingTypography.forText(entry.content, JournalReading.copy(fontSize = 18.sp, lineHeight = 27.sp)), color = c.ink, maxLines = 3, overflow = TextOverflow.Clip)
            Text(if (entry.isSavedReading) "Saved reading" else entry.mood.label, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary, modifier = Modifier.padding(top = 8.dp))
            TodayHairline(Modifier.padding(top = 18.dp))
        }
        IconButton(onClick = onOptions, modifier = Modifier.size(48.dp)) { Text("More", style = TodayCaption.copy(fontSize = 12.sp), color = c.gold) }
    }
}

@Composable
internal fun JournalMoodLabel(entry: JournalEntry, accent: Color = rememberTodayColors().inkSecondary) {
    Text(if (entry.isSavedReading) "Saved reading" else entry.mood.label, style = TodayCaption.copy(fontSize = 12.sp), color = accent)
}

internal fun journalMoodAccent(mood: CosmicMood, dark: Boolean): Color = if (dark) Color(0xFFC8A96E) else Color(0xFF9A7B38)
