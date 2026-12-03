package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MoonHousesTest {
    @Test fun everyHouseHasItsOwnDay() {
        assertEquals(12, (1..12).mapNotNull { MoonHouses.day(it)?.feels }.toSet().size)
        assertNull(MoonHouses.day(0))
        assertNull(MoonHouses.day(13))
    }

    /** The "later" line must agree with the next day: never a sign the Moon does not reach. */
    @Test fun theLaterSignIsTheNextOneAndOnlyOnDaysItChanges() {
        val zone = ZoneId.of("America/New_York")
        val days = WeeklyMoonPlan(LocalDate.of(2026, 12, 1), zone).days(5)
        assertEquals(7, days.size)
        days.zipWithNext().forEach { (a, b) ->
            val later = WeeklyMoonPlan.laterSign(a, zone)
            if (later != null) { assertEquals((a.sign + 1) % 12, later); assertEquals(later, b.sign) }
            if (a.sign == b.sign) assertNull(later)
        }
    }
}
