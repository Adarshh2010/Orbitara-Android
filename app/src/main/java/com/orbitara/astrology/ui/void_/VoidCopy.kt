package com.orbitara.astrology.ui.void_

/**
 * The voice of ORBA — with the exact, classic meditation lines from Pixel Thoughts.
 */
object VoidCopy {

    data class TimedMessage(
        val startFraction: Float,
        val endFraction: Float,
        val text: String
    )

    /**
     * Exact 60-second Pixel Thoughts meditation timeline.
     * Smoothly transitions every 6-7 seconds through deep breathing, perspective, and letting go.
     */
    val PIXEL_THOUGHTS_TIMELINE = listOf(
        TimedMessage(0.00f, 0.10f, "Take a deep breath in..."),
        TimedMessage(0.10f, 0.20f, "...and breathe out."),
        TimedMessage(0.20f, 0.32f, "Everything is okay."),
        TimedMessage(0.32f, 0.44f, "Your life is okay."),
        TimedMessage(0.44f, 0.56f, "The universe is so vast..."),
        TimedMessage(0.56f, 0.68f, "...and this thought does not matter."),
        TimedMessage(0.68f, 0.80f, "It is so small in comparison."),
        TimedMessage(0.80f, 0.92f, "Life is so much more than this."),
        TimedMessage(0.92f, 1.00f, "Peace is within you.")
    )

    fun messageForProgress(progress: Float): String {
        val p = progress.coerceIn(0f, 1f)
        return PIXEL_THOUGHTS_TIMELINE.firstOrNull { p >= it.startFraction && p < it.endFraction }?.text
            ?: PIXEL_THOUGHTS_TIMELINE.last().text
    }

    // ═══════════════════════════════════════════════════════════
    //  Completion screen
    // ═══════════════════════════════════════════════════════════

    const val COMPLETE_HEADLINE = "Your thought has dissolved\ninto the cosmos."
    const val COMPLETE_SUBTITLE = "How are you feeling right now?"
    const val FEELING_RELAXED = "I'M FEELING RELAXED"
    const val ASK_ORBITARA = "ASK ORBITARA ABOUT THIS"

    // ═══════════════════════════════════════════════════════════
    //  Input screen
    // ═══════════════════════════════════════════════════════════

    const val INPUT_QUESTION = "Put a stressful thought\nin the star"
    const val INPUT_SUBTITLE = "Feeling stressed? Get your mind relaxed in 60 seconds."
    const val INPUT_PLACEHOLDER = "What's bothering you?..."
    const val INPUT_CONTINUE = "DONE"
}
