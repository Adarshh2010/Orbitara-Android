package com.orbitara.astrology.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LoopNewBeatsTest {

    private fun facts(
        date: LocalDate = LocalDate.of(2026, 10, 22), // a Thursday
        lucky: Pair<String, Int>? = "rose" to 7,
        practice: String? = "Call your mother, your father or a grandparent, just to talk.",
        big: Triple<String?, String?, String?> = Triple("Libra", "Pisces", "Virgo"),
        tension: String? = null,
    ) = LoopCopy.Facts(
        date = date, firstName = "Asha", sign = "Libra", moonSign = "Scorpio",
        moonChangesSignToday = false, person = null, streak = 5, headline = "Say the kind thing first", hasTodo = true,
        recentQuestion = null, openLoop = null, eventToday = null, eventTomorrow = null, daysAway = 0,
        privateMode = false,
        luckyColor = lucky?.first, luckyNumber = lucky?.second, practice = practice,
        bigSun = big.first, bigMoon = big.second, bigRising = big.third, tension = tension,
    )

    @Test fun `every new line is fit for a lock screen`() {
        val days = (0L until 14L).map { LocalDate.of(2026, 10, 19).plusDays(it) }
        val beats = listOf(LoopBeat.GLANCE, LoopBeat.LUCKY, LoopBeat.PRACTICE, LoopBeat.SELF, LoopBeat.READ)
        days.forEach { d ->
            (beats.flatMap { LoopCopy.lines(it, facts(date = d)) } +
                LoopCopy.lines(LoopBeat.TENSE, facts(date = d, tension = "The Moon squares Saturn today: things can feel heavier than they are.")))
                .forEach { line -> assertTrue("${line.title} / ${line.body}", LoopCopy.acceptable(line.title, line.body)) }
        }
    }

    @Test fun `the colour, the practice and the reader's own chart are the hook`() {
        val lucky = LoopCopy.lines(LoopBeat.LUCKY, facts()).first()
        assertEquals("Your colour today: Rose", lucky.title)
        assertTrue(lucky.body, lucky.body.startsWith("Your number is 7. Thursday belongs to Jupiter"))

        val practice = LoopCopy.lines(LoopBeat.PRACTICE, facts()).first()
        assertTrue(practice.body.startsWith("Call your mother"))

        val self = LoopCopy.lines(LoopBeat.SELF, facts()).first()
        assertTrue(self.title, self.title in setOf("Your Moon is in Pisces", "Your Rising sign is Virgo", "You're a Libra Sun"))
        assertTrue(self.body, self.body.startsWith("That's why "))
        // Nine different chart lines across nine days, no repeats.
        val nine = (0L until 9L).map { LoopCopy.lines(LoopBeat.SELF, facts(date = LocalDate.of(2026, 10, 19).plusDays(it))).first().body }
        assertEquals(9, nine.toSet().size)

        val read = LoopCopy.lines(LoopBeat.READ, facts()).first()
        assertEquals("Thursday is Jupiter's day", read.title)
        assertTrue(read.body.startsWith("“Watch the stars"))
        // Sunday reads the reader's own sign.
        assertTrue(LoopCopy.lines(LoopBeat.READ, facts(date = LocalDate.of(2026, 10, 25))).first().title.contains("Libra"))
    }

    @Test fun `nothing is sent without the fact behind it`() {
        assertTrue(LoopCopy.lines(LoopBeat.LUCKY, facts(lucky = null)).isEmpty())
        assertTrue(LoopCopy.lines(LoopBeat.PRACTICE, facts(practice = null)).isEmpty())
        assertTrue(LoopCopy.lines(LoopBeat.SELF, facts(big = Triple(null, null, null))).isEmpty())
        assertTrue(LoopCopy.lines(LoopBeat.TENSE, facts(tension = null)).isEmpty())
    }
}
