package com.orbitara.astrology

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.ui.main.MainScreen
import com.orbitara.astrology.ui.onboarding.OnboardingScreen
import com.orbitara.astrology.ui.tarot.TarotScreen
import com.orbitara.astrology.ui.tarot.TarotReadingScreen
import com.orbitara.astrology.ui.void_.VoidScreen
import com.orbitara.astrology.ui.natal.NatalWheelScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material3.CircularProgressIndicator
import com.orbitara.astrology.data.CloudBackupManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.AuthManager
import androidx.compose.animation.togetherWith

@Composable
fun MainNavigation() {
    val context = LocalContext.current
    var isCheckingBackup by remember { mutableStateOf(false) }
    var savedProfile by remember {
        mutableStateOf(
            try {
                val local = UserManager.loadProfile(context)
                // A profile on the phone is not an account. Without a signed-in account the app
                // never opens: the birth details become the onboarding draft (nothing is asked
                // twice) and the reader lands back at the step that asks them to sign up. This
                // is the leftover-data path that let a failed sign-up walk into the app.
                if (local != null && !AuthManager.isLoggedIn()) {
                    UserManager.saveOnboardingDraft(
                        context,
                        UserManager.OnboardingDraft(
                            step = UserManager.SIGNUP_RESUME_STEP,
                            name = local.name,
                            birthDay = local.birthDay,
                            birthMonth = local.birthMonth,
                            birthYear = local.birthYear,
                            birthTime = local.birthTime,
                            birthPlace = local.birthPlace,
                            gender = local.gender,
                            professionalStatus = local.professionalStatus,
                            coreFocus = local.coreFocus,
                            selfRating = -1,
                        ),
                    )
                    null
                } else local
            } catch (_: Throwable) { null }
        )
    }

    LaunchedEffect(Unit) {
        if (savedProfile == null && (AuthManager.isLoggedIn() || com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null)) {
            isCheckingBackup = true
            // A cold start on a signed-in device with no local profile is the one moment
            // the cloud backup is the only copy of the user's data. Give the read enough
            // time to finish on a slow connection — a premature timeout here used to
            // fabricate a placeholder profile whose auto-sync destroyed the real backup.
            kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                val restored = CloudBackupManager.restoreFromCloudIfAvailable(context)
                if (restored) {
                    savedProfile = UserManager.loadProfile(context)
                }
            }
            // If we still have nothing, we genuinely do not know whether a backup exists
            // or the read merely failed. Never invent a profile: saving one would sync it
            // over the cloud copy irreversibly. Onboarding asks the user instead, and only
            // writes what they actually entered.
            isCheckingBackup = false
        } else if (savedProfile != null) {
            // A device whose restore previously failed is forbidden from uploading, so
            // autoSync would be a no-op and it would stay stuck that way forever. Retry
            // the read first: succeeding here reconciles this device and lifts the block.
            if (CloudBackupManager.isUploadBlocked(context)) {
                kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                    if (CloudBackupManager.restoreFromCloudIfAvailable(context)) {
                        savedProfile = UserManager.loadProfile(context)
                    }
                }
            }
            CloudBackupManager.autoSync(context)
        }
    }

    fun UserProfile.toMainApp() = MainApp(
        name = name,
        birthDay = birthDay,
        birthMonth = birthMonth,
        birthYear = birthYear,
        birthTime = birthTime,
        birthPlace = birthPlace,
        gender = gender,
        professionalStatus = professionalStatus,
        coreFocus = coreFocus
    )

    val initialRoute = remember(savedProfile) {
        savedProfile?.toMainApp() ?: Onboarding
    }

    val backStack = rememberNavBackStack(initialRoute)
    val reduceMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion

    if (isCheckingBackup) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(com.orbitara.astrology.theme.SystemDarkBackground),
            contentAlignment = Alignment.Center
        ) {
            com.orbitara.astrology.ui.components.CosmicEarthLoader(label = "Connecting to the cosmos\u2026")
        }
    } else {
        NavDisplay(
            backStack = backStack,
        // Never pop the last entry: NavDisplay has no destination to render with an
        // empty backstack, so letting it empty turns a system back press on the root
        // screen into a crash. At the root we let the system handle back (exit).
        onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
        transitionSpec = {
            if (reduceMotion) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            else (androidx.compose.animation.slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.86f,
                    stiffness = 380f
                )
            ) + androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(240)
            )).togetherWith(
                androidx.compose.animation.slideOutHorizontally(
                    targetOffsetX = { -it / 4 },
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.86f,
                        stiffness = 380f
                    )
                ) + androidx.compose.animation.fadeOut(
                    animationSpec = androidx.compose.animation.core.tween(200)
                )
            )
        },
        popTransitionSpec = {
            if (reduceMotion) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            else (androidx.compose.animation.slideInHorizontally(
                initialOffsetX = { -it / 4 },
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.86f,
                    stiffness = 380f
                )
            ) + androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(240)
            )).togetherWith(
                androidx.compose.animation.slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.86f,
                        stiffness = 380f
                    )
                ) + androidx.compose.animation.fadeOut(
                    animationSpec = androidx.compose.animation.core.tween(200)
                )
            )
        },
        entryProvider =
            entryProvider(
                fallback = { unknownKey ->
                    androidx.navigation3.runtime.NavEntry(unknownKey) {
                        val profile = com.orbitara.astrology.data.UserManager.loadProfile(LocalContext.current)
                        if (profile != null) {
                            MainScreen(
                                userProfile = profile,
                                onLogout = {
                                    backStack.clear()
                                    backStack.add(Onboarding)
                                },
                                onNavigateToTarot = { if (com.orbitara.astrology.data.RemoteAppConfig.isEnabled("tarot")) backStack.add(Tarot) },
                                onNavigateToVoid = { if (com.orbitara.astrology.data.RemoteAppConfig.isEnabled("orba")) backStack.add(Void) },
                                onNavigateToNatalWheel = { backStack.add(NatalWheel) }
                            )
                        } else {
                            OnboardingScreen(
                                onLoginClick = {
                                    backStack.add(Login)
                                },
                                onOnboardingComplete = { name, day, month, year, time, place, gender, profStatus, focus ->
                                    val zodiac = if (month in 1..12 && day in 1..31) {
                                        getZodiacByMonth(month, day)
                                    } else null
                                    
                                    val userProfile = UserProfile(
                                        name = name,
                                        birthDay = day,
                                        birthMonth = month,
                                        birthYear = year,
                                        birthTime = time,
                                        birthPlace = place,
                                        zodiacSign = zodiac,
                                        gender = gender,
                                        professionalStatus = profStatus,
                                        coreFocus = focus,
                                        lifeScore = UserManager.getLifeScore(context),
                                    )
                                    UserManager.saveProfile(context, userProfile)
                                    
                                    backStack.clear()
                                    backStack.add(userProfile.toMainApp())
                                },
                            )
                        }
                    }
                }
            ) {
                entry<Onboarding> {
                    OnboardingScreen(
                        onLoginClick = {
                            backStack.add(Login)
                        },
                        onOnboardingComplete = { name, day, month, year, time, place, gender, profStatus, focus ->
                            val zodiac = if (month in 1..12 && day in 1..31) {
                                getZodiacByMonth(month, day)
                            } else null
                            
                            val userProfile = UserProfile(
                                name = name,
                                birthDay = day,
                                birthMonth = month,
                                birthYear = year,
                                birthTime = time,
                                birthPlace = place,
                                zodiacSign = zodiac,
                                gender = gender,
                                professionalStatus = profStatus,
                                coreFocus = focus,
                                lifeScore = UserManager.getLifeScore(context),
                            )
                            UserManager.saveProfile(context, userProfile)
                            savedProfile = userProfile
                            backStack.clear()
                            backStack.add(userProfile.toMainApp())
                        },
                    )
                }
                entry<Login> {
                    com.orbitara.astrology.ui.auth.LoginScreen(
                        onBack = { backStack.removeLastOrNull() },
                        onLoginSuccess = { saved ->
                            // LoginScreen only completes after cloud restore, local recovery,
                            // or promotion of a complete onboarding draft. A successful login
                            // can therefore never silently bounce to the first onboarding page.
                            savedProfile = saved
                            backStack.clear()
                            backStack.add(saved.toMainApp())
                        }
                    )
                }
                entry<MainApp> { key ->
                    val zodiac = if (key.birthMonth in 1..12 && key.birthDay in 1..31) {
                        getZodiacByMonth(key.birthMonth, key.birthDay)
                    } else null
                    val userProfile = UserProfile(
                        name = key.name,
                        birthDay = key.birthDay,
                        birthMonth = key.birthMonth,
                        birthYear = key.birthYear,
                        birthTime = key.birthTime,
                        birthPlace = key.birthPlace,
                        zodiacSign = zodiac,
                        gender = key.gender,
                        professionalStatus = key.professionalStatus,
                        coreFocus = key.coreFocus,
                    )
                    MainScreen(
                        userProfile = userProfile,
                        onLogout = {
                            savedProfile = null
                            backStack.clear()
                            backStack.add(Onboarding)
                        },
                        onNavigateToTarot = { if (com.orbitara.astrology.data.RemoteAppConfig.isEnabled("tarot")) backStack.add(Tarot) },
                        onNavigateToVoid = { if (com.orbitara.astrology.data.RemoteAppConfig.isEnabled("orba")) backStack.add(Void) },
                        onNavigateToNatalWheel = { backStack.add(NatalWheel) }
                    )
                }
                entry<Void> {
                    VoidScreen(
                        onDismiss = { backStack.removeLastOrNull() },
                        onLookCloser = { askPrompt ->
                            backStack.removeLastOrNull()
                            com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = askPrompt
                            com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value = com.orbitara.astrology.data.DeepLinkTab.Ask
                        },
                        onSaveToJournal = { thoughtText ->
                            val saved = runCatching { com.orbitara.astrology.data.JournalManager.saveEntry(
                                context = context,
                                entry = com.orbitara.astrology.ui.journal.JournalEntry(
                                    content = "ORBA reflection: $thoughtText",
                                    mood = com.orbitara.astrology.ui.journal.CosmicMood.REFLECTIVE,
                                    astrologicalContext = "A moment of reflection in Orba."
                                )
                            ) }.isSuccess
                            if (saved) backStack.removeLastOrNull()
                            else android.widget.Toast.makeText(context, "Couldn't save your reflection. Please try again.", android.widget.Toast.LENGTH_LONG).show()
                        },
                    )
                }
                entry<NatalWheel> {
                    val userProfile = com.orbitara.astrology.data.UserManager.loadProfile(LocalContext.current)
                    if (userProfile != null) {
                        NatalWheelScreen(
                            userProfile = userProfile,
                            onBack = { backStack.removeLastOrNull() },
                            onAskOracle = { askPrompt ->
                                backStack.removeLastOrNull()
                                com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = askPrompt
                                com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value = com.orbitara.astrology.data.DeepLinkTab.Ask
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) { backStack.removeLastOrNull() }
                    }
                }
                entry<Tarot> {
                    TarotScreen(
                        onNavigateBack = { backStack.removeLastOrNull() },
                        onNavigateToReading = { spreadType -> 
                            backStack.add(TarotReading(spreadType)) 
                        }
                    )
                }
                entry<TarotReading> { key ->
                    val userProfile = com.orbitara.astrology.data.UserManager.loadProfile(LocalContext.current)
                    if (userProfile != null) {
                        TarotReadingScreen(
                            userProfile = userProfile,
                            spreadType = key.spreadType,
                            onNavigateBack = { backStack.removeLastOrNull() },
                            onAskOracle = { askPrompt ->
                                // Back to the main screen, then on to Ask with the spread.
                                while (backStack.lastOrNull().let { it is TarotReading || it == Tarot }) backStack.removeLastOrNull()
                                com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = askPrompt
                                com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value = com.orbitara.astrology.data.DeepLinkTab.Ask
                            },
                        )
                    } else {
                        LaunchedEffect(Unit) { backStack.removeLastOrNull() }
                    }
                }
            },
        )
    }
}
