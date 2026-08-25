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
    var savedProfile by remember { mutableStateOf(UserManager.loadProfile(context)) }

    LaunchedEffect(Unit) {
        if (savedProfile == null && AuthManager.isLoggedIn()) {
            isCheckingBackup = true
            // A cold start on a signed-in device with no local profile is the one moment
            // the cloud backup is the only copy of the user's data. Give the read enough
            // time to finish on a slow connection — a premature timeout here used to
            // fabricate a placeholder profile whose auto-sync destroyed the real backup.
            kotlinx.coroutines.withTimeoutOrNull(15_000L) {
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
                kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                    if (CloudBackupManager.restoreFromCloudIfAvailable(context)) {
                        savedProfile = UserManager.loadProfile(context)
                    }
                }
            }
            CloudBackupManager.autoSync(context)
        }
    }

    if (isCheckingBackup) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(com.orbitara.astrology.theme.SystemDarkBackground),
            contentAlignment = Alignment.Center
        ) {
            com.orbitara.astrology.ui.components.CosmicEarthLoader(label = "Connecting to the cosmos\u2026")
        }
        return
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

    val initialRoute = if (savedProfile != null) {
        savedProfile!!.toMainApp()
    } else {
        Onboarding
    }

    val backStack = rememberNavBackStack(initialRoute)

    NavDisplay(
        backStack = backStack,
        // Never pop the last entry: NavDisplay has no destination to render with an
        // empty backstack, so letting it empty turns a system back press on the root
        // screen into a crash. At the root we let the system handle back (exit).
        onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
        transitionSpec = {
            androidx.compose.animation.slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = androidx.compose.animation.core.tween(300)
            ).togetherWith(
                androidx.compose.animation.slideOutHorizontally(
                    targetOffsetX = { -it / 3 },
                    animationSpec = androidx.compose.animation.core.tween(300)
                )
            )
        },
        popTransitionSpec = {
            androidx.compose.animation.slideInHorizontally(
                initialOffsetX = { -it / 3 },
                animationSpec = androidx.compose.animation.core.tween(300)
            ).togetherWith(
                androidx.compose.animation.slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = androidx.compose.animation.core.tween(300)
                )
            )
        },
        entryProvider =
            entryProvider {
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
                            )
                            UserManager.saveProfile(context, userProfile)
                            
                            backStack.clear()
                            backStack.add(userProfile.toMainApp())
                        },
                    )
                }
                entry<Login> {
                    com.orbitara.astrology.ui.auth.LoginScreen(
                        onBack = { backStack.removeLastOrNull() },
                        onLoginSuccess = { restoredProfile ->
                            // Same rule as the cold-start path: if no profile came back
                            // from the cloud and none exists locally, send the user to
                            // onboarding rather than writing a placeholder. Saving a
                            // fabricated profile here would auto-sync it over the real
                            // backup of the account they just logged into.
                            val saved = restoredProfile ?: UserManager.loadProfile(context)

                            backStack.clear()
                            if (saved != null) {
                                backStack.add(saved.toMainApp())
                            } else {
                                backStack.add(Onboarding)
                            }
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
                            backStack.clear()
                            backStack.add(Onboarding)
                        },
                        onNavigateToTarot = { backStack.add(Tarot) },
                        onNavigateToVoid = { backStack.add(Void) }
                    )
                }
                entry<Void> {
                    VoidScreen(
                        onDismiss = { backStack.removeLastOrNull() },
                        onLookCloser = { askPrompt ->
                            backStack.removeLastOrNull()
                            com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = askPrompt
                        },
                        onSaveToJournal = { thoughtText ->
                            com.orbitara.astrology.data.JournalManager.saveEntry(
                                context = context,
                                entry = com.orbitara.astrology.ui.journal.JournalEntry(
                                    content = "VOID reflection: $thoughtText",
                                    mood = com.orbitara.astrology.ui.journal.CosmicMood.REFLECTIVE,
                                    astrologicalContext = "A moment of reflection in the VOID."
                                )
                            )
                            backStack.removeLastOrNull()
                        },
                    )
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
                            onNavigateBack = { backStack.removeLastOrNull() }
                        )
                    } else {
                        LaunchedEffect(Unit) { backStack.removeLastOrNull() }
                    }
                }
            },
    )
}
