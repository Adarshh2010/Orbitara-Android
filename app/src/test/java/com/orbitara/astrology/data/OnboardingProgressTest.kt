package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingProgressTest {
    private val draft = UserManager.OnboardingDraft(
        step = OnboardingProgress.PAGE_SIGNUP,
        name = "Asha",
        birthDay = 18,
        birthMonth = 7,
        birthYear = "1992",
        birthTime = "",
        birthPlace = "Delhi",
        gender = "Female",
        professionalStatus = "",
        coreFocus = "Love",
        selfRating = 4,
        checkpointVersion = OnboardingProgress.DRAFT_VERSION,
    )

    @Test fun `a signed-in account completes onboarding after the chart and signup`() {
        assertEquals(OnboardingProgress.PAGE_FINISH, OnboardingProgress.resume(draft, signedIn = true))
        assertEquals(OnboardingProgress.PAGE_FINISH,
            OnboardingProgress.resume(draft.copy(step = OnboardingProgress.LEGACY_PAYWALL_CHECKPOINT), signedIn = true))
        assertEquals(OnboardingProgress.PAGE_FINISH,
            OnboardingProgress.resume(draft.copy(step = OnboardingProgress.PAGE_FINISH), signedIn = true))
        assertEquals(OnboardingProgress.PAGE_LIFE_RATING,
            OnboardingProgress.resume(draft.copy(step = OnboardingProgress.PAGE_LIFE_RATING), signedIn = true))
        assertEquals(OnboardingProgress.PAGE_NOTIFICATIONS,
            OnboardingProgress.resume(draft.copy(step = OnboardingProgress.PAGE_NOTIFICATIONS), signedIn = true))
    }

    @Test fun `guest and older checkpoints review the chart before continuing`() {
        assertEquals(OnboardingProgress.PAGE_SKY_ASSEMBLY, OnboardingProgress.resume(draft, signedIn = false))
        assertEquals(OnboardingProgress.PAGE_SKY_ASSEMBLY,
            OnboardingProgress.resume(draft.copy(step = OnboardingProgress.PAGE_FINISH), signedIn = false))
        assertEquals(OnboardingProgress.PAGE_SKY_ASSEMBLY,
            OnboardingProgress.resume(draft.copy(checkpointVersion = 0), signedIn = true))
    }

    @Test fun `a saved checkpoint cannot skip missing required details`() {
        val later = draft.copy(step = OnboardingProgress.PAGE_NOTIFICATIONS)
        assertEquals(OnboardingProgress.PAGE_BIRTH_DETAILS, OnboardingProgress.resume(later.copy(birthMonth = 13), signedIn = true))
        assertEquals(OnboardingProgress.PAGE_BIRTH_PLACE, OnboardingProgress.resume(later.copy(birthPlace = ""), signedIn = true))
        val finish = draft.copy(step = OnboardingProgress.PAGE_FINISH)
        assertEquals(OnboardingProgress.PAGE_BIRTH_PLACE, OnboardingProgress.resume(finish.copy(birthPlace = ""), signedIn = true))
        assertEquals(OnboardingProgress.PAGE_NOTIFICATIONS, OnboardingProgress.resume(later.copy(birthTime = ""), signedIn = true))
    }

    @Test fun `resume returns to the saved birth question with its required answers`() {
        assertEquals(2, OnboardingProgress.aboutStage(draft.copy(aboutStage = 2)))
        assertEquals(1, OnboardingProgress.aboutStage(draft.copy(aboutStage = 2, birthYear = "")))
        assertEquals(0, OnboardingProgress.aboutStage(draft.copy(aboutStage = 2, name = "")))
    }

    @Test fun `finishing a resumed draft keeps the rating and accepts an unknown birth time`() {
        val profile = with(UserManager) { draft.toCompleteProfileOrNull() }
        assertEquals(4, profile?.lifeScore)
        assertEquals("", profile?.birthTime)
        assertEquals("Delhi", profile?.birthPlace)
    }
}
