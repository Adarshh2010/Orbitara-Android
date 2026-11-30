package com.orbitara.astrology.ui.premium

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.orbitara.astrology.data.DeepLinkRouter
import com.orbitara.astrology.data.DeepLinkTab
import com.orbitara.astrology.data.ProWelcomeAction
import com.orbitara.astrology.data.SubscriptionManager

/**
 * App-wide purchase confirmations that outlive the paywall that sold them.
 *
 * Pro and the natal chart are bought on paywalls that close on success, so their confirmation
 * is shown by `PremiumOverlayDialogs` from here. Report, question-pack and partner-change
 * purchases confirm inside their own screens with the same [PremiumUnlockSuccess].
 */
object PurchaseSuccess {
    /** A confirmation waiting to be shown by the global overlay host (null when none). */
    val pending = mutableStateOf<UnlockedProduct?>(null)

    /**
     * Raised by the natal chart confirmation's "See my chart". The main screen consumes it and
     * opens the chart wheel; on the wheel itself, the wheel consumes it and opens the studio.
     */
    val openNatalChartRequested = mutableStateOf(false)

    /** Set by the main screen as it opens the wheel; the wheel opens its PDF studio. */
    val openPrintStudioRequested = mutableStateOf(false)

    fun show(product: UnlockedProduct) {
        pending.value = product
    }
}

/**
 * The Pro confirmation, kept under its old name for the overlay host and the admin preview.
 * The primary action returns to the feature that opened checkout or introduces Ask.
 */
@Composable
fun ProCelebrationScreen(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val planTitle = SubscriptionManager.celebrationPlanTitle.value
    val action = SubscriptionManager.celebrationAction.value
    PremiumUnlockSuccess(
        product = UnlockedProduct.Pro(planTitle, action.label),
        onPrimaryAction = {
            if (action == ProWelcomeAction.START_ASKING) DeepLinkRouter.pendingTab.value = DeepLinkTab.Ask
            onDismiss()
        },
        onDismiss = onDismiss,
        modifier = modifier,
    )
}

/** The primary action for a confirmation shown by the global host. */
fun primaryActionFor(product: UnlockedProduct) {
    when (product) {
        is UnlockedProduct.NatalChart -> PurchaseSuccess.openNatalChartRequested.value = true
        is UnlockedProduct.Pro, is UnlockedProduct.Credits ->
            DeepLinkRouter.pendingTab.value = DeepLinkTab.Ask
        else -> Unit
    }
}
