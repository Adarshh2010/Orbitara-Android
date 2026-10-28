package com.orbitara.astrology.ui.ask

import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerBlocksTest {
    @Test fun bulletsAndParagraphsAreSeparated() {
        val blocks = answerBlocks(
            "Work picks up after June.\n\n• January to March: Saturn slows things down.\n- April: a call comes.\n2. May: rest.\nFinish what you start.",
        )
        assertEquals(
            listOf(
                AnswerBlock("Work picks up after June.", false),
                AnswerBlock("January to March: Saturn slows things down.", true),
                AnswerBlock("April: a call comes.", true),
                AnswerBlock("May: rest.", true),
                AnswerBlock("Finish what you start.", false),
            ),
            blocks,
        )
    }
}
