package com.orbitara.astrology.ui.void_

/**
 * The voice of VOID, as curated pools.
 *
 * ## Why these words exist as their own file
 *
 * VOID's copy does the emotional work. The visuals create atmosphere; the words create
 * meaning. A generic meditation app says "breathe deeply" and "let go of tension". VOID
 * says "You don't have to solve it right now" — which is what a thoughtful friend would
 * say, and what a meditation app would never say because it is not instructional enough.
 *
 * ## Tone rules
 *
 * - Short. Most messages are under 12 words.
 * - Human. Written as if one person is speaking quietly to another.
 * - Never spiritual. No "the universe", no "manifest", no "energy".
 * - Never instructional. No "breathe deeply", no "focus your attention".
 * - Never patronising. No "you're doing great", no "well done".
 * - Slightly mysterious. The best messages make the reader pause.
 *
 * ## How selection works
 *
 * Each phase draws from its pool without replacement within a session.
 * Across sessions, the same pool is used but the shuffle differs,
 * so a returning user hears familiar but not identical pacing.
 */
object VoidCopy {

    // ═══════════════════════════════════════════════════════════
    //  Phase: ARRIVAL (0–3 seconds)
    //  The thought just appeared. Acknowledge it without analysing it.
    // ═══════════════════════════════════════════════════════════

    val ARRIVAL = listOf(
        "You don't have to solve it right now.",
        "It's here. That's enough for now.",
        "You brought it. That's the hard part.",
        "Let it sit for a moment.",
        "There it is.",
        "You named it. That matters.",
        "Hold it lightly.",
        "No one else needs to see this.",
    )

    // ═══════════════════════════════════════════════════════════
    //  Phase: BEGINNING (8–14 seconds)
    //  The thought is still large. Invite observation, not action.
    // ═══════════════════════════════════════════════════════════

    val BEGINNING = listOf(
        "Just notice it.",
        "Name it and it gets smaller.",
        "You've carried this for a while.",
        "It feels bigger than it is.",
        "Not everything that feels urgent is.",
        "Stay with it. Just for a moment.",
        "You're not inside it any more.",
        "It's a thought. Not a fact.",
    )

    // ═══════════════════════════════════════════════════════════
    //  Phase: MIDDLE (20–30 seconds)
    //  The thought is receding. Introduce the idea of perspective.
    // ═══════════════════════════════════════════════════════════

    val MIDDLE = listOf(
        "A thought can feel enormous\nwhen you're standing inside it.",
        "From here, it looks different.",
        "You're watching it now.\nNot living in it.",
        "The further you step back,\nthe more you can see.",
        "It hasn't changed.\nYou have.",
        "Some things are only heavy\nwhen you hold them close.",
        "This is what distance feels like.",
        "It's still the same thought.\nBut the room is bigger now.",
        "You were never the thought.\nYou were the one thinking it.",
        "Most of what worries us\nnever actually arrives.",
    )

    // ═══════════════════════════════════════════════════════════
    //  Phase: RELEASE (35–45 seconds)
    //  The thought is small. Mark the shift.
    // ═══════════════════════════════════════════════════════════

    val RELEASE = listOf(
        "Distance changes things.",
        "It was always this size.",
        "It's smaller now. It always was.",
        "You didn't push it away.\nYou just stopped holding it so close.",
        "This is enough.",
        "It's one thing. Not the whole sky.",
        "You made space around it.",
        "Still there. Just quieter.",
    )

    // ═══════════════════════════════════════════════════════════
    //  Phase: ENDING (50–58 seconds)
    //  The thought is distant. Close gently.
    // ═══════════════════════════════════════════════════════════

    val ENDING = listOf(
        "It can still exist\nwithout taking up the whole sky.",
        "You're allowed to leave it here.",
        "It doesn't need an answer tonight.",
        "Some things just need to be put down\nfor a while.",
        "You can come back to it.\nOr not.",
        "It'll be here.\nYou don't have to be.",
        "That's a minute.\nThat's enough.",
    )

    // ═══════════════════════════════════════════════════════════
    //  Completion screen
    // ═══════════════════════════════════════════════════════════

    const val COMPLETE_HEADLINE = "It's still there.\nIt just feels smaller."
    const val LEAVE_IT = "Leave it here"
    const val LOOK_CLOSER = "Look closer"

    const val LOOK_CLOSER_PROMPT = "Want to see what your chart\nsays about this?"
    const val ASK_YOUR_SKY = "Ask your sky"

    // ═══════════════════════════════════════════════════════════
    //  Input screen
    // ═══════════════════════════════════════════════════════════

    const val INPUT_QUESTION = "What's taking up\ntoo much space in your head?"
    const val INPUT_PLACEHOLDER = "Put your thought in the star..."
    const val INPUT_CONTINUE = "LET GO"

    // ═══════════════════════════════════════════════════════════
    //  Share card (anonymous)
    // ═══════════════════════════════════════════════════════════

    /** Time-aware share line. The thought is never included. */
    fun shareMessage(hour: Int): String = when (hour) {
        in 5..11 -> "I put something down this morning."
        in 12..16 -> "I made some space this afternoon."
        in 17..20 -> "I left something behind this evening."
        else -> "I left something behind tonight."
    }

    // ═══════════════════════════════════════════════════════════
    //  Home integration
    // ═══════════════════════════════════════════════════════════

    const val HOME_PROMPT = "Something on your mind?"
    const val HOME_CTA = "Open Orba"

    /**
     * Picks one message from [pool] using the given [index] to avoid repeats within
     * a session. Falls back to the first message if the index exceeds the pool size.
     */
    fun pick(pool: List<String>, index: Int): String =
        pool[index.mod(pool.size)]
}
