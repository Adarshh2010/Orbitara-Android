package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyMoonPlanTest {
    private val plan = WeeklyMoonPlan(LocalDate.of(2027, 3, 13), ZoneId.of("America/New_York"))

    @Test fun `noon stays local when the clock changes and the house wraps across Aries`() {
        val sample = listOf(11, 11, 0, 0, 0, 1, 1)
        val offsets = mutableListOf<ZoneOffset>()
        val days = plan.days(0) { noon ->
            assertEquals(12, noon.hour)
            offsets.add(noon.offset)
            sample[noon.dayOfMonth - 13]
        }
        assertEquals(listOf(12, 12, 1, 1, 1, 2, 2), days.map { it.house })
        assertEquals(listOf(ZoneOffset.ofHours(-5), ZoneOffset.ofHours(-4)), offsets.distinct())
        assertEquals(listOf(14, 17, 19), plan.periods(days).map { it.last.date.dayOfMonth })
    }

    @Test fun `a missing placement breaks a range and missing birth time leaves houses blank`() {
        val days = plan.days(null) { noon -> if (noon.dayOfMonth == 15) null else 2 }
        assertEquals(6, days.size)
        assertTrue(days.all { it.house == null })
        assertEquals(listOf(14, 19), plan.periods(days).map { it.last.date.dayOfMonth })
    }

    @Test fun `the real chart engine supplies seven dates and changing Moon placements`() {
        val days = plan.days(5)
        assertEquals((13..19).toList(), days.map { it.date.dayOfMonth })
        assertTrue(plan.periods(days).size >= 3)
        assertTrue(days.all { it.house == SkyAhead.houseOf(it.sign, 5) })
        assertEquals(days.map { it.sign }, plan.days(null).map { it.sign })
    }

    @Test fun `a period draft carries only the shown samples and known house`() {
        val period = WeeklyMoonPlan.Period(
            first = WeeklyMoonPlan.Day(LocalDate.of(2027, 3, 13), 11, 12),
            last = WeeklyMoonPlan.Day(LocalDate.of(2027, 3, 14), 11, 12),
        )
        assertEquals("The Moon is in Pisces (Vedic) in my 12th house from Sat 13 Mar to Sun 14 Mar. The forecast says that part of my chart is about “rest, endings and your inner life”. What could that bring up for me?",
            plan.periodQuestion(period))

        val india = WeeklyMoonPlan(LocalDate.of(2027, 1, 1), ZoneId.of("Asia/Kolkata"))
        val single = WeeklyMoonPlan.Period(WeeklyMoonPlan.Day(india.start, 1, null))
        assertEquals("The Moon is in Taurus (Vedic) on Fri 1 Jan. What could that bring up for me?",
            india.periodQuestion(single))
        assertEquals("This week's forecast highlights “Venus changes signs”. What should I pay attention to from Fri 1 Jan to Thu 7 Jan?",
            india.weekQuestion("Venus changes signs"))
    }
}
