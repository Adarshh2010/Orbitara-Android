package com.orbitara.astrology.data

import com.orbitara.astrology.notifications.LoopCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SkyNoticesTest {
    private val planets = listOf("Venus", "Jupiter", "Sun", "Mercury", "Mars", "Saturn")

    @Test fun everyHouseHasNineDifferentLinesThatFitANotification() {
        val all = mutableSetOf<String>()
        for (house in 1..12) for (planet in planets) for (turn in 0L..2L) {
            val n = requireNotNull(SkyNotices.of(planet, house, turn * 6))
            all += n.line
            assertTrue(n.line, LoopCopy.acceptable("$planet is in your ${SkyAhead.ordinal(house)} house", n.line))
            assertTrue(n.ask.endsWith("?"))
        }
        assertEquals(108, all.size)
        assertNull(SkyNotices.of("Venus", 0, 0)); assertNull(SkyNotices.of("Moon", 1, 0))
    }

    @Test fun nobodyReadsTheSameLineTwiceInAWeek() {
        val zone = ZoneId.of("Asia/Kolkata")
        for (rising in 0..11) {
            val lines = (0L until 400L).map { YourSkyToday.notice(rising, LocalDate.of(2026, 12, 3).plusDays(it), zone)!!.line }
            lines.windowed(7).forEach { assertEquals(it.size, it.toSet().size) }
        }
    }

    @Test fun theHouseMatchesTheWeekPage() {
        val zone = ZoneId.of("Asia/Kolkata")
        WeeklyMoonPlan(LocalDate.of(2026, 12, 3), zone).days(5).forEach { assertEquals(it.house, YourSkyToday.house("Moon", 5, it.date, zone)) }
    }

    @Test fun theParagraphSaysTheNameOnlyOnSomeDays() {
        val texts = (0L..3L).map { d ->
            val date = LocalDate.of(2026, 12, 3).plusDays(d)
            YourSkyToday.paragraph(YourSkyToday.notice(3, date, ZoneId.of("UTC"))!!, "Asha", date)
        }
        assertEquals(2, texts.count { "Asha" in it })
        assertTrue(texts.none { "null" in it })
    }
}
