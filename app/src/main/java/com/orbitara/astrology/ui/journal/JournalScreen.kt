package com.orbitara.astrology.ui.journal

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.home.today.TodayCard
import com.orbitara.astrology.ui.home.today.EngravedMoonDisc
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import androidx.compose.ui.text.TextStyle
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.orbitara.astrology.data.JournalManager
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class JournalEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val date: LocalDateTime = LocalDateTime.now(),
    val content: String,
    val mood: CosmicMood,
    val astrologicalContext: String
)

enum class CosmicMood(val label: String, val color: androidx.compose.ui.graphics.Color) {
    RADIANT("Happy", SuccessGreen),
    CALM("Calm", AccentBlue),
    ANXIOUS("Stressed", WarningYellow),
    LOW("Sad", ErrorRed),
    REFLECTIVE("Mixed", LabelTertiary)
}

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAsk: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    var showNewEntrySheet by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val revision by JournalManager.revision.collectAsState()
    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    LaunchedEffect(revision, reloadKey) {
        try {
            entries = withContext(Dispatchers.IO) { JournalManager.getEntries(context) }
            loadError = false
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadError = true
        } finally {
            loading = false
        }
    }
    // Keep edits in their original place in the journal, using the entry’s own date.
    val sortedEntries = remember(entries) { entries.sortedByDescending { it.date } }
    var newEntryText by remember { mutableStateOf("") }
    var newEntryMood by remember { mutableStateOf(CosmicMood.REFLECTIVE) }
    // Today's question, with "Another question" stepping through the rest of the set.
    val today = remember { java.time.LocalDate.now() }
    var promptOffset by remember { mutableIntStateOf(0) }
    // A starter tapped on the empty page becomes the sheet's prompt until "Another question".
    var chosenPrompt by remember { mutableStateOf<String?>(null) }
    val todaysPrompt = chosenPrompt ?: JournalPrompts.forDate(today, promptOffset)
    val wroteToday = remember(entries) { entries.any { it.date.toLocalDate() == today } }
    val writtenDays = remember(entries) { entries.map { it.date.toLocalDate() }.toSet() }
    // Phase only: it is the same everywhere on Earth, so no location is needed or implied.
    val moon by produceState<com.orbitara.astrology.data.LocalMoonSky?>(null) {
        value = withContext(Dispatchers.Default) {
            runCatching { com.orbitara.astrology.data.LocalMoon.at(0.0, 0.0) }.getOrNull()
        }
    }
    var editingEntryId by remember { mutableStateOf<String?>(null) }
    var entryToDelete by remember { mutableStateOf<com.orbitara.astrology.ui.journal.JournalEntry?>(null) }
    var entryActionTarget by remember { mutableStateOf<com.orbitara.astrology.ui.journal.JournalEntry?>(null) }

    // Pull to refresh re-reads storage (for example after a cloud restore). It used to show
    // a spinner for a fixed second and reload nothing.
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            reloadKey += 1
            kotlinx.coroutines.delay(300)
            isRefreshing = false
        }
    }

    // A new entry keeps an unsaved draft; switching from an edit to a new entry clears it.
    val openComposer: () -> Unit = {
        haptic.play(HapticFeedbackType.Selection)
        if (editingEntryId != null) {
            newEntryText = ""
            editingEntryId = null
            newEntryMood = CosmicMood.REFLECTIVE
        }
        saveError = null
        showNewEntrySheet = true
    }

    val isDarkJournal = palette.isDark
    Box(modifier = modifier.fillMaxSize().background(if (!isDarkJournal) palette.canvas else Color.Transparent)) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.PEGASUS,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.HeaderEnd,
            intensity = 0.6f,
        )
        com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier.fillMaxSize().statusBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        TodayEyebrow(text = "Wellness")
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Journal",
                            style = TextStyle(
                                fontFamily = OrbitaraSerifFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 38.sp,
                                lineHeight = 44.sp,
                            ),
                            color = c.ink,
                        )
                    }
                    run {
                        IconButton(onClick = openComposer) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .border(0.8.dp, c.hairline, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = OrbitaraIcons.Plus,
                                    contentDescription = "New entry",
                                    tint = c.ink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (loading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = c.gold, modifier = Modifier.size(24.dp))
                    }
                } else if (loadError) {
                    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Your journal couldn't open", style = MaterialTheme.typography.serifHeadline, color = c.ink)
                        Spacer(Modifier.height(12.dp))
                        Text("Your saved words haven't been removed. Try again after unlocking your device.", style = TodayBody, color = c.inkSecondary)
                        Spacer(Modifier.height(20.dp))
                        TodayPrimaryPill(text = "Try again", onClick = { loading = true; reloadKey += 1 })
                    }
                } else if (entries.isEmpty()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp)
                            .padding(top = 12.dp, bottom = 110.dp),
                    ) {
                        JournalStarters(onPick = { prompt ->
                            chosenPrompt = prompt
                            openComposer()
                        })
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 100.dp, start = 24.dp, end = 24.dp, top = 8.dp),
                    ) {
                        items(
                            items = sortedEntries,
                            key = { it.id },
                            contentType = { "journal_entry" }
                        ) { entry ->
                            JournalCard(
                                entry = entry,
                                onLongClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    entryActionTarget = entry
                                },
                                onAskAboutEntry = {
                                    com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value =
                                        if (entry.id.startsWith("ask:")) {
                                            "I saved this reading: \"${entry.content}\". Help me reflect on it without treating the reading as verified facts."
                                        } else "Here is something I wrote in my journal: \"${entry.content}\". Help me reflect on it."
                                    com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = "Astrology"
                                    onNavigateToAsk()
                                }
                            )
                        }
                        item(key = "journal_end_rule", contentType = "rule") {
                            TodayHairline()
                        }
                    }
                }
            }
        }

        // New / edit entry: a full page to write on. Cancel and Save sit at the top, the
        // question above the words, and the page is all writing space below it.
        if (showNewEntrySheet) {
            val canSave = !saving && newEntryText.isNotBlank()
            val saveEntry: () -> Unit = save@{
                if (!canSave) return@save
                saving = true
                saveError = null
                val original = entries.firstOrNull { it.id == editingEntryId }
                val entry = JournalEntry(
                    id = original?.id ?: java.util.UUID.randomUUID().toString(),
                    date = original?.date ?: LocalDateTime.now(),
                    content = newEntryText.trim(),
                    mood = newEntryMood,
                    // An entry written in answer to a question keeps that question.
                    astrologicalContext = original?.astrologicalContext ?: todaysPrompt,
                )
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { JournalManager.saveEntry(context, entry) }
                        haptic.play(HapticFeedbackType.Success)
                        if (original == null) com.orbitara.astrology.data.AnalyticsManager.logJournalEntry(entry.mood.name)
                        newEntryText = ""
                        editingEntryId = null
                        newEntryMood = CosmicMood.REFLECTIVE
                        showNewEntrySheet = false
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        saveError = "Couldn't save. Your words are still here. Try again."
                    } finally {
                        saving = false
                    }
                }
            }
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { if (!saving) showNewEntrySheet = false },
                properties = androidx.compose.ui.window.DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                ),
            ) {
                val focus = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.canvas)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    // ── Top bar: Cancel · date · Save ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Cancel",
                            style = TodayBody.copy(fontSize = 16.sp),
                            color = c.inkSecondary,
                            modifier = Modifier
                                .pressable(enabled = !saving, onClick = { showNewEntrySheet = false })
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            TodayEyebrow(
                                text = if (editingEntryId != null) "Your entry"
                                else today.format(DateTimeFormatter.ofPattern("EEE d MMMM")),
                                color = c.inkMuted,
                            )
                        }
                        Text(
                            text = if (saving) "Saving" else "Save",
                            style = TodayBody.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                            color = if (canSave) c.gold else c.inkMuted.copy(alpha = 0.5f),
                            modifier = Modifier
                                .pressable(enabled = canSave, onClick = saveEntry)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                        )
                    }
                    TodayHairline()
                    if (saveError != null) {
                        Text(
                            saveError.orEmpty(),
                            style = TodayCaption,
                            color = c.inkSecondary,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 24.dp),
                    ) {
                        Spacer(Modifier.height(22.dp))
                        Text(
                            text = when {
                                editingEntryId != null -> entries.firstOrNull { it.id == editingEntryId }
                                    ?.astrologicalContext?.takeIf { it.isNotBlank() } ?: "Your entry"
                                else -> todaysPrompt
                            },
                            style = TextStyle(
                                fontFamily = OrbitaraSerifFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 30.sp,
                                lineHeight = 36.sp,
                            ),
                            color = c.ink,
                            modifier = if (editingEntryId == null) {
                                Modifier.pressable(onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    chosenPrompt = null
                                    promptOffset += 1
                                })
                            } else Modifier,
                        )
                        Spacer(Modifier.height(20.dp))
                        TodayEyebrow("Today's mood", color = c.inkMuted)
                        Spacer(Modifier.height(10.dp))
                        MoodWords(
                            selected = newEntryMood,
                            enabled = !saving,
                            onSelect = {
                                haptic.play(HapticFeedbackType.Selection)
                                newEntryMood = it
                            },
                        )
                        Spacer(Modifier.height(18.dp))
                        TodayHairline()
                        androidx.compose.foundation.text.BasicTextField(
                            value = newEntryText,
                            enabled = !saving,
                            onValueChange = { newEntryText = it },
                            textStyle = TextStyle(
                                fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily,
                                fontSize = 19.sp,
                                lineHeight = 31.sp,
                                color = c.ink,
                            ),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(c.gold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(top = 18.dp)
                                .focusRequester(focus),
                            decorationBox = { inner ->
                                Box(Modifier.fillMaxSize()) {
                                    if (newEntryText.isEmpty()) {
                                        Text(
                                            "Start writing",
                                            style = TextStyle(
                                                fontFamily = com.orbitara.astrology.theme.OrbitaraNoteFamily,
                                                fontSize = 19.sp,
                                                lineHeight = 31.sp,
                                            ),
                                            color = c.inkMuted,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                    }
                }
            }
        }

        val targetToDelete = entryToDelete
        if (targetToDelete != null) {
            IosAlertDialog(
                title = "Delete this entry?",
                message = "This cannot be undone.",
                confirmText = "Delete",
                isDestructive = true,
                onConfirm = {
                    haptic.play(HapticFeedbackType.Medium)
                    entryToDelete = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { JournalManager.deleteEntry(context, targetToDelete.id) }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            android.widget.Toast.makeText(context, "Couldn't delete the entry. Please try again.", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onDismissRequest = { entryToDelete = null }
            )
        }

        val actionTarget = entryActionTarget
        if (actionTarget != null) {
            IosActionSheet(
                title = "Entry",
                actions = listOf(
                    IosActionItem(
                        title = "Edit",
                        icon = OrbitaraIcons.Edit,
                        onClick = {
                            saveError = null
                            newEntryText = actionTarget.content
                            newEntryMood = actionTarget.mood
                            editingEntryId = actionTarget.id
                            showNewEntrySheet = true
                            entryActionTarget = null
                        }
                    ),
                    IosActionItem(
                        title = "Delete",
                        icon = OrbitaraIcons.Trash,
                        isDestructive = true,
                        onClick = {
                            entryToDelete = actionTarget
                            entryActionTarget = null
                        }
                    )
                ),
                onDismissRequest = { entryActionTarget = null }
            )
        }
    }
}

/**
 * One entry: a hairline above, the date, the words, and a quiet link to talk it through.
 * No card around it: a page of entries reads like a notebook, not a feed of tiles.
 */
@Composable
private fun JournalCard(
    entry: JournalEntry,
    onLongClick: () -> Unit = {},
    onAskAboutEntry: () -> Unit = {}
) {
    val c = rememberTodayColors()
    val dateFormatter = remember { DateTimeFormatter.ofPattern("EEE d MMM yyyy · h:mm a") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { onLongClick() }
                )
            }
    ) {
        TodayHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = entry.date.format(dateFormatter),
                style = TodayCaption,
                color = c.inkMuted,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!entry.id.startsWith("ask:")) {
                Text("  ·  ", style = TodayCaption, color = c.inkMuted)
                TodayEyebrow(entry.mood.label, color = c.gold.copy(alpha = 0.85f))
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = { onLongClick() },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = OrbitaraIcons.More,
                    contentDescription = "Entry options",
                    tint = c.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        if (entry.astrologicalContext.isNotBlank()) {
            Text(entry.astrologicalContext, style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 25.sp), color = c.inkSecondary)
            Spacer(Modifier.height(10.dp))
        }
        Text(
            text = entry.content,
            style = TodayBody,
            color = c.ink,
        )

        Text(
            text = "Talk it through",
            style = TodayCaption.copy(fontWeight = FontWeight.Medium),
            color = c.gold,
            modifier = Modifier
                .padding(top = 8.dp, bottom = 16.dp)
                .pressable(onClick = onAskAboutEntry)
                .padding(vertical = 6.dp)
        )
    }
}

