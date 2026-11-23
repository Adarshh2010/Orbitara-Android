package com.orbitara.astrology.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.JournalManager
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.IosAlertDialog
import com.orbitara.astrology.ui.home.today.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun JournalComposer(
    original: JournalEntry?,
    draft: JournalManager.Draft?,
    initialPrompt: String,
    onClose: () -> Unit,
    onSave: suspend (String, CosmicMood, String) -> Unit,
    draftId: String? = original?.id,
    session: JournalManager.Session = JournalManager.session(),
    onSaveCopy: (suspend (String, CosmicMood, String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = rememberTodayColors()
    val p = OrbitaraTheme.colors
    var text by rememberSaveable { mutableStateOf(draft?.content ?: original?.content.orEmpty()) }
    var mood by rememberSaveable { mutableStateOf(CosmicMood.entries.firstOrNull { it.name == draft?.moodName } ?: original?.mood ?: CosmicMood.REFLECTIVE) }
    var question by rememberSaveable { mutableStateOf(draft?.prompt ?: initialPrompt) }
    val originalFingerprint = remember(original, draft) { original?.let(JournalManager::entryFingerprint) }
    val baseline = draft?.originalFingerprint ?: originalFingerprint
    var needsCopy by remember {
        mutableStateOf(draftId != null && (original == null || baseline != originalFingerprint))
    }
    var confirmDiscard by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var draftSaved by remember { mutableStateOf(false) }
    var draftJob by remember { mutableStateOf<Job?>(null) }
    val focus = remember { FocusRequester() }
    val words = remember(text) { text.trim().split(Regex("\\s+")).count { it.isNotEmpty() } }

    val hasUnfinishedWords = text.isNotBlank() && (needsCopy || original == null ||
        text != original.content || mood != original.mood || question != original.astrologicalContext)

    suspend fun persistDraft(): Boolean {
        val wordsToKeep = if (hasUnfinishedWords) text else ""
        val draft = JournalManager.Draft(wordsToKeep, mood.name, question, baseline)
        withContext(Dispatchers.IO) { JournalManager.saveDraft(context, draft, draftId, session) }
        return wordsToKeep.isNotBlank()
    }

    // Autosave stays in the same encrypted journal store. Saving waits for any in-flight
    // draft write before atomically replacing it with the finished entry.
    LaunchedEffect(text, mood, question, busy) {
        if (busy) return@LaunchedEffect
        draftSaved = false
        draftJob = launch {
            delay(700)
            try {
                draftSaved = persistDraft()
                error = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Your draft couldn't be saved yet. Keep this page open and try again."
            }
        }
    }

    fun keepAndClose() {
        if (busy) return
        busy = true
        scope.launch {
            try {
                draftJob?.cancelAndJoin()
                persistDraft()
                onClose()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Couldn't keep your draft. Your words are still here. Try again."
                busy = false
            }
        }
    }

    fun save() {
        if (busy || text.isBlank()) return
        busy = true
        error = null
        scope.launch {
            try {
                draftJob?.cancelAndJoin()
                if (needsCopy) {
                    checkNotNull(onSaveCopy)(text, mood, question)
                } else {
                    onSave(text, mood, question)
                }
            } catch (_: JournalManager.EntryChanged) {
                needsCopy = true
                busy = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Couldn't save your entry. Your words are still here. Try again."
                busy = false
            }
        }
    }

    Dialog(onDismissRequest = { keepAndClose() }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        LaunchedEffect(Unit) { focus.requestFocus() }
        Column(Modifier.fillMaxSize().background(p.canvas).statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { keepAndClose() }, enabled = !busy) {
                    Icon(OrbitaraIcons.ChevronLeft, "Keep draft and close", Modifier.size(22.dp), tint = c.ink)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    TodayEyebrow(if (original == null) "A PAGE OF YOU" else "YOUR WORDS", color = c.gold)
                    Text((original?.date?.toLocalDate() ?: LocalDate.now()).format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
                }
                Text(when {
                    busy -> "Saving"
                    needsCopy -> "Save a copy"
                    else -> "Save"
                }, style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    color = if (text.isNotBlank() && !busy) c.gold else c.inkSecondary,
                    modifier = Modifier.heightIn(min = 48.dp).pressable(enabled = text.isNotBlank() && !busy, onClick = { save() }).padding(horizontal = 15.dp).wrapContentHeight())
            }
            TodayHairline()
            // One scrollable writing page leaves room for the keyboard, long prompts and large type.
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("TAKE A BREATH. BEGIN ANYWHERE.", style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.3.sp), color = c.gold, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                if (needsCopy) {
                    Text("The saved entry changed. You can keep these words as a separate entry.",
                        style = TodayCaption, color = c.inkSecondary, modifier = Modifier.padding(bottom = 12.dp))
                }
                Text(if (question.isBlank()) "What's on your mind?" else question, style = JournalDisplay.copy(fontSize = 30.sp, lineHeight = 34.sp), color = c.ink)
                if (original == null && text.isBlank()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Another prompt", style = TodayCaption.copy(fontSize = 12.sp), color = c.gold,
                            modifier = Modifier.heightIn(min = 44.dp).pressable(enabled = !busy) {
                                val offset = JournalPrompts.all.indexOf(question)
                                question = JournalPrompts.all[Math.floorMod(offset + 1, JournalPrompts.all.size)]
                            }.wrapContentHeight())
                        Text("Write freely", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary,
                            modifier = Modifier.padding(start = 22.dp).heightIn(min = 44.dp).pressable(enabled = !busy) { question = "" }.wrapContentHeight())
                    }
                } else Spacer(Modifier.height(20.dp))
                Text("How does it feel to be you today?", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
                Spacer(Modifier.height(10.dp))
                JournalMoodPicker(mood, enabled = !busy, onSelect = { mood = it })
                Spacer(Modifier.height(22.dp))
                TodayHairline()
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    enabled = !busy,
                    textStyle = JournalReading.copy(color = c.ink),
                    cursorBrush = SolidColor(c.gold),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 270.dp).padding(top = 23.dp, bottom = 40.dp)
                        .focusRequester(focus).semantics { contentDescription = "Your journal entry" },
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty()) Text("Start with what happened, how it felt, or what you wish you had said\n\nYour words do not need to be polished", style = JournalReading, color = c.inkSecondary.copy(alpha = .65f))
                            inner()
                        }
                    },
                )
                if (error != null) Text(error.orEmpty(), style = TodayCaption, color = p.accentGold, modifier = Modifier.padding(bottom = 16.dp))
                if (hasUnfinishedWords) {
                    androidx.compose.material3.TextButton(onClick = { confirmDiscard = true }, enabled = !busy) {
                        Text("Discard draft", color = com.orbitara.astrology.theme.ErrorRed)
                    }
                }
            }
            TodayHairline()
            Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (draftSaved) OrbitaraIcons.Check else OrbitaraIcons.Lock, null, Modifier.size(12.dp), tint = c.gold)
                Spacer(Modifier.width(6.dp))
                Text(when {
                    draftSaved && hasUnfinishedWords -> "Private draft saved"
                    hasUnfinishedWords -> "Saving your words"
                    original != null -> "Saved entry"
                    else -> "Just for you"
                }, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary, modifier = Modifier.weight(1f))
                Text("$words ${if (words == 1) "word" else "words"}", style = TodayCaption.copy(fontSize = 12.sp), color = c.inkSecondary)
            }
        }
        if (confirmDiscard) {
            IosAlertDialog(
                title = "Discard this draft?",
                message = if (original == null) "The unfinished words will be removed." else "Your saved entry will stay unchanged.",
                confirmText = "Discard draft",
                isDestructive = true,
                onDismissRequest = { confirmDiscard = false },
                onConfirm = {
                    confirmDiscard = false
                    busy = true
                    scope.launch {
                        try {
                            draftJob?.cancelAndJoin()
                            withContext(Dispatchers.IO) {
                                JournalManager.saveDraft(context, JournalManager.Draft("", mood.name, question), draftId, session)
                            }
                            onClose()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = "Couldn't discard the draft. Your words are still here."
                            busy = false
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun JournalMoodPicker(selected: CosmicMood, enabled: Boolean, onSelect: (CosmicMood) -> Unit) {
    val c = rememberTodayColors()
    // Words with a short gold rule under the chosen one, like the page's other rails. They were
    // tinted, bordered mood chips, the one pattern the app's design rules name outright.
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        CosmicMood.entries.forEach { mood ->
            val active = selected == mood
            Column(
                Modifier
                    .selectable(active, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(mood) })
                    .heightIn(min = 48.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(mood.label, style = TodayCaption.copy(fontSize = 15.sp), color = if (active) c.ink else c.inkSecondary)
                Spacer(Modifier.height(7.dp))
                Box(Modifier.width(24.dp).height(1.dp).background(if (active) c.gold else androidx.compose.ui.graphics.Color.Transparent))
            }
        }
    }
}
