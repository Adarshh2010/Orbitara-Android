package com.orbitara.astrology.ui.journal

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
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
    RADIANT("Radiant", SuccessGreen),
    CALM("Calm", AccentBlue),
    ANXIOUS("Anxious", WarningYellow),
    LOW("Low", ErrorRed),
    REFLECTIVE("Reflective", LabelTertiary)
}

/**
 * One prompt a day, about real life rather than feelings in the abstract. Each is something a
 * reader can write two honest lines about and then ask the astrologer about, which is the point:
 * a journal entry is the most personal question anyone brings to Ask.
 */
private val DAILY_PROMPTS = listOf(
    "What are you waiting on right now? The job, the reply, the result.",
    "Who was on your mind today, and why them?",
    "What decision are you putting off?",
    "What did money feel like today?",
    "Did anything today feel like a sign? A coincidence, a dream, a hunch.",
    "What went better than you expected today?",
    "What would you do this month if you knew it works out?",
    "What conversation is still replaying in your head?",
    "What are you hoping happens before the year ends?",
    "What drained you today, and what gave it back?",
    "If today had a headline, what would it be?",
    "What's one thing you want to remember about this week?",
)

/** Today's prompt, the same all day. */
internal fun journalPromptFor(date: java.time.LocalDate = java.time.LocalDate.now()): String =
    DAILY_PROMPTS[Math.floorMod(date.toEpochDay(), DAILY_PROMPTS.size.toLong()).toInt()]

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
                    if (entries.isNotEmpty()) {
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
                    JournalEmptySanctuary(
                        onStartWriting = openComposer,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 100.dp, start = 24.dp, end = 24.dp, top = 8.dp),
                    ) {
                        item(key = "daily_writing", contentType = "writing_invitation") {
                            Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 28.dp)) {
                                Text("Write about your day", style = MaterialTheme.typography.serifHeadline, color = c.ink)
                                Spacer(Modifier.height(8.dp))
                                Text(journalPromptFor(), style = TodayBody, color = c.inkSecondary)
                                Spacer(Modifier.height(16.dp))
                                TodayPrimaryPill(text = "Write a little", onClick = openComposer)
                            }
                        }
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

        // New / edit entry sheet
        if (showNewEntrySheet) {
            @OptIn(ExperimentalMaterial3Api::class)
            ModalBottomSheet(
                onDismissRequest = { if (!saving) showNewEntrySheet = false },
                containerColor = palette.card,
                dragHandle = { BottomSheetDefaults.DragHandle(color = c.hairline) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = if (editingEntryId != null) "Edit entry" else "Write about your day",
                        style = TextStyle(
                            fontFamily = OrbitaraSerifFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 28.sp,
                            lineHeight = 34.sp,
                        ),
                        color = c.ink,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = newEntryText,
                        enabled = !saving,
                        onValueChange = { newEntryText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 150.dp, max = 320.dp),
                        placeholder = { Text(if (editingEntryId == null) journalPromptFor() else "A moment, a feeling, something you want to remember…", style = TodayBody, color = c.inkMuted) },
                        textStyle = TodayBody,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = palette.canvas,
                            unfocusedContainerColor = palette.canvas,
                            focusedBorderColor = c.gold,
                            unfocusedBorderColor = c.hairline,
                            cursorColor = c.gold,
                            focusedTextColor = c.ink,
                            unfocusedTextColor = c.ink
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    if (saveError != null) {
                        Text(saveError.orEmpty(), style = TodayCaption, color = c.inkSecondary)
                        Spacer(Modifier.height(12.dp))
                    }
                    TodayPrimaryPill(
                        text = if (saving) "Saving…" else if (editingEntryId != null) "Save changes" else "Save entry",
                        onClick = {
                            if (newEntryText.isNotBlank() && !saving) {
                                saving = true
                                saveError = null
                                val original = entries.firstOrNull { it.id == editingEntryId }
                                val entry = JournalEntry(
                                    id = original?.id ?: java.util.UUID.randomUUID().toString(),
                                    date = original?.date ?: LocalDateTime.now(),
                                    content = newEntryText.trim(),
                                    mood = original?.mood ?: CosmicMood.REFLECTIVE,
                                    astrologicalContext = original?.astrologicalContext.orEmpty(),
                                )
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) { JournalManager.saveEntry(context, entry) }
                                        haptic.play(HapticFeedbackType.Success)
                                        if (original == null) com.orbitara.astrology.data.AnalyticsManager.logJournalEntry(entry.mood.name)
                                        newEntryText = ""
                                        editingEntryId = null
                                        showNewEntrySheet = false
                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                        throw cancelled
                                    } catch (_: Exception) {
                                        saveError = "Couldn't save your entry. Your words are still here. Please try again."
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !saving && newEntryText.isNotBlank(),
                    )
                    Spacer(modifier = Modifier.height(24.dp))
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
                modifier = Modifier.weight(1f)
            )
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
            Text(entry.astrologicalContext, style = TodayCaption, color = c.inkSecondary)
            Spacer(Modifier.height(12.dp))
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

/**
 * Empty journal: one plain line, one reason to start, one action.
 */
@Composable
private fun JournalEmptySanctuary(
    onStartWriting: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .padding(bottom = 90.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        ) {
            Text(
                text = "Write about your day",
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    textAlign = TextAlign.Center,
                ),
                color = c.ink,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "What stayed with you today?",
                style = TodayBody.copy(
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center,
                ),
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "A good moment. A hard one. A thought worth keeping.",
                style = TodayCaption.copy(textAlign = TextAlign.Center),
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(28.dp))

            TodayPrimaryPill(
                text = "Write a little",
                onClick = onStartWriting,
            )
        }
    }
}