@Composable
private fun JournalTonightCard(
    today: java.time.LocalDate,
    moon: com.orbitara.astrology.data.LocalMoonSky?,
    prompt: String,
    wroteToday: Boolean,
    writtenDays: Set<java.time.LocalDate>,
    onWrite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    TodayCard(modifier = modifier, ambientGlow = true, contentPadding = PaddingValues(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TodayEyebrow(today.format(DateTimeFormatter.ofPattern("EEE d MMM")))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = moon?.let { "${it.phaseName} · ${it.illuminatedPercent}% lit" } ?: " ",
                    style = TodayCaption,
                    color = c.inkMuted,
                )
            }
            if (moon != null) {
                EngravedMoonDisc(
                    illuminatedFraction = moon.illuminatedFraction.toFloat(),
                    isWaxing = moon.isWaxing,
                    size = 52.dp,
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = if (wroteToday) "Anything else from today?" else prompt,
            style = TextStyle(
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Light,
                fontSize = 30.sp,
                lineHeight = 36.sp,
            ),
            color = c.ink,
        )
        if (wroteToday) {
            Spacer(Modifier.height(8.dp))
            Text(prompt, style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 25.sp), color = c.inkSecondary)
        }
        Spacer(Modifier.height(24.dp))
        WeekOfStars(today = today, writtenDays = writtenDays)
        Spacer(Modifier.height(24.dp))
        TodayPrimaryPill(
            text = if (wroteToday) "Add to today" else "Write about your day",
            onClick = onWrite,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The last seven days, oldest first: a lit four-point star where something was written. */
@Composable
private fun WeekOfStars(today: java.time.LocalDate, writtenDays: Set<java.time.LocalDate>) {
    val c = rememberTodayColors()
    val days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val written = days.count { it in writtenDays }
    Column(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = "Written on $written of the last 7 days"
        }
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { day ->
                val lit = day in writtenDays
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(16.dp)) {
                        val r = size.minDimension / 2f
                        if (lit) {
                            val inner = r * 0.28f
                            val path = Path().apply {
                                moveTo(center.x, center.y - r)
                                lineTo(center.x + inner, center.y - inner)
                                lineTo(center.x + r, center.y)
                                lineTo(center.x + inner, center.y + inner)
                                lineTo(center.x, center.y + r)
                                lineTo(center.x - inner, center.y + inner)
                                lineTo(center.x - r, center.y)
                                lineTo(center.x - inner, center.y - inner)
                                close()
                            }
                            drawCircle(c.gold.copy(alpha = 0.18f), radius = r, center = center)
                            drawPath(path, c.gold)
                        } else {
                            drawCircle(
                                c.inkMuted.copy(alpha = 0.6f),
                                radius = r * 0.22f,
                                center = center,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()),
                        style = TodayCaption.copy(fontSize = 11.sp),
                        color = if (day == today) c.ink else c.inkMuted,
                    )
                }
            }
        }
    }
}

