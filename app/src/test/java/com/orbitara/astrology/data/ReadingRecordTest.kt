package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingRecordTest {
    private fun day(key: String, text: String = "Reading for $key") = ReadingRecord.Day(key, "Headline", text)

    @Test fun theSameDateIsReplacedNotDuplicated() {
        val merged = ReadingRecord.merge(listOf(day("2026-10-11", "old")), day("2026-10-11", "new"), 10)
        assertEquals(listOf("new"), merged.map { it.text })
    }

    @Test fun daysStayNewestFirstWhateverOrderTheyArrive() {
        val merged = ReadingRecord.merge(listOf(day("2026-10-12"), day("2026-10-09")), day("2026-10-10"), 10)
        assertEquals(listOf("2026-10-12", "2026-10-10", "2026-10-09"), merged.map { it.dateKey })
    }

    @Test fun onlyTheNewestDaysAreKept() {
        val existing = listOf(day("2026-10-12"), day("2026-10-11"))
        val merged = ReadingRecord.merge(existing, day("2026-10-10"), 2)
        assertEquals(listOf("2026-10-12", "2026-10-11"), merged.map { it.dateKey })
    }
}
