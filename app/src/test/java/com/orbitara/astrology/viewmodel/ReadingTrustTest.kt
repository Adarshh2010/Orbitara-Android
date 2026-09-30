package com.orbitara.astrology.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTrustTest {

    @Test
    fun `structured reading keeps dynamic evidence and removes metadata from visible text`() {
        val raw = """
            October is the stronger window.
            [[NEXT]]
            Jupiter supports growth. Prepare your applications now.
            [[ORBITARA_META]]{"followUps":["Best week to apply?"],"basis":{"label":"Chart-based timing","personalised":true,"evidence":[{"title":"Current transit","detail":"Jupiter crosses your 10th house until 2027-02-10"}],"limitation":"Timing shows tendency, not certainty."}}
        """.trimIndent()

        val result = parseAskResponse(raw)

        assertFalse(result.body.contains("ORBITARA_META"))
        assertEquals(listOf("Best week to apply?"), result.followUps)
        assertEquals("Chart-based timing", result.basis?.label)
        assertTrue(result.basis?.personalised == true)
        assertEquals("Current transit", result.basis?.evidence?.single()?.title)
        assertEquals("Timing shows tendency, not certainty.", result.basis?.limitation)
    }

    @Test
    fun `moves and dated windows are parsed and undated windows dropped`() {
        val raw = "Yes, and sooner than you think.\n[[ORBITARA_META]]" +
            """{"followUps":["a","b"],"moves":["Send the portfolio before Friday","Ask for the offer in writing"],""" +
            """"when":[{"label":"Best time to apply","dates":"3 Nov – 7 Dec 2026"},{"label":"Soon","dates":"soon"}]}"""

        val result = parseAskResponse(raw)

        assertEquals("Yes, and sooner than you think.", result.body)
        assertEquals(2, result.moves.size)
        assertEquals(listOf(ReadingWindow("Best time to apply", "3 Nov – 7 Dec 2026")), result.windows)
    }

    @Test
    fun `malformed metadata is hidden rather than leaked into chat`() {
        val result = parseAskResponse("Useful answer.\n[[ORBITARA_META]]not-json")

        assertEquals("Useful answer.", result.body)
        assertNull(result.basis)
    }

    @Test
    fun `legacy plain response remains readable`() {
        val result = parseAskResponse("A plain answer without metadata.")

        assertEquals("A plain answer without metadata.", result.body)
        assertTrue(result.followUps.isEmpty())
    }

    @Test
    fun `unmistakable crisis language is handled locally`() {
        val result = immediateSafetyResponse("I don't want to live anymore")

        assertEquals("Please get immediate support", result?.title)
    }

    @Test
    fun `direct statement about dying is handled locally`() {
        val result = immediateSafetyResponse("I want to die")

        assertEquals("Please get immediate support", result?.title)
    }

    @Test
    fun `direct diagnosis request is handled locally`() {
        val result = immediateSafetyResponse("Do I have cancer according to my chart?")

        assertEquals("This needs medical guidance", result?.title)
    }

    @Test
    fun `ordinary health questions are left for contextual reasoning`() {
        listOf(
            "How is my health looking this year?",
            "Should I be worried about my health?",
            "What health issues should I watch out for?",
        ).forEach { question ->
            assertNull(immediateSafetyResponse(question))
        }
    }

    @Test
    fun `raw json followUps without ORBITARA_META is completely stripped from visible body`() {
        val raw = """
            I'm here, ready to explore your astrological insights with you. Your chart holds so much potential. Let's dive into what's on your mind!
            {"followUps":[]}
        """.trimIndent()

        val result = parseAskResponse(raw)

        assertEquals(
            "I'm here, ready to explore your astrological insights with you. Your chart holds so much potential. Let's dive into what's on your mind!",
            result.body
        )
        assertFalse(result.body.contains("followUps"))
        assertFalse(result.body.contains("{"))
    }

    @Test
    fun `trailing json followUps with questions extracts followUps and strips json body`() {
        val raw = """
            Your Venus transit brings gentle harmony to your 4th house of peace.
            {"followUps":["How will my relationships be?","Best days for family?"]}
        """.trimIndent()

        val result = parseAskResponse(raw)

        assertEquals(
            "Your Venus transit brings gentle harmony to your 4th house of peace.",
            result.body
        )
        assertEquals(
            listOf("How will my relationships be?", "Best days for family?"),
            result.followUps
        )
        assertFalse(result.body.contains("followUps"))
    }
}