/** Five moods as words, not coloured chips: the chosen one in ink over a short gold rule. */
@Composable
private fun MoodWords(
    selected: CosmicMood,
    enabled: Boolean,
    onSelect: (CosmicMood) -> Unit,
) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        CosmicMood.entries.forEach { mood ->
            val isSelected = mood == selected
            val rule by animateFloatAsState(if (isSelected) 1f else 0f, tween(220), label = "mood_rule")
            Column(
                modifier = Modifier
                    .pressable(enabled = enabled, onClick = { onSelect(mood) })
                    .semantics { this.selected = isSelected }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = mood.label,
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Light,
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                    ),
                    color = if (isSelected) c.ink else c.inkMuted,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .height(1.dp)
                        .width(24.dp * rule)
                        .background(c.gold)
                )
            }
        }
    }
}

/** The empty page: a few plain ways to begin, each opening the sheet with that line. */
@Composable
private fun JournalStarters(onPick: (String) -> Unit) {
    val c = rememberTodayColors()
    val starters = listOf(
        "Write about your day",
        "Who made you smile today?",
        "How are you feeling right now?",
        "One good thing that happened",
    )
    Column(Modifier.fillMaxWidth()) {
        TodayEyebrow("Start with", color = c.inkMuted)
        Spacer(Modifier.height(6.dp))
        starters.forEachIndexed { index, line ->
            Text(
                text = line,
                style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = c.ink,
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(haptic = HapticFeedbackType.Selection, scaleTo = 0.99f) { onPick(line) }
                    .padding(vertical = 16.dp),
            )
            if (index < starters.lastIndex) TodayHairline()
        }
    }
}
