package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.zIndex
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.premium.AskProOfferScreen
import com.orbitara.astrology.ui.premium.BuyCreditsScreen
import com.orbitara.astrology.ui.premium.CompatibilityReportPaywall
import com.orbitara.astrology.ui.premium.NatalChartUnlockScreen
import com.orbitara.astrology.ui.premium.PremiumScreen
import androidx.activity.compose.BackHandler
import com.orbitara.astrology.ui.premium.YearForecastPaywall

@Composable
fun PremiumOverlayDialogs(askSelected: Boolean = false) {
    val showPaywall by SubscriptionManager.showPaywallDialog
    val showWallet by SubscriptionManager.showWalletDialog
    val showNatalUnlock by SubscriptionManager.showNatalChartUnlock
    val showCompatibility by SubscriptionManager.showCompatibilityPaywall
    val showForecast2027 by SubscriptionManager.showForecast2027Paywall
    val showCelebration by SubscriptionManager.showProCelebrationScreen
    val pendingSuccess by com.orbitara.astrology.ui.premium.PurchaseSuccess.pending

    val accountEpoch = AccountScopedData.epoch.intValue
    var showCreditsScreen by remember(accountEpoch) { mutableStateOf(false) }
    var walletFromAsk by remember(accountEpoch) { mutableStateOf(false) }
    var planComparison by remember(accountEpoch) { mutableStateOf(false) }
    val comparingPlans = showCreditsScreen && showPaywall && planComparison

    LaunchedEffect(showPaywall) {
        if (!showPaywall) planComparison = false
    }

    // Control Center: with "forecast2027" switched off, the Your 2027 paywall is not opened for
    // anyone who has not bought it, whichever screen asked. Owners keep their report.
    val forecast2027Enabled = com.orbitara.astrology.data.RemoteAppConfig.state.collectAsState().value
        .isEnabled("forecast2027")
    LaunchedEffect(showForecast2027, forecast2027Enabled) {
        if (showForecast2027 && !forecast2027Enabled && !SubscriptionManager.hasForecast2027Access) {
            SubscriptionManager.showForecast2027Paywall.value = false
        }
    }

    LaunchedEffect(showWallet) {
        if (showWallet) {
            walletFromAsk = askSelected
            showCreditsScreen = true
            SubscriptionManager.showWalletDialog.value = false
        }
    }

    val hasActiveOverlay = pendingSuccess != null || showCelebration || showForecast2027 || showCompatibility || showNatalUnlock || showCreditsScreen || showPaywall

    val closeProPlans = {
        if (comparingPlans && accountEpoch == AccountScopedData.epoch.intValue && SubscriptionManager.isPremiumUser.value) {
            showCreditsScreen = false
        }
        SubscriptionManager.showPaywallDialog.value = false
    }

    // Master BackHandler: cleanly dismisses the topmost active overlay without altering tab history
    BackHandler(enabled = hasActiveOverlay) {
        when {
            pendingSuccess != null -> com.orbitara.astrology.ui.premium.PurchaseSuccess.pending.value = null
            showCelebration -> SubscriptionManager.showProCelebrationScreen.value = false
            comparingPlans -> closeProPlans()
            showCreditsScreen -> showCreditsScreen = false
            showForecast2027 -> SubscriptionManager.showForecast2027Paywall.value = false
            showCompatibility -> SubscriptionManager.showCompatibilityPaywall.value = false
            showNatalUnlock -> SubscriptionManager.showNatalChartUnlock.value = false
            showPaywall -> closeProPlans()
        }
    }

    AnimatedVisibility(
        visible = showPaywall,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 350f)) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)) + fadeOut(animationSpec = tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (comparingPlans) 105f else 100f)
            .blockTouchesBelow()
    ) {
        if (SubscriptionManager.paywallContext.value == PaywallContext.AskLimit) {
            AskProOfferScreen(onDismiss = closeProPlans)
        } else {
            PremiumScreen(onDismiss = closeProPlans, fromAskWallet = comparingPlans && walletFromAsk, fromWallet = comparingPlans)
        }
    }

    // Question Packs Screen (zIndex 104)
    AnimatedVisibility(
        visible = showCreditsScreen,
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 350f)) + fadeIn(animationSpec = tween(200)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)) + fadeOut(animationSpec = tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(104f)
            .then(if (comparingPlans) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier)
            .blockTouchesBelow()
    ) {
        BuyCreditsScreen(
            onDismiss = { showCreditsScreen = false },
            onSeePro = {
                SubscriptionManager.showPaywall()
                planComparison = SubscriptionManager.showPaywallDialog.value
            },
            isForeground = !comparingPlans,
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

    // Topmost: the purchase confirmation (zIndex 150). The screen draws its own entrance.
    AnimatedVisibility(
        visible = showCelebration,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(150f)
            .blockTouchesBelow()
    ) {
        com.orbitara.astrology.ui.premium.ProCelebrationScreen(
            onDismiss = {
                SubscriptionManager.showProCelebrationScreen.value = false
            }
        )
    }

    // The natal chart (and any other purchase whose paywall closes on success) confirms here.
    var lastSuccess by remember { mutableStateOf<com.orbitara.astrology.ui.premium.UnlockedProduct?>(null) }
    LaunchedEffect(pendingSuccess) { pendingSuccess?.let { lastSuccess = it } }
    AnimatedVisibility(
        visible = pendingSuccess != null,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(200)),
        modifier = Modifier
            .fillMaxSize()
            .zIndex(151f)
            .blockTouchesBelow()
    ) {
        val product = pendingSuccess ?: lastSuccess
        if (product != null) {
            com.orbitara.astrology.ui.premium.PremiumUnlockSuccess(
                product = product,
                onPrimaryAction = {
                    com.orbitara.astrology.ui.premium.PurchaseSuccess.pending.value = null
                    com.orbitara.astrology.ui.premium.primaryActionFor(product)
                },
                onDismiss = { com.orbitara.astrology.ui.premium.PurchaseSuccess.pending.value = null },
            )
        }
    }
}
