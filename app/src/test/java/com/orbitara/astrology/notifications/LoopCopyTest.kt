package com.orbitara.astrology.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Guarantees for copy that lands on lock screens: nothing private is quoted, nothing
 * pushy or generated-sounding passes, and urgency only appears where it is real.
 */
class LoopCopyTest {

    @Test fun `morning title matches the published headline without extra claims`() {
        val headline = "Ask the question you keep putting off"
        val line = LoopCopy.lines(LoopBeat.GLANCE, facts().copy(headline = headline)).first()
        assertEquals(headline, line.title)
        assertFalse(line.body.contains("your chart"))
    }

    private fun facts(
        question: NotificationSignals.AskedQuestion? = null,
        privateMode: Boolean = false,
        streak: Int = 0,
        person: String? = null,
    ) = LoopCopy.Facts(
        date = LocalDate.of(2026, 10, 8),
        firstName = "Aarav",
        sign = "Leo",
        moonSign = "Scorpio",
        moonChangesSignToday = false,
        person = person,
        streak = streak,
        headline = null,
        hasTodo = false,
        recentQuestion = question,
        openLoop = null,
        eventToday = null,
        eventTomorrow = null,
        daysAway = 0,
        privateMode = privateMode,
    )

    @Test fun `a sensitive question is never quoted back`() {
        val q = NotificationSignals.AskedQuestion("Is my partner cheating on me with someone at work?", "Love", 0L)
        val lines = LoopCopy.lines(LoopBeat.ASK_THREAD, facts(question = q))
        assertTrue(lines.isNotEmpty())
        lines.forEach { assertFalse(it.body.contains("cheating", ignoreCase = true)) }
        val prefill = LoopCopy.prefill(LoopBeat.ASK_THREAD, facts(question = q)).orEmpty()
        assertFalse(prefill.contains("cheating", ignoreCase = true))
    }

    @Test fun `private mode never quotes any question`() {
        val q = NotificationSignals.AskedQuestion("Should I take the job offer in Pune?", "Career", 0L)
        LoopCopy.lines(LoopBeat.ASK_THREAD, facts(question = q, privateMode = true)).forEach {
            assertFalse(it.body.contains("Pune"))
        }
    }

    @Test fun `streak copy only exists for a real streak`() {
        assertTrue(LoopCopy.lines(LoopBeat.STREAK, facts(streak = 1)).isEmpty())
        assertTrue(LoopCopy.lines(LoopBeat.STREAK, facts(streak = 6)).first().title.contains("7"))
    }

    @Test fun `person beat needs a person`() {
        assertTrue(LoopCopy.lines(LoopBeat.PERSON, facts()).isEmpty())
        assertTrue(LoopCopy.lines(LoopBeat.PERSON, facts(person = "Mira")).all { it.title.contains("Mira") })
    }

    @Test fun `every preset line passes its own guard`() {
        val f = facts(question = NotificationSignals.AskedQuestion("When will I get promoted?", "Career", 0L), streak = 12, person = "Mira")
        LoopBeat.entries.forEach { beat ->
            LoopCopy.lines(beat, f).forEach { line ->
                assertTrue("$beat: ${line.title} / ${line.body}", LoopCopy.acceptable(line.title, line.body))
            }
        }
    }

    @Test fun `every everyday bank question makes an acceptable lock screen line`() {
        val bank = com.orbitara.astrology.data.AskQuestionBank
        val topics = bank.topics.filter { !it.isPro }
        topics.flatMap { bank.questions(it, personName = null) }.forEach { q ->
            val lines = LoopCopy.lines(LoopBeat.ASK_THREAD, facts().copy(curiosity = q))
            assertTrue(q, lines.isNotEmpty())
            lines.forEach { assertTrue("${it.title} / ${it.body}", LoopCopy.acceptable(it.title, it.body)) }
            assertEquals(q, LoopCopy.prefill(LoopBeat.ASK_THREAD, facts().copy(curiosity = q)))
        }
    }

    @Test fun `private mode never surfaces the curiosity question`() {
        val f = facts(privateMode = true).copy(curiosity = "When will I buy my own house?")
        LoopCopy.lines(LoopBeat.ASK_THREAD, f).forEach { assertFalse(it.body.contains("house")) }
    }

    @Test fun `guard rejects generated and pushy copy`() {
        assertFalse(LoopCopy.acceptable("Your cosmic energy shifts", "The universe has a message for you today."))
        assertFalse(LoopCopy.acceptable("Don't miss today", "Act now before the window closes."))
        assertFalse(LoopCopy.acceptable("Moon in Scorpio ✨", "Feelings run deep and quiet."))
        assertFalse(LoopCopy.acceptable("Big news!", "Something huge is happening."))
        assertTrue(LoopCopy.acceptable("You and Mira, tonight", "Moon in Scorpio. One thing to say, one to leave unsaid."))
    }

    @Test fun `clip ends on a word with an ellipsis`() {
        assertEquals("one two…", LoopCopy.clip("one two three four", 10))
    }
}
