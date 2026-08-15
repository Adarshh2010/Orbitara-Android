package com.orbitara.astrology.ui.onboarding

import androidx.compose.runtime.Composable
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.ui.premium.PremiumScreen

/**
 * The subscription offer at the end of onboarding.
 *
 * ### Why this is now four lines
 *
 * It used to be 463 lines implementing a *third* independent paywall design: its own
 * `PricingPlan` data class, its own two stacked feature cards with five bullet points each, its
 * own star-glyph Canvas for the bullets, three "trust badges", and its own price formatting — and
 * then, on tap, it opened **RevenueCat's stock `PaywallDialog`**, a fourth visual language
 * entirely, to take the actual payment.
 *
 * So a new user's first purchase experience was: an Orbitara-styled pricing page, followed by a
 * RevenueCat-templated sheet, and if they came back later through a feature gate, a completely
 * different Orbitara paywall with different copy and different plan cards. Three designs and two
 * checkout flows for one product.
 *
 * The plans, the prices, the savings calculation, the renewal disclosure, the restore path, the
 * analytics and the success moment all now come from [PremiumScreen], which is the one place any
 * of that is defined. This screen's only remaining job is to say *when* it appears and where
 * "not now" goes — which is genuinely all an onboarding step should own.
 *
 * ### What this fixes beyond consistency
 *
 * - **The RevenueCat dialog bypassed `BillingManager.purchaseSubscription`.** It called
 *   `handleCustomerInfo` from its listener, which reconciles entitlement correctly, but it never
 *   emitted `begin_checkout`, `purchase`, `purchase_failed` or the CTA/plan-selection events. The
 *   onboarding funnel — the highest-volume purchase surface in any app — was therefore the one
 *   with no purchase analytics at all.
 * - **A cancelled or failed purchase in that dialog did nothing observable.** There was no
 *   `PurchaseResult` path, so a declined card looked identical to a dismissal.
 * - **`showPlans` was initialised `true` while a `LaunchedEffect` still set it after a delay**,
 *   leaving dead sequencing code whose only surviving effect was gating the "Maybe Later" escape
 *   hatch behind `showTrust`'s timing on some recompositions.
 *
 * @param onComplete advances onboarding. Called for both outcomes deliberately: a completed
 *   purchase and a declined one both mean "this step is finished". The entitlement, not this
 *   callback, decides what the user can do next.
 */
@Composable
fun PricingScreen(
    onComplete: () -> Unit = {},
) {
    PremiumScreen(
        onDismiss = onComplete,
        onNavigateToCredits = {}
    )
}
