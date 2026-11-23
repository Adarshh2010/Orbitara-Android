package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

class SkyAheadTest {

    private fun ms(y: Int, m: Int, d: Int) = LocalDate(y, m, d).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()

    @Test
    fun housesCountWholeSignsFromTheRisingSign() {
        assertEquals(1, SkyAhead.houseOf(4, 4))
        assertEquals(7, SkyAhead.houseOf(10, 4))
        assertEquals(12, SkyAhead.houseOf(3, 4))
        assertNull(SkyAhead.houseOf(3, null))
    }

    @Test
    fun ordinalsReadNaturally() {
        assertEquals("1st", SkyAhead.ordinal(1))
        assertEquals("2nd", SkyAhead.ordinal(2))
        assertEquals("3rd", SkyAhead.ordinal(3))
        assertEquals("11th", SkyAhead.ordinal(11))
        assertEquals("12th", SkyAhead.ordinal(12))
    }

    @Test
    fun aMonthHasTwoOrThreeLunationsInDateOrder() {
        val moons = SkyAhead.items(0, ms(2027, 1, 1), 30, planets = emptyList(), timeZone = TimeZone.UTC)
        assertTrue(moons.size in 2..3, "got ${moons.size}")
        assertTrue(moons.zipWithNext().all { (a, b) -> a.on <= b.on })
        assertTrue(moons.any { it.kind == SkyAhead.Kind.NEW_MOON })
        assertTrue(moons.any { it.kind == SkyAhead.Kind.FULL_MOON })
    }

    @Test
    fun newMoonOf7January2027IsFound() {
        // Published New Moon: 7 January 2027, 20:24 UTC.
        val moons = SkyAhead.items(0, ms(2027, 1, 1), 10, planets = emptyList(), timeZone = TimeZone.UTC)
        val newMoon = moons.first { it.kind == SkyAhead.Kind.NEW_MOON }
        assertEquals(LocalDate(2027, 1, 7), newMoon.on)
    }

    @Test
    fun theSunChangesSignAboutOnceAMonth() {
        val sun = SkyAhead.items(0, ms(2027, 1, 1), 365, planets = listOf("Sun"), includeMoons = false, timeZone = TimeZone.UTC)
        assertEquals(12, sun.size)
        // Sidereal Sun enters Capricorn around 14 January.
        val capricorn = sun.first { it.signName == "Capricorn" }
        assertTrue(capricorn.on.dayOfMonth in 13..16, "got ${capricorn.on}")
    }

    @Test
    fun withoutARisingSignItemsAskForTheBirthTime() {
        val week = SkyAhead.items(null, ms(2027, 1, 1), 30, timeZone = TimeZone.UTC)
        assertTrue(week.isNotEmpty())
        assertTrue(week.all { it.needsBirthTime && it.house == null })
        val ingress = week.first { it.kind == SkyAhead.Kind.INGRESS }
        assertTrue(ingress.body.contains("birth time"))
    }

    @Test
    fun withARisingSignTitlesNameTheHouse() {
        val items = SkyAhead.items(4, ms(2027, 1, 1), 30, timeZone = TimeZone.UTC)
        assertTrue(items.all { it.house != null && it.title.contains("house") })
    }

    @Test
    fun aheadCoversJupiterOrSaturnAndHasNoMoons() {
        val ahead = SkyAhead.ahead(0, ms(2027, 1, 1), TimeZone.UTC)
        assertTrue(ahead.any { it.planet == "Jupiter" || it.planet == "Saturn" })
        assertTrue(ahead.none { it.isMoon })
    }

    @Test
    fun theWeekAlwaysHasAPracticeAndAPrompt() {
        for (day in 1..28 step 3) {
            val week = SkyAhead.week(2, ms(2027, 2, day), TimeZone.UTC)
            assertTrue(week.lines.isNotEmpty())
            assertTrue(week.practice.isNotBlank())
            assertTrue(week.prompt.endsWith("?"))
            assertTrue(week.practicePage == "orba" || week.practicePage == "sound")
        }
    }

    @Test
    fun theNextRitualIsWithinAMonth() {
        val ritual = SkyAhead.nextRitual(6, ms(2027, 3, 10), TimeZone.UTC)!!
        assertEquals(3, ritual.steps.size)
        assertTrue(ritual.item.isMoon)
        assertTrue(ritual.item.on <= LocalDate(2027, 4, 11))
    }
}
