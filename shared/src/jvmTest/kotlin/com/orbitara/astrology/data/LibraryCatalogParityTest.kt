package com.orbitara.astrology.data

import com.orbitara.astrology.data.readables.LibraryCatalog
import com.orbitara.astrology.data.readables.Readable
import com.orbitara.astrology.reference.readables.LibraryCatalog as AndroidCatalog
import com.orbitara.astrology.reference.readables.Readable as AndroidReadable
import kotlin.test.*

class LibraryCatalogParityTest {
    @Test fun nativeLibrarySearchUsesCurrentAndroidWordsAliasesAndFilters() {
        assertEquals(AndroidCatalog.all().map { it.id }, LibraryCatalog.all().map { it.id })
        val saved = setOf("placement_venus_libra", "practice_workload", "unknown-page")
        val completed = setOf("planet_moon", "guide_birth_time")
        for (query in listOf("", "moon", "venus needs", "ASCENDANT", "career", "workload", "new moon", "money", "not_a_word_f41e", "हिन्दी")) {
            for (subject in listOf("", "self", "love", "work", "money", "mind", "path", "unknown")) {
                for (kind in listOf(null) + Readable.Kind.entries) {
                    for (shelf in LibraryCatalog.Shelf.entries) {
                        val expected = AndroidCatalog.browse(query, subject,
                            kind?.let { AndroidReadable.Kind.valueOf(it.name) }, AndroidCatalog.Shelf.valueOf(shelf.name), saved, completed).map { it.id }
                        assertEquals(expected, LibraryCatalog.browse(query, subject, kind, shelf, saved, completed).map { it.id }, "$query / $subject / $kind / $shelf")
                    }
                }
            }
        }
        assertTrue(LibraryCatalog.browse("ASCENDANT").isNotEmpty())
        assertTrue(LibraryCatalog.browse("not_a_word_f41e").isEmpty())
        assertTrue(LibraryCatalog.all().any { it.kind == Readable.Kind.PLACEMENT })
        assertTrue(LibraryCatalog.all().any { it.kind == Readable.Kind.PRACTICE })
        assertTrue(LibraryCatalog.all().any { it.kind == Readable.Kind.GUIDE })
    }
}
