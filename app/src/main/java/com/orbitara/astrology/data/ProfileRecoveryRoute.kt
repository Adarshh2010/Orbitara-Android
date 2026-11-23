package com.orbitara.astrology.data

internal enum class ProfileRecoveryRoute { CHART, SETUP, RETRY, MISSING, SIGN_IN }

internal fun profileRecoveryRoute(
    result: ProfileRestoreResult,
    hasOwnedProfile: Boolean,
    canResumeSetup: Boolean,
): ProfileRecoveryRoute = when {
    result == ProfileRestoreResult.ACCOUNT_CHANGED -> ProfileRecoveryRoute.SIGN_IN
    hasOwnedProfile -> ProfileRecoveryRoute.CHART
    result != ProfileRestoreResult.MISSING -> ProfileRecoveryRoute.RETRY
    canResumeSetup -> ProfileRecoveryRoute.SETUP
    else -> ProfileRecoveryRoute.MISSING
}
