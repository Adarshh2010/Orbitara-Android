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
import com.orbitara.astrology.utils.LocalMotionPolicy

import com.orbitara.astrology.ui.components.PremiumOverlayDialogs

@OptIn(
    ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
@Composable
fun MainScreen(
    userProfile: UserProfile,
    onLogout: () -> Unit,
    onNavigateToTarot: () -> Unit,
    onNavigateToVoid: () -> Unit = {},
    onNavigateToNatalWheel: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val motionPolicy = LocalMotionPolicy.current
    // Saveable, not remembered. If the process is reclaimed while the camera (or any other
    // activity) is in front, a plain remember drops the user back on Home when they return
    // — which reads as "the app restarted". Restoring the tab is what lets the screen they
    // left, and its own saved state, come back exactly as it was.
    var selectedDestinationName by rememberSaveable { mutableStateOf(MainDestination.Home.name) }
    val selectedDestination = MainDestination.fromSavedName(selectedDestinationName)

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
    var destinationHistory by rememberSaveable { mutableStateOf(emptyList<String>()) }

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
    LaunchedEffect(selectedDestination) {
        AnalyticsManager.logScreenView(selectedDestination.analyticsName, "MainScreen")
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
    fun goToDestination(target: MainDestination) {
        if (target == selectedDestination) return
        destinationHistory = destinationHistory
            .filterNot { it == target.name }
            .plus(selectedDestination.name)
        selectedDestinationName = target.name
    }

    // Back retraces the tab route, then falls through to the system on the last one.
    //
    // Disabled once the history is empty rather than hardcoded to "not Home", so back from
    // the final tab in the route exits the app the way the platform expects instead of
    // bouncing to Home first.
    BackHandler(enabled = destinationHistory.isNotEmpty()) {
        selectedDestinationName = destinationHistory.last()
        destinationHistory = destinationHistory.dropLast(1)
    }

    LaunchedEffect(com.orbitara.astrology.data.SubscriptionManager.autoCategory.value) {
        val cat = com.orbitara.astrology.data.SubscriptionManager.autoCategory.value
        if (cat.isNotEmpty()) {
            goToDestination(MainDestination.Ask)
        }
    }

    LaunchedEffect(com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value) {
        val q = com.orbitara.astrology.data.SubscriptionManager.autoSubmitQuestion.value
        if (q.isNotEmpty()) {
            goToDestination(MainDestination.Ask)
        }
    }

    // A deep link leaves a destination in DeepLinkRouter; this is where it becomes a tab.
    // Keyed on the value rather than run once on entry, because a link can arrive at any
    // moment — on a warm app it comes through onNewIntent, long after this composable was
    // first composed.
    LaunchedEffect(DeepLinkRouter.pendingTab.value) {
        val target = DeepLinkRouter.pendingTab.value ?: return@LaunchedEffect
        goToDestination(
            when (target) {
                DeepLinkTab.Home -> MainDestination.Home
                DeepLinkTab.Ask -> MainDestination.Ask
                DeepLinkTab.Journal -> MainDestination.Journal
                DeepLinkTab.Explore -> MainDestination.Explore
                DeepLinkTab.Profile -> MainDestination.Profile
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
            // Content area — HorizontalPager for swipe navigation
            val pagerState = androidx.compose.foundation.pager.rememberPagerState(
                initialPage = MainDestination.fromSavedName(selectedDestinationName).ordinal,
                pageCount = { MainDestination.entries.size }
            )

            // Sync external navigation changes (like BottomNavBar clicks) to the pager
            LaunchedEffect(selectedDestinationName) {
                val targetPage = MainDestination.fromSavedName(selectedDestinationName).ordinal
                if (pagerState.currentPage != targetPage) {
                    if (motionPolicy.reduceMotion) {
                        pagerState.scrollToPage(targetPage)
                    } else {
                        pagerState.animateScrollToPage(targetPage)
                    }
                }
            }

            // Sync swipe gestures from the pager to the navigation state
            LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) {
                if (!pagerState.isScrollInProgress) {
                    val visibleDestination = MainDestination.entries[pagerState.currentPage]
                    if (selectedDestinationName != visibleDestination.name) {
                        goToDestination(visibleDestination)
                    }
                }
            }

            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = true
            ) { pageIndex ->
                val destination = MainDestination.entries[pageIndex]
                
                // Each tab keeps its own saved state across switches.
                tabStateHolder.SaveableStateProvider(key = destination.name) {
                    when (destination) {
                        MainDestination.Home -> HomeScreen(
                            userProfile = userProfile,
                            onAskQuestion = { goToDestination(MainDestination.Ask) },
                            onNavigateToVoid = onNavigateToVoid,
                            onNavigateToTarot = onNavigateToTarot,
                        )
                        MainDestination.Ask -> AskScreen(
                            userProfile = userProfile,
                            onNavigateToOrba = onNavigateToVoid,
                        )
                        MainDestination.Journal -> JournalScreen(
                            onNavigateBack = { goToDestination(MainDestination.Home) },
                            onNavigateToAsk = { goToDestination(MainDestination.Ask) }
                        )
                        MainDestination.Explore -> ExploreScreen(
                            userProfile = userProfile,
                            onNavigateToAsk = { goToDestination(MainDestination.Ask) },
                            onNavigateToTarot = onNavigateToTarot,
                            onNavigateToNatalWheel = onNavigateToNatalWheel,
                            onNavigateToOrba = onNavigateToVoid,
                        )
                        MainDestination.Profile -> ProfileScreen(
                            userProfile = userProfile,
                            onLogout = onLogout,
                            onNavigateToAsk = { goToDestination(MainDestination.Ask) }
                        )
                    }
                }
            }

            // Bottom navigation overlaid on top of content (hidden when keyboard is open)
            val isKeyboardOpen = WindowInsets.isImeVisible
            if (!isKeyboardOpen) {
                BottomNavBar(
                    selectedDestination = selectedDestination,
                    onItemSelected = ::goToDestination,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Dialog overlays
        PremiumOverlayDialogs()
    }
}
