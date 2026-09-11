package com.orbitara.astrology.ui.main

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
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
    // Saveable, not remembered. If the process is reclaimed while the camera (or any other
    // activity) is in front, a plain remember drops the user back on Home when they return
    // — which reads as "the app restarted". Restoring the tab is what lets the screen they
    // left, and its own saved state, come back exactly as it was.
    val destinations = remember { MainDestination.entries }
    val coroutineScope = rememberCoroutineScope()

    var selectedDestinationName by rememberSaveable { mutableStateOf(MainDestination.Home.name) }
    val selectedDestination = MainDestination.fromSavedName(selectedDestinationName)

    var destinationHistory by rememberSaveable { mutableStateOf(emptyList<String>()) }

    val tabStateHolder = rememberSaveableStateHolder()

    val initialIndex = remember {
        destinations.indexOfFirst { it.name == selectedDestinationName }.coerceAtLeast(0)
    }
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = initialIndex,
        pageCount = { destinations.size }
    )

    // Synchronize pager swipe gestures to selected destination & analytics
    LaunchedEffect(pagerState.currentPage) {
        val pageDest = destinations[pagerState.currentPage]
        if (pageDest.name != selectedDestinationName) {
            destinationHistory = destinationHistory
                .filterNot { it == pageDest.name }
                .plus(selectedDestinationName)
            selectedDestinationName = pageDest.name
        }
    }

    LaunchedEffect(selectedDestination) {
        AnalyticsManager.logScreenView(selectedDestination.analyticsName, "MainScreen")
    }

    LaunchedEffect(userProfile) {
        CosmicOracleManager.initialize(userProfile)
    }

    /**
     * Switch tabs smoothly with 120fps animated scroll.
     */
    fun goToDestination(target: MainDestination) {
        if (target == selectedDestination && pagerState.currentPage == target.ordinal) return
        destinationHistory = destinationHistory
            .filterNot { it == target.name }
            .plus(selectedDestination.name)
        selectedDestinationName = target.name
        coroutineScope.launch {
            pagerState.animateScrollToPage(target.ordinal)
        }
    }

    // Back retraces the tab route, then falls through to the system on the last one.
    BackHandler(enabled = destinationHistory.isNotEmpty() || pagerState.currentPage != 0) {
        if (destinationHistory.isNotEmpty()) {
            val last = destinationHistory.last()
            destinationHistory = destinationHistory.dropLast(1)
            selectedDestinationName = last
            val targetIndex = destinations.indexOfFirst { it.name == last }.coerceAtLeast(0)
            coroutineScope.launch {
                pagerState.animateScrollToPage(targetIndex)
            }
        } else if (pagerState.currentPage != 0) {
            coroutineScope.launch {
                pagerState.animateScrollToPage(0)
            }
        }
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
        DeepLinkRouter.pendingTab.value = null
    }

    val isDarkMain = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    Box(modifier = modifier.fillMaxSize().background(com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas)) {
        if (isDarkMain) {
            com.orbitara.astrology.ui.components.VideoBackground(
                rawResId = com.orbitara.astrology.theme.CosmicVideo.GALAXY_GOLD,
                modifier = Modifier.fillMaxSize(),
                overlayColor = com.orbitara.astrology.theme.CosmicVideo.GALAXY_GOLD_SCRIM
            )
        }
        Box(modifier = Modifier.fillMaxSize()) {
            // High-performance 120fps HorizontalPager with beyondViewportPageCount for zero-hitch swiping
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val destination = destinations[page]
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
                    selectedDestination = destinations[pagerState.currentPage],
                    onItemSelected = ::goToDestination,
                    currentFractionProvider = {
                        pagerState.currentPage + pagerState.currentPageOffsetFraction
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // Dialog overlays
        PremiumOverlayDialogs()

        // Global Floating Toast Notification Host
        com.orbitara.astrology.ui.components.OrbitaraToastHost(
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

