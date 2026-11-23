package com.orbitara.astrology.ui.explore

import com.orbitara.astrology.ui.void_.VoidViewModel
import org.junit.Assert.*
import org.junit.Test

class WellnessSessionTest {
    @Test fun `Orba counts the foreground minute and consumes the draft once`() {
        val session = VoidViewModel { true }
        session.thoughtText = "  A difficult conversation  "
        assertFalse(session.beginExperience(0))
        session.setForeground(true)
        assertTrue(session.beginExperience(0))
        assertNull(session.takePrompt())

        session.tick(100)
        session.setForeground(false)
        session.tick(30_000)
        assertEquals(100f / 60_000, session.progress, .0001f)
        session.setForeground(true)
        session.tick(50_000)
        session.tick(55_000)
        assertEquals(200f / 60_000, session.progress, .0001f)
        repeat(598) { minuteFrame -> session.tick(55_100L + minuteFrame * 100L) }

        assertEquals(VoidViewModel.Phase.COMPLETE, session.phase)
        assertTrue(session.takePrompt()!!.contains("\n\nA difficult conversation\n\n"))
        assertNull(session.takePrompt())
        assertTrue(session.thoughtText.isEmpty())
    }

    @Test fun `an account change makes the old thought inaccessible and close erases it`() {
        var current = true
        val session = VoidViewModel { current }
        session.thoughtText = "Private thought"
        current = false
        assertEquals(VoidViewModel.Phase.CLOSED, session.phase)
        assertTrue(session.thoughtText.isEmpty())
        session.tick(100)
        current = true
        assertEquals(VoidViewModel.Phase.CLOSED, session.phase)
        assertTrue(session.thoughtText.isEmpty())
        assertNull(session.takePrompt())
    }

    @Test fun `the thought limit keeps whole characters`() {
        val session = VoidViewModel { true }
        val character = "a\u0301"
        session.thoughtText = character.repeat(401)
        assertEquals(character.repeat(400), session.thoughtText)
    }

    @Test fun `the sleep timer counts time played and preserves the separate breathing rhythm`() {
        val initial = SanctuaryTime(299_900, 15_900)
        assertEquals(SanctuaryTime(300_000, 0), initial.advance(1000, timerMinutes = 5))
        assertEquals(initial, initial.advance(-100, timerMinutes = 5))
        val afterTimerEdit = SanctuaryTime(0, 2_900).advance(1_200, timerMinutes = 0)
        assertEquals(1_200L, afterTimerEdit.elapsedMillis)
        assertEquals(4_100L, afterTimerEdit.breathMillis)
    }
}
