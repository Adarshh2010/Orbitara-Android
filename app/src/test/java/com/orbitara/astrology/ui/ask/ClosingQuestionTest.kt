package com.orbitara.astrology.ui.ask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The answer's closing question is set a touch bolder; only it, and only when there is one. */
class ClosingQuestionTest {
    @Test fun splitsTheClosingQuestionFromItsParagraph() {
        assertEquals("Abhi job mat chhodiye. " to "Kya abhi kisi company se baat chal rahi hai?",
            splitClosingQuestion("Abhi job mat chhodiye. Kya abhi kisi company se baat chal rahi hai?"))
        assertEquals("" to "Are you two still in touch?", splitClosingQuestion("Are you two still in touch?"))
        assertNull(splitClosingQuestion("Not before October 2027."))
        assertNull(splitClosingQuestion(""))
    }
}
