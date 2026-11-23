package com.orbitara.astrology

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.orbitara.astrology.data.UserProfile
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
import com.orbitara.astrology.data.CloudBackupManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AskDraftHandoff
import com.orbitara.astrology.data.DeepLinkRouter
import androidx.compose.animation.togetherWith
import com.orbitara.astrology.ui.auth.LoginScreen
import com.orbitara.astrology.ui.auth.ProfileRecoveryScreen
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun MainNavigation() {
    val context = LocalContext.current
    val initialUser = remember { AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous } }
    val initialProfile = remember {
        initialUser?.let { UserManager.loadProfileForAccount(context, it.uid, allowLegacy = true) }
    }
    var loginEmail by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (initialProfile != null && initialUser != null) {
            val uid = initialUser.uid
            if (CloudBackupManager.isUploadBlocked(context)) {
                withTimeoutOrNull(15_000L) { CloudBackupManager.restoreFromCloudIfAvailable(context, uid) }
            }
            if (AuthManager.getCurrentUser()?.uid == uid) CloudBackupManager.autoSync(context)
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

    val initialRoute = initialProfile?.toMainApp() ?: if (initialUser != null) ProfileRecovery else Onboarding
    val backStack = rememberNavBackStack(initialRoute)
    fun replaceRoute(route: NavKey) {
        backStack.clear()
        backStack.add(route)
    }
    val reduceMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val linkedTab = DeepLinkRouter.pendingTab.value
    val linkedChart = DeepLinkRouter.openNatalWheel.value
    LaunchedEffect(linkedTab, linkedChart) {
        if (linkedChart && linkedTab == null && backStack.lastOrNull() == NatalWheel) {
            DeepLinkRouter.openNatalWheel.value = false
        } else if ((linkedTab != null || linkedChart) && backStack.firstOrNull() is MainApp) {
            while (backStack.lastOrNull() !is MainApp && backStack.size > 1) {
                backStack.removeLastOrNull()
            }
        }
    }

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
                    dampingRatio = 1f,
                    stiffness = 380f
                )
            ) + androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(240)
            )).togetherWith(
                androidx.compose.animation.slideOutHorizontally(
                    targetOffsetX = { -it / 4 },
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 1f,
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
                    dampingRatio = 1f,
                    stiffness = 380f
                )
            ) + androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(240)
            )).togetherWith(
                androidx.compose.animation.slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 1f,
                        stiffness = 380f
                    )
                ) + androidx.compose.animation.fadeOut(
                    animationSpec = androidx.compose.animation.core.tween(200)
                )
            )
        },
        entryProvider = entryProvider(
            fallback = { unknownKey ->
                androidx.navigation3.runtime.NavEntry(unknownKey) {
                    LaunchedEffect(unknownKey) {
                        replaceRoute(UserManager.loadProfile(context)?.toMainApp()
                            ?: if (AuthManager.isLoggedIn()) ProfileRecovery else Onboarding)
                    }
                }
            }
        ) {
            entry<Onboarding> {
                val uid = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
                if (uid != null && !UserManager.isProfileSetupPending(context, uid)) {
                    LaunchedEffect(uid) {
                        if (backStack.lastOrNull() == Onboarding) replaceRoute(ProfileRecovery)
                    }
                } else {
                    OnboardingScreen(
                        onAccountChanged = {
                            if (backStack.lastOrNull() == Onboarding) {
                                replaceRoute(if (AuthManager.isLoggedIn()) ProfileRecovery else Onboarding)
                            }
                        },
                        onLoginClick = { email ->
                            loginEmail = email
                            backStack.add(Login)
                        },
                        onOnboardingComplete = { profile ->
                            val account = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
                            if (backStack.lastOrNull() == Onboarding && account != null &&
                                UserManager.isProfileSetupPending(context, account)) {
                                UserManager.saveProfile(context, profile)
                                replaceRoute(profile.toMainApp())
                            }
                        },
                    )
                }
            }
            entry<Login> {
                if (AuthManager.isLoggedIn()) {
                    LaunchedEffect(Unit) {
                        if (backStack.lastOrNull() == Login) replaceRoute(ProfileRecovery)
                    }
                } else {
                    LoginScreen(
                        onBack = { if (backStack.size > 1) backStack.removeLastOrNull() else replaceRoute(Onboarding) },
                        onSignedIn = {
                            loginEmail = ""
                            replaceRoute(ProfileRecovery)
                        },
                        initialEmail = loginEmail,
                    )
                }
            }
            entry<ProfileRecovery> {
                ProfileRecoveryScreen(
                    onProfile = { profile -> replaceRoute(profile.toMainApp()) },
                    onResumeSetup = { replaceRoute(Onboarding) },
                    onSignedOut = { replaceRoute(if (AuthManager.isLoggedIn()) Login else Onboarding) },
                )
            }
            entry<MainApp> { key ->
                val uid = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
                val profile = remember(key, uid) { UserManager.loadProfile(context) }
                if (profile == null) {
                    LaunchedEffect(uid) { replaceRoute(if (uid != null) ProfileRecovery else Onboarding) }
                } else {
                    MainScreen(
                        userProfile = profile,
                        onLogout = { replaceRoute(Onboarding) },
                        onNavigateToTarot = { if (com.orbitara.astrology.data.RemoteAppConfig.isEnabled("tarot")) backStack.add(Tarot) },
                        onNavigateToVoid = { if (com.orbitara.astrology.data.RemoteAppConfig.isEnabled("orba")) backStack.add(Void) },
                        onNavigateToNatalWheel = { backStack.add(NatalWheel) }
                    )
                }
            }
            entry<Void> {
                val owner = remember { AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid }
                val ownerEpoch = remember { AccountScopedData.epoch.intValue }
                VoidScreen(
                    onDismiss = { backStack.removeLastOrNull() },
                    onLookCloser = { askPrompt ->
                        if (owner != null && AuthManager.getCurrentUser()?.uid == owner &&
                            AccountScopedData.epoch.intValue == ownerEpoch) {
                            AskDraftHandoff.offer(owner, askPrompt)
                            backStack.removeLastOrNull()
                            com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value = com.orbitara.astrology.data.DeepLinkTab.Ask
                        }
                    },
                )
            }
            entry<NatalWheel> {
                val context = LocalContext.current
                val owner = remember { AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid }
                val ownerEpoch = remember { AccountScopedData.epoch.intValue }
                val userProfile = owner?.takeIf { it == AuthManager.getCurrentUser()?.uid }
                    ?.let { UserManager.loadProfileForAccount(context, it) }
                if (userProfile != null && owner != null && AccountScopedData.epoch.intValue == ownerEpoch) {
                    NatalWheelScreen(
                        userProfile = userProfile,
                        onBack = { backStack.removeLastOrNull() },
                        onAskOracle = { askPrompt ->
                            if (AuthManager.getCurrentUser()?.uid == owner &&
                                AccountScopedData.epoch.intValue == ownerEpoch &&
                                UserManager.loadProfileForAccount(context, owner) == userProfile
                            ) {
                                com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = ""
                                com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = ""
                                com.orbitara.astrology.data.SubscriptionManager.prefillQuestion.value = ""
                                AskDraftHandoff.offer(owner, askPrompt)
                                backStack.removeLastOrNull()
                                com.orbitara.astrology.data.DeepLinkRouter.pendingTab.value = com.orbitara.astrology.data.DeepLinkTab.Ask
                            }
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
                            val owner = com.orbitara.astrology.data.AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
                            com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value = ""
                            com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = ""
                            com.orbitara.astrology.data.SubscriptionManager.prefillQuestion.value = ""
                            if (owner != null) AskDraftHandoff.offer(owner, askPrompt)
                            while (backStack.lastOrNull().let { it is TarotReading || it == Tarot }) backStack.removeLastOrNull()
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
