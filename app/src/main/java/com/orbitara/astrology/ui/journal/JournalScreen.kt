package com.orbitara.astrology.ui.journal

import androidx.compose.animation.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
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
    var showNewEntrySheet by remember { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    var entries by remember { mutableStateOf(com.orbitara.astrology.data.JournalManager.getEntries(context)) }
    var newEntryText by remember { mutableStateOf("") }
    var editingEntryId by remember { mutableStateOf<String?>(null) }
    var entryToDelete by remember { mutableStateOf<com.orbitara.astrology.ui.journal.JournalEntry?>(null) }
    var entryActionTarget by remember { mutableStateOf<com.orbitara.astrology.ui.journal.JournalEntry?>(null) }

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Medium.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AppleLargeTitle(
                    title = "Journal",
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { 
                            newEntryText = ""
                            editingEntryId = null
                            showNewEntrySheet = true 
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(LabelPrimary.copy(alpha = 0.1f))
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = "New Entry", tint = LabelPrimary, modifier = Modifier.align(Alignment.Center))
                    }
                }
            }

            // Starter prompts, not an empty state.
            //
            // This was an icon, the heading "Your Cosmic Diary is Empty", and a paragraph
            // instructing the reader to "Record your thoughts, dreams, and astrological
            // synchronicities here." Two problems. It told the user something they already knew —
            // the screen is visibly empty — and then the only thing it offered was a description
            // of the feature, which is the least useful thing to hand someone staring at a blank
            // page. A journal's hard part is never the typing, it is the first sentence.
            //
            // Tapping a prompt opens the composer with that line already in the field, so the
            // first entry starts mid-thought instead of at nothing. That is the Apple Notes model:
            // reduce the cost of starting to a single tap.
            if (entries.isEmpty()) {
                JournalStarterPrompts(
                    onPromptSelected = { prompt ->
                        haptic.play(HapticFeedbackType.Selection)
                        newEntryText = prompt
                        editingEntryId = null
                        showNewEntrySheet = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 100.dp, start = CosmicSpacing.Medium.dp, end = CosmicSpacing.Medium.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(entries) { entry ->
                        JournalCard(
                            entry = entry,
                            onLongClick = {
                                haptic.play(HapticFeedbackType.Medium)
                                entryActionTarget = entry
                            },
                            onAskAboutEntry = {
                                com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = "Journal Entry Reflection: \"${entry.content}\". What planetary transits are influencing these thoughts and how can I navigate this energy?"
                                com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = "Astrology"
                                onNavigateToAsk()
                            }
                        )
                    }
                }
            }
        }

        // New Entry Sheet
        if (showNewEntrySheet) {
            @OptIn(ExperimentalMaterial3Api::class)
            ModalBottomSheet(
                onDismissRequest = { showNewEntrySheet = false },
                containerColor = SystemDarkElevated,
                dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                ) {
                    Text("What's on your mind?", style = MaterialTheme.typography.headlineSmall, color = LabelPrimary, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = newEntryText,
                        onValueChange = { newEntryText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        placeholder = { Text("Start writing — anything counts.", color = LabelTertiary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SystemDarkBackground,
                            unfocusedContainerColor = SystemDarkBackground,
                            focusedBorderColor = AccentBlue,
                            unfocusedBorderColor = SystemDarkSecondary,
                            focusedTextColor = LabelPrimary,
                            unfocusedTextColor = LabelPrimary
                        ),
                        shape = RoundedCornerShape(CosmicRadius.Medium.dp)
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                    Button(
                        onClick = {
                            if (newEntryText.isNotBlank()) {
                                if (editingEntryId != null) {
                                    com.orbitara.astrology.data.JournalManager.deleteEntry(context, editingEntryId!!)
                                    val updatedEntry = JournalEntry(
                                        id = editingEntryId!!, // Keep original ID (which is the creation timestamp)
                                        content = newEntryText,
                                        mood = CosmicMood.REFLECTIVE,
                                        astrologicalContext = "Edited."
                                    )
                                    com.orbitara.astrology.data.JournalManager.saveEntry(context, updatedEntry)
                                } else {
                                    val newEntry = JournalEntry(
                                        content = newEntryText,
                                        mood = CosmicMood.REFLECTIVE,
                                        astrologicalContext = "Your personal cosmic alignment."
                                    )
                                    com.orbitara.astrology.data.JournalManager.saveEntry(context, newEntry)
                                }
                                entries = com.orbitara.astrology.data.JournalManager.getEntries(context)
                                newEntryText = ""
                                editingEntryId = null
                                showNewEntrySheet = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(CosmicRadius.Medium.dp)
                    ) {
                        Text(if (editingEntryId != null) "Save" else "Keep this one", color = SystemBlack, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }

        if (entryToDelete != null) {
            AlertDialog(
                onDismissRequest = { entryToDelete = null },
                containerColor = SystemDarkElevated,
                title = { Text("Delete Entry?", color = LabelPrimary) },
                text = { Text("Are you sure you want to delete this journal entry? This action cannot be undone.", color = LabelSecondary) },
                confirmButton = {
                    TextButton(onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        com.orbitara.astrology.data.JournalManager.deleteEntry(context, entryToDelete!!.id)
                        entries = com.orbitara.astrology.data.JournalManager.getEntries(context)
                        entryToDelete = null
                    }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { entryToDelete = null }) {
                        Text("Cancel", color = AccentBlue)
                    }
                }
            )
        }

        if (entryActionTarget != null) {
            @OptIn(ExperimentalMaterial3Api::class)
            ModalBottomSheet(
                onDismissRequest = { entryActionTarget = null },
                containerColor = SystemDarkElevated,
                dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) },
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp)) {
                    Text(
                        "Entry Options",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        modifier = Modifier.padding(16.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                newEntryText = entryActionTarget!!.content
                                editingEntryId = entryActionTarget!!.id
                                showNewEntrySheet = true
                                entryActionTarget = null
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = AccentBlue)
                        Spacer(Modifier.width(16.dp))
                        Text("Edit Entry", color = LabelPrimary)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                entryToDelete = entryActionTarget
                                entryActionTarget = null
                            }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(16.dp))
                        Text("Delete Entry", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalCard(
    entry: JournalEntry, 
    onLongClick: () -> Unit = {},
    onAskAboutEntry: () -> Unit = {}
) {
    LiquidGlassCard(
        modifier = Modifier.pointerInput(Unit) {
            detectTapGestures(
                onLongPress = { onLongClick() }
            )
        }
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.date.format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a")),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary
                )
                IconButton(
                    onClick = { onLongClick() },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Options",
                        tint = LabelSecondary
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyLarge,
                color = LabelPrimary,
                lineHeight = 22.sp
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Astrological Correlation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                    .background(SystemDarkElevated)
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = LabelSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Cosmic Context",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = entry.astrologicalContext,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Ask Cosmic Guide About This Entry Button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .cosmicPressable { onAskAboutEntry() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Ask Cosmic Guide About This Entry",
                        style = MaterialTheme.typography.labelMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = LabelPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

/**
 * The first-run journal surface: six openings, each one tap from a written entry.
 *
 * ## Why prompts rather than an empty state
 *
 * The screen this replaces said "Your Cosmic Diary is Empty" over a paragraph explaining what a
 * journal is for. Both halves were wasted: the reader can see it is empty, and they know what a
 * journal is. What stops a first entry is not motivation or comprehension, it is the blank page —
 * so the useful thing to put on this screen is a sentence they can react to.
 *
 * ## Why these six
 *
 * Each is answerable in one sitting and none of them requires believing anything. "What did today
 * actually cost you?" is a real question for a sceptic and a believer alike, and that matters
 * because the journal is the one part of the app where the user supplies the content — a prompt
 * that presupposes astrology works would exclude half the audience from their own diary.
 *
 * Two of them ("Did today's reading land?", "What are you ready to release?") do connect to the
 * rest of the product, which is the point of having it here rather than in a notes app. The
 * remaining four stand alone. Deliberately no prompt asks the reader to record a prediction coming
 * true — that would be building a confirmation-bias engine and calling it journalling.
 *
 * The order runs from easiest to most reflective. A reader scanning left to right meets the low
 * commitment ones first, which is the opposite of how the paragraph this replaced worked.
 */
@Composable
private fun JournalStarterPrompts(
    onPromptSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val prompts = remember {
        listOf(
            "Today, in one honest sentence:",
            "What surprised me today was",
            "What did today actually cost me?",
            "Did today's reading land? Where it did, and where it didn't:",
            "Something I keep circling back to:",
            "What I'm ready to put down:",
        )
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .padding(bottom = 120.dp),
    ) {
        Text(
            text = "Start anywhere",
            style = MaterialTheme.typography.titleMedium,
            color = LabelPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tap a line to begin an entry with it. Nothing here leaves your phone " +
                "unless you sign in and turn on backup.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            lineHeight = 19.sp,
        )
        Spacer(modifier = Modifier.height(20.dp))

        prompts.forEachIndexed { index, prompt ->
            // Staggered entrance: each line arrives 60 ms after the one above it, so the list
            // resolves as a sequence rather than appearing all at once. Short enough that a fast
            // reader never waits for it.
            var visible by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(index * 60L)
                visible = true
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = visible,
                enter = androidx.compose.animation.fadeIn(
                    androidx.compose.animation.core.tween(CosmicMotion.Standard)
                ) + androidx.compose.animation.slideInVertically(
                    androidx.compose.animation.core.tween(CosmicMotion.Standard)
                ) { it / 4 },
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                            .background(SystemDarkGrouped)
                            .pressable { onPromptSelected(prompt) }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = prompt,
                            style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp),
                            color = LabelPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = LabelSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}
