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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.DeepLinkTab
import com.orbitara.astrology.data.JournalManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.askSession
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.home.HomeScreen
import com.orbitara.astrology.ui.ask.AskScreen
import com.orbitara.astrology.ui.explore.ExploreScreen
import com.orbitara.astrology.ui.profile.ProfileScreen
import com.orbitara.astrology.ui.journal.JournalScreen
import com.orbitara.astrology.viewmodel.AskViewModel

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
    val isKeyboardOpen = WindowInsets.isImeVisible
    val askViewModel: AskViewModel = viewModel()
    val resumeCategory by askSession.resumeCategory.collectAsState()
    // Load "your person" before any tab reads it (Ask checks it for love questions).
    val yourPersonContext = androidx.compose.ui.platform.LocalContext.current
    remember(yourPersonContext) {
        com.orbitara.astrology.data.partner.YourPerson.load(yourPersonContext)
        true
    }
    // The Sunday email is written for the reader's rising sign; keep the backend's copy current.
    LaunchedEffect(userProfile.birthTime, userProfile.birthPlace, userProfile.birthYear, userProfile.birthMonth, userProfile.birthDay) {
        if (com.orbitara.astrology.data.AuthManager.getCurrentUser()?.isAnonymous == false) {
            runCatching { com.orbitara.astrology.data.WeeklyEmailPrefs.sync(userProfile) }
        }
    }
    val destinations = remember { MainDestination.entries }
    val coroutineScope = rememberCoroutineScope()

    var selectedDestinationName by rememberSaveable {
        mutableStateOf(
            if (com.orbitara.astrology.data.UserManager.consumeLandInAsk(yourPersonContext)) {
                MainDestination.Ask.name
            } else {
                MainDestination.Home.name
            }
        )
    }
    val selectedDestination = MainDestination.fromSavedName(selectedDestinationName)
    var savedReadingsRequest by remember { mutableStateOf<JournalManager.Session?>(null) }

    var destinationHistory by rememberSaveable { mutableStateOf(emptyList<String>()) }

    val tabStateHolder = rememberSaveableStateHolder()

    val initialIndex = remember {
        destinations.indexOfFirst { it.name == selectedDestinationName }.coerceAtLeast(0)
    }
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = initialIndex,
        pageCount = { destinations.size }
    )

    var isProgrammaticScroll by remember { mutableStateOf(false) }

    // Deep Reading is off every time the reader arrives on a tab, by swipe or by tap. Only a
    // tap on the switch in the Ask header turns it on (Pro only; a free tap opens the paywall).
    LaunchedEffect(pagerState.currentPage) {
        SubscriptionManager.setDeepAnalysisEnabled(false)
    }

    // Synchronize manual pager swipe gestures to selected destination & analytics
    LaunchedEffect(pagerState.currentPage) {
        if (isProgrammaticScroll) return@LaunchedEffect
        val pageDest = destinations[pagerState.currentPage]
        if (pageDest.name != selectedDestinationName) {
            destinationHistory = destinationHistory
                .filterNot { it == pageDest.name }
                .plus(selectedDestinationName)
            selectedDestinationName = pageDest.name
        }
    }

    LaunchedEffect(selectedDestination) {
        if (selectedDestination != MainDestination.Journal) savedReadingsRequest = null
        AnalyticsManager.logScreenView(selectedDestination.analyticsName, "MainScreen")
    }

    val liveProfile by com.orbitara.astrology.data.UserManager.profileFlow.collectAsState()
    // Control Center flag for the Journal tab. The tab itself stays (see FeaturePausedState).
    val appConfig by com.orbitara.astrology.data.RemoteAppConfig.state.collectAsState()
    val journalEnabled = appConfig.isEnabled("journal")
    val effectiveProfile = liveProfile ?: userProfile

    // Tab taps keep each destination’s state and return path. Adjacent tabs move together.
    val reduceTabMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    // Opacity of the tab pages: 1 except for the moment a far tab jump dissolves.
    val pagerFade = remember { androidx.compose.animation.core.Animatable(1f) }
    var tabSwitchJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var tabSwitchRevision by remember { mutableStateOf(0) }
    fun goToDestination(target: MainDestination) {
        if (target == selectedDestination && pagerState.currentPage == target.ordinal) return
        destinationHistory = destinationHistory
            .filterNot { it == target.name }
            .plus(selectedDestination.name)
        selectedDestinationName = target.name
        tabSwitchRevision += 1
        val revision = tabSwitchRevision
        tabSwitchJob?.cancel()
        isProgrammaticScroll = true
        tabSwitchJob = coroutineScope.launch {
            try {
                when {
                    reduceTabMotion -> {
                        pagerFade.snapTo(1f)
                        pagerState.scrollToPage(target.ordinal)
                    }
                    kotlin.math.abs(pagerState.currentPage - target.ordinal) == 1 -> {
                        pagerFade.snapTo(1f)
                        pagerState.animateScrollToPage(target.ordinal, animationSpec = androidx.compose.animation.core.tween(240))
                    }
                    // A longer jump dissolves instead of cutting or sliding past the tabs between.
                    else -> {
                        pagerFade.animateTo(0f, androidx.compose.animation.core.tween(90))
                        pagerState.scrollToPage(target.ordinal)
                        pagerFade.animateTo(1f, androidx.compose.animation.core.tween(180))
                    }
                }
            } finally {
                // A newer switch owns the fade when this one was cancelled by it.
                if (revision == tabSwitchRevision) {
                    isProgrammaticScroll = false
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { pagerFade.snapTo(1f) }
                }
            }
        }
    }

    val hasActiveOverlay = SubscriptionManager.showPaywallDialog.value ||
        SubscriptionManager.showWalletDialog.value ||
        SubscriptionManager.showNatalChartUnlock.value ||
        SubscriptionManager.showCompatibilityPaywall.value ||
        SubscriptionManager.showForecast2027Paywall.value ||
        SubscriptionManager.showProCelebrationScreen.value ||
        com.orbitara.astrology.ui.premium.PurchaseSuccess.pending.value != null

    // Back retraces the tab route, then falls through to the system on the last one.
    BackHandler(enabled = !hasActiveOverlay && (destinationHistory.isNotEmpty() || pagerState.currentPage != 0)) {
        tabSwitchRevision += 1
        tabSwitchJob?.cancel()
        if (destinationHistory.isNotEmpty()) {
            val last = destinationHistory.last()
            destinationHistory = destinationHistory.dropLast(1)
            selectedDestinationName = last
            val targetIndex = destinations.indexOfFirst { it.name == last }.coerceAtLeast(0)
            isProgrammaticScroll = true
            coroutineScope.launch {
                try {
                    pagerFade.snapTo(1f)
                    // Back moves the way forward did: one tab over slides, a longer jump cuts.
                    if (!reduceTabMotion && kotlin.math.abs(pagerState.currentPage - targetIndex) == 1) {
                        pagerState.animateScrollToPage(targetIndex, animationSpec = androidx.compose.animation.core.tween(240))
                    } else pagerState.scrollToPage(targetIndex)
                } finally {
                    isProgrammaticScroll = false
                }
            }
        } else if (pagerState.currentPage != 0) {
            isProgrammaticScroll = true
            coroutineScope.launch {
                try {
                    pagerFade.snapTo(1f)
                    pagerState.scrollToPage(0)
                } finally {
                    isProgrammaticScroll = false
                }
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

    // "See my chart" on the natal chart purchase confirmation: open the chart wheel, which
    // then opens the PDF studio.
    LaunchedEffect(com.orbitara.astrology.ui.premium.PurchaseSuccess.openNatalChartRequested.value) {
        if (com.orbitara.astrology.ui.premium.PurchaseSuccess.openNatalChartRequested.value) {
            com.orbitara.astrology.ui.premium.PurchaseSuccess.openNatalChartRequested.value = false
            com.orbitara.astrology.ui.premium.PurchaseSuccess.openPrintStudioRequested.value = true
            onNavigateToNatalWheel()
        }
    }

    LaunchedEffect(DeepLinkRouter.openNatalWheel.value) {
        if (DeepLinkRouter.openNatalWheel.value) {
            DeepLinkRouter.openNatalWheel.value = false
            onNavigateToNatalWheel()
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
        // The dock slims to its icons while a reading scrolls down, and returns on the way up.
        var dockCollapsed by remember { mutableStateOf(false) }
        val dockScroll = remember {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                override fun onPostScroll(
                    consumed: androidx.compose.ui.geometry.Offset,
                    available: androidx.compose.ui.geometry.Offset,
                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                ): androidx.compose.ui.geometry.Offset {
                    if (consumed.y < -6f) dockCollapsed = true
                    else if (consumed.y > 6f || available.y > 0f) dockCollapsed = false
                    return androidx.compose.ui.geometry.Offset.Zero
                }
            }
        }
        LaunchedEffect(pagerState.currentPage) { dockCollapsed = false }
        Box(modifier = Modifier.fillMaxSize().nestedScroll(dockScroll)) {
            // Ultra-responsive, buttery smooth 120fps HorizontalPager
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 0,
                flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessHigh
                    )
                ),
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = pagerFade.value }
            ) { page ->
                val destination = destinations[page]
                // Ask drafts, sheets and scroll positions must not restore into a new chat
                // after process death. Rotation and tab switches retain the same key.
                val stateKey = if (destination == MainDestination.Ask) {
                    "Ask:${com.orbitara.astrology.data.askSession.id}:${com.orbitara.astrology.data.AccountScopedData.epoch.intValue}"
                } else destination.name
                tabStateHolder.SaveableStateProvider(key = stateKey) {
                    when (destination) {
                        MainDestination.Home -> HomeScreen(
                            userProfile = effectiveProfile,
                            onAskQuestion = { goToDestination(MainDestination.Ask) },
                            onNavigateToVoid = onNavigateToVoid,
                            onNavigateToTarot = onNavigateToTarot,
                            onNavigateToProfile = { goToDestination(MainDestination.Profile) },
                            onContinueAsk = resumeCategory?.let { category ->
                                {
                                    if (askSession.resumeCategory.value == category) {
                                        askViewModel.loadHistories(yourPersonContext, category)
                                        askViewModel.setCategory(category)
                                        goToDestination(MainDestination.Ask)
                                    }
                                }
                            },
                        )
                        MainDestination.Ask -> AskScreen(
                            userProfile = effectiveProfile,
                            onNavigateToOrba = onNavigateToVoid,
                            isVisible = selectedDestination == MainDestination.Ask && pagerState.currentPage == MainDestination.Ask.ordinal,
                            viewModel = askViewModel,
                            onOpenSavedReadings = if (journalEnabled) {
                                {
                                    savedReadingsRequest = JournalManager.session()
                                    goToDestination(MainDestination.Journal)
                                }
                            } else null,
                        )
                        MainDestination.Journal -> if (journalEnabled) {
                            JournalScreen(
                                onNavigateBack = { goToDestination(MainDestination.Home) },
                                onNavigateToAsk = { goToDestination(MainDestination.Ask) },
                                openSavedReadings = selectedDestination == MainDestination.Journal &&
                                    savedReadingsRequest?.let(JournalManager::isCurrent) == true,
                                onSavedReadingsOpened = { savedReadingsRequest = null },
                            )
                        } else {
                            com.orbitara.astrology.ui.gate.FeaturePausedState(
                                featureName = "Journal",
                                body = "We're making a few changes to the journal. Everything " +
                                    "you've written is kept safe and will be here when it returns.",
                                actionLabel = "Back to Today",
                                onAction = { goToDestination(MainDestination.Home) },
                            )
                        }
                        MainDestination.Explore -> ExploreScreen(
                            userProfile = effectiveProfile,
                            onNavigateToAsk = { goToDestination(MainDestination.Ask) },
                            onNavigateToTarot = onNavigateToTarot,
                            onNavigateToNatalWheel = onNavigateToNatalWheel,
                            onNavigateToOrba = onNavigateToVoid,
                            onNavigateToJournal = { goToDestination(MainDestination.Journal) },
                        )
                        MainDestination.Profile -> ProfileScreen(
                            userProfile = effectiveProfile,
                            onLogout = onLogout,
                            onNavigateToAsk = { goToDestination(MainDestination.Ask) },
                            onOpenBirthChart = onNavigateToNatalWheel,
                            onNavigateToJournal = { goToDestination(MainDestination.Journal) },
                        )
                    }
                }
            }

            // Bottom navigation overlaid on top of content; it slides away while the keyboard is
            // open or a full-screen page inside a tab is showing.
            androidx.compose.animation.AnimatedVisibility(
                visible = !isKeyboardOpen && !TabBarVisibility.hidden,
                enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(com.orbitara.astrology.theme.CosmicMotion.Standard, easing = com.orbitara.astrology.theme.CosmicMotion.EmphasizedDecelerate)) { it } +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(com.orbitara.astrology.theme.CosmicMotion.Quick)),
                exit = androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(com.orbitara.astrology.theme.CosmicMotion.Quick, easing = com.orbitara.astrology.theme.CosmicMotion.EmphasizedAccelerate)) { it } +
                    androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(com.orbitara.astrology.theme.CosmicMotion.Instant)),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                val current = destinations[pagerState.currentPage]
                BottomNavBar(
                    selectedDestination = current,
                    onItemSelected = ::goToDestination,
                    onItemReselected = {
                        dockCollapsed = false
                        TabReselect.request(it)
                    },
                    // Ask keeps its composer and Profile its chart actions pinned to the dock.
                    collapsed = dockCollapsed && current != MainDestination.Ask && current != MainDestination.Profile,
                )
            }
        }

        // "Your person": one full-screen page over any tab (below the paywalls, which may
        // open from it). It loads the cached person on first composition.
        com.orbitara.astrology.ui.partner.YourPersonOverlay(
            userProfile = userProfile,
            onAsk = { goToDestination(MainDestination.Ask) },
        )

        // Dialog overlays
        PremiumOverlayDialogs(askSelected = selectedDestination == MainDestination.Ask)

        // Global Floating Toast Notification Host
        com.orbitara.astrology.ui.components.OrbitaraToastHost(
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}
