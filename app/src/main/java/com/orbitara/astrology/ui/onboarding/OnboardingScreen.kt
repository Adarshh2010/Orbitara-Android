package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.orbitara.astrology.ui.components.CosmicProgressBar
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.UserManager
import androidx.compose.foundation.background
import com.orbitara.astrology.theme.SystemDarkBackground

fun isValidCalendarDate(day: Int, month: Int, year: Int?): Boolean {
    if (day < 1 || month !in 1..12) return false
    val maxDays = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> when {
            year == null -> 29
            year % 400 == 0 -> 29
            year % 100 == 0 -> 28
            year % 4 == 0 -> 29
            else -> 28
        }
        else -> return false
    }
    return day <= maxDays
}

/**
 * Funnel step names, ordered so they sort correctly in a Firebase report.
 *
 * The numeric prefix is the point: Firebase lists screen names alphabetically, so
 * "Welcome" and "Pricing" would otherwise appear in an order that hides where people
 * drop. With 14 steps between install and the paywall, the shape of this drop-off is the
 * most valuable thing the app can learn in its first month.
 */
private fun onboardingStepName(page: Int): String = when (page) {
    0 -> "Onboarding_00_Welcome"
    1 -> "Onboarding_01_BrandStory"
    2 -> "Onboarding_02_BirthDetails"
    3 -> "Onboarding_03_BirthTimePlace"
    4 -> "Onboarding_04_CosmicFocus"
    5 -> "Onboarding_05_ChartBuilding"
    6 -> "Onboarding_06_CosmicFingerprint"
    7 -> "Onboarding_07_Signup"
    8 -> "Onboarding_08_Pricing"
    else -> "Onboarding_Unknown_$page"
}

private const val PROGRESS_STEP_COUNT = 7

/** The signup page index, referenced by the auto-skip and the back handler. */
private const val PAGE_SIGNUP = 7

/** The page to land on when stepping back over an auto-skipped signup. */
private const val PAGE_BEFORE_SIGNUP = 6

