package com.orbitara.astrology.widget

import org.junit.Assert.assertFalse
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
}
