package com.orbitara.astrology.data

import com.orbitara.astrology.reference.ReadingRecordReference as AndroidRecord
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.test.*

class ReadingRecordTest {
    @Test fun mergeMatchesAndroid() {
        val start = LocalDate(2026, 1, 1)
        val rows = (0..180).map { ReadingRecordDay((start + DatePeriod(days = it)).toString(), "Day $it", "Kept words $it") }
        for (seed in 0..99) {
            val existing = rows.shuffled(Random(seed)).take(150)
            val replacement = rows[seed].copy(headline = "Updated", text = "New words")
            for (max in listOf(0, 1, 7, 120)) {
                val actual = ReadingRecordPolicy.merge(existing, replacement, max)
                val reference = AndroidRecord.merge(existing.map { AndroidRecord.Day(it.dateKey, it.headline, it.text) },
                    AndroidRecord.Day(replacement.dateKey, replacement.headline, replacement.text), max)
                assertEquals(reference.map { it.toString() }, actual.map { "Day(dateKey=${it.dateKey}, headline=${it.headline}, text=${it.text})" })
            }
        }
    }

    @Test fun storageContractNeverInventsOrDestroysWords() {
        val first = ReadingRecordDay("2026-10-23", " Original ", " Words exactly as shown. ")
        val initial = assertNotNull(ReadingRecordPolicy.recordJson("[]", Json.encodeToString(first)))
        val kept = Json.decodeFromString<List<ReadingRecordDay>>(initial).single()
        assertEquals("Original", kept.headline)
        assertEquals("Words exactly as shown.", kept.text)
        val blank = ReadingRecordDay("2026-10-24", "Not a reading", "  ")
        assertEquals(listOf(kept), Json.decodeFromString<List<ReadingRecordDay>>(ReadingRecordPolicy.recordJson(initial, Json.encodeToString(blank))!!))
        assertNull(ReadingRecordPolicy.recordJson("{broken", Json.encodeToString(first)))
        assertNull(ReadingRecordPolicy.recordJson("[]", "{}"))
        assertNull(ReadingRecordPolicy.recordJson("[]", Json.encodeToString(first.copy(dateKey = "2026-02-30"))))
        var saved = "[]"
        for (i in 0..150) {
            val day = (LocalDate(2026, 1, 1) + DatePeriod(days = i)).toString()
            saved = ReadingRecordPolicy.recordJson(saved, Json.encodeToString(first.copy(dateKey = day)))!!
        }
        assertEquals(120, Json.decodeFromString<List<ReadingRecordDay>>(saved).size)
    }

    @Test fun calendarWindowsHandleLeapDaysAndYearBoundaries() {
        assertEquals(listOf("2024-03-02", "2024-03-01", "2024-02-29", "2024-02-28", "2024-02-27", "2024-02-26", "2024-02-25"), ReadingRecordPolicy.window("2024-03-02"))
        assertEquals("2025-12-27", ReadingRecordPolicy.window("2026-01-02").last())
        assertEquals("2026-03-03", ReadingRecordPolicy.window("2026-03-09").last())
        for (bad in listOf("2026-02-29", "2026-13-01", "2026-1-1", "", "broken")) {
            assertFalse(ReadingRecordPolicy.validDate(bad)); assertTrue(ReadingRecordPolicy.window(bad).isEmpty())
        }
    }
}
