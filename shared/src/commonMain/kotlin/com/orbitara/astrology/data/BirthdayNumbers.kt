package com.orbitara.astrology.data

/**
 * The day of the month a reader was born on: in numerology, a gift they can always use.
 * The gift follows numerologists' readings of each day; the scene is our own.
 */
object BirthdayNumbers {
    /** [day] is 1 to 31. */
    fun meaning(day: Int): String? = days.getOrNull(day - 1)

    private val days = listOf(
        "You have the gift of starting. When nobody wants to go first, you do, and your own ideas usually work better than copied ones.",
        "You have the gift of tact. You sense the mood in a room and know how to say a hard thing gently.",
        "You have the gift of words. You can cheer up a tired table, and people remember how you told the story.",
        "You have the gift of order. You notice what is missing and turn a messy plan into clear steps.",
        "You have the gift of change. You learn quickly, try new things easily and get on with all kinds of people.",
        "You have the gift of care. You make a place feel like home. Knowing when to stop giving is the part to learn.",
        "You have the gift of depth. You need time to think, and you find the answer others walked past.",
        "You have the gift of managing. You understand money, effort and results, and people give you bigger jobs.",
        "You have the gift of a wide heart. You see the bigger picture and forgive more easily than most.",
        "You have the gift of leading. You can begin again from nothing, and you trust your own way of doing things.",
        "You have the gift of intuition. You sense what people feel and can inspire them, though it can make you tense.",
        "You have the gift of charm with understanding. You speak your mind and still notice how others take it.",
        "You have the gift of hard work. What you build step by step lasts. Shortcuts rarely work for you.",
        "You have the gift of adapting. You handle surprises well. Keeping one good habit stops freedom turning into too much.",
        "You have the gift of lively care. You look after people and still bring energy and fun with you.",
        "You have the gift of insight. You learn from what went wrong. Pride is the thing to watch when you are sure you are right.",
        "You have the gift of strategy. You trust your gut, then make it practical, and you aim high.",
        "You have the gift of organizing for good. You can run something large that really helps people.",
        "You have the gift of independence. You manage alone very well. Letting others help makes it easier.",
        "You have the gift of sensitivity. You notice small signs and make people feel understood.",
        "You have the gift of warmth. You lead by making people like being around you.",
        "You have the gift of building big. You see a large plan and have the patience for it. Rest is part of it.",
        "You have the gift of variety. You talk to anyone, pick things up fast and need your days to change.",
        "You have the gift of being reliable. Family and friends feel safer because you are steady.",
        "You have the gift of looking closely. You combine a feeling with facts, and you are hard to fool.",
        "You have the gift of success with heart. You do well in work when you also care for the people in it.",
        "You have the gift of compassion. You feel for strangers and think deeply about what is fair.",
        "You have the gift of leading with others. You get a group moving. Asking before deciding keeps them with you.",
        "You have the gift of vision. You sense what people need, and your feelings run strong. Quiet time settles you.",
        "You have the gift of expression. Art and talk come easily. Practice turns charm into something lasting.",
        "You have the gift of making ideas real. You dream like an artist and work like a builder.",
    )
}
