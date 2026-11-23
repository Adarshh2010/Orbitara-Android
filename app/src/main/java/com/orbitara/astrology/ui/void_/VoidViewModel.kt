package com.orbitara.astrology.ui.void_

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.BreakIterator
import java.util.Locale

/** Orba's private, in-memory state for one visit. */
internal class VoidViewModel(private val isCurrent: () -> Boolean) {
    enum class Phase { INPUT, IMMERSIVE, COMPLETE, CLOSED }

    private var storedPhase by mutableStateOf(Phase.INPUT)
    private var thought by mutableStateOf("")
    private var elapsedMillis by mutableLongStateOf(0)
    private var lastTick: Long? = null
    private var foreground = false
    var isAudioMuted by mutableStateOf(false)
        private set

    val phase: Phase get() = if (isCurrent()) storedPhase else Phase.CLOSED
    val progress: Float get() = if (phase == Phase.CLOSED) 0f else elapsedMillis / 60_000f
    var thoughtText: String
        get() = if (phase == Phase.CLOSED) "" else thought
        set(value) {
            if (phase != Phase.INPUT) return
            if (value.length <= 400) {
                thought = value
                return
            }
            val characters = BreakIterator.getCharacterInstance(Locale.ROOT).apply { setText(value) }
            var end = characters.first()
            repeat(400) {
                val next = characters.next()
                if (next == BreakIterator.DONE) {
                    thought = value
                    return
                }
                end = next
            }
            thought = value.substring(0, end)
        }

    fun beginExperience(now: Long): Boolean {
        if (phase != Phase.INPUT || !foreground || thought.isBlank()) return false
        elapsedMillis = 0
        lastTick = now
        storedPhase = Phase.IMMERSIVE
        return true
    }

    fun setForeground(active: Boolean) {
        if (!isCurrent()) { close(); return }
        foreground = active
        lastTick = null
    }

    fun tick(now: Long) {
        if (phase == Phase.CLOSED) { close(); return }
        if (phase != Phase.IMMERSIVE || !foreground) return
        val previous = lastTick
        lastTick = now
        if (previous == null) return
        elapsedMillis = (elapsedMillis + (now - previous).coerceIn(0, 100)).coerceAtMost(60_000)
        if (elapsedMillis == 60_000L) storedPhase = Phase.COMPLETE
    }

    fun toggleMute() {
        if (phase == Phase.IMMERSIVE) isAudioMuted = !isAudioMuted
    }

    fun mute() { isAudioMuted = true }

    fun takePrompt(): String? {
        if (phase != Phase.COMPLETE) return null
        val prompt = "Something has been on my mind:\n\n${thought.trim()}\n\n" +
            "Help me think this through calmly. Keep it kind and plain. If my chart is relevant, use it briefly; if not, leave astrology out."
        close()
        return prompt
    }

    fun close() {
        storedPhase = Phase.CLOSED
        thought = ""
        elapsedMillis = 0
        foreground = false
        lastTick = null
        isAudioMuted = false
    }
}
