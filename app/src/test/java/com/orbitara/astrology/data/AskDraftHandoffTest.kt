package com.orbitara.astrology.data

import com.orbitara.astrology.data.partner.YourPerson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AskDraftHandoffTest {
    @Test
    fun `reflections are single use and bound to the account that opened them`() {
        AskDraftHandoff.clear()
        AskDraftHandoff.offer("reader-a", "Private reflection")
        val first = checkNotNull(AskDraftHandoff.pending.value)
        assertEquals("Growth", first.topic)
        AskDraftHandoff.offer("reader-a", "New reflection")
        val latest = checkNotNull(AskDraftHandoff.pending.value)
        assertNull(AskDraftHandoff.take(first, "reader-a"))
        assertEquals("New reflection", AskDraftHandoff.take(latest, "reader-a"))
        assertNull(AskDraftHandoff.take(latest, "reader-a"))

        AskDraftHandoff.offer("reader-a", "Private reflection")
        assertNull(AskDraftHandoff.take(checkNotNull(AskDraftHandoff.pending.value), "reader-b"))
        assertNull(AskDraftHandoff.pending.value)
        AskDraftHandoff.offer("reader-a", "Private reflection")
        AskDraftHandoff.clear()
        assertNull(AskDraftHandoff.pending.value)
    }

    @Test
    fun `match follow up is an editable Love draft that needs no saved person`() {
        val question = "My Sun sign is Aries and theirs is Libra. Where might we understand each other easily, and what’s one difference worth talking through?"
        AskDraftHandoff.offer("reader", question, topic = "Love")
        val draft = checkNotNull(AskDraftHandoff.pending.value)
        assertEquals("Love", draft.topic)
        assertFalse(AskQuestionBank.isAboutSpecificPerson(question))
        assertEquals(question, AskDraftHandoff.take(draft, "reader"))
    }

    @Test
    fun `saved person draft refers to the saved relationship using their first name`() {
        val saved = YourPerson.Person("Sam Rivera", 6, 11, 1991)
        assertEquals(
            "What stands out in my relationship with Sam right now? Where could we understand each other better?",
            saved.askQuestion,
        )
        assertTrue(AskQuestionBank.isAboutSpecificPerson(saved.askQuestion))
    }

    @Test
    fun `journal excerpt preserves paragraphs and fits client and server limits`() {
        val short = journalReflectionDraft("Line one 🌙\n\nLine two", savedReading = false)
        assertTrue(short.contains("“Line one 🌙\n\nLine two”"))
        val long = journalReflectionDraft("word ".repeat(1_000), savedReading = true)
        assertTrue(long.contains("verified facts"))
        assertEquals(240, Regex("\\bword\\b").findAll(long).count())
        assertTrue(long.contains("word…”"))

        val cluster = "👩🏾‍🚀"
        val unicode = journalReflectionDraft(cluster.repeat(6_000), savedReading = false)
        val excerpt = unicode.substringAfter('“').substringBefore('”').removeSuffix("…")
        assertFalse(excerpt.isEmpty())
        assertEquals(cluster.repeat(excerpt.length / cluster.length), excerpt)
        assertTrue(unicode.length < 6_000)
    }
}
