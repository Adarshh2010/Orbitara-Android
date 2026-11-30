package com.orbitara.astrology.ui.journal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.data.AskDraftHandoff
import com.orbitara.astrology.data.JournalManager
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.journalReflectionDraft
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
) {
    val isSavedReading: Boolean get() = id.startsWith("ask:")
}

enum class CosmicMood(val label: String, val color: Color) {
    RADIANT("Happy", SuccessGreen),
    CALM("Calm", AccentBlue),
    ANXIOUS("Stressed", WarningYellow),
    LOW("Sad", ErrorRed),
    REFLECTIVE("Mixed", LabelTertiary),
}

private data class ComposerSession(
    val original: JournalEntry?,
    val draftId: String?,
    val draft: JournalManager.Draft?,
    val prompt: String,
)
private data class JournalReaderRoute(val id: String, val filter: JournalPageFilter = JournalPageFilter())

@Composable
fun JournalScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAsk: () -> Unit = {},
    modifier: Modifier = Modifier,
    openSavedReadings: Boolean = false,
    onSavedReadingsOpened: () -> Unit = {},
) {
    val journalSession = JournalManager.session()
    key(journalSession) {
        JournalAccountScreen(journalSession, onNavigateToAsk, modifier, openSavedReadings, onSavedReadingsOpened)
    }
}

