package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.OnboardingProgress
import com.orbitara.astrology.data.OnboardingProgress.PAGE_WELCOME
import com.orbitara.astrology.data.OnboardingProgress.PAGE_BIRTH_DETAILS
import com.orbitara.astrology.data.OnboardingProgress.PAGE_BIRTH_TIME
import com.orbitara.astrology.data.OnboardingProgress.PAGE_BIRTH_PLACE
import com.orbitara.astrology.data.OnboardingProgress.PAGE_FOCUS
import com.orbitara.astrology.data.OnboardingProgress.PAGE_SKY_ASSEMBLY
import com.orbitara.astrology.data.OnboardingProgress.PAGE_SIGNUP
import com.orbitara.astrology.data.OnboardingProgress.PAGE_DESTINY_PAYWALL
import com.orbitara.astrology.data.OnboardingProgress.PAGE_LIFE_RATING
import com.orbitara.astrology.data.OnboardingProgress.PAGE_NOTIFICATIONS
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.UserProfile
import androidx.compose.foundation.background
import com.orbitara.astrology.theme.OrbitaraTheme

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

private val PROGRESS_PAGES = PAGE_BIRTH_DETAILS..PAGE_FOCUS

@Composable
fun OnboardingScreen(
    onOnboardingComplete: (UserProfile) -> Unit = {},
    onLoginClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    onAccountChanged: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val draft = remember { UserManager.loadOnboardingDraft(context) }
    val openingEpoch = remember { AccountScopedData.epoch.intValue }
    val activeEpoch = AccountScopedData.epoch.intValue
    fun signedInOwner() = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
    var draftOwner by rememberSaveable { mutableStateOf(signedInOwner()) }
    fun ownsDraft() = openingEpoch == AccountScopedData.epoch.intValue && draftOwner == signedInOwner()

    var currentPage by rememberSaveable {
        mutableIntStateOf(OnboardingProgress.resume(draft, draftOwner != null, SubscriptionManager.isPremiumUser.value))
    }
    var aboutStage by rememberSaveable {
        mutableIntStateOf(OnboardingProgress.aboutStage(draft))
    }
    var saveError by remember { mutableStateOf(false) }
    val activeOwner = signedInOwner()
    LaunchedEffect(activeOwner, activeEpoch) {
        if (!ownsDraft()) {
            val signingUp = currentPage == PAGE_SIGNUP && draftOwner == null &&
                activeEpoch == openingEpoch && activeOwner != null &&
                UserManager.isProfileSetupPending(context, activeOwner)
            if (!signingUp) onAccountChanged()
        }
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

    fun snapshot() = UserManager.OnboardingDraft(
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
        aboutStage = aboutStage,
        checkpointVersion = OnboardingProgress.DRAFT_VERSION,
    )

    fun checkpoint() {
        if (ownsDraft() && currentPage >= PAGE_BIRTH_DETAILS) {
            UserManager.saveOnboardingDraft(context, expectedOwner = draftOwner, draft = snapshot())
        }
    }

    fun canAct(page: Int) = currentPage == page && ownsDraft()

    fun moveTo(page: Int) {
        currentPage = page
        checkpoint()
    }

    fun goToNext(page: Int) {
        if (!canAct(page) || page >= PAGE_NOTIFICATIONS) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastNavTime < 350L) return
        lastNavTime = now
        AnalyticsManager.logOnboardingStepCompleted(stepIndex = page, stepName = onboardingStepName(page))
        val following = if (page == PAGE_SKY_ASSEMBLY && draftOwner != null) {
            OnboardingProgress.afterAccount(SubscriptionManager.isPremiumUser.value)
        } else page + 1
        moveTo(following)
        worldImpulse += 1
    }

    fun goToPrevious() {
        if (!ownsDraft() || currentPage <= PAGE_WELCOME) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastNavTime < 250L) return
        lastNavTime = now
        moveTo(if (currentPage == PAGE_DESTINY_PAYWALL && draftOwner != null) PAGE_SKY_ASSEMBLY else currentPage - 1)
    }

    fun finishOnboarding(page: Int) {
        if (!canAct(page)) return
        val account = draftOwner ?: return
        if (!UserManager.isProfileSetupPending(context, account)) return
        checkpoint()
        val existing = UserManager.loadProfileForAccount(context, account)
        val profile = if (existing != null) {
            existing.copy(lifeScore = selfRating.takeIf { it in 0..10 } ?: existing.lifeScore)
        } else {
            with(UserManager) { snapshot().toCompleteProfileOrNull() }
        }
        if (profile == null) {
            saveError = true
            return
        }
        UserManager.markLandInAsk(context)
        try {
            onOnboardingComplete(profile)
        } catch (_: Exception) {
            saveError = true
            return
        }
        if (!ownsDraft() || UserManager.isProfileSetupPending(context, account)) {
            saveError = true
            return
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
                if (ownsDraft()) moveTo(PAGE_BIRTH_PLACE)
            }
        }

        LaunchedEffect(
            currentPage, userName, birthDay, birthMonth, birthYear,
            birthTime, birthPlace, gender, professionalStatus, coreFocus, selfRating, aboutStage,
        ) { checkpoint() }

        if (saveError) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { saveError = false },
                title = { androidx.compose.material3.Text("Couldn’t save your profile") },
                text = { androidx.compose.material3.Text("Your answers are kept. Please try again after your account has loaded.") },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { saveError = false }) {
                        androidx.compose.material3.Text("OK")
                    }
                },
            )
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
                PAGE_WELCOME -> WelcomeScreen(
                    onNext = { goToNext(page) },
                    onLoginClick = { if (canAct(page)) onLoginClick("") },
                )
                PAGE_BIRTH_DETAILS -> BirthDetailsScreen(
                    onNext = { goToNext(page) },
                    initialName = userName,
                    initialDay = birthDay,
                    initialMonth = birthMonth,
                    initialYear = birthYear,
                    initialGender = gender,
                    initialStage = aboutStage,
                    onStageChanged = { if (canAct(page)) aboutStage = it },
                    onDetailsCollected = { name, day, month, year, gen, time, place ->
                        if (!canAct(page)) return@BirthDetailsScreen
                        userName = name
                        birthDay = day
                        birthMonth = month
                        birthYear = year
                        gender = gen
                        if (time.isNotBlank()) birthTime = time
                        if (place.isNotBlank()) birthPlace = place
                    },
                )
                PAGE_BIRTH_TIME -> BirthTimeScreen(
                    onNext = { goToNext(page) },
                    initialTime = birthTime,
                    onTimeCollected = { time ->
                        if (canAct(page)) birthTime = time
                    }
                )
                PAGE_BIRTH_PLACE -> BirthPlaceScreen(
                    onNext = { goToNext(page) },
                    initialPlace = birthPlace,
                    onPlaceCollected = { place ->
                        if (canAct(page)) birthPlace = place
                    }
                )
                PAGE_FOCUS -> CosmicFocusScreen(
                    onNext = { goToNext(page) },
                    onFocusSelected = { if (canAct(page)) coreFocus = it },
                    initialFocus = coreFocus,
                )
                PAGE_SKY_ASSEMBLY -> CosmicProfileBuildingScreen(
                    onNext = { goToNext(page) },
                    userName = userName,
                    coreFocus = coreFocus,
                    birthDay = birthDay,
                    birthMonth = birthMonth,
                    birthYear = birthYear,
                    birthTime = birthTime,
                    birthPlace = birthPlace,
                )
                PAGE_SIGNUP -> {
                    fun advanceAfterSignup() {
                        if (currentPage != page || openingEpoch != AccountScopedData.epoch.intValue) return
                        val account = signedInOwner() ?: return
                        if (draftOwner != null && draftOwner != account) return
                        if (!UserManager.isProfileSetupPending(context, account)) return
                        draftOwner = account
                        AnalyticsManager.logOnboardingStepCompleted(stepIndex = page, stepName = onboardingStepName(page))
                        moveTo(OnboardingProgress.afterAccount(SubscriptionManager.isPremiumUser.value))
                    }
                    if (AuthManager.isLoggedIn()) {
                        LaunchedEffect(page) { advanceAfterSignup() }
                    } else {
                        com.orbitara.astrology.ui.auth.SignupScreen(
                            onSignupSuccess = ::advanceAfterSignup,
                            onLoginClick = { if (canAct(page)) onLoginClick(it) },
                        )
                    }
                }
                PAGE_DESTINY_PAYWALL -> {
                    if (!AuthManager.isLoggedIn()) {
                        // A draft resumed from an older build can land here signed out.
                        LaunchedEffect(page) { if (canAct(page)) moveTo(PAGE_SIGNUP) }
                    } else if (SubscriptionManager.isPremiumUser.value) {
                        LaunchedEffect(page) { if (canAct(page)) moveTo(PAGE_LIFE_RATING) }
                    } else {
                        // The 3-day free trial first, for accounts the store still offers it to;
                        // "See all plans" (and everyone else) gets the full Pro paywall.
                        com.orbitara.astrology.ui.premium.OnboardingOfferScreen(
                            // A purchase can close the paywall before the tap debounce expires.
                            onDismiss = {
                                if (!canAct(page)) return@OnboardingOfferScreen
                                AnalyticsManager.logOnboardingStepCompleted(
                                    stepIndex = PAGE_DESTINY_PAYWALL,
                                    stepName = onboardingStepName(PAGE_DESTINY_PAYWALL),
                                )
                                moveTo(PAGE_LIFE_RATING)
                            },
                            paywallContext = PaywallContext.DestinyBlueprint(focus = coreFocus),
                        )
                    }
                }
                PAGE_LIFE_RATING -> SelfRatingScreen(
                    // The commit event is logged inside the screen, where the chosen score is a
                    // local value rather than a state update scheduled for the next frame.
                    onNext = {
                        if (canAct(page)) {
                            if (needsNotificationAsk(context)) moveTo(PAGE_NOTIFICATIONS) else finishOnboarding(page)
                        }
                    },
                    onRatingSelected = { if (canAct(page)) selfRating = it },
                    initialScore = selfRating.takeIf { it in 0..10 } ?: 7,
                )
                PAGE_NOTIFICATIONS -> NotificationsAskScreen(onDone = { finishOnboarding(page) })
                else -> Unit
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
                    onClick = ::goToPrevious,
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
