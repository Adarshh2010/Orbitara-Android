package com.orbitara.astrology.widget

import com.orbitara.astrology.widget.WidgetPromptManager.FunnelState
import com.orbitara.astrology.widget.WidgetPromptManager.Offer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPromptManagerTest {

    @Test
    fun `does not trigger on initial launches 1, 2, and 3`() {
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(1))
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(2))
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(3))
    }

    @Test
    fun `triggers accurately on exactly the 4th open`() {
        assertTrue(WidgetPromptManager.shouldTriggerPrompt(4))
    }

    @Test
    fun `triggers accurately on subsequent 4th intervals`() {
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(5))
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(6))
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(7))
        assertTrue(WidgetPromptManager.shouldTriggerPrompt(8))
        assertTrue(WidgetPromptManager.shouldTriggerPrompt(12))
        assertTrue(WidgetPromptManager.shouldTriggerPrompt(16))
    }

    @Test
    fun `zero or negative counts never trigger prompt`() {
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(0))
        assertFalse(WidgetPromptManager.shouldTriggerPrompt(-4))
    }

    @Test
    fun `dismiss accurately resets showPrompt state`() {
        WidgetPromptManager.dismiss()
        assertFalse(WidgetPromptManager.showPrompt.value)
    }

    private val freshUser = FunnelState(isPro = false, hasNatalChart = false, questionsRemaining = 3, hasWidget = false)

    @Test
    fun `out of questions shows question packs first`() {
        val out = freshUser.copy(questionsRemaining = 0)
        assertEquals(Offer.QUESTION_PACK, WidgetPromptManager.pickOffer(4, out))
    }

    @Test
    fun `never offers what the reader already owns`() {
        val owner = FunnelState(isPro = true, hasNatalChart = true, questionsRemaining = 0, hasWidget = true)
        for (open in listOf(4, 8, 12, 16, 20)) {
            assertEquals(Offer.COMPATIBILITY, WidgetPromptManager.pickOffer(open, owner))
        }
    }

    @Test
    fun `rotation never repeats the last offer`() {
        var last: Offer? = null
        for (open in (4..80 step 4)) {
            val next = WidgetPromptManager.pickOffer(open, freshUser, last)
            assertNotEquals(last, next)
            last = next
        }
    }

    @Test
    fun `rotation reaches every eligible offer`() {
        val seen = (4..200 step 4).mapNotNull { WidgetPromptManager.pickOffer(it, freshUser) }.toSet()
        assertTrue(seen.containsAll(listOf(Offer.NATAL_PDF, Offer.COMPATIBILITY, Offer.WIDGET, Offer.PRO)))
    }
}
