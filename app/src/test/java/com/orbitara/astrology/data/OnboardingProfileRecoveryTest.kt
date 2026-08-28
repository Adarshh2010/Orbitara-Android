package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingProfileRecoveryTest {

    @Test
    fun `complete onboarding draft can recover a signed in profile`() {
        val draft = UserManager.OnboardingDraft(
            step = 5,
            name = "  Asha   Mehta  ",
            birthDay = 29,
            birthMonth = 2,
            birthYear = "2000",
            birthTime = "08:45",
            birthPlace = "Mumbai, India",
            gender = "",
            professionalStatus = "",
            coreFocus = "Career",
        )

        val profile = with(UserManager) { draft.toCompleteProfileOrNull() }

        assertEquals("Asha Mehta", profile?.name)
        assertEquals(29, profile?.birthDay)
        assertEquals("Career", profile?.coreFocus)
    }

    @Test
    fun `incomplete draft is never promoted into a fake profile`() {
        val draft = UserManager.OnboardingDraft(
            step = 5,
            name = "Asha",
            birthDay = 31,
            birthMonth = 2,
            birthYear = "2000",
            birthTime = "",
            birthPlace = "",
            gender = "",
            professionalStatus = "",
            coreFocus = "",
        )

        assertNull(with(UserManager) { draft.toCompleteProfileOrNull() })
    }
}
