package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.UserManager
import androidx.compose.foundation.background
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SystemDarkBackground

import com.orbitara.astrology.ui.onboarding.cinematic.CelestialEnvironment
import com.orbitara.astrology.ui.onboarding.cinematic.LocalCinematicOnboarding
import com.orbitara.astrology.ui.onboarding.cinematic.OrbitalProgress
import com.orbitara.astrology.ui.onboarding.cinematic.cinematicStepTransform
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.ui.components.OrbitaraIcons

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
 * drop. The shortened flow now measures only steps where the user makes progress.
 */
private fun onboardingStepName(page: Int): String = when (page) {
    0 -> "Onboarding_00_Welcome"
    1 -> "Onboarding_01_BirthDetails"
    2 -> "Onboarding_02_BirthTime"
    3 -> "Onboarding_03_BirthPlace"
    4 -> "Onboarding_04_CosmicFocus"
    5 -> "Onboarding_05_ChartBuilding"
    6 -> "Onboarding_06_Signup"
    7 -> "Onboarding_07_DestinyBlueprintPaywall"
    8 -> "Onboarding_08_LifeRating"
    9 -> "Onboarding_09_Notifications"
    else -> "Onboarding_Unknown_$page"
}

private const val PROFILE_INPUT_STEP_COUNT = 5

/**
 * Sign-up comes before the paywall.
 *
 * The paywall used to come first, so a purchase was made before the account existed and
 * RevenueCat attached it to an anonymous id that had to be merged later — the path where
 * "I paid and nothing unlocked" tickets come from. The chart reveal on the step before
 * sign-up is the moment of value; sign-up saves that chart, and the offer follows it.
 */
private const val PAGE_DESTINY_PAYWALL = 7

/** The birth place step. Compulsory: nothing after it runs without a resolved place. */
private const val PAGE_BIRTH_PLACE = 3

/** The signup page index, referenced by the auto-skip and the back handler. */
private const val PAGE_SIGNUP = 6

/**
 * The chart-building step: the moment the user's sky finishes assembling.
 *
 * Five light steps lead here (welcome, you, time, place, focus) and nothing else stands in
 * front of it: no testimonials, no rating. This is the "aha" — the first thing of value — and
 * everything that asks something of the user (account, payment) comes after it.
 */
private const val PAGE_SKY_ASSEMBLY = 5

/**
 * "Where is your life right now?" — asked after the offer, not before it.
 *
 * Before the chart it reads as a survey standing between the user and the thing they came for.
 * After it, it is a personal question from an app that has just shown it understands them, and
 * the answer tunes the tone of every reading that follows.
 */
private const val PAGE_LIFE_RATING = 8

/** Last: one reason to allow notifications and a switch. Skipped when Android needs no ask. */
private const val PAGE_NOTIFICATIONS = 9


/** Pages that show the progress bar: the four questions between welcome and the chart. */
private val PROGRESS_PAGES = 1..4

