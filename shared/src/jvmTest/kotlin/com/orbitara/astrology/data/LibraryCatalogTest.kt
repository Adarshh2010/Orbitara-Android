package com.orbitara.astrology.data

import com.orbitara.astrology.data.readables.LibraryCatalog
import com.orbitara.astrology.data.readables.Readable
import com.orbitara.astrology.data.readables.Readables
import kotlin.test.*
import kotlinx.serialization.json.*
import java.io.File

class LibraryCatalogTest {
    @Test fun everyArticleAndPathIsCompleteAndReachable() {
        val pages = LibraryCatalog.all()
        assertEquals(225, pages.size)
        assertEquals(96, pages.count { it.kind == Readable.Kind.PLACEMENT })
        assertEquals(24, pages.count { it.kind == Readable.Kind.GUIDE })
        assertEquals(24, pages.count { it.kind == Readable.Kind.PRACTICE })
        assertEquals(pages.size, pages.map { it.sections.joinToString { s -> s.body } }.distinct().size)
        for (page in pages) {
            assertTrue(page.title.isNotBlank(), page.id)
            assertTrue(page.sections.size >= 4, page.id)
            assertTrue(page.sections.all { it.body.isNotBlank() }, page.id)
            assertTrue(page.related.size >= 3, page.id)
            assertTrue(page.related.distinct().size == page.related.size, page.id)
            page.related.forEach { assertTrue(it != page.id && Readables.get(it) != null, "${page.id} -> $it") }
            assertTrue(page.minutes > 0, page.id)
            page.sources.forEach { assertTrue(it.url.startsWith("https://") && it.scope.isNotBlank(), page.id) }
            if (page.kind in setOf(Readable.Kind.GUIDE, Readable.Kind.PRACTICE, Readable.Kind.PLACEMENT)) assertTrue(page.reflectionPrompt.isNotBlank(), page.id)
        }
        assertEquals(9, LibraryCatalog.paths.size)
        LibraryCatalog.paths.forEach { path ->
            assertTrue(path.ids.size >= 5)
            assertEquals(path.ids.size, path.ids.distinct().size)
            path.ids.forEach { assertNotNull(Readables.get(it), "${path.id} -> $it") }
        }
        assertEquals(pages.size, LibraryCatalog.browse().size)
        val inventory = buildJsonObject {
            put("edition", LibraryCatalog.EDITION)
            put("reads", pages.size)
            put("words", pages.sumOf { page -> page.sections.sumOf { it.body.split(Regex("\\s+")).size } })
            put("paths", LibraryCatalog.paths.size)
            putJsonObject("kinds") { pages.groupingBy { it.kind.name }.eachCount().forEach { (kind, count) -> put(kind, count) } }
            putJsonArray("items") {
                pages.forEach { page -> add(buildJsonObject {
                    put("id", page.id); put("title", page.title); put("kind", page.kind.name)
                    put("minutes", page.minutes)
                    put("words", page.sections.sumOf { it.body.split(Regex("\\s+")).size })
                    putJsonArray("related") { page.related.forEach { add(it) } }
                    putJsonArray("sources") { page.sources.forEach { add(it.url) } }
                }) }
            }
        }
        File("build/library-audit").mkdirs()
        File("build/library-audit/inventory.json").writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), inventory))
        val sourced = buildJsonObject {
            put("reviewedAt", "2026-11-01")
            put("description", "Independent summaries, examples and exercises; sources identify the supported facts or conventions")
            putJsonArray("readings") {
                pages.filter { it.kind == Readable.Kind.REFERENCE }.forEach { page -> add(buildJsonObject {
                    put("id", page.id); put("title", page.title); put("eyebrow", page.eyebrow)
                    putJsonArray("sections") { page.sections.forEach { section -> add(buildJsonObject {
                        section.heading?.let { put("heading", it) }; put("body", section.body)
                    }) } }
                    putJsonArray("sources") { page.sources.forEach { source -> add(buildJsonObject {
                        put("title", source.title); put("url", source.url); put("scope", source.scope)
                    }) } }
                    put("reflectionPrompt", page.reflectionPrompt)
                    putJsonArray("related") { page.related.forEach { add(it) } }
                }) }
            }
        }
        File("build/library-audit/source-backed-readings.json").writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), sourced))
    }

    @Test fun referenceDeskHasTwentyFourAttributedLessonsAndWorkedExamples() {
        val references = LibraryCatalog.all().filter { it.kind == Readable.Kind.REFERENCE }
        assertEquals(24, references.size)
        assertEquals(12, references.count { it.sources.single().url.startsWith("https://science.nasa.gov/") })
        references.forEach { page ->
            assertEquals(4, page.sections.size, page.id)
            assertTrue(page.sources.single().scope.isNotBlank(), page.id)
            assertTrue(page.reflectionPrompt.isNotBlank(), page.id)
            assertTrue(page.sections.sumOf { it.body.split(Regex("\\s+")).size } >= 140, page.id)
            assertNull(page.quote)
        }
        assertEquals("reference_reception", LibraryCatalog.browse("reception", kind = Readable.Kind.REFERENCE).first { it.id == "reference_reception" }.id)
        assertTrue(LibraryCatalog.browse("profections").any { it.id == "reference_profections" })
    }

    @Test fun searchCombinesWordsAliasesSubjectsAndReadingState() {
        assertEquals("placement_venus_taurus", LibraryCatalog.browse("  VENUS Taurus ", kind = Readable.Kind.PLACEMENT).single().id)
        assertTrue(LibraryCatalog.browse("ascendant", kind = Readable.Kind.PLACEMENT).all { it.title.endsWith("Rising") })
        assertEquals(12, LibraryCatalog.browse("ascendant", kind = Readable.Kind.PLACEMENT).size)
        assertTrue(LibraryCatalog.browse("career").isNotEmpty())
        assertTrue(LibraryCatalog.browse("lunar").isNotEmpty())
        assertTrue(LibraryCatalog.browse("qzxqzx").isEmpty())
        assertTrue(LibraryCatalog.browse("     ").size == 225)
        val ids = setOf("practice_boundary", "guide_money_chart")
        assertEquals(ids, LibraryCatalog.browse(shelf = LibraryCatalog.Shelf.SAVED, saved = ids).map { it.id }.toSet())
        assertTrue(LibraryCatalog.browse(shelf = LibraryCatalog.Shelf.SAVED).isEmpty())
        assertEquals(223, LibraryCatalog.browse(shelf = LibraryCatalog.Shelf.UNREAD, completed = ids).size)
        assertEquals("guide_money_chart", LibraryCatalog.browse(subject = "money", shelf = LibraryCatalog.Shelf.SAVED, saved = ids).single().id)
    }

    @Test fun suggestionsRotateAcrossYearsAndRespectHistoryWithoutInventingFacts() {
        val placements = mapOf("Sun" to "Libra", "Moon" to "Aries", "Rising" to "Cancer", "Venus" to "Leo", "Mars" to "Virgo")
        val seen = mutableListOf<Set<String>>()
        repeat(400) { day ->
            val recent = seen.takeLast(14).flatten().toSet()
            val picks = LibraryCatalog.daily(day.toLong(), "work", placements, recent)
            assertEquals(3, picks.size, "$day")
            assertEquals(3, picks.map { it.id }.toSet().size)
            assertTrue(picks.none { it.id in recent }, "$day repeats a recent read")
            picks.forEach { pick ->
                val page = Readables.get(pick.id)!!
                if (page.kind == Readable.Kind.PLACEMENT) assertTrue(pick.id in LibraryCatalog.personal(placements).map { it.id })
            }
            seen += picks.map { it.id }.toSet()
        }
        assertTrue(seen.flatten().distinct().size >= 70)
        val fixed = LibraryCatalog.daily(20_758, "love", placements)
        assertEquals(fixed, LibraryCatalog.daily(20_758, "love", placements))
        assertTrue(LibraryCatalog.daily(20_758, "money", placements).any { it.id != fixed[1].id })
        val exhausted = LibraryCatalog.daily(-20_758, recent = Readables.ids(), completed = Readables.ids())
        assertEquals(3, exhausted.size)
        assertTrue(exhausted.all { Readables.get(it.id)?.kind != Readable.Kind.PLACEMENT })
        assertEquals(3, LibraryCatalog.daily(Long.MIN_VALUE).size)
        assertEquals(3, LibraryCatalog.daily(Long.MAX_VALUE).size)
    }

    @Test fun personalReadsNeverDefaultUnknownSignsToAries() {
        for (body in listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Rising")) {
            assertEquals("placement_${body.lowercase()}_libra", LibraryCatalog.placementId(" $body ", " LIBRA "))
            assertNull(LibraryCatalog.placementId(body, "unknown"))
        }
        assertNull(LibraryCatalog.placementId("Chiron", "Aries"))
        assertNull(LibraryCatalog.placementId(null, null))
        assertTrue(LibraryCatalog.personal(mapOf("Moon" to "unknown", "Rising" to "")).isEmpty())
        assertTrue(LibraryCatalog.daily(20_758).none { it.id.startsWith("placement_") })
    }
}
