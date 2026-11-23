package com.orbitara.astrology.viewmodel

import org.junit.Assert.*
import org.junit.Test

class AskFollowUpsTest {
    @Test fun `deeper reading targets the question paired with the latest completed brief answer`() {
        val question = ChatMessage("question", "user", "  Should I change jobs?  ")
        val firstBeat = ChatMessage("opening", "cosmos", "Start by looking at what drains you.")
        val lastBeat = ChatMessage("closing", "cosmos", "Watch for a concrete offer.")
        val reading = listOf(question, firstBeat, lastBeat)

        assertEquals("Should I change jobs?", questionForDeeperReading(reading, lastBeat.id))
        assertNull(questionForDeeperReading(reading, firstBeat.id))
        assertNull(questionForDeeperReading(reading + question.copy(id = "next"), lastBeat.id))
        assertNull(questionForDeeperReading(reading.dropLast(1) + lastBeat.copy(showTypewriter = true), lastBeat.id))
        assertNull(questionForDeeperReading(reading.dropLast(1) + lastBeat.copy(deepReading = true), lastBeat.id))
        assertNull(questionForDeeperReading(reading.dropLast(1) + lastBeat.copy(type = MessageType.SYSTEM_NOTICE), lastBeat.id))
    }

    @Test fun `fenced model metadata keeps genuine suggestions instead of triggering fallback`() {
        val raw = """
            Your life path 9 is associated with empathy.
            [[ORBITARA_META]]
            ```json
            {"followUps":["How can I help others without neglecting myself?","Where could I use my creativity?"]}
            ```
        """.trimIndent()
        val result = parseAskResponse(raw)
        assertEquals("Your life path 9 is associated with empathy.", result.body)
        assertEquals(2, result.followUps.size)
        assertEquals(result.followUps, AskViewModel().trimFollowUps(result.followUps))
    }

    @Test fun `empty or malformed metadata stays empty`() {
        for (raw in listOf("Thanks!\n[[ORBITARA_META]]{\"followUps\":[]}", "Answer\n[[ORBITARA_META]]broken", "Answer")) {
            assertTrue(AskViewModel().trimFollowUps(parseAskResponse(raw).followUps).isEmpty())
        }
    }

    @Test fun `retired fallback and duplicates are rejected without padding or runaway cards`() {
        val input = listOf("How does my dasha influence this?", "What is the best timing to act?",
            "What hidden lesson is in my chart?", "Where could I use my creativity?",
            " where could i use my creativity? ", "x".repeat(141))
        assertEquals(listOf("Where could I use my creativity?"), AskViewModel().trimFollowUps(input))
    }
}