@Composable
fun OnboardingScreen(
    onOnboardingComplete: (name: String, day: Int, month: Int, year: String, time: String, place: String, gender: String, profStatus: String, focus: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val totalPages = 9
    val context = androidx.compose.ui.platform.LocalContext.current

    // Any progress from a previous, abandoned run of this funnel.
    //
    // Read once. Every state holder below seeds from it, so a user who left at the paywall —
    // or whose process was reclaimed while they were deciding — resumes where they stopped
    // with their answers intact, instead of retyping a birth time they entered ten screens
    // ago. See UserManager.loadOnboardingDraft for why this is a draft rather than an early
    // profile write.
    val draft = remember { UserManager.loadOnboardingDraft(context) }

    // Clamped into the range this build actually has screens for.
    //
    // The draft's `step` is an index persisted by a *previous* build, and this flow has since
    // been renumbered — HistoryScreen, PastLivesScreen, SurveyProofScreen and PassionScreen used
    // to occupy steps 1-4 and are gone, so every later step shifted down. A draft written before
    // that change restores an index past the end of the `when (page)` below, which matches no
    // branch: the user lands on a blank screen with a progress bar and a back button, and
    // `goToNext` refuses to advance because it is already at the last page. Unrecoverable
    // without clearing app data, and it hits precisely the users who had got furthest.
    //
    // Clamping is the right repair rather than discarding the draft: their answers are still
    // valid, only the cursor is stale, so putting them on the last real step keeps the data and
    // loses nothing but the position.
    var currentPage by rememberSaveable {
        mutableIntStateOf(
            (draft?.step ?: if (AuthManager.isLoggedIn()) UserManager.MIN_RESUMABLE_STEP else 0)
                .coerceIn(0, totalPages - 1)
        )
    }

    // Shared state for birth details & demographics
    var userName by rememberSaveable { mutableStateOf(draft?.name ?: "") }
    var birthDay by rememberSaveable { mutableIntStateOf(draft?.birthDay ?: 0) }
    var birthMonth by rememberSaveable { mutableIntStateOf(draft?.birthMonth ?: 0) }
    var birthYear by rememberSaveable { mutableStateOf(draft?.birthYear ?: "") }
    var birthTime by rememberSaveable { mutableStateOf(draft?.birthTime ?: "") }
    var birthPlace by rememberSaveable { mutableStateOf(draft?.birthPlace ?: "") }
    var professionalStatus by rememberSaveable { mutableStateOf(draft?.professionalStatus ?: "") }
    var coreFocus by rememberSaveable { mutableStateOf(draft?.coreFocus ?: "") }

    // Added gender
    var gender by rememberSaveable { mutableStateOf(draft?.gender ?: "") }

    // Tracks whether the signup auto-skip has fired yet. Without this, back-
    // navigating from the pricing screen re-triggers the skip and traps the user.
    var hasAutoSkippedSignup by rememberSaveable { mutableStateOf(false) }

    val goToNext: () -> Unit = {
        if (currentPage < totalPages - 1) {
            // Logged here rather than on arrival at the next screen, because *completed* and
            // *reached* are different quantities and the gap between them is exactly where a
            // funnel leaks. Fourteen steps previously sat behind nothing but screen_view,
            // which can only report arrivals — so the app could see that people got to the
            // birth-details form and not whether they filled it in.
            AnalyticsManager.logOnboardingStepCompleted(
                stepIndex = currentPage,
                stepName = onboardingStepName(currentPage),
            )
            currentPage += 1
        }
    }

    // Stepping back has to skip the signup page whenever it was auto-skipped — otherwise an
    // already-signed-in user is walked back into a signup form they have no reason to see,
    // and which immediately bounces them forward again.
    val goToPrevious: () -> Unit = {
        // When signup was auto-skipped, back from the paywall jumps over it to the insight the
        // user actually saw. Named constants rather than the literals 12/10 this used to carry:
        // those were correct only for the old thirteen-page order and are exactly the kind of
        // thing a restructure silently breaks.
        val target = if (currentPage == PAGE_SIGNUP + 1 && hasAutoSkippedSignup) {
            PAGE_BEFORE_SIGNUP
        } else {
            currentPage - 1
        }
        if (target >= 0) {
            currentPage = target
        }
    }

    // The signature ground, applied once at the onboarding root so every step inherits it.
    //
    // Put here rather than on each step for two reasons: the individual screens draw their own
    // content over it and would otherwise each need the treatment repeated, and applying it once
    // means the texture does not re-seed or shift as the user moves between steps — it reads as
    // one continuous surface the flow moves across, which is the point.
    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        com.orbitara.astrology.ui.components.StarfieldBackground(modifier = Modifier.fillMaxSize())
        // One screen_view per step. Keyed on currentPage so it fires on forward and back
        // navigation but not on recomposition — a step re-entered after a back tap is a
        // real second view, whereas a recomposition is not.
        LaunchedEffect(currentPage) {
            AnalyticsManager.logScreenView(onboardingStepName(currentPage), "Onboarding")
        }

        // Checkpoint on every step change.
        //
        // Keyed on the collected values as well as the page, because a screen can revise a
        // field without advancing — BirthTimePlaceScreen reports the time and place as the
        // user edits them. Keying on the page alone would checkpoint the values as they were
        // when the page opened, which is the version with the fields still empty.
        //
        // Not written past the last data-collection step: once the user is at signup or the
        // paywall there is nothing further to capture, and re-writing on those transitions
        // is a pointless encrypted-prefs commit.
        LaunchedEffect(
            currentPage, userName, birthDay, birthMonth, birthYear,
            birthTime, birthPlace, gender, professionalStatus, coreFocus
        ) {
            if (currentPage >= UserManager.MIN_RESUMABLE_STEP) {
                UserManager.saveOnboardingDraft(
                    context,
                    UserManager.OnboardingDraft(
                        step = currentPage,
                        name = userName,
                        birthDay = birthDay,
                        birthMonth = birthMonth,
                        birthYear = birthYear,
                        birthTime = birthTime,
                        birthPlace = birthPlace,
                        gender = gender,
                        professionalStatus = professionalStatus,
                        coreFocus = coreFocus,
                    )
                )
            }
        }

        // System back moves one onboarding step instead of leaving the flow. Without
        // this, back on any step pops the whole Onboarding entry off the nav backstack
        // and the user loses every answer they have given so far.
        androidx.activity.compose.BackHandler(enabled = currentPage > 0) {
            goToPrevious()
        }

        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                val forward = targetState > initialState
                if (forward) {
                    (slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { it } +
                        fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { -it / 3 } +
                        fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { -it } +
                        fadeIn(tween(260))) togetherWith
                    (slideOutHorizontally(tween(360, easing = FastOutSlowInEasing)) { it / 3 } +
                        fadeOut(tween(180)))
                }
            },
            modifier = Modifier.fillMaxSize(),
            label = "onboarding_transition"
        ) { page ->
            when (page) {
                0 -> WelcomeScreen(onNext = goToNext, onLoginClick = onLoginClick)
                1 -> BrandStoryScreen(onNext = goToNext)
                2 -> BirthDetailsScreen(
                    onNext = goToNext,
                    onDetailsCollected = { name, day, month, year, time, place ->
                        userName = name
                        birthDay = day
                        birthMonth = month
                        birthYear = year
                        birthTime = time
                        birthPlace = place
                    },
                )
                3 -> BirthTimePlaceScreen(
                    onNext = goToNext,
                    onTimePlaceCollected = { time, place ->
                        birthTime = time
                        birthPlace = place
                    }
                )
                4 -> CosmicFocusScreen(
                    onNext = goToNext,
                    onFocusSelected = { coreFocus = it }
                )
                5 -> CosmicProfileBuildingScreen(
                    onNext = goToNext,
                    userName = userName,
                    birthDay = birthDay,
                    birthMonth = birthMonth,
                    birthYear = birthYear,
                    birthTime = birthTime,
                    birthPlace = birthPlace,
                )
                6 -> CosmicFingerprintScreen(
                    onNext = goToNext,
                    birthDay = birthDay,
                    birthMonth = birthMonth,
                    userName = userName
                )
                PAGE_SIGNUP -> {
                    if (AuthManager.isLoggedIn() && !hasAutoSkippedSignup) {
                        LaunchedEffect(Unit) {
                            hasAutoSkippedSignup = true
                            goToNext()
                        }
                    } else {
                        com.orbitara.astrology.ui.auth.SignupScreen(onSignupSuccess = goToNext)
                    }
                }
                PAGE_SIGNUP + 1 -> PricingScreen(
                    onComplete = {
                        onOnboardingComplete(
                            userName, birthDay, birthMonth,
                            birthYear, birthTime, birthPlace,
                            gender,
                            professionalStatus, coreFocus
                        )
                        AnalyticsManager.logOnboardingCompleted(resumedFromDraft = draft != null)
                        UserManager.clearOnboardingDraft(context)
                    },
                )
            }
        }

        // Progress indicator and Back button.
        AnimatedVisibility(
            visible = currentPage in 2..PROGRESS_STEP_COUNT - 1 && currentPage != 5,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.IconButton(
                    onClick = goToPrevious,
                    modifier = Modifier.size(36.dp)
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = com.orbitara.astrology.theme.LabelSecondary
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    val stepNumber = (currentPage - 1).coerceIn(1, PROGRESS_STEP_COUNT - 1)
                    val totalDisplaySteps = PROGRESS_STEP_COUNT - 1
                    CosmicProgressBar(
                        currentPage = stepNumber - 1,
                        totalPages = totalDisplaySteps,
                        statusText = "Step $stepNumber of $totalDisplaySteps",
                    )
                }
                Spacer(modifier = Modifier.size(36.dp))
            }
        }
    }
}