@Composable
fun OnboardingScreen(
    onOnboardingComplete: (name: String, day: Int, month: Int, year: String, time: String, place: String, gender: String, profStatus: String, focus: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // No "when should your reading arrive" step: the reading time is learned from when the reader
    // opens the app. The last page only asks to allow notifications, and only if Android needs it.
    val totalPages = 10
    val context = androidx.compose.ui.platform.LocalContext.current

    // Any progress from a previous, abandoned run of this funnel.
    val draft = remember { UserManager.loadOnboardingDraft(context) }

    var currentPage by rememberSaveable {
        mutableIntStateOf(
            // A resumed draft never lands past the chart. Anyone who left after it (or a draft
            // written by an older build with different page numbers) sees their chart again,
            // which is the right place to pick the story back up.
            (draft?.step?.coerceAtMost(PAGE_SKY_ASSEMBLY)
                ?: if (AuthManager.isLoggedIn()) UserManager.MIN_RESUMABLE_STEP else 0)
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

    // -1 means unanswered. A resumed draft restores the number the user actually chose; a first
    // run falls through to the screen's own default rather than pretending 7 was an answer.
    var selfRating by rememberSaveable {
        mutableIntStateOf(draft?.selfRating?.takeIf { it in 0..10 } ?: -1)
    }

    // Added gender
    var gender by rememberSaveable { mutableStateOf(draft?.gender ?: "") }

    var lastNavTime by remember { mutableLongStateOf(0L) }

    // Bumped on every forward step; the celestial world answers each Continue with a pulse.
    var worldImpulse by remember { mutableIntStateOf(0) }
    val reduceMotion = LocalMotionPreferences.current.reduceMotion

    val goToNext: () -> Unit = {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastNavTime >= 350L && currentPage < totalPages - 1) {
            lastNavTime = now
            AnalyticsManager.logOnboardingStepCompleted(
                stepIndex = currentPage,
                stepName = onboardingStepName(currentPage),
            )
            currentPage += 1
            worldImpulse += 1
        }
    }

    val goToPrevious: () -> Unit = {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastNavTime >= 250L && currentPage > 0) {
            lastNavTime = now
            // Back from the paywall skips the sign-up step once signed in; that step would
            // immediately auto-advance and bounce the user straight back to the paywall.
            currentPage = if (currentPage - 1 == PAGE_SIGNUP && AuthManager.isLoggedIn()) {
                PAGE_SIGNUP - 1
            } else {
                currentPage - 1
            }
        }
    }

    val finishOnboarding: () -> Unit = {
        val existing = UserManager.loadProfile(context)
        // Always kept: the rating is now asked after sign-up, when a profile may already exist.
        UserManager.saveLifeScore(context, selfRating)
        // Set before navigating so the first MainScreen composition opens on Ask.
        UserManager.markLandInAsk(context)
        if (existing == null) {
            onOnboardingComplete(
                userName, birthDay, birthMonth,
                birthYear, birthTime, birthPlace,
                gender, professionalStatus, coreFocus,
            )
        } else {
            onOnboardingComplete(
                existing.name, existing.birthDay, existing.birthMonth,
                existing.birthYear, existing.birthTime, existing.birthPlace,
                existing.gender, existing.professionalStatus, existing.coreFocus,
            )
        }
        AnalyticsManager.logOnboardingCompleted(resumedFromDraft = draft != null)
        UserManager.clearOnboardingDraft(context)
    }

    // The signature ground, applied once at the onboarding root so every step inherits it.
    //
    // Put here rather than on each step for two reasons: the individual screens draw their own
    // content over it and would otherwise each need the treatment repeated, and applying it once
    // means the texture does not re-seed or shift as the user moves between steps — it reads as
    // one continuous surface the flow moves across, which is the point.
    Box(modifier = modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        // One continuous sky for the whole journey. It is never re-created between steps: the
        // camera moves through it as currentPage changes.
        // The same sky as every other screen of the app, so onboarding is recognisably Orbitara:
        // the engraved constellation top right (the reader's own sign once their birthday is in),
        // the tilting star field on the night page, the warm foot. The notifications page has its
        // own picture, so it keeps only the field and the foot.
        OnboardingSky(
            signName = if (birthMonth in 1..12 && birthDay in 1..31) com.orbitara.astrology.data.getZodiacByMonth(birthMonth, birthDay).name else null,
            showPlate = currentPage != PAGE_NOTIFICATIONS,
        )
        // One screen_view per step. Keyed on currentPage so it fires on forward and back
        // navigation but not on recomposition — a step re-entered after a back tap is a
        // real second view, whereas a recomposition is not.
        LaunchedEffect(currentPage) {
            AnalyticsManager.logScreenView(onboardingStepName(currentPage), "Onboarding")
        }

        // The birth place is compulsory. A draft resumed past the place step without one (an
        // older build allowed free text and skipping) returns to it instead of casting nothing.
        LaunchedEffect(currentPage, birthPlace) {
            if (currentPage in (PAGE_BIRTH_PLACE + 1)..PAGE_SKY_ASSEMBLY && birthPlace.isBlank()) {
                currentPage = PAGE_BIRTH_PLACE
            }
        }

        // Checkpoint on every step change.
        //
        // Keyed on the collected values as well as the page, because a screen can revise a
        // field without advancing — BirthTimePlaceScreen reports the time and place as the
        // user edits them. Keying on the page alone would checkpoint the values as they were
        // when the page opened, which is the version with the fields still empty.
        //
        // Not written past the last data-collection step: once the user is at signup there is
        // nothing further to capture, and re-writing on that transition
        // is a pointless encrypted-prefs commit.
        LaunchedEffect(
            currentPage, userName, birthDay, birthMonth, birthYear,
            birthTime, birthPlace, gender, professionalStatus, coreFocus, selfRating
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
                        selfRating = selfRating,
                    )
                )
            }
        }

        // System back moves one onboarding step instead of leaving the flow. Without
        // this, back on any step pops the whole Onboarding entry off the nav backstack
        // and the user loses every answer they have given so far.
        //
        // After the offer there is nothing to go back to: the rating step swallows back rather
        // than reopening the paywall the user just closed.
        androidx.activity.compose.BackHandler(enabled = currentPage > 0) {
            if (currentPage != PAGE_LIFE_RATING) goToPrevious()
        }

        CompositionLocalProvider(
            LocalCinematicOnboarding provides true,
            com.orbitara.astrology.ui.onboarding.cinematic.LocalCelestialImpulse provides { worldImpulse += 1 },
        ) {
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = {
                cinematicStepTransform(
                    forward = targetState > initialState,
                    reduceMotion = reduceMotion,
                )
            },
            modifier = Modifier.fillMaxSize(),
            label = "onboarding_transition"
        ) { page ->
            when (page) {
                0 -> WelcomeScreen(onNext = goToNext, onLoginClick = onLoginClick)
                1 -> BirthDetailsScreen(
                    onNext = goToNext,
                    initialName = userName,
                    initialDay = birthDay,
                    initialMonth = birthMonth,
                    initialYear = birthYear,
                    initialGender = gender,
                    onDetailsCollected = { name, day, month, year, gen, time, place ->
                        userName = name
                        birthDay = day
                        birthMonth = month
                        birthYear = year
                        gender = gen
                        if (time.isNotBlank()) birthTime = time
                        if (place.isNotBlank()) birthPlace = place
                    },
                )
                2 -> BirthTimeScreen(
                    onNext = goToNext,
                    initialTime = birthTime,
                    onTimeCollected = { time ->
                        birthTime = time
                    }
                )
                PAGE_BIRTH_PLACE -> BirthPlaceScreen(
                    onNext = goToNext,
                    initialPlace = birthPlace,
                    onPlaceCollected = { place ->
                        birthPlace = place
                    }
                )
                4 -> CosmicFocusScreen(
                    onNext = goToNext,
                    onFocusSelected = { coreFocus = it },
                    initialFocus = coreFocus,
                )
                PAGE_SKY_ASSEMBLY -> CosmicProfileBuildingScreen(
                    onNext = goToNext,
                    userName = userName,
                    coreFocus = coreFocus,
                    birthDay = birthDay,
                    birthMonth = birthMonth,
                    birthYear = birthYear,
                    birthTime = birthTime,
                    birthPlace = birthPlace,
                )
                PAGE_SIGNUP -> {
                    // Advances directly rather than through goToNext: the auto-advance for a
                    // signed-in user runs within goToNext's 350 ms tap debounce of arriving
                    // here, which would swallow it and leave the user on an empty step.
                    val advanceToPaywall: () -> Unit = {
                        AnalyticsManager.logOnboardingStepCompleted(
                            stepIndex = PAGE_SIGNUP,
                            stepName = onboardingStepName(PAGE_SIGNUP),
                        )
                        currentPage = PAGE_DESTINY_PAYWALL
                    }
                    if (AuthManager.isLoggedIn()) {
                        LaunchedEffect(Unit) { advanceToPaywall() }
                    } else {
                        com.orbitara.astrology.ui.auth.SignupScreen(
                            onSignupSuccess = advanceToPaywall,
                        )
                    }
                }
                PAGE_DESTINY_PAYWALL -> {
                    if (!AuthManager.isLoggedIn()) {
                        // A draft resumed from an older build can land here signed out.
                        LaunchedEffect(Unit) { currentPage = PAGE_SIGNUP }
                    } else {
                        // The 3-day free trial first, for accounts the store still offers it to;
                        // "See all plans" (and everyone else) gets the full Pro paywall.
                        com.orbitara.astrology.ui.premium.OnboardingOfferScreen(
                            // Direct assignment, not goToNext: a purchase can close the paywall
                            // inside the tap debounce window and must never be swallowed.
                            onDismiss = {
                                AnalyticsManager.logOnboardingStepCompleted(
                                    stepIndex = PAGE_DESTINY_PAYWALL,
                                    stepName = onboardingStepName(PAGE_DESTINY_PAYWALL),
                                )
                                currentPage = PAGE_LIFE_RATING
                            },
                            paywallContext = PaywallContext.DestinyBlueprint(focus = coreFocus),
                        )
                    }
                }
                PAGE_LIFE_RATING -> SelfRatingScreen(
                    // The commit event is logged inside the screen, where the chosen score is a
                    // local value rather than a state update scheduled for the next frame.
                    onNext = {
                        if (needsNotificationAsk(context)) currentPage = PAGE_NOTIFICATIONS else finishOnboarding()
                    },
                    onRatingSelected = { selfRating = it },
                    initialScore = selfRating.takeIf { it in 0..10 } ?: 7,
                )
                PAGE_NOTIFICATIONS -> NotificationsAskScreen(onDone = finishOnboarding)
                else -> WelcomeScreen(onNext = goToNext, onLoginClick = onLoginClick)
            }
        }
        }

        // Progress indicator and Back button.
        AnimatedVisibility(
            visible = currentPage in PROGRESS_PAGES,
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
                        imageVector = OrbitaraIcons.ChevronLeft,
                        contentDescription = "Back",
                        tint = com.orbitara.astrology.theme.LabelSecondary
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // Endowed progress: the bar opens already a fifth full, because the welcome
                    // step counts. A journey that has visibly begun is far more often finished
                    // (Nunes & Drèze: 34% vs 19% completion for the same amount of work).
                    OrbitalProgress(
                        step = currentPage.coerceIn(1, 5),
                        steps = 6,
                        modifier = Modifier.width(180.dp),
                    )
                }
                Spacer(modifier = Modifier.size(36.dp))
            }
        }
    }
}
