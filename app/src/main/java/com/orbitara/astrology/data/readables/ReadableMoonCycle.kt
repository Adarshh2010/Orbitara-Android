package com.orbitara.astrology.data.readables

/** Six intermediate phases complement the existing New and Full Moon essays. */
internal object ReadableMoonCycle {
    private val source = Readable.Source("NASA Science · Moon phases", "https://science.nasa.gov/moon/moon-phases/", "The appearance and sequence of lunar phases, not effects on people or the reflective exercises")
    private fun phase(key: String, title: String, fact: String, theme: String, observation: String, action: String, question: String, next: String) = Readable(
        id = "moon_$key", kind = Readable.Kind.MOTION, title = title, eyebrow = "A Moon-cycle reflection", quote = null,
        sections = listOf(
            Readable.Section("In the sky", fact),
            Readable.Section("An optional reflection", theme),
            Readable.Section("In an ordinary week", observation),
            Readable.Section("A small practice", action),
        ),
        related = listOf(next, "planet_moon", "guide_moon_journal"), sources = listOf(source),
        topics = setOf("mind", "path"), searchTerms = setOf("lunar", "moon phase", "cycle"), reflectionPrompt = question,
    )
    val all = listOf(
        phase("waxing_crescent", "The waxing crescent", "After New Moon, a thin part of the Moon's sunlit half becomes visible. The visible illuminated portion increases as the Moon approaches first quarter.",
            "You can use the crescent as a reminder to give a beginning a modest shape. This is a chosen association, not a claim that the phase makes you ready. Something new can start while confidence is still small and the larger plan remains unfinished.",
            "Think of a project you have talked about more than you have touched. It may need materials, an appointment or one rough paragraph before it needs a statement of purpose. Look for the difference between preparing to begin and taking an action that actually begins it.",
            "Choose a first action that fits fifteen minutes and do it before announcing a larger goal. Record what you made or learned. If the action revealed a missing condition, name that condition as the next step. A small start is allowed to stay small today.",
            "What beginning could use one concrete action?", "moon_first_quarter"),
        phase("first_quarter", "The first-quarter Moon", "At first quarter, half of the Moon's visible face is illuminated. It falls between New Moon and Full Moon in the phase cycle.",
            "The half-lit face can be a prompt to examine the first obstacle in a plan. There is no need to call the obstacle a test from the sky. It may simply be the point where an appealing idea meets a real constraint that needs attention.",
            "A new routine might collide with a commute; a shared project might reveal different expectations. Before deciding you lack commitment, identify what is actually difficult. A practical obstacle often needs a practical change, while an unclear agreement needs a conversation with the people involved.",
            "Write the obstacle in one sentence without using a label about your character. Then choose one change you can try: a shorter session, a different time or a clearer division of work. Give the adjustment a fair chance before judging the entire plan.",
            "Which obstacle needs an adjustment rather than more self-criticism?", "moon_waxing_gibbous"),
        phase("waxing_gibbous", "The waxing gibbous Moon", "Between first quarter and Full Moon, more than half of the visible lunar face is illuminated, and the illuminated portion continues to increase.",
            "This phase can serve as an optional cue to refine something already underway. Refinement means making a chosen improvement, rather than finding a new reason never to finish. The distinction depends on the work and its purpose, not on the appearance of the Moon.",
            "Look at a draft, a plan or a conversation you have been preparing. Which detail would make the largest useful difference? That may be a missing explanation, an unchecked fact or an invitation to someone whose input matters. It is unlikely to be every detail at once.",
            "Make a short list of possible improvements, then choose one with a clear stopping point. Complete it and check whether the work now serves its purpose. If it does, let the next step be sharing or using it, rather than opening another unlimited round of revision.",
            "What would make this useful enough to share?", "sky_full_moon"),
        phase("waning_gibbous", "The waning gibbous Moon", "After Full Moon, more than half of the Moon's visible face remains illuminated while the illuminated portion decreases towards last quarter.",
            "You might use this part of the cycle to notice what an experience has taught you. Reflection does not require making every difficult event worthwhile. Sometimes the useful observation is a practical detail about what helped, what failed or what you would like to do differently.",
            "Choose something recently completed: a meeting, a visit, a task or an attempt at a new habit. Separate the outcome from the process. A good outcome can hide a costly process, and a disappointing outcome can still contain a method worth keeping for another occasion.",
            "Write three lines: what happened, what helped and what you would change next time. Share one useful detail with somebody involved if appropriate. Stop before the review becomes a judgement about your whole ability. You are keeping information for the next attempt.",
            "What would you like to carry into the next attempt?", "moon_last_quarter"),
        phase("last_quarter", "The last-quarter Moon", "At last quarter, half of the Moon's visible face is illuminated. It follows the waning gibbous phase and precedes the waning crescent.",
            "The phase can be a chosen reminder to reconsider what you are maintaining. A plan may have served its purpose, or conditions may have changed. You do not need an astronomical reason to revise it, but a recurring cue can help you remember to ask the question.",
            "Notice one repeated task, expectation or arrangement that feels out of date. Ask who still benefits from it and what would happen if it changed. There may be responsibilities you have not considered. A useful review includes those consequences rather than treating release as automatically good.",
            "Choose one thing to stop, simplify or renegotiate. If someone depends on it, speak with them and plan a transition. If it is entirely yours, try the smaller version for a week. Record whether the change made room for something that matters now.",
            "What are you continuing mainly because you have continued it before?", "moon_waning_crescent"),
        phase("waning_crescent", "The waning crescent", "Before New Moon, a thin portion of the sunlit lunar half is visible. The visible illuminated portion decreases until the New Moon alignment.",
            "An optional reflection for this phase is leaving some room unfilled. A quiet interval does not need to become preparation for your next achievement. The Moon does not require you to rest on schedule; choose a pause that fits your body, responsibilities and circumstances.",
            "Look at the next day and find one optional demand you could remove. It might be an unnecessary errand, an extra revision or an evening spent catching up with information you do not need. Keep any real commitment visible so that the pause does not shift work onto someone else.",
            "Make the space and choose how you want to spend it, including doing very little. If you keep a journal, write one sentence about what feels complete and one about what remains open. An unfinished question can wait without becoming a new task tonight.",
            "Where could you leave a little room unfilled?", "sky_new_moon"),
    )
}
