package com.orbitara.astrology.ui.void_

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/**
 * VOID state machine.
 *
 * Three phases, no side effects. The thought text lives in memory only —
 * it is never persisted, never logged, never sent to analytics, and never
 * included in crash reports. Privacy is structural, not policy.
 */
class VoidViewModel : ViewModel() {

    enum class Phase {
        /** User is writing their thought. */
        INPUT,
        /** The immersive experience is running. */
        IMMERSIVE,
        /** Experience completed. User chooses next action. */
        COMPLETE,
    }

    /** Current phase. */
    var phase by mutableStateOf(Phase.INPUT)
        private set

    /** The user's private thought. Held in memory only. */
    var thoughtText by mutableStateOf("")

    /** Whether the user has muted audio. */
    var isAudioMuted by mutableStateOf(false)
        private set

    /** Experience progress, 0..1. Driven by the animation in VoidExperience. */
    var progress by mutableFloatStateOf(0f)

    /**
     * Index into the copy pools. Incremented each session so returning users
     * see different messages from the curated pools.
     */
    var sessionSeed by mutableIntStateOf((System.currentTimeMillis() % 1000).toInt())
        private set

    fun beginExperience() {
        if (thoughtText.isBlank()) return
        phase = Phase.IMMERSIVE
    }

    fun completeExperience() {
        phase = Phase.COMPLETE
    }

    fun toggleMute() {
        isAudioMuted = !isAudioMuted
    }

    /**
     * Resets for a new session. Called when the user re-enters VOID
     * without having left the composable (e.g., "One more" flow).
     */
    fun reset() {
        thoughtText = ""
        progress = 0f
        phase = Phase.INPUT
        sessionSeed = (System.currentTimeMillis() % 1000).toInt()
    }

    /**
     * The thought, prepared for the Ask screen.
     */
    fun thoughtAsAskPrompt(): String {
        val cleanProblem = thoughtText.trim()
        return if (cleanProblem.isNotBlank()) {
            "$cleanProblem\n\nWhat is the astrological insight and solution for this, and why is this happening right now?"
        } else {
            "Why am I experiencing emotional heaviness right now, and what is the best astrological solution to navigate it?"
        }
    }
}
