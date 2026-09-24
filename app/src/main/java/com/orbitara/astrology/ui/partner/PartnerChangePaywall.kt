package com.orbitara.astrology.ui.partner

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.partner.YourPerson
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet

/**
 * Shown when both free changes of "your person" in the rolling 15 days are used. Buys one
 * `orbitara_partner_change` (consumable) through [BillingManager.purchasePartnerChange].
 * The price always comes from the store package; while it loads, no price is shown.
 */
@Composable
fun PartnerChangePaywall(
    personName: String?,
    nextFreeChangeAt: Long?,
    onDismiss: () -> Unit,
    onPurchased: () -> Unit,
) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors

    val billing = SubscriptionManager.billingManager
    val pkg by billing?.partnerChangePackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val offeringsLoaded by billing?.offeringsLoaded?.collectAsState(initial = false)
        ?: remember { mutableStateOf(true) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    val surface = AnalyticsManager.PaywallSurface.PartnerChange
    val result = purchaseState.result
    val mine = purchaseState.surface == surface
    val processing = mine && result is PurchaseResult.InProgress
    val price = pkg?.product?.price?.formatted

    var message by remember { mutableStateOf<String?>(null) }
    var restoreTapped by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { if (showTerms) showTerms = false else onDismiss() }

    LaunchedEffect(Unit) {
        AnalyticsManager.logPaywallViewed(surface, "partner_change_limit")
        if (billing != null && pkg == null) billing.refreshOfferings()
    }

    LaunchedEffect(result, purchaseState.surface) {
        if (mine) {
            when (result) {
                is PurchaseResult.Success -> {
                    billing?.consumePurchaseResult()
                    if (result.deliveryPending) message = result.message else onPurchased()
                }
                is PurchaseResult.Error -> {
                    message = result.message
                    billing?.consumePurchaseResult()
                }
                PurchaseResult.Cancelled -> billing?.consumePurchaseResult()
                else -> Unit
            }
        } else if (restoreTapped && purchaseState.surface == null) {
            when (result) {
                is PurchaseResult.Success, is PurchaseResult.Error -> {
                    restoreTapped = false
                    YourPerson.refreshAsync(context)
                    message = if (result is PurchaseResult.Success) result.message
                        else (result as PurchaseResult.Error).message
                }
                else -> Unit
            }
        }
    }

    val name = personName?.takeIf { it.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.canvas),
    ) {
        EngravedSky(
            plate = SkyPlate.CYGNUS,
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.55f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .pressable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp),
            ) {
                Spacer(Modifier.height(36.dp))
                TodayEyebrow("One more change")
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Letting go isn't easy.",
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 40.sp,
                        lineHeight = 46.sp,
                    ),
                    color = c.ink,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "You've already changed your person twice this fortnight.",
                    style = TodayBody,
                    color = c.inkSecondary,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = buildString {
                        if (name != null) append("$name stays your person for now. ")
                        if (nextFreeChangeAt != null) {
                            append("Your next free change opens on ${formatPartnerMillis(nextFreeChangeAt)}.")
                        } else {
                            append("A free change opens again once 15 days have passed.")
                        }
                    },
                    style = TodayBody,
                    color = c.inkSecondary,
                )

                Spacer(Modifier.height(32.dp))
                TodayHairline()
                Spacer(Modifier.height(28.dp))

                when {
                    price != null -> TodayPrimaryPill(
                        text = if (processing) "One moment..." else "One more change: $price",
                        onClick = {
                            if (!processing) {
                                message = null
                                AnalyticsManager.logPaywallCtaTapped(surface, "partner_change", packageAvailable = true)
                                billing?.purchasePartnerChange()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    !offeringsLoaded -> Text(
                        text = "Checking the store...",
                        style = TodayCaption,
                        color = c.inkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    )
                    else -> {
                        Text(
                            text = "This isn't available right now.",
                            style = TodayCaption,
                            color = c.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        TodaySecondaryPill(
                            text = "Try again",
                            onClick = { billing?.refreshOfferings() },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                TodaySecondaryPill(
                    text = "I'll wait",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )

                val note = message
                if (note != null) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = note,
                        style = TodayCaption,
                        color = c.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(Modifier.height(22.dp))
                Text(
                    text = "One-time purchase. It adds one change and never renews.",
                    style = TodayCaption,
                    color = c.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    FooterLink("Restore purchases") {
                        restoreTapped = true
                        message = null
                        billing?.restorePurchases()
                    }
                    FooterLink("Terms") { showTerms = true }
                    FooterLink("Privacy") { showTerms = true }
                }
                Spacer(Modifier.height(32.dp))
            }
        }

        if (showTerms) {
            TermsAndPrivacySheet(palette = PaywallPalette.Relationship, onDismiss = { showTerms = false })
        }
    }
}

@Composable
private fun FooterLink(text: String, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Text(
        text = text,
        style = TodayCaption.copy(fontSize = 12.sp),
        color = c.inkMuted,
        modifier = Modifier
            .clip(CircleShape)
            .pressable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}
