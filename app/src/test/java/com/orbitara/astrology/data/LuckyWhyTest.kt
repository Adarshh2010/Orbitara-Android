package com.orbitara.astrology.data

import com.orbitara.astrology.data.readables.Readables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LuckyWhyTest {

    @Test
    fun theDaysPlanetExplainsTheColourAndNumber() {
        val friday = LocalDate.of(2026, 10, 23)
        val (title, body) = LuckyWhy.colour("rose", friday)
        assertEquals("Why Rose today", title)
        assertTrue(body, body.startsWith("Friday belongs to Venus") && body.contains("pinks"))
        val (numTitle, numBody) = LuckyWhy.number(7, LocalDate.of(2026, 10, 20))
        assertEquals("Why 7 today", numTitle)
        assertTrue(numBody, numBody.startsWith("Tuesday is Mars's day") && numBody.contains("its number is 9"))
        // Same numbers as dailyHoroscope.js DAY_LORD_EXTRAS, Sunday first.
        assertEquals(listOf(1, 2, 9, 5, 3, 6, 8), (0L..6L).map { LuckyWhy.lordOf(LocalDate.of(2026, 10, 18).plusDays(it)).number })
        (0L..6L).forEach { assertNotNull(Readables.get(LuckyWhy.lordOf(LocalDate.of(2026, 10, 18).plusDays(it)).readableId)) }
    }
}