@Composable
private fun JournalAccountScreen(
    journalSession: JournalManager.Session,
    onNavigateToAsk: () -> Unit,
    modifier: Modifier,
    openSavedReadings: Boolean,
    onSavedReadingsOpened: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (!JournalManager.isCurrent(journalSession)) return
    val owner = journalSession.owner
    val haptic = rememberHapticFeedback()
    val revision by JournalManager.revision.collectAsState()
    var entries by remember { mutableStateOf<List<JournalEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var hasDraft by remember { mutableStateOf(false) }
    var orphanedDraftIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var openingComposer by remember { mutableStateOf(false) }
    var composer by remember { mutableStateOf<ComposerSession?>(null) }
    // "Write about it" from Your week or the Moon ritual: a new page that starts with the question.
    val pendingPrompt by com.orbitara.astrology.data.DeepLinkRouter.pendingJournalPrompt
    LaunchedEffect(pendingPrompt) {
        val question = pendingPrompt ?: return@LaunchedEffect
        com.orbitara.astrology.data.DeepLinkRouter.pendingJournalPrompt.value = null
        composer = ComposerSession(null, null, null, question)
    }
    // Keep the normal reader across rotation without putting a private search in saved state.
    var readerId by rememberSaveable(journalSession.owner, journalSession.epoch) { mutableStateOf<String?>(null) }
    var filteredReader by remember { mutableStateOf<JournalReaderRoute?>(null) }
    var justSaved by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<JournalReaderRoute?>(null) }
    var deleteTarget by remember { mutableStateOf<JournalEntry?>(null) }
    var shareTarget by remember { mutableStateOf<JournalEntry?>(null) }
    var theme by rememberSaveable { mutableStateOf(JournalTheme.YOUR_DAY) }
    var promptOffset by rememberSaveable { mutableIntStateOf(0) }
    val today = LocalDate.now()
    val prompt = JournalPrompts.forTheme(theme, today, promptOffset)
    val sorted = remember(entries) { entries.sortedByDescending { it.date } }
    val reading = filteredReader ?: readerId?.let { JournalReaderRoute(it) }
    val readerPages = remember(sorted, reading) { reading?.filter?.entriesIn(sorted).orEmpty() }

    fun closeReader() {
        readerId = null
        filteredReader = null
        justSaved = false
    }

    fun openReader(entry: JournalEntry, filter: JournalPageFilter = JournalPageFilter()) {
        if (!JournalManager.isCurrent(journalSession) || entries.none { it.id == entry.id }) return
        closeReader()
        if (filter == JournalPageFilter()) readerId = entry.id
        else filteredReader = JournalReaderRoute(entry.id, filter)
    }

    LaunchedEffect(reading, readerPages.isEmpty(), loading) {
        if (reading != null && readerPages.isEmpty() && !loading) closeReader()
    }

    LaunchedEffect(revision, reloadKey) {
        try {
            val loaded = withContext(Dispatchers.IO) { JournalManager.getEntries(context, journalSession) }
            if (!JournalManager.isCurrent(journalSession)) return@LaunchedEffect
            entries = loaded
            loadError = false
            // A damaged draft must not hide otherwise readable saved entries.
            val drafts = withContext(Dispatchers.IO) {
                val new = runCatching { JournalManager.getDraft(context, session = journalSession)?.content?.isNotBlank() == true }.getOrDefault(false)
                val orphaned = runCatching {
                    JournalManager.orphanedDraftIds(context, loaded.mapTo(mutableSetOf()) { it.id }, journalSession)
                }.getOrDefault(emptyList())
                new to orphaned
            }
            if (JournalManager.isCurrent(journalSession)) {
                hasDraft = drafts.first
                orphanedDraftIds = drafts.second
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadError = true
        } finally {
            loading = false
        }
    }

    fun openComposer(original: JournalEntry? = null, draftId: String? = original?.id) {
        if (openingComposer || !JournalManager.isCurrent(journalSession) ||
            original?.isSavedReading == true || draftId?.startsWith("ask:") == true
        ) return
        openingComposer = true
        haptic.play(HapticFeedbackType.Selection)
        scope.launch {
            try {
                val draft = withContext(Dispatchers.IO) { JournalManager.getDraft(context, draftId, journalSession) }
                if (!JournalManager.isCurrent(journalSession)) return@launch
                if (original == null && draftId != null && draft == null) return@launch
                closeReader()
                composer = ComposerSession(original, draftId, draft, original?.astrologicalContext ?: prompt)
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
        if (owner == null || !JournalManager.isCurrent(journalSession)) return
        val current = entries.firstOrNull { it.id == entry.id } ?: return
        closeReader()
        SubscriptionManager.autoSubmitQuestion.value = ""
        SubscriptionManager.autoCategory.value = ""
        SubscriptionManager.prefillQuestion.value = ""
        AskDraftHandoff.offer(owner, journalReflectionDraft(current.content, current.isSavedReading))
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
            orphanedDraftIds = orphanedDraftIds,
            onRecoverDraft = { openComposer(draftId = it) },
            onTheme = { theme = it; promptOffset = 0 },
            onAnotherPrompt = { promptOffset++ },
            onWrite = { openComposer() },
            onRead = ::openReader,
            onOptions = { entry, filter -> actionTarget = JournalReaderRoute(entry.id, filter) },
            onShare = { shareTarget = it },
            onRetry = { loading = true; reloadKey++ },
            openSavedReadings = openSavedReadings,
            onSavedReadingsOpened = {
                closeReader()
                onSavedReadingsOpened()
            },
        )
    }

    val session = composer
    com.orbitara.astrology.ui.main.HideTabBarWhile("journal", session != null || (reading != null && !loading))
    if (session != null) {
        suspend fun save(content: String, mood: CosmicMood, question: String, asCopy: Boolean) {
            val original = session.original
            val entry = JournalEntry(
                id = original?.id?.takeUnless { asCopy } ?: java.util.UUID.randomUUID().toString(),
                date = original?.date?.takeUnless { asCopy } ?: LocalDateTime.now(),
                content = content.trim(),
                mood = mood,
                astrologicalContext = question,
            )
            withContext(Dispatchers.IO) {
                JournalManager.saveWrittenEntry(context, entry, session.draftId,
                    expectedOriginal = original, session = journalSession, asCopy = asCopy)
            }
            if (!JournalManager.isCurrent(journalSession)) return
            entries = (entries.filterNot { it.id == entry.id } + entry).sortedByDescending { it.date }
            if (original == null || asCopy) com.orbitara.astrology.data.AnalyticsManager.logJournalEntry(mood.name)
            haptic.play(HapticFeedbackType.Success)
            composer = null
            openReader(entry)
            justSaved = true
        }

        JournalComposer(
            original = session.original,
            draft = session.draft,
            initialPrompt = session.prompt,
            draftId = session.draftId,
            session = journalSession,
            onClose = {
                composer = null
                reloadKey++
            },
            onSave = { content, mood, question -> save(content, mood, question, asCopy = false) },
            onSaveCopy = { content, mood, question -> save(content, mood, question, asCopy = true) },
        )
    }

    if (reading != null && readerPages.isNotEmpty() && !loading) {
        key(reading) {
            JournalSpotlightReader(
                entries = readerPages,
                initialId = reading.id,
                justSaved = justSaved,
                onClose = ::closeReader,
                onEdit = { openComposer(it) },
                onDelete = { deleteTarget = it },
                onAsk = ::askAbout,
            )
        }
    }

    val actions = actionTarget
    val actionEntry = actions?.let { target -> entries.firstOrNull { it.id == target.id } }
    if (actions != null && actionEntry != null) {
        IosActionSheet(
            title = "Your page",
            actions = buildList {
                add(IosActionItem("Read entry", icon = OrbitaraIcons.Book) {
                    actionTarget = null
                    openReader(actionEntry, actions.filter)
                })
                val askLabel = if (actionEntry.isSavedReading) "Ask a follow-up" else "Talk it through"
                add(IosActionItem(askLabel, icon = OrbitaraIcons.Message) { actionTarget = null; askAbout(actionEntry) })
                add(IosActionItem("Make a share card", icon = OrbitaraIcons.Share) { actionTarget = null; shareTarget = actionEntry })
                if (!actionEntry.isSavedReading) {
                    add(IosActionItem("Edit", icon = OrbitaraIcons.Edit) { actionTarget = null; openComposer(actionEntry) })
                }
                add(IosActionItem("Delete", icon = OrbitaraIcons.Trash, isDestructive = true) { actionTarget = null; deleteTarget = actionEntry })
            },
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
                        withContext(Dispatchers.IO) { JournalManager.deleteEntry(context, entry.id, journalSession) }
                        if (!JournalManager.isCurrent(journalSession)) return@launch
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
