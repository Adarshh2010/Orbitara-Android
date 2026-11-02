package com.orbitara.astrology.data

import com.orbitara.astrology.data.readables.*
import kotlinx.serialization.json.*
import kotlin.test.*

class PublishedLibraryTest {
    private val body = "A useful article begins with a concrete situation and gives the reader a practical question to consider. ".repeat(5)
    private fun item(id: String = "c_first", title: String = "A fresh article", content: String = body, library: JsonObject? = null) = buildJsonObject {
        put("id", id); put("type", "article"); put("locale", "en"); put("title", title); put("body", content)
        putJsonArray("tags") { add("belonging") }
        if (library != null) putJsonObject("data") { put("library", library) }
    }
    private fun feed(vararg items: JsonObject) = buildJsonObject { put("items", JsonArray(items.toList())) }.toString()
    @Test fun ordinaryPublishedArticlesAppearAndEditsAreSearchableWithoutRestarting() {
        try {
            val initial = PublishedLibraryParser.parse(feed(item()))!!
            assertEquals("editorial_c_first", initial.single().id)
            assertTrue(Readables.replaceEditorial(initial))
            assertNotNull(Readables.get("editorial_c_first"))
            assertTrue(LibraryCatalog.browse("belonging").any { it.id == "editorial_c_first" })
            val revised = PublishedLibraryParser.parse(feed(item(title = "A revised conversation")))!!
            assertTrue(Readables.replaceEditorial(revised))
            assertEquals("A revised conversation", Readables.get("editorial_c_first")!!.title)
            assertTrue(LibraryCatalog.browse("revised conversation").any { it.id == "editorial_c_first" })
            assertTrue(LibraryCatalog.browse("fresh article").none { it.id == "editorial_c_first" })
            assertFalse(Readables.replaceEditorial(revised))
            assertTrue(Readables.replaceEditorial(PublishedLibraryParser.parse("{\"items\":[]}")!!))
            assertNull(Readables.get("editorial_c_first"))
            assertEquals(225, Readables.ids().size)
        } finally { Readables.replaceEditorial(emptyList()) }
    }
    @Test fun structuredMetadataIsBoundedAndSourcesCannotLaunchOtherSchemes() {
        val metadata = buildJsonObject {
            put("kind", "PRACTICE"); put("eyebrow", "A weekly exercise"); put("reflectionPrompt", "What would you like to keep?")
            putJsonArray("topics") { add("work"); add("private") }
            putJsonArray("related") { add("planet_saturn"); add("missing"); add("editorial_c_first") }
            putJsonArray("sections") { add(buildJsonObject { put("heading", "Begin here"); put("body", body) }) }
            putJsonArray("sources") {
                add(buildJsonObject { put("title", "Safe source"); put("url", "https://science.nasa.gov/moon/"); put("scope", "Lunar mechanics") })
                add(buildJsonObject { put("title", "Unsafe"); put("url", "javascript:alert(1)"); put("scope", "Invalid") })
            }
        }
        val page = PublishedLibraryParser.parse(feed(item(content = "", library = metadata)))!!.single()
        assertEquals(Readable.Kind.PRACTICE, page.kind)
        assertEquals(setOf("work"), page.topics)
        assertEquals(1, page.sources.size)
        assertEquals("Begin here", page.sections.first().heading)
        try {
            Readables.replaceEditorial(listOf(page))
            assertEquals(listOf("planet_saturn"), Readables.get(page.id)!!.related)
            val fake = page.copy(id = "planet_sun", title = "Override attempt")
            Readables.replaceEditorial(listOf(fake))
            assertEquals("The Sun", Readables.get("planet_sun")!!.title)
        } finally { Readables.replaceEditorial(emptyList()) }
    }
    @Test fun malformedFeedsAreDistinctFromSuccessfulWithdrawal() {
        assertNull(PublishedLibraryParser.parse("not-json"))
        assertNull(PublishedLibraryParser.parse("{}"))
        assertNull(PublishedLibraryParser.parse("[]"))
        assertNull(PublishedLibraryParser.parse("{\"items\":[null]}"))
        assertNull(PublishedLibraryParser.parse(feed(item(content = "tiny"))))
        assertNull(PublishedLibraryParser.parse(feed(item(id = "../bad"))))
        assertNull(PublishedLibraryParser.parse(" ".repeat(PublishedLibraryParser.MAX_FEED_CHARS + 1)))
        assertTrue(PublishedLibraryParser.parse(feed())!!.isEmpty())
        assertEquals(1, PublishedLibraryParser.parse(feed(item(), item(), item(id = "bad", content = "tiny")))!!.size)
        val hindi = item().toMutableMap().also { it["locale"] = JsonPrimitive("hi") }
        assertTrue(PublishedLibraryParser.parse(feed(JsonObject(hindi)))!!.isEmpty())
    }
}
