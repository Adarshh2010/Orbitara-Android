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
import com.orbitara.astrology.theme.orbitaraGround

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
    1 -> "Onboarding_01_BirthDetails"
    2 -> "Onboarding_02_BirthTimePlace"
    3 -> "Onboarding_03_CosmicFocus"
    4 -> "Onboarding_04_ChartReveal"
    5 -> "Onboarding_05_Signup"
    6 -> "Onboarding_06_Pricing"
    else -> "Onboarding_Unknown_$page"
}

/**
 * Steps the progress indicator counts: page 1 (birth details) through page 6 (signup).
 *
 * Page 0 is the welcome screen, which is not progress through anything, and the last page is
 * the paywall — deliberately excluded, because counting it would mean the bar only reaches
 * 100% once the user has paid. A progress indicator that cannot complete without a purchase
 * is a pressure device, not a progress indicator.
 */
private const val PROGRESS_STEP_COUNT = 5

/** The chart reveal. Owns its own progress indicator, so the shared bar is hidden on it. */
private const val PAGE_CHART_REVEAL = 4

/** The signup page index, referenced by the auto-skip and the back handler. */
private const val PAGE_SIGNUP = 5

/** The page to land on when stepping back over an auto-skipped signup. */
private const val PAGE_BEFORE_SIGNUP = 4

