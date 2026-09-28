package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.premium.BuyQuestionsScreen
import com.orbitara.astrology.ui.premium.CompatibilityReportPaywall
import com.orbitara.astrology.ui.premium.NatalChartUnlockScreen
import com.orbitara.astrology.ui.premium.PremiumScreen
import androidx.activity.compose.BackHandler
import com.orbitara.astrology.ui.premium.YearForecastPaywall

@Composable
fun PremiumOverlayDialogs() {
    val showPaywall by SubscriptionManager.showPaywallDialog
    val showWallet by SubscriptionManager.showWalletDialog
    val showNatalUnlock by SubscriptionManager.showNatalChartUnlock
    val showCompatibility by SubscriptionManager.showCompatibilityPaywall
    val showForecast2027 by SubscriptionManager.showForecast2027Paywall
    val showCelebration by SubscriptionManager.showProCelebrationScreen

    var showQuestionsScreen by remember { mutableStateOf(false) }

    LaunchedEffect(showWallet) {
        if (showWallet) {
            showQuestionsScreen = true
            SubscriptionManager.showWalletDialog.value = false
        }
    }

    val hasActiveOverlay = showCelebration || showForecast2027 || showCompatibility || showNatalUnlock || showQuestionsScreen || showPaywall

    // Master BackHandler: cleanly dismisses the topmost active overlay without altering tab history
    BackHandler(enabled = hasActiveOverlay) {
        when {
            showCelebration -> SubscriptionManager.showProCelebrationScreen.value = false
            showQuestionsScreen -> showQuestionsScreen = false
            showForecast2027 -> SubscriptionManager.showForecast2027Paywall.value = false
            showCompatibility -> SubscriptionManager.showCompatibilityPaywall.value = false
            showNatalUnlock -> SubscriptionManager.showNatalChartUnlock.value = false
            showPaywall -> SubscriptionManager.showPaywallDialog.value = false
        }
    }

    AnimatedVisibility(
        visible = showPaywall,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 350f)) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)) + fadeOut(animationSpec = tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(100f) // ensure it renders on top of everything
            .blockTouchesBelow()
    ) {
            PremiumScreen(
                onDismiss = { SubscriptionManager.showPaywallDialog.value = false }
            )
    }

    // Question Packs Screen (zIndex 104)
    AnimatedVisibility(
        visible = showQuestionsScreen,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 350f)) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)) + fadeOut(animationSpec = tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(104f)
            .blockTouchesBelow()
    ) {
        BuyQuestionsScreen(
            onDismiss = { showQuestionsScreen = false },
            onSeePro = {
                showQuestionsScreen = false
                SubscriptionManager.showPaywallDialog.value = true
            }
        )
    }

    // Above the subscription paywall (zIndex 101 vs 100). Both can be open at once —
    // a user can reach the subscription from elsewhere while the chart unlock is up —
    // and in that case the one they opened last is the one that must be on top.
    AnimatedVisibility(
        visible = showNatalUnlock,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 350f)) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)) + fadeOut(animationSpec = tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(101f)
            .blockTouchesBelow()
    ) {
        NatalChartUnlockScreen(
            onDismiss = { SubscriptionManager.showNatalChartUnlock.value = false }
        )
    }

    // Topmost (zIndex 102). The compatibility paywall can hand off to the subscription
    // paywall — a non-subscriber tapping "See Premium plans" — and during that handoff
    // both are briefly visible, so the one being left has to be underneath.
    AnimatedVisibility(
        visible = showCompatibility,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 350f)) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)) + fadeOut(animationSpec = tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(102f)
            .blockTouchesBelow()
    ) {
        CompatibilityReportPaywall(
            onDismiss = { SubscriptionManager.showCompatibilityPaywall.value = false }
        )
    }

    // Topmost Dossier Overlay (zIndex 103)
    AnimatedVisibility(
        visible = showForecast2027,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 350f)) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)) + fadeOut(animationSpec = tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(103f)
            .blockTouchesBelow()
    ) {
        YearForecastPaywall(
            onDismiss = { SubscriptionManager.showForecast2027Paywall.value = false }
        )
    }

    // Topmost Celebratory Overlay (zIndex 150)
    AnimatedVisibility(
        visible = showCelebration,
        enter = fadeIn(tween(300)) + scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 400f)),
        exit = fadeOut(tween(200)) + scaleOut(targetScale = 0.95f),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(150f)
            .blockTouchesBelow()
    ) {
        com.orbitara.astrology.ui.premium.ProCelebrationScreen(
            onDismiss = { SubscriptionManager.showProCelebrationScreen.value = false }
        )
    }
}
