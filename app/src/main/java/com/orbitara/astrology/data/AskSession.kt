package com.orbitara.astrology.data

import com.orbitara.astrology.viewmodel.ChatMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/** Process-only conversation. Tabs and activity recreation share it; a new process never does. */
internal class AskSessionState {
    var id: String = UUID.randomUUID().toString()
        private set
    private var histories: Map<String, List<ChatMessage>> = emptyMap()
    private var recentQuestions = ""
    private val _resumeCategory = MutableStateFlow<String?>(null)
    val resumeCategory = _resumeCategory.asStateFlow()

    @Synchronized fun save(value: Map<String, List<ChatMessage>>, completedCategory: String? = null) {
        histories = value.mapValues { (_, messages) -> messages.map { it.copy(followUps = it.followUps.toList()) } }
        // Today only needs the category. Keep the private Intimacy tab behind its Ask gate.
        val completed = completedCategory?.takeUnless { it.equals(AskQuestionBank.INTIMACY_TAB, ignoreCase = true) }
        _resumeCategory.value = (completed ?: _resumeCategory.value)?.takeUnless { histories[it].isNullOrEmpty() }
    }

    @Synchronized fun history(): Map<String, List<ChatMessage>> = histories.mapValues { it.value.toList() }

    @Synchronized fun appendQuestion(question: String) {
        recentQuestions = (recentQuestions + " | " + question).takeLast(1000)
    }

    @Synchronized fun recent(): String = recentQuestions

    @Synchronized fun clear() {
        histories = emptyMap()
        recentQuestions = ""
        _resumeCategory.value = null
        AskDraftHandoff.clear()
    }

    /** A new task is a new chat even if Android kept the previous process alive. */
    @Synchronized fun onActivityCreated(restoringState: Boolean) {
        if (restoringState) return
        clear()
        id = UUID.randomUUID().toString()
    }
}

internal val askSession = AskSessionState()
