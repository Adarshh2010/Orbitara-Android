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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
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
    var entries by remember { mutableStateOf(com.orbitara.astrology.data.JournalManager.getEntries(context)) }
    // Newest first. An edit is stored as delete-then-save, which moves it to the top of the
    // stored list; sorting by the entry's own date keeps it where the user left it.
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
            entries = com.orbitara.astrology.data.JournalManager.getEntries(context)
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
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "New entry",
                                    tint = c.ink,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                if (entries.isEmpty()) {
                    JournalEmptySanctuary(
                        onStartWriting = openComposer,
                        modifier = Modifier.fillMaxSize(),
                    )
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
                                        "Here is something I wrote in my journal: \"${entry.content}\". Help me reflect on it."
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
                onDismissRequest = { showNewEntrySheet = false },
                containerColor = palette.card,
                dragHandle = { BottomSheetDefaults.DragHandle(color = c.hairline) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = if (editingEntryId != null) "Edit entry" else "What is on your mind?",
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
                        onValueChange = { newEntryText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 150.dp, max = 320.dp),
                        placeholder = { Text("Start writing. Anything counts.", style = TodayBody, color = c.inkMuted) },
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
                    TodayPrimaryPill(
                        text = if (editingEntryId != null) "Save changes" else "Save entry",
                        onClick = {
                            if (newEntryText.isNotBlank()) {
                                val idToEdit = editingEntryId
                                if (idToEdit != null) {
                                    // Keep the original date so an edit does not look like a new entry.
                                    val original = entries.firstOrNull { it.id == idToEdit }
                                    com.orbitara.astrology.data.JournalManager.deleteEntry(context, idToEdit)
                                    val updatedEntry = JournalEntry(
                                        id = idToEdit,
                                        date = original?.date ?: java.time.LocalDateTime.now(),
                                        content = newEntryText.trim(),
                                        mood = original?.mood ?: CosmicMood.REFLECTIVE,
                                        astrologicalContext = original?.astrologicalContext ?: ""
                                    )
                                    com.orbitara.astrology.data.JournalManager.saveEntry(context, updatedEntry)
                                } else {
                                    val newEntry = JournalEntry(
                                        content = newEntryText.trim(),
                                        mood = CosmicMood.REFLECTIVE,
                                        astrologicalContext = ""
                                    )
                                    com.orbitara.astrology.data.JournalManager.saveEntry(context, newEntry)
                                }
                                haptic.play(HapticFeedbackType.Success)
                                entries = com.orbitara.astrology.data.JournalManager.getEntries(context)
                                newEntryText = ""
                                editingEntryId = null
                                showNewEntrySheet = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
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
                    com.orbitara.astrology.data.JournalManager.deleteEntry(context, targetToDelete.id)
                    entries = com.orbitara.astrology.data.JournalManager.getEntries(context)
                    entryToDelete = null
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
                        icon = Icons.Rounded.Edit,
                        onClick = {
                            newEntryText = actionTarget.content
                            editingEntryId = actionTarget.id
                            showNewEntrySheet = true
                            entryActionTarget = null
                        }
                    ),
                    IosActionItem(
                        title = "Delete",
                        icon = Icons.Rounded.Delete,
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
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Entry options",
                    tint = c.inkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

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
    val moonSky = remember { runCatching { com.orbitara.astrology.data.LocalMoon.at(0.0, 0.0) }.getOrNull() }
    val moonPrompt = remember(moonSky) {
        if (moonSky != null) {
            val phase = moonSky.phaseName
            val question = when {
                moonSky.illuminatedPercent >= 94 -> "what are you ready to finish or let go of?"
                moonSky.illuminatedPercent <= 6 -> "what intention are you setting for this month?"
                moonSky.isWaxing -> "what are you ready to build, begin, or say yes to?"
                else -> "what are you clearing out, resting from, or reviewing?"
            }
            "$phase: $question"
        } else {
            "Write a few lines about your day, what went well, or what is on your mind."
        }
    }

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
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Nothing written yet",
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
                text = moonPrompt,
                style = TodayBody.copy(
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    textAlign = TextAlign.Center,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                ),
                color = c.gold,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "A sentence is enough to anchor your thoughts.",
                style = TodayCaption.copy(textAlign = TextAlign.Center),
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(28.dp))

            TodayPrimaryPill(
                text = "Start writing",
                onClick = onStartWriting,
            )
        }
    }
}
