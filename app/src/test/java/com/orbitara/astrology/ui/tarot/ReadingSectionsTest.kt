package com.orbitara.astrology.ui.tarot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for the tarot reading parser.
 *
 * The property that matters most is not that the headings are found — it is that **no text is
 * ever lost**. The parser sits between a paid, non-reproducible model response and the screen, so
 * a branch that silently dropped an unrecognised paragraph would truncate a reading the user
 * spent a question on, with no error and no way to recover it. Several tests below exist only to
 * assert that every character of the input survives.
 */
class ReadingSectionsTest {

    private fun joined(sections: List<ReadingSection>): String =
        sections.joinToString(" ") { it.body }

    @Test
    fun `a three card spread splits into its four labelled sections`() {
        val raw = """
            Past: You were holding a position that had already stopped paying you.
            Present: The Eight of Cups sits on your Saturn return.
            Future: A direction, not a promise.
            Together: The sequence is about leaving well rather than leaving fast.
        """.trimIndent()

        val sections = parseReadingSections(raw)

        assertEquals(4, sections.size)
        assertEquals(listOf("Past", "Present", "Future", "Together"), sections.map { it.label })
        assertTrue(sections[0].body.startsWith("You were holding"))
        assertTrue(sections[3].body.startsWith("The sequence is about"))
    }

    @Test
    fun `a single card reading with no labels is one prose section`() {
        val raw = "The Hermit asks for a week of fewer inputs. Cancel one thing you agreed to."

        val sections = parseReadingSections(raw)

        assertEquals(1, sections.size)
        assertNull(sections.single().label)
        assertEquals(raw, sections.single().body)
    }

    @Test
    fun `blank input produces no sections`() {
        assertTrue(parseReadingSections("").isEmpty())
        assertTrue(parseReadingSections("   \n  ").isEmpty())
    }

    /**
     * A model that writes an introduction before the first heading must not lose it.
     *
     * This is the case a naive `substringAfter("Past:")` implementation drops, and it is the most
     * likely deviation from the requested format.
     */
    @Test
    fun `prose before the first heading is kept as an unlabelled section`() {
        val raw = "Three cards, and they read as one movement.\n" +
            "Past: A decision made under pressure.\n" +
            "Present: The cost of it, now visible.\n" +
            "Future: Room, if you take it.\n" +
            "Together: Repair, not rescue."

        val sections = parseReadingSections(raw)

        assertEquals(5, sections.size)
        assertNull(sections.first().label)
        assertEquals("Three cards, and they read as one movement.", sections.first().body)
        assertTrue(joined(sections).contains("read as one movement"))
        assertTrue(joined(sections).contains("Repair, not rescue"))
    }

    /**
     * The word "present" inside a sentence is not a heading.
     *
     * Matching on the bare word would split a reading mid-sentence and attribute the remainder to
     * a position it does not belong to. The parser requires the colon *and* the start of a line.
     */
    @Test
    fun `a label word inside a sentence does not start a section`() {
        val raw = "Past: What is present in your chart now was set up years ago."

        val sections = parseReadingSections(raw)

        assertEquals(1, sections.size)
        assertEquals("Past", sections.single().label)
        assertTrue(sections.single().body.contains("what is present", ignoreCase = true))
    }

    @Test
    fun `a partial spread keeps only the headings that appear`() {
        val raw = "Present: Where you are.\nFuture: Where this points."

        val sections = parseReadingSections(raw)

        assertEquals(listOf("Present", "Future"), sections.map { it.label })
    }

    /** No input, however malformed, may lose text. */
    @Test
    fun `all input text survives parsing`() {
        val inputs = listOf(
            "Past: a\nPresent: b\nFuture: c\nTogether: d",
            "intro\nPast: a",
            "no labels at all here",
            "Together: only the synthesis",
            "Past:\nPresent: b",
        )

        inputs.forEach { raw ->
            val recovered = joined(parseReadingSections(raw))
            // Every non-label word in the source must appear in the output.
            raw.lines()
                .map { it.substringAfter(':', it).trim() }
                .filter { it.isNotEmpty() }
                .forEach { fragment ->
                    assertTrue(
                        "Parsing '$raw' lost the fragment '$fragment'",
                        recovered.contains(fragment),
                    )
                }
        }
    }
}
