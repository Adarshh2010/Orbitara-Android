package com.orbitara.astrology.data

internal object OnboardingProgress {
    const val PAGE_WELCOME = 0
    const val PAGE_BIRTH_DETAILS = 1
    const val PAGE_BIRTH_TIME = 2
    const val PAGE_BIRTH_PLACE = 3
    const val PAGE_FOCUS = 4
    const val PAGE_SKY_ASSEMBLY = 5
    const val PAGE_SIGNUP = 6
    internal const val LEGACY_PAYWALL_CHECKPOINT = 7
    const val PAGE_LIFE_RATING = 8
    const val PAGE_NOTIFICATIONS = 9
    const val PAGE_FINISH = 10
    const val DRAFT_VERSION = 1

    fun aboutStage(draft: UserManager.OnboardingDraft?): Int {
        if (draft == null || draft.name.isBlank()) return 0
        val lastAvailable = if (validDate(draft)) 2 else 1
        return draft.aboutStage.coerceIn(0, lastAvailable)
    }

    private fun validDate(draft: UserManager.OnboardingDraft): Boolean =
        CloudProfileDecoder.validDate(draft.birthYear.trim().toIntOrNull(), draft.birthMonth, draft.birthDay) != null

    fun resume(draft: UserManager.OnboardingDraft?, signedIn: Boolean): Int {
        if (draft == null) return if (signedIn) PAGE_BIRTH_DETAILS else PAGE_WELCOME
        val saved = draft.step.coerceIn(PAGE_BIRTH_DETAILS, PAGE_FINISH)
        if (saved > PAGE_BIRTH_DETAILS && (draft.name.isBlank() || !validDate(draft))) return PAGE_BIRTH_DETAILS
        if (saved > PAGE_BIRTH_PLACE && draft.birthPlace.isBlank()) return PAGE_BIRTH_PLACE

        // Older builds used different page numbers after the chart.
        if (!signedIn || draft.checkpointVersion != DRAFT_VERSION) return saved.coerceAtMost(PAGE_SKY_ASSEMBLY)
        return when (saved) {
            PAGE_SIGNUP, LEGACY_PAYWALL_CHECKPOINT -> PAGE_FINISH
            else -> saved
        }
    }
}
