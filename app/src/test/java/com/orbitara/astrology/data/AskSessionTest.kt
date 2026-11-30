package com.orbitara.astrology.data

import com.orbitara.astrology.viewmodel.ChatMessage
import org.junit.Assert.*
import org.junit.Test

class AskSessionTest {
    private val reply = ChatMessage("answer", "cosmos", "Life path 9 is associated with empathy.",
        followUps = listOf("How can I help others without neglecting myself?", "Where could I use my creativity?"))

    @Test fun `recreation keeps the same answer and follow-ups without regeneration`() {
        val session = AskSessionState()
        session.save(mapOf("Astrology" to listOf(reply)))
        session.appendQuestion("What does life path 9 mean?")
        val id = session.id
        repeat(3) {
            session.onActivityCreated(restoringState = true)
            assertEquals(listOf(reply), session.history()["Astrology"])
            assertEquals(id, session.id)
        }
    }

    @Test fun `fresh launch clears all categories and prompt context even in the same process`() {
        val session = AskSessionState()
        session.save(mapOf("Astrology" to listOf(reply), "Love" to listOf(reply)))
        session.appendQuestion("My private question")
        val id = session.id
        session.onActivityCreated(restoringState = false)
        assertTrue(session.history().isEmpty())
        assertEquals("", session.recent())
        assertNotEquals(id, session.id)
    }

    @Test fun `new process or reinstall cannot recover another session's chat`() {
        val old = AskSessionState()
        old.save(mapOf("Astrology" to listOf(reply)))
        val fresh = AskSessionState()
        assertTrue(fresh.history().isEmpty())
        assertNotEquals(old.id, fresh.id)
    }

    @Test fun `Today resumes the latest completed public topic only within this session`() {
        val session = AskSessionState()
        val histories = mapOf("Self" to listOf(reply), "Love" to listOf(reply), "Intimacy" to listOf(reply))
        session.save(histories)
        assertNull(session.resumeCategory.value)
        session.save(histories, completedCategory = "Self")
        session.save(histories, completedCategory = "Love")
        session.save(histories, completedCategory = "Intimacy")
        session.save(histories)
        session.onActivityCreated(restoringState = true)
        assertEquals("Love", session.resumeCategory.value)
        assertEquals(listOf(reply), session.history()["Love"])
        session.save(emptyMap())
        assertNull(session.resumeCategory.value)
        session.save(histories, completedCategory = "Self")
        session.onActivityCreated(restoringState = false)
        assertNull(session.resumeCategory.value)
    }

    @Test fun `saving copies mutable caller collections and account clear removes them`() {
        val session = AskSessionState()
        val suggestions = mutableListOf("Where can I use my creativity?")
        val messages = mutableListOf(reply.copy(followUps = suggestions))
        session.save(mapOf("Astrology" to messages))
        suggestions.clear()
        messages.clear()
        assertEquals(1, session.history()["Astrology"]!!.single().followUps.size)
        session.clear()
        assertTrue(session.history().isEmpty())
    }
}
