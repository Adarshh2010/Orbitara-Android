package com.orbitara.astrology.ui.void_

/**
 * The voice of Orba: short, plain lines paced to slow breathing.
 */
object VoidCopy {

    data class TimedMessage(
        val startFraction: Float,
        val endFraction: Float,
        val text: String
    )

    /**
     * The 60-second timeline. Each line holds for roughly one slow breath (6 to 7 seconds).
     */
    val TIMELINE = listOf(
        TimedMessage(0.00f, 0.10f, "Breathe in slowly."),
        TimedMessage(0.10f, 0.20f, "And out, a little longer."),
        TimedMessage(0.20f, 0.32f, "Let your shoulders drop."),
        TimedMessage(0.32f, 0.44f, "This thought is one of many."),
        TimedMessage(0.44f, 0.56f, "It can wait for a minute."),
        TimedMessage(0.56f, 0.68f, "Notice the room around you."),
        TimedMessage(0.68f, 0.80f, "Breathe in again."),
        TimedMessage(0.80f, 0.92f, "And let it go."),
        TimedMessage(0.92f, 1.00f, "You are here. That is enough.")
    )

    fun messageForProgress(progress: Float): String {
        val p = progress.coerceIn(0f, 1f)
        return TIMELINE.firstOrNull { p >= it.startFraction && p < it.endFraction }?.text
            ?: TIMELINE.last().text
    }

    // ═══════════════════════════════════════════════════════════
    //  Completion screen
    // ═══════════════════════════════════════════════════════════

    const val COMPLETE_HEADLINE = "That was your minute."
    const val COMPLETE_SUBTITLE = "Take one more slow breath before you go."
    const val FEELING_RELAXED = "Done"
    const val ASK_ORBITARA = "Talk it through"

    // ═══════════════════════════════════════════════════════════
    //  Input screen
    // ═══════════════════════════════════════════════════════════

    const val INPUT_QUESTION = "Set down one thought"
    const val INPUT_SUBTITLE = "Write what is on your mind. For the next minute, just breathe and watch it drift away."
    const val INPUT_PLACEHOLDER = "Write what is bothering you"

    /** The box speaks to the reader by first name when we know it: "Write what is bothering you, Asha". */
    fun inputPlaceholder(firstName: String?): String =
        firstName?.trim()?.takeIf { it.isNotBlank() }?.let { "$INPUT_PLACEHOLDER, $it" } ?: INPUT_PLACEHOLDER
    const val INPUT_CONTINUE = "Begin"
}
