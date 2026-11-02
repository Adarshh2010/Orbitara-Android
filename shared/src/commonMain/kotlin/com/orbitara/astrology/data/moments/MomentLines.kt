package com.orbitara.astrology.data.moments

/**
 * The line a moment ends on: short, turned, written to be screenshotted. Each part of the day has
 * its own, and the pick holds for that part of the day so a reader can come back to it.
 */
object MomentLines {

    private val MORNING = listOf(
        "Recycle the waste, not your same stories.",
        "Answer your own plans before you answer theirs.",
        "Start before you feel ready. Ready is a rumour.",
        "Make the bed, not excuses.",
        "Coffee first. Conclusions later.",
        "Today is not a sequel. You can rewrite the opening.",
        "Do the hard thing while it still looks small.",
        "Your phone can wait. It always does.",
        "Begin badly. Finish anyway.",
        "Don't borrow tonight's worry this early.",
        "Pack light: one goal, one snack, one boundary.",
        "Nobody is grading the first draft of your day.",
    )

    private val AFTERNOON = listOf(
        "Recycle the waste, not your same stories.",
        "Half the day left is still a whole chance.",
        "Finish one thing. Then brag about it quietly.",
        "Close a tab. Open a window.",
        "Not every message is a fire. Most are smoke.",
        "Drink water before you drink the drama.",
        "You can change the plan without changing the goal.",
        "Lunch is not a reward. Eat it anyway.",
        "Ask for help like it's a normal Tuesday thing. It is.",
        "Good enough and sent beats perfect and pending.",
        "If it takes two minutes, it shouldn't take your whole head.",
        "Stop polishing. Send the shine you have.",
    )

    private val EVENING = listOf(
        "Recycle the waste, not your same stories.",
        "Leave work at work. It knows the way back.",
        "Say sorry for the tone, not for having a need.",
        "Not every thought deserves a reply. Including yours.",
        "Put the day down gently. It was heavy enough.",
        "Ask what they need before you hand them advice.",
        "Rest is not a reward. It's the rent.",
        "The group chat will survive without you tonight.",
        "Cook something. Even toast counts.",
        "Forgive the version of you who didn't know yet.",
        "Some arguments end better with dinner than with logic.",
        "You did enough. Enough is a real number.",
    )

    private val NIGHT = listOf(
        "Recycle the waste, not your same stories.",
        "Don't text the past. It has your number.",
        "Midnight logic is a liar with good vocabulary.",
        "Close the app. Open the window. Breathe like it's free.",
        "Tomorrow gets the problem. Tonight gets the pillow.",
        "Unsent is also a choice. Often the smart one.",
        "You can't scroll your way to peace.",
        "Not knowing yet is not the same as failing.",
        "Sleep on it. Literally.",
        "The 2 a.m. version of you is not in charge.",
        "Write it down so your head can stop holding it.",
        "Let the day end without a verdict.",
    )

    fun all(): List<String> = (MORNING + AFTERNOON + EVENING + NIGHT).distinct()

    fun forPart(part: MomentEngine.Part): List<String> = when (part) {
        MomentEngine.Part.MORNING -> MORNING
        MomentEngine.Part.AFTERNOON -> AFTERNOON
        MomentEngine.Part.EVENING -> EVENING
        MomentEngine.Part.NIGHT -> NIGHT
    }

    /** One line per reader, day and part of the day. */
    fun pick(identity: String, dayNumber: Long, part: MomentEngine.Part): String {
        val lines = forPart(part)
        val hash = "$identity|$dayNumber|${part.name}|line".hashCode().toLong()
        return lines[((hash % lines.size + lines.size) % lines.size).toInt()]
    }

    /** The sky in plain words: "Saturn is pressing on your Sun today", not "square natal Sun". */
    fun sky(contact: MomentEngine.Contact): String {
        val verb = when (contact.aspect) {
            "conjunct" -> "is sitting on"
            "square" -> "is pressing on"
            "opposite" -> "is pulling against"
            "trine" -> "is easing"
            else -> "is nudging"
        }
        return "${contact.moving} $verb your ${contact.natal} today"
    }
}