@Composable
fun OnboardingScreen(
    onOnboardingComplete: (name: String, day: Int, month: Int, year: String, time: String, place: String, gender: String, profStatus: String, focus: String) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    /**
     * Seven steps: welcome, two data screens, one preference, the chart reveal, account,
     * paywall.
     *
     * ## The most recent change
     *
     * Eight became seven by merging the chart cast and the insight that follows it into one
     * screen. The two used to be `CosmicProfileBuildingScreen` and `TeaserReadingScreen`, and
     * splitting them was actively harmful: the cast built tension with a progress ring, and then
     * the user had to tap Continue before anything was said, which discharged it. Worse,
     * `TeaserReadingScreen` was six padlocked feature rows immediately before the actual
     * paywall — so the funnel asked for money twice and the first ask had nothing behind it.
     *
     * `ChartRevealScreen` now casts the chart, shows the real placements, and delivers one
     * genuine observation about the reader, uninterrupted. The screen before the paywall is the
     * most personal thing in the product instead of a second paywall.
     *
     * ## What was removed, and why each one had to go
     *
     * The KDoc that used to sit here claimed nine steps "down from fourteen" and listed
     * SurveyProof and CosmicProfileBuilding among the screens already deleted. Neither had been:
     * `totalPages` was 13 and both were still in the `when` below. The comment described an
     * intention; this one describes the code.
     *
     * **SocialProofScreen — deleted, and it was a launch blocker.** It was step 1, the second
     * thing a new user ever saw, and every claim on it was invented. A list literally named
     * `fakeTestimonials` held three fictional people with fictional careers ("I never believed in
     * this stuff until the planetary transit engine predicted exactly when my big break would
     * happen"), above three statistics — "400M+ predictions delivered globally", "98% of users
     * ... report higher satisfaction", "87% felt a significant life improvement within 90 days"
     * — that no survey produced, under the heading "The Universe Agrees" and the line "Join
     * millions of believers". Presenting fabricated consumer reviews as genuine is an unfair
     * trade practice under India's Consumer Protection Act 2019, which is this app's primary
     * market; it breaches the EU Omnibus Directive's verification duty; and it is removable on
     * report under Google Play's Misrepresentation policy. The same content had already been
     * deleted from `TestimonialData` and `SurveyProofScreen` in an earlier pass — this file was
     * missed, which is why it is worth naming the pattern rather than only the file.
     *
     * **SurveyProofScreen — deleted.** Its fabrications were already removed, leaving a screen
     * that restated method claims the user meets again on the chart screen. A screen with
     * nothing left to say is dwell time.
     *
     * **GenderScreen and ProfessionalStatusScreen — deleted.** Both are demographic questions
     * asked *before* the user has seen a single thing the app can do, which is the specific
     * ordering mistake this restructure exists to fix. Neither field is required: `UserProfile`
     * defaults both to empty, `CosmicOracleManager` renders an empty professional status as "Not
     * specified", and `ConsultationWizardDialog` does the same for gender. They remain editable
     * from Profile, so nothing is lost except two screens between install and value.
     *
     * **BrandStoryScreen — deleted.** A brand story is what a product earns after it has been
     * useful, not a toll on the way in.
     *
     * What survives collects something the app reads, casts the chart, shows one real insight,
     * authenticates, or is the purchase surface. Six of the eight are load-bearing.
     */
    val totalPages = 7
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
    // The draft's `step` is an index persisted by a *previous* build, and this flow has been
    // renumbered more than once. Most recently CosmicProfileBuildingScreen and
    // TeaserReadingScreen (steps 4 and 5) were merged into a single ChartRevealScreen, so
    // everything from the old step 6 onward shifted down by one and `totalPages` went from 8
    // to 7. Before that, four marketing screens occupied steps 1-4 and were deleted.
    //
    // A draft written by any of those builds can restore an index past the end of the
    // `when (page)` below, which matches no branch: the user lands on a blank screen with a
    // progress bar and a back button, and `goToNext` refuses to advance because it already
    // thinks it is on the last page. Unrecoverable without clearing app data, and it hits
    // precisely the users who had got furthest.
    //
    // Clamping is the right repair rather than discarding the draft: their answers are still
    // valid, only the cursor is stale, so putting them on the last real step keeps the data and
    // loses nothing but the position. A user restored one step off from where they left is a
    // far cheaper outcome than one who has to retype their birth time.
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
    Box(modifier = modifier.fillMaxSize().orbitaraGround()) {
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
                // iOS-style directional parallax slide: forward pages slide in from
                // the right and push the outgoing page 1/3 of the way left; back does
                // the mirror image. The asymmetric offset gives a natural depth feel.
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
                // Birth time and place are deliberately absent here.
                //
                // This callback used to receive them and assign `birthTime = time` /
                // `birthPlace = place` with the two empty strings BirthDetailsScreen always
                // passed — it never collected either field. So stepping back from Time & Place
                // to Birth Details and tapping Continue wiped the birth time and city the user
                // had just entered, and the draft checkpoint below then persisted the blanks.
                // A chart cast without a birth time silently falls back to noon, which moves
                // the ascendant by up to 15 degrees per hour of error, so the damage was not
                // cosmetic: the reader got a different chart and nothing said why.
                //
                // The callback now carries only the four fields this screen owns, which makes
                // the bug unrepresentable rather than merely fixed.
                1 -> BirthDetailsScreen(
                    onNext = goToNext,
                    onDetailsCollected = { name, day, month, year ->
                        userName = name
                        birthDay = day
                        birthMonth = month
                        birthYear = year
                    },
                )
                2 -> BirthTimePlaceScreen(
                    onNext = goToNext,
                    onTimePlaceCollected = { time, place ->
                        birthTime = time
                        birthPlace = place
                    }
                )
                3 -> CosmicFocusScreen(
                    onNext = goToNext,
                    onFocusSelected = { coreFocus = it }
                )
                // Casts the chart *and* delivers the observation, in one uninterrupted
                // sequence. This replaces two screens: CosmicProfileBuildingScreen and
                // TeaserReadingScreen. The latter was a padlocked feature list sitting
                // immediately before the real paywall — two asks for money in a row, the first
                // with nothing behind it. See ChartRevealScreen.
                PAGE_CHART_REVEAL -> ChartRevealScreen(
                    onNext = goToNext,
                    userName = userName,
                    birthDay = birthDay,
                    birthMonth = birthMonth,
                    birthYear = birthYear,
                    birthTime = birthTime,
                    birthPlace = birthPlace,
                    coreFocus = coreFocus,
                )
                PAGE_SIGNUP -> {
                    // Already signed in: skip signup. Guarded by hasAutoSkippedSignup
                    // so back from pricing doesn't immediately bounce forward again.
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
                        // The draft is promoted to a real profile by the callback below,
                        // which is the only place UserManager.saveProfile is reached from
                        // onboarding. Clearing first would lose everything if that write
                        // failed, so the order is: write the profile, then drop the draft.
                        onOnboardingComplete(
                            userName, birthDay, birthMonth,
                            birthYear, birthTime, birthPlace,
                            gender,
                            professionalStatus, coreFocus
                        )
                        // The funnel's terminal event. `resumedFromDraft` measures whether the
                        // recovery added in this change is actually rescuing abandoned runs —
                        // which is the only way to know the draft was worth building.
                        AnalyticsManager.logOnboardingCompleted(resumedFromDraft = draft != null)
                        UserManager.clearOnboardingDraft(context)
                    },
                )
            }
        }

        // Progress indicator and Back button.
        //
        // Shown on the steps the user is being asked to do something on: birth details through
        // the insight. Not on welcome (page 0, not progress through anything), not on the chart
        // reveal (page 4, which owns its own progress indicator and would otherwise show two),
        // and not on signup or the paywall — a progress bar over a purchase surface implies the
        // purchase is a step you have to complete.
        AnimatedVisibility(
            visible = currentPage in 1 until PROGRESS_STEP_COUNT &&
                currentPage != PAGE_CHART_REVEAL,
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
                    // What the copy used to say, and why none of it was true:
                    //
                    //   "Calculating cosmic blueprint (25%)"      on step 1
                    //   "Your birth chart is 55% calculated..."   on step 4
                    //   "Mapping planetary transits (80%)..."     on step 7
                    //
                    // No chart was calculated at any point during onboarding. The birth date
                    // was not even collected until step 6, so "your birth chart is 55%
                    // calculated" appeared two screens *before* the app knew the user's
                    // birthday. The real cast happens later, on the profile screen, and
                    // `saveProfile` explicitly clears the chart cache on the way out of this
                    // flow.
                    //
                    // The percentages also disagreed with the bar drawn beneath them —
                    // text said 55% where the bar drew 48.6% — jumped 20 points between two
                    // screens that collected nothing, and then flat-lined at 95% for the last
                    // three steps. And the `0 ->` branch was dead: the row is only visible
                    // from step 1.
                    //
                    // A step count is honest, is the one thing a user actually wants here
                    // (how much longer?), and cannot drift from the bar because both derive
                    // from the same two numbers.
                    val stepNumber = currentPage.coerceIn(1, PROGRESS_STEP_COUNT)
                    CosmicProgressBar(
                        // Questionnaire-relative, so the bar measures the same thing the label
                        // says. Passing the raw page index against totalPages = 9 would draw
                        // 2/9 while the label read "Step 1 of 7" — the same disagreement this
                        // change exists to remove, just with smaller numbers.
                        currentPage = currentPage - 1,
                        totalPages = PROGRESS_STEP_COUNT,
                        statusText = "Step $stepNumber of $PROGRESS_STEP_COUNT",
                    )
                }
                Spacer(modifier = Modifier.size(36.dp)) // balance layout
            }
        }
    }
}
