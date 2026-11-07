package com.orbitara.astrology.ui.journal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.data.JournalManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

// Existing entry fields and mood names remain compatible with local and cloud journals.
data class JournalEntry(
    val id: String = java.util.UUID.randomUUID().toString(),
    val date: LocalDateTime = LocalDateTime.now(),
    val content: String,
    val mood: CosmicMood,
    val astrologicalContext: String,
)

enum class CosmicMood(val label: String, val color: Color) {
    RADIANT("Happy", SuccessGreen),
    CALM("Calm", AccentBlue),
    ANXIOUS("Stressed", WarningYellow),
    LOW("Sad", ErrorRed),
    REFLECTIVE("Mixed", LabelTertiary),
}

private data class ComposerSession(val original: JournalEntry?, val draft: JournalManager.Draft?, val prompt: String)

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAsk: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val revision by JournalManager.revision.collectAsState()
    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var hasDraft by remember { mutableStateOf(false) }
    var openingComposer by remember { mutableStateOf(false) }
    var composer by remember { mutableStateOf<ComposerSession?>(null) }
    var readerId by rememberSaveable { mutableStateOf<String?>(null) }
    var justSaved by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<JournalEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<JournalEntry?>(null) }
    var shareTarget by remember { mutableStateOf<JournalEntry?>(null) }
    var theme by rememberSaveable { mutableStateOf(JournalTheme.YOUR_DAY) }
    var promptOffset by rememberSaveable { mutableIntStateOf(0) }
    val today = LocalDate.now()
    val prompt = JournalPrompts.forTheme(theme, today, promptOffset)
    val sorted = remember(entries) { entries.sortedByDescending { it.date } }

    LaunchedEffect(revision, reloadKey) {
        try {
            val loaded = withContext(Dispatchers.IO) { JournalManager.getEntries(context) }
            entries = loaded
            loadError = false
            // A damaged draft must not hide otherwise readable saved entries.
            hasDraft = withContext(Dispatchers.IO) {
                runCatching { JournalManager.getDraft(context)?.content?.isNotBlank() == true }.getOrDefault(false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadError = true
        } finally {
            loading = false
        }
    }

    fun openComposer(original: JournalEntry? = null) {
        if (openingComposer) return
        openingComposer = true
        haptic.play(HapticFeedbackType.Selection)
        scope.launch {
            try {
                val draft = withContext(Dispatchers.IO) { JournalManager.getDraft(context, original?.id) }
                readerId = null
                composer = ComposerSession(original, draft, original?.astrologicalContext ?: prompt)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                OrbitaraToastController.showWarning("Couldn't open your draft", "Your saved words are still there. Please try again.")
            } finally {
                openingComposer = false
            }
        }
    }

    fun askAbout(entry: JournalEntry) {
        readerId = null
        com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value =
            if (entry.id.startsWith("ask:")) {
                "I saved this reading: \"${entry.content}\". Help me reflect on it without treating the reading as verified facts."
            } else "Here is something I wrote in my journal: \"${entry.content}\". Help me reflect on it."
        com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = "Astrology"
        onNavigateToAsk()
    }

    Box(modifier.fillMaxSize()) {
        JournalHomeContent(
            entries = sorted,
            today = today,
            theme = theme,
            prompt = prompt,
            hasDraft = hasDraft,
            loading = loading,
            loadError = loadError,
            openingComposer = openingComposer,
            onTheme = { theme = it; promptOffset = 0 },
            onAnotherPrompt = { promptOffset++ },
            onWrite = { openComposer() },
            onRead = { readerId = it.id; justSaved = false },
            onOptions = { actionTarget = it },
            onShare = { shareTarget = it },
            onRetry = { loading = true; reloadKey++ },
        )
    }

    val session = composer
    com.orbitara.astrology.ui.main.HideTabBarWhile("journal", session != null || (readerId != null && !loading))
    if (session != null) {
        JournalComposer(
            original = session.original,
            draft = session.draft,
            initialPrompt = session.prompt,
            onClose = {
                composer = null
                reloadKey++
            },
            onSave = { content, mood, question ->
                val entry = JournalEntry(
                    id = session.original?.id ?: java.util.UUID.randomUUID().toString(),
                    date = session.original?.date ?: LocalDateTime.now(),
                    content = content.trim(),
                    mood = mood,
                    astrologicalContext = question,
                )
                withContext(Dispatchers.IO) { JournalManager.saveWrittenEntry(context, entry, session.original?.id) }
                entries = (entries.filterNot { it.id == entry.id } + entry).sortedByDescending { it.date }
                if (session.original == null) com.orbitara.astrology.data.AnalyticsManager.logJournalEntry(mood.name)
                haptic.play(HapticFeedbackType.Success)
                composer = null
                justSaved = true
                readerId = entry.id
            },
        )
    }

    val currentReaderId = readerId
    if (currentReaderId != null && sorted.isNotEmpty() && !loading) {
        key(currentReaderId) {
            JournalSpotlightReader(
                entries = sorted,
                initialId = currentReaderId,
                justSaved = justSaved,
                onClose = { readerId = null; justSaved = false },
                onEdit = { openComposer(it) },
                onDelete = { readerId = null; deleteTarget = it },
                onAsk = { askAbout(it) },
            )
        }
    }

    actionTarget?.let { entry ->
        IosActionSheet(
            title = "Your page",
            actions = listOf(
                IosActionItem("Read in Spotlight", icon = OrbitaraIcons.Book) { actionTarget = null; readerId = entry.id; justSaved = false },
                IosActionItem("Make a share card", icon = OrbitaraIcons.Share) { actionTarget = null; shareTarget = entry },
                IosActionItem("Edit", icon = OrbitaraIcons.Edit) { actionTarget = null; openComposer(entry) },
                IosActionItem("Delete", icon = OrbitaraIcons.Trash, isDestructive = true) { actionTarget = null; deleteTarget = entry },
            ),
            onDismissRequest = { actionTarget = null },
        )
    }

    deleteTarget?.let { entry ->
        IosAlertDialog(
            title = "Delete this entry?",
            message = "This cannot be undone.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { JournalManager.deleteEntry(context, entry.id) }
                        entries = entries.filterNot { it.id == entry.id }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        OrbitaraToastController.showWarning("Couldn't delete the entry", "Please try again.")
                    }
                }
            },
            onDismissRequest = { deleteTarget = null },
        )
    }
    shareTarget?.let { entry -> JournalShareSheet(entry, onDismiss = { shareTarget = null }) }
}
