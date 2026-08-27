package com.orbitara.astrology.ui.main

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.DeepLinkTab
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.ui.home.HomeScreen
import com.orbitara.astrology.ui.ask.AskScreen
import com.orbitara.astrology.ui.explore.ExploreScreen
import com.orbitara.astrology.ui.profile.ProfileScreen
import com.orbitara.astrology.ui.journal.JournalScreen

import com.orbitara.astrology.ui.components.PremiumOverlayDialogs

/**
 * Screen names for the five tabs.
 *
 * Numbered for the same reason the onboarding steps are: Firebase lists screen names
 * alphabetically, and the bar order is the thing worth reading — "which tab do people
 * actually live in" is unanswerable if Ask sorts above Home.
 *
 * The index is the tab identity here, matching the `when` in [MainScreen]; a name added
 * without a branch would be dead, and a branch added without a name reports as unknown
 * rather than silently as Home.
 */
private fun mainTabScreenName(tab: Int): String = when (tab) {
    0 -> "Tab_0_Home"
    1 -> "Tab_1_Ask"
    2 -> "Tab_2_Journal"
    3 -> "Tab_3_Explore"
    4 -> "Tab_4_Orba"
    5 -> "Tab_5_Profile"
    else -> "Tab_Unknown_$tab"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(
    userProfile: UserProfile,
    onLogout: () -> Unit,
    onNavigateToTarot: () -> Unit,
    onNavigateToVoid: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Saveable, not remembered. If the process is reclaimed while the camera (or any other
    // activity) is in front, a plain remember drops the user back on Home when they return
    // — which reads as "the app restarted". Restoring the tab is what lets the screen they
    // left, and its own saved state, come back exactly as it was.
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    /**
     * Tabs visited, oldest first, so back retraces the route the user actually took.
     *
     * Back previously jumped straight to Home from any tab, which meant Explore -> Ask ->
     * back landed on Home rather than Explore. On Android that reads as the back button
     * being broken, because every other app returns you to where you came from.
     *
     * A tab is removed from the history when it is re-entered, so the list holds each tab at
     * most once and cannot grow without bound. Saveable, so the route survives the process
     * being reclaimed behind the camera or a billing sheet.
     */
    var tabHistory = rememberSaveable { mutableListOf<Int>() }

    /**
     * Keeps each tab's saved state alive while another tab is on screen.
     *
     * Without this the AnimatedContent below disposes the outgoing tab's composition
     * entirely, so every `remember` inside it is destroyed: scroll position, open sheets,
     * a half-filled compatibility form, the Explore report you had open. Worse, Home's
     * LaunchedEffect chain re-runs on every return — geocoding, an ephemeris fetch and a
     * dashboard-question generation — so switching tabs twice costs two full sets of
     * network calls and dumps the user back at the top of a 1,400-line scroll.
     *
     * SaveableStateHolder gives each tab its own saved-state registry, keyed by tab, and
     * restores it when the tab comes back. This is the single cheapest change in the app
     * for how much it affects perceived quality.
     */
    val tabStateHolder = rememberSaveableStateHolder()

    // One screen_view per tab, keyed on the tab itself. A tab re-entered later fires
    // again — that repeat is the engagement signal — while a recomposition does not.
    LaunchedEffect(selectedTab) {
        AnalyticsManager.logScreenView(mainTabScreenName(selectedTab), "MainScreen")
    }

    LaunchedEffect(userProfile) {
        CosmicOracleManager.initialize(userProfile)
    }

    /**
     * Switch tabs, recording where we came from so back can return there.
     *
     * Every path that changes the tab goes through here — the nav bar, the cross-tab
     * callbacks, deep links and the notification auto-ask. A caller that set `selectedTab`
     * directly would leave a gap in the history, and the gap only shows up as a back press
     * that goes somewhere unexpected, which is not a bug anyone reproduces on purpose.
     */
    fun goToTab(target: Int) {
        if (target == 4) {
            onNavigateToVoid()
            return
        }
        if (target == selectedTab) return
        tabHistory.remove(target)
        tabHistory.add(selectedTab)
        selectedTab = target
    }

    // Back retraces the tab route, then falls through to the system on the last one.
    //
    // Disabled once the history is empty rather than hardcoded to "not Home", so back from
    // the final tab in the route exits the app the way the platform expects instead of
    // bouncing to Home first.
    BackHandler(enabled = tabHistory.isNotEmpty()) {
        selectedTab = tabHistory.removeAt(tabHistory.lastIndex)
    }

    LaunchedEffect(com.orbitara.astrology.data.SubscriptionManager.autoCategory.value) {
        val cat = com.orbitara.astrology.data.SubscriptionManager.autoCategory.value
        if (cat.isNotEmpty()) {
            goToTab(1) // Switch to AskScreen, recording the tab we were on
            com.orbitara.astrology.data.SubscriptionManager.autoCategory.value = "" // Clear to prevent re-trigger
        }
    }

    LaunchedEffect(com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value) {
        val q = com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value
        if (q.isNotEmpty()) {
            goToTab(1) // Switch to AskScreen
        }
    }

    // A deep link leaves a destination in DeepLinkRouter; this is where it becomes a tab.
    // Keyed on the value rather than run once on entry, because a link can arrive at any
    // moment — on a warm app it comes through onNewIntent, long after this composable was
    // first composed.
    LaunchedEffect(DeepLinkRouter.pendingTab.value) {
        val target = DeepLinkRouter.pendingTab.value ?: return@LaunchedEffect
        goToTab(
            when (target) {
                DeepLinkTab.Home -> 0
                DeepLinkTab.Ask -> 1
                DeepLinkTab.Journal -> 2
                DeepLinkTab.Explore -> 3
                DeepLinkTab.Profile -> 5
                DeepLinkTab.Tarot -> {
                    DeepLinkRouter.pendingTab.value = null
                    onNavigateToTarot()
                    return@LaunchedEffect
                }
            }
        )
        // Cleared the moment it is acted on. Left in place it would re-navigate every time
        // this effect restarts — pulling the user back out of whatever they opened next.
        DeepLinkRouter.pendingTab.value = null
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Content area — directional slide based on tab index for iOS-grade feel
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val isMovingRight = targetState > initialState
                    val slideDistance = 60
                    val enterSpec = spring<IntOffset>(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                    val fadeSpec = tween<Float>(220)

                    (slideInHorizontally(enterSpec) { if (isMovingRight) slideDistance else -slideDistance } +
                            fadeIn(fadeSpec)) togetherWith
                            (slideOutHorizontally(tween(200)) { if (isMovingRight) -slideDistance else slideDistance } +
                                    fadeOut(fadeSpec))
                },
                label = "tab_content",
            ) { tab ->
                // Each tab keeps its own saved state across switches. The key is the tab
                // index, which is already this app's tab identity everywhere else.
                tabStateHolder.SaveableStateProvider(key = tab) {
                    when (tab) {
                        0 -> HomeScreen(
                            userProfile = userProfile,
                            onAskQuestion = { goToTab(1) },
                            onNavigateToVoid = onNavigateToVoid,
                        )
                        1 -> AskScreen(userProfile = userProfile)
                        2 -> JournalScreen(
                            onNavigateBack = { goToTab(0) },
                            onNavigateToAsk = { goToTab(1) }
                        )
                        3 -> ExploreScreen(
                            userProfile = userProfile,
                            onNavigateToAsk = { goToTab(1) },
                            onNavigateToTarot = onNavigateToTarot
                        )
                        5 -> ProfileScreen(
                            userProfile = userProfile,
                            onLogout = onLogout,
                            onNavigateToAsk = { goToTab(1) }
                        )
                    }
                }
            }

            // Bottom navigation overlaid on top of content (hidden when keyboard is open)
            val isKeyboardOpen = WindowInsets.isImeVisible
            if (!isKeyboardOpen) {
                BottomNavBar(
                    selectedIndex = selectedTab,
                    onItemSelected = { goToTab(it) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Dialog overlays
        PremiumOverlayDialogs()
    }
}
