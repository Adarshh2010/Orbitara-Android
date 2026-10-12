package com.orbitara.astrology.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyLoopScheduleTest {
    private fun facts(person: String? = null) = LoopCopy.Facts(
        date = LocalDate.of(2026, 10, 12), firstName = "Asha", sign = "Pisces", moonSign = "Scorpio",
        moonChangesSignToday = false, person = person, streak = 5, headline = null, hasTodo = false,
        recentQuestion = null, openLoop = null, eventToday = null, eventTomorrow = null, daysAway = 0,
        privateMode = false,
    )

    @Test fun `three to eight a day, most on Sunday and fewest on Monday`() {
        val week = (0L until 7L).map { LocalDate.of(2026, 10, 12).plusDays(it) } // Monday onwards
        val counts = week.associate { it.dayOfWeek to DailyLoop.weekdayCount(it) }
        assertTrue(counts.values.all { it in 3..8 })
        assertEquals(8, counts[java.time.DayOfWeek.SUNDAY])
        assertEquals(3, counts[java.time.DayOfWeek.MONDAY])
    }

    @Test fun `every ask hook carries the question its tap sends`() {
        val hooks = LoopCopy.lines(LoopBeat.ASK_HOOK, facts())
        assertTrue(hooks.size >= 12)
        assertTrue(hooks.all { !it.ask.isNullOrBlank() && it.ask!!.endsWith("?") })
        assertEquals(hooks.size, hooks.map { it.ask }.toSet().size)
    }

    @Test fun `journal and match have enough variety and personalise with the person`() {
        assertTrue(LoopCopy.lines(LoopBeat.JOURNAL, facts()).size >= 5)
        assertTrue(LoopCopy.lines(LoopBeat.MATCH, facts()).size >= 4)
        assertTrue(LoopCopy.lines(LoopBeat.MATCH, facts(person = "Rohan")).first().title.contains("Rohan"))
    }

    @Test fun `new lines read like a person wrote them`() {
        listOf(LoopBeat.ASK_HOOK, LoopBeat.MATCH, LoopBeat.JOURNAL, LoopBeat.GLANCE).forEach { beat ->
            LoopCopy.lines(beat, facts(person = "Rohan")).forEach { line ->
                assertTrue("$beat: ${line.title} / ${line.body}", LoopCopy.acceptable(line.title, line.body))
            }
        }
    }
}
