package com.orbitara.astrology.data

import com.orbitara.astrology.reference.LibraryProgressReference
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.*

class LibraryReadingPolicyTest {
    @Test fun recentWindowMatchesTheActualAndroidSnapshotAndCivilDates() {
        for (day in listOf(-719148L, -1, 0, 100, 20758, 2932896)) {
            val opened = mapOf("first" to day - 15, "edge" to day - 14, "yesterday" to day - 1, "today" to day, "future" to day + 1)
            val expected = LibraryProgressReference.Snapshot(emptySet(), emptySet(), opened, "today").recent(day)
            val actual = Json.decodeFromString<Set<String>>(LibraryReadingPolicy.recentJson(Json.encodeToString(opened), day))
            assertEquals(expected, actual)
            assertEquals(setOf("edge", "yesterday", "today"), actual)
        }
        assertEquals(0, LibraryReadingPolicy.dayNumber("1970-01-01"))
        assertEquals(-1, LibraryReadingPolicy.dayNumber("1969-12-31"))
        assertEquals(19782, LibraryReadingPolicy.dayNumber("2024-02-29"))
        assertNull(LibraryReadingPolicy.dayNumber("2026-02-29"))
        assertNull(LibraryReadingPolicy.dayNumber("not-a-date"))
        assertEquals("[]", LibraryReadingPolicy.recentJson("malformed", 20758))
        assertEquals("[]", LibraryReadingPolicy.recentJson("{}", Long.MIN_VALUE))
    }
}
